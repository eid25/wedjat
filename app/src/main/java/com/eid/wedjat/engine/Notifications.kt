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

object Notifications {

    const val CHANNEL_DOWNLOADS = "downloads"
    const val CHANNEL_WEB = "web"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_DOWNLOADS, "التنزيلات", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "إشعار لما التنزيل يخلص" },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_WEB, "إشعارات المواقع", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "إشعارات المواقع اللي تسمح لها" },
        )
    }

    fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun downloadFinished(context: Context, id: Int, name: String, uri: Uri?, failed: Boolean) {
        if (!allowed(context)) return
        val intent = if (uri != null) {
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, context.contentResolver.getType(uri) ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            null
        }
        post(
            context,
            id,
            CHANNEL_DOWNLOADS,
            if (failed) "التنزيل فشل" else "التنزيل خلص",
            name,
            intent,
        )
    }

    fun webNotification(context: Context, id: Int, title: String, text: String) {
        if (!allowed(context)) return
        post(context, id, CHANNEL_WEB, title.ifBlank { "إشعار من موقع" }, text, null)
    }

    private fun post(
        context: Context,
        id: Int,
        channel: String,
        title: String,
        text: String,
        intent: Intent?,
    ) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val builder = Notification.Builder(context, channel)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
        if (intent != null) {
            val pending = PendingIntent.getActivity(
                context,
                id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.setContentIntent(pending)
        }
        manager.notify(id, builder.build())
    }
}
