package com.eid.wedjat.engine

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Base64
import android.util.Log
import com.eid.wedjat.core.PrefsFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * The full backup: one file, encrypted with a password the owner picks.
 *
 * What goes in: every preference file the app keeps (settings, bookmarks, reading
 * list, start-page shortcuts, engines, per-site permissions, language, tabs), and the
 * engine's own cookies and history databases when they exist.
 *
 * What does not go in: the password vault. Its key lives in the Android Keystore of
 * this phone, so a copied vault file would open on no other device. The manifest says
 * so in `skipped`, and the restore screen reports zero passwords instead of promising
 * passwords it never carried.
 *
 * The backup describes itself: `manifest` lists what went in, what was skipped and why,
 * so nobody has to guess whether history or cookies made it.
 *
 * Format: "WJBK1" + 16-byte salt + 12-byte IV + AES-256-GCM ciphertext.
 * PBKDF2-HMAC-SHA256, 150k rounds. Nothing leaves the phone.
 */
object BackupManager {

    private const val TAG = "Wedjat"
    private const val MAGIC = "WJBK1"
    private const val ITERATIONS = 150_000
    private const val SALT = 16
    private const val IV = 12
    private const val FILE_BUDGET = 40L * 1024 * 1024
    const val MIN_PASSWORD = 12

    /**
     * Every preference file the browser writes, so a restore brings the whole app back.
     *
     * The names live in [PrefsFiles], next to the stores they name: adding a store
     * there is what puts it in a backup, and `PrefsFilesTest` fails when one the app
     * writes is missing.
     */
    private val PREFS = PrefsFiles.BACKED_UP

    /** Engine databases worth carrying. Cookies are the session logins; places is history. */
    private val ENGINE_DBS = listOf("cookies.sqlite" to true, "places.sqlite" to false)
    private val ALLOWED_ENGINE_FILES = ENGINE_DBS.map { it.first }.toSet()

    data class Summary(val prefs: Int, val vault: Int, val files: Int, val needsRestart: Boolean)

    data class Section(val name: String, val detail: String)

    /** What a backup file says about itself, read back without touching any data. */
    data class Report(
        val created: Long,
        val schema: Int,
        val prefs: Int,
        val vault: Int,
        val included: List<String>,
        val skipped: List<String>,
    )

    sealed interface Outcome {
        data class Ok(val summary: Summary) : Outcome
        data class Failed(val reason: Reason) : Outcome
    }

    sealed interface Check {
        data class Ok(val report: Report) : Check
        data class Failed(val reason: Reason) : Check
    }

    enum class Reason { BAD_PASSWORD, NOT_A_BACKUP, IO }

    suspend fun export(
        context: Context,
        password: String,
    ): ByteArray = withContext(Dispatchers.IO) {
        require(password.length >= MIN_PASSWORD) { "short password" }
        val included = JSONArray()
        val skipped = JSONArray()

        val payload = JSONObject()
        payload.put("format", "wedjat-backup")
        payload.put("schema", 1)
        payload.put("created", System.currentTimeMillis())

        val prefs = readPrefs(context)
        payload.put("prefs", prefs)
        included.put(JSONObject().put("section", "prefs").put("files", prefs.length()))

        // 0.3.x has no password vault yet; the section stays in the format so a
        // backup made here still imports cleanly in 0.4.0.
        payload.put("vault", JSONArray())
        skipped.put(
            JSONObject().put("section", "vault").put("file", "vault")
                .put("reason", "the vault is not carried in a backup"),
        )

        val files = JSONObject()
        for ((name, required) in ENGINE_DBS) {
            val found = findEngineDb(context, name)
            if (found == null) {
                skipped.put(
                    JSONObject().put("section", "engine").put("file", name)
                        .put("reason", "not present in the engine profile"),
                )
                continue
            }
            val snapshot = snapshotDb(context, found)
            if (snapshot == null) {
                skipped.put(
                    JSONObject().put("section", "engine").put("file", name)
                        .put("reason", if (required) "engine busy, could not snapshot" else "could not snapshot"),
                )
                continue
            }
            files.put(relative(context, found), Base64.encodeToString(snapshot, Base64.NO_WRAP))
            included.put(
                JSONObject().put("section", "engine").put("file", name)
                    .put("bytes", snapshot.size).put("method", "VACUUM INTO"),
            )
        }
        payload.put("files", files)
        payload.put(
            "manifest",
            JSONObject()
                .put("schema", 1)
                .put("included", included)
                .put("skipped", skipped)
                .put("note", "history and cookies are engine databases, copied by VACUUM INTO"),
        )
        encrypt(payload.toString().toByteArray(Charsets.UTF_8), password)
    }

