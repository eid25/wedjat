package com.eid.wedjat.ui.model

import com.eid.wedjat.ui.text.Lang

/** One switch on the privacy screen. Kept as an enum so the presenter maps it once. */
enum class PrivacyFlag(val default: Boolean) {
    ADS(true),
    SCRIPTS(false),
    IMAGES(false),
    NO_IMAGES_CELLULAR(false),
    POPUPS(true),
    AUTOPLAY(true),
    REFERRER(true),
    FINGERPRINTING(false),
    COOKIE_ISOLATION(true),
    CLEAR_ON_CLOSE(true),
    DENY_NOTIFICATIONS(true),
}

/** A row in the per-site list. Deliberately free of engine types: the model must not import Gecko. */
data class SiteRow(
    val host: String,
    val ads: Int,
    val trackers: Int,
    val bytes: Long,
) {
    val total: Int get() = ads + trackers
}

/** The weekly report, already summed by the counter. */
data class WeeklyUi(
    val ads: Int,
    val trackers: Int,
    val bytes: Long,
    val days: Int,
    val top: List<SiteRow>,
)

/** Everything the privacy screen draws. */
data class PrivacyUi(
    val flags: Map<PrivacyFlag, Boolean> = PrivacyFlag.entries.associateWith { it.default },
    val allowList: List<String> = emptyList(),
    val paused: List<String> = emptyList(),
    val currentHost: String? = null,
    val perSite: List<SiteRow> = emptyList(),
    val weekly: WeeklyUi? = null,
    val todayAds: Int = 0,
    val todayTrackers: Int = 0,
    val todayBytes: Long = 0,
    val lang: Lang = Lang.AR,
) {
    fun on(flag: PrivacyFlag): Boolean = flags[flag] ?: flag.default

    fun isAllowed(host: String?): Boolean =
        host != null && allowList.any { host == it || host.endsWith(".$it") }

    fun isPaused(host: String?): Boolean =
        host != null && paused.any { host == it || host.endsWith(".$it") }

    companion object {
        /** 1_234_567 -> "1.2" so the screen can print "MB" in the current language. */
        fun megabytes(bytes: Long): String =
            String.format(java.util.Locale.US, "%.1f", bytes / 1_048_576.0)
    }
}
