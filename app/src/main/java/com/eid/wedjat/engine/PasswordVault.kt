package com.eid.wedjat.engine

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import com.eid.wedjat.library.HostMatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** One saved login. The password never leaves the encrypted file in plain text. */
data class VaultEntry(
    val id: String,
    val title: String,
    val username: String,
    val password: String,
    val url: String = "",
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val host: String get() = url.substringAfter("://", url).substringBefore('/')
}

/**
 * The browser's own password store: local only, encrypted at rest.
 *
 * The key lives in the Android Keystore and never leaves it; the file holds one
 * AES-GCM blob (version byte, 12-byte nonce, ciphertext). Nothing here talks to a
 * server, and there is no cloud copy: a password saved here exists on this phone.
 */
class PasswordVault internal constructor(
    private val file: File,
    private val crypto: VaultCrypto,
) {

    constructor(context: Context) : this(
        file = File(context.filesDir, "vault.enc"),
        crypto = KeystoreVaultCrypto,
    )

    internal interface VaultCrypto {
        fun encrypt(plain: String): ByteArray
        fun decrypt(blob: ByteArray): String
    }

    private val ioLock = Any()

    private val _entries = MutableStateFlow<List<VaultEntry>>(emptyList())
    val entries: StateFlow<List<VaultEntry>> = _entries.asStateFlow()

    /** Set when the store could not be opened, so the UI can say so instead of lying. */
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var loaded = false

    suspend fun load() = withContext(Dispatchers.IO) {
        synchronized(ioLock) {
            if (loaded) return@withContext
            val list = readFromDiskLocked() ?: return@withContext
            _entries.value = list
            _error.value = null
            loaded = true
        }
    }

    /**
     * Reads the current entries from disk without mutating [loaded] or [_entries].
     * Returns an empty list when no vault file exists yet, or null if an existing file
     * could not be decrypted so callers never overwrite an unreadable vault.
     */
    private fun readFromDiskLocked(): List<VaultEntry>? {
        if (!file.exists()) return emptyList()
        return runCatching {
            val blob = file.readBytes()
            parse(crypto.decrypt(blob))
        }.onFailure { t ->
            runCatching { Log.e(TAG, "vault could not be opened", t) }
            _error.value = "الخزنة مش قادرة تتفتح: ${t.message ?: t::class.java.simpleName}"
        }.getOrNull()
    }

    /**
     * Current base list for a write: in-memory entries when unlocked, or freshly read
     * from disk when locked so a save after backgrounding never wipes earlier entries.
     */
    private fun currentEntriesForWriteLocked(): List<VaultEntry>? =
        if (loaded) _entries.value else readFromDiskLocked()

    /**
     * Drops every decrypted password and makes the next open read the file again.
     *
     * The lock is not only a screen: while the vault is locked nothing in the app
     * should still hold the passwords in clear text.
     */
    fun lock() {
        synchronized(ioLock) {
            _entries.value = emptyList()
            loaded = false
        }
    }

    fun search(query: String): List<VaultEntry> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return _entries.value
        return _entries.value.filter {
            it.title.lowercase().contains(needle) ||
                it.username.lowercase().contains(needle) ||
                it.host.lowercase().contains(needle)
        }
    }

    /** The entries that belong to a host, for filling a page. */
    fun forHost(host: String?): List<VaultEntry> = filterForHost(_entries.value, host)

    private fun filterForHost(list: List<VaultEntry>, host: String?): List<VaultEntry> {
        val clean = HostMatch.normalize(host) ?: return emptyList()
        return list.filter { entry ->
            val entryHost = HostMatch.normalize(entry.host) ?: return@filter false
            // A password saved for login.example.com belongs to that host only; a
            // password saved for example.com covers its subdomains.
            HostMatch.covers(clean, entryHost)
        }
    }

    suspend fun add(entry: VaultEntry): VaultEntry = withContext(Dispatchers.IO) {
        synchronized(ioLock) {
            val withId = if (entry.id.isBlank()) entry.copy(id = UUID.randomUUID().toString()) else entry
            val current = currentEntriesForWriteLocked() ?: return@withContext withId
            val next = current.filterNot { it.id == withId.id } + withId
            if (persist(next) && loaded) {
                _entries.value = next
            }
            withId
        }
    }

    /**
     * Inserts or updates a login for [host] + [username], safely preserving every other
     * saved entry even if the vault is currently locked in memory. Returns true if an
     * existing entry was updated, false if a new entry was added, or null on write failure.
     */
    suspend fun saveForHost(host: String, username: String, password: String): Boolean? =
        withContext(Dispatchers.IO) {
            synchronized(ioLock) {
                val current = currentEntriesForWriteLocked() ?: return@withContext null
                val existing = filterForHost(current, host)
                    .firstOrNull { it.username.equals(username, ignoreCase = true) }
                val updated = existing != null
                val entry = if (existing != null) {
                    existing.copy(password = password, updatedAt = System.currentTimeMillis())
                } else {
                    VaultEntry(
                        id = UUID.randomUUID().toString(),
                        title = host,
                        username = username,
                        password = password,
                        url = "https://$host",
                    )
                }
                val next = current.filterNot { it.id == entry.id } + entry
                if (!persist(next)) return@withContext null
                if (loaded) _entries.value = next
                updated
            }
        }

    suspend fun update(entry: VaultEntry) = add(entry)

    suspend fun remove(id: String) = withContext(Dispatchers.IO) {
        synchronized(ioLock) {
            val current = currentEntriesForWriteLocked() ?: return@withContext
            val next = current.filterNot { it.id == id }
            if (persist(next) && loaded) {
                _entries.value = next
            }
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        synchronized(ioLock) {
            runCatching { file.delete() }
            _entries.value = emptyList()
            _error.value = null
            loaded = true
        }
    }

    /* ---------------------------- import / export ---------------------------- */

    fun exportJson(): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put(
            "entries",
            JSONArray().apply {
                _entries.value.forEach { entry ->
                    put(
                        JSONObject()
                            .put("title", entry.title)
                            .put("username", entry.username)
                            .put("password", entry.password)
                            .put("url", entry.url)
                            .put("notes", entry.notes)
                            .put("updatedAt", entry.updatedAt),
                    )
                }
            },
        )
        return root.toString(2)
    }

    /** Chrome/Bitwarden-style CSV: name,url,username,password,notes. */
    fun exportCsv(): String {
        val header = "name,url,username,password,notes"
        val rows = _entries.value.map { entry ->
            listOf(entry.title, entry.url, entry.username, entry.password, entry.notes)
                .joinToString(",") { csvCell(it) }
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    /** Returns how many entries were added, or -1 when the text is neither JSON nor CSV. */
    suspend fun import(text: String): Int = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        val parsed = when {
            trimmed.startsWith("{") -> parseBackup(trimmed)
            trimmed.startsWith("[") -> parseArray(trimmed)
            else -> parseCsv(trimmed)
        } ?: return@withContext -1
        if (parsed.isEmpty()) return@withContext 0
        synchronized(ioLock) {
            val current = currentEntriesForWriteLocked() ?: return@withContext -1
            val merged = (current + parsed.map { it.copy(id = UUID.randomUUID().toString()) })
                .distinctBy { it.username.lowercase() to it.host.lowercase() }
            if (!persist(merged)) return@withContext -1
            if (loaded) _entries.value = merged
            parsed.size
        }
    }

    private fun parseBackup(text: String): List<VaultEntry>? = runCatching {
        parseArray(JSONObject(text).optJSONArray("entries")?.toString() ?: "[]")
    }.getOrNull()

    private fun parseArray(text: String): List<VaultEntry>? = runCatching {
        val array = JSONArray(text)
        (0 until array.length()).mapNotNull { index ->
            val o = array.optJSONObject(index) ?: return@mapNotNull null
            val username = o.optString("username")
            val password = o.optString("password")
            if (password.isBlank()) return@mapNotNull null
            VaultEntry(
                id = UUID.randomUUID().toString(),
                title = o.optString("title").ifBlank { o.optString("name") },
                username = username,
                password = password,
                url = o.optString("url"),
                notes = o.optString("notes"),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
            )
        }
    }.getOrNull()

    private fun parseCsv(text: String): List<VaultEntry>? {
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.size < 2) return null
        val header = splitCsv(lines.first()).map { it.lowercase() }
        val nameAt = header.indexOfFirst { it == "name" || it == "title" }
        val urlAt = header.indexOf("url")
        val userAt = header.indexOfFirst { it == "username" || it == "login" }
        val passAt = header.indexOf("password")
        if (passAt < 0) return null
        return lines.drop(1).mapNotNull { line ->
            val cells = splitCsv(line)
            val password = cells.getOrNull(passAt)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            VaultEntry(
                id = UUID.randomUUID().toString(),
                title = if (nameAt >= 0) cells.getOrNull(nameAt).orEmpty() else "",
                username = if (userAt >= 0) cells.getOrNull(userAt).orEmpty() else "",
                password = password,
                url = if (urlAt >= 0) cells.getOrNull(urlAt).orEmpty() else "",
            )
        }
    }

    private fun csvCell(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }

    private fun splitCsv(line: String): List<String> {
        val out = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var index = 0
        while (index < line.length) {
            val ch = line[index]
            when {
                ch == '"' && quoted && index + 1 < line.length && line[index + 1] == '"' -> {
                    cell.append('"')
                    index++
                }
                ch == '"' -> quoted = !quoted
                ch == ',' && !quoted -> {
                    out.add(cell.toString())
                    cell.clear()
                }
                else -> cell.append(ch)
            }
            index++
        }
        out.add(cell.toString())
        return out
    }

    /* ------------------------------- passwords ------------------------------- */

    fun generate(length: Int = 20, symbols: String = "!@#$%^&*-_=+?"): String {
        val letters = "abcdefghijkmnopqrstuvwxyz"
        val upper = "ABCDEFGHJKLMNPQRSTUVWXYZ"
        val digits = "23456789"
        val pool = letters + upper + digits + symbols
        val random = SecureRandom()
        val chars = mutableListOf(
            letters[random.nextInt(letters.length)],
            upper[random.nextInt(upper.length)],
            digits[random.nextInt(digits.length)],
        )
        if (symbols.isNotEmpty()) chars.add(symbols[random.nextInt(symbols.length)])
        while (chars.size < length.coerceIn(8, 128)) {
            chars.add(pool[random.nextInt(pool.length)])
        }
        chars.shuffle(random)
        return chars.joinToString("")
    }

    /* ------------------------------ persistence ------------------------------ */

    private fun parse(json: String): List<VaultEntry> = parseArray(json).orEmpty()

    private fun persist(entries: List<VaultEntry>): Boolean {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject()
                    .put("id", entry.id)
                    .put("title", entry.title)
                    .put("username", entry.username)
                    .put("password", entry.password)
                    .put("url", entry.url)
                    .put("notes", entry.notes)
                    .put("updatedAt", entry.updatedAt),
            )
        }
        return runCatching {
            val encrypted = crypto.encrypt(array.toString())
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeBytes(encrypted)
            if (!tmp.renameTo(file)) {
                // Fallback if renameTo fails on an existing destination.
                file.writeBytes(encrypted)
                tmp.delete()
            }
            true
        }.onFailure {
            Log.e(TAG, "vault write failed", it)
            _error.value = "فشل حفظ الخزنة: ${it.message ?: it::class.java.simpleName}"
        }.getOrDefault(false)
    }

    private object KeystoreVaultCrypto : VaultCrypto {
        override fun encrypt(plain: String): ByteArray {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey())
            val iv = cipher.iv
            val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            return byteArrayOf(VERSION) + iv + body
        }

        override fun decrypt(blob: ByteArray): String {
            require(blob.size > 1 + IV_BYTES) { "vault file is too short" }
            require(blob[0] == VERSION) { "unknown vault version ${blob[0]}" }
            val iv = blob.copyOfRange(1, 1 + IV_BYTES)
            val body = blob.copyOfRange(1 + IV_BYTES, blob.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
            return String(cipher.doFinal(body), Charsets.UTF_8)
        }

        /** The key never leaves the Keystore: it is created there and only referenced here. */
        private fun secretKey(): SecretKey {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            (keyStore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            generator.init(
                KeyGenParameterSpec.Builder(
                    ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            return generator.generateKey()
        }
    }

    companion object {
        private const val TAG = "Wedjat"
        private const val ALIAS = "wedjat_vault_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_BYTES = 12
        private const val VERSION: Byte = 1
    }
}
