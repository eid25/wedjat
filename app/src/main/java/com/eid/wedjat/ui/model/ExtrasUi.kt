package com.eid.wedjat.ui.model

/**
 * The switches the extras screen flips. One enum keeps the presenter honest: every
 * value has exactly one meaning and one setter, so a new toggle cannot silently do
 * nothing.
 */
enum class ExtraKey {
    START_SCREEN,
    ONE_HAND,
    LANDSCAPE_COMPACT,
    POWER_SAVING,
    FREEZE_BACKGROUND,
    AUTO_CACHE,
    CACHE_ON_EXIT,
    DOH,
    HEAVY_SCRIPTS,
    PREFETCH,
    DATA_SAVER,
    EDGE_BACK,
    PULL_REFRESH,
    SWIPE_TABS,
    SHAKE_ADDRESS,
    VOICE_COMMANDS,
    KEYBOARD_SHORTCUTS,
    CONTEXT_MENU,
    BIOMETRIC_LOCK,
    LOCK_ON_BACKGROUND,
    BLOCK_WEBRTC,
    WARN_FAKE_SITES,
    WARN_WEAK_CERT,
    CLIPBOARD_GUARD,
    PRIVATE_ON_LAUNCH,
}

/** A plain row on the extras screen, built by the presenter so the UI stays dumb. */
data class ExtraRow(
    val key: ExtraKey,
    val title: String,
    val hint: String,
    val value: Boolean,
)

/** A group of rows under one heading. */
data class ExtraSection(
    val title: String,
    val rows: List<ExtraRow>,
)
