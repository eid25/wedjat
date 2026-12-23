package com.eid.wedjat.engine

enum class DownloadState { RUNNING, PAUSED, DONE, FAILED, CANCELED }

/**
 * One file the app is fetching, has fetched, or stopped fetching.
 *
 * Everything the downloads screen and the notification need lives here so the
 * screen never has to reach into the transfer itself. It carries no Android and no
 * GeckoView type on purpose: the naming, history and resume rules are unit-tested
 * on a plain JVM against this class.
 */
data class DownloadItem(
    val id: String,
    val name: String,
    val url: String,
    val mime: String?,
    val state: DownloadState,
    val kind: Kind = Kind.FILE,
    val bytes: Long = 0,
    val total: Long = -1,
    val error: String? = null,
    val savedUri: String? = null,
    val referer: String? = null,
    val etag: String? = null,
    val lastModified: String? = null,
    val startedAt: Long = System.currentTimeMillis(),
    val endedAt: Long? = null,
    val folder: String = "Wedjat",
    val tags: List<String> = emptyList(),
) {
    /** 0..100, or -1 while the server has not told us the size. */
    val percent: Int
        get() = if (total > 0) ((bytes * 100) / total).toInt().coerceIn(0, 100) else -1

    val host: String get() = url.substringAfter("://").substringBefore('/').ifBlank { url }

    enum class Kind { FILE, PAGE, PDF }
}
