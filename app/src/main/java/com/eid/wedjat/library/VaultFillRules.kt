package com.eid.wedjat.library

/**
 * Which fields a saved login may be typed into.
 *
 * GeckoView reports every field on the page, including fields that live inside a frame
 * served by another site. 0.6.1 filled by hint alone, so a page could carry a frame
 * from anywhere with a password box in it and receive the password the person picked.
 *
 * Each field is checked on its own against the site the login was saved for, with the
 * same one-way rule as everywhere else in the app: a login saved for `example.com`
 * fills on `login.example.com`, never on `evil.example.net`.
 *
 * Pure Kotlin, so the rule is covered by `VaultFillRulesTest`.
 */
object VaultFillRules {

    /** True when a field reporting [fieldHost] may receive a login saved for [entryHost]. */
    fun mayFill(fieldHost: String?, entryHost: String?): Boolean {
        val field = normalize(fieldHost) ?: return false
        val entry = normalize(entryHost) ?: return false
        return HostMatch.covers(field, entry)
    }

    /**
     * A host as the two sides of the comparison should read it: no scheme, no port,
     * no path, no `www.`. A field that reports nothing is treated as unknown and is
     * never filled.
     */
    fun normalize(value: String?): String? {
        val raw = value?.trim()?.lowercase().orEmpty()
        if (raw.isEmpty()) return null
        val afterScheme = raw.substringAfter("://", raw)
        val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        val host = authority.substringBefore(':').removePrefix("www.")
        return host.takeIf { it.isNotEmpty() }
    }
}
