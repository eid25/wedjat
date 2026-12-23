package com.eid.wedjat.library

import kotlin.math.abs

/** Which way through the page's own history a horizontal swipe goes. */
enum class HistoryStep { BACK, FORWARD, NONE }

/**
 * A horizontal swipe on the address bar steps through the history of the page,
 * the way the same swipe does on the page itself.
 *
 * Two rules keep it from firing by accident: the finger has to travel further than
 * [THRESHOLD_DP], and the swipe has to be mostly horizontal (at least [SLOPE]
 * times wider than it is tall), so scrolling the bar area with a thumb does not
 * jump the page back.
 */
object AddressSwipe {

    const val THRESHOLD_DP = 44f
    const val SLOPE = 1.6f

    fun classify(dx: Float, dy: Float, thresholdPx: Float): HistoryStep {
        val threshold = if (thresholdPx > 0f) thresholdPx else THRESHOLD_DP
        if (abs(dx) < threshold) return HistoryStep.NONE
        if (abs(dx) < abs(dy) * SLOPE) return HistoryStep.NONE
        // Same direction as the gesture bar: a swipe to the right goes back.
        return if (dx > 0f) HistoryStep.BACK else HistoryStep.FORWARD
    }

    /** Whether the page can actually take that step. */
    fun canStep(step: HistoryStep, canGoBack: Boolean, canGoForward: Boolean): Boolean =
        when (step) {
            HistoryStep.BACK -> canGoBack
            HistoryStep.FORWARD -> canGoForward
            HistoryStep.NONE -> false
        }

    fun label(step: HistoryStep, arabic: Boolean): String? = when (step) {
        HistoryStep.BACK -> if (arabic) "رجوع" else "Back"
        HistoryStep.FORWARD -> if (arabic) "تقدّم" else "Forward"
        HistoryStep.NONE -> null
    }
}
