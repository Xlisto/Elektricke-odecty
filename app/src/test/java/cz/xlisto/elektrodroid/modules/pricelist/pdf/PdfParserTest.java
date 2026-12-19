package cz.xlisto.elektrodroid.modules.pricelist.pdf;


import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;
import java.util.List;

import cz.xlisto.elektrodroid.models.PriceListModel;
import cz.xlisto.elektrodroid.utils.Calculation;


/**
 * Unit testy pro PDF parsery ceníků (ČEZ, PRE, E.ON).
 */
public class PdfParserTest {

    private static final String CEZ_SAMPLE_TEXT =
            """
                    Ceník elektřiny pro domácnosti
                    Elektřina na dobu neurčitou
                    www.cez.cz
                    Účinnost obchodních cen: od 1. 1. 2026
                    Distribuční území: ČEZ Distribuce, a.s.
                    1 Vysoký tarif Kč/MWh (3 190,08) (3 190,08) (3 272,73) (3 272,73) (3 272,73) (3 421,49) (3 421,49) (3 421,49) (3 421,49) (3 190,08)
                    2 Nízký tarif Kč/MWh – – (3 057,85) (3 057,85) (3 016,53) (3 322,31) (3 322,31) (3 322,31) (3 322,31) (3 190,08)
                    3 Stálá platba Kč/měsíc (135,00) (135,00) (121,00) (121,00) (121,00) (121,00) (121,00) (121,00) (121,00) (121,00)
                    """;

    private static final String PRE_SAMPLE_TEXT = "PREdistribuce, a. s.\nPRE PROUD EKO 10/2026\nCeník elektřiny pro domácnosti platný od 1. 10. 2026\n";

    private static final String EON_SAMPLE_TEXT = "E.ON Energie, a.s.\nEG.D, s.r.o.\nCeník Komplet elektřina MAX na 3 roky 11/26\nObchodní cena za elektřinu platná od 4. 11. 2026\n";

    private static final String CENTROPOL_SAMPLE_TEXT = "CENTROPOL ENERGY, a. s.\nCENÍK ELEKTŘINY SPOLEČNOSTI CENTROPOL ENERGY, a.s.\nProdukt/Ceník: FIXNĚ ONLINE PRO ZAČÁTEK na 3 roky\nDistribuční území: ČEZ Distribuce, a.s.\nCeník je účinný od 4.11.2026\n";

    private static final String MND_SAMPLE_TEXT = "MND Energie a.s.\nProdukt Proud - Domácnosti\nCeny obchodní za elektřinu pro domácnosti s DPH [bez DPH] platné od 1. 1. 2026 v distribuční oblasti EG.D, s.r.o.\n";

    private static final String INNOGY_SAMPLE_TEXT = "innogy Energie, s.r.o.\nelektřina Optimal 36 CENÍK ELEKTŘINY V KATEGORII DOMÁCNOST\nCeník je platný od 1. 11. 2026.\nč připojeno k distribuční soustavě EG.D, s.r.o.\n";

    @Test
    public void testRealEonPdfFiles() throws Exception {
        String[] paths = {
                "C:/Users/Xlisto/Downloads/EON_CENIK/cenik--komplet--elektrina--max--na--3--roky--11_26-----distribucni--uzemi--eg.d.pdf",
                "C:/Users/Xlisto/Downloads/EON_CENIK/cenik--komplet--elektrina--max--na--3--roky--11_26-----distribucni--uzemi--cez.pdf",
                "C:/Users/Xlisto/Downloads/EON_CENIK/cenik--komplet--elektrina--max--na--3--roky--11_26-----distribucni--uzemi--pre.pdf"
        };
        for (String path : paths) {
            java.io.File file = new java.io.File(path);
            if (!file.exists()) continue;

            try (org.apache.pdfbox.pdmodel.PDDocument doc = org.apache.pdfbox.Loader.loadPDF(file)) {
                org.apache.pdfbox.text.PDFTextStripper stripper = new org.apache.pdfbox.text.PDFTextStripper();
                stripper.setSortByPosition(true);
                String text = stripper.getText(doc);

                List<PriceListModel> result = PdfParserFactory.parsePdf(null, text);
                assertEquals("E.ON ceník z " + file.getName() + " by měl mít 10 sazeb", 10, result.size());
                assertTrue("VT cena u D 01d by měla být > 0", result.get(0).getPriceVT() > 0);
                assertTrue("Stálý plat u D 01d by měl být > 0", result.get(0).getMonthlyPayment() > 0);
            }
        }
    }


