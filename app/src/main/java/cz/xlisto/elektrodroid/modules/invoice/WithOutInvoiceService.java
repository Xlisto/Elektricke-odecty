package cz.xlisto.elektrodroid.modules.invoice;


import android.content.Context;

import androidx.fragment.app.FragmentActivity;

import java.util.ArrayList;
import java.util.Calendar;

import cz.xlisto.elektrodroid.R;
import cz.xlisto.elektrodroid.databaze.DataInvoiceSource;
import cz.xlisto.elektrodroid.databaze.DataMonthlyReadingSource;
import cz.xlisto.elektrodroid.databaze.DataSettingsSource;
import cz.xlisto.elektrodroid.dialogs.OwnAlertDialog;
import cz.xlisto.elektrodroid.models.InvoiceModel;
import cz.xlisto.elektrodroid.models.MonthlyReadingModel;
import cz.xlisto.elektrodroid.models.SubscriptionPointModel;
import cz.xlisto.elektrodroid.shp.ShPInvoice;
import cz.xlisto.elektrodroid.utils.SubscriptionPoint;


/**
 * Třída obsahuje metody pro úpravu záznamů v období bez faktury
 * Xlisto 18.04.2023 21:06
 */
public class WithOutInvoiceService {

    /**
     * Aktualizuje záznamy období bez faktury podle nastavení automatického generování.
     *
     * @param context           kontext aplikace
     * @param subscriptionPoint aktuální odběrné místo
     */
    public static void updateInvoice(Context context, SubscriptionPointModel subscriptionPoint) {
        boolean autogenerate = new ShPInvoice(context).get(ShPInvoice.AUTO_GENERATE_INVOICE, true);
        //SubscriptionPointModel subscriptionPoint = SubscriptionPoint.load(context);
        if (subscriptionPoint != null) {
            if (autogenerate)
                updateAllItemsInvoice(context, subscriptionPoint.getTableTED(), subscriptionPoint.getTableFAK(), subscriptionPoint.getTableO());
            else
                editFirstItemInInvoice(context);
        }
    }


    /**
     * Rozdělí záznam ve faktuře (jen období bez faktury)
     *
     * @param context         kontext aplikace
     * @param invoiceOriginal původní záznam
     * @param invoiceNew      nový záznam
     */
    public static void cutInvoice(Context context, InvoiceModel invoiceOriginal, InvoiceModel invoiceNew) {
        SubscriptionPointModel subscriptionPoint = SubscriptionPoint.load(context);
        if (subscriptionPoint == null || subscriptionPoint.getTableTED() == null) {
            return;
        }
        String tableTed = subscriptionPoint.getTableTED();
        DataInvoiceSource dataInvoiceSource = new DataInvoiceSource(context);
        dataInvoiceSource.open();
        try {
            dataInvoiceSource.insertInvoice(tableTed, invoiceNew);
            dataInvoiceSource.updateInvoice(invoiceOriginal.getId(), tableTed, invoiceOriginal);
        } finally {
            dataInvoiceSource.close();
        }
    }


    /**
     * Detekce prvního (nejstaršího) záznamu v období bezfaktury a následná kontrola se zvoleným id faktury
     *
     * @param context kontext aplikace
     * @param idFak   long id faktury
     * @param id      long id záznamu
     */
    public static boolean firstRecordInvoice(Context context, long idFak, long id) {
        String table = getTable(context, idFak);
        if (table == null) {
            return false;
        }
        DataInvoiceSource dataInvoiceSource = new DataInvoiceSource(context);
        dataInvoiceSource.open();
        InvoiceModel firstInvoice;
        try {
            firstInvoice = dataInvoiceSource.firstInvoiceByDate(idFak, table);
        } finally {
            dataInvoiceSource.close();
        }

        return firstInvoice != null && firstInvoice.getId() == id;
    }


