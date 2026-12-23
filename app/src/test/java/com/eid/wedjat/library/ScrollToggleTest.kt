package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollToggleTest {

    @Test
    fun `a page at the top jumps down`() {
        assertEquals(ScrollTarget.BOTTOM, ScrollToggle.target(0))
        assertEquals(ScrollTarget.BOTTOM, ScrollToggle.target(ScrollToggle.NEAR_TOP))
    }

    @Test
    fun `a page that moved jumps back up`() {
        assertEquals(ScrollTarget.TOP, ScrollToggle.target(ScrollToggle.NEAR_TOP + 1))
        assertEquals(ScrollTarget.TOP, ScrollToggle.target(9_000))
    }

    @Test
    fun `two taps take the page down and back`() {
        val down = ScrollToggle.target(0)
        assertEquals(ScrollTarget.BOTTOM, down)
        val up = ScrollToggle.target(4_000)
        assertEquals(ScrollTarget.TOP, up)
    }
}
