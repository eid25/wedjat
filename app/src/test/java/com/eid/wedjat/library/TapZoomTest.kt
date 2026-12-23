package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TapZoomTest {

    private fun metrics(
        viewportWidth: Double = 400.0,
        viewportHeight: Double = 800.0,
        scrollX: Double = 0.0,
        scrollY: Double = 0.0,
        pageWidth: Double = 400.0,
        pageHeight: Double = 4000.0,
        zoom: Double = 1.0,
    ) = PageMetrics(viewportWidth, viewportHeight, scrollX, scrollY, pageWidth, pageHeight, zoom)

    @Test
    fun `a tap in the middle of the page puts that point in the middle of the screen`() {
        val plan = TapZoom.plan(200.0, 400.0, metrics(scrollY = 400.0))
        assertEquals(2.5, plan.scale, 0.001)
        // Page point 800 at 2.5x is 2000; half a screen up is 2000 - 400.
        assertEquals(1600.0, plan.scrollY, 0.001)
        // 200 * 2.5 - 200 = 300 sideways, which is inside the page's 600 of slack.
        assertEquals(300.0, plan.scrollX, 0.001)
        assertTrue(plan.active)
    }

    @Test
    fun `a tap near the top left never scrolls above the page`() {
        val plan = TapZoom.plan(10.0, 10.0, metrics())
        assertEquals(0.0, plan.scrollX, 0.001)
        assertEquals(0.0, plan.scrollY, 0.001)
    }

    @Test
    fun `a tap near the bottom right stops at the end of the page`() {
        val plan = TapZoom.plan(390.0, 3990.0, metrics(pageHeight = 1200.0))
        // 1200 * 2.5 - 800 = 2200 is the furthest the page can scroll, and
        // 400 * 2.5 - 400 = 600 the furthest it can go sideways.
        assertEquals(2200.0, plan.scrollY, 0.001)
        assertEquals(600.0, plan.scrollX, 0.001)
    }

    @Test
    fun `a page smaller than the screen does not scroll at all`() {
        val plan = TapZoom.plan(20.0, 20.0, metrics(pageWidth = 100.0, pageHeight = 100.0))
        assertEquals(0.0, plan.scrollX, 0.001)
        assertEquals(0.0, plan.scrollY, 0.001)
    }

    @Test
    fun `the zoom level is kept inside its limits`() {
        assertEquals(TapZoom.MIN_SCALE, TapZoom.plan(0.0, 0.0, metrics(), scale = 0.5).scale, 0.001)
        assertEquals(TapZoom.MAX_SCALE, TapZoom.plan(0.0, 0.0, metrics(), scale = 9.0).scale, 0.001)
    }

    @Test
    fun `resetting keeps the reader where they were`() {
        val zoomed = metrics(scrollY = 2000.0, zoom = 2.5)
        val plan = TapZoom.reset(zoomed)
        assertEquals(1.0, plan.scale, 0.001)
        assertEquals(800.0, plan.scrollY, 0.001)
        assertFalse(plan.active)
    }

    @Test
    fun `a page with no zoom recorded reads as normal`() {
        assertFalse(TapZoom.isZoomed(metrics(zoom = 0.0)))
        assertTrue(TapZoom.isZoomed(metrics(zoom = 2.0)))
    }

    @Test
    fun `the bar says which state it is in, in both languages`() {
        assertTrue(TapZoom.label(zoomed = false, arabic = true).contains("دوس"))
        assertTrue(TapZoom.label(zoomed = true, arabic = true).contains("ترجّع"))
        assertTrue(TapZoom.label(zoomed = true, arabic = false).contains("reset"))
    }
}
