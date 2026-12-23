package com.eid.wedjat.screenshots

import android.content.Intent
import com.eid.wedjat.core.UiLang
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.model.PrivacyFlag

/**
 * The screens only need a [BrowserActions] to exist; nothing in a screenshot test
 * is allowed to reach an engine, so every call is recorded and ignored.
 */
class NoopActions : BrowserActions {
    val calls = mutableListOf<String>()
    private fun note(name: String) { calls += name }

    override fun navigate(input: String) { note("navigate:$input") }
    override fun back() { note("back") }
    override fun forward() { note("forward") }
    override fun reload() { note("reload") }
    override fun newTab() { note("newTab") }
    override fun selectTab(tabId: String) { note("selectTab:$tabId") }
    override fun closeTab(tabId: String) { note("closeTab:$tabId") }
    override fun openTabs() { note("openTabs") }
    override fun openHistory() { note("openHistory") }
    override fun closeSheet() { note("closeSheet") }
    override fun handleBack(): Boolean { note("handleBack"); return false }
    override fun openSettings() { note("openSettings") }
    override fun closeSettings() { note("closeSettings") }
    override fun openDownloads() { note("openDownloads") }
    override fun openVault() { note("openVault") }
    override fun closeVault() { note("closeVault") }
    override fun vaultSearch(query: String) { note("vaultSearch") }
    override fun vaultSave(title: String, url: String, username: String, password: String) { note("vaultSave") }
    override fun vaultFill(id: String) { note("vaultFill") }
    override fun vaultDelete(id: String) { note("vaultDelete") }
    override fun vaultGenerate(): String { note("vaultGenerate"); return "" }
    override fun vaultExport() { note("vaultExport") }
    override fun vaultImport() { note("vaultImport") }
    override fun vaultAcceptSave() { note("vaultAcceptSave") }
    override fun vaultDismissOffer() { note("vaultDismissOffer") }
    override fun openPrivacy() { note("openPrivacy") }
    override fun closePrivacy() { note("closePrivacy") }
    override fun setLanguage(lang: UiLang) { note("setLanguage") }
    override fun setSearchEngine(id: String) { note("setSearchEngine") }
    override fun setBlocking(enabled: Boolean) { note("setBlocking:$enabled") }
    override fun setExtensionEnabled(id: String, enabled: Boolean) { note("setExtensionEnabled") }
    override fun removeExtension(id: String) { note("removeExtension") }
    override fun installExtensionFromUrl(url: String) { note("installExtensionFromUrl") }
    override fun pickExtensionFile() { note("pickExtensionFile") }
    override fun installExtensionFromFile(uri: String) { note("installExtensionFromFile") }
    override fun requestNotifications() { note("requestNotifications") }
    override fun clearMessage() { note("clearMessage") }
    override fun setClearOnClose(value: Boolean) { note("setClearOnClose") }
    override fun setBlockScripts(value: Boolean) { note("setBlockScripts") }
    override fun setForceDark(value: Boolean) { note("setForceDark") }
    override fun reopenClosedTab() { note("reopenClosedTab") }
    override fun relaxCurrentSite() { note("relaxCurrentSite") }
    override fun pinTab(tabId: String) { note("pinTab") }
    override fun assignGroup(tabId: String, groupId: String?) { note("assignGroup") }
    override fun createGroup(name: String) { note("createGroup") }
    override fun renameGroup(groupId: String, name: String) { note("renameGroup") }
    override fun closeGroup(groupId: String) { note("closeGroup") }
    override fun copyOpenLinks() { note("copyOpenLinks") }
    override fun shareGroup(groupId: String) { note("shareGroup") }
    override fun openUrlInNewTab(url: String) { note("openUrlInNewTab") }
    override fun clearHistory() { note("clearHistory") }
    override fun setPrivacyFlag(flag: PrivacyFlag, value: Boolean) { note("setPrivacyFlag") }
    override fun allowCurrentSite() { note("allowCurrentSite") }
    override fun removeAllowedSite(host: String) { note("removeAllowedSite") }
    override fun pauseCurrentSite() { note("pauseCurrentSite") }
    override fun resumeCurrentSite() { note("resumeCurrentSite") }
    override fun resetPrivacyNumbers() { note("resetPrivacyNumbers") }

