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

        val prefs = buildList {
            add(Triple("javascript.enabled", !privacy.blockScripts.value, true))
            add(Triple("permissions.default.image", if (imagesBlocked()) 2 else 1, false))
            add(Triple("network.http.referer.XOriginPolicy", if (privacy.blockReferrer.value) 2 else 0, false))
            add(Triple("network.http.referer.XOriginTrimmingPolicy", if (privacy.blockReferrer.value) 2 else 0, false))
            add(Triple("media.autoplay.default", if (privacy.blockAutoplay.value) 5 else 0, false))
            add(Triple("media.autoplay.blocking_policy", if (privacy.blockAutoplay.value) 2 else 0, false))
            add(Triple("dom.disable_open_during_load", privacy.blockPopups.value, true))
            add(Triple("privacy.resistFingerprinting", privacy.resistFingerprinting.value, true))
            add(Triple("privacy.fingerprintingProtection", privacy.resistFingerprinting.value, true))
            add(Triple("privacy.trackingprotection.enabled", privacy.blockAds.value, true))
            // DNS over HTTPS: mode 2 is "TRR first, fall back to the system resolver".
            add(Triple("network.trr.mode", if (extras.current.dohEnabled) 2 else 0, false))
            add(Triple("network.trr.uri", ExtrasSettings.dohUri(extras.current.dohProvider), false))
            // A disabled peer connection cannot leak the local address around a VPN.
            add(Triple("media.peerconnection.enabled", !extras.current.blockWebRtc, true))
            // Data saver: ask sites for the lighter variant of what they have.
            add(Triple("network.http.accept.default", extras.current.dataSaver, true))
        }
        prefs.forEach { (name, value, isBoolean) ->
            runCatching {
                if (isBoolean) {
                    GeckoPreferenceController.setGeckoPref(
                        name,
                        value as Boolean,
                        GeckoPreferenceController.PREF_BRANCH_USER,
                    )
                } else {
                    GeckoPreferenceController.setGeckoPref(
                        name,
                        value as Int,
                        GeckoPreferenceController.PREF_BRANCH_USER,
                    )
                }
            }.onFailure { Log.w(TAG, "pref $name: ${it.message}") }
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

    companion object {
        private const val TAG = "Wedjat"
    }
}
