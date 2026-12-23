package com.eid.wedjat.engine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Everything the second wave of features switches on, in one place.
 *
 * One store, one flow: the engine reads the few values it can act on, the skin
 * reads the look-and-feel ones, and the extras screen writes them. Kept apart
 * from [com.eid.wedjat.core.SettingsStore] and [PrivacySettings] so a backup can
 * carry all three without mixing their meanings.
 */
class ExtrasSettings private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    data class Extras(
        // ---- look and feel
        val accent: String = ACCENT_LAPIZ,
        val capsuleWidth: Int = 68,
        val capsuleRadius: Int = 34,
        val capsuleBottom: Int = 30,
        val oneHand: Boolean = false,
        val landscapeCompact: Boolean = true,
        val iconVariant: String = "eye",
        // ---- start screen
        val startScreen: Boolean = true,
        val shortcutCount: Int = 8,
        // ---- speed
        val powerSaving: Boolean = false,
        val freezeBackground: Boolean = false,
        val autoCacheClean: Boolean = false,
        val cacheCleanDays: Int = 3,
        val clearCacheOnExit: Boolean = false,
        val dohEnabled: Boolean = false,
        val dohProvider: String = DOH_CLOUDFLARE,
        val autoBlockHeavyScripts: Boolean = false,
        val prefetchLinks: Boolean = false,
        val dataSaver: Boolean = false,
        // ---- gestures and voice
        val edgeBack: Boolean = true,
        val pullRefresh: Boolean = true,
        val swipeTabs: Boolean = true,
        val shakeForAddress: Boolean = false,
        val voiceCommands: Boolean = true,
        val keyboardShortcuts: Boolean = true,
        val fullContextMenu: Boolean = true,
        // ---- security
        val biometricLock: Boolean = false,
        val lockOnBackground: Boolean = true,
        val blockWebRtc: Boolean = false,
        val warnFakeSites: Boolean = true,
        val warnWeakCert: Boolean = true,
        val clipboardGuard: Boolean = true,
        val privateOnLaunch: Boolean = false,
    )

    private val _state = MutableStateFlow(read())
    val state: StateFlow<Extras> = _state.asStateFlow()

    val current: Extras get() = _state.value

    private val listeners = CopyOnWriteArrayList<() -> Unit>()

    fun onChanged(listener: () -> Unit) {
        listeners += listener
    }

    private fun read(): Extras = Extras(
        accent = prefs.getString(K_ACCENT, ACCENT_LAPIZ) ?: ACCENT_LAPIZ,
        capsuleWidth = prefs.getInt(K_CAPSULE_W, 68),
        capsuleRadius = prefs.getInt(K_CAPSULE_R, 34),
        capsuleBottom = prefs.getInt(K_CAPSULE_B, 30),
        oneHand = prefs.getBoolean(K_ONE_HAND, false),
        landscapeCompact = prefs.getBoolean(K_LANDSCAPE, true),
        iconVariant = prefs.getString(K_ICON, "eye") ?: "eye",
        startScreen = prefs.getBoolean(K_START, true),
        shortcutCount = prefs.getInt(K_SHORTCUTS, 8),
        powerSaving = prefs.getBoolean(K_POWER, false),
        freezeBackground = prefs.getBoolean(K_FREEZE, false),
        autoCacheClean = prefs.getBoolean(K_CACHE_AUTO, false),
        cacheCleanDays = prefs.getInt(K_CACHE_DAYS, 3),
        clearCacheOnExit = prefs.getBoolean(K_CACHE_EXIT, false),
        dohEnabled = prefs.getBoolean(K_DOH, false),
        dohProvider = prefs.getString(K_DOH_PROVIDER, DOH_CLOUDFLARE) ?: DOH_CLOUDFLARE,
        autoBlockHeavyScripts = prefs.getBoolean(K_HEAVY, false),
        prefetchLinks = prefs.getBoolean(K_PREFETCH, false),
        dataSaver = prefs.getBoolean(K_DATA_SAVER, false),
        edgeBack = prefs.getBoolean(K_EDGE_BACK, true),
        pullRefresh = prefs.getBoolean(K_PULL, true),
        swipeTabs = prefs.getBoolean(K_SWIPE_TABS, true),
        shakeForAddress = prefs.getBoolean(K_SHAKE, false),
        voiceCommands = prefs.getBoolean(K_VOICE, true),
        keyboardShortcuts = prefs.getBoolean(K_KEYS, true),
        fullContextMenu = prefs.getBoolean(K_CONTEXT, true),
        biometricLock = prefs.getBoolean(K_BIOMETRIC, false),
        lockOnBackground = prefs.getBoolean(K_LOCK_BG, true),
        blockWebRtc = prefs.getBoolean(K_WEBRTC, false),
        warnFakeSites = prefs.getBoolean(K_FAKE, true),
        warnWeakCert = prefs.getBoolean(K_WEAK_CERT, true),
        clipboardGuard = prefs.getBoolean(K_CLIPBOARD, true),
        privateOnLaunch = prefs.getBoolean(K_PRIVATE_LAUNCH, false),
    )

    fun set(update: (Extras) -> Extras) {
        val next = update(_state.value)
        write(next)
        _state.value = next
        listeners.forEach { it() }
    }

    private fun write(value: Extras) {
        prefs.edit()
            .putString(K_ACCENT, value.accent)
            .putInt(K_CAPSULE_W, value.capsuleWidth)
            .putInt(K_CAPSULE_R, value.capsuleRadius)
            .putInt(K_CAPSULE_B, value.capsuleBottom)
            .putBoolean(K_ONE_HAND, value.oneHand)
            .putBoolean(K_LANDSCAPE, value.landscapeCompact)
            .putString(K_ICON, value.iconVariant)
            .putBoolean(K_START, value.startScreen)
            .putInt(K_SHORTCUTS, value.shortcutCount)
            .putBoolean(K_POWER, value.powerSaving)
            .putBoolean(K_FREEZE, value.freezeBackground)
            .putBoolean(K_CACHE_AUTO, value.autoCacheClean)
            .putInt(K_CACHE_DAYS, value.cacheCleanDays)
            .putBoolean(K_CACHE_EXIT, value.clearCacheOnExit)
            .putBoolean(K_DOH, value.dohEnabled)
            .putString(K_DOH_PROVIDER, value.dohProvider)
            .putBoolean(K_HEAVY, value.autoBlockHeavyScripts)
            .putBoolean(K_PREFETCH, value.prefetchLinks)
            .putBoolean(K_DATA_SAVER, value.dataSaver)
            .putBoolean(K_EDGE_BACK, value.edgeBack)
            .putBoolean(K_PULL, value.pullRefresh)
            .putBoolean(K_SWIPE_TABS, value.swipeTabs)
            .putBoolean(K_SHAKE, value.shakeForAddress)
            .putBoolean(K_VOICE, value.voiceCommands)
            .putBoolean(K_KEYS, value.keyboardShortcuts)
            .putBoolean(K_CONTEXT, value.fullContextMenu)
            .putBoolean(K_BIOMETRIC, value.biometricLock)
            .putBoolean(K_LOCK_BG, value.lockOnBackground)
            .putBoolean(K_WEBRTC, value.blockWebRtc)
            .putBoolean(K_FAKE, value.warnFakeSites)
            .putBoolean(K_WEAK_CERT, value.warnWeakCert)
            .putBoolean(K_CLIPBOARD, value.clipboardGuard)
            .putBoolean(K_PRIVATE_LAUNCH, value.privateOnLaunch)
            .apply()
    }

    /* ------------------------------ backup ------------------------------ */

    /**
     * Every setting the app keeps, as one JSON object: the browser settings, the
     * privacy switches and these extras. Blocking statistics, history and saved
     * pages are left out on purpose — a backup is settings, not browsing data.
     */
    fun exportJson(): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        EXPORTED_FILES.forEach { name ->
            val store = appContext.getSharedPreferences(name, Context.MODE_PRIVATE)
            val body = JSONObject()
            store.all.forEach { (key, value) ->
                when (value) {
                    is Boolean -> body.put(key, value)
                    is Int -> body.put(key, value)
                    is Long -> body.put(key, value)
                    is Float -> body.put(key, value.toDouble())
                    is String -> body.put(key, value)
                    is Set<*> -> body.put(key, JSONArray(value.toList()))
                    else -> Unit
                }
            }
            root.put(name, body)
        }
        return root.toString(2)
    }

    /** Returns how many keys were applied, or -1 when the text is not a backup. */
    fun importJson(text: String): Int {
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return -1
        if (!root.has("version")) return -1
        var applied = 0
        EXPORTED_FILES.forEach { name ->
            val body = root.optJSONObject(name) ?: return@forEach
            val store = appContext.getSharedPreferences(name, Context.MODE_PRIVATE)
            val editor = store.edit()
            body.keys().forEach { key ->
                when (val value = body.get(key)) {
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Double -> editor.putFloat(key, value.toFloat())
                    is String -> editor.putString(key, value)
                    is JSONArray -> {
                        val set = (0 until value.length()).mapNotNull { value.optString(it) }.toSet()
                        editor.putStringSet(key, set)
                    }
                    else -> return@forEach
                }
                applied++
            }
            editor.apply()
        }
        _state.value = read()
        listeners.forEach { it() }
        return applied
    }

    companion object {
        private const val PREFS = "wedjat_extras"

        const val ACCENT_LAPIZ = "lapiz"
        const val ACCENT_TURQUOISE = "turquoise"
        const val ACCENT_AMBER = "amber"
        const val ACCENT_ROSE = "rose"
        const val ACCENT_VIOLET = "violet"

        const val DOH_CLOUDFLARE = "cloudflare"
        const val DOH_GOOGLE = "google"
        const val DOH_QUAD9 = "quad9"

        private val EXPORTED_FILES = listOf(
            "wedjat_settings",
            "wedjat_privacy",
            "wedjat_extras",
            "wedjat_lang",
        )

        private const val K_ACCENT = "accent"
        private const val K_CAPSULE_W = "capsule_w"
        private const val K_CAPSULE_R = "capsule_r"
        private const val K_CAPSULE_B = "capsule_b"
        private const val K_ONE_HAND = "one_hand"
        private const val K_LANDSCAPE = "landscape_compact"
        private const val K_ICON = "icon_variant"
        private const val K_START = "start_screen"
        private const val K_SHORTCUTS = "shortcut_count"
        private const val K_POWER = "power_saving"
        private const val K_FREEZE = "freeze_background"
        private const val K_CACHE_AUTO = "cache_auto"
        private const val K_CACHE_DAYS = "cache_days"
        private const val K_CACHE_EXIT = "cache_exit"
        private const val K_DOH = "doh"
        private const val K_DOH_PROVIDER = "doh_provider"
        private const val K_HEAVY = "heavy_scripts"
        private const val K_PREFETCH = "prefetch"
        private const val K_DATA_SAVER = "data_saver"
        private const val K_EDGE_BACK = "edge_back"
        private const val K_PULL = "pull_refresh"
        private const val K_SWIPE_TABS = "swipe_tabs"
        private const val K_SHAKE = "shake_address"
        private const val K_VOICE = "voice_commands"
        private const val K_KEYS = "keyboard_shortcuts"
        private const val K_CONTEXT = "context_menu"
        private const val K_BIOMETRIC = "biometric_lock"
        private const val K_LOCK_BG = "lock_background"
        private const val K_WEBRTC = "block_webrtc"
        private const val K_FAKE = "warn_fake"
        private const val K_WEAK_CERT = "warn_weak_cert"
        private const val K_CLIPBOARD = "clipboard_guard"
        private const val K_PRIVATE_LAUNCH = "private_on_launch"

        @Volatile
        private var instance: ExtrasSettings? = null

        fun get(context: Context): ExtrasSettings =
            instance ?: synchronized(this) {
                instance ?: ExtrasSettings(context.applicationContext).also { instance = it }
            }

        /** The DoH endpoint for a provider key. */
        fun dohUri(provider: String): String = when (provider) {
            DOH_GOOGLE -> "https://dns.google/dns-query"
            DOH_QUAD9 -> "https://dns.quad9.net/dns-query"
            else -> "https://cloudflare-dns.com/dns-query"
        }
    }
}
