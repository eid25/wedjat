package com.eid.wedjat.ui

import com.eid.wedjat.core.UiLang
import com.eid.wedjat.library.Gesture
import com.eid.wedjat.library.GestureAction
import com.eid.wedjat.library.PermissionDecision
import com.eid.wedjat.library.SitePermissionKind
import com.eid.wedjat.library.ToolbarAction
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

    fun setPrivacyFlag(flag: PrivacyFlag, value: Boolean)
    fun allowCurrentSite()
    fun removeAllowedSite(host: String)
    fun pauseCurrentSite()
    fun resumeCurrentSite()
    fun resetPrivacyNumbers()

    /* ----------------------- 50-features expansion ----------------------- */

    // Tabs, groups, private mode, profiles, split screen (#1, #5, #6, #7, #8, #9, #10, #34, #35, #39)
    fun setGroupColor(groupId: String, colorIndex: Int)
    fun suspendTab(tabId: String)
    fun suspendBackgroundTabs()
    fun closeNonPinnedTabs()
    fun setSplitTab(tabId: String?)
    fun swapSplitTabs()
    fun selectAdjacentTab(delta: Int)
    fun newPrivateTab(url: String? = null)
    fun closeAllPrivateTabs()
    fun setPrivateLockEnabled(enabled: Boolean)
    fun unlockPrivateTabs()
    fun cancelPrivateUnlock()
    fun setVerticalTabs(enabled: Boolean)
    fun selectProfile(profileId: String)
    fun createProfile(name: String, colorIndex: Int)
    fun deleteProfile(profileId: String)

    // Start screen, shortcuts, QR, clipboard (#11, #13, #14, #16, #17, #18, #49)
    fun openStartScreen()
    fun dismissStartScreen()
    fun addHomeShortcut(title: String, url: String)
    fun removeHomeShortcut(id: String)
    fun moveHomeShortcut(id: String, delta: Int)
    fun addSearchShortcut(keyword: String, name: String, template: String)
    fun removeSearchShortcut(keyword: String)
    fun openQrScanner()
    fun submitQrRaw(rawText: String)
    fun confirmQrOpen()
    fun dismissQrPreview()
    fun checkClipboardForUrl()
    fun openClipboardOffer()
    fun dismissClipboardOffer()
    fun setBackgroundPreset(presetId: String)
    fun setToolbarActions(actions: List<ToolbarAction>)

    // Media, Focus mode, Notes (#26, #27, #28, #29, #48)
    fun setVideoSpeed(rate: Float)
    fun toggleVideoFullscreen()
    fun enterPictureInPicture()
    fun setFocusMode(durationMs: Long)
    fun savePageNote(text: String)
    fun deletePageNote(url: String)

    // Site permissions, site data, HTTPS-Only, hide recents (#31, #32, #33, #37, #40)
    fun setSitePermission(host: String, kind: SitePermissionKind, decision: PermissionDecision, durationMs: Long? = null)
    fun clearSiteData(host: String)
    fun setHttpsOnly(enabled: Boolean)
    fun allowHttpsWarning()
    fun dismissHttpsWarning()
    fun removeHttpsException(host: String)
    fun setHideRecents(enabled: Boolean)

    // Share, Send Tab, Encrypted Sync, Encrypted Vault (#44, #45, #46, #47)
    fun shareCleanLink()
    fun copyCleanLink()
    fun sharePageText()
    fun shareScreenshot()
    fun createSendTabToken(passphrase: String): String?
    fun openReceivedTabToken(token: String, passphrase: String): Boolean
    fun exportEncryptedSync(passphrase: String): String?
    fun importEncryptedSync(token: String, passphrase: String): Boolean
    fun exportEncryptedVault(passphrase: String): String?
    fun importEncryptedVault(token: String, passphrase: String): Boolean
}
