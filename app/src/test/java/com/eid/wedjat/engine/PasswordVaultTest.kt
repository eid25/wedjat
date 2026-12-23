package com.eid.wedjat.engine

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PasswordVaultTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private class FakeCrypto(var failDecrypt: Boolean = false) : PasswordVault.VaultCrypto {
        override fun encrypt(plain: String): ByteArray =
            byteArrayOf(42) + plain.toByteArray(Charsets.UTF_8)

        override fun decrypt(blob: ByteArray): String {
            if (failDecrypt) throw IllegalStateException("keystore unavailable")
            require(blob.isNotEmpty() && blob[0] == 42.toByte()) { "corrupt blob" }
            return String(blob.copyOfRange(1, blob.size), Charsets.UTF_8)
        }
    }

    @Test
    fun addingAfterLockPreservesExistingEntriesAndKeepsMemoryLocked() = runBlocking {
        val file = File(tmp.root, "vault.enc")
        val crypto = FakeCrypto()
        val vault = PasswordVault(file, crypto)

        vault.load()
        vault.add(VaultEntry("1", "GitHub", "alice", "secret-1", "https://github.com"))
        assertEquals(1, vault.entries.value.size)

        // App goes to background: vault drops decrypted entries from RAM.
        vault.lock()
        assertTrue(vault.entries.value.isEmpty())

        // User saves a second login while vault is still locked in RAM.
        val updated = vault.saveForHost("example.com", "bob", "secret-2")
        assertEquals(false, updated)
        // Must remain locked in memory (no plaintext leaked into StateFlow).
        assertTrue(vault.entries.value.isEmpty())

        // Unlocking and loading must bring back BOTH entries.
        vault.load()
        val names = vault.entries.value.map { it.username }.toSet()
        assertEquals(setOf("alice", "bob"), names)
    }

    @Test
    fun saveForHostWhileLockedUpdatesExistingEntryWithoutDuplicates() = runBlocking {
        val file = File(tmp.root, "vault.enc")
        val vault = PasswordVault(file, FakeCrypto())

        vault.load()
        vault.add(VaultEntry("1", "Example", "bob", "old-pass", "https://example.com"))
        vault.lock()

        val updated = vault.saveForHost("example.com", "bob", "new-pass")
        assertEquals(true, updated)

        vault.load()
        assertEquals(1, vault.entries.value.size)
        assertEquals("new-pass", vault.entries.value.single().password)
    }

    @Test
    fun unreadableExistingVaultIsNeverOverwritten() = runBlocking {
        val file = File(tmp.root, "vault.enc")
        val crypto = FakeCrypto()
        val vault = PasswordVault(file, crypto)

        vault.load()
        vault.add(VaultEntry("1", "Bank", "ahmed", "bank-secret", "https://bank.example"))
        val originalBytes = file.readBytes()

        // Simulate transient Keystore failure after relock.
        vault.lock()
        crypto.failDecrypt = true
        vault.load()
        assertTrue(vault.entries.value.isEmpty())

        // Attempting to save while decryption fails must abort and preserve the disk file.
        val result = vault.saveForHost("other.example", "user", "pw")
        assertNull(result)
        assertTrue(originalBytes.contentEquals(file.readBytes()))

        // Once Keystore recovers, load() must succeed (was not stuck at loaded=true).
        crypto.failDecrypt = false
        vault.load()
        assertEquals(1, vault.entries.value.size)
        assertEquals("bank-secret", vault.entries.value.single().password)
        assertFalse(File(tmp.root, "vault.enc.tmp").exists())
    }
}
