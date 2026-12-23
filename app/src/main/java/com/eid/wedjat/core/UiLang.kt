package com.eid.wedjat.core

import android.content.Context
import android.content.SharedPreferences
import java.util.Locale

/**
 * The language a surface speaks. Arabic is the app's first language; every screen
 * and every notification has an English twin.
 *
 * Settings are moving to a global switcher; until that lands the download surfaces
 * keep their own value (persisted by DownloadManager) and default to the system
 * language.
 */
enum class UiLang {
    AR,
    EN,
    ;

    companion object {
        fun of(id: String?): UiLang = if (id.equals("en", ignoreCase = true)) EN else AR

        /** Arabic unless the phone itself is set to English. */
        val system: UiLang
            get() = if (Locale.getDefault().language.equals("en", ignoreCase = true)) EN else AR

        private const val KEY = "ui_lang"

        @Volatile
        private var prefs: SharedPreferences? = null

        /** Null means "follow the phone"; a value means the user picked one. */
        @Volatile
        private var chosen: UiLang? = null

        /** Called once at startup, before any surface reads [current]. */
        fun init(context: Context) {
            val store = context.applicationContext
                .getSharedPreferences("wedjat_lang", Context.MODE_PRIVATE)
            prefs = store
            chosen = store.getString(KEY, null)?.let { of(it) }
        }

        /** The language in force now: the saved choice, or the phone's. */
        fun current(): UiLang = chosen ?: system

        /** The user picked a language; it is saved and survives a restart. */
        fun set(lang: UiLang) {
            chosen = lang
            prefs?.edit()?.putString(KEY, lang.name.lowercase(Locale.ROOT))?.apply()
        }
    }
}

/**
 * Every string the download feature says, in both languages.
 *
 * Contributing.md wants strings in `ui/text/Strings.kt`; that file does not exist
 * yet and the download layer is not UI-only (the notification text comes from
 * `engine/`), so the download strings live in core next to [UiLang] and can move
 * into `Strings` when the global language setting lands.
 */
class DownloadText private constructor(val lang: UiLang) {

    private fun t(ar: String, en: String): String = if (lang == UiLang.EN) en else ar

    // screens
    val downloads: String get() = t("التنزيلات", "Downloads")
    val folderLabel: String get() = t("مجلد التنزيل", "Download folder")
    val folderHint: String get() = t("اسم المجلد جوه Download", "Folder name inside Download")
    val folderSaved: String get() = t("المجلد بقى", "Folder is now")
    val change: String get() = t("تغيير", "Change")
    val save: String get() = t("حفظ", "Save")
    val cancel: String get() = t("إلغاء", "Cancel")
    val open: String get() = t("افتح", "Open")
    val share: String get() = t("شارك", "Share")
    val resume: String get() = t("كمّل", "Resume")
    val pause: String get() = t("وقّف", "Pause")
    val retry: String get() = t("حاول تاني", "Retry")
    val remove: String get() = t("امسح", "Delete")
    val clearFinished: String get() = t("نضّف اللي خلص", "Clear finished")
    val openInBrowser: String get() = t("افتح في المتصفح", "Open in browser")
    val openWith: String get() = t("افتح بتطبيق تاني", "Open with another app")
    val groupRunning: String get() = t("بيتنزّل", "Downloading")
    val groupStopped: String get() = t("متوقف", "Stopped")
    val groupDone: String get() = t("خلص", "Finished")
    val empty: String get() = t("مفيش تنزيلات لسه", "No downloads yet")
    val emptyHint: String get() = t("أي ملف تنزّله من المتصفح هيظهر هنا", "Anything you download from the browser lands here")
    val pageActions: String get() = t("الصفحة الحالية", "Current page")
    val asPdf: String get() = t("حوّلها PDF", "Save as PDF")
    val offline: String get() = t("احفظها أوفلاين", "Save offline")
    val allImages: String get() = t("كل الصور", "All images")
    val pageVideo: String get() = t("فيديو الصفحة", "Page video")
    val noPage: String get() = t("افتح صفحة الأول", "Open a page first")

    // states
    val stateRunning: String get() = t("بيتنزّل", "downloading")
    val statePaused: String get() = t("متوقف — تقدر تكمّل", "paused, can resume")
    val stateDone: String get() = t("خلص", "finished")
    val stateFailed: String get() = t("فشل", "failed")
    val stateCanceled: String get() = t("اتلغى", "canceled")
    val pageOfflineKind: String get() = t("صفحة أوفلاين", "offline page")
    val pdfKind: String get() = t("PDF", "PDF")

    // notifications
    val channelDownloads: String get() = t("التنزيلات", "Downloads")
    val channelDownloadsDescription: String get() = t("تقدم التنزيل ولما يخلص", "Download progress and finished files")
    val channelWeb: String get() = t("إشعارات المواقع", "Site notifications")
    val channelWebDescription: String get() = t("إشعارات المواقع اللي تسمح لها", "Notifications from sites you allow")
    val notificationDone: String get() = t("التنزيل خلص", "Download finished")
    val notificationFailed: String get() = t("التنزيل فشل", "Download failed")
    val notificationPaused: String get() = t("التنزيل اتوقف", "Download paused")
    val notificationRunning: String get() = t("بيتنزّل", "Downloading")
    val notificationWebFallback: String get() = t("إشعار من موقع", "Notification from a site")

    // messages
    val pageToolsMissing: String get() = t(
        "مش قادر أقرا الصفحة — جرّب تعمل تحديث للصفحة وأعيد المحاولة",
        "Could not read the page. Reload it and try again",
    )
    val noImages: String get() = t("مفيش صور في الصفحة دي", "No images on this page")
    val imagesQueued: String get() = t("اتجدولوا للتنزيل", "queued for download")
    val imageWord: String get() = t("صورة", "images")
    val videoStreamed: String get() = t(
        "الفيديو ده متجزّئ (HLS/DASH) — مش بيتنزّل من هنا",
        "This video is streamed (HLS/DASH) and cannot be saved here",
    )
    val noVideo: String get() = t("مفيش فيديو مباشر في الصفحة دي", "No direct video file on this page")
    val pdfStarted: String get() = t("بيحوّل الصفحة PDF…", "Rendering the page to PDF…")
    val offlineStarted: String get() = t("بيحفظ الصفحة…", "Saving the page…")
    val offlineSaved: String get() = t("الصفحة اتحفظت", "Page saved")
    val badUrl: String get() = t("الرابط مش صالح", "That link is not valid")
    val pdfOpened: String get() = t("الـ PDF فتح في تبويب", "PDF opened in a tab")

    companion object {
        private val ar = DownloadText(UiLang.AR)
        private val en = DownloadText(UiLang.EN)

        fun of(lang: UiLang): DownloadText = if (lang == UiLang.EN) en else ar
        fun of(id: String?): DownloadText = of(UiLang.of(id))
    }
}

/**
 * The live language for the whole app: one flow every surface reads, so a switch
 * in settings repaints the browser, the sheets and the notifications together.
 */
class LanguageStore {

    private val _lang = kotlinx.coroutines.flow.MutableStateFlow(UiLang.current())
    val lang: kotlinx.coroutines.flow.StateFlow<UiLang> = _lang

    fun set(value: UiLang) {
        UiLang.set(value)
        _lang.value = value
    }
}
