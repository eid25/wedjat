package com.eid.wedjat

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/**
 * Home screen quick-action widget: Search, New Tab, Private Tab, and QR Scan (#19).
 */
class WedjatWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.wedjat_widget)
            views.setOnClickPendingIntent(R.id.widget_search, pendingAction(context, ACTION_SEARCH, 101))
            views.setOnClickPendingIntent(R.id.widget_new_tab, pendingAction(context, ACTION_NEW_TAB, 102))
            views.setOnClickPendingIntent(R.id.widget_private_tab, pendingAction(context, ACTION_PRIVATE_TAB, 103))
            views.setOnClickPendingIntent(R.id.widget_qr, pendingAction(context, ACTION_QR, 104))
            appWidgetManager.updateAppWidget(id, views)
        }
    }

    private fun pendingAction(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            this.action = action
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        return PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_SEARCH = "com.eid.wedjat.ACTION_SEARCH"
        const val ACTION_NEW_TAB = "com.eid.wedjat.ACTION_NEW_TAB"
        const val ACTION_PRIVATE_TAB = "com.eid.wedjat.ACTION_PRIVATE_TAB"
        const val ACTION_QR = "com.eid.wedjat.ACTION_QR"
        const val ACTION_DOWNLOADS = "com.eid.wedjat.ACTION_DOWNLOADS"
        const val ACTION_BOOKMARKS = "com.eid.wedjat.ACTION_BOOKMARKS"
    }
}
