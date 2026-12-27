package cz.xlisto.elektrodroid.modules.invoice;


import static cz.xlisto.elektrodroid.models.PriceListModel.NEW_POZE_YEAR;

import android.content.res.Configuration;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.text.HtmlCompat;
import androidx.core.view.MenuHost;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;

import cz.xlisto.elektrodroid.R;
import cz.xlisto.elektrodroid.databaze.DataInvoiceSource;
import cz.xlisto.elektrodroid.databaze.DataMonthlyReadingSource;
import cz.xlisto.elektrodroid.databaze.DataPriceListSource;
import cz.xlisto.elektrodroid.databaze.DataSubscriptionPointSource;
import cz.xlisto.elektrodroid.dialogs.InvoiceCreateDialogFragment;
import cz.xlisto.elektrodroid.dialogs.InvoiceCutDialogFragment;
import cz.xlisto.elektrodroid.dialogs.InvoiceJoinDialogFragment;
import cz.xlisto.elektrodroid.dialogs.SettingsInvoiceDialogFragment;
import cz.xlisto.elektrodroid.modules.settings.SettingsFragment;
import cz.xlisto.elektrodroid.dialogs.YesNoDialogFragment;
import cz.xlisto.elektrodroid.models.InvoiceModel;
import cz.xlisto.elektrodroid.models.MonthlyReadingModel;
import cz.xlisto.elektrodroid.models.PaymentModel;
import cz.xlisto.elektrodroid.models.PozeModel;
import cz.xlisto.elektrodroid.models.PriceListModel;
import cz.xlisto.elektrodroid.models.PriceListRegulBuilder;
import cz.xlisto.elektrodroid.models.SubscriptionPointModel;
import cz.xlisto.elektrodroid.ownview.ViewHelper;
import cz.xlisto.elektrodroid.MainActivity;
import cz.xlisto.elektrodroid.ui.OnPaddingChangeListener;
import cz.xlisto.elektrodroid.utils.BalanceStatusUiHelper;
import cz.xlisto.elektrodroid.shp.ShPInvoice;
import cz.xlisto.elektrodroid.utils.Calculation;
import cz.xlisto.elektrodroid.utils.DifferenceDate;
import cz.xlisto.elektrodroid.utils.FragmentChange;
import cz.xlisto.elektrodroid.utils.SubscriptionPoint;
import cz.xlisto.elektrodroid.utils.UIHelper;


/**
 * Fragment zobrazení jednotlivých záznamů ve faktuře
 * Xlisto 04.02.2023 10:52
 */
public class InvoiceFragment extends Fragment implements OnPaddingChangeListener {

    private static final String ID_FAK = "idFak";
    private static final String TABLE_FAK = "tableFak";
    private static final String TABLE_NOW = "tableNow";
    private static final String TABLE_PAY = "tablePay";
    private static final String TABLE_READ = "tableRead";
    private static final String POSITION = "position";
    private static final String STATE_TOTAL_PANEL_EXPANDED = "stateTotalPanelExpanded";
    private String tableRead, tableFAK, tableNOW, tablePAY, table;
    private long idFak;
    private RecyclerView rv;
    private TextView tvTotal, tvDiscount;
    private TextView tvBalanceStatus;
    public int showTypeTotalPrice = 0;
    private int position;
    private double[] totalPrice;
    private double advanceCoverageBalance;
    private double discountWithTax;
    private ShPInvoice shPInvoice;
    private SubscriptionPointModel subscriptionPoint;
    private ArrayList<InvoiceModel> invoices;
    private PozeModel poze;
    private InvoiceAdapter invoiceAdapter;
    boolean showCheckBoxSelect;
    private Button btnCreateInvoice;
    private FloatingActionButton fab;
    private MenuItem addMenuItem;
    private InvoiceViewModel viewModel;
    private LinearLayout lnInvoiceBottomPanel;
    private LinearLayout lnInvoiceTotalCard, lnInvoiceTotalOptions;
    private boolean isTotalPanelExpanded;
    private boolean isTotalCardAnimating;


    /**
     * Aktualizuje viditelnost položek menu podle aktuálního režimu výběru.
     *
     * @param menu instance menu horní lišty
     */
    private void updateMenuVisibility(@NonNull Menu menu) {
        MenuItem selectItem = menu.findItem(R.id.menu_invoice_item_select);
        MenuItem cancelSelectionItem = menu.findItem(R.id.menu_invoice_item_cancel_selection);
        MenuItem addInvoiceItem = menu.findItem(R.id.menu_invoice_item_add_invoice);
        addMenuItem = menu.findItem(R.id.menu_action_add_item_invoice);
        boolean showSelectionMenu = idFak == -1L;
        boolean multiselectEnabled = showSelectionMenu && showCheckBoxSelect;
        if (selectItem != null) {
            selectItem.setVisible(showSelectionMenu && !multiselectEnabled);
        }
        if (cancelSelectionItem != null) {
            cancelSelectionItem.setVisible(multiselectEnabled);
        }
        if (addInvoiceItem != null) {
            addInvoiceItem.setVisible(false);
        }
        UIHelper.showButtons(null, fab, addMenuItem, requireActivity(), true);
    }


