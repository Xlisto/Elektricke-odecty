package cz.xlisto.elektrodroid.modules.monthlyreading;


import static cz.xlisto.elektrodroid.shp.ShPMonthlyReading.REGUL_PRICE;
import static cz.xlisto.elektrodroid.utils.FragmentChange.Transaction.MOVE;

import android.content.Context;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuHost;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Map;

import cz.xlisto.elektrodroid.R;
import cz.xlisto.elektrodroid.databaze.DataInvoiceSource;
import cz.xlisto.elektrodroid.databaze.DataPriceListSource;
import cz.xlisto.elektrodroid.databaze.DataSubscriptionPointSource;
import cz.xlisto.elektrodroid.modules.settings.SettingsFragment;
import cz.xlisto.elektrodroid.dialogs.MonthlyReadingFilterDialogFragment;
import cz.xlisto.elektrodroid.dialogs.SubscriptionPointDialogFragment;
import cz.xlisto.elektrodroid.dialogs.YesNoDialogFragment;
import cz.xlisto.elektrodroid.models.MonthlyReadingModel;
import cz.xlisto.elektrodroid.models.PriceListModel;
import cz.xlisto.elektrodroid.models.PriceListRegulBuilder;
import cz.xlisto.elektrodroid.models.SubscriptionPointModel;
import cz.xlisto.elektrodroid.MainActivity;
import cz.xlisto.elektrodroid.ui.FloatingNavScrollListener;
import cz.xlisto.elektrodroid.ui.OnPaddingChangeListener;
import cz.xlisto.elektrodroid.ui.OnTopBarOffsetChangeListener;
import cz.xlisto.elektrodroid.modules.backup.SaveDataToBackupFile;
import cz.xlisto.elektrodroid.ownview.ViewHelper;
import cz.xlisto.elektrodroid.shp.ShPMonthlyReading;
import cz.xlisto.elektrodroid.utils.BalanceStatusUiHelper;
import cz.xlisto.elektrodroid.utils.Calculation;
import cz.xlisto.elektrodroid.utils.DetectScreenMode;
import cz.xlisto.elektrodroid.utils.DifferenceDate;
import cz.xlisto.elektrodroid.utils.FragmentChange;
import cz.xlisto.elektrodroid.utils.InvoiceBalanceHelper;
import cz.xlisto.elektrodroid.utils.SubscriptionPoint;
import cz.xlisto.elektrodroid.utils.UIHelper;


/**
 * Fragment pro zobrazení a správy měsíčních odečtů spotřeby elektřiny.
 * <p>
 * Načítá záznamy odečtů pro aktuální odběrné místo v zadaném časovém rozmezí, zobrazuje
 * souhrnnou bilanci záloh oproti spotřebě, umožňuje přechod do podrobností odečtu nebo
 * nastavení zobrazení a kontroluje potřebu rozdělení ceníků pro roky 2024 a 2025.
 */
public class MonthlyReadingFragment extends Fragment implements OnPaddingChangeListener, OnTopBarOffsetChangeListener {

    /**
     * Tag pro logování zpráv z {@link MonthlyReadingFragment}.
     */
    public final String TAG = "MonthlyReadingFragment";
    /** Klíč pro uložení horní hranice období do stavu instance. */
    private final String TO = "to";
    /** Klíč pro uložení dolní hranice období do stavu instance. */
    private final String FROM = "from";
    /** Klíč pro uložení ID aktuálně vybraného odečtu do stavu instance. */
    private final String ID_CURRENTLY_READING = "idCurrentlyReading";
    /** Klíč pro uložení ID předchozího odečtu do stavu instance. */
    private final String ID_PREVIOUS_READING = "idPreviousReading";
    /** Klíč výsledku dialogu aktualizace ceníku pro rok 2024. */
    private final String FLAG_RESULT_DIALOG_FRAGMENT_2024 = "2024";
    /** Klíč výsledku dialogu aktualizace ceníku pro rok 2025. */
    private final String FLAG_RESULT_DIALOG_FRAGMENT_2025 = "2025";
    /** Aktuální odběrné místo. */
    private SubscriptionPointModel subscriptionPoint;
    /** Plovoucí tlačítko pro přidání nového odečtu. */
    private FloatingActionButton fab;
    /**
     * Položka menu v AppBaru pro přidání nového odečtu.
     */
    private MenuItem addMenuItem;
    /** Textová zobrazení pro upozornění, label filtru a stav bilance. */
    private TextView tvAlert, tvMonthlyReadingFilter, tvBalanceStatus;
    /** Seznam {@link RecyclerView} pro zobrazení měsíčních odečtů. */
    private RecyclerView rv;
    /** Správce nastavení měsíčních odečtů v {@link ShPMonthlyReading}. */
    private ShPMonthlyReading shPMonthlyReading;
    /** Adaptér pro zobrazení seznamu odečtů. */
    private MonthlyReadingAdapter monthlyReadingAdapter;
    /** Dolní hranice vybraného období (čas v milisekundách). */
    private long from = 0;
    /** Horní hranice vybraného období (čas v milisekundách). */
    private long to = Long.MAX_VALUE;
    /**
     * Identifikátor aktuálně vybraného měsíčního odečtu.
     */
    private long idCurrentlyReading = -1;
    /**
     * Identifikátor předchozího měsíčního odečtu.
     */
    private long idPreviousReading = -1;
    /**
     * Příznak, zda se má po obnovení stavu posunout seznam na rozbalenou položku.
     */
    private boolean shouldScrollToExpanded = false;
    /** Posluchač pro volbu položky odečtu v seznamu. */
    private MonthlyReadingAdapter.OnClickItemListener onClickItemListener;
    /** Posluchač události změny zobrazení regulované ceny. */
    private OnShowRegulPriceListener onShowRegulPriceListener;


