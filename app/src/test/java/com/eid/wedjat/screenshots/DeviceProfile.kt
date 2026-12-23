package com.eid.wedjat.screenshots

/**
 * One phone the skin is drawn on: the real pixel grid plus the window insets the
 * system would report. The dp grid comes from `qualifiers`, which Robolectric
 * applies to the whole test class, so each profile is its own test class.
 */
data class DeviceProfile(
    val id: String,
    val label: String,
    val qualifiers: String,
    val widthPx: Int,
    val heightPx: Int,
    /** dp -> px, kept at 2.5 so 432x960dp is exactly 1080x2400px. */
    val density: Float,
    val statusBarPx: Int,
    val navBarPx: Int,
    val cutoutHeightPx: Int = 0,
    val cutoutWidthPx: Int = 0,
) {
    fun dp(value: Float): Int = (value * density).toInt()

    companion object {
        /** 1080x2400, 400dpi, gesture navigation, no notch. */
        val PHONE_1080x2400 = DeviceProfile(
            id = "1080x2400",
            label = "1080x2400 @400dpi, status bar 72px, gesture nav 60px",
            qualifiers = "w432dp-h960dp-400dpi",
            widthPx = 1080,
            heightPx = 2400,
            density = 2.5f,
            statusBarPx = 72,
            navBarPx = 60,
        )

        /** 1080x2340, the shorter 19.5:9 panel. */
        val PHONE_1080x2340 = DeviceProfile(
            id = "1080x2340",
            label = "1080x2340 @400dpi, status bar 72px, gesture nav 60px",
            qualifiers = "w432dp-h936dp-400dpi",
            widthPx = 1080,
            heightPx = 2340,
            density = 2.5f,
            statusBarPx = 72,
            navBarPx = 60,
        )

        /** 1080x2400 with a 160x78px top cutout: the status bar is taller. */
        val PHONE_1080x2400_NOTCH = DeviceProfile(
            id = "1080x2400-notch",
            label = "1080x2400 @400dpi, 160x78px cutout, status bar 102px, gesture nav 60px",
            qualifiers = "w432dp-h960dp-400dpi",
            widthPx = 1080,
            heightPx = 2400,
            density = 2.5f,
            statusBarPx = 102,
            navBarPx = 60,
            cutoutHeightPx = 78,
            cutoutWidthPx = 160,
        )
    }
}
