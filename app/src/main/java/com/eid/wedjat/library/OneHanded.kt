package com.eid.wedjat.library

/**
 * One-handed mode (feature 17): everything you press moves down to the bottom of the
 * screen and grows.
 *
 * The numbers live here, not in the skin, so the tests can hold them to the rule the
 * feature asks for: the one-handed target is never smaller than the normal one, and it
 * clears the 48dp Material minimum for a finger target.
 */
data class OneHandedMetrics(
    /** Height of the floating capsule. */
    val capsuleHeightDp: Int,
    /** How far the capsule floats above the bottom edge. */
    val capsuleBottomDp: Int,
    /** Smallest square a control may occupy. */
    val touchTargetDp: Int,
    /** Icon inside that square. */
    val iconDp: Int,
    /** The quick-action strip sits above the capsule. */
    val reachRow: Boolean,
    /** Page-level chrome is drawn at the bottom, not the top. */
    val toolbarAtBottom: Boolean,
)

object OneHanded {

    /** Material's minimum for a finger target. */
    const val MIN_TARGET_DP = 48

    val normal = OneHandedMetrics(
        capsuleHeightDp = 68,
        capsuleBottomDp = 30,
        touchTargetDp = 44,
        iconDp = 22,
        reachRow = false,
        toolbarAtBottom = false,
    )

    val oneHand = OneHandedMetrics(
        capsuleHeightDp = 78,
        capsuleBottomDp = 10,
        touchTargetDp = 56,
        iconDp = 26,
        reachRow = true,
        toolbarAtBottom = true,
    )

    fun metrics(enabled: Boolean): OneHandedMetrics = if (enabled) oneHand else normal

    /** True when every target in [metrics] is big enough for a thumb. */
    fun comfortable(metrics: OneHandedMetrics): Boolean = metrics.touchTargetDp >= MIN_TARGET_DP

    /**
     * The reach strip, in the order it is drawn. The primary action sits nearest the
     * thumb, so the order flips with the reading direction.
     */
    fun reachActions(rtl: Boolean): List<GestureAction> {
        val actions = listOf(
            GestureAction.BACK,
            GestureAction.FORWARD,
            GestureAction.TABS,
            GestureAction.SEARCH,
            GestureAction.RELOAD,
        )
        return if (rtl) actions else actions.reversed()
    }
}
