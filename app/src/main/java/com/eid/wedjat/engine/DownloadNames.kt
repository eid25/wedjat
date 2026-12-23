package com.eid.wedjat.engine

import java.net.URLDecoder
import java.util.Locale

/**
 * What a download is called and where it lands.
 *
 * Servers name files in three different ways (a Content-Disposition header, the last
 * piece of the URL, or not at all), any of them can be Arabic, encoded, or full of
 * characters Android's file systems refuse. This object is the one place that turns
 * any of that into a name that will actually save, and it takes the clock as a
 * parameter so the fallback names are the same on every run.
 */
object DownloadNames {

    const val DEFAULT_FOLDER = "Wedjat"
    const val MAX_NAME = 120
    const val MAX_SLUG = 60

    private val ILLEGAL = Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]")
    private val NOT_SLUG = Regex("[^\\p{L}\\p{N}]+")

    /** A name Android will accept: no separators, no control characters, not blank. */
    fun safe(name: String, now: Long = System.currentTimeMillis()): String {
        val cleaned = name.trim().replace(ILLEGAL, "_").trim('.', ' ')
        return cleaned.take(MAX_NAME).ifBlank { "wedjat-$now" }
    }

    /** The last piece of the URL, decoded; "wedjat-<now>-<index>" when there is none. */
    fun fromUrl(url: String, index: Int = 0, now: Long = System.currentTimeMillis()): String {
        val last = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
        val decoded = runCatching { URLDecoder.decode(last, "UTF-8") }.getOrDefault(last)
        return safe(decoded.ifBlank { "wedjat-$now-$index" }, now)
    }

    /** A numbered asset name for the files of a saved page, kept sortable. */
    fun assetName(url: String, index: Int, now: Long = System.currentTimeMillis()): String =
        "${index.toString().padStart(3, '0')}-${fromUrl(url, index, now).takeLast(60)}"

    /**
     * The name the server asked for, falling back to the URL.
     *
     * RFC 6266 puts the UTF-8 name in `filename*=UTF-8''<percent-encoded>`; older
     * servers send a plain, possibly quoted, `filename=`.
     */
    fun fromDisposition(
        disposition: String?,
        url: String,
        now: Long = System.currentTimeMillis(),
    ): String {
        val encoded = disposition
            ?.substringAfter("filename*=UTF-8''", "")
            ?.substringBefore(';')
            ?.trim()
            ?.takeIf { it.isNotBlank() && it != disposition }
        if (encoded != null) {
            val decoded = runCatching { URLDecoder.decode(encoded, "UTF-8") }.getOrDefault(encoded)
            if (decoded.isNotBlank()) return safe(decoded, now)
        }
        val plain = disposition
            ?.substringAfter("filename=", "")
            ?.substringBefore(';')
            ?.trim('"', ' ')
            ?.takeIf { it.isNotBlank() }
        if (plain != null) return safe(plain, now)
        return fromUrl(url, 0, now)
    }

    /** A file name for a saved page, from its title or its host. */
    fun slug(title: String, url: String, now: Long = System.currentTimeMillis()): String {
        val base = title.trim().lowercase(Locale.ROOT)
            .ifBlank { url.substringAfter("://").substringBefore('?') }
        val cleaned = base.replace(NOT_SLUG, "-").trim('-')
        return cleaned.take(MAX_SLUG).ifBlank { "page-$now" }
    }

    /** The folder name the user typed, reduced to one safe path segment. */
    fun folder(name: String, fallback: String = DEFAULT_FOLDER): String =
        name.trim().trim('/').ifBlank { fallback }.replace('/', '_')

    /**
     * "Download/<folder>" or "Download/<folder>/<page>" under the public Downloads.
     * [base] is passed in so the rule can be tested without Android's Environment.
     */
    fun relativePath(
        base: String,
        folder: String,
        sub: String?,
        fallback: String = DEFAULT_FOLDER,
    ): String {
        val clean = folder(folder, fallback)
        val root = "${base.trimEnd('/')}/$clean"
        return if (sub.isNullOrBlank()) root else "$root/${sub.trim('/')}"
    }

    fun guessMime(name: String, pdf: String = "application/pdf"): String =
        when (name.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
            "pdf" -> pdf
            "html", "htm" -> "text/html"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "svg" -> "image/svg+xml"
            "avif" -> "image/avif"
            "mp4", "m4v" -> "video/mp4"
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "zip" -> "application/zip"
            "css" -> "text/css"
            "js" -> "text/javascript"
            "json" -> "application/json"
            "txt" -> "text/plain"
            else -> "application/octet-stream"
        }
}
