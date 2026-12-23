package com.eid.wedjat.engine

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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

    fun copy(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        val stamp = clipboard.primaryClipDescription?.timestamp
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
        }
    }
}
