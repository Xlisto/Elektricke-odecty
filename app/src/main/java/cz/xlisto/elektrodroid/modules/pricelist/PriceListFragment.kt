package cz.xlisto.elektrodroid.modules.pricelist

import android.graphics.RenderEffect
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.view.ContextThemeWrapper
import androidx.appcompat.widget.PopupMenu
import androidx.core.os.BundleCompat
import androidx.core.view.MenuHost
import androidx.core.view.MenuProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import cz.xlisto.elektrodroid.R
import cz.xlisto.elektrodroid.databaze.DataPriceListSource
import cz.xlisto.elektrodroid.databaze.DataSubscriptionPointSource
import cz.xlisto.elektrodroid.dialogs.PdfImportErrorDialogFragment
import cz.xlisto.elektrodroid.dialogs.PdfWarningDialogFragment
import cz.xlisto.elektrodroid.dialogs.PriceListDeleteBlockedDialogFragment
import cz.xlisto.elektrodroid.dialogs.PriceListFilterDialogFragment
import cz.xlisto.elektrodroid.dialogs.SubscriptionPointDialogFragment
import cz.xlisto.elektrodroid.dialogs.YesNoDialogFragment
import cz.xlisto.elektrodroid.models.PriceListModel
import cz.xlisto.elektrodroid.models.SubscriptionPointModel
import cz.xlisto.elektrodroid.modules.pricelist.PriceListDetailFragment.PRICE_LIST_DETAIL_FRAGMENT
import cz.xlisto.elektrodroid.modules.pricelist.PriceListDetailFragment.PRICE_LIST_ID
import cz.xlisto.elektrodroid.modules.pricelist.download.DownloadPriceListFragment
import cz.xlisto.elektrodroid.modules.pricelist.pdf.PdfImportSelectionFragment
import cz.xlisto.elektrodroid.modules.pricelist.pdf.PdfParserFactory
import cz.xlisto.elektrodroid.modules.pricelist.pdf.PdfParserUtils
import cz.xlisto.elektrodroid.modules.pricelist.pdf.SupportedPriceListsFragment
import cz.xlisto.elektrodroid.modules.settings.SettingsFragment
import cz.xlisto.elektrodroid.ownview.ViewHelper
import cz.xlisto.elektrodroid.shp.ShPAddEditInvoice
import cz.xlisto.elektrodroid.shp.ShPFilter
import cz.xlisto.elektrodroid.shp.ShPPriceList
import cz.xlisto.elektrodroid.utils.DetectScreenMode
import cz.xlisto.elektrodroid.utils.FragmentChange
import cz.xlisto.elektrodroid.utils.SubscriptionPoint
import cz.xlisto.elektrodroid.utils.UIHelper
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import cz.xlisto.elektrodroid.MainActivity
import cz.xlisto.elektrodroid.ui.FloatingNavScrollListener
import cz.xlisto.elektrodroid.ui.OnPaddingChangeListener
import cz.xlisto.elektrodroid.ui.OnTopBarOffsetChangeListener

/**
 * Umožňuje procházet uložené ceníky, aplikovat filtry, importovat ceníky z PDF dokumentů
 * dodavatelů, mazat nevyužité či vybrané ceníky a vybírat ceníky pro porovnání nebo přiřazení k fakturám.
 */
class PriceListFragment : Fragment(), OnPaddingChangeListener, OnTopBarOffsetChangeListener {

    /**
     * Strana zobrazení v porovnávacím nebo dvoupanelovém režimu (např. v rozvržení na šířku).
     */
    enum class Side {
        /** Levá strana porovnání nebo seznamu. */
        LEFT,

        /** Pravá strana porovnání nebo seznamu. */
        RIGHT
    }

    companion object {
        private const val TAG = "PriceListFragment"

        /** Klíč výsledku s vybraným modelem ceníku předávaným volajícímu fragmentu. */
        const val FLAG_RESULT_PRICE_LIST_FRAGMENT = "flagResultPriceListFragment"

        /** Klíč výsledkového balíčku (Bundle) při vrácení vybraného ceníku. */
        const val FLAG_PRICE_LIST_FRAGMENT = "flagPriceListFragment"

        /** Klíč pro určení strany zobrazení (vlevo/vpravo). */
        const val FLAG_SIDE = "flagSide"

        /** Klíč pro předání pole vybraných ID ceníků. */
        const val FLAG_SELECTED_IDS = "flagSelectedIds"

        /** Klíč příznaku režimu porovnávání ceníků. */
        const val FLAG_IS_COMPARE_MODE = "flagIsCompareMode"

        /** Klíč pro předání typu kontextu filtru ceníků. */
        const val FLAG_FILTER_TYPE = "flagFilterType"

        /** Klíč výsledku s potvrzením smazání vybraných ceníků. */
        const val FLAG_RESULT_DELETE_SELECTED_PRICELISTS = "flagResultDeleteSelectedPriceLists"

        private const val SHOW_SELECT_ITEM = "param1"
        private const val ID_SELECTED_PRICE_LIST = "param2"
        private const val ARG_ID_FRAGMENT = "idFragment"
        private const val BTN_BACK_TEXT = "btnBackText"
        private const val KEY_SELECTED_IDS = "keySelectedIds"
        private const val KEY_SELECTION_MODE_ACTIVE = "keySelectionModeActive"
        private const val KEY_PDF_URIS = "pdfUris"
        private const val KEY_PDF_BATCH_TOTAL = "pdfBatchTotal"

        /** Uložená instance vybraného ceníku pro předání výsledkového balíčku. */
        private var selectedPrice: PriceListModel? = null

        /** Otevře seznam ceníků a načte PDF předané z jiné aplikace. */
        @JvmStatic
        fun newInstanceForPdfImport(uris: ArrayList<Uri>): PriceListFragment {
            val fragment = newInstance(false, -1L)
            fragment.requireArguments().putParcelableArrayList(KEY_PDF_URIS, uris)
            return fragment
        }

        /**
         * Vytvoří novou instanci fragmentu pro výběr jednoho ceníku.
         *
         * @param selectedItem Zda se má zobrazit režim výběru položky
         * @param idSelectedPriceList ID aktuálně vybraného ceníku
         * @return Nová instance [PriceListFragment]
         */
        @JvmStatic
        fun newInstance(selectedItem: Boolean, idSelectedPriceList: Long): PriceListFragment {
            return newInstance(
                selectedItem,
                idSelectedPriceList,
                null,
                null,
                false,
                ShPFilter.FilterType.GENERAL
            )
        }

        /**
         * Vytvoří novou instanci fragmentu pro výběr jednoho ceníku se specifickým kontextem filtru.
         *
         * @param selectedItem Zda se má zobrazit režim výběru položky
         * @param idSelectedPriceList ID aktuálně vybraného ceníku
         * @param filterType Typ kontextu filtru ceníků ([ShPFilter.FilterType])
         * @return Nová instance [PriceListFragment]
         */
        @JvmStatic
        fun newInstance(
            selectedItem: Boolean,
            idSelectedPriceList: Long,
            filterType: ShPFilter.FilterType
        ): PriceListFragment {
            return newInstance(selectedItem, idSelectedPriceList, null, null, false, filterType)
        }

        /**
         * Vytvoří novou instanci fragmentu s určením strany zobrazení.
         *
         * @param selectedItem Zda se má zobrazit režim výběru položky
         * @param idSelectedPriceList ID aktuálně vybraného ceníku
         * @param side Strana zobrazení ([Side.LEFT] nebo [Side.RIGHT])
         * @return Nová instance [PriceListFragment]
         */
        @JvmStatic
        fun newInstance(
            selectedItem: Boolean,
            idSelectedPriceList: Long,
            side: Side?
        ): PriceListFragment {
            return newInstance(
                selectedItem,
                idSelectedPriceList,
                null,
                side,
                false,
                ShPFilter.FilterType.GENERAL
            )
        }

        /**
         * Vytvoří novou instanci fragmentu s kompletní konfigurací výběru a porovnávání.
         *
         * @param selectedItem Zda se má zobrazit režim výběru položky
         * @param idSelectedPriceList ID aktuálně vybraného ceníku
         * @param initialSelectedIds Výchozí pole ID vybraných ceníků
         * @param side Strana zobrazení
         * @param isCompareMode Zda se má fragment otevřít v režimu srovnání ceníků
         * @param filterType Typ kontextu filtru ceníků
         * @return Nová instance [PriceListFragment]
         */
        @JvmStatic
        @JvmOverloads
        fun newInstance(
            selectedItem: Boolean,
            idSelectedPriceList: Long,
            initialSelectedIds: LongArray?,
            side: Side?,
            isCompareMode: Boolean = false,
            filterType: ShPFilter.FilterType = ShPFilter.FilterType.GENERAL
        ): PriceListFragment {
            val fragment = PriceListFragment()
            val args = Bundle()
            args.putBoolean(SHOW_SELECT_ITEM, selectedItem)
            args.putLong(ID_SELECTED_PRICE_LIST, idSelectedPriceList)
            if (initialSelectedIds != null) {
                args.putLongArray(FLAG_SELECTED_IDS, initialSelectedIds)
            }
            args.putSerializable(FLAG_SIDE, side)
            args.putBoolean(FLAG_IS_COMPARE_MODE, isCompareMode)
            args.putString(FLAG_FILTER_TYPE, filterType.name)
            fragment.arguments = args
            return fragment
        }
    }

