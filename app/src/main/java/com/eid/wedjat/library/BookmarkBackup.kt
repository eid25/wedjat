package com.eid.wedjat.library

/**
 * The bookmark section of a backup: one JSON object, versioned, with folders by
 * name rather than by row id so a payload restored on another phone still lands
 * in the right folder.
 *
 * The shape is stable on purpose. A backup feature that carries settings can
 * embed this object under [SECTION] and hand it back to
 * [BookmarkStore.importJson] on restore.
 */
object BookmarkBackup {

    /** The key a settings backup should use for this section. */
    const val SECTION = "bookmarks"

    const val VERSION = 1

    fun export(folders: List<BookmarkFolder>, bookmarks: List<Bookmark>, exportedAt: Long): String {
        val byId = folders.associateBy { it.id }
        val payload = linkedMapOf<String, Any?>(
            "version" to VERSION,
            "exportedAt" to exportedAt,
            "folders" to folders.sortedWith(compareBy<BookmarkFolder> { it.sort }.thenBy { it.name }).map { it.name },
            "bookmarks" to bookmarks.sortedBy { it.createdAt }.map { bookmark ->
                linkedMapOf<String, Any?>(
                    "url" to bookmark.url,
                    "title" to bookmark.title,
                    "folder" to (bookmark.folderId?.let { byId[it]?.name } ?: ""),
                    "createdAt" to bookmark.createdAt,
                )
            },
        )
        return Json.write(payload)
    }

    /** What a payload holds, or null when the text is not a bookmark backup. */
    fun parse(text: String): Payload? {
        val root = runCatching { Json.parse(text) }.getOrNull() as? Map<*, *> ?: return null
        val version = (root["version"] as? Number)?.toInt() ?: return null
        if (version != VERSION) return null
        val folders = (root["folders"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf { name -> name.isNotEmpty() } }
            .orEmpty()
        val bookmarks = (root["bookmarks"] as? List<*>)
            ?.mapNotNull { raw ->
                val entry = raw as? Map<*, *> ?: return@mapNotNull null
                val url = UrlTools.normalize(entry["url"] as? String ?: return@mapNotNull null) ?: return@mapNotNull null
                Saved(
                    url = url,
                    title = (entry["title"] as? String).orEmpty().trim(),
                    folder = (entry["folder"] as? String).orEmpty().trim(),
                    createdAt = (entry["createdAt"] as? Number)?.toLong() ?: 0L,
                )
            }
            .orEmpty()
        return Payload(folders = folders, bookmarks = bookmarks)
    }

    data class Payload(val folders: List<String>, val bookmarks: List<Saved>)

    data class Saved(val url: String, val title: String, val folder: String, val createdAt: Long)
}
