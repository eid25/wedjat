package com.eid.wedjat.engine

import com.eid.wedjat.library.HostMatch
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

/** One site's share of the blocking work, for the per-site list and the weekly report. */
data class SiteStat(
    val host: String,
    val ads: Int = 0,
    val trackers: Int = 0,
    val bytesSaved: Long = 0,
    val lastSeen: Long = 0,
)

/** What the last seven days add up to. */
data class WeeklyReport(
    val days: Int,
    val ads: Int,
    val trackers: Int,
    val bytesSaved: Long,
    val topSites: List<SiteStat>,
    val generatedAt: Long,
)

/**
 * Every privacy decision the browser makes lives here: the switches, the allow list,
 * the temporary "this site is broken" pause, and the per-site numbers.
 *
 * One instance per process ([get]); the engine and the counter both read it, so a switch
 * flipped in the UI reaches Gecko without anybody having to hand a reference around.
 */
class PrivacySettings private constructor(context: Context) {

    private val prefs =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---------------------------------------------------------------- switches

    private val _blockAds = MutableStateFlow(prefs.getBoolean(K_ADS, true))
    /** uBlock itself is switched by [com.eid.wedjat.core.SettingsStore.blocking]; this is the
     *  engine-level ad/tracker list, so the two can be reported apart. */
    val blockAds: StateFlow<Boolean> = _blockAds.asStateFlow()

    private val _blockScripts = MutableStateFlow(prefs.getBoolean(K_SCRIPTS, false))
    /** No JavaScript anywhere except on allow-listed sites. */
    val blockScripts: StateFlow<Boolean> = _blockScripts.asStateFlow()

    private val _blockImages = MutableStateFlow(prefs.getBoolean(K_IMAGES, false))
    /** No images at all: the data-saving switch. */
    val blockImages: StateFlow<Boolean> = _blockImages.asStateFlow()

    private val _blockPopups = MutableStateFlow(prefs.getBoolean(K_POPUPS, true))
    val blockPopups: StateFlow<Boolean> = _blockPopups.asStateFlow()

    private val _blockAutoplay = MutableStateFlow(prefs.getBoolean(K_AUTOPLAY, true))
    val blockAutoplay: StateFlow<Boolean> = _blockAutoplay.asStateFlow()

    private val _blockReferrer = MutableStateFlow(prefs.getBoolean(K_REFERRER, true))
    val blockReferrer: StateFlow<Boolean> = _blockReferrer.asStateFlow()

    private val _resistFingerprinting = MutableStateFlow(prefs.getBoolean(K_FINGERPRINT, false))
    val resistFingerprinting: StateFlow<Boolean> = _resistFingerprinting.asStateFlow()

    private val _cookieIsolation = MutableStateFlow(prefs.getBoolean(K_COOKIE_ISOLATION, true))
    val cookieIsolation: StateFlow<Boolean> = _cookieIsolation.asStateFlow()

    // One source for "clear cookies on close": the settings screen writes it here,
    // and the tab manager reads the same pref. Two switches with two defaults was
    // a promise the code did not keep.
    private val closePrefs =
        context.applicationContext.getSharedPreferences("wedjat_settings", Context.MODE_PRIVATE)
    private val _clearCookiesOnClose =
        MutableStateFlow(closePrefs.getBoolean("clear_on_close", false))
    val clearCookiesOnClose: StateFlow<Boolean> = _clearCookiesOnClose.asStateFlow()

    private val _denySiteNotifications = MutableStateFlow(prefs.getBoolean(K_DENY_NOTIF, true))
    val denySiteNotifications: StateFlow<Boolean> = _denySiteNotifications.asStateFlow()

    private val _noImagesOnCellular = MutableStateFlow(prefs.getBoolean(K_NO_IMAGES_CELLULAR, false))
    /** "No images on mobile data": only bites while the phone is on a metered network. */
    val noImagesOnCellular: StateFlow<Boolean> = _noImagesOnCellular.asStateFlow()

