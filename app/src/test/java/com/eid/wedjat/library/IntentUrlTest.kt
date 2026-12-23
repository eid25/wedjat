package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Links from other apps: http and https only. */
class IntentUrlTest {

    private val view = "android.intent.action.VIEW"

    @Test
    fun aWebLinkIsOpened() {
        assertEquals("https://example.com/a", IntentUrl.from(view, "https", "https://example.com/a"))
        assertEquals("http://example.com", IntentUrl.from(view, "http", "http://example.com"))
    }

    @Test
    fun otherSchemesAreRefused() {
        assertNull(IntentUrl.from(view, "file", "file:///sdcard/secret.html"))
        assertNull(IntentUrl.from(view, "javascript", "javascript:alert(1)"))
        assertNull(IntentUrl.from(view, "content", "content://com.example/x"))
        assertNull(IntentUrl.from(view, "intent", "intent://example.com#Intent;end"))
    }

    @Test
    fun theActionHasToBeView() {
        assertNull(IntentUrl.from("android.intent.action.SEND", "https", "https://example.com"))
        assertNull(IntentUrl.from(null, "https", "https://example.com"))
    }

    @Test
    fun anEmptyAddressIsIgnored() {
        assertNull(IntentUrl.from(view, "https", ""))
        assertNull(IntentUrl.from(view, "https", null))
        assertNull(IntentUrl.from(view, null, "https://example.com"))
    }
}
