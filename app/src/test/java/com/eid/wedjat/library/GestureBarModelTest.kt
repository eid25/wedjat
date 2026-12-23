package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureBarModelTest {

    @Test
    fun `the default bar has one action for every gesture`() {
        val config = GestureBar.default()
        assertTrue(config.enabled)
        assertEquals(Gesture.entries.size, config.bindings.size)
        assertEquals(GestureAction.BACK, GestureBar.actionFor(config, Gesture.SWIPE_RIGHT))
        assertEquals(GestureAction.SEARCH, GestureBar.actionFor(config, Gesture.TAP))
    }

    @Test
    fun `a saved bar reads back exactly`() {
        val config = GestureBar.default().let {
            GestureBar.bind(it, Gesture.TAP, GestureAction.NEW_TAB)
        }
        val restored = GestureBar.parse(GestureBar.serialize(config))
        assertEquals(config, restored)
    }

    @Test
    fun `a broken or partial value still gives every gesture an action`() {
        val restored = GestureBar.parse("left=nonsense;up=back;tap=")
        assertEquals(Gesture.entries.size, restored.bindings.size)
        assertEquals(GestureAction.BACK, restored.bindings[Gesture.SWIPE_UP])
        assertEquals(Gesture.entries.size, restored.bindings.values.toSet().size)
    }

    @Test
    fun `an empty value is the default bar`() {
        assertEquals(GestureBar.default(), GestureBar.parse(null))
        assertEquals(GestureBar.default(), GestureBar.parse("   "))
    }

    @Test
    fun `binding an action that is taken swaps the two gestures`() {
        val config = GestureBar.default()
        val swapped = GestureBar.bind(config, Gesture.SWIPE_RIGHT, GestureAction.TABS)
        assertEquals(GestureAction.TABS, swapped.bindings[Gesture.SWIPE_RIGHT])
        assertEquals(GestureAction.BACK, swapped.bindings[Gesture.SWIPE_UP])
        assertEquals(Gesture.entries.size, swapped.bindings.values.toSet().size)
    }

    @Test
    fun `a bar that is switched off does nothing`() {
        val off = GestureBar.default().copy(enabled = false)
        assertNull(GestureBar.actionFor(off, Gesture.TAP))
        assertFalse(GestureBar.parse("enabled=0").enabled)
    }
}
