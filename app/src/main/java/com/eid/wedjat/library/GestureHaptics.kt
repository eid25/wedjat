package com.eid.wedjat.library

/**
 * A different buzz for every gesture (feature 18).
 *
 * The point is to feel which gesture landed without looking at the screen, so no two
 * gestures share a buzz. The Android effect each kind maps to is the skin's business;
 * the choice of kind per gesture lives here where the tests can hold it.
 */
enum class HapticKind(val id: String, val label: String) {
    NONE("none", "من غير اهتزاز"),
    TICK("tick", "نقرة خفيفة"),
    DOUBLE_TICK("double", "نقرتين"),
    THUD("thud", "طرقة"),
    BUZZ("buzz", "رجفة قصيرة"),
    LONG_BUZZ("long", "رجفة طويلة"),
    ;

    companion object {
        fun of(id: String?): HapticKind? = entries.firstOrNull { it.id == id }
    }
}

object GestureHaptics {

    /**
     * One buzz per gesture. The bar reads the gesture, so the buzz tells the hand which
     * one it made: a tap is a tick, an upward swipe a double tick, a downward swipe the
     * long buzz, and the two horizontal swipes are a short buzz and a thud.
     */
    val byGesture: Map<Gesture, HapticKind> = linkedMapOf(
        Gesture.TAP to HapticKind.TICK,
        Gesture.SWIPE_UP to HapticKind.DOUBLE_TICK,
        Gesture.SWIPE_DOWN to HapticKind.LONG_BUZZ,
        Gesture.SWIPE_LEFT to HapticKind.BUZZ,
        Gesture.SWIPE_RIGHT to HapticKind.THUD,
    )

    /** The buzz for a gesture, or none when haptics are off. */
    fun forGesture(gesture: Gesture, enabled: Boolean = true): HapticKind =
        if (enabled) byGesture[gesture] ?: HapticKind.NONE else HapticKind.NONE

    /** The buzz a plain button press gets; a button is not a gesture, so it is a tick. */
    fun forPress(enabled: Boolean = true): HapticKind = if (enabled) HapticKind.TICK else HapticKind.NONE

    /** Every gesture has its own buzz, and none of them is "off". */
    fun distinct(): Boolean {
        val kinds = byGesture.values.toList()
        return kinds.size == Gesture.entries.count { byGesture.containsKey(it) } &&
            kinds.toSet().size == kinds.size &&
            HapticKind.NONE !in kinds
    }

    /** The stored value of the switch, read back safely. */
    fun parse(raw: String?): Boolean = raw == null || raw != "0"
}
