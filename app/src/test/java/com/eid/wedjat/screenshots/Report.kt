package com.eid.wedjat.screenshots

import java.io.File

/** The numbers a person can act on, next to the PNGs they came from. */
object Report {

    fun json(all: List<Metrics>, profile: DeviceProfile): String {
        val rows = all.joinToString(",\n") { m ->
            """
    {
      "profile": "${m.profile}",
      "profileLabel": "${profile.label}",
      "scenario": "${m.scenario}",
      "capturedPx": "${m.width}x${m.height}",
      "statusBarPx": ${m.statusBarPx},
      "navBarPx": ${m.navBarPx},
      "chromePixels": ${m.chromePixels},
      "chromeInStatusBarPx": ${m.chromeInStatusBar},
      "chromeInNavBarPx": ${m.chromeInNavBar},
      "siteInputBox": "${m.inputBox}",
      "inputCoveredPct": ${fmt(m.inputCoveredPct)},
      "inputCoveredSolidPct": ${fmt(m.inputCoveredSolidPct)},
      "siteHeader": "${m.siteHeader}",
      "headerUnderStatusPct": ${fmt(m.headerHiddenPct)},
      "chromeIslands": [${m.islands.joinToString(",") { "\"${it.inDp(profile.density)}\"" }}]
    }""".trimIndent()
        }
        return "[\n$rows\n]\n"
    }

    fun markdown(all: List<Metrics>, profile: DeviceProfile): String {
        val sb = StringBuilder()
        sb.appendLine("## ${profile.id}")
        sb.appendLine()
        sb.appendLine(profile.label)
        sb.appendLine()
        sb.appendLine("| scenario | captured | chrome px | in status bar | in nav bar | site input box covered | site header under status bar |")
        sb.appendLine("|---|---|---|---|---|---|---|")
        for (m in all) {
            sb.appendLine(
                "| ${m.scenario} | ${m.width}x${m.height} | ${m.chromePixels} | ${m.chromeInStatusBar}px | " +
                    "${m.chromeInNavBar}px | ${"%.1f".format(m.inputCoveredPct)}% " +
                    "(${"%.1f".format(m.inputCoveredSolidPct)}% solid) | ${"%.0f".format(m.headerHiddenPct)}% |",
            )
        }
        sb.appendLine()
        for (m in all) {
            sb.appendLine("**${m.scenario}** - ${m.scenarioTitle}")
            sb.appendLine()
            m.inputBox?.let { sb.appendLine("- site text box: ${it.inDp(profile.density)} (${it.width}x${it.height}px)") }
            m.siteHeader?.let { sb.appendLine("- site header: ${it.inDp(profile.density)}") }
            for (island in m.islands.take(6)) {
                sb.appendLine("- chrome island: ${island.inDp(profile.density)} (${island.width}x${island.height}px)")
            }
            sb.appendLine()
        }
        return sb.toString()
    }

    fun writeAll(all: List<Metrics>, profile: DeviceProfile, root: File = File("build/screenshots")) {
        root.mkdirs()
        File(root, "metrics-${profile.id}.json").writeText(json(all, profile))
        File(root, "report-${profile.id}.md").writeText(markdown(all, profile))
        File(root, "report.md").appendText(markdown(all, profile) + "\n")
    }

    private fun fmt(value: Double): String = String.format("%.2f", value)
}
