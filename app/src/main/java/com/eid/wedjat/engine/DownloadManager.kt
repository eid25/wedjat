package com.eid.wedjat.engine

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Environment
import android.os.IBinder
import android.provider.MediaStore
import android.util.Log
import com.eid.wedjat.core.DownloadText
import com.eid.wedjat.core.UiLang
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import org.mozilla.geckoview.WebResponse
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

enum class DownloadState { RUNNING, PAUSED, DONE, FAILED, CANCELED }

/**
 * One file the app is fetching, has fetched, or stopped fetching.
 *
 * Everything the downloads screen and the notification need lives here so the
 * screen never has to reach into the transfer itself.
 */
data class DownloadItem(
    val id: String,
    val name: String,
    val url: String,
    val mime: String?,
    val state: DownloadState,
    val kind: Kind = Kind.FILE,
    val bytes: Long = 0,
    val total: Long = -1,
    val error: String? = null,
    val savedUri: String? = null,
    val referer: String? = null,
    val etag: String? = null,
    val lastModified: String? = null,
    val startedAt: Long = System.currentTimeMillis(),
    val endedAt: Long? = null,
) {
    /** 0..100, or -1 while the server has not told us the size. */
    val percent: Int
        get() = if (total > 0) ((bytes * 100) / total).toInt().coerceIn(0, 100) else -1

    val host: String get() = url.substringAfter("://").substringBefore('/').ifBlank { url }

    enum class Kind { FILE, PAGE, PDF }
}

/**
 * The app's own download manager.
 *
 * GeckoView hands a download over through `ContentDelegate.onExternalResponse`;
 * from there this class owns the transfer: staging the bytes in app storage,
 * reporting progress to the foreground service, publishing into the public
 * Downloads collection when the file is complete, and keeping enough state to
 * continue an interrupted transfer with an HTTP range request.
 *
 * The staging file is what makes resume possible: a partial download is a real
 * file on disk, so a dropped connection, a paused job or a process restart can
 * all continue from where they stopped instead of starting over.
 */
class DownloadManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val companion: CompanionBridge? = null,
) {

    /**
     * Called when a response is a PDF that should be shown instead of saved.
     * Wired to "open this URL in a tab" by whoever builds the container; while it
     * is null PDFs are simply downloaded.
     */
    var onOpenInBrowser: ((String) -> Unit)? = null

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var lang: UiLang = UiLang.of(prefs.getString(KEY_LANG, null))
        set(value) {
            field = value
            prefs.edit().putString(KEY_LANG, value.name.lowercase(Locale.ROOT)).apply()
            Notifications.ensureChannels(context, value)
        }

    private val _items = MutableStateFlow<List<DownloadItem>>(emptyList())
    val items: StateFlow<List<DownloadItem>> = _items.asStateFlow()

    private val _folder = MutableStateFlow(prefs.getString(KEY_FOLDER, null) ?: DEFAULT_FOLDER)
    val folder: StateFlow<String> = _folder.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val staging = File(context.filesDir, "downloads").apply { mkdirs() }
    private val jobs = mutableMapOf<String, Job>()
    private val paused = mutableSetOf<String>()
    private val seq = AtomicLong(prefs.getLong(KEY_SEQ, 1L))
    private val pageTools = PageTools(companion)

    init {
        Notifications.ensureChannels(context, lang)
        restore()
        DownloadService.callbacks = object : DownloadService.Callbacks {
            override fun onCancel(id: String) = cancel(id)
        }
    }

    /* ------------------------------ public API ------------------------------ */

    /**
     * Entry point for GeckoView downloads. Keeps the shape TabManager already
     * calls: `downloads.handle(response.uri.orEmpty(), response)`.
     */
    fun handle(uri: String, response: WebResponse) {
        val body = response.body ?: return
        val mime = header(response, "content-type")?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
        val disposition = header(response, "content-disposition").orEmpty()
        val attachment = disposition.contains("attachment", ignoreCase = true)

        if (mime == MIME_PDF && !attachment && onOpenInBrowser != null) {
            runCatching { body.close() }
            notice(DownloadText.of(lang).pdfOpened)
            onOpenInBrowser?.invoke(uri)
            return
        }

        val item = newItem(
            name = filename(uri, response),
            url = uri,
            mime = mime,
            kind = if (mime == MIME_PDF) DownloadItem.Kind.PDF else DownloadItem.Kind.FILE,
            referer = header(response, "referer"),
            etag = header(response, "etag"),
            lastModified = header(response, "last-modified"),
        )
        val total = header(response, "content-length")?.toLongOrNull() ?: -1L
        launch(item, 0L) { Opened(body, 0L, total) }
    }

    /** Queue a plain URL (page image, video file, link). */
    fun enqueue(url: String, name: String? = null, referer: String? = null, mime: String? = null) {
        val clean = url.trim()
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            notice(DownloadText.of(lang).badUrl)
            return
        }
        val item = newItem(name ?: nameFromUrl(clean), clean, mime, DownloadItem.Kind.FILE, referer = referer)
        launch(item, 0L) { httpGet(clean, referer, 0L, null, null) }
    }

    fun pause(id: String) {
        val item = item(id) ?: return
        if (item.state != DownloadState.RUNNING) return
        paused += id
        jobs[id]?.cancel()
    }

    fun cancel(id: String) {
        paused -= id
        jobs[id]?.cancel()
        File(staging, "$id.part").delete()
        val item = item(id) ?: return
        if (item.state == DownloadState.RUNNING || item.state == DownloadState.PAUSED) {
            update(item.copy(state = DownloadState.CANCELED, endedAt = System.currentTimeMillis()))
            persist()
        }
    }

    fun resume(id: String) {
        val item = item(id) ?: return
        if (item.state == DownloadState.RUNNING || item.state == DownloadState.DONE) return
        val part = File(staging, "$id.part")
        val offset = if (part.exists()) part.length() else 0L
        val copy = DownloadText.of(lang)
        DownloadService.start(context, copy.downloads, item.name, if (item.total > 0) item.percent else -1, item.total <= 0, id, lang)
        launch(item, offset) { httpGet(item.url, item.referer, offset, item.etag, item.lastModified) }
    }

    fun remove(id: String) {
        cancel(id)
        val item = item(id)
        item?.savedUri?.let { uri -> runCatching { context.contentResolver.delete(Uri.parse(uri), null, null) } }
        _items.update { list -> list.filterNot { it.id == id } }
        Notifications.cancel(context, notificationId(id))
        persist()
    }

    fun clearFinished() {
        val done = _items.value.filter { it.state == DownloadState.DONE || it.state == DownloadState.CANCELED }
        _items.update { list -> list.filterNot { it.state == DownloadState.DONE || it.state == DownloadState.CANCELED } }
        done.forEach { Notifications.cancel(context, notificationId(it.id)) }
        persist()
    }

    fun clearMessage() {
        _message.value = null
    }

    fun openIntent(id: String): Intent? {
        val item = item(id) ?: return null
        val uri = item.savedUri?.let(Uri::parse) ?: return null
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, item.mime ?: context.contentResolver.getType(uri) ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun shareIntent(id: String): Intent? = item(id)?.let { shareIntent(it) }

    /** Re-open the original URL in a browser tab (used for pages and PDFs). */
    fun openInBrowser(id: String) {
        val item = item(id) ?: return
        onOpenInBrowser?.invoke(item.url)
    }

    fun setFolder(name: String) {
        val clean = name.trim().trim('/').ifBlank { DEFAULT_FOLDER }.replace('/', '_')
        prefs.edit().putString(KEY_FOLDER, clean).apply()
        _folder.value = clean
        notice("${DownloadText.of(lang).folderSaved} $clean")
    }

    /** Render the open page to a PDF and save it. */
    fun savePageAsPdf(session: GeckoSession, pageUrl: String) {
        scope.launch(Dispatchers.Main) {
            val copy = DownloadText.of(lang)
            notice(copy.pdfStarted)
            val item = newItem("${slugOf("", pageUrl)}.pdf", pageUrl, MIME_PDF, DownloadItem.Kind.PDF)
            DownloadService.start(context, copy.downloads, copy.pdfStarted, -1, true, item.id, lang)
            val part = File(staging, "${item.id}.part")
            try {
                val stream = session.saveAsPdf().await()
                    ?: throw IllegalStateException("GeckoView returned no PDF")
                withContext(Dispatchers.IO) {
                    stream.use { input -> part.outputStream().use { out -> input.copyTo(out, BUFFER) } }
                }
                complete(item.id, part)
            } catch (t: Throwable) {
                Log.e(TAG, "pdf save failed", t)
                part.delete()
                markStopped(item.id, DownloadState.FAILED, t.message ?: t::class.java.simpleName)
            } finally {
                DownloadService.stopIfIdle(context, runningCount())
            }
        }
    }

    /** Save the page itself plus its images and stylesheets, readable offline. */
    fun savePageOffline(session: GeckoSession, pageUrl: String) {
        scope.launch(Dispatchers.Main) {
            val copy = DownloadText.of(lang)
            notice(copy.offlineStarted)
            val inventory = pageTools.collect(session)
            if (inventory == null) {
                notice(copy.pageToolsMissing)
                return@launch
            }
            val slug = slugOf(inventory.title, inventory.pageUrl.ifBlank { pageUrl })
            val item = newItem("$slug.html", inventory.pageUrl.ifBlank { pageUrl }, "text/html", DownloadItem.Kind.PAGE)
            DownloadService.start(context, copy.downloads, copy.offlineStarted, -1, true, item.id, lang)
            withContext(Dispatchers.IO) {
                try {
                    writeOfflinePage(item, inventory, slug)
                    notice(copy.offlineSaved)
                } catch (t: Throwable) {
                    Log.e(TAG, "offline page failed", t)
                    markStopped(item.id, DownloadState.FAILED, t.message ?: t::class.java.simpleName)
                } finally {
                    DownloadService.stopIfIdle(context, runningCount())
                }
            }
        }
    }

    /** Download every image the page is showing. */
    fun downloadPageImages(session: GeckoSession, pageUrl: String) {
        scope.launch(Dispatchers.Main) {
            val copy = DownloadText.of(lang)
            val inventory = pageTools.collect(session)
            if (inventory == null) {
                notice(copy.pageToolsMissing)
                return@launch
            }
            if (inventory.images.isEmpty()) {
                notice(copy.noImages)
                return@launch
            }
            inventory.images.forEachIndexed { index, url ->
                enqueue(url, nameFromUrl(url, index), inventory.pageUrl.ifBlank { pageUrl })
            }
            notice("${inventory.images.size} ${copy.imageWord} — ${copy.imagesQueued}")
        }
    }

    /** Download the page's direct video file, when the page exposes one. */
    fun downloadPageVideo(session: GeckoSession, pageUrl: String) {
        scope.launch(Dispatchers.Main) {
            val copy = DownloadText.of(lang)
            val inventory = pageTools.collect(session)
            if (inventory == null) {
                notice(copy.pageToolsMissing)
                return@launch
            }
            val direct = inventory.videos.filterNot { it.streamed }
            if (direct.isEmpty()) {
                notice(if (inventory.videos.isEmpty()) copy.noVideo else copy.videoStreamed)
                return@launch
            }
            direct.forEachIndexed { index, video ->
                enqueue(video.url, nameFromUrl(video.url, index), inventory.pageUrl.ifBlank { pageUrl }, video.type.ifBlank { null })
            }
        }
    }

    /* ------------------------------ transfer ------------------------------ */

    private data class Opened(val stream: InputStream, val offset: Long, val total: Long)

    private fun launch(item: DownloadItem, requestedOffset: Long, open: () -> Opened) {
        update(item.copy(state = DownloadState.RUNNING, error = null, endedAt = null))
        persist()
        val copy = DownloadText.of(lang)
        DownloadService.start(context, copy.downloads, item.name, item.percent, item.percent < 0, item.id, lang)
        jobs[item.id] = scope.launch(Dispatchers.IO) {
            val part = File(staging, "${item.id}.part")
            var written = requestedOffset
            var total = item.total
            try {
                val opened = open()
                written = opened.offset
                if (opened.total > 0) total = opened.total
                setProgress(item.id, written, total)
                RandomAccessFile(part, "rw").use { file ->
                    if (written == 0L) file.setLength(0)
                    file.seek(written)
                    opened.stream.use { input ->
                        val buffer = ByteArray(BUFFER)
                        var lastPush = 0L
                        while (true) {
                            if (!isActive) throw CancellationException("download stopped")
                            val read = input.read(buffer)
                            if (read < 0) break
                            file.write(buffer, 0, read)
                            written += read
                            val now = System.currentTimeMillis()
                            if (now - lastPush >= PROGRESS_MS) {
                                lastPush = now
                                setProgress(item.id, written, total)
                            }
                        }
                    }
                }
                setProgress(item.id, written, if (total > 0) total else written)
                complete(item.id, part)
            } catch (stopped: CancellationException) {
                if (paused.remove(item.id)) {
                    markStopped(item.id, DownloadState.PAUSED, null)
                } else {
                    part.delete()
                    markStopped(item.id, DownloadState.CANCELED, null)
                }
                throw stopped
            } catch (t: Throwable) {
                Log.w(TAG, "download stopped: ${item.url}", t)
                val partial = part.length()
                // Keep what arrived so the next attempt can ask for the rest.
                if (partial > 0 && item.url.startsWith("http")) {
                    markStopped(item.id, DownloadState.PAUSED, t.message)
                } else {
                    part.delete()
                    markStopped(item.id, DownloadState.FAILED, t.message ?: t::class.java.simpleName)
                }
            } finally {
                jobs.remove(item.id)
                DownloadService.stopIfIdle(context, runningCount())
            }
        }
    }

    private fun complete(id: String, part: File) {
        val item = item(id) ?: return
        val size = part.length()
        val saved = runCatching { publishToDownloads(item, part) }
            .onFailure { Log.e(TAG, "publishing ${item.name} failed", it) }
            .getOrNull()
        part.delete()
        val done = item.copy(
            state = if (saved != null) DownloadState.DONE else DownloadState.FAILED,
            bytes = size,
            total = if (item.total > 0) item.total else size,
            savedUri = saved?.toString(),
            error = if (saved == null) "MediaStore" else null,
            endedAt = System.currentTimeMillis(),
        )
        update(done)
        persist()
        Notifications.downloadFinished(
            context = context,
            id = notificationId(id),
            name = done.name,
            uri = saved,
            failed = saved == null,
            lang = lang,
            shareIntent = shareIntent(done),
        )
    }

    private fun setProgress(id: String, bytes: Long, total: Long) {
        _items.update { list ->
            list.map {
                if (it.id == id) it.copy(bytes = bytes, total = if (total > 0) total else it.total) else it
            }
        }
        pushProgressNotification()
    }

    private fun markStopped(id: String, state: DownloadState, error: String?) {
        val item = item(id) ?: return
        update(item.copy(state = state, error = error, endedAt = System.currentTimeMillis()))
        persist()
        if (state == DownloadState.PAUSED) {
            Notifications.downloadPaused(context, notificationId(id), item.name, lang)
        } else if (state == DownloadState.FAILED) {
            Notifications.downloadFinished(context, notificationId(id), item.name, null, failed = true, lang = lang)
        }
        pushProgressNotification()
    }

    private fun pushProgressNotification() {
        val running = _items.value.filter { it.state == DownloadState.RUNNING }
        if (running.isEmpty()) return
        val copy = DownloadText.of(lang)
        val single = running.singleOrNull()
        val text = single?.name ?: "${running.size} × ${copy.notificationRunning}"
        val percent = single?.percent ?: -1
        DownloadService.update(
            context = context,
            title = copy.downloads,
            text = text,
            percent = percent,
            indeterminate = single == null || percent < 0,
            cancelId = single?.id,
            lang = lang,
        )
    }

    private fun runningCount(): Int = _items.value.count { it.state == DownloadState.RUNNING }

    /* ------------------------------ http ------------------------------ */

    private fun httpGet(url: String, referer: String?, offset: Long, etag: String?, lastModified: String?): Opened {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 20_000
            readTimeout = 30_000
            requestMethod = "GET"
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "*/*")
            if (!referer.isNullOrBlank()) setRequestProperty("Referer", referer)
            if (offset > 0) {
                setRequestProperty("Range", "bytes=$offset-")
                (etag ?: lastModified)?.let { setRequestProperty("If-Range", it) }
            }
        }
        val code = connection.responseCode
        if (code !in 200..299) {
            connection.disconnect()
            throw IOException("HTTP $code")
        }
        val partial = code == HttpURLConnection.HTTP_PARTIAL
        val start = if (partial) offset else 0L
        val length = connection.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
        val total = when {
            length < 0 -> -1L
            partial -> start + length
            else -> length
        }
        return Opened(connection.inputStream, start, total)
    }

    private fun downloadTo(url: String, referer: String?, file: File): Boolean {
        val opened = httpGet(url, referer, 0L, null, null)
        opened.stream.use { input -> file.outputStream().use { out -> input.copyTo(out, BUFFER) } }
        return file.length() > 0
    }

    /* ------------------------------ offline page ------------------------------ */

    private fun writeOfflinePage(item: DownloadItem, inventory: PageTools.Inventory, slug: String) {
        val dir = File(staging, item.id).apply { mkdirs() }
        val assets = File(dir, "files").apply { mkdirs() }
        var html = inventory.html
        val rewrites = linkedMapOf<String, String>()
        var index = 0
        for (url in (inventory.images + inventory.stylesheets).distinct()) {
            if (index >= OFFLINE_ASSET_LIMIT) break
            val name = assetName(url, ++index)
            val target = File(assets, name)
            val ok = runCatching { downloadTo(url, inventory.pageUrl, target) }.getOrDefault(false)
            if (ok) rewrites[url] = "files/$name" else target.delete()
        }
        for ((remote, local) in rewrites) html = html.replace(remote, local)
        val htmlFile = File(dir, "$slug.html")
        htmlFile.writeText(html)
        val size = htmlFile.length()
        val htmlUri = insertFile(relativePath(folder.value, slug), "$slug.html", "text/html", htmlFile)
        rewrites.values.distinct().forEach { relative ->
            val asset = File(dir, relative)
            if (asset.exists()) {
                runCatching {
                    insertFile(
                        relativePath(folder.value, "$slug/files"),
                        asset.name,
                        guessMime(asset.name),
                        asset,
                    )
                }
                    .onFailure { Log.w(TAG, "offline asset ${asset.name} failed", it) }
            }
        }
        dir.deleteRecursively()
        val done = item.copy(
            state = DownloadState.DONE,
            bytes = size,
            total = size,
            savedUri = htmlUri.toString(),
            endedAt = System.currentTimeMillis(),
        )
        update(done)
        persist()
        Notifications.downloadFinished(
            context = context,
            id = notificationId(item.id),
            name = done.name,
            uri = htmlUri,
            failed = false,
            lang = lang,
            shareIntent = shareIntent(done),
        )
    }

    /* ------------------------------ storage ------------------------------ */

    private fun publishToDownloads(item: DownloadItem, part: File): Uri = insertFile(
        directory = relativePath(folder.value, null),
        name = safeName(item.name),
        mime = item.mime ?: guessMime(item.name),
        source = part,
    )

    private fun insertFile(directory: String, name: String, mime: String, source: File): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, directory)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values)
            ?: throw IllegalStateException("MediaStore refused $name")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { it.copyTo(out, BUFFER) }
            } ?: throw IllegalStateException("cannot open $uri for writing")
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }
        values.clear()
        values.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return uri
    }

    /** "Download/<folder>" or "Download/<folder>/<page>", the folder under the public Downloads. */
    private fun relativePath(folder: String, sub: String?): String {
        val clean = folder.trim().trim('/').ifBlank { DEFAULT_FOLDER }.replace('/', '_')
        val base = "${Environment.DIRECTORY_DOWNLOADS}/$clean"
        return if (sub.isNullOrBlank()) base else "$base/${sub.trim('/')}"
    }

    /* ------------------------------ state plumbing ------------------------------ */

    private fun newItem(
        name: String,
        url: String,
        mime: String?,
        kind: DownloadItem.Kind,
        referer: String? = null,
        etag: String? = null,
        lastModified: String? = null,
    ): DownloadItem {
        val id = "dl-" + seq.getAndIncrement()
        prefs.edit().putLong(KEY_SEQ, seq.get()).apply()
        val item = DownloadItem(
            id = id,
            name = safeName(name),
            url = url,
            mime = mime,
            state = DownloadState.RUNNING,
            kind = kind,
            referer = referer,
            etag = etag,
            lastModified = lastModified,
        )
        _items.update { listOf(item) + it }
        return item
    }

    private fun item(id: String): DownloadItem? = _items.value.firstOrNull { it.id == id }

    private fun update(item: DownloadItem) {
        _items.update { list -> list.map { if (it.id == item.id) item else it } }
    }

    private fun notice(text: String) {
        _message.value = text
    }

    private fun notificationId(id: String): Int = NOTIFICATION_BASE + (id.hashCode() and 0xFF)

    private fun shareIntent(item: DownloadItem): Intent? {
        val uri = item.savedUri?.let(Uri::parse) ?: return null
        return Intent(Intent.ACTION_SEND).apply {
            type = item.mime ?: context.contentResolver.getType(uri) ?: "*/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, item.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun persist() {
        runCatching {
            val array = JSONArray()
            _items.value.take(HISTORY_LIMIT).forEach { item ->
                if (item.state == DownloadState.CANCELED) return@forEach
                array.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("name", item.name)
                        put("url", item.url)
                        put("mime", item.mime ?: "")
                        put("state", if (item.state == DownloadState.RUNNING) DownloadState.PAUSED.name else item.state.name)
                        put("kind", item.kind.name)
                        put("bytes", item.bytes)
                        put("total", item.total)
                        put("error", item.error ?: "")
                        put("savedUri", item.savedUri ?: "")
                        put("referer", item.referer ?: "")
                        put("etag", item.etag ?: "")
                        put("lastModified", item.lastModified ?: "")
                        put("startedAt", item.startedAt)
                        put("endedAt", item.endedAt ?: 0L)
                    },
                )
            }
            prefs.edit().putString(KEY_HISTORY, array.toString()).apply()
        }
    }

    private fun restore() {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return
        runCatching {
            val array = JSONArray(raw)
            val restored = ArrayList<DownloadItem>(array.length())
            for (index in 0 until array.length()) {
                val json = array.getJSONObject(index)
                restored += DownloadItem(
                    id = json.getString("id"),
                    name = json.getString("name"),
                    url = json.getString("url"),
                    mime = json.optString("mime").ifBlank { null },
                    state = runCatching { DownloadState.valueOf(json.getString("state")) }
                        .getOrDefault(DownloadState.PAUSED),
                    kind = runCatching { DownloadItem.Kind.valueOf(json.getString("kind")) }
                        .getOrDefault(DownloadItem.Kind.FILE),
                    bytes = json.optLong("bytes"),
                    total = json.optLong("total", -1L),
                    error = json.optString("error").ifBlank { null },
                    savedUri = json.optString("savedUri").ifBlank { null },
                    referer = json.optString("referer").ifBlank { null },
                    etag = json.optString("etag").ifBlank { null },
                    lastModified = json.optString("lastModified").ifBlank { null },
                    startedAt = json.optLong("startedAt", System.currentTimeMillis()),
                    endedAt = json.optLong("endedAt", 0L).takeIf { it > 0 },
                )
            }
            _items.value = restored
        }.onFailure { Log.w(TAG, "could not restore the download list", it) }
    }

    /* ------------------------------ naming ------------------------------ */

    private fun header(response: WebResponse, name: String): String? =
        response.headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    private fun filename(uri: String, response: WebResponse): String {
        val disposition = header(response, "content-disposition")
        val encoded = disposition
            ?.substringAfter("filename*=UTF-8''", "")
            ?.substringBefore(';')
            ?.trim()
            ?.takeIf { it.isNotBlank() && it != disposition }
        if (encoded != null) {
            val decoded = runCatching { URLDecoder.decode(encoded, "UTF-8") }.getOrDefault(encoded)
            if (decoded.isNotBlank()) return safeName(decoded)
        }
        val plain = disposition
            ?.substringAfter("filename=", "")
            ?.substringBefore(';')
            ?.trim('"', ' ')
            ?.takeIf { it.isNotBlank() }
        if (plain != null) return safeName(plain)
        return nameFromUrl(uri)
    }

    private fun nameFromUrl(url: String, index: Int = 0): String {
        val last = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
        val decoded = runCatching { URLDecoder.decode(last, "UTF-8") }.getOrDefault(last)
        val fallback = "wedjat-${System.currentTimeMillis()}-$index"
        return safeName(decoded.ifBlank { fallback })
    }

    private fun assetName(url: String, index: Int): String {
        val base = nameFromUrl(url, index)
        val trimmed = base.takeLast(60)
        return "${index.toString().padStart(3, '0')}-$trimmed"
    }

    private fun safeName(name: String): String {
        val cleaned = name.trim().replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").trim('.', ' ')
        return cleaned.take(120).ifBlank { "wedjat-${System.currentTimeMillis()}" }
    }

    private fun slugOf(title: String, url: String): String {
        val fromTitle = title.trim().lowercase(Locale.ROOT)
        val base = fromTitle.ifBlank { url.substringAfter("://").substringBefore('?') }
        val cleaned = base.replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-')
        return cleaned.take(60).ifBlank { "page-${System.currentTimeMillis()}" }
    }

    private fun guessMime(name: String): String = when (name.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        "pdf" -> MIME_PDF
        "html", "htm" -> "text/html"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "svg" -> "image/svg+xml"
        "avif" -> "image/avif"
        "mp4", "m4v" -> "video/mp4"
        "webm" -> "video/webm"
        "mkv" -> "video/x-matroska"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "zip" -> "application/zip"
        "css" -> "text/css"
        "js" -> "text/javascript"
        "json" -> "application/json"
        "txt" -> "text/plain"
        else -> "application/octet-stream"
    }

    companion object {
        private const val TAG = "Wedjat"
        private const val PREFS = "wedjat_downloads"
        private const val KEY_LANG = "lang"
        private const val KEY_FOLDER = "folder"
        private const val KEY_SEQ = "seq"
        private const val KEY_HISTORY = "history"
        private const val DEFAULT_FOLDER = "Wedjat"
        private const val MIME_PDF = "application/pdf"
        private const val BUFFER = 64 * 1024
        private const val PROGRESS_MS = 180L
        private const val HISTORY_LIMIT = 60
        private const val OFFLINE_ASSET_LIMIT = 80
        private const val NOTIFICATION_BASE = 1000
        private const val USER_AGENT =
            "Mozilla/5.0 (Android 14; Mobile; rv:128.0) Gecko/128.0 Firefox/128.0"
    }
}

