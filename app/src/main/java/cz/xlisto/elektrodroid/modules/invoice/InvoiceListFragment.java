package cz.xlisto.elektrodroid.modules.invoice;


import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuHost;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;

import cz.xlisto.elektrodroid.R;
import cz.xlisto.elektrodroid.databaze.DataInvoiceSource;
import cz.xlisto.elektrodroid.databaze.DataSettingsSource;
import cz.xlisto.elektrodroid.databaze.DataSubscriptionPointSource;
import cz.xlisto.elektrodroid.dialogs.InvoiceListAddDialogFragment;
import cz.xlisto.elektrodroid.dialogs.SetDefaultMetersDialogFragment;
import cz.xlisto.elektrodroid.dialogs.SettingsInvoiceDialogFragment;
import cz.xlisto.elektrodroid.modules.settings.SettingsFragment;
import cz.xlisto.elektrodroid.dialogs.SubscriptionPointDialogFragment;
import cz.xlisto.elektrodroid.MainActivity;
import cz.xlisto.elektrodroid.ui.FloatingNavScrollListener;
import cz.xlisto.elektrodroid.ui.OnPaddingChangeListener;
import cz.xlisto.elektrodroid.dialogs.YesNoDialogFragment;
import cz.xlisto.elektrodroid.models.InvoiceListModel;
import cz.xlisto.elektrodroid.models.SubscriptionPointModel;
import cz.xlisto.elektrodroid.shp.ShPInvoice;
import cz.xlisto.elektrodroid.shp.ShPSubscriptionPoint;
import cz.xlisto.elektrodroid.utils.SubscriptionPoint;
import cz.xlisto.elektrodroid.utils.UIHelper;


/**
 * Fragment zobrazující seznam faktur pro aktuálně vybrané odběrné místo.
 * Umožňuje přidávání, úpravu a mazání faktur, nastavení výchozích stavů měřičů
 * a přechod na detail faktury nebo platby.
 * Používá tovární metodu {@link #newInstance()} pro vytvoření instance.
 */
public class InvoiceListFragment extends Fragment implements OnPaddingChangeListener {

    public static final String INVOICE_NUMBER_EDIT_LISTENER = "invoice_number_edit_listener";
    public static final String INVOICE_NUMBER_ADD_LISTENER = "invoice_number_add_listener";
    public static final String INVOICE_DELETE_LISTENER = "deleteInvoice";
    public static final String NUMBER_INVOICE = "number_invoice";
    public static final String ID_INVOICE = "id_invoice";
    public static final String ID_SUBSCRIPTIONPOINT = "id_subscriptionpoint";
    private RecyclerView rv;
    private long idSubscriptionPoint;
    private InvoiceListAdapter invoiceAdapter;
    private String tablePay;
    private String tableFak;
    private String tableNow;
    private String tableReading;
    private FloatingActionButton fab;
    private MenuItem addMenuItem;
    private LinearLayout llAlertNoInvoice;
    private InvoiceListViewModel invoiceListViewModel;


    /**
     * Tovární metoda pro vytvoření nové instance fragmentu.
     *
     * @return nová instance InvoiceListFragment
     */
    public static InvoiceListFragment newInstance() {
        return new InvoiceListFragment();
    }


    /**
     * Inicializuje ViewModel a registruje posluchače výsledků z dialogů a dalších fragmentů.
     *
     * @param savedInstanceState uložený stav instance (může být null)
     */
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        invoiceListViewModel = new ViewModelProvider(this).get(InvoiceListViewModel.class);
        //invoiceListViewModel.setShovedDialog(false);

        //https://developer.android.com/guide/fragments/communicate#fragment-result

        //posluchač pro změnu čísla faktury
        getParentFragmentManager().setFragmentResultListener(INVOICE_NUMBER_EDIT_LISTENER, this, (requestKey, bundle) -> {
            String numberInvoice = bundle.getString(NUMBER_INVOICE);
            long idInvoice = bundle.getLong(ID_INVOICE);
            DataInvoiceSource dataInvoiceSource = new DataInvoiceSource(requireActivity());
            dataInvoiceSource.open();
            dataInvoiceSource.updateInvoiceList(numberInvoice, idInvoice);
            dataInvoiceSource.close();
            onResume();
        });

