package com.eid.wedjat.library

import java.net.URI

/**
 * Strips common tracking query parameters when sharing a clean URL, and extracts
 * safe preview metadata (domain / scheme) for QR and clipboard confirmation UIs.
 */
object UrlCleaner {

    private val exactTrackingParams = setOf(
        "fbclid", "gclid", "dclid", "gbraid", "wbraid", "yclid", "msclkid",
        "igshid", "igsh", "si", "mc_cid", "mc_eid", "mkt_tok", "vero_id",
        "vero_conv", "_hsenc", "_hsmi", "hsctatracking", "ref_src", "ref_url",
        "spm", "scm", "s_kwcid", "oly_anon_id", "oly_enc_id", "rb_clickid",
        "twclid", "ttclid", "epik", "pp", "feature", "ab_channel",
    )

    private val trackingPrefixes = listOf(
        "utm_", "mtm_", "pk_", "hsa_", "icid", "ga_",
    )

    fun isTrackingParam(name: String): Boolean {
        val lower = name.lowercase()
        if (lower in exactTrackingParams) return true
        return trackingPrefixes.any { lower.startsWith(it) }
    }

    /**
     * Returns a URL with known tracking query parameters removed while keeping
     * all functional parameters and any `#fragment` intact.
     */
    fun clean(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return trimmed
        val hashIndex = trimmed.indexOf('#')
        val withoutFragment = if (hashIndex >= 0) trimmed.substring(0, hashIndex) else trimmed
        val fragment = if (hashIndex >= 0) trimmed.substring(hashIndex) else ""

        val queryIndex = withoutFragment.indexOf('?')
        if (queryIndex < 0) return trimmed

        val base = withoutFragment.substring(0, queryIndex)
        val query = withoutFragment.substring(queryIndex + 1)
        if (query.isEmpty()) return base + fragment

        val kept = query.split('&').filter { pair ->
            if (pair.isEmpty()) return@filter false
            val eq = pair.indexOf('=')
            val key = if (eq >= 0) pair.substring(0, eq) else pair
            !isTrackingParam(key)
        }
        return if (kept.isEmpty()) {
            base + fragment
        } else {
            "$base?${kept.joinToString("&")}$fragment"
        }
    }

    /**
     * Extracts a clean `http://` or `https://` URL from clipboard or QR text, or null
     * if the text does not contain a web URL.
     */
    fun extractWebUrl(text: String?): String? {
        val t = text?.trim().orEmpty()
        if (t.isEmpty() || t.length > 2048) return null
        val candidate = t.split(Regex("\\s+")).firstOrNull {
            it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
        } ?: return null
        val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (host.isBlank()) return null
        return candidate
    }

    /** Returns the normalized lowercase domain (host) of an HTTP(S) URL, or null. */
    fun domainOf(url: String?): String? {
        val u = url?.trim().orEmpty()
        if (u.isEmpty()) return null
        val uri = runCatching { URI(u) }.getOrNull() ?: return null
        return uri.host?.lowercase()?.removePrefix("www.")?.takeIf { it.isNotBlank() }
    }
}
