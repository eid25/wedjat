package com.eid.wedjat.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.eid.wedjat.R

/** Almarai (OFL) - weights 400 / 700 / 800, bundled in res/font. */
val Almarai = FontFamily(
    Font(R.font.almarai_regular, FontWeight.Normal),
    Font(R.font.almarai_bold, FontWeight.Bold),
    Font(R.font.almarai_extrabold, FontWeight.ExtraBold),
)

private val arabicIndic = charArrayOf(
    '\u0660', '\u0661', '\u0662', '\u0663', '\u0664',
    '\u0665', '\u0666', '\u0667', '\u0668', '\u0669',
)

/** 12 -> "١٢". Counters are shown in Arabic-Indic digits per the design spec. */
fun Int.arabicDigits(): String =
    toString().map { ch -> if (ch in '0'..'9') arabicIndic[ch - '0'] else ch }
        .joinToString("")