    /**
     * Detekce posledního (nejnovějšího) záznamu v období bezfaktury a následná kontrola se zvoleným id faktury
     *
     * @param context kontext aplikace
     * @param idFak   long id faktury
     * @param id      long id záznamu
     * @return boolean true - poslední záznam, false - není poslední záznam
     */
    public static boolean lastRecordInvoice(Context context, long idFak, long id) {
        String table = getTable(context, idFak);
        if (table == null) {
            return false;
        }
        DataInvoiceSource dataInvoiceSource = new DataInvoiceSource(context);
        dataInvoiceSource.open();
        InvoiceModel lastInvoice;
        try {
            lastInvoice = dataInvoiceSource.lastInvoiceByDate(idFak, table);
        } finally {
            dataInvoiceSource.close();
        }

        return lastInvoice != null && lastInvoice.getId() == id;
    }


    /**
     * Podle idFak detekuje a načte tabulku databáze
     *
     * @param context kontext aplikace
     * @param idFak   long id faktury
     * @return String název tabulky, nebo {@code null}, pokud není vybráno odběrné místo
     */
    private static String getTable(Context context, long idFak) {
        SubscriptionPointModel subscriptionPoint = SubscriptionPoint.load(context);
        if (subscriptionPoint == null) {
            return null;
        }
        if (idFak == -1L) {
            return subscriptionPoint.getTableTED();
        } else {
            return subscriptionPoint.getTableFAK();
        }
    }


    /**
     * Upraví poslední záznam (koncová data) v období bezfaktury podle posledního měsíčního odečtu. Pokud se jedná o první záznam, vloží nový záznam.
     *
     * @param context kontext aplikace
     */
    public static void editLastItemInInvoice(Context context, String tableTED, String tableFAK, MonthlyReadingModel monthlyReading) {
        if (tableTED == null || tableFAK == null) {
            return;
        }

        if (monthlyReading == null) {
            monthlyReading = new MonthlyReadingModel(0, 0, 0, 0, 0, "", 0, 0, false);
        }

        //od měsíčního odečtu odečítám jeden den, protože se jedná o koncová data
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(monthlyReading.getDate());
        if (monthlyReading.getDate() > 0)
            calendar.add(Calendar.DAY_OF_MONTH, -1);

        DataInvoiceSource dataInvoiceSource = new DataInvoiceSource(context);
        dataInvoiceSource.open();
        InvoiceModel invoice;
        try {
            invoice = dataInvoiceSource.lastInvoiceByDate(-1L, tableTED);
            InvoiceModel lastInvoice = dataInvoiceSource.loadLastInvoiceByDateFromAll(tableFAK);

            String parameters = getFirstMeters(context);
            if (lastInvoice == null && parameters.isEmpty()) {//zobrazení chyby, pokud není žádná faktura - nelze generovat záznam
                dataInvoiceSource.deleteAllInvoices(tableTED);
                String title = context.getResources().getString(R.string.error);
                String message = context.getResources().getString(R.string.no_invoice_records);
                OwnAlertDialog.showDialog((FragmentActivity) context, title, message);
                return;
            }
            if (invoice == null) {
                return;
            }
            //koncová data z měsíčního odečtu
            invoice.setDateTo(calendar.getTimeInMillis());
            invoice.setVtEnd(monthlyReading.getVt());
            invoice.setNtEnd(monthlyReading.getNt());

            if (lastInvoice != null) {
                //pokud existuje poslední faktura, načtou se její údaje a přičte se jeden den a nastaví se jako počáteční data
                Calendar calendarLastInvoice = Calendar.getInstance();
                calendarLastInvoice.setTimeInMillis(lastInvoice.getDateTo());
                calendarLastInvoice.add(Calendar.DAY_OF_MONTH, 1);
                invoice.setDateFrom(calendarLastInvoice.getTimeInMillis());
                invoice.setVtStart(lastInvoice.getVtEnd());
                invoice.setNtStart(lastInvoice.getNtEnd());
            } else {
                //pokud neexistuje žádná faktura, načte se poslední záznam z nastavení, pokud existuje
                invoice.setDateFrom(parseParametersDate(parameters));
                invoice.setVtStart(parseParametersVtNt(parameters)[0]);
                invoice.setNtStart(parseParametersVtNt(parameters)[1]);
            }

            dataInvoiceSource.updateInvoice(invoice.getId(), tableTED, invoice);
        } finally {
            dataInvoiceSource.close();
        }

        if (invoice.getDateFrom() > monthlyReading.getDate())
            showAlertDialog(context, Errors.DATES_IS_NOT_CORRECT);
    }