    suspend fun import(
        context: Context,
        password: String,
        bytes: ByteArray,
    ): Outcome = withContext(Dispatchers.IO) {
        val payload = open(bytes, password) ?: return@withContext failure(bytes)
        runCatching {
            val prefs = writePrefs(context, payload.optJSONObject("prefs"))
            val vaultCount = 0
            val files = writeEngineFiles(context, payload.optJSONObject("files"))
            Outcome.Ok(Summary(prefs, vaultCount, files, files > 0 || prefs > 0))
        }.getOrElse {
            Log.w(TAG, "restore failed", it)
            Outcome.Failed(Reason.IO)
        }
    }

    /** Reads the file and says what is inside it, without changing anything. */
    suspend fun verify(password: String, bytes: ByteArray): Check = withContext(Dispatchers.IO) {
        val payload = open(bytes, password) ?: return@withContext when (failure(bytes)) {
            is Outcome.Failed -> Check.Failed((failure(bytes) as Outcome.Failed).reason)
            else -> Check.Failed(Reason.NOT_A_BACKUP)
        }
        val manifest = payload.optJSONObject("manifest")
        val included = (0 until (manifest?.optJSONArray("included")?.length() ?: 0)).mapNotNull { index ->
            val item = manifest?.optJSONArray("included")?.optJSONObject(index) ?: return@mapNotNull null
            val section = item.optString("section")
            val file = item.optString("file")
            if (file.isNotBlank()) "$section/$file" else "$section (${item.optInt("files", item.optInt("entries"))})"
        }
        val skipped = (0 until (manifest?.optJSONArray("skipped")?.length() ?: 0)).mapNotNull { index ->
            val item = manifest?.optJSONArray("skipped")?.optJSONObject(index) ?: return@mapNotNull null
            "${item.optString("file")}: ${item.optString("reason")}"
        }
        val prefs = payload.optJSONObject("prefs")?.length() ?: 0
        val vault = payload.optJSONArray("vault")?.length() ?: 0
        if (prefs == 0 && vault == 0) return@withContext Check.Failed(Reason.NOT_A_BACKUP)
        Check.Ok(
            Report(
                created = payload.optLong("created"),
                schema = payload.optInt("schema", 1),
                prefs = prefs,
                vault = vault,
                included = included,
                skipped = skipped,
            ),
        )
    }

    private fun open(bytes: ByteArray, password: String): JSONObject? {
        val plain = runCatching { decrypt(bytes, password) }.getOrNull() ?: return null
        val payload = runCatching { JSONObject(String(plain, Charsets.UTF_8)) }.getOrNull() ?: return null
        return if (payload.optString("format") == "wedjat-backup") payload else null
    }

    private fun failure(bytes: ByteArray): Outcome =
        if (looksEncrypted(bytes)) Outcome.Failed(Reason.BAD_PASSWORD) else Outcome.Failed(Reason.NOT_A_BACKUP)

    /* ------------------------------ preferences ----------------------------- */

    private fun readPrefs(context: Context): JSONObject {
        val out = JSONObject()
        for (name in PREFS) {
            val all = runCatching {
                context.getSharedPreferences(name, Context.MODE_PRIVATE).all
            }.getOrNull() ?: continue
            if (all.isEmpty()) continue
            val file = JSONObject()
            for ((key, value) in all) {
                val cell = encode(value) ?: continue
                file.put(key, cell)
            }
            out.put(name, file)
        }
        return out
    }

    private fun encode(value: Any?): JSONObject? = when (value) {
        is Boolean -> JSONObject().put("t", "b").put("v", value)
        is Int -> JSONObject().put("t", "i").put("v", value)
        is Long -> JSONObject().put("t", "l").put("v", value)
        is Float -> JSONObject().put("t", "f").put("v", value.toDouble())
        is String -> JSONObject().put("t", "s").put("v", value)
        is Set<*> -> JSONObject().put("t", "ss").put("v", JSONArray(value.map { it.toString() }))
        else -> null
    }

    private fun writePrefs(context: Context, prefs: JSONObject?): Int {
        if (prefs == null) return 0
        var count = 0
        for (name in prefs.keys()) {
            if (name !in PREFS) continue
            val file = prefs.optJSONObject(name) ?: continue
            val editor = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
            for (key in file.keys()) {
                val cell = file.optJSONObject(key) ?: continue
                when (cell.optString("t")) {
                    "b" -> editor.putBoolean(key, cell.optBoolean("v"))
                    "i" -> editor.putInt(key, cell.optInt("v"))
                    "l" -> editor.putLong(key, cell.optLong("v"))
                    "f" -> editor.putFloat(key, cell.optDouble("v").toFloat())
                    "s" -> editor.putString(key, cell.optString("v"))
                    "ss" -> {
                        val array = cell.optJSONArray("v") ?: JSONArray()
                        val set = (0 until array.length()).map { array.optString(it) }.toSet()
                        editor.putStringSet(key, set)
                    }
                }
                count++
            }
            editor.commit()
        }
        return count
    }

