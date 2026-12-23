package com.eid.wedjat.engine

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.eid.wedjat.library.Bookmark
import com.eid.wedjat.library.BookmarkDao
import com.eid.wedjat.library.BookmarkFolder
import com.eid.wedjat.library.HistoryDao
import com.eid.wedjat.library.HistoryDays
import com.eid.wedjat.library.HistoryItem
import com.eid.wedjat.library.HistoryQuery
import com.eid.wedjat.library.TextFold
import java.time.ZoneId

/**
 * One database for what the browser keeps about the person's own browsing: the
 * history and the bookmarks.
 *
 * SQLite rather than SharedPreferences because history is thousands of rows: it
 * is searched, grouped by day and deleted in pieces, and rewriting one JSON blob
 * for every visit would not hold at that size. Bookmarks ride along in the same
 * file so a backup can carry both.
 */
class WedjatLibraryDb(context: Context) :
    SQLiteOpenHelper(context.applicationContext, NAME, null, VERSION) {

    init {
        setWriteAheadLoggingEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                url TEXT NOT NULL,
                title TEXT NOT NULL DEFAULT '',
                visited_at INTEGER NOT NULL,
                visit_count INTEGER NOT NULL DEFAULT 1,
                day INTEGER NOT NULL,
                search_key TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX history_visited ON history(visited_at DESC)")
        db.execSQL("CREATE INDEX history_url ON history(url)")
        db.execSQL("CREATE INDEX history_day ON history(day)")
        db.execSQL(
            """
            CREATE TABLE folders (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                sort INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE bookmarks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                url TEXT NOT NULL UNIQUE,
                title TEXT NOT NULL DEFAULT '',
                folder_id INTEGER,
                created_at INTEGER NOT NULL,
                sort INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX bookmarks_folder ON bookmarks(folder_id)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    companion object {
        const val NAME = "wedjat_library.db"
        const val VERSION = 1
    }
}

/** [HistoryDao] over SQLite. The search key is folded at write time, so a search is one LIKE. */
class SqliteHistoryDao(
    private val helper: WedjatLibraryDb,
    private val zone: ZoneId = ZoneId.systemDefault(),
) : HistoryDao {

    override fun insert(item: HistoryItem): Long =
        helper.writableDatabase.insert(TABLE, null, values(item))

    override fun update(item: HistoryItem) {
        helper.writableDatabase.update(TABLE, values(item), "$C_ID = ?", arrayOf(item.id.toString()))
    }

    override fun delete(id: Long) {
        helper.writableDatabase.delete(TABLE, "$C_ID = ?", arrayOf(id.toString()))
    }

    override fun deleteUrl(url: String): Int =
        helper.writableDatabase.delete(TABLE, "$C_URL = ?", arrayOf(url))

    override fun deleteDay(dayStart: Long): Int =
        helper.writableDatabase.delete(TABLE, "$C_DAY = ?", arrayOf(dayStart.toString()))

    override fun deleteAll(): Int = helper.writableDatabase.delete(TABLE, null, null)

    override fun prune(keep: Int): Int {
        if (keep <= 0) return deleteAll()
        val cutoff = helper.readableDatabase
            .rawQuery("SELECT $C_VISITED_AT FROM $TABLE ORDER BY $C_VISITED_AT DESC LIMIT 1 OFFSET ${keep - 1}", null)
            .use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else return 0 }
        return helper.writableDatabase.delete(TABLE, "$C_VISITED_AT < ?", arrayOf(cutoff.toString()))
    }

    override fun find(id: Long): HistoryItem? = one("$C_ID = ?", arrayOf(id.toString()))

    override fun latestForUrl(url: String): HistoryItem? = one("$C_URL = ?", arrayOf(url), newestFirst = true)

    override fun query(query: HistoryQuery): List<HistoryItem> {
        val where = ArrayList<String>()
        val args = ArrayList<String>()
        val folded = TextFold.fold(query.text.trim())
        if (folded.isNotEmpty()) {
            where.add("$C_SEARCH_KEY LIKE ?")
            args.add("%$folded%")
        }
        query.from?.let {
            where.add("$C_VISITED_AT >= ?")
            args.add(it.toString())
        }
        query.to?.let {
            where.add("$C_VISITED_AT <= ?")
            args.add(it.toString())
        }
        val clause = if (where.isEmpty()) "" else "WHERE " + where.joinToString(" AND ")
        val sql = "SELECT $COLUMNS FROM $TABLE $clause ORDER BY $C_VISITED_AT DESC LIMIT ${query.limit} OFFSET ${query.offset}"
        return helper.readableDatabase.rawQuery(sql, args.toTypedArray()).use { cursor -> read(cursor) }
    }

    override fun count(): Int = helper.readableDatabase
        .rawQuery("SELECT COUNT(*) FROM $TABLE", null)
        .use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }

    private fun one(selection: String, args: Array<String>, newestFirst: Boolean = false): HistoryItem? {
        val order = if (newestFirst) " ORDER BY $C_VISITED_AT DESC LIMIT 1" else " LIMIT 1"
        return helper.readableDatabase
            .rawQuery("SELECT $COLUMNS FROM $TABLE WHERE $selection$order", args)
            .use { cursor -> read(cursor).firstOrNull() }
    }

    private fun values(item: HistoryItem): ContentValues = ContentValues().apply {
        put(C_URL, item.url)
        put(C_TITLE, item.title)
        put(C_VISITED_AT, item.visitedAt)
        put(C_VISIT_COUNT, item.visitCount)
        put(C_DAY, HistoryDays.startOfDay(item.visitedAt, zone))
        put(C_SEARCH_KEY, TextFold.fold(item.url + " " + item.title))
    }

    private fun read(cursor: Cursor): List<HistoryItem> {
        val out = ArrayList<HistoryItem>(cursor.count)
        while (cursor.moveToNext()) {
            out.add(
                HistoryItem(
                    id = cursor.getLong(0),
                    url = cursor.getString(1),
                    title = cursor.getString(2),
                    visitedAt = cursor.getLong(3),
                    visitCount = cursor.getInt(4),
                ),
            )
        }
        return out
    }

    private companion object {
        const val TABLE = "history"
        const val C_ID = "id"
        const val C_URL = "url"
        const val C_TITLE = "title"
        const val C_VISITED_AT = "visited_at"
        const val C_VISIT_COUNT = "visit_count"
        const val C_DAY = "day"
        const val C_SEARCH_KEY = "search_key"
        const val COLUMNS = "$C_ID, $C_URL, $C_TITLE, $C_VISITED_AT, $C_VISIT_COUNT"
    }
}

/** [BookmarkDao] over SQLite. The URL is unique, so the same page cannot be saved twice. */
class SqliteBookmarkDao(private val helper: WedjatLibraryDb) : BookmarkDao {

    override fun folders(): List<BookmarkFolder> =
        helper.readableDatabase
            .rawQuery("SELECT $F_ID, $F_NAME, $F_CREATED, $F_SORT FROM $FOLDERS ORDER BY $F_SORT, $F_NAME", null)
            .use { cursor ->
                val out = ArrayList<BookmarkFolder>(cursor.count)
                while (cursor.moveToNext()) {
                    out.add(BookmarkFolder(cursor.getLong(0), cursor.getString(1), cursor.getLong(2), cursor.getInt(3)))
                }
                out
            }

    override fun folder(id: Long): BookmarkFolder? = folders().firstOrNull { it.id == id }

    override fun insertFolder(folder: BookmarkFolder): Long = helper.writableDatabase.insert(
        FOLDERS,
        null,
        ContentValues().apply {
            put(F_NAME, folder.name)
            put(F_CREATED, folder.createdAt)
            put(F_SORT, folder.sort)
        },
    )

    override fun updateFolder(folder: BookmarkFolder) {
        helper.writableDatabase.update(
            FOLDERS,
            ContentValues().apply {
                put(F_NAME, folder.name)
                put(F_SORT, folder.sort)
            },
            "$F_ID = ?",
            arrayOf(folder.id.toString()),
        )
    }

    override fun deleteFolder(id: Long) {
        helper.writableDatabase.delete(FOLDERS, "$F_ID = ?", arrayOf(id.toString()))
    }

    override fun bookmarks(): List<Bookmark> = select(null, null)

    override fun bookmark(id: Long): Bookmark? = select("$B_ID = ?", arrayOf(id.toString())).firstOrNull()

    override fun find(url: String): Bookmark? = select("$B_URL = ?", arrayOf(url)).firstOrNull()

    override fun insert(bookmark: Bookmark): Long = helper.writableDatabase.insert(
        BOOKMARKS,
        null,
        ContentValues().apply {
            put(B_URL, bookmark.url)
            put(B_TITLE, bookmark.title)
            put(B_FOLDER, bookmark.folderId)
            put(B_CREATED, bookmark.createdAt)
            put(B_SORT, bookmark.sort)
        },
    )

    override fun update(bookmark: Bookmark) {
        helper.writableDatabase.update(
            BOOKMARKS,
            ContentValues().apply {
                put(B_URL, bookmark.url)
                put(B_TITLE, bookmark.title)
                put(B_FOLDER, bookmark.folderId)
                put(B_SORT, bookmark.sort)
            },
            "$B_ID = ?",
            arrayOf(bookmark.id.toString()),
        )
    }

    override fun delete(id: Long) {
        helper.writableDatabase.delete(BOOKMARKS, "$B_ID = ?", arrayOf(id.toString()))
    }

    override fun deleteUrl(url: String): Int = helper.writableDatabase.delete(BOOKMARKS, "$B_URL = ?", arrayOf(url))

    override fun moveFolder(fromId: Long, toId: Long?): Int =
        helper.writableDatabase.update(
            BOOKMARKS,
            ContentValues().apply { put(B_FOLDER, toId) },
            "$B_FOLDER = ?",
            arrayOf(fromId.toString()),
        )

    override fun count(): Int = helper.readableDatabase
        .rawQuery("SELECT COUNT(*) FROM $BOOKMARKS", null)
        .use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }

    private fun select(selection: String?, args: Array<String>?): List<Bookmark> {
        val clause = if (selection == null) "" else " WHERE $selection"
        return helper.readableDatabase
            .rawQuery("SELECT $B_ID, $B_URL, $B_TITLE, $B_FOLDER, $B_CREATED, $B_SORT FROM $BOOKMARKS$clause ORDER BY $B_CREATED DESC", args)
            .use { cursor ->
                val out = ArrayList<Bookmark>(cursor.count)
                while (cursor.moveToNext()) {
                    out.add(
                        Bookmark(
                            id = cursor.getLong(0),
                            url = cursor.getString(1),
                            title = cursor.getString(2),
                            folderId = if (cursor.isNull(3)) null else cursor.getLong(3),
                            createdAt = cursor.getLong(4),
                            sort = cursor.getInt(5),
                        ),
                    )
                }
                out
            }
    }

    private companion object {
        const val BOOKMARKS = "bookmarks"
        const val B_ID = "id"
        const val B_URL = "url"
        const val B_TITLE = "title"
        const val B_FOLDER = "folder_id"
        const val B_CREATED = "created_at"
        const val B_SORT = "sort"
        const val FOLDERS = "folders"
        const val F_ID = "id"
        const val F_NAME = "name"
        const val F_CREATED = "created_at"
        const val F_SORT = "sort"
    }
}
