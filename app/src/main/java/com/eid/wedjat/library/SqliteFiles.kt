package com.eid.wedjat.library

/**
 * The files SQLite keeps beside a database.
 *
 * A restored database is written next to whatever the previous one left behind. A
 * `-wal` from the old file is replayed over the restored one on the next open, which
 * turns a good restore into a corrupt or half-old database, so the restore removes
 * them before it writes.
 */
object SqliteFiles {

    fun companions(path: String): List<String> = listOf("$path-wal", "$path-shm", "$path-journal")
}