    /* ------------------------------ engine files ---------------------------- */

    private fun findEngineDb(context: Context, name: String): File? = runCatching {
        context.filesDir.walkTopDown().maxDepth(6)
            .firstOrNull { it.isFile && it.name == name && it.length() > 0 }
    }.getOrNull()

    /**
     * A raw copy of a live SQLite file can miss the write-ahead log and come back
     * broken. VACUUM INTO asks SQLite for a consistent snapshot instead.
     */
    private fun snapshotDb(context: Context, source: File): ByteArray? {
        val target = File(context.cacheDir, "backup-${source.name}")
        runCatching { if (target.exists()) target.delete() }
        val ok = runCatching {
            val db = SQLiteDatabase.openDatabase(
                source.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY,
            )
            try {
                db.execSQL("VACUUM INTO '${target.absolutePath.replace("'", "''")}'")
            } finally {
                db.close()
            }
        }.isSuccess
        if (!ok || !target.exists() || target.length() == 0L) {
            runCatching { target.delete() }
            return null
        }
        val bytes = runCatching { target.readBytes() }.getOrNull()
        runCatching { target.delete() }
        if (bytes == null || bytes.size > FILE_BUDGET) return null
        return bytes
    }

    private fun writeEngineFiles(context: Context, files: JSONObject?): Int {
        if (files == null) return 0
        var count = 0
        val root = context.filesDir
        for (path in files.keys()) {
            val target = safeEngineTarget(root, path) ?: continue
            val bytes = runCatching {
                Base64.decode(files.optString(path), Base64.NO_WRAP)
            }.getOrNull() ?: continue
            if (bytes.size > FILE_BUDGET) continue
            runCatching {
                writeSqliteAtomically(target, bytes)
                count++
            }.onFailure { Log.w(TAG, "restore $path failed", it) }
        }
        return count
    }

    /**
     * Resolves an engine database path strictly inside [root] and limited to the
     * known Gecko SQLite databases so a crafted backup cannot overwrite unrelated
     * app files (such as `vault.enc`) or escape `filesDir`.
     */
    internal fun safeEngineTarget(root: File, relativePath: String): File? {
        val trimmed = relativePath.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("/") || trimmed.startsWith("\\") || trimmed.contains('\\')) {
            return null
        }
        val segments = trimmed.split('/')
        if (segments.any { it.isEmpty() || it == "." || it == ".." }) return null
        if (segments.last() !in ALLOWED_ENGINE_FILES) return null
        val rootCanonical = runCatching { root.canonicalPath }.getOrNull() ?: return null
        val target = File(root, trimmed)
        val targetCanonical = runCatching { target.canonicalPath }.getOrNull() ?: return null
        if (!targetCanonical.startsWith(rootCanonical + File.separator)) return null
        return target
    }

    /**
     * Deletes stale SQLite WAL/SHM/journal sidecars before replacing the database file,
     * preventing SQLite from replaying an old write-ahead log over the restored snapshot.
     */
    internal fun writeSqliteAtomically(target: File, bytes: ByteArray) {
        val parent = target.parentFile ?: error("missing parent for ${target.path}")
        parent.mkdirs()
        listOf("-wal", "-shm", "-journal").forEach { suffix ->
            File(parent, "${target.name}$suffix").delete()
        }
        val tmp = File(parent, "${target.name}.tmp")
        try {
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(target)) {
                target.writeBytes(bytes)
            }
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    private fun relative(context: Context, file: File): String =
        file.absolutePath.removePrefix(context.filesDir.absolutePath).trimStart('/')

    /* -------------------------------- crypto -------------------------------- */

    private fun encrypt(plain: ByteArray, password: String): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(SALT).also(random::nextBytes)
        val iv = ByteArray(IV).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        val body = cipher.doFinal(plain)
        return MAGIC.toByteArray(Charsets.UTF_8) + salt + iv + body
    }

    private fun decrypt(blob: ByteArray, password: String): ByteArray {
        require(blob.size > MAGIC.length + SALT + IV) { "short" }
        require(String(blob, 0, MAGIC.length, Charsets.UTF_8) == MAGIC) { "magic" }
        val salt = blob.copyOfRange(MAGIC.length, MAGIC.length + SALT)
        val iv = blob.copyOfRange(MAGIC.length + SALT, MAGIC.length + SALT + IV)
        val body = blob.copyOfRange(MAGIC.length + SALT + IV, blob.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        return cipher.doFinal(body)
    }

    private fun looksEncrypted(blob: ByteArray): Boolean =
        blob.size > MAGIC.length + SALT + IV &&
            String(blob, 0, MAGIC.length, Charsets.UTF_8) == MAGIC

    private fun key(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    fun fileName(): String {
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US)
            .format(java.util.Date())
        return "wedjat-backup-$stamp.wjbk"
    }
}
