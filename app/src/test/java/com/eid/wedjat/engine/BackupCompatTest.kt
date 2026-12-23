package com.eid.wedjat.engine

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A backup written by 0.3.3 has to open in 0.4.0, or the whole upgrade is a trap:
 * the user installs the new build, restores, and finds the file unreadable.
 *
 * The fixture is not made by this code. It was written by a separate implementation
 * of the documented 0.3.3 format (WJBK1 + 16-byte salt + 12-byte IV + AES-256-GCM,
 * PBKDF2-HMAC-SHA256 150k) carrying a 0.3.3 payload, so a pass here means the
 * container and the payload schema still line up, not that a function can read
 * its own output.
 */
class BackupCompatTest {

    private val password = "wedjat-0.3.3-backup-pw"

    private fun fixture(): ByteArray =
        javaClass.classLoader!!.getResourceAsStream("backup-0.3.3.wjbk")!!.use { it.readBytes() }

    @Test
    fun aBackupFrom033OpensIn040() = runBlocking {
        val check = BackupManager.verify(password, fixture())
        assertTrue("expected the 0.3.3 file to open, got $check", check is BackupManager.Check.Ok)
        val report = (check as BackupManager.Check.Ok).report
        assertEquals(1, report.schema)
        assertEquals(3, report.prefs)
        assertEquals(0, report.vault)
        assertEquals(1766480000000L, report.created)
        assertTrue("manifest sections should survive: ${report.included}", report.included.contains("prefs (3)"))
        assertTrue("skipped reasons should survive: ${report.skipped}", report.skipped.any { it.startsWith("vault:") })
    }

    @Test
    fun theSameFileWithTheWrongPasswordIsReportedAsAWrongPassword() = runBlocking {
        val check = BackupManager.verify("not-the-password", fixture())
        assertTrue(check is BackupManager.Check.Failed)
        assertEquals(BackupManager.Reason.BAD_PASSWORD, (check as BackupManager.Check.Failed).reason)
    }

    @Test
    fun somethingThatIsNotABackupIsReportedAsNotABackup() = runBlocking {
        val check = BackupManager.verify(password, ByteArray(64) { 7 })
        assertTrue(check is BackupManager.Check.Failed)
        assertEquals(BackupManager.Reason.NOT_A_BACKUP, (check as BackupManager.Check.Failed).reason)
    }

    @Test
    fun theFormatAndSchemaVersionAreTheOnes033Wrote() = runBlocking {
        val check = BackupManager.verify(password, fixture())
        val report = (check as BackupManager.Check.Ok).report
        // 0.3.3 wrote schema 1 and 0.4.0 must still read it as schema 1.
        assertEquals(1, report.schema)
    }
}
