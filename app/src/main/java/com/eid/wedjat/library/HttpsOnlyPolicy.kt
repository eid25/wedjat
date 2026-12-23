package com.eid.wedjat.library

import java.net.URI

/**
 * Evaluates HTTP navigation under HTTPS-Only mode with explicit per-site exceptions.
 */
object HttpsOnlyPolicy {

    sealed class Action {
        data object Allow : Action()
        data class Upgrade(val httpsUrl: String, val host: String) : Action()
        data class WarnHttp(val httpUrl: String, val host: String) : Action()
    }

    private fun isLocalHost(host: String): Boolean =
        host == "localhost" || host == "127.0.0.1" || host == "::1" || host.endsWith(".local")

    fun normalizeHost(host: String): String = host.trim().lowercase().removePrefix("www.")

    fun evaluate(
        url: String,
        httpsOnlyEnabled: Boolean,
        httpExceptions: Set<String>,
        upgradeAlreadyAttempted: Boolean = false,
    ): Action {
        if (!httpsOnlyEnabled) return Action.Allow
        if (!url.startsWith("http://", ignoreCase = true)) return Action.Allow
        val uri = runCatching { URI(url) }.getOrNull() ?: return Action.Allow
        val rawHost = uri.host?.lowercase() ?: return Action.Allow
        if (isLocalHost(rawHost)) return Action.Allow
        val norm = normalizeHost(rawHost)
        if (httpExceptions.any { normalizeHost(it) == norm }) return Action.Allow
        return if (upgradeAlreadyAttempted) {
            Action.WarnHttp(url, norm)
        } else {
            val upgraded = "https://" + url.substring("http://".length)
            Action.Upgrade(upgraded, norm)
        }
    }
}
