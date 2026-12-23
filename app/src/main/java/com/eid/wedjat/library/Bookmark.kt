package com.eid.wedjat.library

/** A folder in the bookmark list. One level deep, which is all the browser offers. */
data class BookmarkFolder(
    val id: Long = 0L,
    val name: String,
    val createdAt: Long = 0L,
    val sort: Int = 0,
)

/** A saved page. [folderId] null means the top level. */
data class Bookmark(
    val id: Long = 0L,
    val url: String,
    val title: String = "",
    val folderId: Long? = null,
    val createdAt: Long = 0L,
    val sort: Int = 0,
) {
    val host: String get() = UrlTools.host(url)

    val displayTitle: String get() = title.ifBlank { host.ifBlank { url } }
}

/** A folder together with how many bookmarks sit inside it. */
data class FolderCount(val folder: BookmarkFolder, val count: Int)

/** What one import changed, so the screen can say it in one line. */
data class BookmarkImport(
    val foldersAdded: Int = 0,
    val bookmarksAdded: Int = 0,
    val bookmarksSkipped: Int = 0,
) {
    val changed: Boolean get() = foldersAdded > 0 || bookmarksAdded > 0
}