    private lateinit var shpFilter: ShPFilter
    private var filterType: ShPFilter.FilterType = ShPFilter.FilterType.GENERAL
    private var showSelectItem = false
    private var isSelectionModeActive = false
    private var isCompareMode = false
    private var idSelectedPriceList: Long = -1L
    private var side: Side? = null
    private var idFragment = 0

    private val isSingleSelectPicker: Boolean
        get() = showSelectItem && !isCompareMode

    private lateinit var rv: RecyclerView
    private lateinit var cardTopInfo: View
    private lateinit var priceListContainer: View
    private lateinit var containerFilterBadge: View
    private lateinit var ivFilterTypeIcon: ImageView
    private lateinit var tvFilterTypeBadge: TextView
    private lateinit var tvCountPriceItem: TextView
    private lateinit var tvSelectionCount: TextView
    private lateinit var containerSelectionActions: View
    private lateinit var btnClearSelection: Button
    private lateinit var btnCompareSelected: Button
    private lateinit var btnBack: Button
    private lateinit var fab: FloatingActionButton
    private lateinit var overlayPdfProgress: View
    private lateinit var cardPdfProgress: View
    private lateinit var tvPdfProgressTask: TextView
    private var addMenuItem: MenuItem? = null
    private var addPdfMenuItem: MenuItem? = null

    private var subscriptionPoint: SubscriptionPointModel? = null
    private var priceListAdapter: PriceListAdapter? = null
    private var priceListModels: ArrayList<PriceListModel> = ArrayList()
    private val selectedIds: MutableSet<Long> = HashSet()
    private var isFilterOnlySelected = false
    private var isResultReturned = false
    private var shouldScrollToSelected = true
    private val pendingPdfUris = ArrayList<Uri>()
    private var pdfBatchTotal = 0
    private var pdfImportJob: Job? = null