    override fun closeDownloads() { note("closeDownloads") }
    override fun clearDownloadsMessage() { note("clearDownloadsMessage") }
    override fun pauseDownload(id: String) { note("pauseDownload") }
    override fun resumeDownload(id: String) { note("resumeDownload") }
    override fun cancelDownload(id: String) { note("cancelDownload") }
    override fun removeDownload(id: String) { note("removeDownload") }
    override fun clearFinishedDownloads() { note("clearFinishedDownloads") }
    override fun openDownload(id: String): Intent? { note("openDownload"); return null }
    override fun shareDownload(id: String): Intent? { note("shareDownload"); return null }
    override fun openDownloadInBrowser(id: String) { note("openDownloadInBrowser") }
    override fun setDownloadFolder(name: String) { note("setDownloadFolder") }
    override fun savePageAsPdf() { note("savePageAsPdf") }
    override fun savePageOffline() { note("savePageOffline") }
    override fun downloadPageImages() { note("downloadPageImages") }
    override fun downloadPageVideo() { note("downloadPageVideo") }

    override fun openReader() { note("openReader") }
    override fun closeReader() { note("closeReader") }
    override fun readerFontScale(scale: Float) { note("readerFontScale") }
    override fun readerCycleTheme() { note("readerCycleTheme") }
    override fun readerToggleWideTables() { note("readerToggleWideTables") }
    override fun readerToggleAutoScroll() { note("readerToggleAutoScroll") }
    override fun readerSetScrollSpeed(px: Int) { note("readerSetScrollSpeed") }
    override fun readerSpeak() { note("readerSpeak") }
    override fun readerStopSpeaking() { note("readerStopSpeaking") }
    override fun readerTranslate() { note("readerTranslate") }
    override fun readerClearTranslation() { note("readerClearTranslation") }
    override fun readerSavePage() { note("readerSavePage") }
    override fun readerOpenPage(url: String) { note("readerOpenPage") }
    override fun readerSaveQuote(text: String) { note("readerSaveQuote") }
    override fun readerSaveSelection() { note("readerSaveSelection") }
    override fun readerRemovePage(url: String) { note("readerRemovePage") }
    override fun readerMarkRead(url: String, read: Boolean) { note("readerMarkRead") }
    override fun readerRemoveQuote(addedAt: Long) { note("readerRemoveQuote") }
    override fun readerSetForceDark(enabled: Boolean) { note("readerSetForceDark") }
    override fun readerSetSepia(enabled: Boolean) { note("readerSetSepia") }
    override fun readerSetDistractionFree(enabled: Boolean) { note("readerSetDistractionFree") }
    override fun readerSetTextScale(scale: Int) { note("readerSetTextScale") }
    override fun readerClearMessage() { note("readerClearMessage") }
    override fun readerOpenTtsSettings() { note("readerOpenTtsSettings") }
    override fun togglePageAutoScroll() { note("togglePageAutoScroll") }

    override fun openSearch() { note("openSearch") }
    override fun closeSearch() { note("closeSearch") }
    override fun searchQuery(text: String) { note("searchQuery") }
    override fun searchSubmit(text: String) { note("searchSubmit") }
    override fun searchUseSuggestion(text: String) { note("searchUseSuggestion") }
    override fun searchRemoveHistory(query: String) { note("searchRemoveHistory") }
    override fun searchClearHistory() { note("searchClearHistory") }
    override fun searchSelectEngine(id: String) { note("searchSelectEngine") }
    override fun searchAddEngine(name: String, template: String) { note("searchAddEngine") }
    override fun searchRemoveEngine(id: String) { note("searchRemoveEngine") }
    override fun searchSuggestionsEnabled(enabled: Boolean) { note("searchSuggestionsEnabled") }
    override fun openFind() { note("openFind") }
    override fun closeFind() { note("closeFind") }
    override fun findQuery(text: String) { note("findQuery") }
    override fun findNext() { note("findNext") }
    override fun findPrevious() { note("findPrevious") }
    override fun openImageSearch() { note("openImageSearch") }
    override fun closeImageSearch() { note("closeImageSearch") }
    override fun reverseSearchImage(src: String) { note("reverseSearchImage") }
    override fun startVoiceSearch() { note("startVoiceSearch") }
    override fun searchClearMessage() { note("searchClearMessage") }
}