    /**
     * Vloží všechny záznamy v období bezfaktury
     *
     * @param context  kontext aplikace
     * @param tableTED název tabulky se záznamy pro období bez faktury
     * @param tableFAK název tabulky se záznamy pro faktury
     * @param tableO   název tabulky s měsíčními odečty
     */
    public static void updateAllItemsInvoice(Context context, String tableTED, String tableFAK, String tableO) {
        if (tableTED == null || tableFAK == null || tableO == null) {
            return;
        }
        //poslední záznam vydané faktury
        DataInvoiceSource dataInvoiceSource = new DataInvoiceSource(context);
        dataInvoiceSource.open();
        InvoiceModel lastInvoice;
        try {
            lastInvoice = dataInvoiceSource.loadLastInvoiceByDateFromAll(tableFAK);
            if (lastInvoice == null)
                dataInvoiceSource.deleteAllInvoices(tableTED);
        } finally {
            dataInvoiceSource.close();
        }
        //seznam měsíčních odečtů zadaných od posledního data vydané faktury
        ArrayList<MonthlyReadingModel> monthlyReadingModels;
        long lastInvoiceDateTo = 0L;
        double lastInvoiceVtEnd = 0;
        double lastInvoiceNtEnd = 0;
        if (lastInvoice != null) {//pokud existuje poslední faktura, načtou se její údaje koncové údaje
            lastInvoiceDateTo = lastInvoice.getDateTo();
            lastInvoiceVtEnd = lastInvoice.getVtEnd();
            lastInvoiceNtEnd = lastInvoice.getNtEnd();
        } else {//pokud neexistuje žádná faktura, načte se poslední záznam z nastavení, pokud existuje
            String parameters = getFirstMeters(context);

            if (!parameters.isEmpty()) {//načetly se údaje z nastavení
                String[] params = parameters.split(";");
                lastInvoiceDateTo = Long.parseLong(params[0]);
                lastInvoiceVtEnd = Double.parseDouble(params[1]);
                lastInvoiceNtEnd = Double.parseDouble(params[2]);
                Calendar calendar = Calendar.getInstance();
                calendar.setTimeInMillis(lastInvoiceDateTo);
                calendar.add(Calendar.DAY_OF_MONTH, -1);
                lastInvoiceDateTo = calendar.getTimeInMillis();
            }
            if (lastInvoiceDateTo == 0) {//zobrazení chyby, pokud není žádná faktura - nelze generovat záznam
                String title = context.getResources().getString(R.string.error);
                String message = context.getResources().getString(R.string.no_invoice_records);
                OwnAlertDialog.showDialog((FragmentActivity) context, title, message);
                return;
            }

        }

        Calendar dateLastInvoice = Calendar.getInstance();
        dateLastInvoice.setTimeInMillis(lastInvoiceDateTo);
        dateLastInvoice.add(Calendar.DAY_OF_MONTH, 1);

        //načte měsíční odečty od poslední faktury
        DataMonthlyReadingSource dataMonthlyReadingSource = new DataMonthlyReadingSource(context);
        dataMonthlyReadingSource.open();
        try {
            monthlyReadingModels = dataMonthlyReadingSource.loadMonthlyReading(tableO, dateLastInvoice.getTimeInMillis());
        } finally {
            dataMonthlyReadingSource.close();
        }

        InvoiceModel newInvoice = null;
        long prevPriceListId = -1L;
        ArrayList<InvoiceModel> invoicesModels = new ArrayList<>();

        if (monthlyReadingModels.isEmpty()) {//zobrazení chyby, pokud není žádný měsíční záznam od poslední faktury - nelze generovat záznam
            String title = context.getResources().getString(R.string.error);
            String message = context.getResources().getString(R.string.no_monthly_records);
            OwnAlertDialog.showDialog((FragmentActivity) context, title, message);
            return;
        }

        //procházím seznam měsíčních odečtů a vytvářím záznamy faktur. Pokud je výměna elektroměru nebo jiný ceník, vytvoří se nový záznam
        for (int i = 0; i < monthlyReadingModels.size(); i++) {
            MonthlyReadingModel monthlyReadingModel = monthlyReadingModels.get(i);
            if (monthlyReadingModel.isChangeMeter()) {//nový záznam pro období bez faktury, pokud je vyměněn elektroměr
                Calendar calendar = Calendar.getInstance();
                calendar.setTimeInMillis(monthlyReadingModel.getDate());
                newInvoice = new InvoiceModel(calendar.getTimeInMillis(), calendar.getTimeInMillis(),
                        monthlyReadingModel.getVt(), monthlyReadingModel.getVt(), monthlyReadingModel.getNt(), monthlyReadingModel.getNt(),
                        -1L, -1L, 0, "0", monthlyReadingModel.isChangeMeter());
                invoicesModels.add(newInvoice);
            } else if (i == 0) {//nový záznam pro období bez faktury, údaje jsou s nejstarším měsíčním odečtem
                dateLastInvoice.setTimeInMillis(lastInvoiceDateTo);
                Calendar dateTo = Calendar.getInstance();
                dateTo.setTimeInMillis(monthlyReadingModel.getDate());
                dateTo.add(Calendar.DAY_OF_MONTH, -1);
                if (lastInvoiceDateTo > 0)//pokud je datum na 1.1.1970, tak se nic nepřičítá
                    dateLastInvoice.add(Calendar.DAY_OF_MONTH, 1);
                newInvoice = new InvoiceModel(dateLastInvoice.getTimeInMillis(), dateTo.getTimeInMillis(),
                        lastInvoiceVtEnd, monthlyReadingModel.getVt(), lastInvoiceNtEnd, monthlyReadingModel.getNt(),
                        -1L, monthlyReadingModel.getPriceListId(), 0, "0", monthlyReadingModel.isChangeMeter());
                invoicesModels.add(newInvoice);
            } else if (prevPriceListId != monthlyReadingModel.getPriceListId()) {//další záznam pro období bez faktury, pokud je jiný ceník
                Calendar dateFrom = Calendar.getInstance();
                Calendar dateTo = Calendar.getInstance();
                dateTo.setTimeInMillis(monthlyReadingModel.getDate());
                dateTo.add(Calendar.DAY_OF_MONTH, -1);
                dateFrom.setTimeInMillis(newInvoice.getDateTo());
                newInvoice.setDateTo(dateFrom.getTimeInMillis());
                dateFrom.add(Calendar.DAY_OF_MONTH, 1);

                double vt = newInvoice.getVtEnd();
                double nt = newInvoice.getNtEnd();
                newInvoice = new InvoiceModel(dateFrom.getTimeInMillis(), dateTo.getTimeInMillis(),
                        vt, monthlyReadingModel.getVt(), nt, monthlyReadingModel.getNt(),
                        -1L, monthlyReadingModel.getPriceListId(), 0, "0", monthlyReadingModel.isChangeMeter());
                invoicesModels.add(newInvoice);
            } else {//úprava stávajícího záznamu faktury
                Calendar calendar = Calendar.getInstance();
                calendar.setTimeInMillis(monthlyReadingModel.getDate());
                calendar.add(Calendar.DAY_OF_MONTH, -1);
                newInvoice.setDateTo(calendar.getTimeInMillis());
                newInvoice.setVtEnd(monthlyReadingModel.getVt());
                newInvoice.setNtEnd(monthlyReadingModel.getNt());
                newInvoice.setIdPriceList(monthlyReadingModel.getPriceListId());

            }
            prevPriceListId = monthlyReadingModel.getPriceListId();
        }

        //smazání původních záznamů, vložení nových záznamů, reset autoincrement
        dataInvoiceSource = new DataInvoiceSource(context);
        dataInvoiceSource.open();
        dataInvoiceSource.deleteAllInvoices(tableTED);
        dataInvoiceSource.insertAllInvoices(tableTED, invoicesModels);
        dataInvoiceSource.close();
    }


