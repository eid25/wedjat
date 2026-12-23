package com.eid.wedjat.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EnginePrefsTest {

    @Test
    fun dohUriIsTypedAsStringAndMatchesProvider() {
        val extras = ExtrasSettings.Extras(
            dohEnabled = true,
            dohProvider = ExtrasSettings.DOH_QUAD9,
            blockWebRtc = true,
            dataSaver = true,
            prefetchLinks = true,
        )
        val prefs = EngineProvider.buildGeckoPrefs(
            blockScripts = false,
            imagesBlocked = false,
            blockReferrer = true,
            blockAutoplay = true,
            blockPopups = true,
            resistFingerprinting = false,
            blockAds = true,
            extras = extras,
        )
        val byName = prefs.associateBy { it.name }

        assertEquals(
            EngineProvider.GeckoPref.IntVal("network.trr.mode", 2),
            byName["network.trr.mode"],
        )
        assertEquals(
            EngineProvider.GeckoPref.Str("network.trr.uri", "https://dns.quad9.net/dns-query"),
            byName["network.trr.uri"],
        )
        assertEquals(
            EngineProvider.GeckoPref.Bool("media.peerconnection.enabled", false),
            byName["media.peerconnection.enabled"],
        )
        // Data saver disables speculative fetches instead of writing a boolean to network.http.accept.default.
        assertTrue("network.http.accept.default" !in byName)
        assertEquals(
            EngineProvider.GeckoPref.Bool("network.prefetch-next", false),
            byName["network.prefetch-next"],
        )
        assertEquals(
            EngineProvider.GeckoPref.Bool("network.dns.disablePrefetch", true),
            byName["network.dns.disablePrefetch"],
        )
        assertEquals(
            EngineProvider.GeckoPref.IntVal("network.http.speculative-parallel-limit", 0),
            byName["network.http.speculative-parallel-limit"],
        )
    }
}
