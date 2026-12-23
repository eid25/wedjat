package com.eid.wedjat.ui.skin

import android.view.HapticFeedbackConstants
import android.view.View
import com.eid.wedjat.library.GestureHaptics
import com.eid.wedjat.library.HapticKind

/**
 * Plays the buzz the library picked for a gesture.
 *
 * The mapping from a gesture to a kind is `library/GestureHaptics`, where the tests
 * hold it; this file only turns a kind into the Android feedback constant, so the hand
 * can tell a tap from an upward swipe without looking at the screen.
 */
internal object Haptics {

    fun constant(kind: HapticKind): Int? = when (kind) {
        HapticKind.NONE -> null
        HapticKind.TICK -> HapticFeedbackConstants.CLOCK_TICK
        HapticKind.DOUBLE_TICK -> HapticFeedbackConstants.KEYBOARD_TAP
        HapticKind.THUD -> HapticFeedbackConstants.CONTEXT_CLICK
        HapticKind.BUZZ -> HapticFeedbackConstants.VIRTUAL_KEY
        HapticKind.LONG_BUZZ -> HapticFeedbackConstants.LONG_PRESS
    }

    fun play(view: View, kind: HapticKind) {
        constant(kind)?.let { view.performHapticFeedback(it) }
    }

    /** A plain button press, for the reach strip and the capsule's own buttons. */
    fun press(view: View, enabled: Boolean) = play(view, GestureHaptics.forPress(enabled))
}
