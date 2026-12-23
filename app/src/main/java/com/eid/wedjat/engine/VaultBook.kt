package com.eid.wedjat.engine

import java.util.UUID

/**
 * The vault's list and its one rule: a change never drops what the file already holds.
 *
 * 0.6.1 wrote the list that happened to be in memory. The vault locks itself when the
 * app goes to the background (and after the vault timeout), and locking empties that
 * list, so a password saved while the vault was locked rewrote the file with the new
 * entry alone and every other login was gone.
 *
 * Here every change reads the file first, and a file that cannot be read refuses the
 * change instead of being overwritten: an unreadable vault is a problem to report, not
 * a reason to throw the passwords away.
 *
 * No Android imports: the rule is covered by `VaultBookTest` on the JVM.
 */
class VaultBook(
    private val storage: Storage,
    private val codec: Codec,
) {

    /** The encrypted file. [read] throws when the file is there but cannot be opened. */
    interface Storage {
        fun exists(): Boolean
        fun read(): String
        fun write(text: String)
        fun delete()
    }

    /** The JSON in the file. Kept outside so this class needs no org.json. */
    interface Codec {
        fun encode(entries: List<VaultEntry>): String
        fun decode(text: String): List<VaultEntry>
    }

    private var loaded = false
    private var readError: String? = null
    private var writeError: String? = null
    private var list: List<VaultEntry> = emptyList()

    val entries: List<VaultEntry> get() = list

    /** Why the file could not be read, or null. */
    val error: String? get() = readError

    /** Why the last write did not land, or null. */
    val saveError: String? get() = writeError

    val locked: Boolean get() = !loaded

    /**
     * Reads the file once. False means the list in memory cannot be trusted, and no
     * change is allowed until a later read succeeds.
     */
    fun load(): Boolean {
        if (loaded) return true
        if (!storage.exists()) {
            list = emptyList()
            loaded = true
            readError = null
            return true
        }
        return runCatching { codec.decode(storage.read()) }
            .onSuccess {
                list = it
                loaded = true
                readError = null
            }
            .onFailure { readError = it.message ?: it::class.java.simpleName }
            .isSuccess
    }

    /** Drops the decrypted list; the next change reads the file again. */
    fun lock() {
        list = emptyList()
        loaded = false
    }

    /** Adds or replaces one entry. Null when nothing could be written. */
    fun add(entry: VaultEntry): VaultEntry? {
        if (!load()) return null
        val withId = if (entry.id.isBlank()) entry.copy(id = UUID.randomUUID().toString()) else entry
        val next = list.filterNot { it.id == withId.id } + withId
        return if (save(next)) withId else null
    }

    /** False only when the file could not be read or written. */
    fun remove(id: String): Boolean {
        if (!load()) return false
        if (list.none { it.id == id }) return true
        return save(list.filterNot { it.id == id })
    }

    /** Merges imported entries into what the file holds. -1 when nothing could be written. */
    fun merge(parsed: List<VaultEntry>): Int {
        if (!load()) return -1
        if (parsed.isEmpty()) return 0
        val next = (list + parsed.map { it.copy(id = UUID.randomUUID().toString()) })
            .distinctBy { it.username.lowercase() to it.host.lowercase() }
        return if (save(next)) parsed.size else -1
    }

    fun clear(): Boolean {
        val deleted = runCatching { storage.delete() }
            .onFailure { writeError = it.message ?: it::class.java.simpleName }
            .isSuccess
        if (!deleted) return false
        list = emptyList()
        loaded = true
        readError = null
        writeError = null
        return true
    }

    private fun save(next: List<VaultEntry>): Boolean =
        runCatching { storage.write(codec.encode(next)) }
            .onSuccess {
                list = next
                loaded = true
                writeError = null
            }
            .onFailure { writeError = it.message ?: it::class.java.simpleName }
            .isSuccess
}
