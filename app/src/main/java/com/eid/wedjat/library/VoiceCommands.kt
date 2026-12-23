package com.eid.wedjat.library

/** What a spoken phrase asked the browser to do. */
sealed class VoiceCommand {
    object Back : VoiceCommand()
    object Forward : VoiceCommand()
    object Reload : VoiceCommand()
    object CloseTab : VoiceCommand()
    object NewTab : VoiceCommand()
    object Tabs : VoiceCommand()
    object ScrollTop : VoiceCommand()
    object ScrollBottom : VoiceCommand()
    object Find : VoiceCommand()
    object Reader : VoiceCommand()
    data class Search(val query: String) : VoiceCommand()
    data class Open(val target: String) : VoiceCommand()
    object Unknown : VoiceCommand()
}

/**
 * Navigation by voice: «ارجع», «اقفل الصفحة», «روح قدام».
 *
 * The phone's own recogniser turns speech into text; this decides what the text
 * meant. Both Arabic and English are understood, and the Arabic is folded the same
 * way search is (`TextFold`), so «أرجع» and «ارجع» are the same word and the
 * recogniser's missing hamza does not lose the command.
 *
 * Order of reading a phrase:
 * 1. an exact command («رجوع»);
 * 2. a command followed by a word («اقفل الصفحة»);
 * 3. «ابحث عن …» / «دور على …» with something to search for;
 * 4. «افتح …» with a site or address;
 * 5. a bare address;
 * 6. anything else is [VoiceCommand.Unknown] and the browser says it did not
 *    understand instead of guessing.
 */
object VoiceCommands {

    private val phrases: List<Pair<String, VoiceCommand>> = listOf(
        "ارجع" to VoiceCommand.Back,
        "رجوع" to VoiceCommand.Back,
        "رجع" to VoiceCommand.Back,
        "رجعت" to VoiceCommand.Back,
        "back" to VoiceCommand.Back,
        "go back" to VoiceCommand.Back,
        "قدام" to VoiceCommand.Forward,
        "تقدم" to VoiceCommand.Forward,
        "روح قدام" to VoiceCommand.Forward,
        "forward" to VoiceCommand.Forward,
        "go forward" to VoiceCommand.Forward,
        "حدث الصفحه" to VoiceCommand.Reload,
        "حدث الصفحة" to VoiceCommand.Reload,
        "جدد الصفحه" to VoiceCommand.Reload,
        "reload" to VoiceCommand.Reload,
        "refresh" to VoiceCommand.Reload,
        "اقفل الصفحه" to VoiceCommand.CloseTab,
        "اقفل التاب" to VoiceCommand.CloseTab,
        "اقفل" to VoiceCommand.CloseTab,
        "close page" to VoiceCommand.CloseTab,
        "close tab" to VoiceCommand.CloseTab,
        "close" to VoiceCommand.CloseTab,
        "تاب جديد" to VoiceCommand.NewTab,
        "تبويب جديد" to VoiceCommand.NewTab,
        "new tab" to VoiceCommand.NewTab,
        "التابات" to VoiceCommand.Tabs,
        "التبويبات" to VoiceCommand.Tabs,
        "وريني التابات" to VoiceCommand.Tabs,
        "tabs" to VoiceCommand.Tabs,
        "show tabs" to VoiceCommand.Tabs,
        "فوق" to VoiceCommand.ScrollTop,
        "اول الصفحه" to VoiceCommand.ScrollTop,
        "top" to VoiceCommand.ScrollTop,
        "scroll to top" to VoiceCommand.ScrollTop,
        "تحت" to VoiceCommand.ScrollBottom,
        "اخر الصفحه" to VoiceCommand.ScrollBottom,
        "bottom" to VoiceCommand.ScrollBottom,
        "scroll to bottom" to VoiceCommand.ScrollBottom,
        "بحث في الصفحه" to VoiceCommand.Find,
        "دور في الصفحه" to VoiceCommand.Find,
        "find in page" to VoiceCommand.Find,
        "وضع القراءه" to VoiceCommand.Reader,
        "القراءه" to VoiceCommand.Reader,
        "reader" to VoiceCommand.Reader,
    ).sortedByDescending { it.first.length }

    private val searchPrefixes = listOf(
        "ابحث عن",
        "بحث عن",
        "دور على",
        "دور عن",
        "search for",
        "search",
        "جوجل",
        "google",
    )

    private val openPrefixes = listOf(
        "افتح",
        "روح على",
        "روح الي",
        "open",
        "go to",
    )

    fun parse(raw: String?): VoiceCommand {
        val text = clean(raw)
        if (text.isEmpty()) return VoiceCommand.Unknown

        phrases.firstOrNull { it.first == text }?.let { return it.second }
        phrases.firstOrNull { text.startsWith(it.first + " ") }?.let { return it.second }

        searchPrefixes.firstOrNull { text == it || text.startsWith("$it ") }?.let { prefix ->
            val query = text.removePrefix(prefix).trim()
            return if (query.isEmpty()) VoiceCommand.Unknown else VoiceCommand.Search(query)
        }

        openPrefixes.firstOrNull { text.startsWith("$it ") }?.let { prefix ->
            val target = text.removePrefix(prefix).trim()
            return if (target.isEmpty()) VoiceCommand.Unknown else VoiceCommand.Open(target)
        }

        if (looksLikeAddress(text)) return VoiceCommand.Open(text)
        return VoiceCommand.Unknown
    }

    /** Lower case, no punctuation, Arabic folded: the shape every rule above compares. */
    fun clean(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim().trim('.', '،', '؟', '!', ',', '?', '"', '\'', ':', ';', '…', 'ـ')
        return TextFold.fold(trimmed)
    }

    fun looksLikeAddress(text: String): Boolean {
        if (text.isEmpty() || text.contains(' ')) return false
        if (text.startsWith("http://") || text.startsWith("https://")) return true
        val host = text.substringBefore('/')
        return host.contains('.') && !host.endsWith(".")
    }

    /** What the browser says back after it did the thing. */
    fun label(command: VoiceCommand, arabic: Boolean): String? = when (command) {
        VoiceCommand.Back -> if (arabic) "رجعت" else "Back"
        VoiceCommand.Forward -> if (arabic) "قدّمت" else "Forward"
        VoiceCommand.Reload -> if (arabic) "بحدّث الصفحة" else "Reloading"
        VoiceCommand.CloseTab -> if (arabic) "قفلت التبويب" else "Tab closed"
        VoiceCommand.NewTab -> if (arabic) "فتحت تبويب جديد" else "New tab"
        VoiceCommand.Tabs -> if (arabic) "التبويبات" else "Tabs"
        VoiceCommand.ScrollTop -> if (arabic) "أول الصفحة" else "Top"
        VoiceCommand.ScrollBottom -> if (arabic) "آخر الصفحة" else "Bottom"
        VoiceCommand.Find -> if (arabic) "بحث في الصفحة" else "Find in page"
        VoiceCommand.Reader -> if (arabic) "وضع القراءة" else "Reader"
        is VoiceCommand.Search -> if (arabic) "ببحث عن: ${command.query}" else "Searching: ${command.query}"
        is VoiceCommand.Open -> if (arabic) "بفتح: ${command.target}" else "Opening: ${command.target}"
        VoiceCommand.Unknown -> null
    }
}
