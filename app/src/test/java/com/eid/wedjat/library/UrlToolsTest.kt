package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlToolsTest {

    @Test
    fun `host is taken without scheme, port or www`() {
        assertEquals("example.com", UrlTools.host("https://www.example.com/a/b?c=1#d"))
        assertEquals("example.com", UrlTools.host("http://example.com:8080/"))
        assertEquals("sub.example.co.uk", UrlTools.host("https://sub.example.co.uk"))
        assertEquals("example.com", UrlTools.host("https://user:pass@example.com/x"))
        assertEquals("", UrlTools.host(""))
    }

    @Test
    fun `normalize keeps pages and drops everything else`() {
        assertEquals("https://example.com/a", UrlTools.normalize(" https://example.com/a#top "))
        assertEquals("http://example.com", UrlTools.normalize("http://example.com"))
        assertNull(UrlTools.normalize("about:home"))
        assertNull(UrlTools.normalize("blob:https://example.com/x"))
        assertNull(UrlTools.normalize("https://"))
        assertNull(UrlTools.normalize(""))
    }

    @Test
    fun `the address field tells an address from a search`() {
        assertTrue(UrlTools.looksLikeUrl("example.com"))
        assertTrue(UrlTools.looksLikeUrl("https://example.com/a b".replace(" ", "")))
        assertFalse(UrlTools.looksLikeUrl("كيف حالك"))
        assertFalse(UrlTools.looksLikeUrl("example"))
        assertFalse(UrlTools.looksLikeUrl(".com"))
    }

    @Test
    fun `toUrl adds https only when there is no scheme`() {
        assertEquals("https://example.com", UrlTools.toUrl("example.com"))
        assertEquals("http://example.com", UrlTools.toUrl("http://example.com"))
    }
}
