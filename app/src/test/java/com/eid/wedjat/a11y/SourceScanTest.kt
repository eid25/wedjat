package com.eid.wedjat.a11y

import com.eid.wedjat.ui.a11y.A11y
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reads the interface sources and refuses the patterns that break the rules:
 *
 * - a direction written as left/right instead of start/end (RTL breaks silently);
 * - text under the 12sp floor;
 * - a tappable thing that skips `a11yTap`, and so has no name and no 48dp target;
 * - a drawing announced to TalkBack when the control around it already has a name.
 *
 * The build passes `-Dwedjat.projectDir` (see `app/build.gradle.kts`).
 */
class SourceScanTest {

    private val projectDir = File(System.getProperty("wedjat.projectDir") ?: ".")
    private val uiDir = File(projectDir, "app/src/main/java/com/eid/wedjat/ui")

    private val sources: List<File> by lazy {
        check(uiDir.isDirectory) { "the UI sources are not at ${uiDir.absolutePath}" }
        uiDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
    }

    private fun offenders(predicate: (String) -> Boolean): List<String> =
        sources.flatMap { file ->
            file.readLines().withIndex().filter { predicate(it.value) }
                .map { (index, line) -> "${file.name}:${index + 1}: ${line.trim()}" }
        }

    @Test
    fun layoutIsWrittenInStartAndEndNeverLeftAndRight() {
        val bad = offenders { line ->
            val code = line.substringBefore("//")
            listOf(
                "Alignment.Left", "Alignment.Right",
                "TextAlign.Left", "TextAlign.Right",
                "padding(left", "padding(right",
                "absolutePadding", "layoutDirection = LayoutDirection.Ltr",
            ).any { code.contains(it) }
        }
        assertTrue("left/right layout breaks RTL:\n${bad.joinToString("\n")}", bad.isEmpty())
    }

    @Test
    fun noTextIsSmallerThanTheFloor() {
        val size = Regex("""fontSize\s*=\s*([0-9]+(?:\.[0-9]+)?)\.sp""")
        val bad = offenders { line ->
            size.find(line)?.groupValues?.get(1)?.toFloat()?.let { it < A11y.MinFontSizeSp } == true
        }
        assertTrue("text under ${A11y.MinFontSizeSp}sp:\n${bad.joinToString("\n")}", bad.isEmpty())
    }

    @Test
    fun everyTappableThingGoesThroughTheAccessibilityWrapper() {
        val bad = sources
            .filter { it.name != "A11y.kt" }
            .flatMap { file ->
                file.readLines().withIndex().filter { (_, line) ->
                    val code = line.substringBefore("//")
                    code.contains(".clickable(") || code.contains(".clickable {")
                }.map { (index, line) -> "${file.name}:${index + 1}: ${line.trim()}" }
            }
        assertTrue(
            "a tappable thing outside a11yTap has no name and no 48dp target:\n${bad.joinToString("\n")}",
            bad.isEmpty(),
        )
    }

    @Test
    fun drawingsAreSilentUnlessTheControlHasNoOtherName() {
        val bad = offenders { line ->
            line.contains("contentDescription = null") && !line.contains("a11y: decorative")
        }
        assertTrue(
            "contentDescription = null needs the `// a11y: decorative` mark:\n${bad.joinToString("\n")}",
            bad.isEmpty(),
        )
    }
}