    /**
     * Tovární metoda pro vytvoření nové instance {@link MonthlyReadingFragment}.
     *
     * @return nová instance {@link MonthlyReadingFragment}
     */
    public static MonthlyReadingFragment newInstance() {
        return new MonthlyReadingFragment();
    }


    /**
     * Inicializuje fragment a registruje posluchače výsledků pro dialogy smazání,
     * nastavení filtru, změny odběrného místa a aktualizace ceníků.
     *
     * @param savedInstanceState uložený stav instance (může být {@code null})
     */
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        //posluchač potvrzení smazání záznamu
        requireActivity().getSupportFragmentManager().setFragmentResultListener(MonthlyReadingAdapter.FLAG_DELETE_MONTHLY_READING, this,
                (requestKey, result) -> {
                    if (result.getBoolean(YesNoDialogFragment.RESULT) && monthlyReadingAdapter != null) {
                        monthlyReadingAdapter.deleteMonthlyReading(requireContext());
                        idCurrentlyReading = -1L;
                        idPreviousReading = -1L;
                        shouldScrollToExpanded = false;
                        showDetailFragment(-1L, -1L);
                        updateBalanceStatus(monthlyReadingAdapter.getItems());
                    }
                    setShowTvAlert();
                });

        //posluchač změny filtru
        requireActivity().getSupportFragmentManager().setFragmentResultListener(MonthlyReadingFilterDialogFragment.MONTHLY_READING_FILTER, this,
                (requestKey, result) -> {
                    to = result.getLong(MonthlyReadingFilterDialogFragment.TO);
                    from = result.getLong(MonthlyReadingFilterDialogFragment.FROM);
                    from = from + ViewHelper.getOffsetTimeZones(from);
                    updateFilterLabel();
                    loadDataFromDatabase();
                });

        //posluchač změny odběrného místa
        requireActivity().getSupportFragmentManager().setFragmentResultListener(SubscriptionPointDialogFragment.FLAG_UPDATE_SUBSCRIPTION_POINT, this,
                (requestKey, result) -> {
                    idCurrentlyReading = -1L;
                    idPreviousReading = -1L;
                    shouldScrollToExpanded = false;
                    loadDataFromDatabase();
                    UIHelper.showButtons(null, fab, addMenuItem, requireActivity(), true);
                });

        //posluchač změny měsíčního odečtu - zobrazení detailu v land režimu
        onClickItemListener = (idCurrentlyReading, idPreviousReading) -> {
            this.idCurrentlyReading = idCurrentlyReading;
            this.idPreviousReading = idPreviousReading;
            showDetailFragment(idCurrentlyReading, idPreviousReading);
        };

        //posluchač na zavření dialogového okna s nastavením
        requireActivity().getSupportFragmentManager().setFragmentResultListener(SettingsFragment.FLAG_UPDATE_SETTINGS_FOR_FRAGMENT, this,
                (requestKey, result) -> {
                    UIHelper.showButtons(null, fab, addMenuItem, requireActivity(), true);
                    requireActivity().invalidateOptionsMenu();
                    loadDataFromDatabase();
                });

        //posluchač změny nastavení zobrazení a filtru
        requireActivity().getSupportFragmentManager().setFragmentResultListener(MonthlyReadingSettingsFragment.FLAG_MONTHLY_READING_SETTINGS_CHANGED, this,
                (requestKey, result) -> {
                    from = result.getLong(MonthlyReadingSettingsFragment.ARG_FROM, 0);
                    to = result.getLong(MonthlyReadingSettingsFragment.ARG_TO, Long.MAX_VALUE);
                    updateFilterLabel();
                    loadDataFromDatabase();
                    if (shPMonthlyReading != null) {
                        setOnShowRegulPriceListener(shPMonthlyReading.get(REGUL_PRICE, false));
                    }
                });

