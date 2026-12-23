package com.eid.wedjat.core

/**
 * Every SharedPreferences file the app writes, named once.
 *
 * The backup is only as complete as this list: `BackupManager` exports exactly the
 * files named here and skips any name it does not find, so a store missing from the
 * list is a store the user loses when they restore onto a new phone.
 *
 * Adding a store means adding it here in the same change, and saying which side it
 * belongs to: carried by a backup, or deliberately left out with a reason.
 */
object PrefsFiles {

    const val SETTINGS = "wedjat_settings"
    const val LANG = "wedjat_lang"
    const val ENGINES = "wedjat_engines"
    const val TABS = "wedjat_tabs"
    const val DOWNLOADS = "wedjat_downloads"
    const val LIBRARY = "wedjat_library"
    const val EXTRAS = "wedjat_extras"
    const val PRIVACY = "wedjat_privacy"
    const val READER = "wedjat_reader"

    /** Containers, gesture bar, vault timeout, clipboard timeout, lookalike warning. */
    const val BATCH_ONE = "wedjat_batch1"

    /** New feature settings: themes, toolbar, profiles, HTTPS-only, focus mode, shortcuts, sync. */
    const val FEATURES = "wedjat_features"

    /** Per-page user notes keyed by clean URL. */
    const val NOTES = "wedjat_notes"

    /** Names older versions wrote. Kept so a backup made by one of them still restores. */
    const val BOOKMARKS = "wedjat_bookmarks"
    const val CAPSULE = "wedjat_capsule"
    const val EXT_SITES = "wedjat_ext_sites"
    const val PERMISSIONS = "wedjat_permissions"
    const val SHORTCUTS = "wedjat_shortcuts"

    /** Per-site blocking counters: they describe this phone's browsing, not the user's data. */
    const val BLOCKED = "wedjat_blocked"

    /** A clipboard stamp and a hash, so a copy left behind by a killed process is cleared. */
    const val CLIPBOARD = "wedjat_clipboard"

    /** What a backup carries, and what a restore writes back. */
    val BACKED_UP: List<String> = listOf(
        SETTINGS,
        LANG,
        ENGINES,
        TABS,
        DOWNLOADS,
        LIBRARY,
        EXTRAS,
        PRIVACY,
        READER,
        BATCH_ONE,
        FEATURES,
        NOTES,
        BOOKMARKS,
        CAPSULE,
        EXT_SITES,
        PERMISSIONS,
        SHORTCUTS,
    )

    /** Stores that exist but are deliberately left out of a backup. */
    val SKIPPED: List<String> = listOf(BLOCKED, CLIPBOARD)

    val ALL: List<String> = BACKED_UP + SKIPPED
}