    // ------------------------------------------------------------ allow list

    private val _allowList = MutableStateFlow(
        prefs.getStringSet(K_ALLOW, emptySet())?.toSet() ?: emptySet(),
    )
    /** Hosts where all blocking is off on purpose. */
    val allowList: StateFlow<Set<String>> = _allowList.asStateFlow()

    // ------------------------------------------------------- temporary pause

    private val _paused = MutableStateFlow(readPaused())
    /** Hosts paused after the user said "this site is broken", with the moment the pause ends. */
    val paused: StateFlow<Map<String, Long>> = _paused.asStateFlow()

    // ------------------------------------------------------------- per site

    private val _perSite = MutableStateFlow(readSites())
    val perSite: StateFlow<Map<String, SiteStat>> = _perSite.asStateFlow()

    private val _today = MutableStateFlow(Today())
    /** The running numbers for today, shown above the weekly report. */
    val today: StateFlow<Today> = _today.asStateFlow()

    // --------------------------------------------------------- engine bridge

    private val listeners = CopyOnWriteArrayList<() -> Unit>()

    /** The engine subscribes here so a switch reaches Gecko prefs without a restart. */
    fun onChanged(listener: () -> Unit) {
        listeners.add(listener)
    }

    private fun changed() {
        listeners.forEach { runCatching { it() } }
    }

    // ------------------------------------------------------------- mutators

    fun setBlockAds(value: Boolean) = put(K_ADS, value, _blockAds, value)
    fun setBlockScripts(value: Boolean) = put(K_SCRIPTS, value, _blockScripts, value)
    fun setBlockImages(value: Boolean) = put(K_IMAGES, value, _blockImages, value)
    fun setBlockPopups(value: Boolean) = put(K_POPUPS, value, _blockPopups, value)
    fun setBlockAutoplay(value: Boolean) = put(K_AUTOPLAY, value, _blockAutoplay, value)
    fun setBlockReferrer(value: Boolean) = put(K_REFERRER, value, _blockReferrer, value)
    fun setResistFingerprinting(value: Boolean) =
        put(K_FINGERPRINT, value, _resistFingerprinting, value)

    fun setCookieIsolation(value: Boolean) = put(K_COOKIE_ISOLATION, value, _cookieIsolation, value)
    fun setClearCookiesOnClose(value: Boolean) {
        closePrefs.edit().putBoolean("clear_on_close", value).apply()
        _clearCookiesOnClose.value = value
    }

    fun setDenySiteNotifications(value: Boolean) =
        put(K_DENY_NOTIF, value, _denySiteNotifications, value)

    fun setNoImagesOnCellular(value: Boolean) =
        put(K_NO_IMAGES_CELLULAR, value, _noImagesOnCellular, value)

    private fun put(key: String, value: Boolean, flow: MutableStateFlow<Boolean>, stored: Boolean) {
        prefs.edit().putBoolean(key, stored).apply()
        flow.value = stored
        changed()
    }

    fun allow(host: String) {
        val clean = normalizeHost(host) ?: return
        val next = _allowList.value + clean
        prefs.edit().putStringSet(K_ALLOW, next).apply()
        _allowList.value = next
        resume(clean)
        changed()
    }

    fun disallow(host: String) {
        val clean = normalizeHost(host) ?: return
        val next = _allowList.value - clean
        prefs.edit().putStringSet(K_ALLOW, next).apply()
        _allowList.value = next
        changed()
    }

    /** "The site is broken": drop every protection for [host] for a while. */
    fun pause(host: String, minutes: Int = DEFAULT_PAUSE_MINUTES) {
        val clean = normalizeHost(host) ?: return
        val until = System.currentTimeMillis() + minutes * 60_000L
        val next = _paused.value + (clean to until)
        writePaused(next)
        _paused.value = next
        changed()
    }

    fun resume(host: String) {
        val clean = normalizeHost(host) ?: return
        val next = _paused.value - clean
        writePaused(next)
        _paused.value = next
        changed()
    }

