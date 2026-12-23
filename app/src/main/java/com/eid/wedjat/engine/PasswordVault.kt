package com.eid.wedjat.engine

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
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
 *
 * Every change goes through [VaultBook], which reads the file before it writes. That
 * is what stops a locked vault (an empty list in memory) from overwriting the file,
 * and the file itself is replaced in one step so a half-written vault cannot exist.
 */
class PasswordVault(private val context: Context) {

    private val file = File(context.filesDir, "vault.enc")

    private val _entries = MutableStateFlow<List<VaultEntry>>(emptyList())
    val entries: StateFlow<List<VaultEntry>> = _entries.asStateFlow()

    /** Set when the store could not be opened or written, so the UI can say so. */
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val book = VaultBook(
        storage = object : VaultBook.Storage {
            override fun exists(): Boolean = file.exists()

            override fun read(): String = decrypt(file.readBytes())

            override fun write(text: String) = writeAtomically(encrypt(text))

            override fun delete() {
                if (file.exists() && !file.delete()) throw IOException("vault file could not be removed")
            }
        },
        codec = object : VaultBook.Codec {
            override fun encode(entries: List<VaultEntry>): String = encodeStore(entries)

            override fun decode(text: String): List<VaultEntry> = parse(text)
        },
    )

    suspend fun load() = withContext(Dispatchers.IO) {
        book.load()
        publish()
    }

    /**
     * Drops every decrypted password and makes the next change read the file again.
     *
     * The lock is not only a screen: while the vault is locked nothing in the app
     * should still hold the passwords in clear text.
     */
    fun lock() {
        book.lock()
        _entries.value = emptyList()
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
    fun forHost(host: String?): List<VaultEntry> {
        val clean = PrivacySettings.normalizeHost(host) ?: return emptyList()
        return _entries.value.filter { entry ->
            val entryHost = PrivacySettings.normalizeHost(entry.host) ?: return@filter false
            // A password saved for login.example.com belongs to that host only; a
            // password saved for example.com covers its subdomains.
            PrivacySettings.matches(clean, entryHost)
        }
    }

    /** Saves a login. Null means nothing was written and the old file is untouched. */
    suspend fun add(entry: VaultEntry): VaultEntry? = withContext(Dispatchers.IO) {
        book.add(entry).also { publish() }
    }

    suspend fun update(entry: VaultEntry): VaultEntry? = add(entry)

    suspend fun remove(id: String): Boolean = withContext(Dispatchers.IO) {
        book.remove(id).also { publish() }
    }

    suspend fun clear(): Boolean = withContext(Dispatchers.IO) {
        book.clear().also { publish() }
    }

    /* ---------------------------- import / export ---------------------------- */

    /** The export text, or null when the file could not be read (a locked vault reads it now). */
    suspend fun exportJson(): String? = withContext(Dispatchers.IO) {
        if (!book.load()) {
            publish()
            return@withContext null
        }
        publish()
        encodeExport(_entries.value)
    }

    /** Chrome/Bitwarden-style CSV, or null when the file could not be read. */
    suspend fun exportCsv(): String? = withContext(Dispatchers.IO) {
        if (!book.load()) {
            publish()
            return@withContext null
        }
        publish()
        val header = "name,url,username,password,notes"
        val rows = _entries.value.map { entry ->
            listOf(entry.title, entry.url, entry.username, entry.password, entry.notes)
                .joinToString(",") { csvCell(it) }
        }
        (listOf(header) + rows).joinToString("\n")
    }

    /** Returns how many entries were added, or -1 when the text is neither JSON nor CSV. */
    suspend fun import(text: String): Int = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        val parsed = when {
            trimmed.startsWith("{") -> parseBackup(trimmed)
            trimmed.startsWith("[") -> parseArray(trimmed)
            else -> parseCsv(trimmed)
        } ?: return@withContext -1
        book.merge(parsed).also { publish() }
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

    /** Copies the book's state into the flows the screens read. */
    private fun publish() {
        _entries.value = book.entries
        _error.value = when {
            book.error != null -> "الخزنة مش قادرة تتفتح: ${book.error}"
            book.saveError != null -> "الخزنة مش قادرة تتكتب: ${book.saveError}"
            else -> null
        }
    }

    private fun parse(json: String): List<VaultEntry> = parseArray(json).orEmpty()

    private fun encodeStore(entries: List<VaultEntry>): String {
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
        return array.toString()
    }

    private fun encodeExport(entries: List<VaultEntry>): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put(
            "entries",
            JSONArray().apply {
                entries.forEach { entry ->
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

    /**
     * Replaces the vault file in one step.
     *
     * The encrypted bytes go to a temporary file beside it, are flushed to the disk,
     * and only then take the file's place. A write that dies halfway leaves the old
     * vault exactly as it was; 0.6.1 wrote straight over it.
     */
    private fun writeAtomically(bytes: ByteArray) {
        val directory = file.parentFile ?: throw IOException("vault has no directory")
        val temp = File.createTempFile("vault", ".tmp", directory)
        try {
            FileOutputStream(temp).use { out ->
                out.write(bytes)
                out.flush()
                out.fd.sync()
            }
            try {
                Files.move(
                    temp.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (unsupported: AtomicMoveNotSupportedException) {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    private fun encrypt(plain: String): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return byteArrayOf(VERSION) + iv + body
    }

    private fun decrypt(blob: ByteArray): String {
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

    companion object {
        private const val TAG = "Wedjat"
        private const val ALIAS = "wedjat_vault_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_BYTES = 12
        private const val VERSION: Byte = 1
    }
}
