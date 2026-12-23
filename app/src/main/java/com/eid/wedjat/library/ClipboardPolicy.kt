package com.eid.wedjat.library

/**
 * How long a copied link stays on the clipboard.
 *
 * The clipboard is shared with every app on the phone, so a link copied in the
 * browser should not sit there for hours. The rule that keeps this safe: clear only
 * what we put there. If the user copied something else in the meantime, the newer
 * copy is theirs and stays.
 */
object ClipboardPolicy {

    const val NEVER = 0
    const val DEFAULT_SECONDS = 60

    val choices: List<Int> = listOf(NEVER, 15, 30, 60, 120)

    fun parse(raw: String?): Int {
        val seconds = raw?.trim()?.toIntOrNull() ?: return DEFAULT_SECONDS
        if (seconds <= 0) return NEVER
        return seconds.coerceIn(5, 600)
    }

    fun shouldClear(seconds: Int): Boolean = seconds > 0

    fun delayMillis(seconds: Int): Long = seconds.coerceAtLeast(0) * 1000L

    /** True when the clipboard still holds the text we copied, so clearing it is ours to do. */
    fun stillOurs(expected: String?, current: String?): Boolean {
        if (expected.isNullOrEmpty()) return false
        return expected == current
    }

    /**
     * True only for the exact copy we made: same text and same clipboard entry.
     *
     * Text alone is not ownership. Copying the same link in another app makes the
     * clipboard hold the same text again, and clearing that newer copy would be
     * taking something that is not ours.
     */
    fun sameClip(
        expected: String?,
        current: String?,
        expectedStamp: Long?,
        currentStamp: Long?,
    ): Boolean {
        if (expected.isNullOrEmpty() || expected != current) return false
        if (expectedStamp == null || currentStamp == null) return false
        return expectedStamp == currentStamp
    }

    fun label(seconds: Int): String = when (seconds) {
        NEVER -> "متبمسحش"
        15 -> "١٥ ثانية"
        30 -> "٣٠ ثانية"
        60 -> "دقيقة"
        120 -> "دقيقتين"
        else -> "$seconds ثانية"
    }
}
