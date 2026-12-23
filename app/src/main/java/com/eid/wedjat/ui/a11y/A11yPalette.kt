package com.eid.wedjat.ui.a11y

/**
 * The pigments, as plain ARGB ints, so the contrast test measures exactly the
 * colours the screens paint instead of a copy that can drift.
 *
 * The light set was tuned for WCAG AA: the quiet grey, the gold of the counter and
 * the turquoise of the chosen chip used to sit under 3:1 on the limestone ground,
 * which is invisible in the sun and unreadable for a person with low vision.
 */
object A11yPalette {

    object Light {
        val Ground = 0xFFF6F3EC.toInt()
        val Ink = 0xFF0E1116.toInt()
        val Secondary = 0xFF5A6068.toInt()
        val Lapiz = 0xFF2B3FD6.toInt()
        val Gold = 0xFF8A5A00.toInt()
        val Turquoise = 0xFF006E68.toInt()
        val Glass = 0x99FFFFFF.toInt()
        val GlassStrong = 0xF7F6F3EC.toInt()
        val Fill = 0x73FFFFFF.toInt()
        val Shadow = 0x29181A20.toInt()
    }

    object Dark {
        val Ground = 0xFF07080B.toInt()
        val Ink = 0xFFF2F5F9.toInt()
        val Secondary = 0xFF8790A0.toInt()
        val Lapiz = 0xFF8492FF.toInt()
        val Gold = 0xFFFFC24B.toInt()
        val Turquoise = 0xFF31DACA.toInt()
        val Glass = 0x851A1E25.toInt()
        val GlassStrong = 0xF21A1E25.toInt()
        val Fill = 0x0FFFFFFF.toInt()
        val Shadow = 0x8C000000.toInt()
    }

    data class ColorPair(val name: String, val foreground: Int, val background: Int)

    private fun ground(dark: Boolean) = if (dark) Dark.Ground else Light.Ground
    private fun ink(dark: Boolean) = if (dark) Dark.Ink else Light.Ink
    private fun secondary(dark: Boolean) = if (dark) Dark.Secondary else Light.Secondary
    private fun lapiz(dark: Boolean) = if (dark) Dark.Lapiz else Light.Lapiz
    private fun gold(dark: Boolean) = if (dark) Dark.Gold else Light.Gold
    private fun turquoise(dark: Boolean) = if (dark) Dark.Turquoise else Light.Turquoise
    private fun fill(dark: Boolean) = if (dark) Dark.Fill else Light.Fill
    private fun glass(dark: Boolean) = if (dark) Dark.GlassStrong else Light.GlassStrong

    /** The surfaces text is drawn on: the page ground, a filled pill, the capsule. */
    fun surfaces(dark: Boolean): List<ColorPair> {
        val g = ground(dark)
        return listOf(
            ColorPair("ground", g, g),
            ColorPair("fill over ground", A11y.compositeOver(fill(dark), g), g),
            ColorPair("glass over ground", A11y.compositeOver(glass(dark), g), g),
        )
    }

    /** Every text colour on every surface it appears on. Must reach AA (4.5). */
    fun textPairs(dark: Boolean): List<ColorPair> {
        val inks = listOf("ink" to ink(dark), "secondary" to secondary(dark), "lapiz" to lapiz(dark), "gold" to gold(dark))
        return surfaces(dark).flatMap { surface ->
            inks.map { (name, colour) -> ColorPair("$name on ${surface.name}", colour, surface.background) }
        }
    }

    /**
     * Text drawn with alpha over a surface: the counter's caption uses it. It must
     * reach AA on the surface it is painted on.
     */
    fun translucentTextPairs(dark: Boolean): List<ColorPair> {
        val g = ground(dark)
        val surface = A11y.compositeOver(fill(dark), g)
        val alpha = A11y.compositeOver((0xC2 shl 24) or (ink(dark) and 0x00FFFFFF), surface)
        return listOf(ColorPair("ink at 76% on fill", alpha, surface))
    }

    /** Shapes that carry meaning: a dot, a switch track, a chosen chip. Need 3.0. */
    fun shapePairs(dark: Boolean): List<ColorPair> {
        val g = ground(dark)
        return listOf(
            ColorPair("turquoise on ground", turquoise(dark), g),
            ColorPair("gold on ground", gold(dark), g),
            ColorPair("lapiz on ground", lapiz(dark), g),
            ColorPair("ground on ink (chosen chip)", g, ink(dark)),
            ColorPair("ground on lapiz (chosen chip)", g, lapiz(dark)),
            ColorPair("ground on turquoise (chosen chip)", g, turquoise(dark)),
        )
    }
}
