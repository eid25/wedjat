package com.eid.wedjat.library

/** A host that looks like a site people trust but is not it. */
data class Lookalike(val host: String, val looksLike: String, val kind: Kind) {
    enum class Kind { HOMOGLYPH, HYPHENATED, ONE_EDIT, WRONG_TLD }
}

/**
 * Typosquatting and lookalike domains: `faceb00k.com`, `pay-pal.com`, `gooogle.com`,
 * `google.cm`.
 *
 * The check compares a host with a list of domains people type every day. It only
 * fires when the host is one small step away from a watched domain, so ordinary
 * sites stay quiet. No Android imports: the rules run as JVM unit tests.
 */
object Typosquat {

    /** Domains whose lookalikes are worth stopping before the page loads. */
    val watched: List<String> = listOf(
        "google.com", "gmail.com", "youtube.com", "facebook.com", "instagram.com",
        "whatsapp.com", "telegram.org", "twitter.com", "x.com", "tiktok.com",
        "linkedin.com", "microsoft.com", "outlook.com", "office.com", "apple.com",
        "icloud.com", "amazon.com", "netflix.com", "paypal.com", "binance.com",
        "coinbase.com", "github.com", "yahoo.com", "steamcommunity.com",
        "dropbox.com", "adobe.com", "samsung.com", "vodafone.com.eg",
        "nbe.com.eg", "banquemisr.com", "instapay.com.eg", "fawry.com",
    )

    /** TLDs that exist mainly because someone typed the one next to the right one. */
    private val typoTlds = setOf("cm", "om", "co", "ne", "rg", "con", "comm", "cm.eg")

    /** Characters people use to stand in for a letter, and the letter they stand for. */
    private val homoglyphs: Map<Char, Char> = buildMap {
        put('0', 'o'); put('1', 'l'); put('3', 'e'); put('4', 'a'); put('5', 's')
        put('6', 'b'); put('7', 't'); put('8', 'b'); put('9', 'g'); put('$', 's')
        // Cyrillic letters that render like Latin ones. `gооgle.com` with two
        // Cyrillic o's is the whole trick: it looks right and is another domain.
        put('а', 'a'); put('е', 'e'); put('о', 'o'); put('р', 'p'); put('с', 'c')
        put('у', 'y'); put('х', 'x'); put('і', 'i'); put('ј', 'j'); put('ѕ', 's')
        put('ԁ', 'd'); put('ӏ', 'l'); put('һ', 'h'); put('ԛ', 'q'); put('ԝ', 'w')
        put('п', 'n'); put('ѵ', 'v')
        // Greek letters with the same shape.
        put('α', 'a'); put('ε', 'e'); put('ι', 'i'); put('κ', 'k'); put('ν', 'v')
        put('ο', 'o'); put('ρ', 'p'); put('τ', 't'); put('υ', 'u'); put('χ', 'x')
        put('γ', 'y')
        // Latin letters outside ASCII.
        put('ı', 'i'); put('ȷ', 'j'); put('ɑ', 'a'); put('ɡ', 'g'); put('ℓ', 'l')
    }

    private val digraphs = listOf("rn" to "m", "vv" to "w", "ii" to "n", "cl" to "d")

    /**
     * The lookalike [host] most resembles, or null when it is the real thing, a
     * subdomain of it, or simply not close to anything watched.
     */
    fun check(host: String?, watchedDomains: List<String> = watched): Lookalike? {
        val clean = cleanHost(host) ?: return null
        val candidates = watchedDomains.map { it.lowercase() }.toSet()
        if (clean in candidates) return null
        if (candidates.any { clean.endsWith(".$it") }) return null

        val (label, tld) = split(clean) ?: return null
        var best: Lookalike? = null

        for (domain in candidates) {
            val (watchedLabel, watchedTld) = split(domain) ?: continue
            if (watchedLabel.isEmpty()) continue

            val found = when {
                fold(label) == watchedLabel && label != watchedLabel ->
                    Lookalike(clean, domain, Lookalike.Kind.HOMOGLYPH)

                label.replace("-", "") == watchedLabel && label != watchedLabel ->
                    Lookalike(clean, domain, Lookalike.Kind.HYPHENATED)

                label == watchedLabel && tld in typoTlds ->
                    Lookalike(clean, domain, Lookalike.Kind.WRONG_TLD)

                watchedLabel.length >= 5 && oneEditApart(label, watchedLabel) ->
                    Lookalike(clean, domain, Lookalike.Kind.ONE_EDIT)

                else -> null
            }
            if (found != null && rank(found.kind) < rank(best?.kind)) best = found
        }
        return best
    }

