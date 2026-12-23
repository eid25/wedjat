package com.eid.wedjat.ui

import com.eid.wedjat.core.UiLang
import com.eid.wedjat.library.Gesture
import com.eid.wedjat.library.GestureAction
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
    fun allowExtensionInstall()
    fun denyExtensionInstall()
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

    /* ------------------------------ history ------------------------------ */

    fun openHistoryScreen()
    fun closeHistoryScreen()
    fun historySearch(query: String)
    fun historyOpen(url: String)
    fun historyOpenInNewTab(url: String)
    fun historyDelete(id: Long)
    fun historyDeleteDay(dayStart: Long)
    fun historyClearAll()
    fun historyAskClearAll()
    fun historyCancelClearAll()
    fun historyClearMessage()

    /* ----------------------------- bookmarks ----------------------------- */

    fun openBookmarks()
    fun closeBookmarks()
    fun bookmarkSearch(query: String)
    fun bookmarkSelectFolder(folderId: Long?)
    fun bookmarkOpen(url: String)
    fun bookmarkOpenInNewTab(url: String)
    fun bookmarkToggleCurrent()
    fun bookmarkAdd(url: String, title: String, folderId: Long?)
    fun bookmarkUpdate(id: Long, title: String, url: String, folderId: Long?)
    fun bookmarkDelete(id: Long)
    fun bookmarkCreateFolder(name: String)
    fun bookmarkRenameFolder(id: Long, name: String)
    fun bookmarkDeleteFolder(id: Long)
    fun bookmarksExport()
    fun bookmarksImport()
    fun bookmarkClearMessage()

    /* ------------------------- first feature batch ------------------------- */

    fun runGesture(action: GestureAction)
    fun setGestureBarEnabled(enabled: Boolean)
    fun setGesture(gesture: Gesture, action: GestureAction)
    fun setContainersEnabled(enabled: Boolean)
    fun setTyposquatEnabled(enabled: Boolean)
    fun setClipboardSeconds(seconds: Int)
    fun setVaultTimeout(seconds: Long)
    fun unlockVault()
    fun cancelVaultUnlock()
    fun continueToLookalike()
    fun cancelLookalike()

    /* ------------------------- second feature batch ------------------------- */

    fun openCommands()
    fun closeCommands()
    fun runCommand(id: String)
    fun openHistoryStrip()
    fun closeHistoryStrip()
    fun historyStripJump(index: Int)

    fun setPrivacyFlag(flag: PrivacyFlag, value: Boolean)
    fun allowCurrentSite()
    fun removeAllowedSite(host: String)
    fun pauseCurrentSite()
    fun resumeCurrentSite()
    fun resetPrivacyNumbers()
}
