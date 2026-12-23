package com.eid.wedjat.library

/**
 * The visible side of the per-site cookie containers (feature 19).
 *
 * Batch one made the isolation real: every registrable site gets its own GeckoView
 * context id, so two sites never share a jar. What was missing is that the user could
 * not see which jar a page is in, or empty one without emptying all of them. The badge
 * is the jar's name and colour in the address capsule; the same rule gives the host to
 * clear when the user asks for it.
 */
data class ContainerBadge(
    /** The registrable site the jar belongs to, e.g. `bbc.co.uk`. */
    val key: String,
    /** What the capsule prints: the same site, without a scheme. */
    val label: String,
    /** Stable colour slot, so a site keeps its colour between visits. */
    val colorIndex: Int,
)

object ContainerBadges {

    /** How many colour slots the skin has. */
    const val COLORS = 6

    /**
     * The badge for [url], or null when containers are off or the page cannot own one
     * (about:blank, a bare host, a data: page).
     */
    fun forUrl(url: String?, containersEnabled: Boolean): ContainerBadge? {
        if (!containersEnabled) return null
        val key = SiteContainers.siteKey(UrlTools.host(url.orEmpty())) ?: return null
        return forKey(key)
    }

    fun forKey(key: String?): ContainerBadge? {
        if (key.isNullOrBlank()) return null
        val clean = key.trim().lowercase()
        if (clean.isEmpty()) return null
        return ContainerBadge(key = clean, label = clean, colorIndex = colorIndex(clean))
    }

    /** The same key always lands in the same colour slot. */
    fun colorIndex(key: String): Int {
        var sum = 0
        key.forEach { sum = (sum * 31 + it.code) % 1_000_003 }
        return ((sum % COLORS) + COLORS) % COLORS
    }

    /**
     * The host whose jar the user is about to empty, or null when there is nothing to
     * empty. Only the registrable site is touched: emptying `news.bbc.co.uk` must not
     * sign the user out of a different site on the same host suffix.
     */
    fun hostToClear(url: String?, containersEnabled: Boolean): String? {
        val badge = forUrl(url, containersEnabled) ?: return null
        return badge.key
    }
}
