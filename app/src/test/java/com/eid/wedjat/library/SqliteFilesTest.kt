package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Test

class SqliteFilesTest {

    @Test
    fun everyFileSqliteKeepsBesideADatabaseIsNamed() {
        assertEquals(
            listOf(
                "/data/files/places.sqlite-wal",
                "/data/files/places.sqlite-shm",
                "/data/files/places.sqlite-journal",
            ),
            SqliteFiles.companions("/data/files/places.sqlite"),
        )
    }
}
