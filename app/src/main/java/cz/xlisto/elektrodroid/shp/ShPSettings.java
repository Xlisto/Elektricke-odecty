package cz.xlisto.elektrodroid.shp;


import android.content.Context;


/**
 * Třída pro uložení základních nastavení aplikace
 */
public class ShPSettings extends ShP {

    public static final String SHOW_FAB = "showFab";
    public static final String ADD_BUTTON_TYPE = "addButtonType";
    public static final int ADD_BUTTON_TYPE_FAB = 0;
    public static final int ADD_BUTTON_TYPE_APP_BAR = 1;

    public static final String SHOW_BOTTOM_NAVIGATION = "showBottomNavigation";
    public static final String SHOW_LEFT_NAVIGATION = "showLeftNavigation";
    public static final String HIDE_APP_BAR_ON_SCROLL = "hideAppBarOnScroll";
    public static final String ALLOW_MOBILE_DATA = "allowMobileData";
    public static final String USE_HDO_SET_ALARM = "useHdoSetAlarm";
    public static final String USE_DYNAMIC_COLORS = "useDynamicColors";
    public static final String AUTO_SET_CURRENT_DATE_NEW_READING = "autoSetCurrentDateNewReading";


    public ShPSettings(Context context) {
        this.context = context;
    }


    /**
     * Vrací zvolený typ tlačítka pro přidávání záznamů (0 = FAB, 1 = APP_BAR).
     */
    public int getAddButtonType() {
        int defaultVal = get(SHOW_FAB, true) ? ADD_BUTTON_TYPE_FAB : ADD_BUTTON_TYPE_APP_BAR;
        return get(ADD_BUTTON_TYPE, defaultVal);
    }


    /**
     * Uloží zvolený typ tlačítka pro přidávání záznamů.
     */
    public void setAddButtonType(int type) {
        set(ADD_BUTTON_TYPE, type);
    }


    /**
     * Vrací, zda má aplikace používat dynamické barvy systému (Material You).
     */
    public boolean isUseDynamicColors() {
        return get(USE_DYNAMIC_COLORS, true);
    }


    /**
     * Uloží předvolbu pro používání dynamických barev systému (Material You).
     */
    public void setUseDynamicColors(boolean enabled) {
        set(USE_DYNAMIC_COLORS, enabled);
    }


    /**
     * Vrací, zda se při vytváření nového měsíčního odečtu má automaticky předvyplnit aktuální datum.
     */
    public boolean isAutoSetCurrentDateNewReading() {
        return get(AUTO_SET_CURRENT_DATE_NEW_READING, true);
    }


    /**
     * Uloží předvolbu pro automatické předvyplnění aktuálního data u nového měsíčního odečtu.
     */
    public void setAutoSetCurrentDateNewReading(boolean enabled) {
        set(AUTO_SET_CURRENT_DATE_NEW_READING, enabled);
    }


    /**
     * Vrací, zda se má horní AppBar při posunu obsahu dolů automaticky skrývat.
     * Výchozí hodnota {@code false} zachovává stávající pevný poloprůhledný AppBar.
     */
    public boolean isHideAppBarOnScroll() {
        return get(HIDE_APP_BAR_ON_SCROLL, false);
    }


    /**
     * Uloží předvolbu pro automatické skrývání horního AppBaru při posunu obsahu.
     */
    public void setHideAppBarOnScroll(boolean enabled) {
        set(HIDE_APP_BAR_ON_SCROLL, enabled);
    }

}
