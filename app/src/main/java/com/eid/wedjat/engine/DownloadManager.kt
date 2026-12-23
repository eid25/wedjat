package com.eid.wedjat.engine

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.WebResponse
import java.util.concurrent.atomic.AtomicInteger

/**
 * GeckoView hands downloads over through ContentDelegate.onExternalResponse; the app
 * writes the stream and tells the user when it is done.
 */
class DownloadManager(
    private val context: Context,
    private val scope: CoroutineScope,
) {

    private val ids = AtomicInteger(1000)

    fun handle(uri: String, response: WebResponse) {
        val name = filename(uri, response)
        val mime = header(response, "content-type")?.substringBefore(';')?.trim()
        val body = response.body ?: return
        val id = ids.incrementAndGet()
        Log.i(TAG, "download start: $name ($mime)")
        scope.launch(Dispatchers.IO) {
            var saved: Uri? = null
            val ok = runCatching {
                saved = writeToDownloads(name, mime, body)
            }.onFailure { Log.e(TAG, "download failed: $name", it) }.isSuccess
            body.closeQuietly()
            withContext(Dispatchers.Main) {
                Notifications.downloadFinished(context, id, name, saved, failed = !ok)
            }
        }
    }

    private fun writeToDownloads(name: String, mime: String?, body: java.io.InputStream): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mime ?: "application/octet-stream")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values)
            ?: throw IllegalStateException("MediaStore رفض الملف")
        resolver.openOutputStream(uri)?.use { out ->
            body.copyTo(out, 64 * 1024)
        } ?: throw IllegalStateException("مش قادر أكتب الملف")
        values.clear()
        values.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        Log.i(TAG, "download saved: $uri")
        return uri
    }

    private fun header(response: WebResponse, name: String): String? =
        response.headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    private fun filename(uri: String, response: WebResponse): String {
        val disposition = header(response, "content-disposition")
        val fromHeader = disposition
            ?.substringAfter("filename=", "")
            ?.trim('"', ' ')
            ?.takeIf { it.isNotBlank() }
        if (fromHeader != null) return fromHeader
        val last = uri.substringBefore('?').substringAfterLast('/')
        return last.ifBlank { "download-${System.currentTimeMillis()}" }
    }

    private fun java.io.InputStream.closeQuietly() {
        runCatching { close() }
    }

    companion object {
        private const val TAG = "Wedjat"
    }
}
