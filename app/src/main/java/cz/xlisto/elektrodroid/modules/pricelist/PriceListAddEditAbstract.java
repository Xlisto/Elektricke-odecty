package cz.xlisto.elektrodroid.modules.pricelist;


import static android.view.View.GONE;
import static android.view.View.VISIBLE;
import static java.util.Calendar.*;
import static cz.xlisto.elektrodroid.format.DecimalFormatHelper.df2;
import static cz.xlisto.elektrodroid.format.SimpleDateFormatHelper.getDateFormat;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.materialswitch.MaterialSwitch;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;
import java.util.Optional;

import cz.xlisto.elektrodroid.R;
import cz.xlisto.elektrodroid.MainActivity;
import cz.xlisto.elektrodroid.dialogs.OwnAlertDialog;
import cz.xlisto.elektrodroid.dialogs.PriceListValidityDialogFragment;
import cz.xlisto.elektrodroid.dialogs.YesNoDialogFragment;
import cz.xlisto.elektrodroid.models.PriceListModel;
import cz.xlisto.elektrodroid.ownview.LabelEditText;
import cz.xlisto.elektrodroid.ownview.ViewHelper;
import cz.xlisto.elektrodroid.ui.OnPaddingChangeListener;
import cz.xlisto.elektrodroid.utils.Keyboard;
import cz.xlisto.elektrodroid.utils.ReadRawJSON;


/**
 * Abstraktní třída `PriceListAddEditAbstract` rozšiřující `Fragment`.
 * <p>
 * Tato třída poskytuje základní funkcionalitu pro přidávání a úpravu ceníků
 * v aplikaci. Obsahuje metody pro nastavení adaptérů, načítání regulovaných cen,
 * a manipulaci s různými widgety uživatelského rozhraní.
 */
public abstract class PriceListAddEditAbstract extends Fragment implements OnPaddingChangeListener {

    final public static String TAG = "PriceListAddEditAbstract";
    static final String BTN_FROM = "btnFrom";
    static final String BTN_UNTIL = "btnUntil";
    static final String RADA = "ivRada";
    static final String PRODUKT = "ivProdukt";
    static final String DODAVATEL = "ivDodavatel";
    static final String DISTRIBUCNI_UZEMI = "spDistribucniUzemi";
    static final String SAZBA_DISTRIBUCE = "spSazbaDistribuce";
    static final String VT_NEREGUL = "ivVT";
    static final String NT_NEREGUL = "ivNT";
    static final String MESICNI_PLAT = "ivMesicniPlat";
    static final String VT_REGUL = "ivVT1";
    static final String NT_REGUL = "ivNT1";
    static final String JISTIC0 = "ivJistic0";
    static final String JISTIC1 = "ivJistic1";
    static final String JISTIC2 = "ivJistic2";
    static final String JISTIC3 = "ivJistic3";
    static final String JISTIC4 = "ivJistic4";
    static final String JISTIC5 = "ivJistic5";
    static final String JISTIC6 = "ivJistic6";
    static final String JISTIC7 = "ivJistic7";
    static final String JISTIC8 = "ivJistic8";
    static final String JISTIC9 = "ivJistic9";
    static final String JISTIC10 = "ivJistic10";
    static final String JISTIC11 = "ivJistic11";
    static final String JISTIC12 = "ivJistic12";
    static final String JISTIC13 = "ivJistic13";
    static final String JISTIC14 = "ivJistic14";
    static final String OTE = "ivOTE";
    static final String CINNOST_OPERATORA = "ivCinnostOperatora";
    static final String OZE = "ivOZE";
    static final String POZE1 = "ivPOZE1";
    static final String POZE2 = "ivPOZE2";
    static final String SYSTEMOVE_SLUZBY = "ivSystemoveSluzby";
    static final String DAN = "ivDan";
    static final String DPH = "ivDPH";
    static final String JISTIC = "swJistic";
    static final String FLAG_RESULT_DIALOG_PROVOZ_NESITOVE_INFRASTRUKTURY = "flagResultDialogProvozNesitoveInfrastruktury";
    static final String FLAG_RESULT_DIALOG_PROVOZ_NESITOVE_INFRASTRUKTURY_2025 = "flagResultDialogProvozNesitoveInfrastruktury2025";
    public static final int YEAR_REGULATED_FORMAT_2027 = 2027;
    public static final String RATE_D56D = "D 56d";

    String[] arrayDistArea;
    String[] arrayRate;
    int year, selectionDistArea, selectionRate;
    boolean isFirstLoad = true;
    boolean closedDialog = false;
    Long itemId;

    Button btnFrom, btnUntil, btnBack, btnSave, btnReloadRegulPriceList;
    MaterialButton btnPlatnostRange;
    LabelEditText ivSeries, ivProduct, ivCompany, ivVt, ivNt, ivPayment, ivVtRegulated, ivNtRegulated;
    LabelEditText ivJ0, ivJ1, ivJ2, ivJ3, ivJ4, ivJ5, ivJ6, ivJ7, ivJ8, ivJ9, ivJ10, ivJ11, ivJ12, ivJ13, ivJ14;
    LabelEditText ivOte, ivMarketOperatorActivity, ivOze, ivPoze1, ivPoze2, ivSystemServices, ivTax, ivVat;
    MaterialSwitch switchBreaker;
    Spinner spRate, spDistArea;
    TextView tvNoPriceListDescription, tvNoPriceListTitle;
    MySpinnerDistributorsAdapter adapterDistArea, adapterRate;
    RelativeLayout rlNoPriceList;