/**
 * Foreground service that keeps a download alive while the app is in the
 * background, and owns the ongoing progress notification.
 *
 * The transfer itself runs in DownloadManager's coroutine scope: this service is
 * the process-lifetime guarantee and the notification, not a second copy of the
 * transfer logic.
 */
class DownloadService : Service() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_UPDATE -> {
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
                val text = intent.getStringExtra(EXTRA_TEXT).orEmpty()
                val percent = intent.getIntExtra(EXTRA_PERCENT, -1)
                val indeterminate = intent.getBooleanExtra(EXTRA_INDETERMINATE, false)
                val cancelId = intent.getStringExtra(EXTRA_CANCEL_ID)
                val lang = UiLang.of(intent.getStringExtra(EXTRA_LANG))
                val notification = Notifications.progress(
                    context = this,
                    id = Notifications.PROGRESS_NOTIFICATION_ID,
                    title = title,
                    text = text,
                    percent = percent,
                    indeterminate = indeterminate,
                    cancel = cancelId?.let { cancelIntent(this, it) },
                    lang = lang,
                )
                if (!foreground) {
                    startForeground(
                        Notifications.PROGRESS_NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                    )
                    foreground = true
                    running = true
                } else {
                    getSystemService(NotificationManager::class.java)
                        ?.notify(Notifications.PROGRESS_NOTIFICATION_ID, notification)
                }
            }

            ACTION_CANCEL -> {
                intent.getStringExtra(EXTRA_ID)?.let { id -> callbacks?.onCancel(id) }
                stopSelf()
            }

            ACTION_FINISH -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                foreground = false
                running = false
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        foreground = false
        running = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private var foreground = false

    interface Callbacks {
        fun onCancel(id: String)
    }

    companion object {
        private const val TAG = "Wedjat"
        private const val ACTION_UPDATE = "com.eid.wedjat.downloads.UPDATE"
        private const val ACTION_FINISH = "com.eid.wedjat.downloads.FINISH"
        private const val ACTION_CANCEL = "com.eid.wedjat.downloads.CANCEL"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_TEXT = "text"
        private const val EXTRA_PERCENT = "percent"
        private const val EXTRA_INDETERMINATE = "indeterminate"
        private const val EXTRA_CANCEL_ID = "cancelId"
        private const val EXTRA_ID = "id"
        private const val EXTRA_LANG = "lang"

        var callbacks: Callbacks? = null

        /** True while the service holds its foreground notification. */
        @Volatile
        private var running = false

        fun start(
            context: Context,
            title: String,
            text: String,
            percent: Int,
            indeterminate: Boolean,
            cancelId: String?,
            lang: UiLang,
        ) = send(context, title, text, percent, indeterminate, cancelId, lang)

        fun update(
            context: Context,
            title: String,
            text: String,
            percent: Int,
            indeterminate: Boolean,
            cancelId: String?,
            lang: UiLang,
        ) = send(context, title, text, percent, indeterminate, cancelId, lang)

        private fun send(
            context: Context,
            title: String,
            text: String,
            percent: Int,
            indeterminate: Boolean,
            cancelId: String?,
            lang: UiLang,
        ) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_TEXT, text)
                putExtra(EXTRA_PERCENT, percent)
                putExtra(EXTRA_INDETERMINATE, indeterminate)
                putExtra(EXTRA_CANCEL_ID, cancelId)
                putExtra(EXTRA_LANG, lang.name.lowercase(Locale.ROOT))
            }
            // Starting a foreground service is restricted from the background, but a
            // service that already holds the foreground can just be handed the update.
            val alreadyRunning = running
            runCatching {
                if (alreadyRunning) context.startService(intent) else context.startForegroundService(intent)
            }.onFailure { Log.w(TAG, "could not start the download service", it) }
        }

        /** Called when the last running download settles. */
        fun stopIfIdle(context: Context, running: Int) {
            if (running > 0) return
            val intent = Intent(context, DownloadService::class.java).apply { action = ACTION_FINISH }
            runCatching { context.startService(intent) }
                .onFailure { Log.w(TAG, "could not stop the download service", it) }
        }

        fun cancelIntent(context: Context, id: String): PendingIntent {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_CANCEL
                putExtra(EXTRA_ID, id)
            }
            return PendingIntent.getService(
                context,
                id.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}

