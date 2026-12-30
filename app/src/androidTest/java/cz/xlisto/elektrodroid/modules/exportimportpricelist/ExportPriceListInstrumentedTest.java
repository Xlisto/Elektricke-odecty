package cz.xlisto.elektrodroid.modules.exportimportpricelist;


import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.UriPermission;
import android.content.pm.ActivityInfo;
import android.net.Uri;
import android.view.View;
import android.widget.TextView;

import androidx.documentfile.provider.DocumentFile;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.google.android.material.navigation.NavigationView;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import cz.xlisto.elektrodroid.MainActivity;
import cz.xlisto.elektrodroid.R;
import cz.xlisto.elektrodroid.databaze.DBHelperPriceList;
import cz.xlisto.elektrodroid.databaze.DataPriceListSource;
import cz.xlisto.elektrodroid.models.PriceListModel;
import cz.xlisto.elektrodroid.models.PriceListSumModel;
import cz.xlisto.elektrodroid.ownview.ViewHelper;
import cz.xlisto.elektrodroid.permission.Permissions;
import cz.xlisto.elektrodroid.shp.ShPBackup;
import cz.xlisto.elektrodroid.utils.JSONPriceList;


/**
 * Regresní instrumentované testy pro export ceníků v {@link ExportPriceListFragment}
 * a {@link DataPriceListSource}.
 * <p>
 * Pracuje výhradně s izolovanými testovacími daty: zálohuje původní databázi ceníků
 * i nastavení složky záloh, testuje vůči vyhrazené testovací SAF složce
 * {@code ElOdecetExportTest} a po každém testu původní stav obnoví.
 */
@RunWith(AndroidJUnit4.class)
public class ExportPriceListInstrumentedTest {

    private static final String TEST_SAF_FOLDER_MARKER = "ElOdecetExportTest";

    private Context targetContext;
    private Uri exportTreeUri;
    private DocumentFile exportFolder;
    private File dbBackupFile;
    private boolean hadOriginalDb;
    private String originalFolderBackup;
    private boolean hadOriginalFolderBackup;


    @Before
    public void setUp() throws Exception {
        targetContext = InstrumentationRegistry.getInstrumentation().getTargetContext();

        // Záloha původní databáze ceníků
        File dbFile = targetContext.getDatabasePath(DBHelperPriceList.DATABASE_NAME_PRICE_LIST);
        hadOriginalDb = dbFile.exists();
        if (hadOriginalDb) {
            dbBackupFile = new File(targetContext.getCacheDir(), "backup_databaze_cenik_test.db");
            copyFile(dbFile, dbBackupFile);
        }
        targetContext.deleteDatabase(DBHelperPriceList.DATABASE_NAME_PRICE_LIST);

        // Vytvoření prázdné testovací databáze ceníků
        DataPriceListSource source = new DataPriceListSource(targetContext);
        source.open();
        source.close();

        // Záloha původního nastavení složky pro export
        ShPBackup shPBackup = new ShPBackup(targetContext);
        originalFolderBackup = shPBackup.get(ShPBackup.FOLDER_BACKUP, "");
        hadOriginalFolderBackup = !originalFolderBackup.isEmpty();

        // Vyhledání vyhrazené testovací SAF složky (ElOdecetExportTest) s trvalým R/W oprávněním
        exportTreeUri = findTestSafTreeUri(targetContext);
        if (exportTreeUri != null) {
            exportFolder = DocumentFile.fromTreeUri(targetContext, exportTreeUri);
            clearTestExportFolder();
            shPBackup.set(ShPBackup.FOLDER_BACKUP, exportTreeUri.toString());
        }
    }


    @After
    public void tearDown() throws Exception {
        try {
            clearTestExportFolder();
        } catch (Exception ignored) {
            // Úklid testovacích souborů nesmí zablokovat obnovu databáze
        }

        // Obnova původního nastavení složky
        ShPBackup shPBackup = new ShPBackup(targetContext);
        if (hadOriginalFolderBackup) {
            shPBackup.set(ShPBackup.FOLDER_BACKUP, originalFolderBackup);
        } else {
            shPBackup.set(ShPBackup.FOLDER_BACKUP, "");
        }

        // Obnova původní databáze ceníků
        targetContext.deleteDatabase(DBHelperPriceList.DATABASE_NAME_PRICE_LIST);
        if (hadOriginalDb && dbBackupFile != null && dbBackupFile.exists()) {
            File dbFile = targetContext.getDatabasePath(DBHelperPriceList.DATABASE_NAME_PRICE_LIST);
            File parent = dbFile.getParentFile();
            if (parent != null && !parent.exists()) {
                //noinspection ResultOfMethodCallIgnored
                parent.mkdirs();
            }
            copyFile(dbBackupFile, dbFile);
            //noinspection ResultOfMethodCallIgnored
            dbBackupFile.delete();
        }
    }