    /**
     * Punycode (RFC 3492) for one label. A label that is not `xn--` comes back as
     * it is; anything undecodable also comes back as it is, never as a guess.
     */
    internal fun decodeLabel(label: String): String {
        if (!label.startsWith("xn--")) return label
        val input = label.removePrefix("xn--")
        if (input.isEmpty()) return label
        val output = StringBuilder()
        val dash = input.lastIndexOf('-')
        if (dash > 0) output.append(input.substring(0, dash))
        var n = 128
        var i = 0
        var bias = 72
        var pos = if (dash > 0) dash + 1 else 0
        fun digitOf(c: Char): Int = when (c) {
            in '0'..'9' -> c - '0' + 26
            in 'a'..'z' -> c - 'a'
            in 'A'..'Z' -> c - 'A'
            else -> -1
        }
        fun adapt(delta0: Int, points: Int, first: Boolean): Int {
            var delta = if (first) delta0 / 700 else delta0 / 2
            delta += delta / points
            var k = 0
            while (delta > 455) {
                delta /= 35
                k += 36
            }
            return k + (36 * delta) / (delta + 38)
        }
        while (pos < input.length) {
            val oldi = i
            var w = 1
            var k = 36
            while (true) {
                if (pos >= input.length) return label
                val d = digitOf(input[pos])
                pos++
                if (d < 0) return label
                i += d * w
                // RFC 3492: the threshold is the clamped distance from the bias,
                // not the position counter itself.
                val t = (k - bias).coerceIn(1, 26)
                if (d < t) break
                w *= (36 - t)
                k += 36
            }
            bias = adapt(i - oldi, output.length + 1, oldi == 0)
            n += i / (output.length + 1)
            i %= output.length + 1
            output.insert(i, n.toChar())
            i++
        }
        return output.toString()
    }

    private fun rank(kind: Lookalike.Kind?): Int = when (kind) {
        Lookalike.Kind.HOMOGLYPH -> 0
        Lookalike.Kind.HYPHENATED -> 1
        Lookalike.Kind.WRONG_TLD -> 2
        Lookalike.Kind.ONE_EDIT -> 3
        null -> 9
    }

    private fun cleanHost(host: String?): String? {
        if (host.isNullOrBlank()) return null
        var clean = host.trim().lowercase().substringBefore('/').substringBefore(':').trimEnd('.')
        if (clean.startsWith("www.")) clean = clean.removePrefix("www.")
        if (clean.isEmpty() || !clean.contains('.') || clean.contains(' ')) return null
        val labels = clean.split('.').filter { it.isNotEmpty() }
        if (labels.size < 2) return null
        if (labels.all { label -> label.all { it.isDigit() } }) return null
        // `xn--80ak6aa92e.com` is `аpple.com` in Cyrillic: decode before comparing,
        // or every punycode lookalike walks past the warning.
        return labels.joinToString(".") { decodeLabel(it) }
    }

    /** The label the brand lives in, and the public suffix under it. */
    private fun split(domain: String): Pair<String, String>? {
        val labels = domain.split('.').filter { it.isNotEmpty() }
        if (labels.size < 2) return null
        val suffixLength = if (labels.size >= 3 && labels.takeLast(2).joinToString(".") in multiPart) 2 else 1
        val label = labels[labels.size - 1 - suffixLength]
        val tld = labels.takeLast(suffixLength).joinToString(".")
        return label to tld
    }

    private val multiPart = setOf("co.uk", "com.eg", "com.au", "co.in", "com.br", "com.tr", "com.sa", "com.ae")

    /** Letters with their lookalike characters folded back: `f4ceb00k` -> `facebook`. */
    private fun fold(label: String): String {
        val sb = StringBuilder()
        for (ch in label) sb.append(homoglyphs[ch] ?: ch)
        var folded = sb.toString()
        for ((from, to) in digraphs) folded = folded.replace(from, to)
        return folded
    }

    /** True when one insert, delete, substitute or swap turns [a] into [b]. */
    private fun oneEditApart(a: String, b: String): Boolean {
        if (a == b) return false
        val diff = kotlin.math.abs(a.length - b.length)
        if (diff > 1) return false
        if (diff == 0) {
            var mismatches = 0
            for (i in a.indices) if (a[i] != b[i]) mismatches++
            if (mismatches == 1) return true
            // A swapped pair reads as two mismatches, and is the classic typo.
            for (i in 0 until a.length - 1) {
                if (a[i] == b[i + 1] && a[i + 1] == b[i]) return true
            }
            return false
        }
        val (longer, shorter) = if (a.length > b.length) a to b else b to a
        var i = 0
        var j = 0
        var skipped = false
        while (i < longer.length && j < shorter.length) {
            if (longer[i] == shorter[j]) {
                i++; j++
            } else {
                if (skipped) return false
                skipped = true
                i++
            }
        }
        return true
    }
}
