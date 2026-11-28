package cz.xlisto.elektrodroid.ui

import android.animation.ValueAnimator
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Správce volitelného automatického skrývání horního AppBaru při posunu obsahu.
 *
 * Pokud je funkce povolena ({@link #isHideOnScrollEnabled}), plynule vysune {@code appBarLayout}
 * mimo horní okraj obrazovky při posunu obsahu dolů a zároveň pod stavovou lištou zobrazí
 * ochranný barevný přechod ({@code statusBarScrim}), aby systémové ikony zůstaly čitelné.
 * Při posunu zpět nahoru, změně obrazovky nebo aktivaci režimu výběru AppBar opět zobrazí.
 *
 * @property appBarLayout Horní lišta aplikace, která se animovaně skrývá a zobrazuje
 * @property statusBarScrim Ochranná vrstva pod stavovou lištou zobrazovaná při skrytém AppBaru
 * @property onOffsetChanged Callback s aktuálním zasunutím výšky toolbaru v pixelech
 */
class AppBarScrollManager(
    private val appBarLayout: View?,
    private val statusBarScrim: View?,
    private val onOffsetChanged: (hiddenPx: Int) -> Unit,
) {
    /**
     * Určuje, zda má uživatel v nastavení povolené skrývání AppBaru při posunu obsahu.
     */
    var isHideOnScrollEnabled: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            if (!value) {
                setHidden(hidden = false, animate = true)
            }
        }

    /**
     * Zamkne AppBar v zobrazeném stavu (např. v režimu výběru položek nebo při otevřeném draweru).
     */
    var isLockedVisible: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            if (value) {
                setHidden(hidden = false, animate = true)
            }
        }

    /**
     * Cílový stav skrytí AppBaru ({@code true} = skrytý, {@code false} = zobrazený).
     */
    var isHidden: Boolean = false
        private set

    /**
     * Aktuální zasunutí výšky toolbaru v pixelech ({@code 0} až {@code toolbarHeightPx}).
     */
    var currentHiddenOffsetPx: Int = 0
        private set

    private var currentFraction: Float = 0f
    private var statusBarInsetTop: Int = 0
    private var toolbarHeightPx: Int = 0
    private var animator: ValueAnimator? = null

    init {
        statusBarScrim?.alpha = 0f
    }

    /**
     * Nastaví požadovaný stav skrytí AppBaru.
     *
     * @param hidden {@code true} pro skrytí AppBaru, {@code false} pro zobrazení
     * @param animate {@code true} pro plynulou animaci, {@code false} pro okamžité nastavení
     */
    @JvmOverloads
    fun setHidden(hidden: Boolean, animate: Boolean = true) {
        val targetHidden = hidden && isHideOnScrollEnabled && !isLockedVisible
        val targetFraction = if (targetHidden) 1f else 0f

        if ((isHidden == targetHidden) && (currentFraction == targetFraction) && (animator?.isRunning != true)) {
            return
        }
        isHidden = targetHidden

        animator?.cancel()
        animator = null

        if (!animate || (currentFraction == targetFraction)) {
            applyFraction(targetFraction)
            return
        }

        val startFraction = currentFraction
        val remainingFraction = abs(targetFraction - startFraction)
        animator = ValueAnimator.ofFloat(startFraction, targetFraction).apply {
            duration = (ANIMATION_DURATION_MS * remainingFraction)
                .toLong()
                .coerceAtLeast(MIN_ANIMATION_DURATION_MS)
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim ->
                applyFraction(anim.animatedValue as Float)
            }
            start()
        }
    }

    /**
     * Zobrazí AppBar zpět do výchozí polohy.
     *
     * @param animate {@code true} pro plynulou animaci, {@code false} pro okamžité zobrazení
     */
    @JvmOverloads
    fun show(animate: Boolean = true) {
        setHidden(hidden = false, animate = animate)
    }

    /**
     * Aktualizuje rozměry systémové stavové lišty a toolbaru a přepočítá výšku ochranného scrimu.
     *
     * @param statusBarInsetTop Výška horního systémového insetu v pixelech
     * @param toolbarHeightPx Výška samotného toolbaru v pixelech
     */
    fun updateInsets(statusBarInsetTop: Int, toolbarHeightPx: Int) {
        this.statusBarInsetTop = statusBarInsetTop.coerceAtLeast(0)
        this.toolbarHeightPx = toolbarHeightPx.coerceAtLeast(0)

        statusBarScrim?.let { scrim ->
            val density = scrim.resources.displayMetrics.density
            val targetHeight = if (this.statusBarInsetTop > 0) {
                this.statusBarInsetTop + (SCRIM_EXTRA_FADE_DP * density).roundToInt()
            } else {
                0
            }
            val lp = scrim.layoutParams
            if (lp != null && lp.height != targetHeight) {
                lp.height = targetHeight
                scrim.layoutParams = lp
            }
        }

        applyFraction(currentFraction)
    }

    /**
     * Aktualizuje barvu přechodu ochranného scrimu pod stavovou lištou podle aktuálního motivu.
     *
     * @param surfaceColor Barva povrchu ({@code colorSurface}) aktuálního motivu
     */
    fun updateSurfaceColors(@ColorInt surfaceColor: Int) {
        val scrim = statusBarScrim ?: return
        val gradient = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                ColorUtils.setAlphaComponent(surfaceColor, 0xEB),
                ColorUtils.setAlphaComponent(surfaceColor, 0xD9),
                ColorUtils.setAlphaComponent(surfaceColor, 0x99),
                ColorUtils.setAlphaComponent(surfaceColor, 0x00),
            ),
        )
        scrim.background = gradient
    }

    /**
     * Uvolní běžící animátor při zničení aktivity.
     */
    fun release() {
        animator?.cancel()
        animator = null
    }

    private fun applyFraction(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        currentFraction = clamped

        val effectiveToolbarHeight = resolveToolbarHeightPx()
        val hideDistance = resolveHideDistancePx(effectiveToolbarHeight)

        appBarLayout?.let { appBar ->
            appBar.translationY = -clamped * hideDistance
            appBar.importantForAccessibility = if (clamped > 0.5f) {
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            } else {
                View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
            }
        }

        statusBarScrim?.let { scrim ->
            scrim.alpha = if (statusBarInsetTop > 0) clamped else 0f
            if (scrim.background == null && statusBarInsetTop > 0) {
                scrim.setBackgroundColor(Color.TRANSPARENT)
            }
        }

        val newOffsetPx = (clamped * effectiveToolbarHeight).roundToInt()
        if (newOffsetPx != currentHiddenOffsetPx) {
            currentHiddenOffsetPx = newOffsetPx
            onOffsetChanged(newOffsetPx)
        }
    }

    private fun resolveToolbarHeightPx(): Int {
        if (toolbarHeightPx > 0) return toolbarHeightPx
        val appBar = appBarLayout ?: return 0
        val measured = (appBar.height - statusBarInsetTop).coerceAtLeast(0)
        if (measured > 0) return measured
        return (DEFAULT_TOOLBAR_HEIGHT_DP * appBar.resources.displayMetrics.density).roundToInt()
    }

    private fun resolveHideDistancePx(effectiveToolbarHeight: Int): Int {
        val measuredHeight = appBarLayout?.height ?: 0
        return if (measuredHeight > 0) {
            measuredHeight
        } else {
            statusBarInsetTop + effectiveToolbarHeight
        }
    }

    companion object {
        private const val ANIMATION_DURATION_MS = 550L
        private const val MIN_ANIMATION_DURATION_MS = 180L
        private const val DEFAULT_TOOLBAR_HEIGHT_DP = 56
        private const val SCRIM_EXTRA_FADE_DP = 12
    }
}
