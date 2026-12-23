package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureClassifierTest {

    private fun stroke(
        points: List<Pair<Float, Float>>,
        pointers: Int = 1,
        stepMs: Long = 16,
        startMs: Long = 1_000,
        previousTapAt: Long = -1,
        previousTap: Pair<Float, Float> = 0f to 0f,
    ): GestureStroke {
        val samples = points.mapIndexed { index, point ->
            GestureSample(point.first, point.second, pointers, startMs + index * stepMs)
        }
        return GestureStroke(samples, previousTapAt, previousTap.first, previousTap.second)
    }

    @Test
    fun `a still finger is a tap`() {
        assertEquals(Gesture.TAP, GestureClassifier.classify(stroke(listOf(10f to 10f, 12f to 11f, 12f to 11f))))
    }

    @Test
    fun `a held finger is a long press`() {
        val held = stroke(listOf(10f to 10f, 10f to 10f, 11f to 10f), stepMs = 300)
        assertEquals(Gesture.LONG_PRESS, GestureClassifier.classify(held))
    }

    @Test
    fun `a second tap in time and in place is a double tap`() {
        val second = stroke(
            listOf(200f to 300f, 202f to 301f),
            startMs = 1_000,
            previousTapAt = 850,
            previousTap = 201f to 300f,
        )
        assertEquals(Gesture.DOUBLE_TAP, GestureClassifier.classify(second))
    }

    @Test
    fun `a second tap too late or too far away stays a tap`() {
        val late = stroke(
            listOf(200f to 300f, 202f to 301f),
            startMs = 2_000,
            previousTapAt = 1_000,
            previousTap = 201f to 300f,
        )
        assertEquals(Gesture.TAP, GestureClassifier.classify(late))
        val far = stroke(
            listOf(200f to 300f, 202f to 301f),
            startMs = 1_000,
            previousTapAt = 900,
            previousTap = 40f to 40f,
        )
        assertEquals(Gesture.TAP, GestureClassifier.classify(far))
    }

    @Test
    fun `each direction is its own swipe`() {
        assertEquals(Gesture.SWIPE_RIGHT, GestureClassifier.classify(stroke(listOf(10f to 50f, 80f to 50f, 160f to 52f))))
        assertEquals(Gesture.SWIPE_LEFT, GestureClassifier.classify(stroke(listOf(160f to 50f, 90f to 50f, 10f to 52f))))
        assertEquals(Gesture.SWIPE_DOWN, GestureClassifier.classify(stroke(listOf(50f to 10f, 50f to 80f, 52f to 160f))))
        assertEquals(Gesture.SWIPE_UP, GestureClassifier.classify(stroke(listOf(50f to 160f, 50f to 90f, 52f to 10f))))
    }

    @Test
    fun `two fingers sideways is its own gesture, one finger is not`() {
        val two = stroke(listOf(10f to 50f, 60f to 52f, 120f to 54f), pointers = 2)
        assertEquals(Gesture.TWO_FINGER, GestureClassifier.classify(two))
        val one = stroke(listOf(10f to 50f, 60f to 52f, 120f to 54f), pointers = 1)
        assertEquals(Gesture.SWIPE_RIGHT, GestureClassifier.classify(one))
    }

    @Test
    fun `a stroke that turns a corner is an L`() {
        val rightThenUp = stroke(listOf(10f to 90f, 70f to 90f, 130f to 90f, 130f to 40f, 130f to 10f))
        assertEquals(Gesture.L_SHAPE, GestureClassifier.classify(rightThenUp))
        val downThenLeft = stroke(listOf(200f to 10f, 200f to 90f, 200f to 150f, 140f to 150f, 90f to 150f))
        assertEquals(Gesture.L_SHAPE, GestureClassifier.classify(downThenLeft))
    }

    @Test
    fun `a short corner is not an L`() {
        val shortLegs = stroke(listOf(10f to 90f, 40f to 90f, 40f to 60f))
        assertEquals(Gesture.SWIPE_RIGHT, GestureClassifier.classify(shortLegs))
    }

    @Test
    fun `an edge swipe has to start at the side of the page`() {
        assertTrue(GestureClassifier.isEdgeSwipe(startX = 4f, endX = 140f, width = 400f))
        assertTrue(GestureClassifier.isEdgeSwipe(startX = 398f, endX = 240f, width = 400f))
        assertFalse(GestureClassifier.isEdgeSwipe(startX = 200f, endX = 330f, width = 400f))
        assertFalse(GestureClassifier.isEdgeSwipe(startX = 4f, endX = 20f, width = 400f))
    }
}