    @Test
    public void testCezPdfParser() {
        CezPdfParser parser = new CezPdfParser();
        assertTrue("ČEZ parser by měl detekovat text", parser.canParse(CEZ_SAMPLE_TEXT));

        List<PriceListModel> items = parser.parse(CEZ_SAMPLE_TEXT);
        assertNotNull(items);
        assertEquals("ČEZ ceník by měl obsahovat 10 sazeb", 10, items.size());

        PriceListModel d01 = items.get(0);
        assertEquals("D 01d", d01.getRate());
        assertEquals("Elektřina na dobu neurčitou", d01.getSeries());
        assertEquals("Standard", d01.getProduct());
        assertEquals("ČEZ Prodej, a.s.", d01.getCompany());
        assertEquals("ČEZ", d01.getDistribution());
        assertEquals(3190.08, d01.getPriceVT(), 0.01);
        assertEquals(0.0, d01.getPriceNT(), 0.01);
        assertEquals(135.00, d01.getMonthlyPayment(), 0.01);

        // Kontrola zastropování platnosti do konce roku (31.12.2026)
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(d01.getValidTo());
        assertEquals(2026, cal.get(Calendar.YEAR));
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH));
        assertEquals(31, cal.get(Calendar.DAY_OF_MONTH));

        // Křížová kontrola správnosti podle číslovaných řádků ceníku
        assertTrue("Křížová kontrola podle číslovaných řádků by měla projít", parser.validateRowCalculations(CEZ_SAMPLE_TEXT, items));
    }


    @Test
    public void testPrePdfParser() {
        PrePdfParser parser = new PrePdfParser();
        assertTrue("PRE parser by měl detekovat text", parser.canParse(PRE_SAMPLE_TEXT));

        List<PriceListModel> items = parser.parse(PRE_SAMPLE_TEXT);
        assertNotNull(items);
        assertEquals("PRE ceník by měl obsahovat 10 sazeb", 10, items.size());

        PriceListModel d01 = items.get(0);
        assertEquals("D 01d", d01.getRate());
        assertEquals("PRE PROUD EKO 10/2026", d01.getSeries());
        assertEquals("KLASIK 24", d01.getProduct());
        assertEquals("Pražská energetika, a. s.", d01.getCompany());
        assertEquals("PRE", d01.getDistribution());

        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(d01.getValidTo());
        assertEquals(2026, cal.get(Calendar.YEAR));
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH));
        assertEquals(31, cal.get(Calendar.DAY_OF_MONTH));
    }


    @Test
    public void testEonPdfParser() {
        EonPdfParser parser = new EonPdfParser();
        assertTrue("E.ON parser by měl detekovat text", parser.canParse(EON_SAMPLE_TEXT));

        List<PriceListModel> items = parser.parse(EON_SAMPLE_TEXT);
        assertNotNull(items);
        assertEquals("E.ON ceník by měl obsahovat 10 sazeb", 10, items.size());

        PriceListModel d01 = items.get(0);
        assertEquals("D 01d", d01.getRate());
        assertEquals("Komplet elektřina MAX na 3 roky 11/26", d01.getSeries());
        assertEquals("Klasik", d01.getProduct());
        assertEquals("E.ON Energie, a.s.", d01.getCompany());
        assertEquals("EG.D", d01.getDistribution());

        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(d01.getValidTo());
        assertEquals(2026, cal.get(Calendar.YEAR));
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH));
        assertEquals(31, cal.get(Calendar.DAY_OF_MONTH));

        // Křížová kontrola správnosti podle číslovaných řádků ceníku
        assertTrue("Křížová kontrola podle číslovaných řádků by měla projít", parser.validateRowCalculations(EON_SAMPLE_TEXT, items));
    }


    @Test
    public void testCentropolPdfParser() {
        CentropolPdfParser parser = new CentropolPdfParser();
        assertTrue("Centropol parser by měl detekovat text", parser.canParse(CENTROPOL_SAMPLE_TEXT));

        List<PriceListModel> items = parser.parse(CENTROPOL_SAMPLE_TEXT);
        assertNotNull(items);
        assertEquals("Centropol ceník by měl obsahovat 10 sazeb", 10, items.size());

        PriceListModel d01 = items.get(0);
        assertEquals("D 01d", d01.getRate());
        assertEquals("FIXNĚ ONLINE PRO ZAČÁTEK na 3 roky", d01.getSeries());
        assertEquals("Základní ceník", d01.getProduct());
        assertEquals("CENTROPOL ENERGY, a. s.", d01.getCompany());
        assertEquals("ČEZ", d01.getDistribution());

        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(d01.getValidTo());
        assertEquals(2026, cal.get(Calendar.YEAR));
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH));
        assertEquals(31, cal.get(Calendar.DAY_OF_MONTH));
    }


    @Test
    public void testMndPdfParser() {
        MndPdfParser parser = new MndPdfParser();
        assertTrue("MND parser by měl detekovat text", parser.canParse(MND_SAMPLE_TEXT));

        List<PriceListModel> items = parser.parse(MND_SAMPLE_TEXT);
        assertNotNull(items);
        assertEquals("MND ceník by měl obsahovat 10 sazeb", 10, items.size());

        PriceListModel d01 = items.get(0);
        assertEquals("D 01d", d01.getRate());
        assertEquals("Proud - Domácnosti", d01.getSeries());
        assertEquals("Standard", d01.getProduct());
        assertEquals("MND Energie a.s.", d01.getCompany());
        assertEquals("EG.D", d01.getDistribution());

        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(d01.getValidTo());
        assertEquals(2026, cal.get(Calendar.YEAR));
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH));
        assertEquals(31, cal.get(Calendar.DAY_OF_MONTH));
    }


    @Test
    public void testInnogyPdfParser() {
        InnogyPdfParser parser = new InnogyPdfParser();
        assertTrue("innogy parser by měl detekovat text", parser.canParse(INNOGY_SAMPLE_TEXT));

        List<PriceListModel> items = parser.parse(INNOGY_SAMPLE_TEXT);
        assertNotNull(items);
        assertEquals("innogy ceník by měl obsahovat 10 sazeb", 10, items.size());

        PriceListModel d01 = items.get(0);
        assertEquals("D 01d", d01.getRate());
        assertEquals("elektřina Optimal 36", d01.getSeries());
        assertEquals("STANDARD", d01.getProduct());
        assertEquals("innogy Energie, s.r.o.", d01.getCompany());
        assertEquals("EG.D", d01.getDistribution());

        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(d01.getValidTo());
        assertEquals(2026, cal.get(Calendar.YEAR));
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH));
        assertEquals(31, cal.get(Calendar.DAY_OF_MONTH));
    }


    @Test
    public void testParserFactory() {
        List<PriceListModel> cezItems = PdfParserFactory.parsePdf(null, CEZ_SAMPLE_TEXT);
        assertEquals(10, cezItems.size());
        assertEquals("ČEZ Prodej, a.s.", cezItems.get(0).getCompany());

        List<PriceListModel> preItems = PdfParserFactory.parsePdf(null, PRE_SAMPLE_TEXT);
        assertEquals(10, preItems.size());
        assertEquals("Pražská energetika, a. s.", preItems.get(0).getCompany());

        List<PriceListModel> eonItems = PdfParserFactory.parsePdf(null, EON_SAMPLE_TEXT);
        assertEquals(10, eonItems.size());
        assertEquals("E.ON Energie, a.s.", eonItems.get(0).getCompany());

        List<PriceListModel> mndItems = PdfParserFactory.parsePdf(null, MND_SAMPLE_TEXT);
        assertEquals(10, mndItems.size());
        assertEquals("MND Energie a.s.", mndItems.get(0).getCompany());
    }


    @Test
    public void testFormatSazba() {
        assertEquals("D 01d", PdfParserUtils.formatSazba("D01d"));
        assertEquals("D 01d", PdfParserUtils.formatSazba("D 01d"));
        assertEquals("D 26d", PdfParserUtils.formatSazba("D26d"));
        assertEquals("D 26d", PdfParserUtils.formatSazba("D 26d"));
        assertEquals("D 61d", PdfParserUtils.formatSazba("D61d"));
        assertEquals("C 01d", PdfParserUtils.formatSazba("C01d"));
    }


    @Test
    public void test2025PreSeptemberSplit() {
        String eon2025Text = "E.ON Energie, a.s.\nEG.D, s.r.o.\nCeník Komplet elektřina MAX bez závazku\nObchodní cena za elektřinu platná od 1. 1. 2025\n";
        EonPdfParser parser = new EonPdfParser();
        List<PriceListModel> items = parser.parse(eon2025Text);
        assertNotNull(items);
        assertEquals("Ceník z počátku roku 2025 by měl generovat 20 položek (10 sazeb × 2 období)", 20, items.size());

        PriceListModel period1 = items.get(0);
        Calendar cal1 = Calendar.getInstance();
        cal1.setTimeInMillis(period1.getValidTo());
        assertEquals(2025, cal1.get(Calendar.YEAR));
        assertEquals(Calendar.AUGUST, cal1.get(Calendar.MONTH));
        assertEquals(31, cal1.get(Calendar.DAY_OF_MONTH));
        assertEquals(10.84, period1.getActivity(), 0.01);

        PriceListModel period2 = items.get(1);
        Calendar cal2Start = Calendar.getInstance();
        cal2Start.setTimeInMillis(period2.getValidFrom());
        assertEquals(2025, cal2Start.get(Calendar.YEAR));
        assertEquals(Calendar.SEPTEMBER, cal2Start.get(Calendar.MONTH));
        assertEquals(1, cal2Start.get(Calendar.DAY_OF_MONTH));

        Calendar cal2End = Calendar.getInstance();
        cal2End.setTimeInMillis(period2.getValidTo());
        assertEquals(2025, cal2End.get(Calendar.YEAR));
        assertEquals(Calendar.DECEMBER, cal2End.get(Calendar.MONTH));
        assertEquals(31, cal2End.get(Calendar.DAY_OF_MONTH));
        assertEquals(12.45, period2.getActivity(), 0.01);
    }


    @Test
    public void testCalculateEndOfYear() {
        long startMillis = PdfParserUtils.parseDateToMillis("1.10.2026");
        long endOfYearMillis = PdfParserUtils.calculateEndOfYear(startMillis);

        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(endOfYearMillis);
        assertEquals(2026, cal.get(Calendar.YEAR));
        assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH));
        assertEquals(31, cal.get(Calendar.DAY_OF_MONTH));
        assertEquals(23, cal.get(Calendar.HOUR_OF_DAY));
        assertEquals(59, cal.get(Calendar.MINUTE));
        assertEquals(59, cal.get(Calendar.SECOND));
    }


    @Test
    public void testFuture2028UnreleasedRegulatedPrices() {
        String innogy2028Text = "innogy Energie, s.r.o.\nelektřina Standard 280101 CENÍK ELEKTŘINY V KATEGORII DOMÁCNOST\nCeník je platný od 1. 1. 2028.\npřipojeno k distribuční soustavě EG.D, s.r.o.\n";
        InnogyPdfParser parser = new InnogyPdfParser();
        assertTrue("Innogy parser by měl detekovat text pro rok 2028", parser.canParse(innogy2028Text));

        List<PriceListModel> items = PdfParserFactory.parsePdf(null, innogy2028Text);
        assertNotNull(items);
        assertEquals("Ceník pro rok 2028 by měl obsahovat 9 sazeb bez D 56d", 9, items.size());
        for (PriceListModel item : items) {
            assertNotEquals("Sazba D 56d nesmí být od roku 2027 přítomna", "D 56d", item.getRate());
        }

        PriceListModel model = items.get(0);
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(model.getValidFrom());
        assertEquals(2028, cal.get(Calendar.YEAR));

        // Regulované ceny pro rok 2028 nebyly ERÚ vydány (v raw JSON neexistují)
        boolean hasRegulatedData = model.getDistVT() > 0 || model.getJ0() > 0;
        assertFalse("Pro rok 2028 bez vydaných regulovaných cen ERÚ nesmí být v modelu regulovaná data", hasRegulatedData);
    }


    @Test
    public void testPrePrepared2027ParsersWithoutD56d() {
        // 1. ČEZ Prodej 2027 (9 sloupců VT/plat, 7 sloupců NT)
        String cez2027 = """
                Ceník elektřiny pro domácnosti
                Elektřina FIX 2027
                www.cez.cz
                Účinnost obchodních cen: od 15. 11. 2026
                Účinnost distribučních cen: od 1. 1. 2027
                Distribuční území: ČEZ Distribuce, a.s.
                1 Vysoký tarif Kč/MWh (3 100,00) (3 100,00) (3 200,00) (3 200,00) (3 250,00) (3 300,00) (3 350,00) (3 400,00) (3 150,00)
                2 Nízký tarif Kč/MWh – – (2 900,00) (2 900,00) (2 950,00) (3 000,00) (3 050,00) (3 100,00) (3 150,00)
                3 Stálá platba Kč/měsíc (130,00) (130,00) (130,00) (130,00) (130,00) (130,00) (130,00) (130,00) (130,00)
                """;
        List<PriceListModel> cezItems = PdfParserFactory.parsePdf(null, cez2027);
        assertEquals(9, cezItems.size());
        assertEquals("D 57d", cezItems.get(7).getRate());
        assertEquals(3400.0, cezItems.get(7).getPriceVT(), 0.01);
        assertEquals(3100.0, cezItems.get(7).getPriceNT(), 0.01);
        assertEquals("D 61d", cezItems.get(8).getRate());
        assertEquals(3150.0, cezItems.get(8).getPriceVT(), 0.01);
        assertEquals(3150.0, cezItems.get(8).getPriceNT(), 0.01);
        assertTrue("ČEZ 2027 musí načíst rozšířené jističe z raw JSON i pro D 01d", cezItems.get(0).getJ10() > 0);
        assertEquals(0.0, cezItems.get(0).getJ8(), 0.001);

        // 2. innogy 2027 (7 skupin VT, 6 skupin NT)
        String innogy2027 = """
                innogy Energie, s.r.o.
                elektřina Optimal 2027 CENÍK ELEKTŘINY V KATEGORII DOMÁCNOST
                Ceník je platný od 1. 1. 2027.
                připojeno k distribuční soustavě EG.D, s.r.o.
                Cena za silovou elektřinu ve vysokém tarifu 3 100,00 3 200,00 3 250,00 3 300,00 3 350,00 3 400,00 3 450,00
                Cena za silovou elektřinu v nízkém tarifu 2 800,00 2 850,00 2 900,00 2 950,00 3 000,00 3 050,00
                Stálý měsíční plat 125,00
                """;
        List<PriceListModel> innogyItems = PdfParserFactory.parsePdf(null, innogy2027);
        assertEquals(9, innogyItems.size());
        assertEquals("D 57d", innogyItems.get(7).getRate());
        assertEquals(3400.0, innogyItems.get(7).getPriceVT(), 0.01);
        assertEquals(3000.0, innogyItems.get(7).getPriceNT(), 0.01);
        assertEquals("D 61d", innogyItems.get(8).getRate());
        assertEquals(3450.0, innogyItems.get(8).getPriceVT(), 0.01);
        assertEquals(3050.0, innogyItems.get(8).getPriceNT(), 0.01);
        assertTrue("innogy 2027 musí načíst 2027 regulované ceny z raw JSON", innogyItems.get(0).getDistVT() > 0);

        // 3. PRE 2027 (7 skupin VT, 6 skupin NT, bez DPH v závorkách)
        String pre2027 = """
                Pražská energetika, a. s.
                PRE PROUD EKO 2027
                Ceník elektřiny pro domácnosti platný od 1. 1. 2027
                Distribuční území: PREdistribuce, a. s.
                Ceny uvedené v závorkách jsou bez DPH.
                Cena za spotřebovanou elektřinu
                ve vysokém tarifu (3 100,00) (3 200,00) (3 250,00) (3 300,00) (3 350,00) (3 400,00) (3 450,00)
                v nízkém tarifu (2 800,00) (2 850,00) (2 900,00) (2 950,00) (3 000,00) (3 050,00)
                Měsíční plat za odběrné místo (140,00)
                CENA ZA DISTRIBUOVANÉ MNOŽSTVÍ
                """;
        List<PriceListModel> preItems = PdfParserFactory.parsePdf(null, pre2027);
        assertEquals(9, preItems.size());
        assertEquals("D 57d", preItems.get(7).getRate());
        assertEquals(3400.0, preItems.get(7).getPriceVT(), 0.01);
        assertEquals(3000.0, preItems.get(7).getPriceNT(), 0.01);
        assertEquals("D 61d", preItems.get(8).getRate());
        assertEquals(3450.0, preItems.get(8).getPriceVT(), 0.01);
        assertEquals(3050.0, preItems.get(8).getPriceNT(), 0.01);
        assertTrue("PRE 2027 musí načíst 2027 regulované ceny z raw JSON", preItems.get(0).getDistVT() > 0);
    }


    @Test
    public void testZeroPoze2027IgnoresNonZeroPoze2() {
        assertTrue(Calculation.isZeroPozeYear(2026));
        assertTrue(Calculation.isZeroPozeYear(2027));
        assertFalse(Calculation.isZeroPozeYear(2025));

        // Ceník typu TEDOM 2027: poze1 = 0, poze2 = 495 -> výpočet ceny za kWh nesmí přičíst 495 Kč/MWh
        PriceListModel tedom2027 = new PriceListModel(
                0L, "Klasik", "T-Fix 12", "TEDOM energie s.r.o.",
                4000.0, 0.0, 119.0, 28.30, "D 02d",
                2000.0, 0.0, 100.0, 150.0, 200.0, 250.0, 300.0, 350.0, 400.0, 450.0,
                0.0, 4.0, 500.0, 600.0, 700.0, 800.0, 10.0,
                121.44, 14.88, 0.0, 495.0, 0.0, 0.0,
                PdfParserUtils.parseDateToMillis("1.1.2027"),
                PdfParserUtils.calculateEndOfYear(PdfParserUtils.parseDateToMillis("1.1.2027")),
                21.0, "ČEZ", "Test", 0L, ""
        );
        double[] prices2027 = Calculation.calculatePriceForPriceListKwh(tedom2027, null);
        double expectedVtWithoutPoze = (4000.0 + 2000.0 + 28.30 + 121.44) / 1000.0;
        assertEquals("Pro rok 2027 musí calculatePriceForPriceListKwh použít poze1 (0) místo poze2 (495)",
                expectedVtWithoutPoze, prices2027[0], 0.0001);
    }


    @Test
    public void testSeriesAndProductMappingInEonTedomAndInnogy() {
        // E.ON: přednost má plný název z řádku "Ceník ..." bez slova "Ceník", ne zkrácený řádek "Produktová řada ..."
        String eonText = """
                Elektřina
                Ceník Komplet elektřina MAX na 3 roky 11/26
                pro domácnosti
                Informace o ceníku
                Produktová řada Komplet elektřina MAX
                Obchodní cena za elektřinu platná od 4. 11. 2026 a regulované ceny pro rok 2027
                E.ON Energie, a.s.
                ČEZ Distribuce, a.s.
                """;
        List<PriceListModel> eonItems = new EonPdfParser().parse(eonText);
        assertEquals(9, eonItems.size());
        assertEquals("Komplet elektřina MAX na 3 roky 11/26", eonItems.get(0).getSeries());
        assertEquals("Klasik", eonItems.get(0).getProduct());
        assertEquals("Komplet elektřina MAX na 3 roky 11/26", eonItems.get(8).getSeries());
        assertEquals("Víkend", eonItems.get(8).getProduct());
        assertFalse("Název ceníku E.ON nesmí začínat slovem Ceník",
                eonItems.get(0).getSeries().toLowerCase().startsWith("ceník"));

        // TEDOM: series = jméno ceníku, product = jméno sazby
        String tedomText = """
                TEDOM energie s.r.o.
                T-Fix 12 od 15.9.2026
                Ceník elektřiny pro domácnosti platný od 15.9.2026
                Regulované ceny platné od 1.1.2027
                Distribuční území ČEZ Distribuce, a.s.
                """;
        List<PriceListModel> tedomItems = new TedomPdfParser().parse(tedomText);
        assertEquals(9, tedomItems.size());
        assertEquals("T-Fix 12 od 15.9.2026", tedomItems.get(0).getSeries());
        assertEquals("Klasik", tedomItems.get(0).getProduct());

        // innogy: název ceníku i když je za slovem CENÍK (např. "elektřina Standard3")
        String innogyStdText = """
                CENÍK ELEKTŘINY V KATEGORII DOMÁCNOST elektřina Standard3
                pro zákazníky společnosti innogy Energie, s.r.o., připojeno k distribuční soustavě ČEZ Distribuce, a.s.
                Ceník je účinný od 1. 12. 2025.
                """;
        List<PriceListModel> innogyItems = new InnogyPdfParser().parse(innogyStdText);
        assertEquals(10, innogyItems.size());
        assertEquals("elektřina Standard", innogyItems.get(0).getSeries());
        assertEquals("STANDARD", innogyItems.get(0).getProduct());
    }


    @Test
    public void testAllRealEonPdfsExtractFullSeriesWithoutCenik() throws Exception {
        java.io.File eonDir = new java.io.File("src/test/resources/pdf_pricelists/EON");
        if (!eonDir.exists()) return;

        List<java.io.File> pdfs = new java.util.ArrayList<>();
        collectPdfFiles(eonDir, pdfs);
        assertFalse("Ve složce EON musí existovat testovací PDF soubory", pdfs.isEmpty());

        for (java.io.File pdf : pdfs) {
            try (org.apache.pdfbox.pdmodel.PDDocument doc = org.apache.pdfbox.Loader.loadPDF(pdf)) {
                org.apache.pdfbox.text.PDFTextStripper stripper = new org.apache.pdfbox.text.PDFTextStripper();
                stripper.setSortByPosition(true);
                String text = stripper.getText(doc);

                List<PriceListModel> items = new EonPdfParser().parse(text);
                assertFalse("Parser E.ON vrátil prázdný seznam pro " + pdf.getName(), items.isEmpty());
                PriceListModel first = items.get(0);
                assertFalse("series u " + pdf.getName() + " nesmí být prázdné", first.getSeries().isEmpty());
                assertFalse("series u " + pdf.getName() + " nesmí začínat slovem Ceník: " + first.getSeries(),
                        first.getSeries().toLowerCase().startsWith("ceník"));
                assertEquals("product u D 01d v " + pdf.getName(), "Klasik", first.getProduct());

                // Porovnání s odpovídajícím JSONem (po odstranění případného prefixu "Ceník ")
                String baseName = pdf.getName().substring(0, pdf.getName().length() - 4);
                java.io.File parentDir = pdf.getParentFile();
                java.io.File[] jsons = parentDir == null ? null : parentDir.listFiles((d, name) ->
                        name.endsWith(".json") && (name.equals(baseName + ".json") || name.startsWith(baseName + "__")));
                if (jsons != null && jsons.length > 0) {
                    String content = java.nio.file.Files.readString(jsons[0].toPath(), java.nio.charset.StandardCharsets.UTF_8);
                    org.json.JSONObject obj = new org.json.JSONObject(content);
                    if (obj.has("pricelistName")) {
                        String expected = obj.getString("pricelistName").replaceFirst("(?i)^ceník\\s+", "").trim();
                        assertEquals("Plný název ceníku u " + pdf.getName(), expected, first.getSeries());
                    }
                }
            }
        }
    }


    private void collectPdfFiles(java.io.File dir, List<java.io.File> out) {
        java.io.File[] files = dir.listFiles();
        if (files == null) return;
        for (java.io.File f : files) {
            if (f.isDirectory()) {
                collectPdfFiles(f, out);
            } else if (f.getName().toLowerCase().endsWith(".pdf")) {
                out.add(f);
            }
        }
    }

}
