package com.eid.wedjat.engine

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension

/**
 * Reads uBlock Origin's per-tab badge through GeckoView's ActionDelegate.
 *
 * GeckoView has no API for uBO's internal counters; the badge is the extension's
 * own report of how many network requests it blocked in this tab. That is the
 * number we surface, and it counts blocked requests, not "ads".
 */
class AdBlockCounter(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val last = mutableMapOf<String, Int>()

    private val _perTab = MutableStateFlow<Map<String, Int>>(emptyMap())
    val perTab: StateFlow<Map<String, Int>> = _perTab.asStateFlow()

    private val _total = MutableStateFlow(prefs.getInt(KEY_TOTAL, 0))
    val total: StateFlow<Int> = _total.asStateFlow()

    fun attach(tabId: String, session: GeckoSession, ublock: WebExtension) {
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
    }

    fun onPageStart(tabId: String) {
        last[tabId] = 0
        _perTab.update { it + (tabId to 0) }
    }

    fun forget(tabId: String) {
        last.remove(tabId)
        _perTab.update { it - tabId }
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
            Log.d(TAG, "tab $tabId blocked +$delta (badge=$now, total=$newTotal)")
        }
    }

    companion object {
        private const val TAG = "Wedjat"
        private const val PREFS = "wedjat_blocked"
        private const val KEY_TOTAL = "total_blocked"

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
    }
}
