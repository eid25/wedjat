package com.eid.wedjat.library

/**
 * Bookmarks: one page is saved once, folders are one level deep, and the whole
 * set round-trips through [BookmarkBackup] so a backup can carry it.
 */
class BookmarkStore(
    private val dao: BookmarkDao,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    /** Saves a page. Saving a page that is already saved updates its title or folder. */
    fun add(url: String, title: String, folderId: Long? = null): Bookmark? {
        val clean = UrlTools.normalize(url) ?: return null
        val cleanTitle = title.trim()
        val existing = dao.find(clean)
        if (existing != null) {
            val updated = existing.copy(
                title = cleanTitle.ifEmpty { existing.title },
                folderId = folderId ?: existing.folderId,
            )
            dao.update(updated)
            return updated
        }
        val folder = folderId?.takeIf { dao.folder(it) != null }
        val row = Bookmark(url = clean, title = cleanTitle, folderId = folder, createdAt = clock())
        val id = dao.insert(row)
        if (id < 0) return null
        return row.copy(id = id)
    }

    /** The star in the menu: saves the page, or removes it when it is already saved. */
    fun toggle(url: String, title: String): Boolean {
        val clean = UrlTools.normalize(url) ?: return false
        val existing = dao.find(clean)
        if (existing != null) {
            dao.delete(existing.id)
            return false
        }
        return add(clean, title) != null
    }

    fun isBookmarked(url: String): Boolean {
        val clean = UrlTools.normalize(url) ?: return false
        return dao.find(clean) != null
    }

    fun find(url: String): Bookmark? {
        val clean = UrlTools.normalize(url) ?: return null
        return dao.find(clean)
    }

    fun remove(id: Long) = dao.delete(id)

    fun removeUrl(url: String): Int {
        val clean = UrlTools.normalize(url) ?: return 0
        return dao.deleteUrl(clean)
    }

    /** Edits a saved page. False when the new address is unusable or already saved elsewhere. */
    fun update(id: Long, title: String, url: String, folderId: Long?): Boolean {
        val existing = dao.bookmark(id) ?: return false
        val clean = UrlTools.normalize(url) ?: return false
        val clash = dao.find(clean)
        if (clash != null && clash.id != id) return false
        dao.update(
            existing.copy(
                title = title.trim(),
                url = clean,
                folderId = folderId?.takeIf { dao.folder(it) != null },
            ),
        )
        return true
    }

    fun move(id: Long, folderId: Long?): Boolean {
        val existing = dao.bookmark(id) ?: return false
        dao.update(existing.copy(folderId = folderId?.takeIf { dao.folder(it) != null }))
        return true
    }

    /**
     * The list the screen shows: filtered by folder and by text, best match first,
     * and newest first when there is no text to rank by.
     */
    fun bookmarks(query: String = "", folderId: Long? = null): List<Bookmark> {
        val needle = TextFold.fold(query.trim())
        val filtered = dao.bookmarks().filter { folderId == null || it.folderId == folderId }
        if (needle.isEmpty()) return filtered.sortedByDescending { it.createdAt }
        return filtered
            .map { it to score(it, needle) }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<Bookmark, Int>> { it.second }.thenByDescending { it.first.createdAt })
            .map { it.first }
    }

    fun folders(): List<FolderCount> {
        val all = dao.bookmarks()
        return dao.folders()
            .sortedWith(compareBy<BookmarkFolder> { it.sort }.thenBy { it.name })
            .map { FolderCount(it, all.count { bookmark -> bookmark.folderId == it.id }) }
    }

    /** Returns the new folder id, the id of the folder that already has that name, or null. */
    fun createFolder(name: String): Long? {
        val clean = name.trim()
        if (clean.isEmpty()) return null
        val folded = TextFold.fold(clean)
        dao.folders().firstOrNull { TextFold.fold(it.name) == folded }?.let { return it.id }
        val row = BookmarkFolder(name = clean, createdAt = clock(), sort = dao.folders().size)
        val id = dao.insertFolder(row)
        return if (id < 0) null else id
    }

    fun renameFolder(id: Long, name: String): Boolean {
        val clean = name.trim()
        if (clean.isEmpty()) return false
        val existing = dao.folder(id) ?: return false
        val folded = TextFold.fold(clean)
        if (dao.folders().any { it.id != id && TextFold.fold(it.name) == folded }) return false
        dao.updateFolder(existing.copy(name = clean))
        return true
    }

    /** Removes a folder; its bookmarks stay, at the top level. */
    fun deleteFolder(id: Long): Int {
        if (dao.folder(id) == null) return 0
        val moved = dao.moveFolder(id, null)
        dao.deleteFolder(id)
        return moved
    }

    fun exportJson(): String = BookmarkBackup.export(dao.folders(), dao.bookmarks(), clock())

    fun importJson(text: String): BookmarkImport {
        val payload = BookmarkBackup.parse(text) ?: return BookmarkImport()
        var foldersAdded = 0
        val folderIds = HashMap<String, Long>()
        dao.folders().forEach { folderIds[TextFold.fold(it.name)] = it.id }
        payload.folders.forEach { name ->
            val folded = TextFold.fold(name)
            if (folderIds.containsKey(folded)) return@forEach
            val id = dao.insertFolder(BookmarkFolder(name = name, createdAt = clock(), sort = dao.folders().size))
            if (id >= 0) {
                folderIds[folded] = id
                foldersAdded++
            }
        }
        var added = 0
        var skipped = 0
        payload.bookmarks.forEach { entry ->
            if (dao.find(entry.url) != null) {
                skipped++
                return@forEach
            }
            val folderId = entry.folder.takeIf { it.isNotEmpty() }?.let { folderIds[TextFold.fold(it)] }
            val id = dao.insert(
                Bookmark(
                    url = entry.url,
                    title = entry.title,
                    folderId = folderId,
                    createdAt = if (entry.createdAt > 0) entry.createdAt else clock(),
                ),
            )
            if (id >= 0) added++ else skipped++
        }
        return BookmarkImport(foldersAdded = foldersAdded, bookmarksAdded = added, bookmarksSkipped = skipped)
    }

    private fun score(bookmark: Bookmark, foldedQuery: String): Int {
        val title = TextFold.fold(bookmark.displayTitle)
        val url = TextFold.fold(bookmark.url)
        val host = TextFold.fold(bookmark.host)
        return when {
            host.startsWith(foldedQuery) -> 400
            title.startsWith(foldedQuery) -> 350
            host.contains(foldedQuery) -> 300
            title.contains(foldedQuery) -> 250
            url.contains(foldedQuery) -> 150
            else -> 0
        }
    }
}
