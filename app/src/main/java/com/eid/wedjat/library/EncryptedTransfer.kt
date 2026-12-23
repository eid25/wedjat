package com.eid.wedjat.library

import org.json.JSONObject
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Passphrase-authenticated AES-256-GCM encryption for:
 *  - #45 Send tab to another device (encrypted token + receive approval)
 *  - #46 Optional encrypted sync package (tabs, bookmarks, history)
 *  - #47 Encrypted backup / export-import
 *
 * Format: `WEDJAT1:<base64(salt[16] || iv[12] || ciphertext+tag)>`
 */
object EncryptedTransfer {

    private const val PREFIX = "WEDJAT1:"
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val TAG_BITS = 128
    private const val ITERATIONS = 100_000
    private val rng = SecureRandom()

    fun encrypt(plaintext: String, passphrase: String): String {
        require(passphrase.length >= 4) { "Passphrase must be at least 4 characters" }
        val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { rng.nextBytes(it) }
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val ct = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val out = ByteArray(SALT_LEN + IV_LEN + ct.size)
        System.arraycopy(salt, 0, out, 0, SALT_LEN)
        System.arraycopy(iv, 0, out, SALT_LEN, IV_LEN)
        System.arraycopy(ct, 0, out, SALT_LEN + IV_LEN, ct.size)
        return PREFIX + Base64.getEncoder().encodeToString(out)
    }

    /** Returns decrypted UTF-8 text, or null on wrong passphrase or corrupted payload. */
    fun decrypt(token: String, passphrase: String): String? {
        val trimmed = token.trim()
        if (!trimmed.startsWith(PREFIX) || passphrase.isEmpty()) return null
        return runCatching {
            val raw = Base64.getDecoder().decode(trimmed.removePrefix(PREFIX))
            if (raw.size <= SALT_LEN + IV_LEN + 16) return null
            val salt = raw.copyOfRange(0, SALT_LEN)
            val iv = raw.copyOfRange(SALT_LEN, SALT_LEN + IV_LEN)
            val ct = raw.copyOfRange(SALT_LEN + IV_LEN, raw.size)
            val key = deriveKey(passphrase, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        }.getOrNull()
    }

    fun isEncryptedToken(text: String?): Boolean =
        text?.trim()?.startsWith(PREFIX) == true

    data class TabTransferPayload(
        val url: String,
        val title: String,
        val sentAt: Long,
    )

    fun encodeTabTransfer(url: String, title: String, passphrase: String, nowMs: Long = System.currentTimeMillis()): String {
        val json = JSONObject()
            .put("type", "tab")
            .put("url", url)
            .put("title", title)
            .put("sentAt", nowMs)
            .toString()
        return encrypt(json, passphrase)
    }

    fun decodeTabTransfer(token: String, passphrase: String): TabTransferPayload? {
        val plain = decrypt(token, passphrase) ?: return null
        return runCatching {
            val obj = JSONObject(plain)
            if (obj.optString("type") != "tab") return null
            val url = obj.optString("url").trim()
            if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return null
            TabTransferPayload(
                url = url,
                title = obj.optString("title").ifBlank { url },
                sentAt = obj.optLong("sentAt", 0L),
            )
        }.getOrNull()
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }
}
