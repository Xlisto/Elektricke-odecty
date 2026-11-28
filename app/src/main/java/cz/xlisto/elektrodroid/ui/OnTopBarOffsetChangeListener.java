package cz.xlisto.elektrodroid.ui;


/**
 * Posluchač průběžné změny zasunutí horního AppBaru při povoleném skrývání během posunu obsahu.
 * <p>
 * Vhodné pro fragmenty s fixní hlavičkou umístěnou bezprostředně pod AppBarem,
 * která se má plynule posouvat až ke stavové liště.
 */
public interface OnTopBarOffsetChangeListener {

    /**
     * Volá se při každé změně aktuálního zasunutí horní lišty.
     *
     * @param hiddenPx O kolik pixelů je aktuálně zasunutá výška toolbaru
     *                 ({@code 0} = plně zobrazený AppBar, {@code toolbarHeight} = zcela skrytý)
     */
    void onTopBarOffsetChanged(int hiddenPx);

}
