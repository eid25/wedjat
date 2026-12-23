package com.eid.wedjat.library

/**
 * The URL rules the library needs: what counts as a page, what its host is, and
 * whether a line typed in the address field is an address or a search.
 *
 * No Android imports, so the same code runs in the app and in unit tests.
 */
object UrlTools {

    /** Only real pages are recorded. about:, data:, blob: and extension pages are not visits. */
    private val RECORDABLE = listOf("http://", "https://")

    /**
     * The URL as it is stored, or null when it is not a page a person visited.
     * The fragment is dropped: scrolling to an anchor is not a second visit.
     */
    fun normalize(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase()
        if (RECORDABLE.none { lower.startsWith(it) }) return null
        val withoutFragment = trimmed.substringBefore('#')
        return if (withoutFragment.length <= "https://".length) null else withoutFragment
    }

    /** The host, lowercase, without scheme, port, user info or a leading www. */
    fun host(url: String): String {
        var rest = url.trim()
        val scheme = rest.indexOf("://")
        if (scheme >= 0) rest = rest.substring(scheme + 3)
        rest = rest.substringBefore('/').substringBefore('?').substringBefore('#')
        val at = rest.lastIndexOf('@')
        if (at >= 0) rest = rest.substring(at + 1)
        val colon = rest.indexOf(':')
        if (colon >= 0) rest = rest.substring(0, colon)
        rest = rest.lowercase()
        return if (rest.startsWith("www.")) rest.removePrefix("www.") else rest
    }

    /**
     * The address field's heuristic: something with a scheme, or a bare host with a
     * dot, is an address; anything with a space, or without a dot, is a search.
     */
    fun looksLikeUrl(input: String): Boolean {
        val trimmed = input.trim()
        if (trimmed.contains("://")) return true
        if (trimmed.startsWith("about:")) return true
        if (trimmed.contains(" ")) return false
        return trimmed.contains(".") && !trimmed.startsWith(".") && trimmed.length > 3
    }

    /** What to load when a person picks this text: the address itself, or https:// in front of it. */
    fun toUrl(input: String): String {
        val trimmed = input.trim()
        return if (trimmed.contains("://") || trimmed.startsWith("about:")) trimmed else "https://$trimmed"
    }
}