        //posluchač pro přidání faktury
        getParentFragmentManager().setFragmentResultListener(INVOICE_NUMBER_ADD_LISTENER, this, (requestKey, bundle) -> {
            String numberInvoice = bundle.getString(NUMBER_INVOICE);
            long idSubscriptionPoint = bundle.getLong(ID_SUBSCRIPTIONPOINT);
            DataInvoiceSource dataInvoiceSource = new DataInvoiceSource(requireActivity());
            dataInvoiceSource.open();
            dataInvoiceSource.insertInvoiceList(numberInvoice, idSubscriptionPoint);
            dataInvoiceSource.close();
            onResume();
        });

        //posluchač změny odběrného místa
        getParentFragmentManager().setFragmentResultListener(SubscriptionPointDialogFragment.FLAG_UPDATE_SUBSCRIPTION_POINT, this, (requestKey, bundle) -> {
            readIdSubscriptionPoint();
            onResume();
        });

        //posluchač pro smazání faktury
        getParentFragmentManager().setFragmentResultListener(INVOICE_DELETE_LISTENER, this, (requestKey, bundle) -> {
            boolean b = bundle.getBoolean(YesNoDialogFragment.RESULT);
            long idFak = invoiceAdapter.getSelectedIdFak();
            if (b) {
                DataSubscriptionPointSource dataSubscriptionPointSource = new DataSubscriptionPointSource(requireContext());
                dataSubscriptionPointSource.open();
                dataSubscriptionPointSource.deletePayments(idFak, tablePay);
                dataSubscriptionPointSource.close();
                DataInvoiceSource dataInvoiceSource = new DataInvoiceSource(requireContext());
                dataInvoiceSource.open();
                dataInvoiceSource.deleteInvoiceList(tableFak, idFak);
                dataInvoiceSource.close();
                invoiceAdapter.removeItem();
                ShPInvoice shPInvoice = new ShPInvoice(requireActivity());
                if (shPInvoice.get(ShPInvoice.AUTO_GENERATE_INVOICE, true))
                    WithOutInvoiceService.updateAllItemsInvoice(requireActivity(), tableNow, tableFak, tableReading);
                else
                    WithOutInvoiceService.editFirstItemInInvoice(requireActivity());

                loadDataAndSetAdapter();
                invoiceAdapter.notifyItemRangeChanged(0, invoiceAdapter.getItemCount());
            }
        });

        //posluchač zavření dialogová okna nastavení
        getParentFragmentManager().setFragmentResultListener(SettingsFragment.FLAG_UPDATE_SETTINGS_FOR_FRAGMENT, this,
                (requestKey, bundle) -> {
                    UIHelper.showButtons(null, fab, addMenuItem, requireActivity(), true);
                    requireActivity().invalidateOptionsMenu();
                }
        );

