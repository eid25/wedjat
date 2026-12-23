package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TyposquatTest {

    @Test
    fun `zeroes standing in for letters are caught`() {
        val found = Typosquat.check("faceb00k.com")
        assertEquals("facebook.com", found?.looksLike)
        assertEquals(Lookalike.Kind.HOMOGLYPH, found?.kind)
    }

    @Test
    fun `a hyphen through the brand is caught`() {
        val found = Typosquat.check("pay-pal.com")
        assertEquals("paypal.com", found?.looksLike)
        assertEquals(Lookalike.Kind.HYPHENATED, found?.kind)
    }

    @Test
    fun `one added or swapped letter is caught`() {
        assertEquals(Lookalike.Kind.ONE_EDIT, Typosquat.check("gooogle.com")?.kind)
        assertEquals(Lookalike.Kind.ONE_EDIT, Typosquat.check("gogole.com")?.kind)
    }

    @Test
    fun `the same name under a typo tld is caught`() {
        val found = Typosquat.check("google.cm")
        assertEquals("google.com", found?.looksLike)
        assertEquals(Lookalike.Kind.WRONG_TLD, found?.kind)
    }

    @Test
    fun `the real site, its subdomains and ordinary sites stay quiet`() {
        assertNull(Typosquat.check("google.com"))
        assertNull(Typosquat.check("mail.google.com"))
        assertNull(Typosquat.check("www.facebook.com"))
        assertNull(Typosquat.check("example.com"))
        assertNull(Typosquat.check("vodafone.co.uk"))
        assertNull(Typosquat.check("192.168.1.1"))
        assertNull(Typosquat.check("localhost"))
        assertNull(Typosquat.check(null))
    }

    @Test
    fun cyrillicLookalikeLettersAreCaught() {
        // "gооgle.com" with two Cyrillic o's: it looks like google.com and is not.
        val found = Typosquat.check("g\u043E\u043Egle.com")
        assertNotNull(found)
        assertEquals("google.com", found!!.looksLike)
    }

    @Test
    fun aGreekLookalikeIsCaughtToo() {
        val found = Typosquat.check("\u03B1mazon.com")
        assertNotNull(found)
        assertEquals("amazon.com", found!!.looksLike)
    }

    @Test
    fun aPunycodeLookalikeIsDecodedBeforeTheCheck() {
        // xn--80ak6aa92e.com is "аpple.com" with a Cyrillic a.
        val found = Typosquat.check("xn--80ak6aa92e.com")
        assertNotNull(found)
        assertEquals("apple.com", found!!.looksLike)
    }

    @Test
    fun aRealPunycodeSiteIsNotAWarning() {
        // münchen.de has no watched lookalike; decoding it must not invent one.
        assertNull(Typosquat.check("xn--mnchen-3ya.de"))
    }
}
