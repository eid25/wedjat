package com.eid.wedjat.library

/**
 * The storage behind [BookmarkStore]. The app passes a SQLite implementation;
 * the tests pass an in-memory one.
 */
interface BookmarkDao {
    fun folders(): List<BookmarkFolder>
    fun folder(id: Long): BookmarkFolder?
    fun insertFolder(folder: BookmarkFolder): Long
    fun updateFolder(folder: BookmarkFolder)
    fun deleteFolder(id: Long)

    fun bookmarks(): List<Bookmark>
    fun bookmark(id: Long): Bookmark?
    fun find(url: String): Bookmark?
    fun insert(bookmark: Bookmark): Long
    fun update(bookmark: Bookmark)
    fun delete(id: Long)
    fun deleteUrl(url: String): Int

    /** Moves every bookmark of one folder to another (null = top level). */
    fun moveFolder(fromId: Long, toId: Long?): Int

    fun count(): Int
}
