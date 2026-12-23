package com.eid.wedjat.engine

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.eid.wedjat.core.PrefsFiles
import com.eid.wedjat.library.ClipboardPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Copies text and takes it back off the clipboard after the user's timeout.
 *
 * The clipboard is shared with every app on the phone, so a copied link is the one
 * piece of browser state that outlives the browser. The clear only fires when the
 * clipboard still holds what we put there: if the user copied something else in the
 * meantime, that is theirs and is left alone.
 */
class ClipboardGuard(
    private val context: Context,
    private val scope: CoroutineScope,
    private val timeoutSeconds: () -> Int,
) {

    private var pending: Job? = null

    private val prefs =
        context.applicationContext.getSharedPreferences(PrefsFiles.CLIPBOARD, Context.MODE_PRIVATE)

    fun copy(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText(label, text)
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            // Keeps the copied link out of the system's clipboard preview.
            clip.description.extras = android.os.PersistableBundle().apply {
                putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        clipboard.setPrimaryClip(clip)
        val stamp = clipboard.primaryClipDescription?.timestamp
        remember(text, stamp)
        pending?.cancel()
        val seconds = timeoutSeconds()
        if (!ClipboardPolicy.shouldClear(seconds)) return
        pending = scope.launch {
            delay(ClipboardPolicy.delayMillis(seconds))
            val current = clipboard.primaryClip
                ?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)
                ?.coerceToText(context)
                ?.toString()
            val currentStamp = clipboard.primaryClipDescription?.timestamp
            if (ClipboardPolicy.sameClip(text, current, stamp, currentStamp)) {
                runCatching { clipboard.clearPrimaryClip() }
            }
            forget()
        }
    }

    /**
     * The timer lives in the process, so killing the app used to leave the link on
     * the clipboard. The stamp and a hash of the text survive the process: on the
     * next start, if the clipboard still holds that exact copy, it is cleared.
     */
    private fun remember(text: String, stamp: Long?) {
        if (stamp == null) return
        prefs.edit()
            .putLong(KEY_STAMP, stamp)
            .putString(KEY_HASH, hash(text))
            .apply()
    }

    private fun forget() {
        prefs.edit().clear().apply()
    }

    /** Called at startup: clears a copy the app made and never got to remove. */
    fun clearLeftover() {
        val stamp = prefs.getLong(KEY_STAMP, -1L)
        val hash = prefs.getString(KEY_HASH, null) ?: return forget()
        if (stamp < 0L) return forget()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val currentStamp = clipboard.primaryClipDescription?.timestamp
        val current = clipboard.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()
        if (currentStamp == stamp && current != null && hash(current) == hash) {
            runCatching { clipboard.clearPrimaryClip() }
        }
        forget()
    }

    private fun hash(text: String): String =
        java.security.MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray())
            .joinToString("") { "%02x".format(it) }

    private companion object {
        const val KEY_STAMP = "clip_stamp"
        const val KEY_HASH = "clip_hash"
    }
}
