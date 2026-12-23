package com.eid.wedjat.library

/** Where a "top or bottom of the page" tap should send the page next. */
enum class ScrollTarget { TOP, BOTTOM }

/**
 * The double tap on the top bar jumps to the end of the page and the next one jumps
 * back: at the top of the page the only useful jump is down, and anywhere else it is
 * up. A page that has barely moved counts as the top, so a tap on a short page does
 * not look broken.
 */
object ScrollToggle {

    const val NEAR_TOP = 24

    fun target(scrollY: Int, nearTop: Int = NEAR_TOP): ScrollTarget =
        if (scrollY > nearTop) ScrollTarget.TOP else ScrollTarget.BOTTOM
}