        //posluchač na zavření dialogového okna s upozorněním na změnu ceníku, které jsou přes 1.7.2024 platnosti
        getParentFragmentManager().setFragmentResultListener(FLAG_RESULT_DIALOG_FRAGMENT_2024, this,
                (requestKey, result) -> {
                    if (result.getBoolean(YesNoDialogFragment.RESULT)) {
                        //záloha
                        SaveDataToBackupFile.saveToZip(requireActivity(), null);
                        //aktualizace měsíčních odečtů
                        MonthlyReadingUpdater.updateMonthlyReadings(requireContext(), updatePriceList(PriceListSplitRange.YEAR_2024), PriceListSplitRange.YEAR_2024.getNewStart());
                        loadDataFromDatabase();
                    }
                });

        //posluchač na zavření dialogového okna s upozorněním na změnu ceníku, které jsou přes 1.9.2025 platnosti
        getParentFragmentManager().setFragmentResultListener(FLAG_RESULT_DIALOG_FRAGMENT_2025, this,
                (requestKey, result) -> {
                    if (result.getBoolean(YesNoDialogFragment.RESULT)) {
                        //záloha
                        SaveDataToBackupFile.saveToZip(requireActivity(), null);
                        //aktualizace měsíčních odečtů
                        MonthlyReadingUpdater.updateMonthlyReadings(requireContext(), updatePriceList(PriceListSplitRange.YEAR_2025), PriceListSplitRange.YEAR_2025.getNewStart());
                        loadDataFromDatabase();
                    }
                });
    }


    /**
     * Vytváří zobrazení fragmentu a inicializuje položky nabídky v Toolbaru.
     *
     * @param inflater           objekt pro nafouknutí rozvržení
     * @param container          rodičovský kontejner (může být {@code null})
     * @param savedInstanceState uložený stav instance (může být {@code null})
     * @return zobrazení fragmentu {@link View}
     */
    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        MenuHost menuHost = requireActivity();
        menuHost.addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menuInflater.inflate(R.menu.menu_monthly_reading, menu);
                addMenuItem = menu.findItem(R.id.menu_action_add_monthly_reading);
                UIHelper.showButtons(null, fab, addMenuItem, requireContext(), true);
            }


            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                if (menuItem.getItemId() == R.id.menu_action_add_monthly_reading) {
                    addMonthlyReading();
                    return true;
                }
                if (menuItem.getItemId() == R.id.menu_options_monthly_reading) {
                    MonthlyReadingSettingsFragment monthlyReadingSettingsFragment = MonthlyReadingSettingsFragment.newInstance(from, to);
                    FragmentChange.replace(requireActivity(), monthlyReadingSettingsFragment, MOVE, true);
                    return true;
                }

                return false;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);

        return inflater.inflate(R.layout.fragment_monthly_reading, container, false);
    }


    /**
     * Vyvoláno po vytvoření zobrazení fragmentu; obnovuje předchozí stav filtru a načítá ovládací prvky.
     *
     * @param view               vytvořené zobrazení
     * @param savedInstanceState uložený stav instance (může být {@code null})
     */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (savedInstanceState != null) {
            from = savedInstanceState.getLong(FROM);
            to = savedInstanceState.getLong(TO);
            idCurrentlyReading = savedInstanceState.getLong(ID_CURRENTLY_READING, -1L);
            idPreviousReading = savedInstanceState.getLong(ID_PREVIOUS_READING, -1L);
            shouldScrollToExpanded = idCurrentlyReading >= 0;
        }
        shPMonthlyReading = new ShPMonthlyReading(requireActivity());
        fab = view.findViewById(R.id.fab);
        rv = view.findViewById(R.id.rvMonthlyReading);
        tvAlert = view.findViewById(R.id.tvAlertMonthlyReading);
        tvMonthlyReadingFilter = view.findViewById(R.id.tvMonthlyReadingFilter);
        tvBalanceStatus = view.findViewById(R.id.tvBalanceStatus);
        if (tvBalanceStatus != null) {
            tvBalanceStatus.setOnClickListener(v -> {
                MonthlyReadingSettingsFragment monthlyReadingSettingsFragment = MonthlyReadingSettingsFragment.newInstance(from, to);
                FragmentChange.replace(requireActivity(), monthlyReadingSettingsFragment, MOVE, true);
            });
            tvBalanceStatus.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                if ((bottom - top) != (oldBottom - oldTop)) {
                    updateRecyclerViewPadding();
                }
            });
        }
        updateFilterLabel();

        if (rv != null) {
            rv.setHasFixedSize(true);
            rv.addOnScrollListener(new FloatingNavScrollListener(compact -> {
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).setBottomNavCompact(compact);
                }
                return kotlin.Unit.INSTANCE;
            }));
        }

        fab.setOnClickListener(v -> addMonthlyReading());
        showDetailFragment(idCurrentlyReading, idPreviousReading);
        updateRecyclerViewPadding();
    }


    /**
     * Při obnovení fragmentu zkontroluje ceníky, načte data z databáze a zobrazí ovládací tlačítka.
     */
    @Override
    public void onResume() {
        super.onResume();
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).setToolbarTitle(getResources().getString(R.string.month_reads));
        }
        promptPriceListUpdateIfNeeded();

        loadDataFromDatabase();
        UIHelper.showButtons(null, fab, addMenuItem, requireActivity(), true);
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

            boolean isBalanceStatusVisible = tvBalanceStatus != null && tvBalanceStatus.getVisibility() == View.VISIBLE;

            if (tvBalanceStatus != null) {
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) tvBalanceStatus.getLayoutParams();
                if (lp != null && lp.topMargin != topPaddingPx) {
                    lp.topMargin = topPaddingPx;
                    tvBalanceStatus.setLayoutParams(lp);
                }
                tvBalanceStatus.setTranslationY(-mainAct.getAppBarHiddenOffsetPx());
            }

            if (rv != null) {
                rv.setClipToPadding(false);
                int balanceHeight = isBalanceStatusVisible ? tvBalanceStatus.getHeight() + (int) (4 * density) : 0;
                int rvTopPadding = topPaddingPx + balanceHeight;
                rv.setPadding((int) (5 * density), rvTopPadding, (int) (5 * density), bottomPaddingPx);
            }
            UIHelper.updateFabPosition(fab, getActivity());
        }
    }


    @Override
    public void onPaddingChanged() {
        updateRecyclerViewPadding();
        for (Fragment child : getChildFragmentManager().getFragments()) {
            if (child instanceof OnPaddingChangeListener && child.isVisible()) {
                ((OnPaddingChangeListener) child).onPaddingChanged();
            }
        }
    }


    @Override
    public void onTopBarOffsetChanged(int hiddenPx) {
        if (!isAdded()) {
            return;
        }
        if (tvBalanceStatus != null) {
            tvBalanceStatus.setTranslationY(-hiddenPx);
        }
        for (Fragment child : getChildFragmentManager().getFragments()) {
            if (child instanceof OnTopBarOffsetChangeListener && child.isVisible()) {
                ((OnTopBarOffsetChangeListener) child).onTopBarOffsetChanged(hiddenPx);
            }
        }
    }


    /**
     * Uloží stav hranic časového období a identifikátorů odečtů při zničení nebo změně konfigurace.
     *
     * @param outState {@link Bundle} pro uložení stavu
     */
    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(FROM, from);
        outState.putLong(TO, to);
        outState.putLong(ID_CURRENTLY_READING, idCurrentlyReading);
        outState.putLong(ID_PREVIOUS_READING, idPreviousReading);
    }


    /**
     * Načte měsíční odečty z databáze a zobrazí je v RecyclerView.
     */
    private void loadDataFromDatabase() {
        subscriptionPoint = SubscriptionPoint.load(requireActivity());
        ArrayList<MonthlyReadingModel> monthlyReadings;
        if (subscriptionPoint != null) {
            DataSubscriptionPointSource dataSubscriptionPointSource = new DataSubscriptionPointSource(requireActivity());
            dataSubscriptionPointSource.open();
            monthlyReadings = dataSubscriptionPointSource.loadMonthlyReadings(subscriptionPoint.getTableO(), from, to);
            dataSubscriptionPointSource.close();
            DataInvoiceSource dataInvoiceSource = new DataInvoiceSource(requireActivity());
            dataInvoiceSource.open();
            if (!dataInvoiceSource.checkInvoiceExists(subscriptionPoint.getTableTED()))
                dataInvoiceSource.insertFirstRecordWithoutInvoice(subscriptionPoint.getTableTED());
            dataInvoiceSource.close();
            monthlyReadingAdapter = new MonthlyReadingAdapter(monthlyReadings, subscriptionPoint,
                    shPMonthlyReading.getDisplayMode(), shPMonthlyReading.get(REGUL_PRICE, false), rv, idCurrentlyReading);
            monthlyReadingAdapter.setStateRestorationPolicy(RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY);
            monthlyReadingAdapter.setOnClickItemListener(onClickItemListener);

            int expandedIndex = monthlyReadingAdapter.getExpandedPosition();
            if (expandedIndex < 0) {
                idCurrentlyReading = -1L;
                idPreviousReading = -1L;
                shouldScrollToExpanded = false;
            } else {
                idPreviousReading = (expandedIndex + 1 < monthlyReadings.size())
                        ? monthlyReadings.get(expandedIndex + 1).getId()
                        : -1L;
            }

            LinearLayoutManager layoutManager = new LinearLayoutManager(requireContext());
            rv.setAdapter(monthlyReadingAdapter);
            rv.setLayoutManager(layoutManager);

            if (shouldScrollToExpanded && expandedIndex >= 0) {
                final int targetIndex = expandedIndex;
                rv.post(() -> layoutManager.scrollToPositionWithOffset(targetIndex, 0));
                shouldScrollToExpanded = false;
            }
            showDetailFragment(idCurrentlyReading, idPreviousReading);
            updateBalanceStatus(monthlyReadings);
        } else {
            idCurrentlyReading = -1L;
            idPreviousReading = -1L;
            shouldScrollToExpanded = false;
            showDetailFragment(-1L, -1L);
            updateBalanceStatus(null);
        }
        setShowTvAlert();
    }


    /**
     * Aktualizuje horní label filtru období.
     * <p>
     * Indikace aktivního filtru je nyní součástí widgetu bilance, proto je tento
     * samostatný label vždy skrytý, aby se informace neduplikovala.
     */
    private void updateFilterLabel() {
        // Indikace filtru je nově součástí widgetu bilance, horní label zůstává skrytý.
        if (tvMonthlyReadingFilter != null) {
            tvMonthlyReadingFilter.setVisibility(View.GONE);
        }
    }


    /**
     * Vrátí informaci, zda je aktuálně zapnutý filtr období.
     *
     * @return {@code true}, pokud je aktivní alespoň jedna hranice období
     */
    private boolean isFilterActive() {
        return from != 0 || to != Long.MAX_VALUE;
    }


    /**
     * Zobrazí souhrnnou bilanci aktuálně zobrazených měsíčních odečtů.
     * <p>
     * Bilance se počítá pouze při aktivním filtru a jen z období, kde je dostupný ceník.
     * Do výsledného widgetu se kromě částky promítá i text aktivního filtru a počet
     * aktuálně zobrazených záznamů.
     *
     * @param monthlyReadings seznam aktuálně zobrazených měsíčních odečtů po aplikaci filtru
     */
    private void updateBalanceStatus(@Nullable ArrayList<MonthlyReadingModel> monthlyReadings) {
        if (tvBalanceStatus == null || !isFilterActive() || subscriptionPoint == null) {
            if (tvBalanceStatus != null) {
                BalanceStatusUiHelper.hideBalanceStatus(tvBalanceStatus);
                updateRecyclerViewPadding();
            }
            return;
        }

        String filterText = getString(
                R.string.show_period,
                ViewHelper.convertLongToDate(from),
                ViewHelper.convertLongToDate(to)
        );

        if (monthlyReadings == null || monthlyReadings.size() < 2) {
            int totalRecords = monthlyReadings != null ? monthlyReadings.size() : 0;
            String text = filterText + "<br/>" + getString(R.string.records, totalRecords);
            BalanceStatusUiHelper.showBalanceStatus(
                    tvBalanceStatus,
                    InvoiceBalanceHelper.BalanceState.BALANCED,
                    text
            );
            updateRecyclerViewPadding();
            return;
        }

        double totalBalance = 0;
        int includedPeriods = 0;
        DataPriceListSource dataPriceListSource = new DataPriceListSource(requireContext());
        dataPriceListSource.open();
        try {
            for (int position = 0; position < monthlyReadings.size() - 1; position++) {
                MonthlyReadingModel monthlyReading = monthlyReadings.get(position);
                if (monthlyReading.isChangeMeter()) {
                    continue;
                }

                MonthlyReadingModel previousReading = monthlyReadings.get(position + 1);
                PriceListModel priceList = dataPriceListSource.readPrice(monthlyReading.getPriceListId());
                if (priceList == null) {
                    continue;
                }
                includedPeriods++;

                if (shPMonthlyReading != null && shPMonthlyReading.get(REGUL_PRICE, false)) {
                    PriceListRegulBuilder priceListRegulBuilder = new PriceListRegulBuilder(priceList, previousReading);
                    priceList = priceListRegulBuilder.getRegulPriceList();
                }

                double vtDiff = monthlyReading.getVt() - previousReading.getVt();
                double ntDiff = monthlyReading.getNt() - previousReading.getNt();
                double month = Calculation.differentMonth(
                        ViewHelper.convertLongToDate(previousReading.getDate()),
                        ViewHelper.convertLongToDate(monthlyReading.getDate()),
                        DifferenceDate.TypeDate.MONTH
                );
                double[] prices = Calculation.calculatePriceWithoutPozeKwh(priceList, subscriptionPoint);
                Calendar calendarStart = Calendar.getInstance();
                calendarStart.setTimeInMillis(previousReading.getDate());
                if (Calculation.isZeroPozeYearForMonthlyReading(calendarStart.get(Calendar.YEAR))) {
                    prices[3] = 0.0;
                }

                double totalPrice = (month * prices[2])
                        + (prices[0] * vtDiff)
                        + (prices[1] * ntDiff)
                        + (prices[3] * (vtDiff + ntDiff))
                        + monthlyReading.getOtherServices();
                totalPrice = totalPrice + (totalPrice * priceList.getVat() / 100) - monthlyReading.getDifferenceDPH();
                totalBalance += monthlyReading.getPayment() - totalPrice;
            }
        } finally {
            dataPriceListSource.close();
        }

        if (includedPeriods == 0) {
            int totalRecords = monthlyReadings.size();
            String text = filterText + "<br/>" + getString(R.string.records, totalRecords);
            BalanceStatusUiHelper.showBalanceStatus(
                    tvBalanceStatus,
                    InvoiceBalanceHelper.BalanceState.BALANCED,
                    text
            );
            updateRecyclerViewPadding();
            return;
        }

        int totalRecords = monthlyReadings.size();
        InvoiceBalanceHelper.BalanceState state = InvoiceBalanceHelper.getBalanceState(totalBalance);
        String text = switch (state) {
            case OVERPAYMENT -> getString(
                    R.string.monthly_reading_balance_overpayment,
                    filterText,
                    InvoiceBalanceHelper.getAbsoluteBalance(totalBalance),
                    totalRecords
            );
            case UNDERPAYMENT -> getString(
                    R.string.monthly_reading_balance_underpayment,
                    filterText,
                    InvoiceBalanceHelper.getAbsoluteBalance(totalBalance),
                    totalRecords
            );
            case BALANCED -> getString(
                    R.string.monthly_reading_balance_balanced,
                    filterText,
                    totalRecords
            );
        };

        BalanceStatusUiHelper.showBalanceStatus(
                tvBalanceStatus,
                state,
                text
        );
        updateRecyclerViewPadding();
    }


    /**
     * Zobrazí detailní fragment měsíčního odečtu v závislosti na aktuálním a předchozím odečtu.
     * Pokud je zařízení v režimu na šířku (landscape), nahradí obsah fragmentu detailním fragmentem.
     * Pokud jsou oba identifikátory odečtů platné (>= 0), zobrazí detailní fragment.
     * Pokud nejsou platné, nahradí obsah prázdným fragmentem.
     *
     * @param idCurrentlyReading ID aktuálního měsíčního odečtu
     * @param idPreviousReading  ID předchozího měsíčního odečtu
     */
    private void showDetailFragment(long idCurrentlyReading, long idPreviousReading) {
        Fragment existing = getChildFragmentManager().findFragmentById(R.id.fragmentContainerViewDetail);
        if (DetectScreenMode.isLandscape(requireActivity())) {
            boolean showRegul = shPMonthlyReading != null && shPMonthlyReading.get(REGUL_PRICE, false);
            if (idCurrentlyReading >= 0 && idPreviousReading >= 0) {
                if (existing instanceof MonthlyReadingDetailFragment detailFragment && detailFragment.isAdded()) {
                    detailFragment.updateReading(idCurrentlyReading, idPreviousReading, showRegul);
                    return;
                }
                MonthlyReadingDetailFragment monthlyReadingDetailFragment = MonthlyReadingDetailFragment.newInstance(idCurrentlyReading, idPreviousReading, showRegul);
                getChildFragmentManager().beginTransaction()
                        .replace(R.id.fragmentContainerViewDetail, monthlyReadingDetailFragment, MonthlyReadingDetailFragment.TAG)
                        .commit();
            } else if (existing != null) {
                getChildFragmentManager().beginTransaction()
                        .remove(existing)
                        .commit();
            }
        } else if (existing != null) {
            getChildFragmentManager().beginTransaction()
                    .remove(existing)
                    .commit();
        }
    }


    /**
     * Zobrazí fragment pro přidání měsíčního odečtu.
     */
    private void addMonthlyReading() {
        if (subscriptionPoint == null) {
            return;
        }
        MonthlyReadingAddFragment monthlyReadingAddFragment = MonthlyReadingAddFragment
                .newInstance(subscriptionPoint.getTableO(), subscriptionPoint.getTablePLATBY());
        FragmentChange.replace(requireActivity(), monthlyReadingAddFragment, MOVE, true);
    }


    /**
     * Zobrazí nebo skryje textové upozornění v závislosti na počtu položek v adapteru.
     * Pokud adapter neobsahuje žádné položky, zobrazí textové upozornění.
     * Pokud adapter obsahuje alespoň jednu položku, skryje textové upozornění.
     */
    private void setShowTvAlert() {
        if (subscriptionPoint == null || monthlyReadingAdapter.getItemCount() == 0) {
            tvAlert.setVisibility(View.VISIBLE);
            if (subscriptionPoint == null) {
                tvAlert.setText(getResources().getString(R.string.create_place));
            } else {
                tvAlert.setText(getResources().getString(R.string.pridejte_mesicni_odecty));
            }
        } else {
            tvAlert.setVisibility(View.GONE);
        }
    }


    /**
     * Rozhraní pro posluchače, který reaguje na změnu zobrazení regulované ceny.
     */
    public interface OnShowRegulPriceListener {

        /**
         * Metoda volaná při změně zobrazení regulované ceny.
         *
         * @param showRegulPrice boolean hodnota určující, zda zobrazit regulovanou cenu
         */
        void onShowRegulPrice(boolean showRegulPrice);

    }


    /**
     * Připojí fragment k aktivitě a nastaví posluchače pro zobrazení regulované ceny.
     *
     * @param context Kontext aktivity, ke které je fragment připojen
     * @throws ClassCastException pokud aktivita neimplementuje rozhraní OnShowRegulPriceListener
     */
    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        try {
            onShowRegulPriceListener = (OnShowRegulPriceListener) context;
        } catch (ClassCastException e) {
            throw new ClassCastException(context + " must implement OnShowRegulPriceListener");
        }
    }


    /**
     * Asynchronně zkontroluje v databázi přítomnost ceníků spadajících do
     * předdefinovaných rozsahů (aktuálně YEAR_2024 a YEAR_2025) a při nálezu
     * nabídne uživateli dialog pro jejich aktualizaci.
     * <p>
     * Implementační poznámky:
     * - Používá `requireContext()` a běží v novém pozadí vlákně; po ukončení
     * přepne zpět na UI vlákno pomocí `requireActivity().runOnUiThread(...)`.
     * - Otevírá a vždy uzavírá `DataPriceListSource` ve `finally` bloku.
     * - Kontroluje nejprve rozsah YEAR_2024 a v případě nalezení zobrazí dialog
     * s flagem `FLAG_RESULT_DIALOG_FRAGMENT_2024`; jinak kontroluje YEAR_2025.
     * - Výjimky při práci s DB jsou zalogovány; metoda může vyhodit
     * `IllegalStateException`, pokud fragment není připojen (volání `requireContext()`/`requireActivity()`).
     */
    private void promptPriceListUpdateIfNeeded() {
        final Context context = requireContext();

        new Thread(() -> {
            DataPriceListSource dataPriceListSource = new DataPriceListSource(context);
            boolean has2024 = false, has2025 = false;
            try {
                dataPriceListSource.open();

                has2024 = !dataPriceListSource.readPriceListInDateRange(
                        PriceListSplitRange.YEAR_2024.getOldStart(),
                        PriceListSplitRange.YEAR_2024.getOldEnd(),
                        PriceListSplitRange.YEAR_2024.getNewStart(),
                        PriceListSplitRange.YEAR_2024.getNewEnd()
                ).isEmpty();
                has2025 = !dataPriceListSource.readPriceListInDateRange(
                        PriceListSplitRange.YEAR_2025.getOldStart(),
                        PriceListSplitRange.YEAR_2025.getOldEnd(),
                        PriceListSplitRange.YEAR_2025.getNewStart(),
                        PriceListSplitRange.YEAR_2025.getNewEnd()
                ).isEmpty();
            } catch (Exception e) {
                Log.e(TAG, "promptPriceListUpdateIfNeeded: error while checking price lists", e);
            } finally {
                try {
                    dataPriceListSource.close();
                } catch (Exception ignored) {
                }
            }
            boolean finalHas2024 = has2024;
            boolean finalHas2025 = has2025;

            requireActivity().runOnUiThread(() -> {
                if (finalHas2024) {
                    YesNoDialogFragment yesNoDialogFragment = YesNoDialogFragment.newInstance(
                            getString(R.string.alert_title),
                            FLAG_RESULT_DIALOG_FRAGMENT_2024,
                            getString(R.string.alert_message_provoz_nesitove_infrastruktury2));
                    yesNoDialogFragment.show(requireActivity().getSupportFragmentManager(), YesNoDialogFragment.TAG);
                } else if (finalHas2025) {
                    YesNoDialogFragment yesNoDialogFragment = YesNoDialogFragment.newInstance(
                            getString(R.string.alert_title),
                            FLAG_RESULT_DIALOG_FRAGMENT_2025,
                            getString(R.string.alert_message_provoz_nesitove_infrastruktury_new_price2));
                    yesNoDialogFragment.show(requireActivity().getSupportFragmentManager(), YesNoDialogFragment.TAG);
                }
            });
        }).start();
    }


    /**
     * Aktualizuje ceník rozdělením podle zadaného rozsahu.
     * <p>
     * Metoda otevře lokální zdroj {@code DataPriceListSource}, provede rozdělení
     * voláním {@code range.splitUsing(source)} a zdroj vždy uzavře ve {@code finally}.
     * V případě jakékoli výjimky je chyba zalogována a metoda vrací {@code null}.
     *
     * @param range rozsah rozdělení ({@link PriceListSplitRange})
     * @return mapu původního a nového {@link PriceListModel} po rozdělení,
     * nebo {@code null}, pokud došlo k chybě
     * @throws IllegalStateException pokud fragment není připojen a volání {@code requireContext()} selže
     * @see DataPriceListSource
     * @see PriceListSplitRange#splitUsing(DataPriceListSource)
     */
    private Map<PriceListModel, PriceListModel> updatePriceList(PriceListSplitRange range) {
        DataPriceListSource dataPriceListSource = new DataPriceListSource(requireContext());
        try {
            dataPriceListSource.open();
            return range.splitUsing(dataPriceListSource);
        } catch (Exception e) {
            Log.e(TAG, "updatePriceList: error while updating price list", e);
            return null;
        } finally {
            try {
                dataPriceListSource.close();
            } catch (Exception ignored) {
            }
        }
    }


    /**
     * Oznámí posluchači (aktivitě) příznak zobrazení regulované ceny.
     *
     * @param isChecked boolean hodnota určující, zda zobrazit regulovanou cenu
     */
    public void setOnShowRegulPriceListener(boolean isChecked) {
        if (this.onShowRegulPriceListener != null) {
            this.onShowRegulPriceListener.onShowRegulPrice(isChecked);
        }
    }


    /**
     * Rozsah použitelný pro rozdělení ceníku na staré a nové období.
     * <p>
     * Enum definuje přednastavené rozsahy (např. pro 2024 a 2025) a uchovává
     * hranice starého a nového období ve formě řetězců. Slouží jako jedna sada
     * parametrů, které se předávají do metody pro rozdělení ceníku.
     * <p>
     * Důležité:
     * - `oldStart`/`oldEnd` popisují původní období, které bude rozdělěno.
     * - `newStart`/`newEnd` popisují začátek a konec nového období po rozdělení.
     * - {@link #splitUsing(DataPriceListSource)} poskytuje pohodlné volání
     * {@link DataPriceListSource#splitPriceList(String, String, String, String)}.
     *
     * @see DataPriceListSource#splitPriceList(String, String, String, String)
     * @see #splitUsing(DataPriceListSource)
     */
    public enum PriceListSplitRange {
        YEAR_2024("1.1.2024", "30.06.2024", "1.7.2024", "31.12.2024"),
        YEAR_2025("1.1.2025", "31.08.2025", "1.9.2025", "31.12.2025");

        private final String oldStart;
        private final String oldEnd;
        private final String newStart;
        private final String newEnd;


        PriceListSplitRange(String oldStart, String oldEnd, String newStart, String newEnd) {
            this.oldStart = oldStart;
            this.oldEnd = oldEnd;
            this.newStart = newStart;
            this.newEnd = newEnd;
        }


        public String getOldStart() {
            return oldStart;
        }


        public String getOldEnd() {
            return oldEnd;
        }


        public String getNewStart() {
            return newStart;
        }


        public String getNewEnd() {
            return newEnd;
        }


        /**
         * Provede rozdělení ceníku podle tohoto rozsahu voláním
         * {@link DataPriceListSource#splitPriceList(String, String, String, String)}.
         * <p>
         * Deleguje logiku na předaný {@code source} a vrací výslednou mapu,
         * kde klíčem je původní {@link PriceListModel} a hodnotou odpovídající nový {@link PriceListModel}.
         * <p>
         * Poznámky:
         * - {@code source} by měl být otevřený (voláno {@code open()}) před tímto voláním, pokud je to potřeba.
         * - V závislosti na implementaci zdroje metoda může vrátit prázdnou mapu, {@code null}
         * nebo vyvolat výjimku při chybě přístupu k databázi.
         *
         * @param source zdroj dat pro ceníky, použitý k provedení rozdělení
         * @return mapa původního -> nového {@link PriceListModel}, nebo prázdná/mapa dle chování zdroje; může být i {@code null} při chybě
         */
        public Map<PriceListModel, PriceListModel> splitUsing(DataPriceListSource source) {
            return source.splitPriceList(oldStart, oldEnd, newStart, newEnd);
        }
    }

}