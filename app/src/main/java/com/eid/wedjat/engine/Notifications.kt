package com.eid.wedjat.engine

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import com.eid.wedjat.core.DownloadText
import com.eid.wedjat.core.UiLang

/**
 * Every notification the app posts. One channel per kind, so a user who mutes
 * downloads keeps site notifications.
 *
 * The download channel is also the foreground-service channel: the service shows
 * its progress here instead of inventing a second place for the same thing.
 */
object Notifications {

    const val CHANNEL_DOWNLOADS = "downloads"
    const val CHANNEL_WEB = "web"

    /** One ongoing notification stands for all running downloads. */
    const val PROGRESS_NOTIFICATION_ID = 4100

    fun ensureChannels(context: Context, lang: UiLang = UiLang.system) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val text = DownloadText.of(lang)
        // Re-creating a channel only updates its name and description, so the
        // channel follows the app language without losing the user's settings.
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_DOWNLOADS, text.channelDownloads, NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = text.channelDownloadsDescription },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_WEB, text.channelWeb, NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = text.channelWebDescription },
        )
    }

    fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * The ongoing progress notification. [percent] below 0 means the total size is
     * unknown and the bar stays indeterminate.
     */
    fun progress(
        context: Context,
        id: Int,
        title: String,
        text: String,
        percent: Int,
        indeterminate: Boolean,
        cancel: PendingIntent?,
        lang: UiLang = UiLang.system,
    ): Notification {
        val copy = DownloadText.of(lang)
        val builder = Notification.Builder(context, CHANNEL_DOWNLOADS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setShowWhen(false)
            .setProgress(100, percent.coerceIn(0, 100), indeterminate)
        launchIntent(context)?.let { builder.setContentIntent(it) }
        if (cancel != null) {
            builder.addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    copy.cancel,
                    cancel,
                ).build(),
            )
        }
        return builder.build()
    }

    fun downloadFinished(
        context: Context,
        id: Int,
        name: String,
        uri: Uri?,
        failed: Boolean,
        lang: UiLang = UiLang.system,
        shareIntent: Intent? = null,
    ) {
        if (!allowed(context)) return
        val copy = DownloadText.of(lang)
        val openIntent = if (uri != null) {
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, context.contentResolver.getType(uri) ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            null
        }
        post(
            context = context,
            id = id,
            channel = CHANNEL_DOWNLOADS,
            title = if (failed) copy.notificationFailed else copy.notificationDone,
            text = name,
            intent = openIntent,
            shareIntent = shareIntent,
            shareLabel = copy.share,
            actionIcon = android.R.drawable.ic_menu_share,
        )
    }

    /** A download stopped part way and can be continued from the downloads screen. */
    fun downloadPaused(
        context: Context,
        id: Int,
        name: String,
        lang: UiLang = UiLang.system,
    ) {
        if (!allowed(context)) return
        val copy = DownloadText.of(lang)
        post(
            context = context,
            id = id,
            channel = CHANNEL_DOWNLOADS,
            title = copy.notificationPaused,
            text = name,
            intent = null,
            shareIntent = null,
            shareLabel = copy.share,
            actionIcon = android.R.drawable.ic_menu_share,
        )
    }

    fun webNotification(context: Context, id: Int, title: String, text: String, lang: UiLang = UiLang.system) {
        if (!allowed(context)) return
        val copy = DownloadText.of(lang)
        post(
            context = context,
            id = id,
            channel = CHANNEL_WEB,
            title = title.ifBlank { copy.notificationWebFallback },
            text = text,
            intent = null,
            shareIntent = null,
            shareLabel = copy.share,
            actionIcon = android.R.drawable.ic_menu_share,
        )
    }

    fun cancel(context: Context, id: Int) {
        context.getSystemService(NotificationManager::class.java)?.cancel(id)
    }

    private fun post(
        context: Context,
        id: Int,
        channel: String,
        title: String,
        text: String,
        intent: Intent?,
        shareIntent: Intent?,
        shareLabel: String,
        actionIcon: Int,
    ) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val builder = Notification.Builder(context, channel)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
        if (intent != null) {
            builder.setContentIntent(
                PendingIntent.getActivity(
                    context,
                    id,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        }
        if (shareIntent != null) {
            val share = PendingIntent.getActivity(
                context,
                id + 1,
                shareIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(Notification.Action.Builder(actionIcon, shareLabel, share).build())
        }
        manager.notify(id, builder.build())
    }

    private fun launchIntent(context: Context): PendingIntent? {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