    /** Launcher pro výběr PDF souboru ceníku ze zařízení. */
    private val pdfPickerLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                pendingPdfUris.add(uri)
                processNextPdf()
            }
        }

    /**
     * Inicializuje fragment, načte předané argumenty a obnoví stav z [savedInstanceState]
     * (režim výběru, vybraná ID ceníků a stranu zobrazení).
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedPrice = null
        (savedInstanceState ?: arguments)?.let {
            val uris = BundleCompat.getParcelableArrayList(it, KEY_PDF_URIS, Uri::class.java)
            pendingPdfUris.addAll(uris.orEmpty())
        }
        pdfBatchTotal = savedInstanceState?.getInt(KEY_PDF_BATCH_TOTAL)
            ?: pendingPdfUris.size.takeIf { it > 1 } ?: 0

        arguments?.let {
            showSelectItem = it.getBoolean(SHOW_SELECT_ITEM)
            idSelectedPriceList = it.getLong(ID_SELECTED_PRICE_LIST)
            side = BundleCompat.getSerializable(it, FLAG_SIDE, Side::class.java)
            isCompareMode = it.getBoolean(FLAG_IS_COMPARE_MODE, false)
            val typeName = it.getString(FLAG_FILTER_TYPE, ShPFilter.FilterType.GENERAL.name)
            filterType = try {
                ShPFilter.FilterType.valueOf(typeName)
            } catch (_: IllegalArgumentException) {
                ShPFilter.FilterType.GENERAL
            }
            val initialIds = it.getLongArray(FLAG_SELECTED_IDS)
            if (initialIds != null) {
                selectedIds.clear()
                initialIds.forEach { id -> selectedIds.add(id) }
            }
        }

        isSelectionModeActive = showSelectItem

        savedInstanceState?.let {
            showSelectItem = it.getBoolean(SHOW_SELECT_ITEM)
            isSelectionModeActive = it.getBoolean(KEY_SELECTION_MODE_ACTIVE, showSelectItem)
            idSelectedPriceList = it.getLong(ID_SELECTED_PRICE_LIST)
            idFragment = it.getInt(ARG_ID_FRAGMENT)
            side = BundleCompat.getSerializable(it, FLAG_SIDE, Side::class.java)
            val typeName = it.getString(FLAG_FILTER_TYPE, filterType.name)
            filterType = try {
                ShPFilter.FilterType.valueOf(typeName)
            } catch (_: IllegalArgumentException) {
                ShPFilter.FilterType.GENERAL
            }
            val savedIds = it.getLongArray(KEY_SELECTED_IDS)
            if (savedIds != null) {
                selectedIds.clear()
                savedIds.forEach { id -> selectedIds.add(id) }
            }
            shouldScrollToSelected =
                (!isSelectionModeActive || isSingleSelectPicker) && (idSelectedPriceList > 0)
        }

        if (idSelectedPriceList > 0 && isSelectionModeActive) {
            selectedIds.add(idSelectedPriceList)
        }
    }

    /**
     * Vytvoří a vrátí rozvržení fragmentu a zaregistruje [MenuProvider] pro obsluhu voleb v hlavní nabídce toolbar.
     */
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val menuHost: MenuHost = requireActivity()
        menuHost.addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                menuInflater.inflate(R.menu.menu_price_list, menu)
                addMenuItem = menu.findItem(R.id.menu_action_add_pricelist)
                addPdfMenuItem = menu.findItem(R.id.menu_action_add_pdf_pricelist)

                val isPickerMode = showSelectItem || isCompareMode

                if (isPickerMode) {
                    menu.findItem(R.id.menu_select_mode_pricelist)?.isVisible = false
                    menu.findItem(R.id.menu_delete_unused_pricelist)?.isVisible = false
                    menu.findItem(R.id.menu_compare_selected_pricelists)?.isVisible = false
                    menu.findItem(R.id.menu_delete_selected_pricelists)?.isVisible = false
                } else {
                    menu.findItem(R.id.menu_select_mode_pricelist)?.isVisible = true
                    menu.findItem(R.id.menu_delete_unused_pricelist)?.isVisible = true
                    menu.findItem(R.id.menu_compare_selected_pricelists)?.isVisible =
                        isSelectionModeActive
                    menu.findItem(R.id.menu_delete_selected_pricelists)?.isVisible =
                        isSelectionModeActive
                }

                UIHelper.showButtons(
                    null,
                    fab,
                    addMenuItem,
                    requireActivity(),
                    false
                )
                if (addMenuItem != null && addPdfMenuItem != null) {
                    addPdfMenuItem?.isVisible = addMenuItem?.isVisible == true
                }
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                return when (menuItem.itemId) {
                    android.R.id.home -> {
                        confirmAndReturnResult()
                        true
                    }

                    R.id.menu_action_add_pricelist -> {
                        addNewPriceList()
                        true
                    }

                    R.id.menu_action_add_pdf_pricelist -> {
                        startPdfImport()
                        true
                    }

                    R.id.menu_filter_pricelist -> {
                        PriceListFilterDialogFragment.newInstance(filterType, filterPointMilins())
                            .show(requireActivity().supportFragmentManager, TAG)
                        true
                    }

                    R.id.menu_select_mode_pricelist -> {
                        toggleSelectionMode()
                        true
                    }

                    R.id.menu_compare_selected_pricelists -> {
                        startPriceListComparison()
                        true
                    }

                    R.id.menu_delete_selected_pricelists -> {
                        confirmDeleteSelectedPriceLists()
                        true
                    }

                    R.id.menu_delete_unused_pricelist -> {
                        val yesNoDialogFragment = YesNoDialogFragment.newInstance(
                            getString(R.string.delete_unused_pricelist),
                            YesNoDialogFragment.FLAG_RESULT_DIALOG_FRAGMENT,
                            getString(R.string.delete_unused_pricelist_content)
                        )
                        yesNoDialogFragment.show(
                            requireActivity().supportFragmentManager,
                            YesNoDialogFragment.TAG
                        )
                        true
                    }

                    R.id.menu_action_download_pricelists -> {
                        val downloadFragment = DownloadPriceListFragment.newInstance()
                        FragmentChange.replace(
                            requireActivity(),
                            downloadFragment,
                            FragmentChange.Transaction.MOVE,
                            true
                        )
                        true
                    }

                    R.id.menu_action_supported_pricelists -> {
                        openSupportedPriceLists()
                        true
                    }

                    else -> false
                }
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)

        return inflater.inflate(R.layout.fragment_price_list, container, false)
    }

    /**
     * Inicializuje komponenty UI, registruje posluchače událostí a výsledků dialogů/fragmentů
     * a načte počáteční data ceníků.
     */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().invalidateOptionsMenu()

        fab = view.findViewById(R.id.fab)
        fab.setOnClickListener { v -> showAddPriceListMenu(v) }
        rv = view.findViewById(R.id.rv_price_list)
        rv.addOnScrollListener(FloatingNavScrollListener { compact ->
            (activity as? MainActivity)?.setBottomNavCompact(compact)
        })
        priceListContainer = view.findViewById(R.id.llPriceListContainer)
        priceListContainer.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if ((bottom - top) != (oldBottom - oldTop)) {
                updateRecyclerViewPadding()
            }
        }
        cardTopInfo = view.findViewById(R.id.cardTopInfo)
        containerFilterBadge = view.findViewById(R.id.containerFilterBadge)
        ivFilterTypeIcon = view.findViewById(R.id.ivFilterTypeIcon)
        tvFilterTypeBadge = view.findViewById(R.id.tvFilterTypeBadge)
        tvCountPriceItem = view.findViewById(R.id.tvPocetMist)
        tvSelectionCount = view.findViewById(R.id.tvSelectionCount)
        containerSelectionActions = view.findViewById(R.id.containerSelectionActions)
        btnClearSelection = view.findViewById(R.id.btnClearSelection)
        btnCompareSelected = view.findViewById(R.id.btnCompareSelected)
        btnBack = view.findViewById(R.id.btnBack)
        overlayPdfProgress = view.findViewById(R.id.overlayPdfProgress)
        cardPdfProgress = view.findViewById(R.id.cardPdfProgress)
        tvPdfProgressTask = view.findViewById(R.id.tvPdfProgressTask)
        updateRecyclerViewPadding()

        containerFilterBadge.setOnClickListener {
            PriceListFilterDialogFragment.newInstance(filterType, filterPointMilins())
                .show(requireActivity().supportFragmentManager, TAG)
        }

        btnClearSelection.setOnClickListener {
            selectedIds.clear()
            priceListAdapter?.clearSelection()
            if (isFilterOnlySelected) {
                loadOnlySelectedPriceLists()
            } else {
                updateSelectionUiState()
            }
        }

        btnCompareSelected.setOnClickListener {
            isFilterOnlySelected = !isFilterOnlySelected
            if (isFilterOnlySelected) {
                loadOnlySelectedPriceLists()
            } else {
                onLoadData()
                setAdapter()
            }
        }

        btnBack.setOnClickListener {
            confirmAndReturnResult()
        }

        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    confirmAndReturnResult()
                }
            })

        // Posluchač při potvrzení filtru ceníku
        requireActivity().supportFragmentManager.setFragmentResultListener(
            PriceListFilterDialogFragment.FLAG_RESULT_FILTER_DIALOG_FRAGMENT, this
        ) { _, result ->
            if (result.getBoolean(YesNoDialogFragment.RESULT)) {
                if (!isSelectionModeActive) {
                    idSelectedPriceList = -1L
                }
                onLoadData()
                setAdapter()
                priceListAdapter?.setHideButtons()
                showDetailPriceFragment(false)
            }
        }

        parentFragmentManager.setFragmentResultListener(
            SubscriptionPointDialogFragment.FLAG_UPDATE_SUBSCRIPTION_POINT,
            viewLifecycleOwner
        ) { _, _ ->
            val activePoint = SubscriptionPoint.load(requireContext())
            if (activePoint?.milins != subscriptionPoint?.milins) {
                if (isFilterOnlySelected) {
                    subscriptionPoint = activePoint
                    loadFilter()
                    loadOnlySelectedPriceLists()
                } else {
                    onLoadData()
                    setAdapter()
                }
            }
        }

        // Posluchač při potvrzení smazání jednoho ceníku
        requireActivity().supportFragmentManager.setFragmentResultListener(
            PriceListAdapter.FLAG_DIALOG_FRAGMENT_DELETE_PRICE_LIST, this
        ) { _, result ->
            if (result.getBoolean(YesNoDialogFragment.RESULT)) {
                priceListAdapter?.deleteItemPrice()
                onLoadData()
                priceListAdapter?.setHideButtons()
                idSelectedPriceList = -1L
                showDetailPriceFragment(false)
            }
        }

        // Posluchač při potvrzení smazání nevyužitých ceníků
        requireActivity().supportFragmentManager.setFragmentResultListener(
            YesNoDialogFragment.FLAG_RESULT_DIALOG_FRAGMENT, this
        ) { _, result ->
            if (result.getBoolean(YesNoDialogFragment.RESULT)) {
                val dataPriceListSource = DataPriceListSource(requireActivity())
                dataPriceListSource.open()
                dataPriceListSource.deleteUnusedPriceList()
                dataPriceListSource.close()
                onLoadData()
                setAdapter()
                priceListAdapter?.setHideButtons()
                idSelectedPriceList = -1L
                showDetailPriceFragment(false)
            }
        }

        // Posluchač při potvrzení smazání vybraných ceníků
        requireActivity().supportFragmentManager.setFragmentResultListener(
            FLAG_RESULT_DELETE_SELECTED_PRICELISTS, this
        ) { _, result ->
            if (result.getBoolean(YesNoDialogFragment.RESULT)) {
                performDeleteSelectedPriceLists()
            }
        }

        // Posluchač při zavření dialogového okna nastavení
        requireActivity().supportFragmentManager.setFragmentResultListener(
            SettingsFragment.FLAG_UPDATE_SETTINGS_FOR_FRAGMENT, this
        ) { _, _ ->
            UIHelper.showButtons(null, fab, addMenuItem, requireActivity(), false)
            requireActivity().invalidateOptionsMenu()
            btnShowBack()
        }

        // Posluchač varovného dialogu před importem PDF
        childFragmentManager.setFragmentResultListener(
            PdfWarningDialogFragment.REQUEST_KEY,
            viewLifecycleOwner
        ) { _, bundle ->
            val confirmed = bundle.getBoolean(PdfWarningDialogFragment.RESULT_CONFIRMED, false)
            if (confirmed) {
                pdfPickerLauncher.launch("application/pdf")
            }
        }

        // Posluchač dialogu chyby při importu PDF ceníku
        childFragmentManager.setFragmentResultListener(
            PdfImportErrorDialogFragment.REQUEST_KEY,
            viewLifecycleOwner
        ) { _, bundle ->
            when (bundle.getString(PdfImportErrorDialogFragment.RESULT_ACTION)) {
                PdfImportErrorDialogFragment.ACTION_SHOW_SUPPORTED -> {
                    val detectedSupplierId = bundle.getString(
                        PdfImportErrorDialogFragment.RESULT_DETECTED_SUPPLIER_ID
                    )
                    openSupportedPriceLists(detectedSupplierId)
                }

                PdfImportErrorDialogFragment.ACTION_CHOOSE_ANOTHER -> {
                    pdfPickerLauncher.launch("application/pdf")
                }

                PdfImportErrorDialogFragment.ACTION_SKIP_FILE -> processNextPdf()
                PdfImportErrorDialogFragment.ACTION_STOP_IMPORT -> stopPdfImportBatch()
            }
        }

        parentFragmentManager.setFragmentResultListener(
            PdfImportSelectionFragment.REQUEST_KEY_STOP_BATCH,
            viewLifecycleOwner
        ) { _, _ ->
            stopPdfImportBatch()
        }

        // Posluchač akce výběru PDF ze sekce Podporované ceníky
        parentFragmentManager.setFragmentResultListener(
            SupportedPriceListsFragment.REQUEST_KEY_SELECT_PDF,
            viewLifecycleOwner
        ) { _, _ ->
            startPdfImport()
        }

        onLoadData()
        setAdapter()
        showDetailPriceFragment(true)

        if (savedInstanceState != null) {
            btnBack.text = savedInstanceState.getString(BTN_BACK_TEXT, getString(R.string.zpet))
        }
    }

    /**
     * Obnoví viditelnost akčních tlačítek v závislosti na aktuálním režimu zobrazení.
     */
    override fun onResume() {
        super.onResume()
        UIHelper.showButtons(null, fab, addMenuItem, requireActivity(), false)
        btnShowBack()
        updateRecyclerViewPadding()
        if (childFragmentManager.findFragmentByTag(PdfImportErrorDialogFragment.TAG) == null) {
            processNextPdf()
        }
    }

    fun updateRecyclerViewPadding() {
        if (!::rv.isInitialized || !isAdded) return
        val act = activity as? MainActivity ?: return
        val density = resources.displayMetrics.density

        val topPaddingPx = act.getTopBarTotalHeight()
        val bottomPaddingPx = if (act.isNavRail) {
            act.effectiveNavBarInsetBottom + (16 * density).toInt()
        } else {
            act.effectiveNavBarInsetBottom + (112 * density).toInt()
        }
        val leftPaddingPx = act.getLeftNavTotalWidth()
        val rightPaddingPx = act.effectiveNavBarInsetRight

        view?.alpha = 1.0f
        view?.setPadding(leftPaddingPx, 0, rightPaddingPx, 0)

        if (::priceListContainer.isInitialized) {
            if (priceListContainer.paddingTop != topPaddingPx) {
                priceListContainer.setPadding(0, topPaddingPx, 0, 0)
            }
            priceListContainer.translationY = -act.appBarHiddenOffsetPx.toFloat()
        }

        if (::cardTopInfo.isInitialized) {
            cardTopInfo.visibility = View.VISIBLE
        }

        val headerHeight =
            if (::priceListContainer.isInitialized && (priceListContainer.height > 0)) {
                priceListContainer.height
            } else {
                topPaddingPx + (72 * density).toInt()
            }

        rv.clipToPadding = false
        rv.setPadding(
            (5 * density).toInt(),
            headerHeight + (4 * density).toInt(),
            (5 * density).toInt(),
            bottomPaddingPx,
        )
        if (::fab.isInitialized) {
            UIHelper.updateFabPosition(fab, activity)
        }
    }

    override fun onPaddingChanged() {
        updateRecyclerViewPadding()
        for (child in childFragmentManager.fragments) {
            if (child.isVisible && child is OnPaddingChangeListener) {
                child.onPaddingChanged()
            }
        }
    }

    override fun onTopBarOffsetChanged(hiddenPx: Int) {
        if (!isAdded) return
        if (::priceListContainer.isInitialized) {
            priceListContainer.translationY = -hiddenPx.toFloat()
        }
        for (child in childFragmentManager.fragments) {
            if (child.isVisible && child is OnTopBarOffsetChangeListener) {
                child.onTopBarOffsetChanged(hiddenPx)
            }
        }
    }

    /**
     * Uloží do [outState] stav režimu výběru, vybrané ceníky a stav tlačítka Zpět.
     */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(ID_SELECTED_PRICE_LIST, idSelectedPriceList)
        outState.putBoolean(SHOW_SELECT_ITEM, showSelectItem)
        outState.putBoolean(KEY_SELECTION_MODE_ACTIVE, isSelectionModeActive)
        outState.putInt(ARG_ID_FRAGMENT, idFragment)
        outState.putSerializable(FLAG_SIDE, side)
        outState.putString(FLAG_FILTER_TYPE, filterType.name)
        outState.putLongArray(KEY_SELECTED_IDS, selectedIds.toLongArray())
        outState.putParcelableArrayList(KEY_PDF_URIS, ArrayList(pendingPdfUris))
        outState.putInt(KEY_PDF_BATCH_TOTAL, pdfBatchTotal)
        if (::btnBack.isInitialized) {
            outState.putString(BTN_BACK_TEXT, btnBack.text.toString())
        }
    }

    /**
     * Ověří, zda je řetězec filtru data platným datem a nikoli zástupným symbolem či prázdnou hodnotou.
     *
     * @param dateStr Řetězec filtru data k ověření
     * @return `true` pokud řetězec představuje platný filtr data, jinak `false`
     */
    private fun isDateFilterValid(dateStr: String?): Boolean {
        return !(dateStr.isNullOrBlank() || dateStr == "%" || dateStr == DataPriceListSource.VSE || dateStr.equals(
            "[VŠE]",
            ignoreCase = true
        ))
    }

    /**
     * Aktualizuje vizuální štítek informující o tom, který ze tří filtrů ceníků je právě používán.
     */
    private fun filterPointMilins() =
        subscriptionPoint?.idMilins ?: ShPFilter.WITHOUT_SUBSCRIPTION_POINT

    private fun loadFilter() {
        shpFilter = ShPFilter(requireContext(), filterType, filterPointMilins())
        updateFilterTypeBadge()
    }

    private fun updateFilterTypeBadge() {
        if (!::tvFilterTypeBadge.isInitialized || !::ivFilterTypeIcon.isInitialized) return
        val isActive = shpFilter.isFilterActive
        when (filterType) {
            ShPFilter.FilterType.MONTHLY_READING -> {
                ivFilterTypeIcon.setImageResource(R.drawable.ic_monthly_reading)
                tvFilterTypeBadge.setText(
                    if (isActive) R.string.filter_badge_monthly_active
                    else R.string.filter_badge_monthly_inactive
                )
            }

            ShPFilter.FilterType.INVOICE -> {
                ivFilterTypeIcon.setImageResource(R.drawable.ic_receipt_24)
                tvFilterTypeBadge.setText(
                    if (isActive) R.string.filter_badge_invoice_active
                    else R.string.filter_badge_invoice_inactive
                )
            }

            ShPFilter.FilterType.GENERAL -> {
                ivFilterTypeIcon.setImageResource(R.drawable.ic_filter_alt_24)
                tvFilterTypeBadge.setText(
                    if (isActive) R.string.filter_badge_general_active
                    else R.string.filter_badge_general_inactive
                )
            }
        }
    }

    /**
     * Načte seznam ceníků z databáze podle aplikovaných filtrů a aktualizuje počítadlo ceníků.
     * V režimu výběru jednoho ceníku pro záznam (měsíční odečty / faktury) zajistí, že aktuálně
     * nastavený ceník záznamu bude v seznamu vždy zobrazen a předvybrán.
     */
    fun onLoadData() {
        btnBack.text = getString(R.string.zpet)
        subscriptionPoint = SubscriptionPoint.load(requireActivity())
        loadFilter()

        val rada = shpFilter.get(ShPFilter.RADA, ShPFilter.DEFAULT)
        val produkt = shpFilter.get(ShPFilter.PRODUKT, ShPFilter.DEFAULT)
        val sazba = shpFilter.get(ShPFilter.SAZBA, ShPFilter.DEFAULT)
        val company = shpFilter.get(ShPFilter.COMPANY, ShPFilter.DEFAULT)
        val area = shpFilter.get(ShPFilter.AREA, ShPFilter.DEFAULT)
        var dateStart = "%"
        var dateEnd = "%"

        val filterStart = shpFilter.get(ShPFilter.DATE_START, ShPFilter.DEFAULT)
        if (isDateFilterValid(filterStart)) {
            val calStart = ViewHelper.parseCalendarFromString(filterStart)
            calStart.set(Calendar.HOUR_OF_DAY, 0)
            calStart.set(Calendar.MINUTE, 0)
            calStart.set(Calendar.SECOND, 0)
            calStart.set(Calendar.MILLISECOND, 0)
            dateStart = calStart.timeInMillis.toString()
        }

        val filterEnd = shpFilter.get(ShPFilter.DATE_END, ShPFilter.DEFAULT)
        if (isDateFilterValid(filterEnd)) {
            val calEnd = ViewHelper.parseCalendarFromString(filterEnd)
            calEnd.set(Calendar.HOUR_OF_DAY, 23)
            calEnd.set(Calendar.MINUTE, 59)
            calEnd.set(Calendar.SECOND, 59)
            calEnd.set(Calendar.MILLISECOND, 999)
            dateEnd = calEnd.timeInMillis.toString()
        }

        val dataPriceListSource = DataPriceListSource(requireContext())
        dataPriceListSource.open()
        priceListModels = dataPriceListSource.readPriceList(
            rada,
            produkt,
            sazba,
            company,
            area,
            dateStart,
            dateEnd
        )

        val originFilter = shpFilter.get(ShPFilter.ORIGIN, ShPFilter.DEFAULT)
        if (PriceListOriginHelper.isOriginFilterActive(originFilter)) {
            priceListModels = ArrayList(
                priceListModels.filter {
                    PriceListOriginHelper.matchesOriginFilter(requireContext(), it, originFilter)
                }
            )
        }

        if (isSingleSelectPicker && idSelectedPriceList > 0) {
            var existingSelected = priceListModels.find { it.id == idSelectedPriceList }
            if (existingSelected == null) {
                val selectedFromDb = dataPriceListSource.readPrice(idSelectedPriceList)
                if (selectedFromDb != null && selectedFromDb.id > 0 && !selectedFromDb.isEmpty) {
                    priceListModels.add(0, selectedFromDb)
                    existingSelected = selectedFromDb
                }
            }
            if (selectedPrice == null && existingSelected != null) {
                selectedPrice = existingSelected
            }
        }

        val totalCountPriceList = dataPriceListSource.countPriceItems()
        dataPriceListSource.close()

        tvCountPriceItem.text = resources.getQuantityString(
            R.plurals.zobrazeno_z_ceniku,
            totalCountPriceList,
            priceListModels.size,
            totalCountPriceList
        )
        updateSelectionUiState()
    }

    /**
     * Přepne režim výběru více položek a aktualizuje stav akční lišty a ovládacích prvků.
     */
    private fun toggleSelectionMode() {
        isSelectionModeActive = !isSelectionModeActive
        priceListAdapter?.setSelectionMode(isSelectionModeActive)
        requireActivity().invalidateOptionsMenu()
        updateSelectionUiState()
    }

    /**
     * Nastaví [PriceListAdapter] pro [RecyclerView].
     */
    private fun setAdapter() {
        if (!isSelectionModeActive && idSelectedPriceList > 0) {
            val expandedIndex = priceListModels.indexOfFirst { it.id == idSelectedPriceList }
            if (expandedIndex < 0) {
                idSelectedPriceList = -1L
                shouldScrollToSelected = false
            }
        }

        priceListAdapter = PriceListAdapter(
            items = priceListModels,
            subscriptionPoint = subscriptionPoint,
            isSelectionMode = isSelectionModeActive,
            idSelectedPriceList = idSelectedPriceList,
            onClickItemListener = { priceList ->
                selectedPrice = priceList
                if (priceList != null) {
                    btnBack.text = getString(R.string.vybrat)
                    idSelectedPriceList = priceList.id
                    if (!isSelectionModeActive || isSingleSelectPicker) {
                        val bundle = Bundle()
                        bundle.putLong(PRICE_LIST_ID, idSelectedPriceList)
                        parentFragmentManager.setFragmentResult(PRICE_LIST_DETAIL_FRAGMENT, bundle)
                        showDetailPriceFragment(false)
                    }
                } else {
                    if (!isSelectionModeActive) {
                        idSelectedPriceList = -1L
                        showDetailPriceFragment(false)
                    }
                }
            },
            recyclerView = rv,
            onSelectionChangedListener = { ids ->
                selectedIds.clear()
                selectedIds.addAll(ids)
                updateSelectionUiState()
            },
            isCompareMode = isCompareMode,
            isSingleSelectionMode = isSingleSelectPicker,
            shPFilter = shpFilter
        )

        // Sync selectedIds with adapter
        priceListAdapter?.selectedIds?.clear()
        priceListAdapter?.selectedIds?.addAll(selectedIds)

        val layoutManager = LinearLayoutManager(requireContext())
        rv.setHasFixedSize(true)
        rv.adapter = priceListAdapter
        rv.layoutManager = layoutManager
        updateSelectionUiState()

        if ((!isSelectionModeActive || isSingleSelectPicker) && shouldScrollToSelected && idSelectedPriceList > 0) {
            val selectedIndex = priceListModels.indexOfFirst { it.id == idSelectedPriceList }
            if (selectedIndex >= 0) {
                rv.post {
                    layoutManager.scrollToPositionWithOffset(selectedIndex, 0)
                }
                shouldScrollToSelected = false
            }
        }
    }

    /**
     * Načte a zobrazí v seznamu pouze ceníky odpovídající vybraným ID.
     */
    private fun loadOnlySelectedPriceLists() {
        val dataPriceListSource = DataPriceListSource(requireContext())
        dataPriceListSource.open()
        val selectedModels = ArrayList<PriceListModel>()
        selectedIds.forEach { id ->
            val pl = dataPriceListSource.readPrice(id)
            if (pl != null && pl.id > 0) {
                selectedModels.add(pl)
            }
        }
        dataPriceListSource.close()

        priceListModels = selectedModels
        tvCountPriceItem.text = resources.getQuantityString(
            R.plurals.zobrazeno_vybranych_ceniku,
            selectedModels.size,
            selectedModels.size
        )
        setAdapter()
    }

    /**
     * Aktualizuje stav informační lišty vybraných ceníků, textu počítadla a tlačítka akce.
     */
    private fun updateSelectionUiState() {
        if (isSingleSelectPicker) {
            containerSelectionActions.visibility = View.GONE
            return
        }

        val totalSelected = selectedIds.size
        val visibleSelected = priceListModels.count { selectedIds.contains(it.id) }
        val hiddenSelected = totalSelected - visibleSelected

        if (isSelectionModeActive) {
            containerSelectionActions.visibility = View.VISIBLE
            btnCompareSelected.isEnabled = totalSelected > 0 || isFilterOnlySelected

            if (isFilterOnlySelected) {
                btnCompareSelected.text = getString(R.string.zobrazit_vse)
            } else {
                btnCompareSelected.text = getString(R.string.zobrazit_vybrane)
            }

            if (hiddenSelected > 0 && !isFilterOnlySelected) {
                tvSelectionCount.text = resources.getQuantityString(
                    R.plurals.vybrano_ceniku_count_skryte,
                    totalSelected,
                    totalSelected,
                    hiddenSelected
                )
            } else {
                tvSelectionCount.text = resources.getQuantityString(
                    R.plurals.vybrano_ceniku_count,
                    totalSelected,
                    totalSelected
                )
            }
        } else {
            containerSelectionActions.visibility = View.GONE
        }
    }

    /**
     * Odešle balíček s výsledkem výběru ceníku do [parentFragmentManager] a uloží ID do preferencí.
     */
    private fun sendResultBundle() {
        if (isResultReturned) return
        isResultReturned = true

        if (isSingleSelectPicker && selectedPrice == null && idSelectedPriceList > 0) {
            selectedPrice = priceListModels.find { it.id == idSelectedPriceList } ?: run {
                val dataPriceListSource = DataPriceListSource(requireContext())
                dataPriceListSource.open()
                val pl = dataPriceListSource.readPrice(idSelectedPriceList)
                dataPriceListSource.close()
                if (pl != null && pl.id > 0 && !pl.isEmpty) pl else null
            }
        }

        val shPAddEditInvoice = ShPAddEditInvoice(context)
        shPAddEditInvoice.set(ShPAddEditInvoice.SELECTED_ID_PRICE, idSelectedPriceList)

        val bundle = Bundle()
        bundle.putSerializable(FLAG_RESULT_PRICE_LIST_FRAGMENT, selectedPrice)
        bundle.putSerializable(FLAG_SIDE, side)
        bundle.putLongArray(FLAG_SELECTED_IDS, selectedIds.toLongArray())

        parentFragmentManager.setFragmentResult(FLAG_PRICE_LIST_FRAGMENT, bundle)
    }

    /**
     * Potvrdí výběr ceníků a předá výsledek volajícímu fragmentu nebo aktivitě.
     */
    private fun confirmAndReturnResult() {
        sendResultBundle()
        parentFragmentManager.popBackStack()
    }

    /**
     * Uklízí pohled fragmentu a v případě potřeby odešle výsledek výběru volajícímu fragmentu.
     */
    override fun onDestroyView() {
        if (!isResultReturned && (showSelectItem || isCompareMode)) {
            sendResultBundle()
        }
        super.onDestroyView()
    }

    /**
     * Otevírá fragment pro srovnání vybraných ceníků podle [selectedIds].
     */
    private fun startPriceListComparison() {
        if (selectedIds.isEmpty()) {
            Toast.makeText(
                requireContext(),
                R.string.no_pricelists_selected_for_compare,
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val compareBoxFragment = PriceListCompareBoxFragment.newInstance(selectedIds.toLongArray())
        FragmentChange.replace(
            requireActivity(),
            compareBoxFragment,
            FragmentChange.Transaction.MOVE,
            true
        )
    }

    /**
     * Zobrazí dialog [YesNoDialogFragment] s dotazem na smazání vybraných ceníků.
     */
    private fun confirmDeleteSelectedPriceLists() {
        if (selectedIds.isEmpty()) {
            Toast.makeText(
                requireContext(),
                R.string.no_pricelists_selected_for_delete,
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val yesNoDialogFragment = YesNoDialogFragment.newInstance(
            getString(R.string.delete_selected_pricelists_title),
            FLAG_RESULT_DELETE_SELECTED_PRICELISTS,
            getString(R.string.delete_selected_pricelists_message, selectedIds.size)
        )
        yesNoDialogFragment.show(
            requireActivity().supportFragmentManager,
            YesNoDialogFragment.TAG
        )
    }

    /**
     * Provede smazání vybraných ceníků s kontrolou na jejich vazbu v odečtech a fakturách.
     *
     * Pokud jsou ceníky používány, zobrazí se varovný dialog [PriceListDeleteBlockedDialogFragment].
     */
    private fun performDeleteSelectedPriceLists() {
        if (selectedIds.isEmpty()) return

        val dataSubscriptionPointSource = DataSubscriptionPointSource(requireContext())
        dataSubscriptionPointSource.open()
        val subscriptionPointModels: ArrayList<SubscriptionPointModel> =
            dataSubscriptionPointSource.loadSubscriptionPoints()

        val dataPriceListSource = DataPriceListSource(requireContext())
        dataPriceListSource.open()

        var deletedCount = 0
        var blockedCount = 0
        var totalTed = 0
        var totalFak = 0
        var totalMon = 0

        val idsToDelete = ArrayList(selectedIds)

        for (itemId in idsToDelete) {
            var pricesTED = 0
            var pricesFAK = 0
            var pricesMON = 0

            for (subscriptionPointModel in subscriptionPointModels) {
                pricesTED += dataSubscriptionPointSource.countPriceItems(
                    subscriptionPointModel.tableTED,
                    itemId
                )
                pricesFAK += dataSubscriptionPointSource.countPriceItems(
                    subscriptionPointModel.tableFAK,
                    itemId
                )
                pricesMON += dataSubscriptionPointSource.countPriceItems(
                    subscriptionPointModel.tableO,
                    itemId
                )
            }

            if (pricesTED > 0 || pricesFAK > 0 || pricesMON > 0) {
                blockedCount++
                totalTed += pricesTED
                totalFak += pricesFAK
                totalMon += pricesMON
            } else {
                dataPriceListSource.deletePriceList(itemId)
                selectedIds.remove(itemId)
                deletedCount++
            }
        }

        dataPriceListSource.close()
        dataSubscriptionPointSource.close()

        onLoadData()
        setAdapter()

        if (blockedCount > 0) {
            PriceListDeleteBlockedDialogFragment.newInstance(totalTed, totalFak, totalMon)
                .show(requireActivity().supportFragmentManager, "priceListDeleteBlockedDialog")
            val deletedPart = resources.getQuantityString(
                R.plurals.deleted_pricelists_count,
                deletedCount,
                deletedCount
            )
            val blockedPart = resources.getQuantityString(
                R.plurals.blocked_pricelists_count,
                blockedCount,
                blockedCount
            )
            Toast.makeText(
                requireContext(),
                "$deletedPart $blockedPart",
                Toast.LENGTH_LONG
            ).show()
        } else if (deletedCount > 0) {
            Toast.makeText(
                requireContext(),
                getString(R.string.deleted_pricelists_success, deletedCount),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    /**
     * Zobrazí nebo aktualizuje detail ceníku [PriceListDetailFragment] v rozvržení pro režim na šířku (landscape).
     *
     * @param showAfterRotation Zda se má provést obnova detailu po otočení obrazovky
     */
    private fun showDetailPriceFragment(showAfterRotation: Boolean) {
        val existing =
            childFragmentManager.findFragmentById(R.id.fl_price_list_right) as? PriceListDetailFragment
        if (showAfterRotation && existing != null && !DetectScreenMode.isLandscape(requireActivity())) {
            childFragmentManager.beginTransaction().remove(existing).commit()
            idFragment = 0
            return
        }
        if (DetectScreenMode.isLandscape(requireActivity())) {
            val shouldShowDetail =
                idSelectedPriceList > 0 && (!isSelectionModeActive || isSingleSelectPicker)
            if (shouldShowDetail) {
                if (existing == null || !existing.isAdded || existing.view == null) {
                    val fragment = PriceListDetailFragment.newInstance(idSelectedPriceList, true)
                    childFragmentManager.beginTransaction()
                        .replace(R.id.fl_price_list_right, fragment)
                        .commit()
                    idFragment = R.id.fl_price_list_right
                } else {
                    existing.loadPrice(idSelectedPriceList)
                }
            } else if (existing != null) {
                childFragmentManager.beginTransaction().remove(existing).commit()
                idFragment = 0
            }
        }
    }

    /**
     * Řídí viditelnost tlačítka Zpět a plovoucího tlačítka FAB podle režimu výběru.
     */
    private fun btnShowBack() {
        btnBack.visibility = View.GONE
        if (showSelectItem) {
            fab.visibility = View.GONE
        }
    }

    /**
     * Otevře fragment [PriceListAddFragment] pro ruční zadání nového ceníku.
     */
    private fun addNewPriceList() {
        val priceListAddFragment = PriceListAddFragment.newInstance()
        FragmentChange.replace(
            requireActivity(),
            priceListAddFragment,
            FragmentChange.Transaction.MOVE,
            true
        )
    }

    /**
     * Zobrazí nebo skryje překryvnou vrstvu s indikátorem průběhu a aplikuje rozostření (blur) na pozadí (API 31+).
     *
     * @param show Zda zobrazit indikátor průběhu
     * @param taskText Text popisující právě prováděný úkon
     */
    private fun showProgressOverlay(show: Boolean, taskText: String = "") {
        if (!isAdded || !::overlayPdfProgress.isInitialized) return
        if (show) {
            overlayPdfProgress.visibility = View.VISIBLE
            tvPdfProgressTask.text = if (pdfBatchTotal > 1) {
                val completed = pdfBatchTotal - pendingPdfUris.size
                getString(
                    R.string.pdf_import_batch_progress,
                    completed,
                    pdfBatchTotal
                ) + "\n" + taskText
            } else {
                taskText
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val blurEffect = RenderEffect.createBlurEffect(15f, 15f, Shader.TileMode.CLAMP)
                if (::rv.isInitialized) rv.setRenderEffect(blurEffect)
                if (::cardTopInfo.isInitialized) cardTopInfo.setRenderEffect(blurEffect)
            }
        } else {
            overlayPdfProgress.visibility = View.GONE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (::rv.isInitialized) rv.setRenderEffect(null)
                if (::cardTopInfo.isInitialized) cardTopInfo.setRenderEffect(null)
            }
        }
    }

    private fun stopPdfImportBatch() {
        pendingPdfUris.clear()
        pdfBatchTotal = 0
    }

    /**
     * Načte první čekající PDF. Po potvrzení nebo přeskočení jeho sazeb se seznam obnoví
     * a pokračuje dalším souborem. Při obnově obrazovky zůstane rozpracované PDF ve frontě.
     */
    private fun processNextPdf() {
        if (pdfImportJob?.isActive == true) return
        val uri = pendingPdfUris.firstOrNull()
        if (uri == null) {
            if (pdfBatchTotal > 1) {
                Toast.makeText(
                    requireContext(),
                    getString(R.string.pdf_import_batch_progress, pdfBatchTotal, pdfBatchTotal),
                    Toast.LENGTH_SHORT
                ).show()
                pdfBatchTotal = 0
            }
            return
        }

        showProgressOverlay(true, getString(R.string.pdf_import_task_extracting))
        val owner = viewLifecycleOwner
        val context = requireContext().applicationContext
        pdfImportJob = owner.lifecycleScope.launch {
            val parsed = try {
                val pdfText = withContext(Dispatchers.IO) {
                    PdfParserUtils.extractTextFromPdf(context, uri)
                }
                showProgressOverlay(true, getString(R.string.pdf_import_task_parsing))
                withContext(Dispatchers.IO) {
                    val supplier = PdfParserFactory.detectSupplierId(pdfText)
                    val prices = if (supplier != null) {
                        PdfParserFactory.parsePdf(context, pdfText)
                    } else {
                        emptyList()
                    }
                    supplier to prices
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chyba při čtení PDF", e)
                null
            }

            owner.lifecycle.withResumed {
                val completed = (pdfBatchTotal - pendingPdfUris.size).coerceAtLeast(0)
                pendingPdfUris.removeAt(0)
                showProgressOverlay(false)
                val supplier = parsed?.first
                val prices = parsed?.second.orEmpty()
                if (prices.any { it.priceVT > 0 || it.priceNT > 0 || it.monthlyPayment > 0 }) {
                    FragmentChange.replace(
                        requireActivity(),
                        PdfImportSelectionFragment.newInstance(prices, completed, pdfBatchTotal),
                        FragmentChange.Transaction.MOVE,
                        true
                    )
                } else {
                    val failureReason = when {
                        parsed == null -> PdfImportErrorDialogFragment.FailureReason.READ_FAILED
                        supplier == null -> PdfImportErrorDialogFragment.FailureReason.UNKNOWN_SUPPLIER
                        else -> PdfImportErrorDialogFragment.FailureReason.KNOWN_SUPPLIER_PARSE_FAILED
                    }
                    PdfImportErrorDialogFragment.newInstance(
                        failureReason,
                        supplier,
                        completed,
                        pdfBatchTotal
                    )
                        .show(childFragmentManager, PdfImportErrorDialogFragment.TAG)
                }
            }
        }
    }

    /**
     * Otevře obrazovku nápovědy podporovaných formátů PDF ceníků.
     *
     * @param highlightSupplierId Volitelný identifikátor dodavatele, na kterého se má seznam posunout
     */
    private fun openSupportedPriceLists(highlightSupplierId: String? = null) {
        val supportedFragment = SupportedPriceListsFragment.newInstance(highlightSupplierId)
        FragmentChange.replace(
            requireActivity(),
            supportedFragment,
            FragmentChange.Transaction.MOVE,
            true
        )
    }

    /**
     * Zobrazí nabídku pro přidání ceníku (ručně, z PDF nebo nápovědu podporovaných PDF) při kliknutí na plovoucí tlačítko FAB.
     *
     * @param view Náhledový prvek (FAB), ke kterému se nabídka ukotví
     */
    private fun showAddPriceListMenu(view: View) {
        val popupMenu = PopupMenu(
            ContextThemeWrapper(requireContext(), R.style.Theme_Odecty_PopupOverlay),
            view
        )
        popupMenu.menuInflater.inflate(R.menu.menu_add_pricelist_fab, popupMenu.menu)
        popupMenu.setForceShowIcon(true)
        popupMenu.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.menu_action_add_pricelist -> {
                    addNewPriceList()
                    true
                }

                R.id.menu_action_add_pdf_pricelist -> {
                    startPdfImport()
                    true
                }

                R.id.menu_action_supported_pricelists -> {
                    openSupportedPriceLists()
                    true
                }

                else -> false
            }
        }
        popupMenu.show()
    }

    /**
     * Zkontroluje, zda se má zobrazit varovný dialog před importem PDF ceníku.
     * Pokud ano, zobrazí [PdfWarningDialogFragment]. Pokud ne, spustí výběr PDF.
     */
    private fun startPdfImport() {
        if (pendingPdfUris.isNotEmpty() || pdfImportJob?.isActive == true) return

        val shp = ShPPriceList(requireContext())
        val deferredUntil = shp.get(ShPPriceList.PDF_WARNING_DEFERRED_UNTIL, 0L)
        val now = System.currentTimeMillis()

        if (now < deferredUntil) {
            pdfPickerLauncher.launch("application/pdf")
        } else {
            val dialog = PdfWarningDialogFragment.newInstance()
            dialog.show(childFragmentManager, PdfWarningDialogFragment.TAG)
        }
    }
}
