package com.eid.wedjat.engine

import java.util.Locale

enum class ReaderTheme { PAPER, SEPIA, DARK }

/**
 * The reader's two display choices, and the rules that keep them usable: a font
 * scale inside the range the layout was designed for, and one of the three themes.
 *
 * Saved between launches by [ReaderSettingsStore] and, because that store is listed
 * in `PrefsFiles.BACKED_UP`, carried by a backup.
 */
data class ReaderDisplay(
    val fontScale: Float = 1f,
    val theme: ReaderTheme = ReaderTheme.PAPER,
) {
    fun scaled(by: Float): ReaderDisplay = copy(fontScale = clamp(by))

    companion object {
        const val MIN_SCALE = 0.75f
        const val MAX_SCALE = 2.2f
        const val KEY_SCALE = "font_scale"
        const val KEY_THEME = "theme"

        fun clamp(scale: Float): Float =
            if (scale.isFinite()) scale.coerceIn(MIN_SCALE, MAX_SCALE) else 1f

        /** What a saved store says, tolerating anything an older build left behind. */
        fun of(scale: String?, theme: String?): ReaderDisplay = ReaderDisplay(
            fontScale = clamp(scale?.toFloatOrNull() ?: 1f),
            theme = ReaderTheme.entries.firstOrNull { it.name.equals(theme, true) } ?: ReaderTheme.PAPER,
        )

        fun record(display: ReaderDisplay): Map<String, String> = mapOf(
            KEY_SCALE to display.fontScale.toString(),
            KEY_THEME to display.theme.name.lowercase(Locale.ROOT),
        )
    }
}
