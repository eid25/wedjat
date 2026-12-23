package com.eid.wedjat.ui

import com.eid.wedjat.core.UiLang
import com.eid.wedjat.ui.model.PrivacyFlag

interface BrowserActions : DownloadsActions, ReaderActions, SearchActions {
    fun navigate(input: String)
    fun back()
    fun forward()
    fun reload()
    fun newTab()
    fun selectTab(tabId: String)
    fun closeTab(tabId: String)

    fun openTabs()
    fun openHistory()
    fun closeSheet()
    fun handleBack(): Boolean
    fun openSettings()
    fun closeSettings()
    fun openDownloads()
    fun openVault()
    fun closeVault()
    fun vaultSearch(query: String)
    fun vaultSave(title: String, url: String, username: String, password: String)
    fun vaultFill(id: String)
    fun vaultDelete(id: String)
    fun vaultGenerate(): String
    fun vaultExport()
    fun vaultImport()
    fun vaultAcceptSave()
    fun vaultDismissOffer()
    fun openPrivacy()
    fun closePrivacy()
    fun setLanguage(lang: UiLang)

    fun setSearchEngine(id: String)
    fun setBlocking(enabled: Boolean)
    fun setExtensionEnabled(id: String, enabled: Boolean)
    fun removeExtension(id: String)
    fun installExtensionFromUrl(url: String)
    fun pickExtensionFile()
    fun installExtensionFromFile(uri: String)
    fun requestNotifications()
    fun clearMessage()

    fun setClearOnClose(value: Boolean)
    fun setBlockScripts(value: Boolean)
    fun setForceDark(value: Boolean)
    fun reopenClosedTab()
    fun relaxCurrentSite()

    fun pinTab(tabId: String)
    fun assignGroup(tabId: String, groupId: String?)
    fun createGroup(name: String)
    fun renameGroup(groupId: String, name: String)
    fun closeGroup(groupId: String)
    fun copyOpenLinks()
    fun shareGroup(groupId: String)
    fun openUrlInNewTab(url: String)
    fun clearHistory()

    fun setPrivacyFlag(flag: PrivacyFlag, value: Boolean)
    fun allowCurrentSite()
    fun removeAllowedSite(host: String)
    fun pauseCurrentSite()
    fun resumeCurrentSite()
    fun resetPrivacyNumbers()
}
