package com.eid.wedjat.library

/**
 * One cookie jar per site.
 *
 * GeckoView keeps cookies, storage and logins per `contextId`. Wedjat gives every
 * ordinary tab the same id, so whatever a tracker writes on one site is in the same
 * jar as the next site's session. With containers on, each registrable site gets its
 * own id: two tabs on the same site still share a login, and two different sites
 * never share a jar.
 *
 * The id is derived from the host, so it survives a restart and does not need to be
 * stored anywhere. No Android imports: the rules run as JVM unit tests.
 */
object SiteContainers {

    /** The id every ordinary tab uses when containers are off. */
    const val SHARED = "wedjat-shared"

    private const val PREFIX = "site:"

    /**
     * Public suffixes where the registrable part is three labels. A short list, not
     * the full public-suffix file: it only has to be right for the suffixes people
     * actually browse, and a miss only widens the container, never narrows it.
     */
    private val MULTI_PART = setOf(
        "co.uk", "org.uk", "ac.uk", "gov.uk", "me.uk", "net.uk", "sch.uk",
        "com.eg", "net.eg", "org.eg", "edu.eg", "gov.eg", "info.eg",
        "com.sa", "com.ae", "com.qa", "com.kw", "com.bh", "com.om", "com.jo", "com.lb",
        "com.au", "net.au", "org.au", "co.nz", "co.za", "co.in", "co.jp", "co.kr",
        "com.br", "com.mx", "com.tr", "com.cn", "com.hk", "com.sg", "com.my",
        "com.pk", "com.ng", "co.il", "com.ar", "com.co", "com.ua", "com.pl",
    )

    /**
     * The registrable part of a host: `news.bbc.co.uk` -> `bbc.co.uk`,
     * `m.facebook.com` -> `facebook.com`. Null when the host cannot own a container
     * (empty, a bare word such as `localhost`, or a single label).
     */
    fun siteKey(host: String?): String? {
        if (host.isNullOrBlank()) return null
        val clean = host.trim().lowercase()
            .substringBefore('/')
            .substringBefore(':')
            .trimEnd('.')
        if (clean.isEmpty()) return null
        if (clean.contains(' ') || !clean.contains('.')) return null
        val labels = clean.split('.').filter { it.isNotEmpty() }
        if (labels.size < 2) return null
        if (labels.all { it.all { c -> c.isDigit() } }) return clean
        val lastTwo = labels.takeLast(2).joinToString(".")
        return if (labels.size >= 3 && lastTwo in MULTI_PART) {
            labels.takeLast(3).joinToString(".")
        } else {
            lastTwo
        }
    }

    /**
     * The `contextId` a session for [host] should use. Containers off, or a host that
     * cannot own one, both fall back to the shared jar.
     */
    fun containerFor(host: String?, enabled: Boolean, shared: String = SHARED): String {
        if (!enabled) return shared
        val key = siteKey(host) ?: return shared
        return PREFIX + key
    }
}
