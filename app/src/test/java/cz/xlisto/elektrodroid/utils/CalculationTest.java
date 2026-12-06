package cz.xlisto.elektrodroid.utils;


import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import cz.xlisto.elektrodroid.models.PriceListModel;


/**
 * Jednotkové testy pro výpočet POZE u měsíčních odečtů v {@link Calculation}.
 */
public class CalculationTest {

    private static PriceListModel createSamplePriceList() {
        return new PriceListModel(
                1L, "", "Test", "Test", 0.0,
                0.0, 0.0, 28.3, "D02d", 0.0,
                0.0, 0.0, 0.0, 0.0, 0.0, 0.0,
                0.0, 0.0, 0.0, 0.0, 0.0, 0.0,
                0.0, 0.0, 0.0, 0.0, 0.0,
                0.0, 84.70, 495.0, 583.0, 0.0,
                0L, 0L, 21.0, "ČEZ",
                "", 0L, ""
        );
    }


    @Test
    public void isZeroPozeYearForMonthlyReading_returnsTrueFor2026And2027() {
        assertFalse(Calculation.isZeroPozeYearForMonthlyReading(2025));
        assertTrue(Calculation.isZeroPozeYearForMonthlyReading(2026));
        assertTrue(Calculation.isZeroPozeYearForMonthlyReading(2027));
        assertFalse(Calculation.isZeroPozeYearForMonthlyReading(2028));
    }


    @Test
    public void getMonthlyReadingPozePerMwh_returnsZeroFor2026And2027RegardlessOfPoze1() {
        PriceListModel priceList = createSamplePriceList();

        assertEquals(0.0, Calculation.getMonthlyReadingPozePerMwh(priceList, 2026), 0.0001);
        assertEquals(0.0, Calculation.getMonthlyReadingPozePerMwh(priceList, 2027), 0.0001);
    }


    @Test
    public void getMonthlyReadingPozePerMwh_returnsPoze2ForOtherModernYears() {
        PriceListModel priceList = createSamplePriceList();

        assertEquals(495.0, Calculation.getMonthlyReadingPozePerMwh(priceList, 2025), 0.0001);
        assertEquals(495.0, Calculation.getMonthlyReadingPozePerMwh(priceList, 2028), 0.0001);
    }


    @Test
    public void getMonthlyReadingPozePerMwh_returnsOzeBeforeNewPozeYear() {
        PriceListModel priceList = createSamplePriceList();

        assertEquals(583.0, Calculation.getMonthlyReadingPozePerMwh(priceList, PriceListModel.NEW_POZE_YEAR - 1), 0.0001);
    }

}
