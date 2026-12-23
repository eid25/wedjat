package com.eid.wedjat.a11y

import com.eid.wedjat.core.UiLang
import com.eid.wedjat.ui.a11y.A11y
import com.eid.wedjat.ui.a11y.A11yKey
import com.eid.wedjat.ui.a11y.A11yPalette
import com.eid.wedjat.ui.a11y.A11yStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rules of the accessibility line, as tests: they hold for every screen
 * because every screen goes through `a11yTap` and the palette in `A11yPalette`.
 */
class A11yRulesTest {

    @Test
    fun touchTargetIsAtLeast48dp() {
        assertEquals(48f, A11y.MinTouchTarget.value, 0.001f)
    }

    @Test
    fun textFloorIsTwelveSp() {
        assertEquals(12f, A11y.MinFontSizeSp, 0.001f)
    }

    @Test
    fun contrastMathMatchesTheWcagReference() {
        // Black on white is the maximum, 21:1.
        assertEquals(21.0, A11y.contrastRatio(0xFF000000.toInt(), 0xFFFFFFFF.toInt()), 0.01)
        // A colour against itself is the minimum, 1:1.
        assertEquals(1.0, A11y.contrastRatio(0xFF3366CC.toInt(), 0xFF3366CC.toInt()), 0.01)
        // Order does not matter.
        val a = A11y.contrastRatio(0xFF123456.toInt(), 0xFFEEDDCC.toInt())
        val b = A11y.contrastRatio(0xFFEEDDCC.toInt(), 0xFF123456.toInt())
        assertEquals(a, b, 0.0001)
    }

    @Test
    fun translucentColoursAreMeasuredOverTheirSurface() {
        // 50% white over black is a mid grey, not white.
        val grey = A11y.compositeOver(0x80FFFFFF.toInt(), 0xFF000000.toInt())
        assertTrue(grey != 0xFFFFFFFF.toInt())
        val ratio = A11y.contrastRatio(grey, 0xFF000000.toInt())
        assertTrue("half white on black should stay far from 21:1", ratio < 12.0)
    }

    @Test
    fun everyTextPairReachesAaInBothThemes() {
        for (dark in listOf(false, true)) {
            for (pair in A11yPalette.textPairs(dark) + A11yPalette.translucentTextPairs(dark)) {
                val ratio = A11y.contrastRatio(pair.foreground, pair.background)
                assertTrue(
                    "${if (dark) "dark" else "light"} ${pair.name} is $ratio, below ${A11y.TextContrast}",
                    ratio >= A11y.TextContrast,
                )
            }
        }
    }

    @Test
    fun everyShapeThatCarriesMeaningReachesThreeToOne() {
        for (dark in listOf(false, true)) {
            for (pair in A11yPalette.shapePairs(dark)) {
                val ratio = A11y.contrastRatio(pair.foreground, pair.background)
                assertTrue(
                    "${if (dark) "dark" else "light"} ${pair.name} is $ratio, below ${A11y.LargeTextContrast}",
                    ratio >= A11y.LargeTextContrast,
                )
            }
        }
    }

    @Test
    fun arabicReadsRightToLeftAndEnglishLeftToRight() {
        assertTrue(A11y.isRtl(UiLang.AR))
        assertFalse(A11y.isRtl(UiLang.EN))
    }
}

/** Every TalkBack name exists in both languages, and is really translated. */
class A11yStringsTest {

    @Test
    fun everyKeyHasBothLanguages() {
        val ar = A11yStrings.templates(UiLang.AR)
        val en = A11yStrings.templates(UiLang.EN)
        for (key in A11yKey.entries) {
            assertTrue("${key.name} has no Arabic name", ar.containsKey(key))
            assertTrue("${key.name} has no English name", en.containsKey(key))
        }
    }

    @Test
    fun noNameIsBlankOrACopyOfTheOtherLanguage() {
        val ar = A11yStrings.templates(UiLang.AR)
        val en = A11yStrings.templates(UiLang.EN)
        for (key in A11yKey.entries) {
            val arabic = ar.getValue(key)
            val english = en.getValue(key)
            assertTrue("${key.name} is blank in Arabic", arabic.isNotBlank())
            assertTrue("${key.name} is blank in English", english.isNotBlank())
            assertFalse("${key.name} was never translated", arabic == english)
        }
    }

    @Test
    fun everyTemplateTakesExactlyAsManyValuesAsItsKeyDeclares() {
        for (lang in listOf(UiLang.AR, UiLang.EN)) {
            for (key in A11yKey.entries) {
                val placeholders = A11yStrings.templates(lang).getValue(key).split("%s").size - 1
                assertEquals(
                    "${key.name} in $lang asks for $placeholders values, the key says ${key.arity}",
                    key.arity,
                    placeholders,
                )
            }
        }
    }

    @Test
    fun valuesAreFilledInAndAWrongCountIsRefused() {
        val labels = A11yStrings.of(UiLang.AR)
        assertEquals("التبويبات، ٤", labels.get(A11yKey.TABS, "٤"))
        assertTrue(labels.get(A11yKey.CLOSE_TAB, "جوجل").contains("جوجل"))
        try {
            labels.get(A11yKey.CLOSE_TAB)
            throw AssertionError("a missing value should not be silently ignored")
        } catch (expected: IllegalArgumentException) {
            // The key declares one value and none was given.
        }
    }

    @Test
    fun aSwitchReadsItsStateAndAChipReadsWhetherItIsChosen() {
        val labels = A11yStrings.of(UiLang.EN)
        assertTrue(labels.state("Blocking", true).contains(labels.get(A11yKey.ON)))
        assertTrue(labels.chip("English", true).contains(labels.get(A11yKey.SELECTED)))
        assertTrue(labels.chip("Arabic", false).contains(labels.get(A11yKey.NOT_SELECTED)))
    }
}
