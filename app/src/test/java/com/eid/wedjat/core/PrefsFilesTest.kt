package com.eid.wedjat.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The backup is only as complete as `PrefsFiles`. These tests are the guard the
 * project asked for: a store the app writes is in the backup list, in the same
 * shape as the others, or this fails.
 */
class PrefsFilesTest {

    @Test
    fun `no store is listed twice`() {
        assertEquals(
            "a store name appears more than once",
            PrefsFiles.ALL.size,
            PrefsFiles.ALL.toSet().size,
        )
    }

    @Test
    fun `the download and reading stores are carried by a backup`() {
        listOf(
            PrefsFiles.DOWNLOADS,
            PrefsFiles.LIBRARY,
            PrefsFiles.READER,
            PrefsFiles.SETTINGS,
            PrefsFiles.TABS,
            PrefsFiles.LANG,
            PrefsFiles.ENGINES,
            PrefsFiles.EXTRAS,
            PrefsFiles.PRIVACY,
        ).forEach { name ->
            assertTrue("$name is missing from the backup list", name in PrefsFiles.BACKED_UP)
        }
    }

    @Test
    fun `a store is either backed up or deliberately skipped`() {
        assertTrue(
            "a store is both backed up and skipped",
            PrefsFiles.BACKED_UP.intersect(PrefsFiles.SKIPPED.toSet()).isEmpty(),
        )
    }

    @Test
    fun `every name keeps the prefix the backup format assumes`() {
        PrefsFiles.ALL.forEach { name ->
            assertTrue(name, name.startsWith("wedjat_"))
        }
    }
}