    /**
     * Vyvolá překreslení položek menu v aktivitě.
     */
    private void invalidateInvoiceMenu() {
        (requireActivity()).invalidateMenu();
    }


    /**
     * Zapne nebo vypne režim hromadného výběru položek faktury.
     *
     * @param enabled {@code true} pro zapnutí výběru, jinak {@code false}
     */
    private void setMultiSelectMode(boolean enabled) {
        showCheckBoxSelect = enabled;
        if (!enabled) {
            clearInvoiceSelection();
        }
        viewModel.setShowCheckBoxSelect(showCheckBoxSelect);
        setShowAddButtonAddItemInvoice();
    }


    /**
     * Zruší výběr všech položek faktury a vyčistí stavy checkboxů ve ViewModelu.
     */
    private void clearInvoiceSelection() {
        if (invoices != null) {
            for (InvoiceModel invoice : invoices) {
                invoice.setSelected(false);
            }
        }
        viewModel.clearCheckBoxStates();
    }


    /**
     * Otevře dialog pro vytvoření nové faktury z vybraných položek.
     */
    private void showCreateInvoiceDialog() {
        InvoiceCreateDialogFragment invoiceCreateDialogFragment = InvoiceCreateDialogFragment.newInstance();
        invoiceCreateDialogFragment.show(requireActivity().getSupportFragmentManager(), InvoiceCreateDialogFragment.TAG);
    }


    /**
     * Vytvoří novou instanci InvoiceFragment s danými parametry.
     *
     * @param tableFak  Název tabulky faktur
     * @param tableNow  Název tabulky aktuálních záznamů
     * @param tablePay  Název tabulky plateb
     * @param tableRead Název tabulky odečtů
     * @param idFak     ID faktury
     * @param position  Pozice záznamu
     * @return Nová instance InvoiceFragment
     */
    public static InvoiceFragment newInstance(String tableFak, String tableNow, String tablePay, String tableRead, long idFak, int position) {
        InvoiceFragment invoiceFragment = new InvoiceFragment();
        Bundle bundle = new Bundle();
        bundle.putLong(ID_FAK, idFak);
        bundle.putString(TABLE_FAK, tableFak);
        bundle.putString(TABLE_NOW, tableNow);
        bundle.putString(TABLE_PAY, tablePay);
        bundle.putString(TABLE_READ, tableRead);
        bundle.putInt(POSITION, position);
        invoiceFragment.setArguments(bundle);
        return invoiceFragment;
    }


    /**
     * Načte argumenty fragmentu a inicializuje ViewModel.
     *
     * @param savedInstanceState uložený stav instance (může být null)
     */
    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        viewModel = new ViewModelProvider(this).get(InvoiceViewModel.class);
        showCheckBoxSelect = false;

        if (getArguments() != null) {
            tableFAK = getArguments().getString(TABLE_FAK);
            tableNOW = getArguments().getString(TABLE_NOW);
            tablePAY = getArguments().getString(TABLE_PAY);
            tableRead = getArguments().getString(TABLE_READ);
            idFak = getArguments().getLong(ID_FAK);
            position = getArguments().getInt(POSITION);

        }

        viewModel.setIdFak(idFak);
        viewModel.setPosition(position);

