package com.eid.wedjat.library

/**
 * What the page says about itself, in CSS pixels, before the zoom is applied.
 *
 * The numbers come from the page-tools content script (`metrics`); keeping them in
 * a plain data class is what lets the arithmetic below run in a unit test without
 * a browser.
 */
data class PageMetrics(
    val viewportWidth: Double,
    val viewportHeight: Double,
    val scrollX: Double,
    val scrollY: Double,
    val pageWidth: Double,
    val pageHeight: Double,
    val zoom: Double = 1.0,
)

/** Where the page should sit after a tap: the zoom level and the two scroll offsets. */
data class ZoomPlan(val scale: Double, val scrollX: Double, val scrollY: Double) {
    val active: Boolean get() = scale > TapZoom.NORMAL + 0.001
}

/**
 * One-tap zoom: a single tap enlarges the part of the page that was tapped, and a
 * tap while zoomed puts it back.
 *
 * Two rules keep it from feeling broken:
 * - the tapped point ends up in the middle of the screen, and
 * - the scroll never leaves the page, so tapping near an edge does not show blank
 *   space beside the content.
 *
 * The page's own `zoom` is the only thing changed; nothing about the site's layout
 * is rewritten, so a tap back restores it exactly.
 */
object TapZoom {

    /** How far one tap goes. Big enough to read, small enough to keep context. */
    const val SCALE = 2.5
    const val MIN_SCALE = 1.5
    const val MAX_SCALE = 4.0
    const val NORMAL = 1.0

    /** The plan for a tap at ([tapX], [tapY]) in viewport pixels. */
    fun plan(
        tapX: Double,
        tapY: Double,
        metrics: PageMetrics,
        scale: Double = SCALE,
    ): ZoomPlan {
        val target = scale.coerceIn(MIN_SCALE, MAX_SCALE)
        val pageX = (tapX + metrics.scrollX).coerceAtLeast(0.0)
        val pageY = (tapY + metrics.scrollY).coerceAtLeast(0.0)
        val maxX = (metrics.pageWidth * target - metrics.viewportWidth).coerceAtLeast(0.0)
        val maxY = (metrics.pageHeight * target - metrics.viewportHeight).coerceAtLeast(0.0)
        val x = (pageX * target - metrics.viewportWidth / 2.0).coerceIn(0.0, maxX)
        val y = (pageY * target - metrics.viewportHeight / 2.0).coerceIn(0.0, maxY)
        return ZoomPlan(target, x, y)
    }

    /**
     * The way back. While zoomed, a scroll offset counts in zoomed pixels, so
     * dividing by the current zoom keeps the reader looking at the same paragraph
     * instead of jumping to the top of the page.
     */
    fun reset(metrics: PageMetrics): ZoomPlan {
        val current = if (metrics.zoom > 0.0) metrics.zoom else NORMAL
        return ZoomPlan(
            scale = NORMAL,
            scrollX = (metrics.scrollX / current).coerceAtLeast(0.0),
            scrollY = (metrics.scrollY / current).coerceAtLeast(0.0),
        )
    }

    fun isZoomed(metrics: PageMetrics): Boolean = metrics.zoom > NORMAL + 0.001

    /** What the bar says while the mode is on and the page is enlarged. */
    fun label(zoomed: Boolean, arabic: Boolean): String = when {
        arabic && zoomed -> "تكبير شغّال — دوس ترجّع"
        arabic -> "تكبير بضغطة: دوس على أي حتة"
        zoomed -> "Zoomed - tap to reset"
        else -> "One-tap zoom: tap anywhere"
    }
}
