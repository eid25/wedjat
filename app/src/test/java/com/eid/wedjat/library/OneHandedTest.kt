package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OneHandedTest {

    @Test
    fun `one-handed mode makes every target bigger, never smaller`() {
        val normal = OneHanded.metrics(false)
        val oneHand = OneHanded.metrics(true)
        assertTrue(oneHand.touchTargetDp > normal.touchTargetDp)
        assertTrue(oneHand.iconDp > normal.iconDp)
        assertTrue(oneHand.capsuleHeightDp > normal.capsuleHeightDp)
    }

    @Test
    fun `one-handed targets clear the material minimum`() {
        assertTrue(OneHanded.comfortable(OneHanded.metrics(true)))
        assertFalse(OneHanded.comfortable(OneHanded.metrics(false)))
        assertTrue(OneHanded.oneHand.touchTargetDp >= OneHanded.MIN_TARGET_DP)
    }

    @Test
    fun `one-handed mode keeps the chrome at the bottom and adds the reach strip`() {
        val oneHand = OneHanded.metrics(true)
        assertTrue(oneHand.toolbarAtBottom)
        assertTrue(oneHand.reachRow)
        val normal = OneHanded.metrics(false)
        assertFalse(normal.toolbarAtBottom)
        assertFalse(normal.reachRow)
    }

    @Test
    fun `the capsule sits closer to the thumb in one-handed mode`() {
        assertTrue(OneHanded.metrics(true).capsuleBottomDp < OneHanded.metrics(false).capsuleBottomDp)
    }

    @Test
    fun `the reach strip puts back nearest the thumb in both directions`() {
        val rtl = OneHanded.reachActions(rtl = true)
        val ltr = OneHanded.reachActions(rtl = false)
        assertEquals(GestureAction.BACK, rtl.first())
        assertEquals(GestureAction.BACK, ltr.last())
        assertEquals(rtl.size, ltr.size)
        assertEquals(rtl.toSet(), ltr.toSet())
    }

    @Test
    fun `the reach strip never repeats an action`() {
        val actions = OneHanded.reachActions(rtl = true)
        assertEquals(actions.size, actions.toSet().size)
    }
}
