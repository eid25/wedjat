package com.eid.wedjat.engine

import com.eid.wedjat.library.PageMetrics
import com.eid.wedjat.library.TapZoom
import com.eid.wedjat.library.ZoomPlan
import org.json.JSONObject

/**
 * One-tap zoom, over the page-tools content script.
 *
 * GeckoView 162 has no `evaluateJS` and no zoom call on its pan/zoom controller,
 * so the page is asked two questions instead: `metrics` says how big the screen and
 * the page are, and `zoom` sets the page's own CSS zoom and scroll. The arithmetic
 * is in [TapZoom], where it is covered by unit tests; this class only carries the
 * numbers across.
 */
class PageZoom(private val companion: CompanionBridge) {

    suspend fun metrics(tabId: String): PageMetrics? {
        val data = companion.command(CMD_METRICS, tabId) ?: return null
        return PageMetrics(
            viewportWidth = data.optDouble("viewportWidth", 0.0),
            viewportHeight = data.optDouble("viewportHeight", 0.0),
            scrollX = data.optDouble("scrollX", 0.0),
            scrollY = data.optDouble("scrollY", 0.0),
            pageWidth = data.optDouble("pageWidth", 0.0),
            pageHeight = data.optDouble("pageHeight", 0.0),
            zoom = data.optDouble("zoom", 1.0),
        )
    }

    suspend fun apply(tabId: String, plan: ZoomPlan): Boolean {
        val args = JSONObject()
            .put("scale", plan.scale)
            .put("scrollX", plan.scrollX)
            .put("scrollY", plan.scrollY)
        return companion.command(CMD_ZOOM, tabId, args) != null
    }

    /**
     * One tap: enlarge the tapped point, or put the page back when it is already
     * enlarged. Null means the page could not answer, and the caller says so.
     */
    suspend fun toggle(tabId: String, tapX: Double, tapY: Double): ZoomPlan? {
        val metrics = metrics(tabId) ?: return null
        val plan = if (TapZoom.isZoomed(metrics)) {
            TapZoom.reset(metrics)
        } else {
            TapZoom.plan(tapX, tapY, metrics)
        }
        return if (apply(tabId, plan)) plan else null
    }

    /** Puts the page back when the mode is switched off. */
    suspend fun clear(tabId: String): Boolean {
        val metrics = metrics(tabId) ?: return false
        return apply(tabId, TapZoom.reset(metrics))
    }

    private companion object {
        const val CMD_METRICS = "metrics"
        const val CMD_ZOOM = "zoom"
    }
}
