package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressSwipeTest {

    @Test
    fun `a swipe to the right goes back`() {
        assertEquals(HistoryStep.BACK, AddressSwipe.classify(dx = 120f, dy = 8f, thresholdPx = 90f))
    }

    @Test
    fun `a swipe to the left goes forward`() {
        assertEquals(HistoryStep.FORWARD, AddressSwipe.classify(dx = -120f, dy = 8f, thresholdPx = 90f))
    }

    @Test
    fun `a short drag is not a step`() {
        assertEquals(HistoryStep.NONE, AddressSwipe.classify(dx = 40f, dy = 2f, thresholdPx = 90f))
    }

    @Test
    fun `a mostly vertical drag is not a step`() {
        assertEquals(HistoryStep.NONE, AddressSwipe.classify(dx = 100f, dy = 90f, thresholdPx = 90f))
    }

    @Test
    fun `the threshold falls back to the default when it is missing`() {
        assertEquals(HistoryStep.NONE, AddressSwipe.classify(dx = 30f, dy = 0f, thresholdPx = 0f))
        assertEquals(HistoryStep.BACK, AddressSwipe.classify(dx = 60f, dy = 0f, thresholdPx = 0f))
    }

    @Test
    fun `a step only runs when the page can take it`() {
        assertTrue(AddressSwipe.canStep(HistoryStep.BACK, canGoBack = true, canGoForward = false))
        assertFalse(AddressSwipe.canStep(HistoryStep.BACK, canGoBack = false, canGoForward = true))
        assertTrue(AddressSwipe.canStep(HistoryStep.FORWARD, canGoBack = false, canGoForward = true))
        assertFalse(AddressSwipe.canStep(HistoryStep.NONE, canGoBack = true, canGoForward = true))
    }

    @Test
    fun `the hint names the step in both languages`() {
        assertEquals("رجوع", AddressSwipe.label(HistoryStep.BACK, arabic = true))
        assertEquals("Forward", AddressSwipe.label(HistoryStep.FORWARD, arabic = false))
        assertEquals(null, AddressSwipe.label(HistoryStep.NONE, arabic = true))
    }
}
