package cz.xlisto.elektrodroid.ui

import androidx.core.widget.NestedScrollView
import kotlin.math.abs

/**
 * Posluchač posunu nad [NestedScrollView], který akumuluje vertikální posun napříč snímky
 * stejně jako [FloatingNavScrollListener] u `RecyclerView`.
 *
 * Zajišťuje spolehlivé a citlivé skrývání/rozbalování horního AppBaru a kompaktní spodní navigace
 * i při pomalém plynulém posunu na displejích s vyšší obnovovací frekvencí.
 *
 * @property onScrollDirectionChanged Callback volaný při změně směru posunu (`true` = posun dolů / skrýt, `false` = posun nahoru / zobrazit)
 */
class FloatingNavNestedScrollListener(
    private val onScrollDirectionChanged: (compact: Boolean) -> Unit,
) : NestedScrollView.OnScrollChangeListener {

    private var accumulatedDy = 0

    override fun onScrollChange(
        v: NestedScrollView,
        scrollX: Int,
        scrollY: Int,
        oldScrollX: Int,
        oldScrollY: Int,
    ) {
        if (scrollY <= 0) {
            accumulatedDy = 0
            if (oldScrollY > 0) {
                onScrollDirectionChanged(false)
            }
            return
        }

        val dy = scrollY - oldScrollY
        if (dy == 0) return

        if (((dy > 0) && (accumulatedDy < 0)) || ((dy < 0) && (accumulatedDy > 0))) {
            accumulatedDy = 0
        }
        accumulatedDy += dy

        val thresholdPx = (SCROLL_THRESHOLD_DP * v.resources.displayMetrics.density).toInt()
        if (abs(accumulatedDy) >= thresholdPx) {
            val scrollingDown = accumulatedDy > 0
            accumulatedDy = 0
            onScrollDirectionChanged(scrollingDown)
        }
    }

    companion object {
        private const val SCROLL_THRESHOLD_DP = 16f
    }
}