/**
 * The page-reading bridge.
 *
 * GeckoView 162 has no `evaluateJS`: a page's DOM is only reachable from a
 * content script. The built-in `wedjat-pages` extension opens a port on every page
 * and answers one question, "what is on this page", with the images, the video
 * files, the stylesheets and the HTML. Downloads uses that answer for
 * "all images", "page video" and "save offline".
 *
 * When the extension is missing or the page has not connected yet, [collect]
 * returns null and the caller says so instead of pretending.
 */
/**
 * "Save offline", "all images" and "page video" all start with the same question:
 * what is on this page? The answer comes from the page-tools content script over
 * [CompanionBridge]; when the page cannot answer, [collect] returns null and the
 * caller says so instead of pretending.
 */
class PageTools(private val companion: CompanionBridge?) {

    data class Video(val url: String, val type: String, val label: String, val streamed: Boolean)

    data class Inventory(
        val pageUrl: String,
        val title: String,
        val html: String,
        val images: List<String>,
        val stylesheets: List<String>,
        val videos: List<Video>,
    )

    /** Installs (or re-attaches to) the built-in page tools. Main thread only. */
    suspend fun ensureInstalled(): Boolean = companion?.install() != null

    /** Ask the page what it holds. Returns null when the page cannot answer. */
    suspend fun collect(session: GeckoSession, timeoutMs: Long = 8_000): Inventory? {
        val bridge = companion ?: return null
        if (bridge.install() == null) return null
        val data = bridge.commandOn("collect", session) ?: return null
        return parse(data)
    }

    private fun parse(json: JSONObject): Inventory = Inventory(
        pageUrl = json.optString("pageUrl"),
        title = json.optString("title"),
        html = json.optString("html"),
        images = json.optJSONArray("images").strings(),
        stylesheets = json.optJSONArray("stylesheets").strings(),
        videos = json.optJSONArray("videos")?.let { array ->
            (0 until array.length()).mapNotNull { index ->
                val video = array.optJSONObject(index) ?: return@mapNotNull null
                Video(
                    url = video.optString("url"),
                    type = video.optString("type"),
                    label = video.optString("label"),
                    streamed = video.optBoolean("streamed"),
                )
            }
        }.orEmpty(),
    )

    private fun JSONArray?.strings(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { index -> optString(index).takeIf { it.isNotBlank() } }
    }

    companion object {
        private const val TAG = "Wedjat"
        const val EXTENSION_URI = "resource://android/assets/extensions/wedjat-pages/"
        const val EXTENSION_ID = "wedjat-pages@eid.app"
        private const val PORT_NAME = "wedjat"
    }
}
