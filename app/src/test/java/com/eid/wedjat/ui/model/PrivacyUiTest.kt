package com.eid.wedjat.ui.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyUiTest {

    @Test
    fun everyFlagStartsAtItsOwnDefault() {
        val ui = PrivacyUi()
        PrivacyFlag.entries.forEach { flag ->
            assertEquals("flag $flag", flag.default, ui.on(flag))
        }
        assertTrue(ui.on(PrivacyFlag.ADS))
        assertFalse(ui.on(PrivacyFlag.SCRIPTS))
    }

    @Test
    fun aFlagThatWasSetWinsOverTheDefault() {
        val ui = PrivacyUi(flags = mapOf(PrivacyFlag.ADS to false))
        assertFalse(ui.on(PrivacyFlag.ADS))
        assertFalse(ui.on(PrivacyFlag.SCRIPTS))
    }

    @Test
    fun anAllowedSiteCoversItsSubdomainsAndNothingElse() {
        val ui = PrivacyUi(allowList = listOf("example.com"))
        assertTrue(ui.isAllowed("example.com"))
        assertTrue(ui.isAllowed("login.example.com"))
        assertFalse(ui.isAllowed("evil-example.com"))
        assertFalse(ui.isAllowed("example.org"))
        assertFalse(ui.isAllowed(null))
    }

    @Test
    fun aPausedSiteIsMatchedTheSameWay() {
        val ui = PrivacyUi(paused = listOf("news.example.com"))
        assertTrue(ui.isPaused("news.example.com"))
        assertFalse(ui.isPaused("example.com"))
        assertFalse(ui.isPaused(null))
    }

    @Test
    fun megabytesAreShownToOneDecimal() {
        assertEquals("0.0", PrivacyUi.megabytes(0))
        assertEquals("1.0", PrivacyUi.megabytes(1_048_576))
        assertEquals("1.2", PrivacyUi.megabytes(1_234_567))
        assertEquals("12.0", PrivacyUi.megabytes(12_582_912))
    }

    @Test
    fun aSiteRowAddsItsOwnNumbers() {
        assertEquals(7, SiteRow(host = "example.com", ads = 5, trackers = 2, bytes = 100).total)
        assertEquals(0, SiteRow(host = "example.com", ads = 0, trackers = 0, bytes = 0).total)
    }

    @Test
    fun theScreenStartsWithNothingBlocked() {
        val ui = PrivacyUi()
        assertEquals(0, ui.todayAds)
        assertEquals(0, ui.todayTrackers)
        assertEquals(0L, ui.todayBytes)
        assertTrue(ui.perSite.isEmpty())
        assertTrue(ui.allowList.isEmpty())
        assertTrue(ui.paused.isEmpty())
    }
}
