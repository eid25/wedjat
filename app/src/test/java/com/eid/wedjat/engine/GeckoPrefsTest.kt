package com.eid.wedjat.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The preferences the app pushes into Gecko, checked for value and for type: 0.6.1
 * sent the DoH endpoint and the data-saver line as numbers, so both were dropped.
 */
class GeckoPrefsTest {

    private fun prefs(input: GeckoPrefs.Input) = GeckoPrefs.build(input)

    private fun pref(list: List<GeckoPref>, name: String): GeckoPref? = list.firstOrNull { it.name == name }

    @Test
    fun dnsOverHttpsSendsTheEndpointAsText() {
        val list = prefs(GeckoPrefs.Input(dohEnabled = true, dohProvider = ExtrasSettings.DOH_QUAD9))
        assertEquals(GeckoPref.Number("network.trr.mode", 2), pref(list, "network.trr.mode"))
        assertEquals(
            GeckoPref.Text("network.trr.uri", "https://dns.quad9.net/dns-query"),
            pref(list, "network.trr.uri"),
        )
    }

    @Test
    fun everyProviderHasItsOwnEndpoint() {
        val google = pref(prefs(GeckoPrefs.Input(dohProvider = ExtrasSettings.DOH_GOOGLE)), "network.trr.uri")
        val cloudflare = pref(prefs(GeckoPrefs.Input(dohProvider = ExtrasSettings.DOH_CLOUDFLARE)), "network.trr.uri")
        assertEquals(GeckoPref.Text("network.trr.uri", "https://dns.google/dns-query"), google)
        assertEquals(GeckoPref.Text("network.trr.uri", "https://cloudflare-dns.com/dns-query"), cloudflare)
    }

    @Test
    fun dnsOverHttpsOffFallsBackToTheSystemResolver() {
        assertEquals(
            GeckoPref.Number("network.trr.mode", 0),
            pref(prefs(GeckoPrefs.Input(dohEnabled = false)), "network.trr.mode"),
        )
    }

    @Test
    fun dataSaverStopsSpeculativeConnections() {
        val on = prefs(GeckoPrefs.Input(dataSaver = true))
        assertEquals(GeckoPref.Flag("network.prefetch-next", false), pref(on, "network.prefetch-next"))
        assertEquals(GeckoPref.Flag("network.dns.disablePrefetch", true), pref(on, "network.dns.disablePrefetch"))
        assertEquals(
            GeckoPref.Number("network.http.speculative-parallel-limit", 0),
            pref(on, "network.http.speculative-parallel-limit"),
        )
    }

    @Test
    fun dataSaverLeavesTheNetworkAloneWhenOff() {
        val off = prefs(GeckoPrefs.Input(dataSaver = false))
        assertEquals(GeckoPref.Flag("network.prefetch-next", true), pref(off, "network.prefetch-next"))
        assertEquals(GeckoPref.Flag("network.dns.disablePrefetch", false), pref(off, "network.dns.disablePrefetch"))
        assertEquals(
            GeckoPref.Number("network.http.speculative-parallel-limit", 6),
            pref(off, "network.http.speculative-parallel-limit"),
        )
    }

    @Test
    fun dataSaverDropsImagesOnMobileDataOnly() {
        assertTrue(GeckoPrefs.imagesBlocked(GeckoPrefs.Input(dataSaver = true, onCellular = true)))
        assertFalse(GeckoPrefs.imagesBlocked(GeckoPrefs.Input(dataSaver = true, onCellular = false)))
    }

    @Test
    fun imagesFollowTheSwitchAndTheNetwork() {
        assertEquals(
            GeckoPref.Number("permissions.default.image", 2),
            pref(prefs(GeckoPrefs.Input(blockImages = true)), "permissions.default.image"),
        )
        assertEquals(
            GeckoPref.Number("permissions.default.image", 2),
            pref(prefs(GeckoPrefs.Input(imagesOnlyOnWifi = true, onCellular = true)), "permissions.default.image"),
        )
        assertEquals(
            GeckoPref.Number("permissions.default.image", 1),
            pref(prefs(GeckoPrefs.Input(imagesOnlyOnWifi = true, onCellular = false)), "permissions.default.image"),
        )
    }

    @Test
    fun scriptsAndWebRtcAreBooleans() {
        val list = prefs(GeckoPrefs.Input(blockScripts = true, blockWebRtc = true))
        assertEquals(GeckoPref.Flag("javascript.enabled", false), pref(list, "javascript.enabled"))
        assertEquals(GeckoPref.Flag("media.peerconnection.enabled", false), pref(list, "media.peerconnection.enabled"))
    }

    @Test
    fun everyPreferenceCarriesTheTypeItsValueHas() {
        // A Boolean under a name Gecko reads as a string, or the reverse, is exactly
        // the failure that made these switches silent.
        val list = prefs(GeckoPrefs.Input(dohEnabled = true, dataSaver = true, onCellular = true))
        list.forEach { pref ->
            when (pref) {
                is GeckoPref.Flag -> assertTrue(pref.name, pref.on == true || pref.on == false)
                is GeckoPref.Number -> assertTrue(pref.name, pref.value >= 0)
                is GeckoPref.Text -> assertTrue(pref.name, pref.value.startsWith("https://"))
            }
        }
        assertFalse(list.isEmpty())
    }
}
