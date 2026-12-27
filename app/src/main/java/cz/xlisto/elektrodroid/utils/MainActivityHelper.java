package cz.xlisto.elektrodroid.utils;


import android.app.Activity;

import cz.xlisto.elektrodroid.MainActivity;
import cz.xlisto.elektrodroid.models.SubscriptionPointModel;


/**
 * Pomocné utility pro práci s hlavní aktivitou aplikace.
 * <p>
 * Obsahuje metody pro bezpečnou aktualizaci UI prvků závislých
 * na aktuálně vybraném odběrném místě.
 */
public class MainActivityHelper {

    /**
     * Aktualizuje podtitulek toolbaru podle aktivního odběrného místa.
     *
     * @param activity aktuální aktivita
     */
    public static void updateToolbarAndLoadData(Activity activity) {
        if (activity instanceof MainActivity mainActivity) {
            SubscriptionPointModel subscriptionPoint = SubscriptionPoint.load(activity);
            mainActivity.setToolbarSubtitle(subscriptionPoint != null ? subscriptionPoint.getName() : "");
        }
    }

}
