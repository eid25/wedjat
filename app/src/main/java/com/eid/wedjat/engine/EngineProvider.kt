package com.eid.wedjat.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.eid.wedjat.BuildConfig
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoPreferenceController
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings

/**
 * One GeckoRuntime for the whole process.
 *
 * Everything the privacy module can turn on at the engine level is set here, in two places:
 *
 *  - [ContentBlocking.Settings] for the things GeckoView models as first-class settings
 *    (cookie behaviour, ETP level, anti-tracking categories).
 *  - Gecko preferences through [GeckoPreferenceController] for the things it does not model:
 *    images, referrer, autoplay, popups, fingerprinting resistance, JavaScript.
 *
 * Both are re-applied whenever [PrivacySettings] changes, so a switch does not need a restart
 * unless the note in [applyPrefs] says otherwise.
 */
class EngineProvider(
    private val context: Context,
    private val forceDark: () -> Boolean = { false },
) {

    private val privacy: PrivacySettings = PrivacySettings.get(context)
    private val extras: ExtrasSettings = ExtrasSettings.get(context)

    val runtime: GeckoRuntime by lazy {
        val blocking = ContentBlocking.Settings.Builder()
            .enhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.STRICT)
            .antiTracking(ContentBlocking.AntiTracking.STRICT)
            .cookieBehavior(cookieBehavior())
            .strictSocialTrackingProtection(true)
            .cookiePurging(true)
            .queryParameterStrippingEnabled(true)
            .build()

        val settings = GeckoRuntimeSettings.Builder()
            .contentBlocking(blocking)
            .preferredColorScheme(
                if (forceDark()) GeckoRuntimeSettings.COLOR_SCHEME_DARK
                else GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM,
            )
            .consoleOutput(BuildConfig.DEBUG)
            .remoteDebuggingEnabled(BuildConfig.DEBUG)
            .build()

        NavigationPolicy.bind(context)
        GeckoRuntime.create(context, settings).also {
            // Gecko is still starting up at this point; preferences land a moment later.
            val handler = Handler(Looper.getMainLooper())
            handler.post { applyPrefs() }
            handler.postDelayed({ applyPrefs() }, 1_500)
            privacy.onChanged { handler.post { applyPrefs() } }
            extras.onChanged { handler.post { applyPrefs() } }
            watchNetwork(handler)
        }
    }

    /** The live cookie policy: isolated per site, or the plain first-party policy. */
    private fun cookieBehavior(): Int =
        if (privacy.cookieIsolation.value) {
            ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
        } else {
            ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY
        }

    /**
     * Push every privacy switch into Gecko.
     *
     * Prefs that Gecko only reads at startup (fingerprinting resistance is the one that
     * matters) take full effect on the next launch; everything else applies to the next load.
     */
    fun applyPrefs() {
        val blocking = runtime.settings.contentBlocking
        runCatching {
            blocking.setCookieBehavior(cookieBehavior())
            blocking.setEnhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.STRICT)
            blocking.setAntiTracking(
                if (privacy.blockAds.value) {
                    ContentBlocking.AntiTracking.STRICT
                } else {
                    ContentBlocking.AntiTracking.NONE
                },
            )
            blocking.setStrictSocialTrackingProtection(privacy.blockAds.value)
            blocking.setQueryParameterStrippingEnabled(privacy.blockAds.value)
        }.onFailure { Log.w(TAG, "content blocking settings: ${it.message}") }

        val prefs = buildGeckoPrefs(
            blockScripts = privacy.blockScripts.value,
            imagesBlocked = imagesBlocked(),
            blockReferrer = privacy.blockReferrer.value,
            blockAutoplay = privacy.blockAutoplay.value,
            blockPopups = privacy.blockPopups.value,
            resistFingerprinting = privacy.resistFingerprinting.value,
            blockAds = privacy.blockAds.value,
            extras = extras.current,
        )
        prefs.forEach { pref ->
            runCatching {
                when (pref) {
                    is GeckoPref.Bool -> GeckoPreferenceController.setGeckoPref(
                        pref.name,
                        pref.value,
                        GeckoPreferenceController.PREF_BRANCH_USER,
                    )
                    is GeckoPref.IntVal -> GeckoPreferenceController.setGeckoPref(
                        pref.name,
                        pref.value,
                        GeckoPreferenceController.PREF_BRANCH_USER,
                    )
                    is GeckoPref.Str -> GeckoPreferenceController.setGeckoPref(
                        pref.name,
                        pref.value,
                        GeckoPreferenceController.PREF_BRANCH_USER,
                    )
                }
            }.onFailure { Log.w(TAG, "pref ${pref.name}: ${it.message}") }
        }
        Log.i(TAG, "privacy prefs applied: images=${imagesBlocked()} js=${!privacy.blockScripts.value}")
    }

    /** Clears the network and image caches; the rest of the data is untouched. */
    fun clearCaches(onDone: (() -> Unit)? = null) {
        runCatching {
            runtime.storageController.clearData(
                org.mozilla.geckoview.StorageController.ClearFlags.ALL_CACHES,
            )
        }.onSuccess { onDone?.invoke() }
            .onFailure { Log.w(TAG, "clear caches: ${it.message}") }
    }

    private fun imagesBlocked(): Boolean =
        privacy.blockImages.value || (privacy.noImagesOnCellular.value && PrivacySettings.isCellularNow)

    /** "No images on mobile data" only means something if we know we are on mobile data. */
    private fun watchNetwork(handler: Handler) {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return
        PrivacySettings.isCellularNow = isMetered(manager)
        runCatching {
            manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    val metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                    if (metered != PrivacySettings.isCellularNow) {
                        PrivacySettings.isCellularNow = metered
                        handler.post { applyPrefs() }
                    }
                }

                override fun onLost(network: Network) {
                    PrivacySettings.isCellularNow = false
                    handler.post { applyPrefs() }
                }
            })
        }.onFailure { Log.w(TAG, "network callback: ${it.message}") }
    }

    private fun isMetered(manager: ConnectivityManager): Boolean {
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        return !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    internal sealed interface GeckoPref {
        val name: String
        data class Bool(override val name: String, val value: Boolean) : GeckoPref
        data class IntVal(override val name: String, val value: Int) : GeckoPref
        data class Str(override val name: String, val value: String) : GeckoPref
    }

    companion object {
        private const val TAG = "Wedjat"

        internal fun buildGeckoPrefs(
            blockScripts: Boolean,
            imagesBlocked: Boolean,
            blockReferrer: Boolean,
            blockAutoplay: Boolean,
            blockPopups: Boolean,
            resistFingerprinting: Boolean,
            blockAds: Boolean,
            extras: ExtrasSettings.Extras,
        ): List<GeckoPref> = buildList {
            add(GeckoPref.Bool("javascript.enabled", !blockScripts))
            add(GeckoPref.IntVal("permissions.default.image", if (imagesBlocked) 2 else 1))
            add(GeckoPref.IntVal("network.http.referer.XOriginPolicy", if (blockReferrer) 2 else 0))
            add(GeckoPref.IntVal("network.http.referer.XOriginTrimmingPolicy", if (blockReferrer) 2 else 0))
            add(GeckoPref.IntVal("media.autoplay.default", if (blockAutoplay) 5 else 0))
            add(GeckoPref.IntVal("media.autoplay.blocking_policy", if (blockAutoplay) 2 else 0))
            add(GeckoPref.Bool("dom.disable_open_during_load", blockPopups))
            add(GeckoPref.Bool("privacy.resistFingerprinting", resistFingerprinting))
            add(GeckoPref.Bool("privacy.fingerprintingProtection", resistFingerprinting))
            add(GeckoPref.Bool("privacy.trackingprotection.enabled", blockAds))
            // DNS over HTTPS: mode 2 is "TRR first, fall back to the system resolver".
            add(GeckoPref.IntVal("network.trr.mode", if (extras.dohEnabled) 2 else 0))
            add(GeckoPref.Str("network.trr.uri", ExtrasSettings.dohUri(extras.dohProvider)))
            // A disabled peer connection cannot leak the local address around a VPN.
            add(GeckoPref.Bool("media.peerconnection.enabled", !extras.blockWebRtc))
            // Data saver & link prefetching: suppress background speculative fetches when saving data.
            add(GeckoPref.Bool("network.prefetch-next", extras.prefetchLinks && !extras.dataSaver))
            add(GeckoPref.Bool("network.dns.disablePrefetch", extras.dataSaver || !extras.prefetchLinks))
            add(GeckoPref.IntVal("network.http.speculative-parallel-limit", if (extras.dataSaver) 0 else 6))
        }
    }
}
