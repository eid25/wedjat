package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawnGestureTest {

    private fun path(vararg points: Pair<Double, Double>) =
        points.map { StrokePoint(it.first, it.second) }

    private fun rightThenDown() = path(
        0.0 to 0.0,
        30.0 to 0.0,
        60.0 to 0.0,
        60.0 to 30.0,
        60.0 to 60.0,
    )

    @Test
    fun `a straight swipe is one direction and is not a custom gesture`() {
        val drawn = DrawnGestures.pattern(path(0.0 to 0.0, 40.0 to 0.0, 80.0 to 0.0))
        assertEquals("r", drawn?.code)
        assertFalse(drawn!!.isCustom)
    }

    @Test
    fun `an L drawn by hand reads right then down`() {
        val drawn = DrawnGestures.pattern(rightThenDown())
        assertEquals("rd", drawn?.code)
        assertEquals("→↓", drawn?.arrows)
        assertTrue(drawn!!.isCustom)
    }

    @Test
    fun `a tap is not a gesture`() {
        assertNull(DrawnGestures.pattern(path(0.0 to 0.0, 10.0 to 0.0, 20.0 to 0.0)))
        assertNull(DrawnGestures.pattern(emptyList()))
        assertNull(DrawnGestures.pattern(path(0.0 to 0.0)))
    }

    @Test
    fun `a shape nobody could repeat on purpose is refused`() {
        val scribble = path(
            0.0 to 0.0,
            30.0 to 0.0,
            30.0 to 30.0,
            60.0 to 30.0,
            60.0 to 60.0,
            90.0 to 60.0,
            90.0 to 90.0,
        )
        assertNull(DrawnGestures.pattern(scribble))
    }

    @Test
    fun `a saved list reads back exactly`() {
        val gestures = listOf(
            CustomGesture(DrawnPattern.of("rd")!!, GestureAction.BACK),
            CustomGesture(DrawnPattern.of("dl")!!, GestureAction.NEW_TAB),
        )
        val raw = DrawnGestures.serialize(gestures)
        assertEquals("rd=back;dl=new_tab", raw)
        assertEquals(gestures, DrawnGestures.parse(raw))
    }

    @Test
    fun `a broken saved list drops what it cannot trust`() {
        val parsed = DrawnGestures.parse("rd=nonsense;xy=back;dl=back;=reload;ru=")
        // "rd" has no action, "xy" is not a direction, the rest are empty.
        assertEquals(listOf(CustomGesture(DrawnPattern.of("dl")!!, GestureAction.BACK)), parsed)
        assertTrue(DrawnGestures.parse(null).isEmpty())
        assertTrue(DrawnGestures.parse("   ").isEmpty())
    }

    @Test
    fun `claiming an action takes it away from the gesture that had it`() {
        val start = listOf(CustomGesture(DrawnPattern.of("rd")!!, GestureAction.BACK))
        val bound = DrawnGestures.bind(start, DrawnPattern.of("dl")!!, GestureAction.BACK)
        assertEquals(1, bound.size)
        assertEquals("dl", bound.first().code)
    }

    @Test
    fun `the same shape drawn again replaces its own action`() {
        val start = listOf(CustomGesture(DrawnPattern.of("rd")!!, GestureAction.BACK))
        val bound = DrawnGestures.bind(start, DrawnPattern.of("rd")!!, GestureAction.RELOAD)
        assertEquals(1, bound.size)
        assertEquals(GestureAction.RELOAD, bound.first().action)
    }

    @Test
    fun `a new gesture at the cap pushes the oldest one out`() {
        val full = listOf(
            "rd" to GestureAction.BACK,
            "dl" to GestureAction.FORWARD,
            "ru" to GestureAction.RELOAD,
            "ud" to GestureAction.NEW_TAB,
            "lr" to GestureAction.TABS,
            "rl" to GestureAction.SEARCH,
        ).map { CustomGesture(DrawnPattern.of(it.first)!!, it.second) }
        assertEquals(DrawnGestures.MAX_GESTURES, full.size)
        val bound = DrawnGestures.bind(full, DrawnPattern.of("du")!!, GestureAction.CLOSE_TAB)
        assertEquals(DrawnGestures.MAX_GESTURES, bound.size)
        assertTrue(bound.none { it.code == "rd" })
        assertTrue(bound.any { it.code == "du" })
    }

    @Test
    fun `a hand drawn shape matches the saved one it meant`() {
        val saved = listOf(CustomGesture(DrawnPattern.of("rd")!!, GestureAction.BACK))
        assertEquals(
            GestureAction.BACK,
            DrawnGestures.actionFor(saved, DrawnGestures.pattern(rightThenDown())),
        )
        // A wobbly version of the same L: same start, same end, same length.
        val wobbly = listOf(
            CustomGesture(DrawnPattern.of("rul")!!, GestureAction.FORWARD),
        )
        assertEquals(
            GestureAction.FORWARD,
            DrawnGestures.actionFor(wobbly, DrawnPattern.of("rdl")!!),
        )
        assertNull(DrawnGestures.actionFor(saved, null))
        assertNull(DrawnGestures.actionFor(emptyList(), DrawnPattern.of("rd")!!))
    }

    @Test
    fun `removing a gesture leaves the rest alone`() {
        val list = listOf(
            CustomGesture(DrawnPattern.of("rd")!!, GestureAction.BACK),
            CustomGesture(DrawnPattern.of("dl")!!, GestureAction.NEW_TAB),
        )
        assertEquals(listOf("dl"), DrawnGestures.remove(list, "rd").map { it.code })
    }
}