        //posluchač zavření dialogového okna pro nastavení výchozích stavů měřičů
        getParentFragmentManager().setFragmentResultListener(SetDefaultMetersDialogFragment.FLAG_RESULT_DIALOG_FRAGMENT, this,
                (requestKey, bundle) -> {
                    invoiceListViewModel.setShovedDialog(false);
                    SubscriptionPointModel currentPoint = SubscriptionPoint.load(requireActivity());
                    if (currentPoint == null || bundle.isEmpty())
                        return;
                    long idSubscriptionPoint = currentPoint.getId();
                    String result = bundle.getString(SetDefaultMetersDialogFragment.RESULT);
                    DataSettingsSource dataSettingsSource = new DataSettingsSource(requireContext());
                    dataSettingsSource.open();
                    dataSettingsSource.setFirstMeter(idSubscriptionPoint, result);
                    dataSettingsSource.close();
                    WithOutInvoiceService.updateAllItemsInvoice(requireActivity(), tableNow, tableFak, tableReading);
                    loadDataAndSetAdapter();
                }
        );
    }


    /**
     * Vytvoří root View fragmentu a registruje položky horního menu.
     *
     * @param inflater           inflater pro vytvoření layoutu
     * @param container          rodičovský kontejner
     * @param savedInstanceState uložený stav instance (může být null)
     * @return kořenový View fragmentu
     */
    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {

        MenuHost menuHost = requireActivity();
        menuHost.addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menuInflater.inflate(R.menu.menu_invoice, menu);
                addMenuItem = menu.findItem(R.id.menu_invoice_item_add_invoice);
                MenuItem addItemInvoice = menu.findItem(R.id.menu_action_add_item_invoice);
                if (addItemInvoice != null) {
                    addItemInvoice.setVisible(false);
                }
                UIHelper.showButtons(null, fab, addMenuItem, requireActivity(), true);
            }


            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                if (menuItem.getItemId() == R.id.menu_invoice_item_add_invoice) {
                    showAddInvoiceDialog();
                    return true;
                }
                if (menuItem.getItemId() == R.id.menu_invoice_item_settings) {
                    SettingsInvoiceDialogFragment.newInstance().show(requireActivity().getSupportFragmentManager(), SettingsInvoiceDialogFragment.TAG);
                    return true;
                }
                return false;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);

        return inflater.inflate(R.layout.fragment_invoice_list, container, false);
    }


    /**
     * Inicializuje UI prvky fragmentu a nastaví jejich obslužné akce.
     *
     * @param view               kořenový view fragmentu
     * @param savedInstanceState uložený stav instance (může být null)
     */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        readIdSubscriptionPoint();
        Button btnSetFirstMeters = view.findViewById(R.id.btnSetFirstMeters);
        llAlertNoInvoice = view.findViewById(R.id.lnAlertFirstMeters);
        fab = view.findViewById(R.id.fab);
        rv = view.findViewById(R.id.recycleViewInvoiceList);
        if (rv != null) {
            rv.addOnScrollListener(new FloatingNavScrollListener(compact -> {
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).setBottomNavCompact(compact);
                }
                return kotlin.Unit.INSTANCE;
            }));
        }
        TextView tvNoInvoice = view.findViewById(R.id.tvAlertInvoiceList);
        btnSetFirstMeters.setOnClickListener(v -> showAddFirstMetersDialog());
        fab.setOnClickListener(v -> showAddInvoiceDialog());
        SubscriptionPointModel subscriptionPoint = SubscriptionPoint.load(requireActivity());
        if (subscriptionPoint == null) {
            tvNoInvoice.setVisibility(View.VISIBLE);
            rv.setVisibility(View.INVISIBLE);
        }
        updateRecyclerViewPadding();
    }


    /**
     * Při návratu do popředí obnoví tlačítka a znovu načte data seznamu faktur.
     */
    @Override
    public void onResume() {
        super.onResume();
        UIHelper.showButtons(null, fab, addMenuItem, requireActivity(), true);
        loadDataAndSetAdapter();
        updateRecyclerViewPadding();
    }


    public void updateRecyclerViewPadding() {
        if (!isAdded()) return;
        if (getActivity() instanceof MainActivity mainAct) {
            float density = getResources().getDisplayMetrics().density;
            int topPaddingPx = mainAct.getTopBarTotalHeight();
            int bottomPaddingPx = mainAct.isNavRail()
                    ? mainAct.getEffectiveNavBarInsetBottom() + (int) (16 * density)
                    : mainAct.getEffectiveNavBarInsetBottom() + (int) (112 * density);
            int leftPaddingPx = mainAct.getLeftNavTotalWidth();
            int rightPaddingPx = mainAct.getEffectiveNavBarInsetRight();

            if (getView() != null) {
                getView().setAlpha(1.0f);
                getView().setPadding(leftPaddingPx, 0, rightPaddingPx, 0);
            }

            boolean isAlertVisible = llAlertNoInvoice != null && llAlertNoInvoice.getVisibility() == View.VISIBLE;

            if (llAlertNoInvoice != null) {
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) llAlertNoInvoice.getLayoutParams();
                if (lp != null) {
                    int alertTopMargin = topPaddingPx + (int) (5 * density);
                    if (lp.topMargin != alertTopMargin) {
                        lp.topMargin = alertTopMargin;
                        llAlertNoInvoice.setLayoutParams(lp);
                    }
                }
            }

            if (rv != null) {
                rv.setClipToPadding(false);
                int rvTopPadding = isAlertVisible ? (int) (4 * density) : topPaddingPx;
                rv.setPadding((int) (5 * density), rvTopPadding, (int) (5 * density), bottomPaddingPx);
            }
            UIHelper.updateFabPosition(fab, getActivity());
        }
    }


    @Override
    public void onPaddingChanged() {
        updateRecyclerViewPadding();
    }


    /**
     * Načte data a nastaví adaptér
     */
    private void loadDataAndSetAdapter() {
        DataSubscriptionPointSource dataSubscriptionPointSource = new DataSubscriptionPointSource(requireActivity());
        dataSubscriptionPointSource.open();
        SubscriptionPointModel subscriptionPoint = dataSubscriptionPointSource.loadSubscriptionPoint(idSubscriptionPoint);
        if (subscriptionPoint == null) {
            dataSubscriptionPointSource.close();
            llAlertNoInvoice.setVisibility(View.GONE);
            updateRecyclerViewPadding();
            return;
        }
        tablePay = subscriptionPoint.getTablePLATBY();
        tableFak = subscriptionPoint.getTableFAK();
        tableNow = subscriptionPoint.getTableTED();
        tableReading = subscriptionPoint.getTableO();
        dataSubscriptionPointSource.close();
        DataInvoiceSource dataInvoiceSource = new DataInvoiceSource(requireContext());
        dataInvoiceSource.open();
        ArrayList<InvoiceListModel> invoices = dataInvoiceSource.loadInvoiceLists(subscriptionPoint);
        boolean isExists = dataInvoiceSource.checkInvoiceExists(tableFak);

        dataInvoiceSource.close();

        //zobrazí upozornění, pokud neexistuje žádná faktura
        if (!isExists) {
            llAlertNoInvoice.setVisibility(View.VISIBLE);
        } else {
            llAlertNoInvoice.setVisibility(View.GONE);
        }

        updateRecyclerViewPadding();

        invoiceAdapter = new InvoiceListAdapter(requireContext(), invoices, rv);
        rv.setHasFixedSize(true);
        rv.setAdapter(invoiceAdapter);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
    }


    /**
     * Přečte ID aktuálně vybraného odběrného místa ze SharedPreferences.
     */
    private void readIdSubscriptionPoint() {
        ShPSubscriptionPoint shPSubscriptionPoint = new ShPSubscriptionPoint(requireActivity());
        idSubscriptionPoint = shPSubscriptionPoint.get(ShPSubscriptionPoint.ID_SUBSCRIPTION_POINT_LONG, -1L);
    }


    /**
     * Zobrazí fragment pro přidání faktury
     */
    private void showAddInvoiceDialog() {
        if (idSubscriptionPoint <= 0) {
            return;
        }
        InvoiceListAddDialogFragment invoiceAddDialogFragment = InvoiceListAddDialogFragment.newInstance(idSubscriptionPoint);
        String TAG = "InvoiceFragment";
        invoiceAddDialogFragment.show(requireActivity().getSupportFragmentManager(), TAG);
    }


    /**
     * Zobrazí dialogové okno pro nastavení výchozích stavů měřičů
     */
    private void showAddFirstMetersDialog() {
        if (idSubscriptionPoint <= 0) {
            return;
        }
        DataSettingsSource dataSettingsSource = new DataSettingsSource(requireContext());
        dataSettingsSource.open();
        String firstMeter;
        try {
            firstMeter = dataSettingsSource.loadFirstMeters(idSubscriptionPoint);
        } finally {
            dataSettingsSource.close();
        }
        Log.w("FirstMeter", firstMeter);
        invoiceListViewModel.setShovedDialog(true);
        SetDefaultMetersDialogFragment.newInstance(firstMeter).show(requireActivity().getSupportFragmentManager(), SetDefaultMetersDialogFragment.class.getName());
    }

}