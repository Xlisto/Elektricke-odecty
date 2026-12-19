package cz.xlisto.elektrodroid.modules.pricelist;


import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;


/**
 * Unit testy pro pravidla formuláře přidání a úpravy ceníku při přechodu na formát regulovaných cen od roku 2027.
 */
public class PriceListAddEditRulesTest {

    @Test
    public void getRateArrayForYearBefore2027ContainsTenRatesIncludingD56d() {
        String[] rates = PriceListAddEditAbstract.getRateArrayForYear(2026);
        List<String> list = Arrays.asList(rates);

        assertEquals(11, rates.length); // 1 nápověda + 10 sazeb
        assertEquals("Sazby", rates[0]);
        assertTrue(list.contains("D 56d"));
        assertTrue(list.contains("D 45d"));
        assertTrue(list.contains("D 57d"));
        assertTrue(list.contains("D 61d"));
    }


    @Test
    public void getRateArrayForYear2027AndLaterContainsNineRatesWithoutD56d() {
        String[] rates2027 = PriceListAddEditAbstract.getRateArrayForYear(2027);
        List<String> list2027 = Arrays.asList(rates2027);

        assertEquals(10, rates2027.length); // 1 nápověda + 9 sazeb
        assertEquals("Sazby", rates2027[0]);
        assertFalse(list2027.contains("D 56d"));
        assertTrue(list2027.contains("D 45d"));
        assertTrue(list2027.contains("D 57d"));
        assertTrue(list2027.contains("D 61d"));

        assertEquals(10, PriceListAddEditAbstract.getRateArrayForYear(2028).length);
    }


    @Test
    public void isRateAvailableForYearHandlesD56dCutoff() {
        assertTrue(PriceListAddEditAbstract.isRateAvailableForYear("D 56d", 2026));
        assertFalse(PriceListAddEditAbstract.isRateAvailableForYear("D 56d", 2027));
        assertFalse(PriceListAddEditAbstract.isRateAvailableForYear("D56d", 2027));
        assertTrue(PriceListAddEditAbstract.isRateAvailableForYear("D 45d", 2027));
        assertTrue(PriceListAddEditAbstract.isRateAvailableForYear("D 57d", 2027));
        assertFalse(PriceListAddEditAbstract.isRateAvailableForYear(null, 2026));
    }


    @Test
    public void findRateIndexPreservesShiftedRatesAndResetsUnavailableD56d() {
        String[] rates2026 = PriceListAddEditAbstract.getRateArrayForYear(2026);
        String[] rates2027 = PriceListAddEditAbstract.getRateArrayForYear(2027);

        // D 57d a D 61d se odebráním D 56d posunou o 1 index, ale vyhledání podle názvu je zachová
        assertEquals(9, PriceListAddEditAbstract.findRateIndex(rates2026, "D 57d"));
        assertEquals(8, PriceListAddEditAbstract.findRateIndex(rates2027, "D 57d"));
        assertEquals(10, PriceListAddEditAbstract.findRateIndex(rates2026, "D 61d"));
        assertEquals(9, PriceListAddEditAbstract.findRateIndex(rates2027, "D 61d"));

        // D 56d v roce 2027 neexistuje -> vrátí index 0 (nápověda "Sazby")
        assertEquals(0, PriceListAddEditAbstract.findRateIndex(rates2027, "D 56d"));
        assertEquals(0, PriceListAddEditAbstract.findRateIndex(rates2027, null));
    }


    @Test
    public void usesExtendedBreakersForAllRatesEnabledFrom2027() {
        assertFalse(PriceListAddEditAbstract.usesExtendedBreakersForAllRates(2021));
        assertFalse(PriceListAddEditAbstract.usesExtendedBreakersForAllRates(2026));
        assertTrue(PriceListAddEditAbstract.usesExtendedBreakersForAllRates(2027));
        assertTrue(PriceListAddEditAbstract.usesExtendedBreakersForAllRates(2028));
    }

}
