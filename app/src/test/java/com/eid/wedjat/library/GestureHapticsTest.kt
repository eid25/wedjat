package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureHapticsTest {

    @Test
    fun `every gesture has its own buzz`() {
        assertTrue(GestureHaptics.distinct())
        Gesture.entries.forEach { gesture ->
            assertNotEquals(HapticKind.NONE, GestureHaptics.byGesture[gesture])
        }
    }

    @Test
    fun `no two gestures share a buzz`() {
        val kinds = Gesture.entries.map { GestureHaptics.forGesture(it) }
        assertEquals(kinds.size, kinds.toSet().size)
    }

    @Test
    fun `the switch turns every buzz off`() {
        Gesture.entries.forEach { gesture ->
            assertEquals(HapticKind.NONE, GestureHaptics.forGesture(gesture, enabled = false))
        }
        assertEquals(HapticKind.NONE, GestureHaptics.forPress(enabled = false))
    }

    @Test
    fun `a button press is a tick`() {
        assertEquals(HapticKind.TICK, GestureHaptics.forPress())
        assertEquals(HapticKind.TICK, GestureHaptics.forGesture(Gesture.TAP))
    }

    @Test
    fun `an unknown stored value means the buzzes are on`() {
        assertTrue(GestureHaptics.parse(null))
        assertTrue(GestureHaptics.parse("1"))
        assertFalse(GestureHaptics.parse("0"))
    }

    @Test
    fun `a kind reads back from its stored id`() {
        HapticKind.entries.forEach { kind ->
            assertEquals(kind, HapticKind.of(kind.id))
        }
    }
}
