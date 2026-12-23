package com.eid.wedjat.library

/** The bookmark storage the unit tests use: same contract as the SQLite one. */
class MemoryBookmarkDao : BookmarkDao {

    private val folderRows = ArrayList<BookmarkFolder>()
    private val bookmarkRows = ArrayList<Bookmark>()
    private var nextFolderId = 1L
    private var nextBookmarkId = 1L

    override fun folders(): List<BookmarkFolder> = folderRows.toList()

    override fun folder(id: Long): BookmarkFolder? = folderRows.firstOrNull { it.id == id }

    override fun insertFolder(folder: BookmarkFolder): Long {
        val id = nextFolderId++
        folderRows.add(folder.copy(id = id))
        return id
    }

    override fun updateFolder(folder: BookmarkFolder) {
        val index = folderRows.indexOfFirst { it.id == folder.id }
        if (index >= 0) folderRows[index] = folder
    }

    override fun deleteFolder(id: Long) {
        folderRows.removeAll { it.id == id }
    }

    override fun bookmarks(): List<Bookmark> = bookmarkRows.toList()

    override fun bookmark(id: Long): Bookmark? = bookmarkRows.firstOrNull { it.id == id }

    override fun find(url: String): Bookmark? = bookmarkRows.firstOrNull { it.url == url }

    override fun insert(bookmark: Bookmark): Long {
        if (bookmarkRows.any { it.url == bookmark.url }) return -1
        val id = nextBookmarkId++
        bookmarkRows.add(bookmark.copy(id = id))
        return id
    }

    override fun update(bookmark: Bookmark) {
        val index = bookmarkRows.indexOfFirst { it.id == bookmark.id }
        if (index >= 0) bookmarkRows[index] = bookmark
    }

    override fun delete(id: Long) {
        bookmarkRows.removeAll { it.id == id }
    }

    override fun deleteUrl(url: String): Int {
        val before = bookmarkRows.size
        bookmarkRows.removeAll { it.url == url }
        return before - bookmarkRows.size
    }

    override fun moveFolder(fromId: Long, toId: Long?): Int {
        var moved = 0
        bookmarkRows.replaceAll { row ->
            if (row.folderId == fromId) {
                moved++
                row.copy(folderId = toId)
            } else {
                row
            }
        }
        return moved
    }

    override fun count(): Int = bookmarkRows.size
}