    /**
     * Smaže všechny záznamy v období bez faktury
     *
     * @param context kontext aplikace
     */
    public static void deleteAllItemsInvoiceTableTED(Context context) {
        SubscriptionPointModel subscriptionPoint = SubscriptionPoint.load(context);
        if (subscriptionPoint == null || subscriptionPoint.getTableTED() == null) {
            return;
        }
        DataInvoiceSource dataInvoiceSource = new DataInvoiceSource(context);
        dataInvoiceSource.open();
        try {
            dataInvoiceSource.deleteAllInvoices(subscriptionPoint.getTableTED());
        } finally {
            dataInvoiceSource.close();
        }
        showAlertDialog(context, Errors.NO_MONTHLY_RECORDS);
    }


    /**
     * Upraví první záznam (počáteční data) v období bezfaktury podle posledního záznamu zapsané faktury
     *
     * @param context kontext aplikace
     */
    public static void editFirstItemInInvoice(Context context) {
        SubscriptionPointModel subscriptionPoint = SubscriptionPoint.load(context);
        if (subscriptionPoint == null
                || subscriptionPoint.getTableO() == null
                || subscriptionPoint.getTableTED() == null
                || subscriptionPoint.getTableFAK() == null) {
            return;
        }
        String tableO = subscriptionPoint.getTableO();
        String tableTED = subscriptionPoint.getTableTED();
        String tableFAK = subscriptionPoint.getTableFAK();
        DataInvoiceSource dataInvoiceSource = new DataInvoiceSource(context);
        DataMonthlyReadingSource dataMonthlyReadingSource = new DataMonthlyReadingSource(context);
        dataInvoiceSource.open();
        dataMonthlyReadingSource.open();
        try {
            InvoiceModel itemFirstWithoutInvoice = dataInvoiceSource.firstInvoiceByDate(-1L, tableTED);
            InvoiceModel itemLastInvoice = dataInvoiceSource.loadLastInvoiceByDateFromAll(tableFAK);
            MonthlyReadingModel monthlyReading = dataMonthlyReadingSource.loadLastMonthlyReadingByDate(tableO);
            if (monthlyReading == null) {//pokud nejsou měsíční odečty, zobrazí se chyba a smaže se stávající období bez faktury
                showAlertDialog(context, Errors.NO_MONTHLY_RECORDS);
                dataInvoiceSource.deleteAllInvoices(tableTED);
                return;
            }

            String parameters = getFirstMeters(context);

            //pokud je prázdná poslední faktura a prázdný parametr, zobrazí se chyba a smaže se stávající období bez faktury
            if (itemLastInvoice == null && parameters.isEmpty()) {//pokud nejsou žádné faktury, zobrazí se chyba a smaže se stávající období bez faktury
                dataInvoiceSource.deleteAllInvoices(tableTED);
                OwnAlertDialog.showDialog((FragmentActivity) context, context.getResources().getString(R.string.error), context.getResources().getString(R.string.no_invoice_records), null);
                return;
            }

            if (itemFirstWithoutInvoice == null) {
                return;
            }

            Calendar calendar = Calendar.getInstance();
            if (itemLastInvoice != null) {//nastavení poslední faktury
                calendar.setTimeInMillis(itemLastInvoice.getDateTo());
                calendar.add(Calendar.DATE, 1);
                itemFirstWithoutInvoice.setDateFrom(calendar.getTimeInMillis());
                itemFirstWithoutInvoice.setVtStart(itemLastInvoice.getVtEnd());
                itemFirstWithoutInvoice.setNtStart(itemLastInvoice.getNtEnd());
            } else {//nastavení parametrů prvního odečtu
                itemFirstWithoutInvoice.setDateFrom(Long.parseLong(parameters.split(";")[0]));
                itemFirstWithoutInvoice.setVtStart(Double.parseDouble(parameters.split(";")[1]));
                itemFirstWithoutInvoice.setNtStart(Double.parseDouble(parameters.split(";")[2]));
            }

            if (calendar.getTimeInMillis() > monthlyReading.getDate()) {
                showAlertDialog(context, Errors.DATES_IS_NOT_CORRECT);
            }

            dataInvoiceSource.updateInvoice(itemFirstWithoutInvoice.getId(), tableTED, itemFirstWithoutInvoice);
        } finally {
            dataMonthlyReadingSource.close();
            dataInvoiceSource.close();
        }
    }


