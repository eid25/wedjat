package com.eid.wedjat.engine

import com.eid.wedjat.core.UiLang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SecurityWatchTest {

    @Before
    fun reset() {
        SecurityWatch.clear()
    }

    @Test
    fun legitimateArabicIdnDomainsDoNotTriggerFalseWarnings() {
        SecurityWatch.checkAddress("https://مصر.مصر/news", warnFake = true, lang = UiLang.AR)
        assertNull(SecurityWatch.warning.value)

        // Punycode form of مصر.مصر
        SecurityWatch.checkAddress("https://xn--wgbh1c.xn--wgbh1c/", warnFake = true, lang = UiLang.AR)
        assertNull(SecurityWatch.warning.value)

        SecurityWatch.checkAddress("https://example.com/path", warnFake = true, lang = UiLang.EN)
        assertNull(SecurityWatch.warning.value)
    }

    @Test
    fun mixedScriptAndPunycodeLookalikesRaiseLocalizedWarnings() {
        // Cyrillic 'а' mixed with Latin letters
        SecurityWatch.checkAddress("https://b\u0430nk-login.example/", warnFake = true, lang = UiLang.EN)
        val mixed = SecurityWatch.warning.value
        assertNotNull(mixed)
        assertEquals("This address looks unusual", mixed!!.title)
        assertTrue(mixed.detail.contains("different alphabets"))

        // Punycode homograph for apple.com
        SecurityWatch.checkAddress("https://xn--80ak6aa92e.com/", warnFake = true, lang = UiLang.AR)
        val lookalike = SecurityWatch.warning.value
        assertNotNull(lookalike)
        assertEquals("العنوان شكله مش طبيعي", lookalike!!.title)
        assertTrue(lookalike.detail.contains("apple.com"))
    }
}
