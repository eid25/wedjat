package com.eid.wedjat.ui.a11y

import androidx.compose.foundation.Indication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.eid.wedjat.core.UiLang

/**
 * The accessibility rules of the interface, in one place.
 *
 * Every number here is also asserted by a JVM test in `app/src/test/.../a11y`, so
 * the rules cannot drift while the screens change:
 *
 * - a tappable thing is at least 48dp in both directions ([MinTouchTarget]);
 * - text is never smaller than 12sp ([MinFontSizeSp]);
 * - every text/background pair in the palette reaches WCAG AA ([TextContrast]);
 * - every tappable thing carries a name for TalkBack: either the text inside it
 *   (merged into one node) or a label from [A11yStrings].
 */
object A11y {

    /** Material's minimum touch target. Anything smaller is a miss. */
    val MinTouchTarget = 48.dp

    /** The floor for on-screen text. Smaller than this fails the source scan. */
    const val MinFontSizeSp = 12f

    /** WCAG 2.1 AA: normal text. */
    const val TextContrast = 4.5

    /** WCAG 2.1 AA: large text (18sp+ regular, 14sp+ bold) and UI shapes. */
    const val LargeTextContrast = 3.0

    /** A text size counts as large for the contrast rule at this scale. */
    const val LargeTextScale = 1.3f

    private fun linear(channel: Int): Double {
        val c = channel / 255.0
        return if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }

    /** WCAG relative luminance of an opaque 0xAARRGGBB colour. */
    fun relativeLuminance(argb: Int): Double =
        0.2126 * linear((argb shr 16) and 0xFF) +
            0.7152 * linear((argb shr 8) and 0xFF) +
            0.0722 * linear(argb and 0xFF)

    /** WCAG contrast ratio between two opaque colours: 1.0 to 21.0. */
    fun contrastRatio(first: Int, second: Int): Double {
        val a = relativeLuminance(first)
        val b = relativeLuminance(second)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    /** True when the pair is readable as normal text. */
    fun passesText(foreground: Int, background: Int): Boolean =
        contrastRatio(foreground, background) >= TextContrast

    /** True when the pair is readable as large text or as a UI shape. */
    fun passesLargeText(foreground: Int, background: Int): Boolean =
        contrastRatio(foreground, background) >= LargeTextContrast

    /**
     * Paints a possibly transparent colour over an opaque one, the way Compose
     * does on screen, so the tests measure what a person actually sees.
     */
    fun compositeOver(source: Int, background: Int): Int {
        val alpha = ((source ushr 24) and 0xFF) / 255.0
        fun mix(shift: Int): Int {
            val src = (source shr shift) and 0xFF
            val dst = (background shr shift) and 0xFF
            return Math.round(src * alpha + dst * (1 - alpha)).toInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    /** Arabic reads right to left; English left to right. */
    fun isRtl(lang: UiLang): Boolean = lang == UiLang.AR
}

/**
 * A tappable element: one TalkBack node, a 48dp target, and an optional label for
 * the controls that show only a glyph.
 *
 * The label is optional because most controls carry their own text; with
 * [mergeDescendants] the text inside becomes the name. A control that is nothing
 * but a drawing (an arrow, a cross, a counter chip) has to pass [label].
 */
fun Modifier.a11yTap(
    label: String? = null,
    role: Role = Role.Button,
    enabled: Boolean = true,
    state: String? = null,
    interactionSource: MutableInteractionSource? = null,
    indication: Indication? = null,
    onClick: () -> Unit,
): Modifier {
    val named = this
        .semantics(mergeDescendants = true) {
            this.role = role
            label?.let { contentDescription = it }
            state?.let { stateDescription = it }
            if (!enabled) disabled()
        }
        .sizeIn(minWidth = A11y.MinTouchTarget, minHeight = A11y.MinTouchTarget)
    return if (interactionSource != null) {
        named.clickable(
            interactionSource = interactionSource,
            indication = indication,
            enabled = enabled,
            onClickLabel = label,
            role = role,
            onClick = onClick,
        )
    } else {
        named.clickable(
            enabled = enabled,
            onClickLabel = label,
            role = role,
            onClick = onClick,
        )
    }
}

/** A switch: named, its state read out, and a 48dp target. */
fun Modifier.a11ySwitch(
    label: String,
    state: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = a11yTap(label = label, role = Role.Switch, enabled = enabled, state = state, onClick = onClick)

/** A row that opens a section: named, and read as a heading when it titles one. */
fun Modifier.a11yHeading(): Modifier = semantics { heading() }

/** A group of things TalkBack reads as one: a row with a switch at its end. */
fun Modifier.a11yGroup(label: String? = null): Modifier = semantics(mergeDescendants = true) {
    label?.let { contentDescription = it }
}

/** A surface that is not a button but still needs a name (a gesture strip). */
fun Modifier.a11yLabel(label: String): Modifier = semantics(mergeDescendants = true) {
    contentDescription = label
}

/** A text field that needs a name of its own (its hint disappears once typed). */
fun Modifier.a11yField(label: String): Modifier = semantics { contentDescription = label }

/** A drawing that TalkBack must not announce: the parent already says it. */
fun Modifier.decorative(): Modifier = clearAndSetSemantics { }

/**
 * The full-screen scrim behind a sheet. It closes the sheet when tapped, but it is
 * not a button: announcing it would put a "close" over the whole screen.
 */
fun Modifier.a11yScrim(onClick: () -> Unit): Modifier =
    this.clearAndSetSemantics { }.clickable(onClick = onClick)

/** The language every screen reads its TalkBack labels from. */
val LocalA11yStrings = staticCompositionLocalOf { A11yStrings.of(UiLang.AR) }