    /**
     * Scénář 2: Běžný export JSON a přepsání existujícího souboru (včetně odmítnutí přepsání).
     */
    @Test
    public void normalExportAndOverwriteExistingJsonFile() throws Exception {
        requireTestSafFolder();

        long validFrom = ViewHelper.parseCalendarFromString("01.01.2026").getTimeInMillis();
        long validTo = ViewHelper.parseCalendarFromString("31.12.2026").getTimeInMillis();

        long id1;
        DataPriceListSource source = new DataPriceListSource(targetContext);
        source.open();
        try {
            id1 = source.insertPriceList(createTestPriceList(
                    "TestStandard2026", "Produkt D02d", "TestFirma", "D02d",
                    4100.0, 0.0, 120.0, 1100.0, 0.0, validFrom, validTo, "ČEZ"));
            source.insertPriceList(createTestPriceList(
                    "TestStandard2026", "Produkt D25d", "TestFirma", "D25d",
                    4200.0, 3100.0, 135.0, 1200.0, 450.0, validFrom, validTo, "ČEZ"));
        } finally {
            source.close();
        }

        String expectedFileName = "TestFirma TestStandard2026 01.01.2026 ČEZ.json";

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> assertTrue(
                    "Testovací SAF složka nemá platné R/W oprávnění",
                    Permissions.getInstance().isPermissionStorage(activity, exportTreeUri)));

            openExportFragment(scenario);
            waitForRecyclerCount(scenario, 1);

            // 1) Běžný export nového JSON souboru
            clickRecyclerItem(scenario, 0);
            onView(withText(R.string.export_price_list_title)).inRoot(isDialog()).check(matches(isDisplayed()));
            onView(withText(R.string.ano)).inRoot(isDialog()).perform(click());

            waitForCondition(() -> {
                DocumentFile f = findExportedFile(expectedFileName);
                return f != null && f.length() > 0;
            }, 5000);

            DocumentFile exportedFile = findExportedFile(expectedFileName);
            assertNotNull("Exportovaný JSON soubor nebyl vytvořen", exportedFile);

            JSONObject firstJson = new JSONObject(readDocumentText(exportedFile));
            JSONObject header = firstJson.getJSONObject("Cenik");
            assertEquals("TestStandard2026", header.getString("Produktova rada"));
            assertEquals("TestFirma", header.getString("Distribucni firma"));
            assertEquals("01.01.2026", header.getString("Datum"));
            assertEquals(2, header.getInt("Pocet"));
            assertEquals("4100.0", firstJson.getJSONArray("produkt0").getString(3));
            assertEquals("ČEZ", firstJson.getJSONArray("produkt0").getString(34));
            assertEquals("4200.0", firstJson.getJSONArray("produkt1").getString(3));

            // 2) Změna dat v DB (delší hodnota i změna názvu produktu)
            source.open();
            try {
                source.updatePriceList(createTestPriceList(
                        "TestStandard2026", "Produkt D02d Upraveny", "TestFirma", "D02d",
                        5999.5, 0.0, 120.0, 1100.0, 0.0, validFrom, validTo, "ČEZ"), id1);
            } finally {
                source.close();
            }

            // Odmítnutí přepsání ("NE") nesmí soubor přepsat
            clickRecyclerItem(scenario, 0);
            onView(withText(R.string.ano)).inRoot(isDialog()).perform(click());
            waitForDialogWithTextDisplayed(expectedFileName);
            onView(withText(R.string.ne)).inRoot(isDialog()).perform(click());
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();

            JSONObject afterDeclineJson = new JSONObject(readDocumentText(findExportedFile(expectedFileName)));
            assertEquals("4100.0", afterDeclineJson.getJSONArray("produkt0").getString(3));

