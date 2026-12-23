package com.eid.wedjat.engine

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension
import java.util.Locale
import java.util.concurrent.CopyOnWriteArraySet

/**
 * The numbers behind the capsule and the weekly report.
 *
 * Two honest sources feed it:
 *
 *  - uBlock Origin's own badge, through GeckoView's ActionDelegate. It is the extension's report
 *    of how many requests it blocked in this tab, and it is what the tab counter shows.
 *  - GeckoView's [ContentBlocking.Delegate], which fires per blocked resource with its URI and
 *    category. That is what lets the counter say *which site* paid, and it is the only source
 *    that carries the blocked URL, so byte savings are estimated from it.
 *
 * Neither source reports response sizes, so "megabytes saved" is an estimate built from the
 * resource type of each blocked URL plus a flat average for the blocks uBlock only counts.
 */
class AdBlockCounter(context: Context) {

    private val appContext = context.applicationContext
    private val privacy = PrivacySettings.get(appContext)
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val handler = Handler(Looper.getMainLooper())

    private val last = mutableMapOf<String, Int>()
    private val hosts = mutableMapOf<String, String?>()
    private val sessions = mutableMapOf<String, GeckoSession>()
    private val wrapped = java.util.concurrent.ConcurrentHashMap<String, GeckoSession>()
    private val pending = mutableMapOf<String, Pending>()
    private var flushScheduled = false

    private val _perTab = MutableStateFlow<Map<String, Int>>(emptyMap())
    val perTab: StateFlow<Map<String, Int>> = _perTab.asStateFlow()

    private val _total = MutableStateFlow(prefs.getInt(KEY_TOTAL, 0))
    val total: StateFlow<Int> = _total.asStateFlow()

    /** Per-site numbers, live, for the report screen. */
    val perSite: StateFlow<Map<String, SiteStat>> = privacy.perSite

    fun weeklyReport(): WeeklyReport = privacy.weeklyReport()

    /**
     * Wires a tab's session into the counter: uBlock's badge for the tab number, Gecko's content
     * blocking events for the per-site numbers, and a thin wrapper around the progress delegate
     * so we learn the page's host (the tab manager owns the real delegate and keeps receiving
     * every callback).
     */
    fun attach(tabId: String, session: GeckoSession, ublock: WebExtension) {
        sessions[tabId] = session
        session.webExtensionController.setActionDelegate(
            ublock,
            object : WebExtension.ActionDelegate {
                override fun onBrowserAction(
                    extension: WebExtension,
                    session: GeckoSession?,
                    action: WebExtension.Action,
                ) {
                    update(tabId, parseBadge(action.badgeText))
                }
            },
        )
        if (wrapped[tabId] !== session) {
            wrapped[tabId] = session
            wrapProgress(tabId, session)
            session.contentBlockingDelegate = object : ContentBlocking.Delegate {
                override fun onContentBlocked(session: GeckoSession, event: ContentBlocking.BlockEvent) {
                    onEngineBlock(tabId, event)
                }

                override fun onContentLoaded(session: GeckoSession, event: ContentBlocking.BlockEvent) = Unit
            }
        }
    }

    fun onPageStart(tabId: String) {
        last[tabId] = 0
        _perTab.update { it + (tabId to 0) }
    }

    fun forget(tabId: String) {
        flush()
        last.remove(tabId)
        hosts.remove(tabId)
        sessions.remove(tabId)
        wrapped.remove(tabId)
        _perTab.update { it - tabId }
    }

    /** The site the tab is on, as the counter sees it. */
    fun hostOf(tabId: String): String? = hosts[tabId]

    // ------------------------------------------------------------- page hooks

