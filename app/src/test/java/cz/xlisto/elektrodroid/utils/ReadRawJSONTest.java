package cz.xlisto.elektrodroid.utils;


import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;
import java.util.Set;

import cz.xlisto.elektrodroid.models.PriceListModel;
import cz.xlisto.elektrodroid.modules.pricelist.PriceListAddEditAbstract;


/**
 * Unit testy pro dynamické zjišťování dostupných roků a čtení regulovaných cen v {@link ReadRawJSON}.
 */
public class ReadRawJSONTest {

    @Test
    public void getAvailableYearsContainsExpectedYearsFromOstatniJson() {
        ReadRawJSON reader = new ReadRawJSON(null);
        Set<Integer> years = reader.getAvailableYears();

        assertFalse("Seznam dostupných roků nesmí být prázdný", years.isEmpty());
        assertTrue(years.contains(2021));
        assertTrue(years.contains(2026));
        assertTrue(years.contains(2027));
    }


    @Test
    public void isYearAvailableReturnsTrueForStoredYearsAndFalseOutsideRange() {
        ReadRawJSON reader = new ReadRawJSON(null);

        assertTrue(reader.isYearAvailable(2021));
        assertTrue(reader.isYearAvailable(2026));
        assertTrue(reader.isYearAvailable(2027));
        assertFalse(reader.isYearAvailable(2020));
        assertFalse(reader.isYearAvailable(2099));
    }


    @Test
    public void read2027LoadsExtendedBreakersForAllRatesAndExcludesD56d() {
        Calendar start2027 = Calendar.getInstance();
        start2027.set(2027, Calendar.JANUARY, 1, 0, 0, 0);
        start2027.set(Calendar.MILLISECOND, 0);

        Calendar end2027 = Calendar.getInstance();
        end2027.set(2027, Calendar.DECEMBER, 31, 23, 59, 59);
        end2027.set(Calendar.MILLISECOND, 0);

        String[] rates2027 = PriceListAddEditAbstract.getRateArrayForYear(2027);
        for (int i = 1; i < rates2027.length; i++) {
            PriceListModel model = new ReadRawJSON(null).read(start2027, end2027, "ČEZ", rates2027[i]);
            assertTrue("Distribuce VT musí být pro rok 2027 a sazbu " + rates2027[i] + " nenulová", model.getDistVT() > 0);
            assertEquals("J8 musí být v roce 2027 nulové pro sazbu " + rates2027[i], 0.0, model.getJ8(), 0.001);
            assertTrue("J10 musí být v roce 2027 nenulové pro sazbu " + rates2027[i], model.getJ10() > 0);
            assertTrue("J13 musí být v roce 2027 nenulové pro sazbu " + rates2027[i], model.getJ13() > 0);
            assertTrue("J14 musí být v roce 2027 nenulové pro sazbu " + rates2027[i], model.getJ14() > 0);
            assertEquals(14.88, model.getActivity(), 0.001);
            assertEquals(0.0, model.getPoze1(), 0.001);
            assertEquals(0.0, model.getPoze2(), 0.001);
            assertEquals(21.0, model.getVat(), 0.001);
        }

        PriceListModel d56dModel = new ReadRawJSON(null).read(start2027, end2027, "ČEZ", "D 56d");
        assertEquals(0.0, d56dModel.getDistVT(), 0.001);
        assertEquals(0.0, d56dModel.getJ0(), 0.001);
    }

}