    /**
     * Zobrazí dialogové okno s chybovou zprávou.
     *
     * @param context kontext aplikace
     * @param error   typ chyby, který se má zobrazit
     */
    private static void showAlertDialog(Context context, Errors error) {
        String title = context.getResources().getString(R.string.error);
        String message = switch (error) {
            case NO_INVOICE_RECORDS ->
                    context.getResources().getString(R.string.no_invoice_records);
            case NO_MONTHLY_RECORDS ->
                    context.getResources().getString(R.string.no_monthly_records);
            case DATES_IS_NOT_CORRECT ->
                    context.getResources().getString(R.string.dates_is_not_correct);
        };
        OwnAlertDialog.showDialog((FragmentActivity) context, title, message);
    }


    /**
     * Načte parametry prvního záznamu
     *
     * @param context kontext aplikace
     * @return String parametry
     */
    private static String getFirstMeters(Context context) {
        SubscriptionPointModel subscriptionPoint = SubscriptionPoint.load(context);
        if (subscriptionPoint == null) {
            return "";
        }
        long idSubscription = subscriptionPoint.getId();
        DataSettingsSource dataSettingsSource = new DataSettingsSource(context);
        dataSettingsSource.open();
        try {
            return dataSettingsSource.loadFirstMeters(idSubscription);
        } finally {
            dataSettingsSource.close();
        }
    }


    /**
     * Načte parametry prvního záznamu a vrátí datum
     *
     * @param parameters parametry
     * @return long datum
     */
    private static long parseParametersDate(String parameters) {
        if (!parameters.isEmpty()) {//načetly se údaje z nastavení
            String[] params = parameters.split(";");
            return Long.parseLong(params[0]);
        }
        return 0L;
    }


    /**
     * Načte parametry prvního záznamu a vrátí pole s hodnotami VT a NT
     *
     * @param parameters parametry
     * @return pole s hodnotami VT a NT
     */
    private static double[] parseParametersVtNt(String parameters) {
        if (!parameters.isEmpty()) {//načetly se údaje z nastavení
            String[] params = parameters.split(";");
            return new double[]{Double.parseDouble(params[1]), Double.parseDouble(params[2])};
        }
        return new double[]{0.0, 0.0};
    }


    /**
     * Výčtový typ Errors představuje různé typy chyb, které mohou nastat.
     */
    private enum Errors {
        NO_INVOICE_RECORDS, // Chyba: Žádné záznamy faktur
        NO_MONTHLY_RECORDS, // Chyba: Žádné měsíční záznamy
        DATES_IS_NOT_CORRECT // Chyba: Data nejsou správná
    }

}
