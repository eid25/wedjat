package com.eid.wedjat.ui

import android.content.Intent

/**
 * What the downloads screen may ask for.
 *
 * It lives apart from [BrowserActions] so the screen has a contract of its own and
 * does not grow the browser's; `BrowserActions` extends this, so a screen that
 * already holds the browser's actions can open the downloads screen with the same
 * object.
 */
interface DownloadsActions {

    fun closeDownloads()
    fun clearDownloadsMessage()

    /** Stop a running transfer but keep what arrived. */
    fun pauseDownload(id: String)

    /** Continue a paused or failed transfer from the bytes already on disk. */
    fun resumeDownload(id: String)

    fun cancelDownload(id: String)

    /** Delete the file and its row. */
    fun removeDownload(id: String)

    fun clearFinishedDownloads()

    /** Intents rather than launches: the screen owns the activity it starts from. */
    fun openDownload(id: String): Intent?
    fun shareDownload(id: String): Intent?
    fun openDownloadInBrowser(id: String)

    fun setDownloadFolder(name: String)
    fun setDownloadTags(id: String, tags: List<String>)

    fun savePageAsPdf()
    fun savePageOffline()
    fun downloadPageImages()
    fun downloadPageVideo()
}