    // --------------------------------------------------------------- queries

    fun isAllowed(host: String?): Boolean {
        val clean = normalizeHost(host) ?: return false
        return _allowList.value.any { matches(clean, it) }
    }

    fun isPaused(host: String?): Boolean {
        val clean = normalizeHost(host) ?: return false
        val now = System.currentTimeMillis()
        return _paused.value.any { (rule, until) -> until > now && matches(clean, rule) }
    }

    /** True when this host should get no blocking at all right now. */
    fun isRelaxed(host: String?): Boolean = isAllowed(host) || isPaused(host)

    fun imagesBlocked(now: Boolean = isCellularNow): Boolean =
        _blockImages.value || (_noImagesOnCellular.value && now)

    // --------------------------------------------------------------- numbers

    /** Called by the counter for every blocked request it can attribute to a page. */
    fun record(host: String, ads: Int, trackers: Int, bytes: Long) {
        val clean = normalizeHost(host) ?: return
        if (ads <= 0 && trackers <= 0) return
        val sites = _perSite.value.toMutableMap()
        val old = sites[clean] ?: SiteStat(clean)
        sites[clean] = old.copy(
            ads = old.ads + ads,
            trackers = old.trackers + trackers,
            bytesSaved = old.bytesSaved + bytes,
            lastSeen = System.currentTimeMillis(),
        )
        // Keep the map bounded: the report only ever shows the top handful.
        val trimmed = if (sites.size > MAX_SITES) {
            sites.entries.sortedByDescending { it.value.lastSeen }
                .take(MAX_SITES)
                .associate { it.key to it.value }
        } else {
            sites
        }
        writeSites(trimmed)
        _perSite.value = trimmed
        bumpDay(ads, trackers, bytes)
    }

    fun weeklyReport(): WeeklyReport {
        val days = readDays()
        val week = days.entries
            .filter { it.key >= dayKey(daysAgo(6)) }
            .map { it.value }
        val top = _perSite.value.values.sortedByDescending { it.ads + it.trackers }.take(5)
        return WeeklyReport(
            days = week.size,
            ads = week.sumOf { it.ads },
            trackers = week.sumOf { it.trackers },
            bytesSaved = week.sumOf { it.bytes },
            topSites = top,
            generatedAt = System.currentTimeMillis(),
        )
    }

    fun resetNumbers() {
        prefs.edit().remove(K_SITES).remove(K_DAYS).apply()
        _perSite.value = emptyMap()
        _today.value = Today()
    }

    private fun bumpDay(ads: Int, trackers: Int, bytes: Long) {
        val days = readDays().toMutableMap()
        val key = dayKey(Date())
        val old = days[key] ?: Day()
        days[key] = Day(old.ads + ads, old.trackers + trackers, old.bytes + bytes)
        // Two weeks is enough for a weekly report and keeps the file small.
        val kept = days.entries.sortedBy { it.key }.takeLast(14).associate { it.key to it.value }
        writeDays(kept)
        _today.value = Today(
            ads = kept[key]?.ads ?: 0,
            trackers = kept[key]?.trackers ?: 0,
            bytes = kept[key]?.bytes ?: 0,
        )
    }

    // ------------------------------------------------------------ persistence

    private fun readSites(): Map<String, SiteStat> = runCatching {
        val raw = prefs.getString(K_SITES, null) ?: return emptyMap()
        val json = JSONObject(raw)
        json.keys().asSequence().associateWith { key ->
            val o = json.getJSONObject(key)
            SiteStat(
                host = key,
                ads = o.optInt("ads"),
                trackers = o.optInt("trackers"),
                bytesSaved = o.optLong("bytes"),
                lastSeen = o.optLong("seen"),
            )
        }
    }.getOrDefault(emptyMap())

    private fun writeSites(sites: Map<String, SiteStat>) {
        val json = JSONObject()
        sites.forEach { (host, stat) ->
            json.put(
                host,
                JSONObject()
                    .put("ads", stat.ads)
                    .put("trackers", stat.trackers)
                    .put("bytes", stat.bytesSaved)
                    .put("seen", stat.lastSeen),
            )
        }
        prefs.edit().putString(K_SITES, json.toString()).apply()
    }

