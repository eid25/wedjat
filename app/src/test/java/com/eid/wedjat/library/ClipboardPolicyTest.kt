package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipboardPolicyTest {

    @Test
    fun `a missing value is one minute and zero means never`() {
        assertEquals(ClipboardPolicy.DEFAULT_SECONDS, ClipboardPolicy.parse(null))
        assertEquals(ClipboardPolicy.NEVER, ClipboardPolicy.parse("0"))
        assertEquals(ClipboardPolicy.NEVER, ClipboardPolicy.parse("-30"))
        assertEquals(ClipboardPolicy.DEFAULT_SECONDS, ClipboardPolicy.parse("words"))
    }

    @Test
    fun `a silly value is kept inside a sane range`() {
        assertEquals(600, ClipboardPolicy.parse("99999"))
        assertEquals(5, ClipboardPolicy.parse("1"))
    }

    @Test
    fun `only a positive delay schedules a clear`() {
        assertFalse(ClipboardPolicy.shouldClear(ClipboardPolicy.NEVER))
        assertTrue(ClipboardPolicy.shouldClear(30))
        assertEquals(30_000L, ClipboardPolicy.delayMillis(30))
        assertEquals(0L, ClipboardPolicy.delayMillis(ClipboardPolicy.NEVER))
    }

    @Test
    fun `the clear only touches what we copied`() {
        assertTrue(ClipboardPolicy.stillOurs("https://example.com", "https://example.com"))
        assertFalse(ClipboardPolicy.stillOurs("https://example.com", "something the user copied"))
        assertFalse(ClipboardPolicy.stillOurs(null, "https://example.com"))
        assertFalse(ClipboardPolicy.stillOurs("", ""))
    }

    @Test
    fun `labels are written the way the settings screen shows them`() {
        assertEquals("متبمسحش", ClipboardPolicy.label(ClipboardPolicy.NEVER))
        assertEquals("دقيقة", ClipboardPolicy.label(60))
    }

    @Test
    fun theSameTextInANewerCopyIsNotOurs() {
        // The user copied the same link again in another app: new clip, new stamp.
        assertFalse(ClipboardPolicy.sameClip("https://a.example", "https://a.example", 100L, 200L))
    }

    @Test
    fun ourOwnCopyIsStillOurs() {
        assertTrue(ClipboardPolicy.sameClip("https://a.example", "https://a.example", 100L, 100L))
    }

    @Test
    fun withoutAClipStampNothingIsCleared() {
        assertFalse(ClipboardPolicy.sameClip("https://a.example", "https://a.example", null, null))
        assertFalse(ClipboardPolicy.sameClip("https://a.example", "https://b.example", 100L, 100L))
    }
}
