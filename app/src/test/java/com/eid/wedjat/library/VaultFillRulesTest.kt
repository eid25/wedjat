package com.eid.wedjat.library

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A password goes only into fields that belong to the site it was saved for. */
class VaultFillRulesTest {

    @Test
    fun aFieldOnTheSavedSiteIsFilled() {
        assertTrue(VaultFillRules.mayFill("example.com", "example.com"))
        assertTrue(VaultFillRules.mayFill("login.example.com", "example.com"))
        assertTrue(VaultFillRules.mayFill("www.example.com", "example.com"))
    }

    @Test
    fun aFieldInsideAnotherSitesFrameIsNotFilled() {
        // The phishing case: the page is example.com, the password box is a frame
        // from somewhere else.
        assertFalse(VaultFillRules.mayFill("evil.example.net", "example.com"))
        assertFalse(VaultFillRules.mayFill("example.com.evil.net", "example.com"))
        assertFalse(VaultFillRules.mayFill("evil.com", "example.com"))
    }

    @Test
    fun aLoginSavedForASubdomainStaysOnThatSubdomain() {
        assertFalse(VaultFillRules.mayFill("example.com", "login.example.com"))
        assertFalse(VaultFillRules.mayFill("mail.example.com", "login.example.com"))
    }

    @Test
    fun aFieldWithNoHostIsNeverFilled() {
        assertFalse(VaultFillRules.mayFill(null, "example.com"))
        assertFalse(VaultFillRules.mayFill("", "example.com"))
        assertFalse(VaultFillRules.mayFill("   ", "example.com"))
    }

    @Test
    fun anEntryWithNoHostFillsNothing() {
        assertFalse(VaultFillRules.mayFill("example.com", null))
        assertFalse(VaultFillRules.mayFill("example.com", ""))
    }

    @Test
    fun schemePortAndPathAreNotPartOfTheHost() {
        assertTrue(VaultFillRules.mayFill("https://example.com:8443/login", "example.com"))
        assertTrue(VaultFillRules.mayFill("http://www.example.com/path?q=1", "example.com"))
    }
}
