package com.eid.wedjat.library

import kotlin.math.abs

/** One reading of the finger while it is on the gesture surface. */
data class GestureSample(
    val x: Float,
    val y: Float,
    val pointers: Int,
    val timeMs: Long,
)

/** How far and how long a stroke has to be before it counts as something. */
data class GestureLimits(
    val tapSlop: Float = 26f,
    val longPressMs: Long = 420,
    val doubleTapMs: Long = 300,
    val twoFingerSlop: Float = 44f,
    val leg: Float = 56f,
    val edgeWidth: Float = 22f,
)

/**
 * The stroke the surface just read, plus the tap before it: a double tap can only be
 * recognised by looking at the tap that came before this one.
 */
data class GestureStroke(
    val samples: List<GestureSample>,
    val previousTapAt: Long = -1L,
    val previousTapX: Float = 0f,
    val previousTapY: Float = 0f,
)

/**
 * Reads one stroke into one gesture: a tap, a double tap, a long press, a two finger
 * scrub, an L, or a plain swipe in one of four directions.
 *
 * The whole decision is here, away from Compose and GeckoView, so the rules are unit
 * tested: an L is a stroke that went one way and then turned a corner, a two finger
 * scrub is a stroke that carried two pointers sideways, and anything too short to be a
 * swipe is a tap unless it was held long enough to be a long press.
 */
object GestureClassifier {

    fun classify(stroke: GestureStroke, limits: GestureLimits = GestureLimits()): Gesture {
        val samples = stroke.samples
        if (samples.isEmpty()) return Gesture.TAP
        if (samples.size == 1) return Gesture.TAP

        val first = samples.first()
        val last = samples.last()
        val dx = last.x - first.x
        val dy = last.y - first.y
        val duration = last.timeMs - first.timeMs
        val pointers = samples.maxOf { it.pointers }

        if (pointers >= 2 && abs(dx) >= limits.twoFingerSlop && abs(dx) >= abs(dy)) {
            return Gesture.TWO_FINGER
        }

        if (pathLength(samples) < limits.tapSlop) {
            if (duration >= limits.longPressMs) return Gesture.LONG_PRESS
            val quick = stroke.previousTapAt >= 0 &&
                first.timeMs - stroke.previousTapAt in 0..limits.doubleTapMs
            val near = abs(first.x - stroke.previousTapX) <= limits.tapSlop * 2 &&
                abs(first.y - stroke.previousTapY) <= limits.tapSlop * 2
            return if (quick && near) Gesture.DOUBLE_TAP else Gesture.TAP
        }

        if (isCorner(samples, limits)) return Gesture.L_SHAPE

        return if (abs(dx) > abs(dy)) {
            if (dx > 0) Gesture.SWIPE_RIGHT else Gesture.SWIPE_LEFT
        } else {
            if (dy > 0) Gesture.SWIPE_DOWN else Gesture.SWIPE_UP
        }
    }

    /**
     * An edge swipe starts in the thin strip at the side of the page and moves inward.
     * It is its own gesture because it never reaches the bar.
     */
    fun isEdgeSwipe(
        startX: Float,
        endX: Float,
        width: Float,
        limits: GestureLimits = GestureLimits(),
    ): Boolean {
        val fromEdge = startX <= limits.edgeWidth || startX >= width - limits.edgeWidth
        return fromEdge && abs(endX - startX) >= limits.leg
    }

    private fun pathLength(samples: List<GestureSample>): Float {
        var total = 0f
        var previous = samples.first()
        samples.drop(1).forEach { sample ->
            total += abs(sample.x - previous.x) + abs(sample.y - previous.y)
            previous = sample
        }
        return total
    }

    /** True when the stroke ran along one axis and then turned along the other. */
    private fun isCorner(samples: List<GestureSample>, limits: GestureLimits): Boolean {
        val legs = ArrayList<Pair<Char, Float>>()
        var axis = ' '
        var length = 0f
        var previous = samples.first()
        samples.drop(1).forEach { sample ->
            val dx = sample.x - previous.x
            val dy = sample.y - previous.y
            previous = sample
            if (abs(dx) < 2f && abs(dy) < 2f) return@forEach
            val next = if (abs(dx) > abs(dy)) 'H' else 'V'
            if (next != axis) {
                if (axis != ' ') legs += axis to length
                axis = next
                length = 0f
            }
            length += if (next == 'H') abs(dx) else abs(dy)
        }
        if (axis != ' ') legs += axis to length
        if (legs.size < 2) return false
        val (firstAxis, firstLength) = legs[0]
        val (secondAxis, secondLength) = legs[1]
        return firstAxis != secondAxis && firstLength >= limits.leg && secondLength >= limits.leg
    }
}