            // Potvrzení přepsání ("ANO") musí přepsat soubor novým obsahem
            clickRecyclerItem(scenario, 0);
            onView(withText(R.string.ano)).inRoot(isDialog()).perform(click());
            waitForDialogWithTextDisplayed(expectedFileName);
            onView(withText(R.string.ano)).inRoot(isDialog()).perform(click());

            waitForCondition(() -> {
                try {
                    DocumentFile f = findExportedFile(expectedFileName);
                    return f != null && readDocumentText(f).contains("5999.5");
                } catch (IOException e) {
                    return false;
                }
            }, 5000);

            JSONObject overwrittenJson = new JSONObject(readDocumentText(findExportedFile(expectedFileName)));
            assertEquals(2, overwrittenJson.getJSONObject("Cenik").getInt("Pocet"));
            assertEquals("Produkt D02d Upraveny", overwrittenJson.getJSONArray("produkt0").getString(1));
            assertEquals("5999.5", overwrittenJson.getJSONArray("produkt0").getString(3));
            assertEquals("4200.0", overwrittenJson.getJSONArray("produkt1").getString(3));

            // 3) Přepsání kratším obsahem (ověření validního JSON bez zbytkových bajtů na konci)
            source.open();
            try {
                source.updatePriceList(createTestPriceList(
                        "TestStandard2026", "D02d", "TestFirma", "D02d",
                        99.0, 0.0, 120.0, 1100.0, 0.0, validFrom, validTo, "ČEZ"), id1);
            } finally {
                source.close();
            }

            clickRecyclerItem(scenario, 0);
            onView(withText(R.string.ano)).inRoot(isDialog()).perform(click());
            waitForDialogWithTextDisplayed(expectedFileName);
            onView(withText(R.string.ano)).inRoot(isDialog()).perform(click());

            waitForCondition(() -> {
                try {
                    DocumentFile f = findExportedFile(expectedFileName);
                    return f != null && readDocumentText(f).contains("\"99.0\"");
                } catch (IOException e) {
                    return false;
                }
            }, 5000);

