package com.eid.wedjat.library

import java.util.Locale

/**
 * Case- and script-insensitive folding for search.
 *
 * Arabic writes one word several ways (أ/إ/آ/ا, ة/ه, ى/ي, with or without
 * harakat). Folding both the stored text and the query is what makes a search
 * for «مدرسه» find «مدرسة», and «احمد» find «أحمد».
 */
object TextFold {

    fun fold(text: String): String {
        if (text.isEmpty()) return ""
        val out = StringBuilder(text.length)
        var pendingSpace = false
        for (ch in text) {
            val mapped = map(ch) ?: continue
            if (mapped == ' ' || mapped == '\t' || mapped == '\n' || mapped == '\r') {
                pendingSpace = out.isNotEmpty()
                continue
            }
            if (pendingSpace) {
                out.append(' ')
                pendingSpace = false
            }
            out.append(mapped)
        }
        return out.toString().lowercase(Locale.ROOT)
    }

    private fun map(ch: Char): Char? = when (ch) {
        'أ', 'إ', 'آ', 'ٱ' -> 'ا'
        'ة' -> 'ه'
        'ى', 'ئ' -> 'ي'
        'ؤ' -> 'و'
        '\u0640' -> null
        in '\u064B'..'\u0652' -> null
        '\u0670' -> null
        '\u200C', '\u200D', '\u200E', '\u200F', '\uFEFF' -> null
        else -> ch
    }
}
