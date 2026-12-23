package com.eid.wedjat.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The passwords that 0.6.1 lost: the vault locks (emptying the list in memory) and
 * the next save rewrote the file with that empty list plus one entry.
 */
class VaultBookTest {

    private class FakeFile(
        var text: String? = null,
        var failRead: Boolean = false,
        var failWrite: Boolean = false,
    ) : VaultBook.Storage {
        var writes = 0
        var deletes = 0

        override fun exists(): Boolean = text != null

        override fun read(): String = if (failRead) error("key gone") else text.orEmpty()

        override fun write(text: String) {
            if (failWrite) throw java.io.IOException("no space left")
            this.text = text
            writes++
        }

        override fun delete() {
            deletes++
            text = null
        }
    }

    /** A stand-in for the JSON in the real file: id, title, username, password. */
    private object TabCodec : VaultBook.Codec {
        override fun encode(entries: List<VaultEntry>): String =
            entries.joinToString("\n") { "${it.id}\t${it.title}\t${it.username}\t${it.password}" }

        override fun decode(text: String): List<VaultEntry> =
            text.lines().filter { it.isNotBlank() }.map { line ->
                val cells = line.split("\t")
                VaultEntry(id = cells[0], title = cells[1], username = cells[2], password = cells[3])
            }
    }

    private fun entry(title: String, password: String, id: String = "") =
        VaultEntry(id = id, title = title, username = "me@example.com", password = password, url = "https://$title.example")

    @Test
    fun savingWhileLockedKeepsThePasswordsAlreadyInTheFile() {
        val storage = FakeFile("id-1\tmail\tme@example.com\toldpass")
        val book = VaultBook(storage, TabCodec)

        // What the app does when it goes to the background.
        book.lock()
        assertTrue(book.locked)

        val added = book.add(entry("shop", "newpass"))
        assertNotNull(added)

        val stored = TabCodec.decode(storage.text.orEmpty())
        assertEquals(2, stored.size)
        assertTrue(stored.any { it.password == "oldpass" })
        assertTrue(stored.any { it.password == "newpass" })
    }

    @Test
    fun aVaultThatCannotBeReadIsNeverOverwritten() {
        val original = "id-1\tmail\tme@example.com\toldpass"
        val storage = FakeFile(original, failRead = true)
        val book = VaultBook(storage, TabCodec)

        assertNull(book.add(entry("shop", "newpass")))
        assertEquals(0, storage.writes)
        assertEquals(original, storage.text)
        assertNotNull(book.error)
    }

    @Test
    fun aFailedWriteLeavesTheFileAndTheListAlone() {
        val original = "id-1\tmail\tme@example.com\toldpass"
        val storage = FakeFile(original, failWrite = true)
        val book = VaultBook(storage, TabCodec)

        assertNull(book.add(entry("shop", "newpass")))
        assertEquals(original, storage.text)
        assertEquals(1, book.entries.size)
        assertEquals("oldpass", book.entries.single().password)
        assertNotNull(book.saveError)
    }

    @Test
    fun removingWhileLockedKeepsEveryOtherEntry() {
        val storage = FakeFile("id-1\tmail\tme\tone\nid-2\tshop\tme\ttwo")
        val book = VaultBook(storage, TabCodec)
        book.lock()

        assertTrue(book.remove("id-2"))

        val stored = TabCodec.decode(storage.text.orEmpty())
        assertEquals(1, stored.size)
        assertEquals("id-1", stored.single().id)
    }

    @Test
    fun importMergesIntoTheFileInsteadOfReplacingIt() {
        val storage = FakeFile("id-1\tmail\tme\tone")
        val book = VaultBook(storage, TabCodec)
        book.lock()

        val added = book.merge(listOf(entry("shop", "two")))

        assertEquals(1, added)
        assertEquals(2, TabCodec.decode(storage.text.orEmpty()).size)
    }

    @Test
    fun theSameLoginIsUpdatedRatherThanAddedTwice() {
        val storage = FakeFile("id-1\tshop\tme@example.com\told")
        val book = VaultBook(storage, TabCodec)

        book.add(entry("shop", "new", id = "id-1"))

        val stored = TabCodec.decode(storage.text.orEmpty())
        assertEquals(1, stored.size)
        assertEquals("new", stored.single().password)
    }

    @Test
    fun aLockedVaultReadsTheFileAgainOnTheNextOpen() {
        val storage = FakeFile("id-1\tmail\tme\tone")
        val book = VaultBook(storage, TabCodec)
        assertTrue(book.load())
        book.lock()
        assertTrue(book.entries.isEmpty())
        assertTrue(book.load())
        assertEquals(1, book.entries.size)
    }

    @Test
    fun clearDeletesTheFile() {
        val storage = FakeFile("id-1\tmail\tme\tone")
        val book = VaultBook(storage, TabCodec)
        assertTrue(book.clear())
        assertEquals(1, storage.deletes)
        assertNull(storage.text)
        assertTrue(book.entries.isEmpty())
    }
}
