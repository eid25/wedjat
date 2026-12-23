package com.eid.wedjat.engine

/**
 * The download list as it is kept between launches.
 *
 * A download that was running when the process died comes back paused, because the
 * bytes on disk are the truth and the transfer itself is gone. Canceled downloads
 * are not worth remembering. Everything is a flat string map so the store stays
 * readable by an older build and testable without Android's JSON.
 */
object DownloadHistory {

    const val LIMIT = 60

    /** The list to keep: newest first, running means paused, canceled dropped. */
    fun encode(items: List<DownloadItem>, limit: Int = LIMIT): List<Map<String, String>> =
        items.take(limit)
            .filter { it.state != DownloadState.CANCELED }
            .map(::record)

    fun record(item: DownloadItem): Map<String, String> = linkedMapOf(
        "id" to item.id,
        "name" to item.name,
        "url" to item.url,
        "mime" to item.mime.orEmpty(),
        "state" to (if (item.state == DownloadState.RUNNING) DownloadState.PAUSED else item.state).name,
        "kind" to item.kind.name,
        "bytes" to item.bytes.toString(),
        "total" to item.total.toString(),
        "error" to item.error.orEmpty(),
        "savedUri" to item.savedUri.orEmpty(),
        "referer" to item.referer.orEmpty(),
        "etag" to item.etag.orEmpty(),
        "lastModified" to item.lastModified.orEmpty(),
        "startedAt" to item.startedAt.toString(),
        "endedAt" to (item.endedAt ?: 0L).toString(),
        "folder" to item.folder,
        "tags" to item.tags.joinToString(","),
    )

    /** The list a store holds, with anything unreadable falling back to a paused row. */
    fun decode(
        records: List<Map<String, String>>,
        now: Long = System.currentTimeMillis(),
    ): List<DownloadItem> = records.mapNotNull { record ->
        val id = record["id"].orEmpty()
        if (id.isBlank()) return@mapNotNull null
        DownloadItem(
            id = id,
            name = record["name"].orEmpty().ifBlank { id },
            url = record["url"].orEmpty(),
            mime = record["mime"].orEmpty().ifBlank { null },
            state = state(record["state"]),
            kind = kind(record["kind"]),
            bytes = record["bytes"]?.toLongOrNull() ?: 0L,
            total = record["total"]?.toLongOrNull() ?: -1L,
            error = record["error"].orEmpty().ifBlank { null },
            savedUri = record["savedUri"].orEmpty().ifBlank { null },
            referer = record["referer"].orEmpty().ifBlank { null },
            etag = record["etag"].orEmpty().ifBlank { null },
            lastModified = record["lastModified"].orEmpty().ifBlank { null },
            startedAt = record["startedAt"]?.toLongOrNull() ?: now,
            endedAt = (record["endedAt"]?.toLongOrNull() ?: 0L).takeIf { it > 0 },
            folder = record["folder"].orEmpty().ifBlank { "Wedjat" },
            tags = record["tags"].orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
        )
    }

    private fun state(raw: String?): DownloadState =
        DownloadState.entries.firstOrNull { it.name == raw } ?: DownloadState.PAUSED

    private fun kind(raw: String?): DownloadItem.Kind =
        DownloadItem.Kind.entries.firstOrNull { it.name == raw } ?: DownloadItem.Kind.FILE
}