    private fun readPaused(): Map<String, Long> = runCatching {
        val raw = prefs.getString(K_PAUSED, null) ?: return emptyMap()
        val json = JSONObject(raw)
        val now = System.currentTimeMillis()
        json.keys().asSequence()
            .mapNotNull { key -> json.optLong(key).takeIf { it > now }?.let { key to it } }
            .toMap()
    }.getOrDefault(emptyMap())

    private fun writePaused(map: Map<String, Long>) {
        val json = JSONObject()
        map.forEach { (host, until) -> json.put(host, until) }
        prefs.edit().putString(K_PAUSED, json.toString()).apply()
    }

    private fun readDays(): Map<String, Day> = runCatching {
        val raw = prefs.getString(K_DAYS, null) ?: return emptyMap()
        val json = JSONObject(raw)
        json.keys().asSequence().associateWith { key ->
            val o = json.getJSONObject(key)
            Day(o.optInt("ads"), o.optInt("trackers"), o.optLong("bytes"))
        }
    }.getOrDefault(emptyMap())

    private fun writeDays(days: Map<String, Day>) {
        val json = JSONObject()
        days.forEach { (key, day) ->
            json.put(
                key,
                JSONObject()
                    .put("ads", day.ads)
                    .put("trackers", day.trackers)
                    .put("bytes", day.bytes),
            )
        }
        prefs.edit().putString(K_DAYS, json.toString()).apply()
    }

    data class Day(val ads: Int = 0, val trackers: Int = 0, val bytes: Long = 0)

    data class Today(val ads: Int = 0, val trackers: Int = 0, val bytes: Long = 0)

    companion object {
        private const val PREFS = "wedjat_privacy"

        private const val K_ADS = "block_ads"
        private const val K_SCRIPTS = "block_scripts"
        private const val K_IMAGES = "block_images"
        private const val K_POPUPS = "block_popups"
        private const val K_AUTOPLAY = "block_autoplay"
        private const val K_REFERRER = "block_referrer"
        private const val K_FINGERPRINT = "resist_fingerprinting"
        private const val K_COOKIE_ISOLATION = "cookie_isolation"
        private const val K_CLEAR_ON_CLOSE = "clear_cookies_on_close"
        private const val K_DENY_NOTIF = "deny_site_notifications"
        private const val K_NO_IMAGES_CELLULAR = "no_images_on_cellular"
        private const val K_ALLOW = "allow_list"
        private const val K_PAUSED = "paused_sites"
        private const val K_SITES = "site_stats"
        private const val K_DAYS = "daily_stats"

        private const val MAX_SITES = 200
        const val DEFAULT_PAUSE_MINUTES = 30

        /** Filled in by the counter when the phone reports a metered connection. */
        @Volatile
        var isCellularNow: Boolean = false

        @Volatile
        private var instance: PrivacySettings? = null

        fun get(context: Context): PrivacySettings =
            instance ?: synchronized(this) {
                instance ?: PrivacySettings(context.applicationContext).also { instance = it }
            }

        fun dayKey(date: Date): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

        fun daysAgo(n: Int): Date = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -n)
        }.time

        /** "https://www.bbc.com/x" -> "bbc.com"; keeps a bare host as it is. */
        fun normalizeHost(value: String?): String? {
            val raw = value?.trim().orEmpty()
            if (raw.isEmpty()) return null
            val host = if (raw.contains("://")) {
                runCatching { Uri.parse(raw).host }.getOrNull()
            } else {
                raw
            } ?: return null
            val clean = host.lowercase(Locale.US).removePrefix("www.")
            return clean.takeIf { it.isNotEmpty() }
        }

        /** "a.b.example.com" matches a rule of "example.com". */
        fun matches(host: String, rule: String): Boolean = HostMatch.covers(host, rule)
    }
}
