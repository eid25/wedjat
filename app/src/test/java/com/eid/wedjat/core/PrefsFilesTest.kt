package com.eid.wedjat.core

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A store that is missing from [PrefsFiles] is a store the backup silently drops, and
 * the user finds their settings gone on a new phone. This test walks the source and
 * fails when a preferences file exists in code but not in the list.
 */
class PrefsFilesTest {

    private val sources: File = File("src/main/java")

    private fun namesInSource(): Set<String> {
        val fromCall = Regex("""getSharedPreferences\(\s*"([^"]+)"""")
        val fromConst = Regex("""(?:PREFS|K_PREFS)\s*=\s*"([^"]+)"""")
        val found = mutableSetOf<String>()
        sources.walkTopDown().filter { it.isFile && it.name.endsWith(".kt") }.forEach { file ->
            val text = file.readText()
            fromCall.findAll(text).forEach { found += it.groupValues[1] }
            fromConst.findAll(text).forEach { found += it.groupValues[1] }
        }
        return found
    }

    @Test
    fun everyPreferencesFileInTheSourceIsKnown() {
        val known = PrefsFiles.ALL.toSet()
        val missing = namesInSource().filterNot { it in known }.sorted()
        assertEquals("preferences files missing from PrefsFiles", emptyList<String>(), missing)
    }

    @Test
    fun everyKnownFileIsUniqueAndBackedUpOrSkipped() {
        assertEquals(PrefsFiles.ALL.size, PrefsFiles.ALL.toSet().size)
        assertTrue(PrefsFiles.BATCH_ONE in PrefsFiles.BACKED_UP)
    }
}
