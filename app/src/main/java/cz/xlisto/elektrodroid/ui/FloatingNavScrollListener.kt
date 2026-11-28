package cz.xlisto.elektrodroid.ui

import androidx.recyclerview.widget.RecyclerView
import kotlin.math.abs

class FloatingNavScrollListener(
    private val onScrollDirectionChanged: (compact: Boolean) -> Unit,
) : RecyclerView.OnScrollListener() {

    private var accumulatedDy = 0

    companion object {
        private const val SCROLL_THRESHOLD_DP = 16f
    }

    override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
        super.onScrolled(recyclerView, dx, dy)

        // Pokud jsme na samém začátku seznamu, vždy vrátit plný rozbalený stav
        if (!recyclerView.canScrollVertically(-1)) {
            accumulatedDy = 0
            onScrollDirectionChanged(false)
            return
        }

        // Akumulujeme vertikální posun stejným směrem
        if (((dy > 0) && (accumulatedDy < 0)) || ((dy < 0) && (accumulatedDy > 0))) {
            accumulatedDy = 0
        }
        accumulatedDy += dy

        val thresholdPx =
            (SCROLL_THRESHOLD_DP * recyclerView.resources.displayMetrics.density).toInt()
        if (abs(accumulatedDy) >= thresholdPx) {
            val scrollingDown = accumulatedDy > 0
            accumulatedDy = 0
            onScrollDirectionChanged(scrollingDown)
        }
    }
}
