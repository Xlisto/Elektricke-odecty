package cz.xlisto.elektrodroid.utils;


import android.content.Context;
import android.transition.ChangeBounds;
import android.transition.Fade;
import android.transition.TransitionManager;
import android.transition.TransitionSet;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.snackbar.Snackbar;

import cz.xlisto.elektrodroid.MainActivity;
import cz.xlisto.elektrodroid.R;
import cz.xlisto.elektrodroid.models.SubscriptionPointModel;
import cz.xlisto.elektrodroid.shp.ShPSettings;


/**
 * Pomocná třída pro správu viditelnosti UI prvků (tlačítka pro přidání v AppBaru a FAB).
 * <p>
 * Obsahuje metody pro zobrazení/skrytí položky menu v AppBaru a FloatingActionButton
 * v závislosti na vybraném odběrném místě a nastavení aplikace.
 */
public class UIHelper {

    /**
     * Zobrazí/skryje tlačítko pro přidání nové položky.
     *
     * @param btn               klasické tlačítko (vždy se skryje)
     * @param fab               FloatingActionButton
     * @param addMenuItem       položka menu v AppBaru
     * @param context           kontext aplikace
     * @param checkSubscription zda kontrolovat vybrané odběrné místo
     */
    public static void showButtons(Button btn, FloatingActionButton fab, MenuItem addMenuItem, Context context, boolean checkSubscription) {
        if (btn != null) {
            btn.setVisibility(View.GONE);
        }
        SubscriptionPointModel subscriptionPoint = SubscriptionPoint.load(context);
        if (subscriptionPoint != null || !checkSubscription) {
            ShPSettings shPSettings = new ShPSettings(context);
            int buttonType = shPSettings.getAddButtonType();
            if (buttonType == ShPSettings.ADD_BUTTON_TYPE_FAB) {
                if (fab != null) {
                    fab.setVisibility(View.VISIBLE);
                    updateFabPosition(fab, context);
                }
                if (addMenuItem != null) {
                    addMenuItem.setVisible(false);
                }
            } else {
                if (fab != null) {
                    fab.setVisibility(View.GONE);
                }
                if (addMenuItem != null) {
                    addMenuItem.setVisible(true);
                }
            }
        } else {
            if (fab != null) {
                fab.setVisibility(View.GONE);
            }
            if (addMenuItem != null) {
                addMenuItem.setVisible(false);
            }
        }
    }


    /**
     * Přizpůsobí pozici FAB tlačítka tak, aby leželo nad plovoucím spodním navigačním panelem.
     *
     * @param fab     FloatingActionButton tlačítko
     * @param context kontext aplikace
     */
    public static void updateFabPosition(FloatingActionButton fab, Context context) {
        if (fab == null || context == null) return;
        if (context instanceof MainActivity mainAct) {
            float density = context.getResources().getDisplayMetrics().density;
            ViewGroup.MarginLayoutParams fabLp = (ViewGroup.MarginLayoutParams) fab.getLayoutParams();
            if (fabLp != null) {
                int targetMarginBottom = mainAct.getBottomPanelMarginPx() + (int) (8 * density);
                if (fabLp.bottomMargin != targetMarginBottom) {
                    fabLp.bottomMargin = targetMarginBottom;
                    fab.setLayoutParams(fabLp);
                }
            }
        }
    }


    /**
     * Ukotví {@link Snackbar} nad plovoucí spodní navigační kartou ({@code R.id.floatingNavCard}),
     * pokud je v hierarchii pohledu přítomná a viditelná, aby nedocházelo k jejímu překryvu.
     *
     * @param snackbar Instance {@link Snackbar} k zobrazení
     * @param view     Pohled v rámci stejného okna aktivity
     */
    public static void applySnackbarAnchor(@NonNull Snackbar snackbar, @Nullable View view) {
        if (view == null) return;
        View rootView = view.getRootView();
        if (rootView == null) return;
        View anchor = rootView.findViewById(R.id.floatingNavCard);
        if (anchor != null && anchor.getVisibility() == View.VISIBLE && anchor.isAttachedToWindow()) {
            snackbar.setAnchorView(anchor);
        }
    }


    /**
     * Spustí rychlou a plynulou souběžnou animaci změny rozměrů a viditelnosti položek seznamu.
     * Před spuštěním ukončí případnou rozběhnutou tranzici na stejném kontejneru, aby rychlá
     * klepnutí nezpůsobovala zpoždění ani zasekávání UI.
     *
     * @param sceneRoot Kontejner, na kterém se animuje změna rozvržení
     */
    public static void beginSnappyTransition(@NonNull ViewGroup sceneRoot) {
        TransitionManager.endTransitions(sceneRoot);
        TransitionSet transition = new TransitionSet()
                .setOrdering(TransitionSet.ORDERING_TOGETHER)
                .addTransition(new ChangeBounds())
                .addTransition(new Fade())
                .setDuration(150);
        TransitionManager.beginDelayedTransition(sceneRoot, transition);
    }

}