        table = tableFAK;
        if (idFak == -1L) {
            table = tableNOW;
        }
    }


    /**
     * Vytvoří root View fragmentu a registruje položky horního menu.
     *
     * @param inflater           inflater pro vytvoření layoutu
     * @param container          rodičovský kontejner
     * @param savedInstanceState uložený stav instance (může být null)
     * @return kořenový View fragmentu
     */
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {

        MenuHost menuHost = requireActivity();
        menuHost.addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menuInflater.inflate(R.menu.menu_invoice, menu);
                updateMenuVisibility(menu);
            }


            @Override
            public void onPrepareMenu(@NonNull Menu menu) {
                updateMenuVisibility(menu);
            }


            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                if (menuItem.getItemId() == R.id.menu_action_add_item_invoice) {
                    showAddInvoice();
                    return true;
                }
                if (menuItem.getItemId() == R.id.menu_invoice_item_settings) {
                    SettingsInvoiceDialogFragment.newInstance().show(requireActivity().getSupportFragmentManager(), SettingsInvoiceDialogFragment.TAG);
                    return true;
                }
                if (menuItem.getItemId() == R.id.menu_invoice_item_select) {
                    setMultiSelectMode(true);
                    return true;
                }
                if (menuItem.getItemId() == R.id.menu_invoice_item_cancel_selection) {
                    setMultiSelectMode(false);
                    return true;
                }
                if (menuItem.getItemId() == R.id.menu_invoice_item_add_invoice) {
                    showCreateInvoiceDialog();
                    return true;
                }
                return false;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);

        return inflater.inflate(R.layout.fragment_invoice, container, false);
    }


    /**
     * Inicializuje UI prvky, posluchače výsledků fragmentů a observéry ViewModelu.
     *
     * @param view               kořenový view fragmentu
     * @param savedInstanceState uložený stav instance (může být null)
     */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        rv = view.findViewById(R.id.recycleViewInvoice);
        fab = view.findViewById(R.id.fab);
        btnCreateInvoice = view.findViewById(R.id.btnCreateInvoice);
        tvTotal = view.findViewById(R.id.tvTotal);
        tvDiscount = view.findViewById(R.id.tvDiscountInvoice);
        tvBalanceStatus = view.findViewById(R.id.tvBalanceStatus);
        lnInvoiceBottomPanel = view.findViewById(R.id.lnInvoiceBottomPanel);
        lnInvoiceTotalCard = view.findViewById(R.id.lnInvoiceTotalCard);
        lnInvoiceTotalOptions = view.findViewById(R.id.lnInvoiceTotalOptions);
        if (savedInstanceState != null) {
            isTotalPanelExpanded = savedInstanceState.getBoolean(STATE_TOTAL_PANEL_EXPANDED, false);
        }
        fab.setOnClickListener(v -> showAddInvoice());
        btnCreateInvoice.setOnClickListener(v -> showCreateInvoiceDialog());
        tvTotal.setOnClickListener(v -> toggleTotalCard());

        if (idFak == -1L) {
            btnCreateInvoice.setVisibility(View.GONE);
        }

        //posluchač na změnu počtu záznamů ve faktuře - spojení záznamů
        requireActivity().getSupportFragmentManager().setFragmentResultListener(
                InvoiceJoinDialogFragment.RESULT_JOIN_DIALOG_FRAGMENT,
                this,
                (requestKey, result) -> {
                    if (result.getBoolean(InvoiceJoinDialogFragment.RESULT)) {
                        loadInvoice();
                        invoiceAdapter.setUpdateJoin(invoices, position);
                    }
                });

        //posluchač na změnu počtu záznamů ve faktuře - rozdělení záznamů
        requireActivity().getSupportFragmentManager().setFragmentResultListener(
                InvoiceCutDialogFragment.RESULT_CUT_DIALOG_FRAGMENT,
                this,
                (requestKey, result) -> {
                    if (result.getBoolean(InvoiceCutDialogFragment.RESULT)) {
                        loadInvoice();
                        invoiceAdapter.setUpdateCut(invoices, position);
                    }
                });

        //posluchač na odstranění záznamu ve faktuře
        requireActivity().getSupportFragmentManager().setFragmentResultListener(
                InvoiceAdapter.INVOICE_ADAPTER_DELETE_INVOICE,
                this,
                (requestKey, result) -> {
                    if (result.getBoolean(YesNoDialogFragment.RESULT)) {
                        invoiceAdapter.deleteItem();
                    }
                });

        //posluchač na vytvoření nové faktury zw záznamů v období bez faktury
        requireActivity().getSupportFragmentManager().setFragmentResultListener(
                InvoiceCreateDialogFragment.RESULT_CREATE_DIALOG_FRAGMENT,
                this,
                (requestKey, result) -> {
                    if (result.getBoolean(InvoiceCreateDialogFragment.RESULT)) {
                        createInvoice(result.getString(InvoiceCreateDialogFragment.NUMBER, "0"));
                    }
                });

        //posluchač na změnu nastavení automatického generování faktury
        requireActivity().getSupportFragmentManager().setFragmentResultListener(
                SettingsInvoiceDialogFragment.FLAG_RESULT_DIALOG_FRAGMENT,
                this,
                (requestKey, result) -> {
                    if (result.getBoolean(SettingsInvoiceDialogFragment.RESULT) && invoiceAdapter != null) {
                        invoiceAdapter.resetButtons();
                    }
                });

        //posluchač zavření dialogová okna nastavení
        requireActivity().getSupportFragmentManager().setFragmentResultListener(SettingsFragment.FLAG_UPDATE_SETTINGS_FOR_FRAGMENT, this,
                (requestKey, bundle) -> setShowAddButtonAddItemInvoice()
        );

        // Pozoruje změny identifikátoru faktury a aktualizuje proměnnou idFak
        viewModel.getIdFak().observe(getViewLifecycleOwner(), id -> idFak = id);
        // Pozoruje změny pozice a aktualizuje proměnnou position
        viewModel.getPosition().observe(getViewLifecycleOwner(), pos -> position = pos);
        // Pozoruje změny stavu zobrazení zaškrtávacího políčka a aktualizuje proměnnou showCheckBoxSelect
        viewModel.getShowCheckBoxSelect().observe(getViewLifecycleOwner(), show -> {
            showCheckBoxSelect = Boolean.TRUE.equals(show);
            setShowAddButtonAddItemInvoice();
        });
    }


    /**
     * Načte data faktury při návratu do popředí a obnoví zobrazení seznamu i souhrnů.
     */
    @Override
    public void onResume() {
        super.onResume();
        rv.setAdapter(null);
        shPInvoice = new ShPInvoice(requireContext());
        showTypeTotalPrice = shPInvoice.get(ShPInvoice.SHOW_TYPE_TOTAL_PRICE, 0);
        loadInvoice();
        setRecyclerView();
        setTotalTextView();
        setShowAddButtonAddItemInvoice();
        updateRecyclerViewPadding();
    }


    public void updateRecyclerViewPadding() {
        if (!isAdded()) return;
        if (getActivity() instanceof MainActivity mainAct) {
            float density = getResources().getDisplayMetrics().density;
            int bottomPaddingPx = mainAct.isNavRail()
                    ? mainAct.getEffectiveNavBarInsetBottom() + (int) (16 * density)
                    : mainAct.getEffectiveNavBarInsetBottom() + (int) (112 * density);

            if (getView() != null) {
                getView().setAlpha(1.0f);
                getView().setPadding(0, 0, 0, 0);
            }

            if (tvTotal != null) {
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) tvTotal.getLayoutParams();
                if (lp != null && lp.bottomMargin != bottomPaddingPx) {
                    lp.bottomMargin = bottomPaddingPx;
                    tvTotal.setLayoutParams(lp);
                }
            }

            if (rv != null) {
                rv.setClipToPadding(false);
                rv.setPadding((int) (5 * density), (int) (4 * density), (int) (5 * density), (int) (4 * density));
            }
            UIHelper.updateFabPosition(fab, getActivity());
        }
    }


    @Override
    public void onPaddingChanged() {
        updateRecyclerViewPadding();
    }


    /**
     * Uvolní adaptér RecyclerView při přechodu fragmentu do pozadí.
     */
    @Override
    public void onPause() {
        super.onPause();
        rv.setAdapter(null);
    }


    /**
     * Uloží stav panelu souhrnu při změně konfigurace.
     *
     * @param outState bundle pro uložení stavu
     */
    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_TOTAL_PANEL_EXPANDED, isTotalPanelExpanded);
    }


    /**
     * Načte záznamy ve faktuře
     */
    private void loadInvoice() {
        subscriptionPoint = SubscriptionPoint.load(requireActivity());
        if (subscriptionPoint == null) {
            invoices = new ArrayList<>();
            poze = null;
            totalPrice = null;
            discountWithTax = 0.0;
            return;
        }
        DataInvoiceSource dataInvoiceSource = new DataInvoiceSource(requireActivity());
        dataInvoiceSource.open();
        try {
            //zkontroluje zda existuje záznam v tabulce NOW, pokud ne, vytvoří prázdný záznam
            checkInvoiceItem(dataInvoiceSource);
            invoices = dataInvoiceSource.loadInvoices(idFak, table);
            discountWithTax = dataInvoiceSource.sumDiscountWithTax(idFak, tablePAY);
        } finally {
            dataInvoiceSource.close();
        }
        poze = Calculation.getPoze(invoices, subscriptionPoint.getCountPhaze(), subscriptionPoint.getPhaze(), requireActivity());
        totalPrice = calculationTotalInvoice(invoices, subscriptionPoint, poze);
        PaymentModel.getDiscountDPHText(discountWithTax, tvDiscount);
        showButtons(idFak == -1L);
        updateBalanceStatus();
    }


    /**
     * Vytvoří novou fakturu z vybraných záznamů v období bez faktury
     */
    private void createInvoice(String number) {
        if (subscriptionPoint == null || invoices == null) {
            return;
        }
        //vytvoří nový záznam v seznamu faktur
        DataInvoiceSource dataInvoiceSource = new DataInvoiceSource(requireContext());
        DataSubscriptionPointSource dataSubscriptionPointSource = new DataSubscriptionPointSource(requireActivity());
        dataInvoiceSource.open();
        dataSubscriptionPointSource.open();
        try {
            long idFak = dataInvoiceSource.insertInvoiceList(number, subscriptionPoint.getId());
            for (int i = 0; i < invoices.size(); i++) {
                InvoiceModel invoice = invoices.get(i);
                if (invoice.isSelected()) {
                    invoice.setIdInvoice(idFak);
                    dataInvoiceSource.insertInvoice(tableFAK, invoice);
                    dataInvoiceSource.deleteInvoice(tableNOW, invoice.getId());
                    dataSubscriptionPointSource.changeInvoicePayment(idFak, tablePAY, invoice);
                }
            }
            checkInvoiceItem(dataInvoiceSource);
        } finally {
            dataInvoiceSource.close();
            dataSubscriptionPointSource.close();
        }
        DataMonthlyReadingSource dataMonthlyReadingSource = new DataMonthlyReadingSource(requireContext());
        dataMonthlyReadingSource.open();
        MonthlyReadingModel monthlyReading;
        try {
            monthlyReading = dataMonthlyReadingSource.loadLastMonthlyReadingByDate(tableRead);
        } finally {
            dataMonthlyReadingSource.close();
        }
        WithOutInvoiceService.editFirstItemInInvoice(requireContext());
        WithOutInvoiceService.editLastItemInInvoice(requireContext(), tableNOW, tableFAK, monthlyReading);
        onResume();
    }


    /**
     * Zkontroluje zda existuje záznam v tabulce se záznamy pro období bez faktur, pokud ne, vytvoří prázdný záznam.
     * Spouštět se musí s otevřenou databází.
     *
     * @param datasource DataInvoiceSource
     */
    private void checkInvoiceItem(DataInvoiceSource datasource) {
        boolean exists = datasource.checkInvoiceExists(tableNOW);
        if (!exists) {
            datasource.insertFirstRecordWithoutInvoice(tableNOW);
        }
    }


    /**
     * Nastaví na RecyclerView adaptér, zajistí animaci při vytváření
     */
    public void setRecyclerView() {
        if (subscriptionPoint == null || poze == null || invoices == null) {
            rv.setAdapter(null);
            return;
        }
        rv.setHasFixedSize(true);
        rv.setLayoutManager(new LinearLayoutManager(requireActivity()));
        DefaultItemAnimator itemAnimator = new DefaultItemAnimator();
        itemAnimator.setAddDuration(320);
        itemAnimator.setRemoveDuration(220);
        itemAnimator.setMoveDuration(240);
        itemAnimator.setChangeDuration(180);
        rv.setItemAnimator(itemAnimator);
        invoiceAdapter = new InvoiceAdapter(requireActivity(), invoices, table, subscriptionPoint, poze.getTypePoze(), rv, viewModel);
        invoiceAdapter.setShowCheckBoxSelect(showCheckBoxSelect);
        rv.setAdapter(invoiceAdapter);
    }


    /**
     * Provede výpočet cen všech položek ve faktuře
     *
     * @param invoices          seznam položek ve faktuře
     * @param subscriptionPoint nastavení odběrného místa
     */
    private double[] calculationTotalInvoice(ArrayList<InvoiceModel> invoices, SubscriptionPointModel subscriptionPoint, PozeModel poze) {
        DataInvoiceSource dataInvoiceSource = new DataInvoiceSource(requireActivity());
        dataInvoiceSource.open();
        double payment = dataInvoiceSource.sumPayment(idFak, tablePAY); //platby
        double advancePaymentsOnly = dataInvoiceSource.sumAdvancePaymentsOnly(idFak, tablePAY); // pouze zálohy bez doplatku/přeplatku
        //dataInvoiceSource.close();
        double[] priceTotal = new double[4];
        double total = 0, totalDPH = 0;
        double totalVt = 0, totalNT = 0;
        double totalPriceVt, totalPriceNt, totalPayment, totalPoze, totalOtherServices = 0;
        for (int i = 0; i < invoices.size(); i++) {
            InvoiceModel invoice = invoices.get(i);
            PriceListModel priceList = getPriceList(invoice);
            if (priceList == null) {
                priceList = new PriceListModel();
            }
            //nastavení regulovaného ceníku
            PriceListRegulBuilder priceListRegulBuilder = new PriceListRegulBuilder(priceList, invoice);
            PriceListModel regulPriceList = priceListRegulBuilder.getRegulPriceList();
            String dateOf = ViewHelper.convertLongToDate(invoice.getDateFrom());
            String dateTo = ViewHelper.convertLongToDate(invoice.getDateTo());
            double differentDate = Calculation.differentMonth(dateOf, dateTo, DifferenceDate.TypeDate.INVOICE);
            double[] price = Calculation.calculatePriceWithoutPozeMwH(regulPriceList, subscriptionPoint);
            double vt = (invoice.getVtEnd() - invoice.getVtStart()) / 1000;
            double nt = (invoice.getNtEnd() - invoice.getNtStart()) / 1000;
            double ntVt = nt + vt;
            totalVt += vt;
            totalNT += nt;
            price[0] *= vt;
            price[1] *= nt;
            price[2] *= differentDate;
            //TODO předělat objekt POZE, aby obsahoval tuto podmínku, stejná je v Calculation, možná komplet výpočet přesunout do Calculation
            //poze počítá podle typu, který se vybere podle celkové spotřeby na faktuře
            if (poze.getTypePoze() == PozeModel.TypePoze.POZE2) {
                if (priceList.getValidityYear() < NEW_POZE_YEAR) {
                    price[3] = ntVt * regulPriceList.getOze();//poze dle spotřeby starší ceník
                } else {
                    price[3] = ntVt * regulPriceList.getPoze2();//poze dle spotřeby novější ceník
                    // Pokud je rok platnosti ceníku 2026 nebo 2027, použijeme alternativní sazbu POZE1
                    // (speciální přechodné pravidlo pro roky 2026 a 2027), proto přepíšeme hodnotu.
                    if (Calculation.isZeroPozeYear(priceList.getValidityYear()))
                        price[3] = ntVt * regulPriceList.getPoze1();
                }
            } else {
                price[3] = subscriptionPoint.getCountPhaze() * subscriptionPoint.getPhaze() * differentDate * regulPriceList.getPoze1();//poze dle jističe
            }
            double otherServices = (invoice.getOtherServices() * differentDate);
            totalOtherServices += otherServices;
            for (int j = 0; j < priceTotal.length; j++) {
                priceTotal[j] += price[j];
                total += price[j];
                totalDPH += price[j] + (price[j] * priceList.getVat() / 100);
            }
            total += otherServices;
            totalDPH += otherServices + (otherServices * priceList.getVat() / 100);
            // Slevy se aplikují jednorázově na posledním průchodu smyčky (nezávisle na datu slevy)
            if (i == invoices.size() - 1) {
                double discountWithoutTax = dataInvoiceSource.sumDiscountWithoutTax(idFak, tablePAY); // sleva bez DPH - odečte se z ceny bez DPH (pak se přičte DPH)
                double discountWithTaxInTotal = dataInvoiceSource.sumDiscountWithTaxInTotal(idFak, tablePAY); // sleva s DPH - odečte se přímo z ceny s DPH
                total -= discountWithoutTax;
                totalDPH -= discountWithoutTax + (discountWithoutTax * priceList.getVat() / 100) + discountWithTaxInTotal;
            }
        }
        dataInvoiceSource.close();
        totalPriceVt = priceTotal[0];
        totalPriceNt = priceTotal[1];
        totalPayment = priceTotal[2];
        totalPoze = priceTotal[3];
        double totalWithTax = totalDPH - discountWithTax;
        advanceCoverageBalance = advancePaymentsOnly - totalWithTax;
        return new double[]{totalVt, totalNT, (totalNT + totalVt), totalPriceVt, totalPriceNt,
                totalPayment, totalPoze, totalOtherServices, total, totalWithTax, payment, payment - totalDPH + discountWithTax};
    }


    /**
     * Načte ceník podle id uložený ve faktuře
     *
     * @param invoice Objekt faktury
     * @return Objekt ceníku
     */
    private PriceListModel getPriceList(InvoiceModel invoice) {
        DataPriceListSource dataPriceListSource = new DataPriceListSource(requireActivity());
        dataPriceListSource.open();
        PriceListModel priceList = dataPriceListSource.readPrice(invoice.getIdPriceList());
        dataPriceListSource.close();
        return priceList;
    }


    /**
     * Nastaví textview s celkovou cenou.
     * Zobrazuje různé typy celkových cen na základě hodnoty showTypeTotalPrice.
     * Pokud jsou některé hodnoty nulové, přeskočí jejich zobrazení.
     */
    private void setTotalTextView() {
        updateTotalHeader();
        populateTotalCard();
        updateBalanceStatus();
        applyTotalCardState();
    }


    /**
     * Zobrazí informace o tom, zda zálohy pokryly spotřebu faktury.
     * Pro vykreslení textu i pozadí používá sdílený helper,
     * aby byl stavový widget stejný jako v dalších modulech.
     */
    private void updateBalanceStatus() {
        if (tvBalanceStatus == null || totalPrice == null || totalPrice.length <= 11) {
            return;
        }

        BalanceStatusUiHelper.showBalanceStatus(
                tvBalanceStatus,
                requireContext(),
                advanceCoverageBalance,
                R.string.invoice_balance_overpayment,
                R.string.invoice_balance_underpayment,
                R.string.invoice_balance_balanced
        );
    }


    /**
     * Přepíná viditelnost checkboxů pro výběr položek faktury a tlačítka pro vytvoření nové faktury.
     * Pokud je aktuální ID faktury -1L, znamená to, že uživatel prohlíží období bez faktury,
     * a metoda zobrazí checkboxy pro výběr položek k vytvoření nové faktury.
     * Jinak skryje checkboxy a zobrazí fragment pro přidání nové položky faktury.
     */
    private void showAddInvoice() {
        if (idFak == -1L) {
            return;
        }
        btnCreateInvoice.setVisibility(View.GONE);
        showCheckBoxSelect = false;
        //přidání záznamu do faktury
        InvoiceAddFragment invoiceAddFragment = InvoiceAddFragment.newInstance(table, idFak);
        FragmentChange.replace(requireActivity(), invoiceAddFragment, FragmentChange.Transaction.MOVE, true);
    }


    /**
     * Nastaví viditelnost tlačítka pro přidání položky faktury a tlačítka pro vytvoření nové faktury.
     * Pokud je aktuální ID faktury -1L, zobrazí checkboxy pro výběr položek k vytvoření nové faktury.
     * Jinak skryje checkboxy a zobrazí fragment pro přidání nové položky faktury.
     */
    private void setShowAddButtonAddItemInvoice() {
        if (idFak == -1L) {
            fab.setVisibility(View.GONE);
            btnCreateInvoice.setVisibility(View.GONE);
            if (addMenuItem != null) {
                addMenuItem.setVisible(false);
            }
            if (invoiceAdapter != null) {
                invoiceAdapter.setShowCheckBoxSelect(showCheckBoxSelect);
            }
            invalidateInvoiceMenu();
            return;
        }
        btnCreateInvoice.setVisibility(View.GONE);
        UIHelper.showButtons(null, fab, addMenuItem, requireActivity(), true);
    }


    /**
     * Zobrazí nebo skryje tlačítka na základě toho, zda uživatel prohlíží fakturu nebo období bez faktury.
     *
     * @param isInvoiceTED Boolean hodnota indikující, zda uživatel prohlíží fakturu (true) nebo období bez faktury (false).
     */
    private void showButtons(boolean isInvoiceTED) {
        if (isInvoiceTED) {
            btnCreateInvoice.setVisibility(View.GONE);
            fab.setVisibility(View.GONE);
            if (addMenuItem != null) {
                addMenuItem.setVisible(false);
            }
        } else {
            UIHelper.showButtons(null, fab, addMenuItem, requireActivity(), true);
        }
    }


    /**
     * Rozbalí nebo sbalí kartu se souhrnnými údaji faktury.
     */
    private void toggleTotalCard() {
        if (isTotalCardAnimating) {
            return;
        }
        isTotalPanelExpanded = !isTotalPanelExpanded;
        updateTotalHeader();
        if (isTotalPanelExpanded) {
            populateTotalCard();
        }
        applyTotalCardState(true);
    }


    /**
     * Vybere typ souhrnného údaje, uloží jej a kartu opět sbalí.
     */
    private void selectTotalType(int type) {
        if (isTotalCardAnimating) {
            return;
        }
        showTypeTotalPrice = type;
        shPInvoice.set(ShPInvoice.SHOW_TYPE_TOTAL_PRICE, showTypeTotalPrice);
        isTotalPanelExpanded = false;
        updateTotalHeader();
        applyTotalCardState(true);
    }


    /**
     * Naplní vysouvací kartu všemi dostupnými souhrnnými informacemi faktury.
     */
    private void populateTotalCard() {
        if (lnInvoiceTotalOptions == null || totalPrice == null) {
            return;
        }
        lnInvoiceTotalOptions.removeAllViews();
        boolean twoColumns = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout row = null;
        int columnIndex = 0;
        for (int i = 0; i < totalPrice.length; i++) {
            if (!isTotalTypeAvailable(i)) {
                continue;
            }
            TextView itemView = createTotalOptionItem(i);
            if (!twoColumns) {
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
                if (lnInvoiceTotalOptions.getChildCount() > 0) {
                    params.topMargin = dpToPx(4);
                }
                itemView.setLayoutParams(params);
                lnInvoiceTotalOptions.addView(itemView);
                continue;
            }

            if (row == null || columnIndex == 0) {
                row = new LinearLayout(requireContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
                if (lnInvoiceTotalOptions.getChildCount() > 0) {
                    rowParams.topMargin = dpToPx(4);
                }
                row.setLayoutParams(rowParams);
                lnInvoiceTotalOptions.addView(row);
            }

            LinearLayout.LayoutParams itemParams = new LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    1f
            );
            if (columnIndex == 0) {
                itemParams.setMarginEnd(dpToPx(4));
            } else {
                itemParams.setMarginStart(dpToPx(4));
            }
            itemView.setLayoutParams(itemParams);
            row.addView(itemView);
            columnIndex = (columnIndex + 1) % 2;
        }

        if (twoColumns && row != null && row.getChildCount() == 1) {
            View spacer = new View(requireContext());
            spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 0, 1f));
            row.addView(spacer);
        }
    }


    /**
     * Vytvoří jednu položku souhrnu faktury.
     */
    private TextView createTotalOptionItem(int type) {
        TextView itemView = new TextView(requireContext());
        itemView.setPadding(dpToPx(12), dpToPx(10), dpToPx(12), dpToPx(10));
        String text = getTotalText(type);
        itemView.setText(HtmlCompat.fromHtml(text, HtmlCompat.FROM_HTML_MODE_LEGACY));
        itemView.setTextSize(16);
        itemView.setClickable(true);
        itemView.setFocusable(true);
        if (type == showTypeTotalPrice) {
            itemView.setBackgroundResource(R.drawable.shape_invoice_total_option_selected);
            itemView.setTypeface(itemView.getTypeface(), Typeface.BOLD);
        } else {
            itemView.setBackgroundColor(ContextCompat.getColor(requireContext(), android.R.color.transparent));
        }
        itemView.setOnClickListener(v -> selectTotalType(type));
        return itemView;
    }


    /**
     * Vrátí text pro zvolený typ souhrnného údaje.
     */
    private String getTotalText(int type) {
        return switch (type) {
            case 0 -> getResources().getString(R.string.total_vt, totalPrice[type]);
            case 1 -> getResources().getString(R.string.total_nt, totalPrice[type]);
            case 2 -> getResources().getString(R.string.total_vt_nt, totalPrice[type]);
            case 3 -> getResources().getString(R.string.price_vt, totalPrice[type]);
            case 4 -> getResources().getString(R.string.price_nt, totalPrice[type]);
            case 5 -> getResources().getString(R.string.price_fixed_salary, totalPrice[type]);
            case 6 -> getResources().getString(R.string.price_poze, totalPrice[type]);
            case 7 -> getResources().getString(R.string.price_other_services, totalPrice[type]);
            case 8 -> getResources().getString(R.string.price_without_taxes, totalPrice[type]);
            case 9 -> getResources().getString(R.string.price_with_taxes, totalPrice[type]);
            case 10 -> getResources().getString(R.string.paymented_advances, totalPrice[type]);
            case 11 -> getResources().getString(R.string.balance, totalPrice[type]);
            default -> "";
        };
    }


    /**
     * Zajistí, aby vybraný typ souhrnu vždy odpovídal dostupnému údaji.
     */
    private void normalizeShowTypeTotalPrice() {
        if (isTotalTypeAvailable(showTypeTotalPrice)) {
            return;
        }
        for (int i = 0; i < totalPrice.length; i++) {
            if (isTotalTypeAvailable(i)) {
                showTypeTotalPrice = i;
                shPInvoice.set(ShPInvoice.SHOW_TYPE_TOTAL_PRICE, showTypeTotalPrice);
                return;
            }
        }
        showTypeTotalPrice = 0;
    }


    /**
     * Určuje, zda má být daný souhrnný údaj uživateli nabídnut.
     */
    private boolean isTotalTypeAvailable(int type) {
        if (totalPrice == null || type < 0 || type >= totalPrice.length) {
            return false;
        }
        return switch (type) {
            case 1, 4 -> totalPrice[1] != 0;
            case 7 -> totalPrice[7] != 0;
            default -> true;
        };
    }


    /**
     * Převod dp na px pro dynamicky vytvářené položky panelu.
     */
    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }


    /**
     * Nastaví stav rozbalovací karty se souhrnem, volitelně s animací.
     */
    private void applyTotalCardState() {
        applyTotalCardState(false);
    }


    /**
     * Nastaví viditelnost a animaci vysouvací karty se souhrnem faktury.
     *
     * @param animate {@code true} pro animovaný přechod, jinak okamžitá změna stavu
     */
    private void applyTotalCardState(boolean animate) {
        if (lnInvoiceTotalCard == null) {
            return;
        }
        lnInvoiceTotalCard.animate().cancel();
        if (!animate) {
            lnInvoiceTotalCard.setVisibility(isTotalPanelExpanded ? View.VISIBLE : View.GONE);
            lnInvoiceTotalCard.setAlpha(isTotalPanelExpanded ? 1f : 0f);
            lnInvoiceTotalCard.setTranslationY(0f);
            isTotalCardAnimating = false;
            return;
        }

        int shift = Math.max(lnInvoiceTotalCard.getHeight(), lnInvoiceBottomPanel != null ? lnInvoiceBottomPanel.getHeight() : 0);
        if (shift <= 0) {
            shift = dpToPx(120);
        } else {
            shift += dpToPx(24);
        }

        isTotalCardAnimating = true;
        if (isTotalPanelExpanded) {
            lnInvoiceTotalCard.setVisibility(View.VISIBLE);
            lnInvoiceTotalCard.setAlpha(0f);
            lnInvoiceTotalCard.setTranslationY(shift);
            lnInvoiceTotalCard.animate()
                    .withLayer()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(420)
                    .setInterpolator(new DecelerateInterpolator())
                    .withEndAction(() -> isTotalCardAnimating = false)
                    .start();
        } else {
            lnInvoiceTotalCard.animate()
                    .withLayer()
                    .alpha(0f)
                    .translationY(shift)
                    .setDuration(300)
                    .setInterpolator(new AccelerateInterpolator())
                    .withEndAction(() -> {
                        lnInvoiceTotalCard.setVisibility(View.GONE);
                        lnInvoiceTotalCard.setTranslationY(0f);
                        isTotalCardAnimating = false;
                    })
                    .start();
        }
    }


    /**
     * Aktualizuje pouze hlavičku souhrnu bez zásahu do karty s položkami.
     */
    private void updateTotalHeader() {
        normalizeShowTypeTotalPrice();
        tvTotal.setText(HtmlCompat.fromHtml(getTotalText(showTypeTotalPrice), HtmlCompat.FROM_HTML_MODE_LEGACY));
        tvTotal.setCompoundDrawablePadding(dpToPx(8));
        tvTotal.setCompoundDrawablesWithIntrinsicBounds(0, 0,
                isTotalPanelExpanded ? android.R.drawable.arrow_up_float : android.R.drawable.arrow_down_float, 0);
        tvTotal.setContentDescription(getString(isTotalPanelExpanded ? R.string.invoice_summary_collapse : R.string.invoice_summary_expand));
    }

}
