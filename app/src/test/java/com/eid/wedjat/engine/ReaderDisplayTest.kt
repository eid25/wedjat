package com.eid.wedjat.engine

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The reader's font size and theme are the two things a reader sets once and
 * expects to stay set. The clamp is what keeps a stored value from a broken build
 * from turning the article into unreadable text.
 */
class ReaderDisplayTest {

    @Test
    fun `the default is normal size on paper`() {
        assertEquals(ReaderDisplay(1f, ReaderTheme.PAPER), ReaderDisplay.of(null, null))
    }

    @Test
    fun `a saved size and theme come back`() {
        assertEquals(
            ReaderDisplay(1.4f, ReaderTheme.DARK),
            ReaderDisplay.of("1.4", "dark"),
        )
    }

    @Test
    fun `anything unreadable falls back to the default`() {
        assertEquals(ReaderDisplay(1f, ReaderTheme.PAPER), ReaderDisplay.of("huge", "purple"))
        assertEquals(ReaderDisplay(1f, ReaderTheme.PAPER), ReaderDisplay.of("", ""))
    }

    @Test
    fun `the size is clamped to what the layout supports`() {
        assertEquals(ReaderDisplay.MIN_SCALE, ReaderDisplay.clamp(0.1f))
        assertEquals(ReaderDisplay.MAX_SCALE, ReaderDisplay.clamp(9f))
        assertEquals(1.25f, ReaderDisplay.clamp(1.25f))
        assertEquals(1f, ReaderDisplay.clamp(Float.NaN))
        assertEquals(1f, ReaderDisplay.clamp(Float.POSITIVE_INFINITY))
    }

    @Test
    fun `a saved size outside the range is pulled back into it`() {
        assertEquals(ReaderDisplay.MAX_SCALE, ReaderDisplay.of("7.5", "sepia").fontScale)
        assertEquals(ReaderDisplay.MIN_SCALE, ReaderDisplay.of("0.1", "sepia").fontScale)
    }

    @Test
    fun `stepping the size keeps the theme`() {
        assertEquals(ReaderDisplay(1.2f, ReaderTheme.SEPIA), ReaderDisplay(1.1f, ReaderTheme.SEPIA).scaled(1.2f))
    }

    @Test
    fun `a record round-trips through the store format`() {
        val display = ReaderDisplay(1.3f, ReaderTheme.SEPIA)
        val record = ReaderDisplay.record(display)
        assertEquals(display, ReaderDisplay.of(record[ReaderDisplay.KEY_SCALE], record[ReaderDisplay.KEY_THEME]))
    }
}
