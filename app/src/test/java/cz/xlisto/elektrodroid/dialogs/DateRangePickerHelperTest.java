package cz.xlisto.elektrodroid.dialogs;


import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import androidx.core.util.Pair;

import org.junit.Test;

import java.time.LocalDate;
import java.time.ZoneOffset;


/**
 * Jednotkové testy pro {@link DateRangePickerHelper}.
 */
public class DateRangePickerHelperTest {

    private static long utcMillis(int year, int month, int day) {
        return LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
    }


    @Test
    public void createSafeSelection_keepsValidRange() {
        long start = utcMillis(2025, 1, 1);
        long end = utcMillis(2025, 12, 31);

        Pair<Long, Long> selection = DateRangePickerHelper.createSafeSelection(start, end);

        assertEquals(Long.valueOf(start), selection.first);
        assertEquals(Long.valueOf(end), selection.second);
    }


    @Test
    public void createSafeSelection_keepsSingleDayRange() {
        long day = utcMillis(2026, 6, 15);

        Pair<Long, Long> selection = DateRangePickerHelper.createSafeSelection(day, day);

        assertEquals(Long.valueOf(day), selection.first);
        assertEquals(Long.valueOf(day), selection.second);
    }


    @Test
    public void createSafeSelection_clearsEndWhenStartIsAfterEnd() {
        long start = utcMillis(2026, 1, 1);
        long end = utcMillis(2025, 12, 31);

        Pair<Long, Long> selection = DateRangePickerHelper.createSafeSelection(start, end);

        assertEquals(Long.valueOf(start), selection.first);
        assertNull(selection.second);
    }


    @Test
    public void createSafeSelection_preservesPartialAndEmptySelections() {
        long day = utcMillis(2026, 3, 10);

        Pair<Long, Long> onlyStart = DateRangePickerHelper.createSafeSelection(day, null);
        assertEquals(Long.valueOf(day), onlyStart.first);
        assertNull(onlyStart.second);

        Pair<Long, Long> onlyEnd = DateRangePickerHelper.createSafeSelection(null, day);
        assertNull(onlyEnd.first);
        assertEquals(Long.valueOf(day), onlyEnd.second);

        Pair<Long, Long> empty = DateRangePickerHelper.createSafeSelection(null, null);
        assertNull(empty.first);
        assertNull(empty.second);
    }

}
