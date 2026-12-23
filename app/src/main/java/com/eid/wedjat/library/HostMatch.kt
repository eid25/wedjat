package com.eid.wedjat.library

/**
 * Host matching for saved logins and privacy rules.
 *
 * The match runs one way only: the rule the user saved covers itself and the sites
 * under it. A password saved for `example.com` fills on `login.example.com`; a
 * password saved for `login.example.com` stays on that one host.
 */
object HostMatch {

    /** Normalizes a URL or bare host to a lowercase hostname without `www.`, or null if blank. */
    fun normalize(input: String?): String? {
        if (input.isNullOrBlank()) return null
        val host = UrlTools.host(input).trimEnd('.')
        return host.takeIf { it.isNotEmpty() }
    }

    fun covers(host: String, rule: String): Boolean =
        host == rule || host.endsWith(".$rule")
}