            String shorterRaw = readDocumentText(findExportedFile(expectedFileName));
            JSONObject shorterJson = new JSONObject(shorterRaw);
            assertEquals("D02d", shorterJson.getJSONArray("produkt0").getString(1));
            assertEquals("99.0", shorterJson.getJSONArray("produkt0").getString(3));
            assertTrue("JSON po přepsání kratším obsahem nesmí obsahovat zbytkové znaky za konečnou závorkou: " + shorterRaw,
                    shorterRaw.trim().endsWith("}"));
        }
    }


    /**
     * Scénář 3: Ceníky stejné produktové řady a data platnosti pro ČEZ, EG.D a PRE.
     * Ověří oddělené zobrazení v seznamu i přesný, vzájemně oddělený obsah exportovaných JSON souborů.
     */
    @Test
    public void sameSeriesAndDateForCezEgdPreDisplayedSeparatelyAndExportedCleanly() throws Exception {
        requireTestSafFolder();

        long validFrom = ViewHelper.parseCalendarFromString("01.01.2026").getTimeInMillis();
        long validTo = ViewHelper.parseCalendarFromString("31.12.2026").getTimeInMillis();
        String sharedSeries = "SpolecnaRada_2026%";
        String sharedCompany = "SpolecnyDodavatel";

        DataPriceListSource source = new DataPriceListSource(targetContext);
        source.open();
        try {
            // ČEZ - 1 sazba
            source.insertPriceList(createTestPriceList(
                    sharedSeries, "Produkt CEZ", sharedCompany, "D02d",
                    3100.0, 0.0, 101.0, 1110.0, 0.0, validFrom, validTo, "ČEZ"));
            // EG.D - 2 sazby
            source.insertPriceList(createTestPriceList(
                    sharedSeries, "Produkt EGD 1", sharedCompany, "D02d",
                    3200.0, 0.0, 102.0, 1210.0, 0.0, validFrom, validTo, "EG.D"));
            source.insertPriceList(createTestPriceList(
                    sharedSeries, "Produkt EGD 2", sharedCompany, "D25d",
                    3250.0, 2250.0, 122.0, 1220.0, 420.0, validFrom, validTo, "EG.D"));
            // PRE - 1 sazba
            source.insertPriceList(createTestPriceList(
                    sharedSeries, "Produkt PRE", sharedCompany, "D26d",
                    3300.0, 2300.0, 103.0, 1310.0, 430.0, validFrom, validTo, "PRE"));
        } finally {
            source.close();
        }

        // Ověření DB souhrnu i přesného dotazu readExportPriceList
        source.open();
        ArrayList<PriceListSumModel> summary;
        try {
            summary = source.readSumPriceList();
            assertEquals("Souhrn ceníků musí rozdělit ČEZ, EG.D a PRE do 3 skupin", 3, summary.size());
            for (PriceListSumModel item : summary) {
                ArrayList<PriceListModel> rows = source.readExportPriceList(item);
                assertEquals("Počet řádků z readExportPriceList musí odpovídat item.count()", item.count(), rows.size());
                for (PriceListModel row : rows) {
                    assertEquals(item.area(), row.getDistribution());
                    assertEquals(item.rada(), row.getSeries());
                    assertEquals(item.firma(), row.getCompany());
                    assertEquals(item.datum(), (long) row.getValidFrom());
                }
            }
        } finally {
            source.close();
        }

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openExportFragment(scenario);
            waitForRecyclerCount(scenario, 3);

            // Ověření odděleného zobrazení všech 3 položek v RecyclerView
            List<String> displayedAreas = new ArrayList<>();
            scenario.onActivity(activity -> {
                RecyclerView rv = activity.findViewById(R.id.recyclerViewExport);
                assertNotNull(rv);
                RecyclerView.Adapter<?> adapter = rv.getAdapter();
                assertNotNull(adapter);
                assertEquals(3, adapter.getItemCount());
                for (int idx = 0; idx < 3; idx++) {
                    RecyclerView.ViewHolder vh = rv.findViewHolderForAdapterPosition(idx);
                    assertNotNull("Položka " + idx + " nebyla vykreslena", vh);
                    TextView tvRada = vh.itemView.findViewById(R.id.tvExportRada);
                    TextView tvArea = vh.itemView.findViewById(R.id.tvExportArea);
                    TextView tvDate = vh.itemView.findViewById(R.id.tvExportDate);
                    TextView tvFirma = vh.itemView.findViewById(R.id.tvExportFirma);
                    assertEquals(sharedSeries, tvRada.getText().toString());
                    assertEquals(sharedCompany, tvFirma.getText().toString());
                    assertTrue(tvDate.getText().toString().contains("01.01.2026"));
                    displayedAreas.add(tvArea.getText().toString());
                }
            });

            assertTrue("V seznamu chybí ČEZ: " + displayedAreas,
                    displayedAreas.stream().anyMatch(s -> s.contains("ČEZ")));
            assertTrue("V seznamu chybí EG.D: " + displayedAreas,
                    displayedAreas.stream().anyMatch(s -> s.contains("EG.D")));
            assertTrue("V seznamu chybí PRE: " + displayedAreas,
                    displayedAreas.stream().anyMatch(s -> s.contains("PRE")));

            // Export každé ze 3 položek přes UI
            for (int idx = 0; idx < 3; idx++) {
                clickRecyclerItem(scenario, idx);
                onView(withText(R.string.export_price_list_title)).inRoot(isDialog()).check(matches(isDisplayed()));
                onView(withText(R.string.ano)).inRoot(isDialog()).perform(click());
                final int expectedFileCount = idx + 1;
                waitForCondition(() -> listExportedFiles().size() == expectedFileCount, 5000);
            }
        }

        // Ověření obsahu všech 3 exportovaných JSON souborů
        DocumentFile cezFile = findExportedFile(sharedCompany + " " + sharedSeries + " 01.01.2026 ČEZ.json");
        DocumentFile egdFile = findExportedFile(sharedCompany + " " + sharedSeries + " 01.01.2026 EG.D.json");
        DocumentFile preFile = findExportedFile(sharedCompany + " " + sharedSeries + " 01.01.2026 PRE.json");

        assertNotNull("Chybí JSON pro ČEZ", cezFile);
        assertNotNull("Chybí JSON pro EG.D", egdFile);
        assertNotNull("Chybí JSON pro PRE", preFile);

        JSONObject cezJson = new JSONObject(readDocumentText(cezFile));
        assertEquals(1, cezJson.getJSONObject("Cenik").getInt("Pocet"));
        assertEquals("ČEZ", cezJson.getJSONArray("produkt0").getString(34));
        assertEquals("3100.0", cezJson.getJSONArray("produkt0").getString(3));
        assertFalse("JSON pro ČEZ nesmí obsahovat produkt1", cezJson.has("produkt1"));

        JSONObject egdJson = new JSONObject(readDocumentText(egdFile));
        assertEquals(2, egdJson.getJSONObject("Cenik").getInt("Pocet"));
        assertEquals("EG.D", egdJson.getJSONArray("produkt0").getString(34));
        assertEquals("EG.D", egdJson.getJSONArray("produkt1").getString(34));
        assertEquals("3200.0", egdJson.getJSONArray("produkt0").getString(3));
        assertEquals("3250.0", egdJson.getJSONArray("produkt1").getString(3));
        assertFalse("JSON pro EG.D nesmí obsahovat produkt2", egdJson.has("produkt2"));

        JSONObject preJson = new JSONObject(readDocumentText(preFile));
        assertEquals(1, preJson.getJSONObject("Cenik").getInt("Pocet"));
        assertEquals("PRE", preJson.getJSONArray("produkt0").getString(34));
        assertEquals("3300.0", preJson.getJSONArray("produkt0").getString(3));
        assertFalse("JSON pro PRE nesmí obsahovat produkt1", preJson.has("produkt1"));

        // Ověření zpětného parsování přes produkční JSONPriceList
        JSONPriceList jsonPriceList = new JSONPriceList();
        ArrayList<PriceListModel> parsedCez = jsonPriceList.getPriceList(targetContext, cezFile);
        ArrayList<PriceListModel> parsedEgd = jsonPriceList.getPriceList(targetContext, egdFile);
        ArrayList<PriceListModel> parsedPre = jsonPriceList.getPriceList(targetContext, preFile);
        assertEquals(1, parsedCez.size());
        assertEquals("ČEZ", parsedCez.get(0).getDistribution());
        assertEquals(2, parsedEgd.size());
        assertEquals("EG.D", parsedEgd.get(0).getDistribution());
        assertEquals("EG.D", parsedEgd.get(1).getDistribution());
        assertEquals(1, parsedPre.size());
        assertEquals("PRE", parsedPre.get(0).getDistribution());
    }


    /**
     * Scénář 4: Potvrzení exportu (i potvrzení přepsání) po otočení obrazovky.
     */
    @Test
    public void confirmExportAndOverwriteAfterScreenRotation() throws Exception {
        requireTestSafFolder();

        long validFrom = ViewHelper.parseCalendarFromString("01.02.2026").getTimeInMillis();
        long validTo = ViewHelper.parseCalendarFromString("31.12.2026").getTimeInMillis();

        long id;
        DataPriceListSource source = new DataPriceListSource(targetContext);
        source.open();
        try {
            id = source.insertPriceList(createTestPriceList(
                    "RotaceRada", "Produkt Rotace", "RotaceFirma", "D02d",
                    4444.0, 0.0, 111.0, 1150.0, 0.0, validFrom, validTo, "PRE"));
        } finally {
            source.close();
        }

        String expectedFileName = "RotaceFirma RotaceRada 01.02.2026 PRE.json";

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(a -> a.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();

            openExportFragment(scenario);
            waitForRecyclerCount(scenario, 1);

            // Otevřít potvrzovací dialog exportu a otočit na šířku
            clickRecyclerItem(scenario, 0);
            onView(withText(R.string.export_price_list_title)).inRoot(isDialog()).check(matches(isDisplayed()));

            scenario.onActivity(a -> a.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE));
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            waitForDialogDisplayed(R.string.export_price_list_title);

            // Potvrdit export po otočení obrazovky
            onView(withText(R.string.ano)).inRoot(isDialog()).perform(click());

            waitForCondition(() -> {
                DocumentFile f = findExportedFile(expectedFileName);
                return f != null && f.length() > 0;
            }, 5000);

            JSONObject firstJson = new JSONObject(readDocumentText(findExportedFile(expectedFileName)));
            assertEquals("4444.0", firstJson.getJSONArray("produkt0").getString(3));

            // Upravit cenu a otestovat otočení i při otevřeném dialogu pro přepsání souboru
            source.open();
            try {
                source.updatePriceList(createTestPriceList(
                        "RotaceRada", "Produkt Rotace", "RotaceFirma", "D02d",
                        6789.0, 0.0, 111.0, 1150.0, 0.0, validFrom, validTo, "PRE"), id);
            } finally {
                source.close();
            }

            clickRecyclerItem(scenario, 0);
            onView(withText(R.string.ano)).inRoot(isDialog()).perform(click());
            waitForDialogWithTextDisplayed(expectedFileName);

            // Otočit zpět na výšku při otevřeném dialogu pro přepsání
            scenario.onActivity(a -> a.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            waitForDialogWithTextDisplayed(expectedFileName);

            onView(withText(R.string.ano)).inRoot(isDialog()).perform(click());

            waitForCondition(() -> {
                try {
                    DocumentFile f = findExportedFile(expectedFileName);
                    return f != null && readDocumentText(f).contains("6789.0");
                } catch (IOException e) {
                    return false;
                }
            }, 5000);

            JSONObject overwrittenJson = new JSONObject(readDocumentText(findExportedFile(expectedFileName)));
            assertEquals("6789.0", overwrittenJson.getJSONArray("produkt0").getString(3));
        }
    }


    /**
     * Scénář 5: Prázdný výsledek databázového dotazu (i neúplný počet řádků) po potvrzení exportu.
     * Aplikace nesmí spadnout ani vytvořit prázdný soubor.
     */
    @Test
    public void emptyDatabaseQueryAfterConfirmDoesNotCrashOrCreateEmptyFile() throws Exception {
        requireTestSafFolder();

        long validFrom = ViewHelper.parseCalendarFromString("01.03.2026").getTimeInMillis();
        long validTo = ViewHelper.parseCalendarFromString("31.12.2026").getTimeInMillis();

        long id1;
        long id2;
        DataPriceListSource source = new DataPriceListSource(targetContext);
        source.open();
        try {
            id1 = source.insertPriceList(createTestPriceList(
                    "SmazanaRada", "Produkt 1", "TestFirmaEmpty", "D02d",
                    3500.0, 0.0, 100.0, 1100.0, 0.0, validFrom, validTo, "ČEZ"));
            id2 = source.insertPriceList(createTestPriceList(
                    "SmazanaRada", "Produkt 2", "TestFirmaEmpty", "D25d",
                    3600.0, 2600.0, 110.0, 1200.0, 400.0, validFrom, validTo, "ČEZ"));
        } finally {
            source.close();
        }

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            openExportFragment(scenario);
            waitForRecyclerCount(scenario, 1);

            // Otevřít potvrzovací dialog
            clickRecyclerItem(scenario, 0);
            onView(withText(R.string.export_price_list_title)).inRoot(isDialog()).check(matches(isDisplayed()));

            // Smazat všechny řádky vybraného ceníku z DB ještě před kliknutím na ANO
            source.open();
            try {
                source.deletePriceList(id1);
                source.deletePriceList(id2);
            } finally {
                source.close();
            }

            // Potvrdit export -> databázový dotaz vrátí prázdný seznam
            onView(withText(R.string.ano)).inRoot(isDialog()).perform(click());
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            Thread.sleep(500);

            // Aktivita i fragment musí zůstat živé a bez pádu
            scenario.onActivity(activity -> {
                assertFalse("Aktivita nesmí skončit pádem", activity.isFinishing());
                Fragment current = activity.getSupportFragmentManager().findFragmentById(R.id.fragmentContainerView);
                assertTrue("ExportPriceListFragment musí zůstat aktivní", current instanceof ExportPriceListFragment);
            });

            // Nesmí vzniknout žádný (ani prázdný) soubor
            assertEquals("Při prázdném výsledku DB dotazu nesmí vzniknout žádný soubor",
                    0, listExportedFiles().size());
        }
    }


    private void requireTestSafFolder() {
        Assume.assumeTrue(
                "Vyhrazená testovací SAF složka (" + TEST_SAF_FOLDER_MARKER + ") nemá v emulátoru udělené trvalé R/W oprávnění.",
                exportTreeUri != null && exportFolder != null && exportFolder.canWrite()
        );
    }


    private static Uri findTestSafTreeUri(Context context) {
        List<UriPermission> permissions = context.getContentResolver().getPersistedUriPermissions();
        for (UriPermission permission : permissions) {
            if (permission.isReadPermission() && permission.isWritePermission()
                    && permission.getUri().toString().contains(TEST_SAF_FOLDER_MARKER)) {
                return permission.getUri();
            }
        }
        return null;
    }


    private void clearTestExportFolder() {
        if (exportFolder == null) return;
        for (DocumentFile file : exportFolder.listFiles()) {
            file.delete();
        }
    }


    private DocumentFile findExportedFile(String fileName) {
        if (exportFolder == null) return null;
        return exportFolder.findFile(fileName);
    }


    private List<DocumentFile> listExportedFiles() {
        List<DocumentFile> result = new ArrayList<>();
        if (exportFolder == null) return result;
        for (DocumentFile file : exportFolder.listFiles()) {
            if (!file.isDirectory()) {
                result.add(file);
            }
        }
        return result;
    }


    private String readDocumentText(DocumentFile file) throws IOException {
        assertNotNull("Soubor neexistuje", file);
        StringBuilder sb = new StringBuilder();
        try (InputStream is = targetContext.getContentResolver().openInputStream(file.getUri());
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }


    private void openExportFragment(ActivityScenario<MainActivity> scenario) {
        scenario.onActivity(activity -> {
            NavigationView navigationView = activity.findViewById(R.id.nav_view);
            assertNotNull("NavigationView nenalezeno", navigationView);
            navigationView.getMenu().performIdentifierAction(R.id.menu_export_price_list, 0);
            activity.getSupportFragmentManager().executePendingTransactions();
        });
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }


    private void waitForRecyclerCount(ActivityScenario<MainActivity> scenario, int expectedCount) throws Exception {
        waitForCondition(() -> {
            final int[] count = {-1};
            scenario.onActivity(activity -> {
                RecyclerView rv = activity.findViewById(R.id.recyclerViewExport);
                if (rv != null && rv.getAdapter() != null) {
                    count[0] = rv.getAdapter().getItemCount();
                }
            });
            return count[0] == expectedCount;
        }, 5000);
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }


    private void clickRecyclerItem(ActivityScenario<MainActivity> scenario, int position) throws Exception {
        waitForCondition(() -> {
            final boolean[] clicked = {false};
            scenario.onActivity(activity -> {
                RecyclerView rv = activity.findViewById(R.id.recyclerViewExport);
                if (rv == null) return;
                rv.scrollToPosition(position);
                RecyclerView.ViewHolder vh = rv.findViewHolderForAdapterPosition(position);
                if (vh != null) {
                    View target = vh.itemView.findViewById(R.id.rlExportItem);
                    if (target != null) {
                        target.performClick();
                        clicked[0] = true;
                    }
                }
            });
            return clicked[0];
        }, 5000);
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }


    private void waitForDialogDisplayed(int stringResId) throws Exception {
        waitForCondition(() -> {
            try {
                onView(withText(stringResId)).inRoot(isDialog()).check(matches(isDisplayed()));
                return true;
            } catch (Throwable t) {
                return false;
            }
        }, 5000);
    }


    private void waitForDialogWithTextDisplayed(String substring) throws Exception {
        waitForCondition(() -> {
            try {
                onView(withText(containsString(substring))).inRoot(isDialog()).check(matches(isDisplayed()));
                return true;
            } catch (Throwable t) {
                return false;
            }
        }, 5000);
    }


    private interface Condition {

        boolean check();

    }


    private static void waitForCondition(Condition condition, long timeoutMs) throws Exception {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (condition.check()) {
                return;
            }
            //noinspection BusyWait
            Thread.sleep(100);
        }
        assertTrue("Podmínka nebyla splněna v časovém limitu " + timeoutMs + " ms", condition.check());
    }


    private static PriceListModel createTestPriceList(
            String series, String product, String company, String rate,
            double priceVT, double priceNT, double monthlyPayment,
            double distVT, double distNT, long validFrom, long validTo, String distribution) {
        return new PriceListModel(
                0L, series, product, company,
                priceVT, priceNT, monthlyPayment, 28.3, rate,
                distVT, distNT,
                10.0, 20.0, 30.0, 40.0, 50.0, 60.0, 70.0, 80.0, 90.0, 100.0,
                110.0, 120.0, 130.0, 140.0, 150.0,
                170.0, 15.0, 50.0, 495.0, 0.0, 4.0,
                validFrom, validTo, 21.0, distribution,
                "TestAutor", validFrom, "test@example.com"
        );
    }


    private static void copyFile(File src, File dst) throws IOException {
        try (FileInputStream in = new FileInputStream(src);
             FileOutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) > 0) {
                out.write(buf, 0, len);
            }
        }
    }

}
