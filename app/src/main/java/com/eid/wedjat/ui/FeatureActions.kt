package com.eid.wedjat.ui

import com.eid.wedjat.library.Suggestion

/**
 * Reading actions. Screens call these; the presenter forwards them to the
 * reader controller. Kept out of BrowserActions so a new feature does not have
 * to rewrite the whole interface, and so the design never sees the engine.
 */
interface ReaderActions {
    fun openReader()
    fun closeReader()
    fun readerFontScale(scale: Float)
    fun readerCycleTheme()
    fun readerToggleWideTables()
    fun readerToggleAutoScroll()
    fun readerSetScrollSpeed(px: Int)
    fun readerSpeak()
    fun readerStopSpeaking()
    fun readerTranslate()
    fun readerCancelTranslation()
    fun readerClearTranslation()
    fun readerSavePage()
    fun readerOpenPage(url: String)
    fun readerSaveQuote(text: String)
    fun readerSaveSelection()
    fun readerRemovePage(url: String)
    fun readerMarkRead(url: String, read: Boolean)
    fun readerSetPageCategory(url: String, category: String)
    fun readerRemoveQuote(addedAt: Long)
    fun readerSetForceDark(enabled: Boolean)
    fun readerSetSepia(enabled: Boolean)
    fun readerSetDistractionFree(enabled: Boolean)
    fun readerSetTextScale(scale: Int)
    fun readerClearMessage()
    fun readerOpenTtsSettings()
    fun togglePageAutoScroll()
}

/** Search actions: the quick overlay, suggestions, engines, find, images, voice. */
interface SearchActions {
    fun openSearch()
    fun closeSearch()
    fun searchQuery(text: String)
    fun searchSubmit(text: String)
    fun searchUseSuggestion(text: String)

    /** A line from the address field's drop-down: a saved page, a visit, or a search. */
    fun searchPick(suggestion: Suggestion)
    fun searchRemoveHistory(query: String)
    fun searchClearHistory()
    fun searchSelectEngine(id: String)
    fun searchAddEngine(name: String, template: String)
    fun searchRemoveEngine(id: String)
    fun searchSuggestionsEnabled(enabled: Boolean)
    fun searchLocalSuggestionsEnabled(enabled: Boolean)
    fun openFind()
    fun closeFind()
    fun findQuery(text: String)
    fun findNext()
    fun findPrevious()
    fun openImageSearch()
    fun closeImageSearch()
    fun reverseSearchImage(src: String)
    fun startVoiceSearch()
    fun searchClearMessage()
}
