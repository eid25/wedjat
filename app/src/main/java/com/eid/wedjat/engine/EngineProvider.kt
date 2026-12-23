package com.eid.wedjat.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.eid.wedjat.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoPreferenceController
import org.mozilla.geckoview.GeckoResult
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

    /** Preferences Gecko refused to take, so a switch that does nothing can be seen. */
    private val _prefProblems = MutableStateFlow<List<String>>(emptyList())
    val prefProblems: StateFlow<List<String>> = _prefProblems.asStateFlow()

    /** Told once per apply when a preference did not land. */
    var onPrefProblem: ((List<String>) -> Unit)? = null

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

        val input = GeckoPrefs.Input(
            blockScripts = privacy.blockScripts.value,
            blockImages = privacy.blockImages.value,
            imagesOnlyOnWifi = privacy.noImagesOnCellular.value,
            dataSaver = extras.current.dataSaver,
            onCellular = PrivacySettings.isCellularNow,
            blockReferrer = privacy.blockReferrer.value,
            blockAutoplay = privacy.blockAutoplay.value,
            blockPopups = privacy.blockPopups.value,
            resistFingerprinting = privacy.resistFingerprinting.value,
            blockAds = privacy.blockAds.value,
            dohEnabled = extras.current.dohEnabled,
            dohProvider = extras.current.dohProvider,
            blockWebRtc = extras.current.blockWebRtc,
        )
        val failed = java.util.Collections.synchronizedList(mutableListOf<String>())
        GeckoPrefs.build(input).forEach { pref -> apply(pref, failed) }
        Log.i(TAG, "privacy prefs applied: images=${GeckoPrefs.imagesBlocked(input)} js=${!input.blockScripts}")
    }

    /**
     * Gecko takes a preference asynchronously and answers with a [GeckoResult], so a
     * refusal arrives after the call and an exception never reaches the caller. Both
     * are caught here: a switch that cannot be applied is reported instead of looking
     * switched on.
     */
    private fun apply(pref: GeckoPref, failed: MutableList<String>) {
        val branch = GeckoPreferenceController.PREF_BRANCH_USER
        val result = runCatching {
            when (pref) {
                is GeckoPref.Flag -> GeckoPreferenceController.setGeckoPref(pref.name, pref.on, branch)
                is GeckoPref.Number -> GeckoPreferenceController.setGeckoPref(pref.name, pref.value, branch)
                is GeckoPref.Text -> GeckoPreferenceController.setGeckoPref(pref.name, pref.value, branch)
            }
        }.getOrElse {
            Log.w(TAG, "pref ${pref.name}: ${it.message}")
            fail(pref.name, failed)
            return
        }
        result.accept(
            { _ -> },
            { error ->
                Log.w(TAG, "pref ${pref.name}: ${error?.message}")
                fail(pref.name, failed)
            },
        )
    }

    private fun fail(name: String, failed: MutableList<String>) {
        if (failed.contains(name)) return
        failed.add(name)
        _prefProblems.value = failed.toList()
        onPrefProblem?.invoke(failed.toList())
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
