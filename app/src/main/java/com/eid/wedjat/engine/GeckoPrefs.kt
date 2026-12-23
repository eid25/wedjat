package com.eid.wedjat.engine

/**
 * One Gecko preference with the type Gecko expects for it.
 *
 * 0.6.1 pushed every preference as a Boolean or an Int, so the two string
 * preferences (the DoH endpoint, and the old data-saver line) were cast to Int and
 * failed inside a `runCatching` that only logged. Both settings looked switched on
 * and did nothing.
 */
sealed interface GeckoPref {
    val name: String

    data class Flag(override val name: String, val on: Boolean) : GeckoPref

    data class Number(override val name: String, val value: Int) : GeckoPref

    data class Text(override val name: String, val value: String) : GeckoPref
}

/**
 * The preferences the app pushes into Gecko, built from the switches the person set.
 *
 * Kept free of Android and GeckoView imports so the mapping - and the type of every
 * preference - is covered by `GeckoPrefsTest` instead of only being discovered on a
 * phone.
 */
object GeckoPrefs {

    data class Input(
        val blockScripts: Boolean = false,
        val blockImages: Boolean = false,
        val imagesOnlyOnWifi: Boolean = false,
        val dataSaver: Boolean = false,
        val onCellular: Boolean = false,
        val blockReferrer: Boolean = false,
        val blockAutoplay: Boolean = false,
        val blockPopups: Boolean = false,
        val resistFingerprinting: Boolean = false,
        val blockAds: Boolean = false,
        val dohEnabled: Boolean = false,
        val dohProvider: String = ExtrasSettings.DOH_CLOUDFLARE,
        val blockWebRtc: Boolean = false,
    )

    /** Images are dropped for a blocked switch, on mobile data, or when saving data. */
    fun imagesBlocked(input: Input): Boolean =
        input.blockImages || (input.onCellular && (input.imagesOnlyOnWifi || input.dataSaver))

    fun build(input: Input): List<GeckoPref> = buildList {
        add(GeckoPref.Flag("javascript.enabled", !input.blockScripts))
        add(GeckoPref.Number("permissions.default.image", if (imagesBlocked(input)) 2 else 1))
        add(GeckoPref.Number("network.http.referer.XOriginPolicy", if (input.blockReferrer) 2 else 0))
        add(GeckoPref.Number("network.http.referer.XOriginTrimmingPolicy", if (input.blockReferrer) 2 else 0))
        add(GeckoPref.Number("media.autoplay.default", if (input.blockAutoplay) 5 else 0))
        add(GeckoPref.Number("media.autoplay.blocking_policy", if (input.blockAutoplay) 2 else 0))
        add(GeckoPref.Flag("dom.disable_open_during_load", input.blockPopups))
        add(GeckoPref.Flag("privacy.resistFingerprinting", input.resistFingerprinting))
        add(GeckoPref.Flag("privacy.fingerprintingProtection", input.resistFingerprinting))
        add(GeckoPref.Flag("privacy.trackingprotection.enabled", input.blockAds))
        // DNS over HTTPS: mode 2 is "TRR first, fall back to the system resolver".
        add(GeckoPref.Number("network.trr.mode", if (input.dohEnabled) 2 else 0))
        add(GeckoPref.Text("network.trr.uri", dohUri(input.dohProvider)))
        // A disabled peer connection cannot leak the local address around a VPN.
        add(GeckoPref.Flag("media.peerconnection.enabled", !input.blockWebRtc))
        // Data saver: no speculative connections, and no images while on mobile data.
        add(GeckoPref.Flag("network.prefetch-next", !input.dataSaver))
        add(GeckoPref.Flag("network.dns.disablePrefetch", input.dataSaver))
        add(GeckoPref.Number("network.http.speculative-parallel-limit", if (input.dataSaver) 0 else 6))
    }

    /** The DoH endpoint for a provider key. */
    fun dohUri(provider: String): String = when (provider) {
        ExtrasSettings.DOH_GOOGLE -> "https://dns.google/dns-query"
        ExtrasSettings.DOH_QUAD9 -> "https://dns.quad9.net/dns-query"
        else -> "https://cloudflare-dns.com/dns-query"
    }
}