    private fun wrapProgress(tabId: String, session: GeckoSession) {
        val original = session.progressDelegate
        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                onHostChanged(tabId, session, url)
                original?.onPageStart(session, url)
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                original?.onPageStop(session, success)
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                original?.onProgressChange(session, progress)
            }
        }
    }

    /**
     * Applies the per-site decisions the engine cannot express as a global setting:
     * allow-listed sites and "this site is broken" pauses get tracking protection and script
     * blocking turned off for their tab. The first page load on such a site is reloaded once so
     * the change is actually in effect, then the setting matches and the reload stops.
     */
    private fun onHostChanged(tabId: String, session: GeckoSession, url: String) {
        val host = PrivacySettings.normalizeHost(url)
        hosts[tabId] = host
        if (host == null) return
        val relaxed = privacy.isRelaxed(host)
        val settings = session.settings
        val wantTracking = !relaxed
        var needsReload = false
        if (settings.useTrackingProtection != wantTracking) {
            settings.useTrackingProtection = wantTracking
            needsReload = true
        }
        if (privacy.blockScripts.value) {
            val wantJs = relaxed
            if (settings.allowJavascript != wantJs) {
                settings.allowJavascript = wantJs
                needsReload = true
            }
        }
        if (needsReload) {
            Log.i(TAG, "site policy for $host relaxed=$relaxed, reloading once")
            runCatching { session.reload() }
        }
    }

    // --------------------------------------------------------------- numbers

    private fun onEngineBlock(tabId: String, event: ContentBlocking.BlockEvent) {
        val host = hosts[tabId] ?: return
        if (privacy.isRelaxed(host)) return
        val bytes = estimateBytes(event.uri)
        add(host, ads = 0, trackers = 1, bytes = bytes)
    }

    private fun update(tabId: String, now: Int) {
        val prev = last[tabId] ?: 0
        // Badge resets to 0 on navigation; only count growth.
        val delta = if (now >= prev) now - prev else now
        last[tabId] = now
        _perTab.update { it + (tabId to now) }
        if (delta > 0) {
            val newTotal = prefs.getInt(KEY_TOTAL, 0) + delta
            prefs.edit().putInt(KEY_TOTAL, newTotal).apply()
            _total.value = newTotal
            val host = hosts[tabId]
            if (host != null && !privacy.isRelaxed(host)) {
                add(host, ads = delta, trackers = 0, bytes = delta * AVG_AD_BYTES)
            }
            Log.d(TAG, "tab $tabId blocked +$delta (badge=$now, total=$newTotal)")
        }
    }

    private fun add(host: String, ads: Int, trackers: Int, bytes: Long) {
        val clean = PrivacySettings.normalizeHost(host) ?: return
        val current = pending[clean] ?: Pending()
        pending[clean] = Pending(
            ads = current.ads + ads,
            trackers = current.trackers + trackers,
            bytes = current.bytes + bytes,
        )
        if (!flushScheduled) {
            flushScheduled = true
            handler.postDelayed({ flush() }, FLUSH_MS)
        }
    }

    /** Batches writes so a heavy page does not write the stats file on every request. */
    private fun flush() {
        flushScheduled = false
        if (pending.isEmpty()) return
        val batch = pending.toMap()
        pending.clear()
        batch.forEach { (host, stat) ->
            privacy.record(host, stat.ads, stat.trackers, stat.bytes)
        }
    }

    companion object {
        private const val TAG = "Wedjat"
        private const val PREFS = "wedjat_blocked"
        private const val KEY_TOTAL = "total_blocked"
        private const val FLUSH_MS = 2_000L

        /** Flat estimate for a block we only know the count of, never the size. */
        private const val AVG_AD_BYTES = 45_000L

        private data class Pending(val ads: Int = 0, val trackers: Int = 0, val bytes: Long = 0)

        /** uBO abbreviates large badges: "12", "1.2k", "3k". */
        fun parseBadge(text: String?): Int {
            if (text.isNullOrBlank()) return 0
            val trimmed = text.trim()
            val multiplier = when (trimmed.last().lowercaseChar()) {
                'k' -> 1_000
                'm' -> 1_000_000
                else -> 1
            }
            val number = trimmed.trimEnd('k', 'K', 'm', 'M').toFloatOrNull() ?: return 0
            return (number * multiplier).toInt()
        }

        /**
         * Rough size of a blocked resource, from its URL alone. GeckoView does not hand us the
         * response body size for a request it never made, so this is a labelled estimate.
         */
        fun estimateBytes(uri: String?): Long {
            val path = uri?.substringBefore('?')?.lowercase(Locale.US) ?: return AVG_AD_BYTES
            return when {
                path.endsWith(".mp4") || path.endsWith(".m4s") || path.endsWith(".webm") ||
                    path.endsWith(".ts") -> 400_000L
                path.endsWith(".woff2") || path.endsWith(".woff") || path.endsWith(".ttf") -> 25_000L
                path.endsWith(".js") || path.endsWith(".mjs") -> 45_000L
                path.endsWith(".css") -> 12_000L
                path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".jpeg") ||
                    path.endsWith(".gif") || path.endsWith(".webp") ||
                    path.endsWith(".avif") -> 35_000L
                path.endsWith(".html") || path.endsWith(".json") -> 20_000L
                else -> AVG_AD_BYTES
            }
        }
    }
}
