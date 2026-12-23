package com.eid.wedjat.engine

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BackupSecurityTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun safeEngineTargetAllowsOnlyKnownSqliteDatabasesInsideRoot() {
        val root = tmp.root
        assertNotNull(BackupManager.safeEngineTarget(root, "mozilla/default/cookies.sqlite"))
        assertNotNull(BackupManager.safeEngineTarget(root, "mozilla/default/places.sqlite"))

        // Reject arbitrary files inside filesDir (e.g. vault.enc) and path traversal attempts.
        assertNull(BackupManager.safeEngineTarget(root, "vault.enc"))
        assertNull(BackupManager.safeEngineTarget(root, "mozilla/default/vault.enc"))
        assertNull(BackupManager.safeEngineTarget(root, "../cookies.sqlite"))
        assertNull(BackupManager.safeEngineTarget(root, "mozilla/../cookies.sqlite"))
        assertNull(BackupManager.safeEngineTarget(root, "/etc/cookies.sqlite"))
        assertNull(BackupManager.safeEngineTarget(root, "mozilla\\default\\cookies.sqlite"))
        assertNull(BackupManager.safeEngineTarget(root, ""))
    }

    @Test
    fun writeSqliteAtomicallyRemovesWalShmJournalSidecars() {
        val profile = File(tmp.root, "mozilla/default").apply { mkdirs() }
        val db = File(profile, "cookies.sqlite").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val wal = File(profile, "cookies.sqlite-wal").apply { writeBytes(byteArrayOf(9, 9)) }
        val shm = File(profile, "cookies.sqlite-shm").apply { writeBytes(byteArrayOf(8, 8)) }
        val journal = File(profile, "cookies.sqlite-journal").apply { writeBytes(byteArrayOf(7, 7)) }

        val restored = "SQLite format 3".toByteArray()
        BackupManager.writeSqliteAtomically(db, restored)

        assertArrayEquals(restored, db.readBytes())
        assertFalse(wal.exists())
        assertFalse(shm.exists())
        assertFalse(journal.exists())
        assertFalse(File(profile, "cookies.sqlite.tmp").exists())
        assertTrue(db.exists())
    }
}
