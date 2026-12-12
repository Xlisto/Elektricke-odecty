package cz.xlisto.elektrodroid.dialogs;


import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.util.Pair;


/**
 * Pomocná třída pro bezpečnou přípravu počátečního výběru pro
 * {@link com.google.android.material.datepicker.MaterialDatePicker.Builder#dateRangePicker()}.
 */
public final class DateRangePickerHelper {

    /**
     * Privátní konstruktor utilitní třídy.
     */
    private DateRangePickerHelper() {
    }


    /**
     * Vytvoří platnou dvojici počátečního a koncového data v UTC milisekundách pro
     * {@code MaterialDatePicker.Builder.dateRangePicker().setSelection(...)}.
     * <p>
     * Knihovna Material Components v {@code RangeDateSelector.setSelection} vyžaduje, aby při
     * vyplnění obou hranic platilo {@code startUtc <= endUtc}, jinak vyhodí
     * {@link IllegalArgumentException}. Pokud je počáteční datum pozdější než koncové, ponechá
     * se vybrané pouze počáteční datum a koncové datum se nastaví na {@code null}, aby uživatel
     * mohl vybrat platný rozsah bez pádu aplikace.
     *
     * @param startUtc počáteční datum v UTC milisekundách, nebo {@code null}
     * @param endUtc   koncové datum v UTC milisekundách, nebo {@code null}
     * @return bezpečný {@link Pair} pro {@code RangeDateSelector}
     */
    @NonNull
    public static Pair<Long, Long> createSafeSelection(@Nullable Long startUtc, @Nullable Long endUtc) {
        if (startUtc != null && endUtc != null && startUtc > endUtc) {
            return new Pair<>(startUtc, null);
        }
        return new Pair<>(startUtc, endUtc);
    }

}