    /**
     * Vytváří a staví zobrazení fragmentu pro přidání nebo úpravu ceníku.
     *
     * @param inflater           objekt {@link LayoutInflater} pro nafouknutí rozvržení
     * @param container          rodičovské zobrazení {@link ViewGroup}
     * @param savedInstanceState uložený stav fragmentu při opětném vytvoření
     * @return nafouknuté zobrazení fragmentu
     */
    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_price_list_add_edit, container, false);
    }


    private void updateEditorPadding(View view) {
        if (!isAdded() || !(requireActivity() instanceof MainActivity mainActivity)) return;

        float density = getResources().getDisplayMetrics().density;
        int basePadding = (int) (10 * density);
        int topPadding = mainActivity.getTopBarTotalHeight() + basePadding;
        int bottomPadding = mainActivity.getBottomPanelMarginPx();

        view.setPadding(
                basePadding + mainActivity.getLeftNavTotalWidth(),
                0,
                basePadding + mainActivity.getEffectiveNavBarInsetRight(),
                bottomPadding
        );

        if (view instanceof ViewGroup) {
            findAndPadScrollViews((ViewGroup) view, topPadding);
        }
    }


    private void findAndPadScrollViews(ViewGroup vg, int topPadding) {
        for (int i = 0; i < vg.getChildCount(); i++) {
            View child = vg.getChildAt(i);
            if (child instanceof ScrollView sv) {
                sv.setClipToPadding(false);
                sv.setPadding(0, topPadding, 0, 0);
            } else if (child instanceof ViewGroup) {
                findAndPadScrollViews((ViewGroup) child, topPadding);
            }
        }
    }


    @Override
    public void onResume() {
        super.onResume();
        if (getView() != null) {
            updateEditorPadding(getView());
        }
    }


    @Override
    public void onPaddingChanged() {
        if (getView() != null) {
            updateEditorPadding(getView());
        }
    }


    /**
     * Inicializuje komponenty uživatelského rozhraní, nastaví posluchače událostí
     * a obnoví předchozí stav fragmentu.
     *
     * @param view               kořenové zobrazení fragmentu
     * @param savedInstanceState uložený stav fragmentu při opětném vytvoření
     */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        updateEditorPadding(view);
        view.post(() -> updateEditorPadding(view));
        btnFrom = view.findViewById(R.id.btnPlatnostOD);
        btnUntil = view.findViewById(R.id.btnPlatnostDO);
        btnPlatnostRange = view.findViewById(R.id.btnPlatnostRange);
        btnBack = view.findViewById(R.id.btnZpet);
        btnSave = view.findViewById(R.id.btnUloz);
        btnReloadRegulPriceList = view.findViewById(R.id.btnReloadRegulPriceList);
        ivSeries = view.findViewById(R.id.ivRada);
        ivProduct = view.findViewById(R.id.ivProdukt);
        ivCompany = view.findViewById(R.id.ivDodavatel);
        ivVt = view.findViewById(R.id.ivVT);//neregul
        ivNt = view.findViewById(R.id.ivNT);
        ivPayment = view.findViewById(R.id.ivPlat);
        ivVtRegulated = view.findViewById(R.id.ivVT1);//regul
        ivNtRegulated = view.findViewById(R.id.ivNT1);
        ivJ0 = view.findViewById(R.id.ivJ0);
        ivJ1 = view.findViewById(R.id.ivJ1);
        ivJ2 = view.findViewById(R.id.ivJ2);
        ivJ3 = view.findViewById(R.id.ivJ3);
        ivJ4 = view.findViewById(R.id.ivJ4);
        ivJ5 = view.findViewById(R.id.ivJ5);
        ivJ6 = view.findViewById(R.id.ivJ6);
        ivJ7 = view.findViewById(R.id.ivJ7);
        ivJ8 = view.findViewById(R.id.ivJ8);
        ivJ9 = view.findViewById(R.id.ivJ9);
        ivJ10 = view.findViewById(R.id.ivJ10);
        ivJ11 = view.findViewById(R.id.ivJ11);
        ivJ12 = view.findViewById(R.id.ivJ12);
        ivJ13 = view.findViewById(R.id.ivJ13);
        ivJ14 = view.findViewById(R.id.ivJ14);
        ivOte = view.findViewById(R.id.ivOTE);
        ivMarketOperatorActivity = view.findViewById(R.id.ivCinnostOperatoraTrhu);
        ivOze = view.findViewById(R.id.ivOZE);
        ivPoze1 = view.findViewById(R.id.ivPOZE1);
        ivPoze2 = view.findViewById(R.id.ivPOZE2);
        ivSystemServices = view.findViewById(R.id.ivSystemoveSluzby);
        ivTax = view.findViewById(R.id.ivDan);
        ivVat = view.findViewById(R.id.ivDPH);
        switchBreaker = view.findViewById(R.id.swJistic);
        spDistArea = view.findViewById(R.id.spDistribucniUzemiSeznam);
        spRate = view.findViewById(R.id.spSazbaSeznam);
        tvNoPriceListDescription = view.findViewById(R.id.tvNoPriceListDescription);
        tvNoPriceListTitle = view.findViewById(R.id.tvNoPriceListTitle);
        rlNoPriceList = view.findViewById(R.id.rlNoPriceList);

        PriceListViewModel viewModel = new androidx.lifecycle.ViewModelProvider(requireActivity()).get(PriceListViewModel.class);
        viewModel.getSaveResultEvent().observe(getViewLifecycleOwner(), event -> {
            Boolean success = event == null ? null : event.getContentIfNotHandled();
            if (Boolean.TRUE.equals(success)) {
                getParentFragmentManager().popBackStack();
            }
        });

        requireActivity().getSupportFragmentManager().setFragmentResultListener(
                PriceListValidityDialogFragment.PRICE_LIST_VALIDITY,
                getViewLifecycleOwner(),
                (requestKey, result) -> {
                    String dateFrom = result.getString(PriceListValidityDialogFragment.DATE_FROM);
                    String dateTo = result.getString(PriceListValidityDialogFragment.DATE_TO);
                    if (dateFrom != null && dateTo != null) {
                        btnFrom.setText(dateFrom);
                        btnUntil.setText(dateTo);
                        updateValidityRangeButtonText();
                        closedDialog = true;
                        int previousYear = year;
                        year = getYearBtnStart();
                        updateSpinnersForYearChange(previousYear, year);
                        hideItemView();
                        setRegulPrice();
                        evaluateRegulatedPriceAvailability();
                    }
                }
        );

        View.OnClickListener validityListener = v -> openValidityDialog();
        if (btnPlatnostRange != null) {
            btnPlatnostRange.setOnClickListener(validityListener);
        }
        View tvDescription = view.findViewById(R.id.tvDateInvoiceListDescription);
        if (tvDescription != null) {
            tvDescription.setOnClickListener(validityListener);
        }
        btnFrom.setOnClickListener(validityListener);
        btnUntil.setOnClickListener(validityListener);

        switchBreaker.setOnClickListener(v -> hideItemView());

        btnBack.setOnClickListener(v -> {
            Keyboard.hide(requireActivity());
            //vrácení o fragment zpět
            getParentFragmentManager().popBackStack();
        });

        selectionRate = 0;
        selectionDistArea = 0;

        spRate.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updateNeregulatedPriceVisibility();
                onSpinnerSelectionChanged();
            }


            @Override
            public void onNothingSelected(AdapterView<?> parent) {

            }
        });

        spDistArea.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                onSpinnerSelectionChanged();
            }


            @Override
            public void onNothingSelected(AdapterView<?> parent) {

            }
        });

        btnReloadRegulPriceList.setOnClickListener(v -> setRegulPrice());

        if (savedInstanceState != null) {
            //Restore the fragment's state here
            String savedFrom = savedInstanceState.getString(BTN_FROM);
            String savedUntil = savedInstanceState.getString(BTN_UNTIL);
            if (savedFrom != null) {
                btnFrom.setText(savedFrom);
            }
            if (savedUntil != null) {
                btnUntil.setText(savedUntil);
            }
            updateValidityRangeButtonText();
            ivSeries.setDefaultText(savedInstanceState.getString(RADA));
            ivProduct.setDefaultText(savedInstanceState.getString(PRODUKT));
            ivCompany.setDefaultText(savedInstanceState.getString(DODAVATEL));
            selectionDistArea = savedInstanceState.getInt(DISTRIBUCNI_UZEMI, 0);
            selectionRate = savedInstanceState.getInt(SAZBA_DISTRIBUCE, 0);
            ivVt.setDefaultText(savedInstanceState.getString(VT_NEREGUL));
            ivNt.setDefaultText(savedInstanceState.getString(NT_NEREGUL));
            ivPayment.setDefaultText(savedInstanceState.getString(MESICNI_PLAT));
            ivVtRegulated.setDefaultText(savedInstanceState.getString(VT_REGUL));
            ivNtRegulated.setDefaultText(savedInstanceState.getString(NT_REGUL));
            ivJ0.setDefaultText(savedInstanceState.getString(JISTIC0));
            ivJ1.setDefaultText(savedInstanceState.getString(JISTIC1));
            ivJ2.setDefaultText(savedInstanceState.getString(JISTIC2));
            ivJ3.setDefaultText(savedInstanceState.getString(JISTIC3));
            ivJ4.setDefaultText(savedInstanceState.getString(JISTIC4));
            ivJ5.setDefaultText(savedInstanceState.getString(JISTIC5));
            ivJ6.setDefaultText(savedInstanceState.getString(JISTIC6));
            ivJ7.setDefaultText(savedInstanceState.getString(JISTIC7));
            ivJ8.setDefaultText(savedInstanceState.getString(JISTIC8));
            ivJ9.setDefaultText(savedInstanceState.getString(JISTIC9));
            ivJ10.setDefaultText(savedInstanceState.getString(JISTIC10));
            ivJ11.setDefaultText(savedInstanceState.getString(JISTIC11));
            ivJ12.setDefaultText(savedInstanceState.getString(JISTIC12));
            ivJ13.setDefaultText(savedInstanceState.getString(JISTIC13));
            ivJ14.setDefaultText(savedInstanceState.getString(JISTIC14));
            ivOte.setDefaultText(savedInstanceState.getString(OTE));
            ivMarketOperatorActivity.setDefaultText(savedInstanceState.getString(CINNOST_OPERATORA));
            ivOze.setDefaultText(savedInstanceState.getString(OZE));
            ivPoze1.setDefaultText(savedInstanceState.getString(POZE1));
            ivPoze2.setDefaultText(savedInstanceState.getString(POZE2));
            ivSystemServices.setDefaultText(savedInstanceState.getString(SYSTEMOVE_SLUZBY));
            ivTax.setDefaultText(savedInstanceState.getString(DAN));
            ivVat.setDefaultText(savedInstanceState.getString(DPH));
            switchBreaker.setChecked(savedInstanceState.getBoolean(JISTIC));
            isFirstLoad = false;

        }
        year = getYearBtnStart();
        hideItemView();
        updateNeregulatedPriceVisibility();
        changeTitleOperatorTrhu();

        //nastavení adaptéru, výběr první položky, která reprezentuje nápovědu
        setSazbaAdapter();
        setDistribucniUzemiAdapter();

        /*
         * Listener pro výsledek dialogu `FLAG_RESULT_DIALOG_PROVOZ_NESITOVE_INFRASTRUKTURY`.
         *
         * <p>Chování:
         * - Po kladné odpovědi vytvoří dva `PriceListModel` s platností před a od začátku nového režimu (1.7.2024):
         *   - první s platností do 30.6.2024,
         *   - druhý s platností od 1.7.2024.
         * - Používá `createCalendar(year, month, day)` (parametr `month` je 0-based, např. 6 = červenec).
         *   Vytvořený `Calendar` používá výchozí časové pásmo zařízení (`Calendar.getInstance()`).
         * - U druhého ceníku nastaví pole `cinnost` na 9.24.
         * - Pokud je aktuální fragment instancí `PriceListAddFragment`, vloží oba nové záznamy;
         *   pokud je `PriceListEditFragment`, aktualizuje první a vloží druhý.
         */
        requireActivity().getSupportFragmentManager().setFragmentResultListener(FLAG_RESULT_DIALOG_PROVOZ_NESITOVE_INFRASTRUKTURY, this, (requestKey, result) -> {
            if (result.getBoolean(YesNoDialogFragment.RESULT)) {
                Calendar calendarLastJune = createCalendar(2024, 5, 30);
                Calendar calendarFirstJuly = createCalendar(2024, 6, 1);

                PriceListModel priceListModelFirst = createPriceListWithDates(calendarLastJune, null);
                PriceListModel priceListModelSecond = createPriceListWithDates(null, calendarFirstJuly);
                priceListModelSecond.setActivity(9.24);

                 viewModel.preparePriceLists(priceListModelFirst, priceListModelSecond, this.getClass().equals(PriceListAddFragment.class), itemId);

            }
        });

        /*
         * Listener pro výsledek dialogu `FLAG_RESULT_DIALOG_PROVOZ_NESITOVE_INFRASTRUKTURY_2025`.
         *
         * <p>Chování:
         * - Po kladné odpovědi vytvoří dva `PriceListModel` s platností těsně před a od začátku nového režimu.
         * - Používá `createCalendar(year, month, day)` (pole `month` je 0-based, tedy 8 = září),
         *   vytvořený kalendář používá výchozí časové pásmo zařízení (Calendar.getInstance()).
         * - U druhého ceníku nastaví pole `cinnost` na 12.45.
         * - Pokud je aktuální fragment instancí `PriceListAddFragment`, vloží oba nové záznamy,
         *   pokud je `PriceListEditFragment`, aktualizuje první a vloží druhý.
         */
        requireActivity().getSupportFragmentManager().setFragmentResultListener(FLAG_RESULT_DIALOG_PROVOZ_NESITOVE_INFRASTRUKTURY_2025, this, (requestKey, result) -> {
            if (result.getBoolean(YesNoDialogFragment.RESULT)) {
                Calendar calendarLastAugust = createCalendar(2025, 7, 31);
                Calendar calendarFirstSeptember = createCalendar(2025, 8, 1);

                PriceListModel priceListModelFirst = createPriceListWithDates(calendarLastAugust, null);
                PriceListModel priceListModelSecond = createPriceListWithDates(null, calendarFirstSeptember);
                priceListModelSecond.setActivity(12.45);

                viewModel.preparePriceLists(priceListModelFirst, priceListModelSecond, this.getClass().equals(PriceListAddFragment.class), itemId);
            }
        });
    }


    /**
     * Otevře dialog pro výběr a nastavení platnosti ceníku (OD - DO).
     */
    private void openValidityDialog() {
        PriceListValidityDialogFragment dialog = PriceListValidityDialogFragment.newInstance(
                btnFrom.getText().toString(),
                btnUntil.getText().toString()
        );
        dialog.show(requireActivity().getSupportFragmentManager(), "PriceListValidityDialogFragment");
    }


    /**
     * Aktualizuje text tlačítka zobrazení platnosti ceníku.
     */
    public void updateValidityRangeButtonText() {
        String fromStr = btnFrom != null ? btnFrom.getText().toString() : "";
        String untilStr = btnUntil != null ? btnUntil.getText().toString() : "";
        if (btnPlatnostRange != null && !fromStr.isEmpty() && !untilStr.isEmpty()) {
            btnPlatnostRange.setText(getString(R.string.date_range_format, fromStr, untilStr));
        }
    }


    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(BTN_FROM, btnFrom.getText().toString());
        outState.putString(BTN_UNTIL, btnUntil.getText().toString());
        outState.putString(RADA, ivSeries.getText());
        outState.putString(PRODUKT, ivProduct.getText());
        outState.putString(DODAVATEL, ivCompany.getText());
        outState.putInt(SAZBA_DISTRIBUCE, spRate.getSelectedItemPosition());
        outState.putInt(DISTRIBUCNI_UZEMI, spDistArea.getSelectedItemPosition());
        outState.putString(VT_NEREGUL, ivVt.getText());
        outState.putString(NT_NEREGUL, ivNt.getText());
        outState.putString(MESICNI_PLAT, ivPayment.getText());
        outState.putString(VT_REGUL, ivVtRegulated.getText());
        outState.putString(NT_REGUL, ivNtRegulated.getText());
        outState.putString(JISTIC0, ivJ0.getText());
        outState.putString(JISTIC1, ivJ1.getText());
        outState.putString(JISTIC2, ivJ2.getText());
        outState.putString(JISTIC3, ivJ3.getText());
        outState.putString(JISTIC4, ivJ4.getText());
        outState.putString(JISTIC5, ivJ5.getText());
        outState.putString(JISTIC6, ivJ6.getText());
        outState.putString(JISTIC7, ivJ7.getText());
        outState.putString(JISTIC8, ivJ8.getText());
        outState.putString(JISTIC9, ivJ9.getText());
        outState.putString(JISTIC10, ivJ10.getText());
        outState.putString(JISTIC11, ivJ11.getText());
        outState.putString(JISTIC12, ivJ12.getText());
        outState.putString(JISTIC13, ivJ13.getText());
        outState.putString(JISTIC14, ivJ14.getText());
        outState.putString(OTE, ivOte.getText());
        outState.putString(CINNOST_OPERATORA, ivMarketOperatorActivity.getText());
        outState.putString(OZE, ivOze.getText());
        outState.putString(POZE1, ivPoze1.getText());
        outState.putString(POZE2, ivPoze2.getText());
        outState.putString(SYSTEMOVE_SLUZBY, ivSystemServices.getText());
        outState.putString(DAN, ivTax.getText());
        outState.putString(DPH, ivVat.getText());
        outState.putBoolean(JISTIC, switchBreaker.isChecked());
    }


    /**
     * Určí, zda pro zadaný rok platí jednotný formát jističů do 160 A pro všechny distribuční sazby.
     *
     * @param year rok platnosti ceníku
     * @return {@code true} pro rok 2027 a novější, jinak {@code false}
     */
    public static boolean usesExtendedBreakersForAllRates(int year) {
        return year >= YEAR_REGULATED_FORMAT_2027;
    }


    /**
     * Ověří, zda představuje zadaný řetězec distribuční sazbu {@code D 56d}.
     *
     * @param rate název distribuční sazby
     * @return {@code true}, pokud jde o sazbu D 56d (bez ohledu na mezery a velikost písmen)
     */
    public static boolean isD56dRate(@Nullable String rate) {
        if (rate == null) {
            return false;
        }
        String normalized = rate.toLowerCase(Locale.ROOT).replace(" ", "");
        return "d56d".equals(normalized);
    }


    /**
     * Ověří, zda je daná distribuční sazba dostupná v zadaném roce.
     * Od roku 2027 byla sazba {@code D 56d} zrušena.
     *
     * @param rate název distribuční sazby
     * @param year rok platnosti ceníku
     * @return {@code true}, pokud je sazba v daném roce platná, jinak {@code false}
     */
    public static boolean isRateAvailableForYear(@Nullable String rate, int year) {
        return rate != null && !(usesExtendedBreakersForAllRates(year) && isD56dRate(rate));
    }


    /**
     * Vrátí pole názvů distribučních sazeb platných pro zadaný rok (s titulkem {@code "Sazby"} na indexu 0).
     * Pro rok >= 2027 vrací 9 sazeb bez zrušené sazby {@code D 56d}, pro starší roky všech 10 sazeb.
     *
     * @param year rok platnosti ceníku
     * @return pole distribučních sazeb pro spinner
     */
    public static String[] getRateArrayForYear(int year) {
        if (usesExtendedBreakersForAllRates(year)) {
            return new String[]{"Sazby", "D 01d", "D 02d", "D 25d", "D 26d", "D 27d", "D 35d", "D 45d", "D 57d", "D 61d"};
        } else {
            return new String[]{"Sazby", "D 01d", "D 02d", "D 25d", "D 26d", "D 27d", "D 35d", "D 45d", RATE_D56D, "D 57d", "D 61d"};
        }
    }


    /**
     * Vyhledá index zadané sazby v poli položek spinneru. Pokud sazba v poli neexistuje, vrátí 0 (nápovědu {@code "Sazby"}).
     *
     * @param rates pole položek spinneru sazeb
     * @param rate  hledaný název sazby
     * @return nalezený index nebo {@code 0}, pokud sazba v poli není
     */
    public static int findRateIndex(@NonNull String[] rates, @Nullable String rate) {
        if (rate == null) {
            return 0;
        }
        for (int i = 0; i < rates.length; i++) {
            if (rates[i].equals(rate)) {
                return i;
            }
        }
        return 0;
    }


    /**
     * Nastaví adaptér pro spinner sazby distribuce podle aktuálního roku platnosti.
     *
     * <p>
     * Provádí bezpečné nastavení dat a adaptéru na hlavním vlákně:
     * - použije {@link android.os.Handler} s {@link android.os.Looper#getMainLooper()} a vykoná úlohu se zpožděním (1050 ms),
     * - před manipulací s UI ověří {@link #isAdded()} aby se zabránilo {@code IllegalStateException} pokud už fragment není připojen,
     * - načte pole sazeb z {@link #getRateArrayForYear(int)}, vytvoří nový {@code MySpinnerDistributorsAdapter}
     * a nastaví ho do `spRate`,
     * - obnoví předchozí výběr pomocí `selectionRate`.
     */
    void setSazbaAdapter() {
        // zajistit, že runnable poběží na hlavním vlákně a zkontrolovat, jestli je fragment připojen
        Handler handler = new Handler(android.os.Looper.getMainLooper());
        final Runnable r = () -> {
            if (!isAdded())
                return; // ochrana proti IllegalStateException když fragment už není připojen

            arrayRate = getRateArrayForYear(year);
            if (selectionRate < 0 || selectionRate >= arrayRate.length) {
                selectionRate = 0;
            }
            adapterRate = new MySpinnerDistributorsAdapter(requireContext(), R.layout.spinner_view, arrayRate, year);
            spRate.setAdapter(adapterRate);
            spRate.setSelection(selectionRate, true);
            updateNeregulatedPriceVisibility();
        };
        handler.postDelayed(r, 1050);
    }


    /**
     * Vrátí pole názvů distribučních území příslušných pro zadaný rok.
     * Pro rok >= 2021 se používá "EG.D", pro rok < 2021 se používá "E.ON".
     *
     * @param year Rok platnosti ceníku
     * @return Pole řetězců sazeb s titulkem na indexu 0
     */
    public static String[] getDistAreaArrayForYear(int year) {
        if (year >= 2021) {
            return new String[]{"Dist. území", "ČEZ", "EG.D", "PRE"};
        } else {
            return new String[]{"Dist. území", "ČEZ", "E.ON", "PRE"};
        }
    }


    /**
     * Nastaví adaptér pro spinner distribučního území podle zadaného roku platnosti.
     *
     * <p>
     * Provádí bezpečné nastavení dat a adaptéru na hlavním vlákně:
     * - použije {@link android.os.Handler} s {@link android.os.Looper#getMainLooper()} a vykoná úlohu se zpožděním (1140 ms),
     * - před manipulací s UI ověří {@link #isAdded()} aby se zabránilo {@code IllegalStateException} pokud už fragment není připojen,
     * - načte pole distribučních území z {@link #getDistAreaArrayForYear(int)}, vytvoří nový {@link MySpinnerDistributorsAdapter}
     * a nastaví ho do `spDistArea`,
     * - obnoví předchozí výběr pomocí `selectionDistArea`,
     * - po nastavení adaptéru zavolá {@link #evaluateRegulatedPriceAvailability()} pro aktualizaci stavu UI závislého na dostupnosti regulovaných cen.
     */
    void setDistribucniUzemiAdapter() {
        // zajistí, že runnable poběží na hlavním vlákně a zkontrolovat, jestli je fragment připojen
        Handler handler = new Handler(android.os.Looper.getMainLooper());
        final Runnable r = () -> {
            if (!isAdded())
                return; // ochrana proti IllegalStateException když fragment už není připojen

            arrayDistArea = getDistAreaArrayForYear(year);
            if (selectionDistArea < 0 || selectionDistArea >= arrayDistArea.length) {
                selectionDistArea = 0;
            }
            adapterDistArea = new MySpinnerDistributorsAdapter(requireContext(), R.layout.spinner_view, arrayDistArea, year);
            spDistArea.setAdapter(adapterDistArea);
            spDistArea.setSelection(selectionDistArea, true);
            evaluateRegulatedPriceAvailability();
        };
        handler.postDelayed(r, 1140);
    }


    /**
     * Aktualizuje spinnery distribučního území a sazeb při změně roku platnosti.
     * <p>
     * Při přechodu přes hranici roku 2021 přepne položku E.ON / EG.D.
     * Při přechodu přes hranici roku 2027 přepne seznam sazeb (9 vs 10 sazeb), zachová vybranou
     * sazbu podle názvu a pokud byla vybrána zrušená sazba {@code D 56d}, resetuje výběr na nápovědu
     * {@code "Sazby"} a zobrazí upozorňovací dialog s doporučením shodné sazby {@code D 45d}.
     *
     * @param previousYear předchozí rok platnosti
     * @param newYear      nový rok platnosti
     */
    void updateSpinnersForYearChange(int previousYear, int newYear) {
        if (!isAdded()) {
            return;
        }

        boolean distAreaFormatChanged = (previousYear >= 2021) != (newYear >= 2021);
        if (distAreaFormatChanged && spDistArea != null) {
            int currentDistPos = spDistArea.getSelectedItemPosition();
            arrayDistArea = getDistAreaArrayForYear(newYear);
            selectionDistArea = (currentDistPos >= 0 && currentDistPos < arrayDistArea.length) ? currentDistPos : 0;
            adapterDistArea = new MySpinnerDistributorsAdapter(requireContext(), R.layout.spinner_view, arrayDistArea, newYear);
            spDistArea.setAdapter(adapterDistArea);
            spDistArea.setSelection(selectionDistArea, false);
        }

        boolean rateFormatChanged = usesExtendedBreakersForAllRates(previousYear) != usesExtendedBreakersForAllRates(newYear);
        if (rateFormatChanged && spRate != null) {
            String selectedRate = (spRate.getSelectedItem() != null) ? spRate.getSelectedItem().toString() : null;
            boolean d56dRemoved = usesExtendedBreakersForAllRates(newYear) && isD56dRate(selectedRate);

            arrayRate = getRateArrayForYear(newYear);
            selectionRate = d56dRemoved ? 0 : findRateIndex(arrayRate, selectedRate);
            adapterRate = new MySpinnerDistributorsAdapter(requireContext(), R.layout.spinner_view, arrayRate, newYear);
            spRate.setAdapter(adapterRate);
            spRate.setSelection(selectionRate, false);
            updateNeregulatedPriceVisibility();

            if (d56dRemoved && !requireActivity().isFinishing()) {
                OwnAlertDialog.showDialog(
                        requireActivity(),
                        getString(R.string.alert_title),
                        getString(R.string.alert_message_d56d_unavailable_2027)
                );
            }
        }
    }


    /**
     * Změní vybranou položku v spinneru distribučního území mezi E.ON a EG.D podle roku platnosti.
     * <p>
     * Pokud je vybraný rok 2021 a vyšší a není vybráno EG.D, nastaví výběr na EG.D.
     * Pokud je rok 2020 a nižší a není vybráno E.ON, nastaví výběr na E.ON.
     * Položek ČEZ a PRE se změna netýká.
     */
    void changeDistributionSpinner() {
        if (spDistArea.getSelectedItemPosition() <= 0)
            return;

        String selected = spDistArea.getSelectedItem().toString();
        if (selected.equals("PRE") || selected.equals("ČEZ"))
            return;

        if (year >= 2021) {
            if (!selected.equals("EG.D")) {
                selectionDistArea = 2;
                setDistribucniUzemiAdapter();
            }
        } else {
            if (!selected.equals("E.ON")) {
                selectionDistArea = 2;
                setDistribucniUzemiAdapter();
            }
        }
    }


    /**
     * Vrátí rok extrahovaný z data zobrazeného v tlačítku "Platnost od".
     * <p>
     * Metoda:
     * - přečte text z tlačítka `btnFrom`,
     * - pomocí `ViewHelper.parseCalendarFromString` vytvoří objekt `Calendar`,
     * - vrátí rok z tohoto kalendáře.
     * <p>
     * Metoda pouze čte hodnotu z UI a neprovádí žádné vedlejší efekty (neukládá rok do polí třídy).
     *
     * @return rok vybraný v tlačítku "Platnost od" jako `int`
     */
    int getYearBtnStart() {
        Calendar calendar = ViewHelper.parseCalendarFromString(btnFrom.getText().toString());
        return calendar.get(Calendar.YEAR);
    }


    /**
     * Vrátí čas v milisekundách extrahovaný z data zobrazeného v tlačítku "Platnost od".
     * <p>
     * Metoda:
     * - přečte text z tlačítka `btnFrom`,
     * - pomocí `ViewHelper.parseCalendarFromString` vytvoří objekt `Calendar`,
     * - vrátí hodnotu `calendar.getTimeInMillis()`.
     * <p>
     * Metoda pouze čte hodnotu z UI a neprovádí žádné vedlejší efekty (neukládá stav).
     *
     * @return čas v milisekundách odpovídající datu z `btnFrom`
     */
    long getLongBtnStart() {
        Calendar calendar = ViewHelper.parseCalendarFromString(btnFrom.getText().toString());
        return calendar.getTimeInMillis();
    }


    /**
     * Zobrazí nebo skryje doplňkové hodnoty jističů a související regulované položky podle roku platnosti.
     * <p>
     * Od roku 2027 mají všechny sazby jističe až do 160 A, proto je přepínač {@code switchBreaker} skryt,
     * zobrazí se hodnoty {@code J10}–{@code J14} a skryje se {@code J8}.
     * Pro roky do 2026 je přepínač viditelný a řídí zobrazení doplňkových hodnot jističů (typicky u tarifu D 57d).
     * <p>
     * Také upraví viditelnost některých dalších hodnot na základě roku.
     */
    void hideItemView() {
        boolean forceExtendedBreakers = usesExtendedBreakersForAllRates(year);
        if (forceExtendedBreakers) {
            switchBreaker.setChecked(true);
            switchBreaker.setVisibility(GONE);
        } else {
            switchBreaker.setVisibility(VISIBLE);
        }

        // Zobrazí/skryje doplňkové hodnoty jističů (do roku 2026 podle přepínače, od roku 2027 vždy pro všechny sazby)
        if (forceExtendedBreakers || switchBreaker.isChecked()) {
            switchBreaker.setText(R.string.zobrazeno_vice);
            ivJ10.setVisibility(VISIBLE);
            ivJ11.setVisibility(VISIBLE);
            ivJ12.setVisibility(VISIBLE);
            ivJ13.setVisibility(VISIBLE);
            ivJ14.setVisibility(VISIBLE);
            ivJ8.setVisibility(GONE);
        } else {
            switchBreaker.setText(R.string.zobrazeno_mene);
            ivJ10.setVisibility(GONE);
            ivJ11.setVisibility(GONE);
            ivJ12.setVisibility(GONE);
            ivJ13.setVisibility(GONE);
            ivJ14.setVisibility(GONE);
            ivJ8.setVisibility(VISIBLE);
        }

        if (year >= 2016) {//když je větší než toto etDatum (nad 2016 rok)
            ivOze.setVisibility(View.GONE);
            ivOte.setVisibility(View.GONE);
            ivMarketOperatorActivity.setVisibility(View.VISIBLE);
            ivPoze1.setVisibility(View.VISIBLE);
            ivPoze2.setVisibility(View.VISIBLE);
        } else {
            ivOze.setVisibility(View.VISIBLE);
            ivOte.setVisibility(View.VISIBLE);
            ivMarketOperatorActivity.setVisibility(View.GONE);
            ivPoze1.setVisibility(View.GONE);
            ivPoze2.setVisibility(View.GONE);
        }
    }


    /**
     * Nastaví viditelnost NT podle vybrané sazby.
     *
     * <p>U sazeb `D 01d` a `D 02d` může být NT skryté. Ve všech ostatních
     * případech musí být pole NT viditelné, aby bylo možné cenu zadat.</p>
     */
    void updateNeregulatedPriceVisibility() {
        if (ivNt == null) {
            return;
        }

        ivNt.setVisibility(isNtOptionalForSelectedSazba() ? GONE : VISIBLE);
    }


    /**
     * Zjistí, zda je pro aktuálně vybranou sazbu NT volitelné.
     *
     * @return {@code true} pro sazby D 01d a D 02d, jinak {@code false}
     */
    private boolean isNtOptionalForSelectedSazba() {
        if (spRate == null || spRate.getSelectedItem() == null) {
            return false;
        }

        String selectedSazba = spRate.getSelectedItem().toString()
                .toLowerCase(Locale.ROOT)
                .replace(" ", "");
        return "d01d".equals(selectedSazba) || "d02d".equals(selectedSazba);
    }


    /**
     * Vytvoří a vrátí instanci {@link PriceListModel} naplněnou hodnotami z aktuálních UI komponent.
     * <p>
     * Metoda:
     * - získá čas vytvoření z aktuálního systémového kalendáře,
     * - načte platnosti (platnost od / platnost do) z tlačítek {@code btnFrom} a {@code btnUntil},
     * - přečte textová a číselná pole z jednotlivých {@code LabelEditText} a výběry ze spinnerů,
     * - sestaví a vrátí nový {@code PriceListModel} s id nastaveným na {@code -1L}.
     * <p>
     * Poznámky:
     * - Metoda neprovádí rozsáhlou validaci vstupů; volající by měl zajistit, že UI prvky jsou inicializované
     * (např. metoda volána po {@code onViewCreated}) a že hodnoty jsou platné.
     * - Pokud je potřeba validační logika nebo ošetření chyb, přidejte ji před nebo po volání této metody.
     *
     * @return nový {@code PriceListModel} obsahující data aktuálně zobrazená v UI
     */
    PriceListModel createPriceList() {
        Calendar calendar = getInstance();
        long dateCreated = calendar.getTimeInMillis();
        String email = "";
        String autor = "";
        long validityFrom = ViewHelper.parseCalendarFromString(btnFrom.getText().toString()).getTimeInMillis();
        long validityUntil = ViewHelper.parseCalendarFromString(btnUntil.getText().toString()).getTimeInMillis();

        double nt = isNtOptionalForSelectedSazba() ? 0D : ivNt.getDouble();
        boolean extendedBreakers = usesExtendedBreakersForAllRates(year) || switchBreaker.isChecked();
        double j8 = extendedBreakers ? 0D : ivJ8.getDouble();
        double j10 = extendedBreakers ? ivJ10.getDouble() : 0D;
        double j11 = extendedBreakers ? ivJ11.getDouble() : 0D;
        double j12 = extendedBreakers ? ivJ12.getDouble() : 0D;
        double j13 = extendedBreakers ? ivJ13.getDouble() : 0D;
        double j14 = extendedBreakers ? ivJ14.getDouble() : 0D;

        return new PriceListModel(-1L, ivSeries.getText(), ivProduct.getText(), ivCompany.getText(), ivVt.getDouble(), nt, ivPayment.getDouble(), ivTax.getDouble(), spRate.getSelectedItem().toString(), ivVtRegulated.getDouble(), ivNtRegulated.getDouble(), ivJ0.getDouble(), ivJ1.getDouble(), ivJ2.getDouble(), ivJ3.getDouble(), ivJ4.getDouble(), ivJ5.getDouble(), ivJ6.getDouble(), ivJ7.getDouble(), j8, ivJ9.getDouble(), j10, j11, j12, j13, j14, ivSystemServices.getDouble(), ivMarketOperatorActivity.getDouble(), ivPoze1.getDouble(), ivPoze2.getDouble(), ivOze.getDouble(), ivOte.getDouble(), validityFrom, validityUntil, ivVat.getDouble(), spDistArea.getSelectedItem().toString(), autor, dateCreated, email);
    }


    /**
     * Reaguje na změnu výběru ve spinnerech sazby nebo distribučního území.
     * Výchozí chování automaticky načte regulované ceny podle aktuálního výběru.
     */
    protected void onSpinnerSelectionChanged() {
        setRegulPrice();
    }


    /**
     * Načte regulované ceny asynchronně a aplikuje je do UI.
     * <p>
     * Chování:
     * - Neprovádí žádné IO na UI vlákně: čtení proběhne v pozadí pomocí
     * single-thread {@link java.util.concurrent.ExecutorService}.
     * - Celá úloha je zabalena v {@code try-catch-finally}: při výjimce se zaznamená
     * chybová hláška a na UI se zobrazí informace (pokud je fragment připojen).
     * - Výsledná aktualizace widgetů probíhá přes {@code mainHandler.post(...)} na hlavním vlákně.
     * - Před manipulací s UI se kontroluje {@code isAdded()}.
     * - V {@code finally} je vždy zavoláno {@code executor.shutdown()}.
     * <p>
     * Poznámky:
     * - Metoda předpokládá, že volající rozhoduje o tom, kdy je vhodné ji zavolat
     * (např. podle viditelnosti tlačítka pro načtení). ReadRawJSON zodpovídá za detailní
     * zpracování/parsing dat.
     */
    void setRegulPrice() {
        if (spDistArea == null || spRate == null
                || spDistArea.getSelectedItem() == null
                || spRate.getSelectedItem() == null) {
            return;
        }
        String fromText = btnFrom.getText().toString();
        String untilText = btnUntil.getText().toString();
        String selectedDistArea = spDistArea.getSelectedItem().toString();
        String selectedRate = spRate.getSelectedItem().toString();

        Context appContext = getContext() != null ? getContext().getApplicationContext() : null;
        ReadRawJSON readRawJSON = new ReadRawJSON(appContext);
        java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newSingleThreadExecutor();
        android.os.Handler mainHandler = new android.os.Handler(android.os.Looper.getMainLooper());

        executor.execute(() -> {
            try {
                Calendar startCal = ViewHelper.parseCalendarFromString(fromText);
                Calendar endCal = ViewHelper.parseCalendarFromString(untilText);

                if (!readRawJSON.isYearAvailable(startCal.get(YEAR))) return;

                PriceListModel priceListModel = readRawJSON.read(startCal, endCal, selectedDistArea, selectedRate);

                double[] regulPrice = new double[]{priceListModel.getDistVT(), priceListModel.getDistNT(), priceListModel.getJ0(), priceListModel.getJ1(), priceListModel.getJ2(), priceListModel.getJ3(), priceListModel.getJ4(), priceListModel.getJ5(), priceListModel.getJ6(), priceListModel.getJ7(), priceListModel.getJ8(), priceListModel.getJ9(), priceListModel.getJ10(), priceListModel.getJ11(), priceListModel.getJ12(), priceListModel.getJ13(), priceListModel.getJ14(), priceListModel.getSystemServices(), priceListModel.getActivity(), priceListModel.getPoze1(), priceListModel.getPoze2(), priceListModel.getOze(), priceListModel.getOte(), priceListModel.getTax(), priceListModel.getVat()};

                LabelEditText[] labelEditTexts = new LabelEditText[]{ivVtRegulated, ivNtRegulated, ivJ0, ivJ1, ivJ2, ivJ3, ivJ4, ivJ5, ivJ6, ivJ7, ivJ8, ivJ9, ivJ10, ivJ11, ivJ12, ivJ13, ivJ14, ivSystemServices, ivMarketOperatorActivity, ivPoze1, ivPoze2, ivOze, ivOte, ivTax, ivVat};

                int loadedYear = startCal.get(YEAR);
                mainHandler.post(() -> {
                    if (!isAdded()) return;
                    for (int i = 0; i < regulPrice.length; i++) {
                        labelEditTexts[i].setAllowChangeBackgroundColor(false);
                        labelEditTexts[i].setChangedBackgroundEditText(R.drawable.error_edittext_background);
                        labelEditTexts[i].setDefaultText(df2.format(regulPrice[i]));
                        labelEditTexts[i].setAllowChangeBackgroundColor(true);
                    }

                    boolean hasExtendedBreakers = usesExtendedBreakersForAllRates(loadedYear)
                            || (priceListModel.getJ10() != 0)
                            || (priceListModel.getJ11() != 0)
                            || (priceListModel.getJ12() != 0)
                            || (priceListModel.getJ13() != 0)
                            || (priceListModel.getJ14() != 0);
                    switchBreaker.setChecked(hasExtendedBreakers);

                    hideItemView();
                    changeTitleOperatorTrhu();
                    changePriceOperatorTrhu();
                });
            } catch (Exception e) {
                Log.e(TAG, "Chyba při načítání regulovaných cen: " + e.getMessage(), e);
                mainHandler.post(() -> {
                    if (!isAdded()) return;
                    // Volitelně: informovat uživatele nebo vyčistit pole
                    tvNoPriceListDescription.setVisibility(View.VISIBLE);
                    btnReloadRegulPriceList.setVisibility(View.GONE);
                });
            } finally {
                executor.shutdown();
            }
        });
    }


    /**
     * Aktualizuje viditelnost a stav UI související s načítáním regulovaných cen
     * na základě dat z tlačítek `btnFrom` a `btnUntil`.
     * <p>
     * Chování:
     * - Parsuje datumy z `btnFrom` a `btnUntil` pomocí `ViewHelper.parseCalendarFromString`.
     * - Spouští vlákno na pozadí (nové `Thread`) které volá `getMinMaxYearFromRaw()`
     * pro načtení minimálního/maximálního roku a seznamu platných intervalů z `res/raw/ostatni.json`.
     * - Po dokončení práce na pozadí přepne do UI vlákna pomocí `requireActivity().runOnUiThread(...)`
     * a provede následující kontroly a akce:
     * - aktivuje/deaktivuje `btnSave` podle výsledků validací,
     * - kontroluje, zda je vybraný rok v rozsahu `minYear..maxYear`,
     * - kontroluje pořadí a překrytí datumů (start <= end a intervaly pokrývají zvolený rozsah),
     * - sestaví text s dostupnými intervaly pro zobrazení v `tvNoPriceListDescription`,
     * - přepne viditelnost `btnReloadRegulPriceList`, `tvNoPriceListDescription` a `rlNoPriceList`,
     * - aktualizuje nadpis `tvNoPriceListTitle` podle toho, zda platí "každý rok" nebo "během roku".
     * <p>
     * Robustnost:
     * - Metoda neprovádí IO na hlavním vlákně; všechny IO a parsing jsou v pozadí.
     * - Pokud se nepodaří načíst JSON nebo neobsahuje žádné roky, `getMinMaxYearFromRaw` vrátí prázdný
     * rozsah (`Integer.MAX_VALUE` / `Integer.MIN_VALUE`) a UI zobrazí informaci o nedostupnosti ceníku.
     * - Metoda nijak nevyhazuje výjimky volajícímu; příp. chyby zpracovává interně a upravuje UI.
     * <p>
     * Poznámky k vylepšení:
     * - Pro lepší kontrolu životního cyklu a zrušení úloh lze místo `new Thread` použít `ExecutorService`
     * nebo jiný mechanismus správy asynchronních úloh.
     */
    // Potlačení varování pro StringBuilder.isEmpty() – metoda CharSequence.isEmpty() vyžaduje API level 35 (Android 15), změna je možná od SDK 35
    @SuppressWarnings("SizeReplaceableByIsEmpty")
    void evaluateRegulatedPriceAvailability() {
        String startDate = btnFrom.getText().toString();
        String endDate = btnUntil.getText().toString();
        StringBuilder errorTitleBuilder = new StringBuilder();
        StringBuilder errorMessageBuilder = new StringBuilder();

        final Calendar selectedStart = ViewHelper.parseCalendarFromString(startDate);
        final Calendar selectedEnd = ViewHelper.parseCalendarFromString(endDate);
        final int selectedStartYear = selectedStart.get(YEAR);
        final int selectedEndYear = selectedEnd.get(YEAR);

        // kontola rozsahů platnosti
        new Thread(() -> {
            ValidityDateContainer getMinMaxYearFromRaw = getMinMaxYearFromRaw();
            int minYear = getMinMaxYearFromRaw.minYear();
            int maxYear = getMinMaxYearFromRaw.maxYear();
            ArrayList<Calendar> dates = getMinMaxYearFromRaw.dates();

            requireActivity().runOnUiThread(() -> {
                // kontrola platnosti, které nejsou uvedeny
                btnSave.setEnabled(true);
                if (selectedStartYear < selectedEndYear) {
                    // konečný rok je menší než počáteční
                    errorTitleBuilder.append(getString(R.string.start_year_is_smaller_title));
                    errorMessageBuilder.append(getString(R.string.start_year_is_smaller_message));
                } else if (selectedStartYear < minYear || selectedStartYear > maxYear) {
                    // zadaný rok je mimo rozsah ceníků
                    errorTitleBuilder.append(getString(R.string.no_price_list));
                } else if (selectedEnd.getTimeInMillis() < selectedStart.getTimeInMillis()) {
                    // konečný rok je větší než počáteční
                    errorTitleBuilder.append(getString(R.string.end_year_is_smaller));
                    btnSave.setEnabled(false);
                } else {
                    // kontrola platnosti měsíců v ostatní
                    boolean found = false;
                    StringBuilder datesMessageBuilder = new StringBuilder();
                    for (int i = 0; i < dates.size(); i += 2) {
                        Calendar cal1 = dates.get(i);
                        Calendar cal2 = dates.get(i + 1);
                        if (cal1.get(YEAR) != cal2.get(YEAR)) {
                            // pokud roky nesouhlasí, kontrola se ukončí
                            found = true;
                            break;
                        } else if (cal1.get(YEAR) == selectedStartYear) {
                            // pokud jsou roky stejné, vytvoří se rozsah platných datumů
                            datesMessageBuilder.append(getDateFormat().format(cal1.getTime())).append(" - ").append(getDateFormat().format(cal2.getTime()));
                            datesMessageBuilder.append('\n');
                        }
                    }
                    String datesMessage = datesMessageBuilder.toString().trim();

                    // kontrola průniku, pokud některý datumový rozsah vyhovuje rozsahu načtený v ceníku, cyklus se ukončí nastavením proměnné found na true
                    for (int i = 0; i < dates.size(); i += 2) {
                        Calendar calendar1 = dates.get(i);
                        Calendar calendar2 = dates.get(i + 1);

                        if (calendar1.getTimeInMillis() <= selectedStart.getTimeInMillis() && calendar2.getTimeInMillis() >= selectedEnd.getTimeInMillis()) {
                            found = true;
                            break;
                        }
                    }
                    //pokud je found false, nastaví se obsah chybového hlášení a připojí se datumový rozpis
                    if (!found) {
                        tvNoPriceListTitle.setText(R.string.alert_regulated_prices_title_during_the_year);
                        errorTitleBuilder.append(getString(R.string.alert_regulated_prices_title_during_the_year)).append(" ").append(selectedStartYear);
                        errorMessageBuilder.append(getString(R.string.alert_regulated_prices_text)).append(datesMessage);
                    }
                }

                // zobrazení chybového hlášení, pokud něco obsahuje a zneaktivnění tlačítka pro uložení.
                // CharSequence.isEmpty() vyžaduje API level 35+ (minSdk je 24), proto je použit length() == 0
                //noinspection SizeReplaceableByIsEmpty
                if (errorTitleBuilder.length() == 0) {
                    btnReloadRegulPriceList.setVisibility(View.VISIBLE);
                    tvNoPriceListDescription.setVisibility(View.GONE);
                    rlNoPriceList.setVisibility(GONE);
                } else {
                    tvNoPriceListTitle.setText(errorTitleBuilder);
                    tvNoPriceListDescription.setText(errorMessageBuilder);
                    btnReloadRegulPriceList.setVisibility(View.GONE);
                    rlNoPriceList.setVisibility(VISIBLE);
                }
                // CharSequence.isEmpty() vyžaduje API level 35+ (minSdk je 24), proto je použit length() == 0
                //noinspection SizeReplaceableByIsEmpty
                if (errorMessageBuilder.length() == 0)
                    tvNoPriceListDescription.setVisibility(View.GONE);
                else tvNoPriceListDescription.setVisibility(View.VISIBLE);
            });
        }).start();
    }


    /**
     * Načte a zpracuje soubor `res/raw/ostatni.json` prostřednictvím {@link ReadRawJSON} a vrátí
     * dynamicky zjištěný minimální a maximální rok spolu se seznamem platných intervalů (počátek/konec)
     * pro regulované ceny.
     * <p>
     * Chování:
     * - Parsuje JSON a z každého záznamu přečte hodnotu `rok` pro výpočet `minYear` a `maxYear`.
     * - Pole `ostatni` v záznamu může být objekt nebo pole:
     * - Pokud je objekt, metoda vytvoří interval 1.1.&lt;rok&gt; - 31.12.&lt;rok&gt;.
     * - Pokud je pole, pro každý prvek přečte `od` a `do` (očekávaný formát den.měsíc)
     * a vytvoří odpovídající intervaly pro daný rok.
     * - Vytvářené `Calendar` objekty mají explicitně nastavené časové složky (začátek dne / konec dne).
     * <p>
     * Robustnost:
     * - Metoda zachytává výjimky interně; v případě chyby nebo prázdných dat vrací neplatný rozsah
     * (`Integer.MAX_VALUE` / `Integer.MIN_VALUE`) a prázdný seznam intervalů.
     * - Nevyhazuje výjimky volajícímu; volající získá vždy instanci `ValidityDateContainer`.
     *
     * @return ValidityDateContainer obsahující:
     * - minYear: nejmenší nalezený rok (nebo `Integer.MAX_VALUE`, pokud data nejsou dostupná),
     * - maxYear: největší nalezený rok (nebo `Integer.MIN_VALUE`, pokud data nejsou dostupná),
     * - dates: seznam `Calendar` párů (každá dvojice = začátek a konec platného intervalu).
     */
    private ValidityDateContainer getMinMaxYearFromRaw() {
        int minYear = Integer.MAX_VALUE;
        int maxYear = Integer.MIN_VALUE;
        ArrayList<Calendar> dates = new ArrayList<>();

        try {
            Context appContext = getContext() != null ? getContext().getApplicationContext() : null;
            String ostatniJson = new ReadRawJSON(appContext).getOstatniJson();
            if (ostatniJson.isEmpty()) {
                return new ValidityDateContainer(minYear, maxYear, dates);
            }

            org.json.JSONArray arr = new org.json.JSONArray(ostatniJson);
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONObject obj = arr.getJSONObject(i);
                if (obj.has("rok")) {
                    int r = obj.getInt("rok");
                    if (r < minYear) minYear = r;
                    if (r > maxYear) maxYear = r;
                }
                Object ostatni = obj.get("ostatni");
                int year = obj.getInt("rok");
                // pokud je nastaven jen celý rok
                if (ostatni instanceof JSONObject) {
                    Calendar parsedStart = getInstance();
                    parsedStart.set(year, JANUARY, 1, 0, 0, 0);
                    parsedStart.set(MILLISECOND, 0);

                    Calendar parsedEnd = getInstance();
                    parsedEnd.set(year, DECEMBER, 31, 23, 59, 59);
                    parsedEnd.set(MILLISECOND, 0);

                    dates.add(parsedStart);
                    dates.add(parsedEnd);
                }
                // pokud je rok rozdělen na několik dalších úseků
                if (ostatni instanceof JSONArray ostatniArray) {
                    for (int j = 0; j < ostatniArray.length(); j++) {
                        JSONObject ostatniObj = ostatniArray.getJSONObject(j);
                        String odRaw = ostatniObj.optString("od", "");
                        String doRaw = ostatniObj.optString("do", "");

                        int odDay = 1, odMonth = 0;   // default 1.1.
                        int doDay = 31, doMonth = 11; // default 31.12.

                        try {
                            String[] odParts = odRaw.replaceAll("\\s", "").split("\\D+");
                            if (odParts.length >= 2) {
                                odDay = Integer.parseInt(odParts[0]);
                                odMonth = Integer.parseInt(odParts[1]) - 1; // Calendar: 0-based
                            }
                        } catch (Exception ex) {
                            Log.w(TAG, "Nelze parsovat 'od': " + odRaw + " - použito výchozí 1.1", ex);
                        }

                        try {
                            String[] doParts = doRaw.replaceAll("\\s", "").split("\\D+");
                            if (doParts.length >= 2) {
                                doDay = Integer.parseInt(doParts[0]);
                                doMonth = Integer.parseInt(doParts[1]) - 1;
                            }
                        } catch (Exception ex) {
                            Log.w(TAG, "Nelze parsovat 'do': " + doRaw + " - použito výchozí 31.12", ex);
                        }

                        Calendar parsedStart = getInstance();
                        parsedStart.set(year, odMonth, odDay, 0, 0, 0);
                        parsedStart.set(MILLISECOND, 0);

                        Calendar parsedEnd = getInstance();
                        parsedEnd.set(year, doMonth, doDay, 23, 59, 59);
                        parsedEnd.set(MILLISECOND, 0);

                        dates.add(parsedStart);
                        dates.add(parsedEnd);
                    }
                }

            }
        } catch (Exception e) {
            Log.e(TAG, "Chyba při načítání rozsahů platnosti regulovaných cen: " + e.getMessage(), e);
            minYear = Integer.MAX_VALUE;
            maxYear = Integer.MIN_VALUE;
            dates.clear();
        }

        return new ValidityDateContainer(minYear, maxYear, dates);
    }


    /**
     * Změní název pole "Činnost operátora trhu" na "Provoz nesíťové infrastruktury"
     * pokud je datum v tlačítku "Platnost od" větší nebo rovno 1.7.2024.
     */
    void changeTitleOperatorTrhu() {
        if (isAdded()) {
            if (getLongBtnStart() >= 1719784800000L) {//1.7.2024
                ivMarketOperatorActivity.setLabel(getString(R.string.provoz_nesitove_infrastruktury));
            } else {
                ivMarketOperatorActivity.setLabel(getString(R.string.cinnost_operatora_trhu));
            }
        }
    }


    /**
     * Změní cenu pole "Činnost operátora trhu" na pevnou hodnotu 9.24,
     * pokud je datum v tlačítku "Platnost od" větší nebo rovno 1.7.2024 a rok je 2024.
     * <p>
     * Pokud jsou splněny podmínky, nastaví cenu a zakáže změnu barvy pozadí.
     */
    void changePriceOperatorTrhu() {
        if (isAdded() && getLongBtnStart() >= 1719784800000L && year == 2024) {//1.7.2024
            ivMarketOperatorActivity.setDefaultText("9.24");
            ivMarketOperatorActivity.setAllowChangeBackgroundColor(false);
        }
    }


    /**
     * Zkontroluje datumy platnosti ceníku zobrazené na tlačítkách {@code btnFrom} a {@code btnUntil}.
     * <p>
     * Provádí tyto kontroly:
     * - **Rok 2024:** Ověří, zda rozsah překračuje 1. 7. 2024 (změna názvu a sazby činnosti operátora trhu).
     *   Pokud rozsah překračuje tuto hranici, zobrazí dialog {@link YesNoDialogFragment} s dotazem na rozdělení ceníku.
     * - **Rok 2025:** Ověří, zda rozsah překračuje 1. 9. 2025 (změna výše poplatku).
     *   Pokud rozsah překračuje tuto hranici, zobrazí dialog {@link YesNoDialogFragment} s dotazem na rozdělení ceníku.
     * - **Pořadí datumů:** Ověří, zda koncové datum {@code untilDate} není dřívější než počáteční datum {@code fromDate}.
     *   Pokud ano, zobrazí upozorňovací dialog {@link OwnAlertDialog}.
     *
     * @return {@code true}, pokud jsou datumy neplatné nebo překračují regulační hranice roku 2024/2025, jinak {@code false}.
     */
    boolean checkDateConditions() {
        Calendar fromDate = ViewHelper.parseCalendarFromString(btnFrom.getText().toString());
        Calendar untilDate = ViewHelper.parseCalendarFromString(btnUntil.getText().toString());

        boolean isValid2024 = isValid(2024, JULY, fromDate, untilDate);
        boolean isValid2025 = isValid(2025, SEPTEMBER, fromDate, untilDate);

        if (!isValid2024) {
            String title = requireContext().getString(R.string.alert_title);
            String message = requireContext().getString(R.string.alert_message_provoz_nesitove_infrastruktury);

            if (!requireActivity().isFinishing()) {
                YesNoDialogFragment yesNoDialogFragment = YesNoDialogFragment.newInstance(title, FLAG_RESULT_DIALOG_PROVOZ_NESITOVE_INFRASTRUKTURY, message);
                yesNoDialogFragment.show(requireActivity().getSupportFragmentManager(), TAG);
            }

        } else if (!isValid2025) {
            String title = requireContext().getString(R.string.alert_title);
            String message = requireContext().getString(R.string.alert_message_provoz_nesitove_infrastruktury_new_price);

            if (!requireActivity().isFinishing()) {
                YesNoDialogFragment yesNoDialogFragment = YesNoDialogFragment.newInstance(title, FLAG_RESULT_DIALOG_PROVOZ_NESITOVE_INFRASTRUKTURY_2025, message);
                yesNoDialogFragment.show(requireActivity().getSupportFragmentManager(), TAG);
            }

        }

        if (untilDate.getTimeInMillis() < fromDate.getTimeInMillis()) {
            OwnAlertDialog.showDialog(requireActivity(), requireContext().getString(R.string.alert_title), requireContext().getString(R.string.alert_message_older_date));
            return true;
        }
        return (!isValid2024 || !isValid2025);
    }


    /**
     * Zkontroluje platnost intervalu [fromDate, untilDate] vůči pravidlům pro konkrétní rok.
     * <p>
     * Pravidla:
     * - Referenční rok je určen parametrem `year`. Celý rok je od 1.1. 00:00:00 do 31.12. 23:59:59.
     * - Nový ceník začíná v dni/měsíci zadaném parametry `newDay` a `newMonth` (měsíc 0-11) v tomtéž roce.
     * - Pokud `fromDate` leží v intervalu [1.1., startNewPrice) pak `untilDate` musí být před `startNewPrice`
     * (tj. `untilDate.getTimeInMillis() < startNewPrice.getTimeInMillis()`).
     * - Pokud `fromDate` leží v intervalu [startNewPrice, 31.12.] pak `untilDate` nesmí překročit konec roku
     * (tj. `untilDate.getTimeInMillis() <= end.getTimeInMillis()`).
     * <p>
     * Poznámky:
     * - Porovnání probíhá na úrovni milisekund.
     * - Hranice jsou explicitně nastaveny: začátky dne na 00:00:00.000, konec dne na 23:59:59.000.
     *
     * @param year      cílový rok pro validaci
     * @param newMonth  měsíc začátku nového ceníku (0-11)
     * @param fromDate  počáteční datum intervalu (včetně času)
     * @param untilDate konečné datum intervalu (včetně času)
     * @return true pokud interval splňuje pravidla pro zadaný rok, jinak false
     */
    private static boolean isValid(int year, int newMonth, Calendar fromDate, Calendar untilDate) {
        //začátek platnosti ceníku
        Calendar start = getInstance();
        start.set(year, JANUARY, 1, 0, 0, 0);
        start.set(MILLISECOND, 0);

        //Datum platnosti nového ceníku
        Calendar startNewPrice = getInstance();
        startNewPrice.set(year, newMonth, 1, 0, 0, 0);
        startNewPrice.set(MILLISECOND, 0);

        //konec platnosti ceníku
        Calendar end = getInstance();
        end.set(year, DECEMBER, 31, 23, 59, 59);
        end.set(MILLISECOND, 0);

        boolean isValid = true;

        if (fromDate.getTimeInMillis() >= start.getTimeInMillis() && fromDate.getTimeInMillis() < startNewPrice.getTimeInMillis()) {
            if (untilDate.getTimeInMillis() >= startNewPrice.getTimeInMillis()) {
                isValid = false;
            }
        } else if (fromDate.getTimeInMillis() >= startNewPrice.getTimeInMillis() && fromDate.getTimeInMillis() <= end.getTimeInMillis()) {
            if (untilDate.getTimeInMillis() > end.getTimeInMillis()) {
                isValid = false;
            }
        }
        return isValid;
    }


    /**
     * Vytvoří a vrátí novou instanci {@code Calendar} se zadaným rokem, měsícem a dnem.
     *
     * <p>Metoda:
     * - vytvoří nový {@code Calendar} pomocí {@code Calendar.getInstance()} (používá výchozí časové pásmo),
     * - nastaví rok, měsíc a den podle parametrů,
     * - nastaví čas na začátek dne (00:00:00.000),
     * - vrací plně inicializovaný objekt {@code Calendar} (nová instance, nesdílí stav).
     * <p>
     * Poznámky:
     * - Parametr {@code month} je 0-based (0 = leden, 11 = prosinec).
     * - Parametr {@code day} je 1-based (1..31 podle měsíce).
     * - Metoda nemění žádný stav třídy a je bezpečná pro použití z více míst (vrací novou instanci).
     *
     * @param year  rok, který se má nastavit
     * @param month měsíc (0-11)
     * @param day   den v měsíci (1-31)
     * @return nový {@code Calendar} nastavený na zadané datum na začátku dne (00:00:00.000)
     */
    private Calendar createCalendar(int year, int month, int day) {
        Calendar calendar = getInstance();
        calendar.set(year, month, day, 0, 0, 0);
        calendar.set(MILLISECOND, 0);
        return calendar;
    }


    /**
     * Vytvoří a vrátí instanci `PriceListModel` s nastavenými daty platnosti.
     * <p>
     * Tato metoda vytvoří objekt ceníku pomocí metody `createPriceList()`
     * a nastaví data platnosti podle zadaných parametrů `platnostDO` a `platnostOD`.
     *
     * @param platnostDO Datum platnosti do (v milisekundách), může být null
     * @param platnostOD Datum platnosti od (v milisekundách), může být null
     * @return PriceListModel objekt ceníku s nastavenými daty platnosti
     */
    private PriceListModel createPriceListWithDates(Calendar platnostDO, Calendar platnostOD) {
        PriceListModel priceListModel = createPriceList();
        if (platnostDO != null) {
            priceListModel.setValidTo(platnostDO.getTimeInMillis());
        }
        if (platnostOD != null) {
            priceListModel.setValidFrom(platnostOD.getTimeInMillis());
        }

        return priceListModel;
    }


    /**
     * Pomocná statická třída pro operace související s regulovanými cenami (parsování dat, tvorba intervalů, validace).
     *
     * <p>Vlastnosti:
     * - Třída je pouze s&nbsp;statickými metodami a neobsahuje stav; je bezpečná pro použití z více vláken.
     * - Konstruktor je privátní, aby se zabránilo vytváření instancí.
     *
     * <p>Chování metod:
     * - Veřejné metody by měly být čisté (pure) — vrací výsledky bez vedlejších efektů.
     * - Validace vstupů a chybové stavy dokumentovat u jednotlivých metod; preferuje se vracení {@code Optional}
     * nebo jasné fallback hodnoty místo vyhazování Runtime výjimek.
     *
     * <p>Použití:
     * - Volat statické metody přímo: {@code RegulatedPriceUtils.parseCalendar(...)}.
     *
     * <p>Poznámky:
     * - Pokud metoda provádí IO nebo časově náročnou práci, spouštět ji v pozadí (ExecutorService nebo jiný mechanismus),
     * aby nedocházelo k blokování UI vlákna (Android specifika).
     *
     * @see Optional
     * @since 1.0
     */
    private record ValidityDateContainer(int minYear, int maxYear, ArrayList<Calendar> dates) {

    }

}
