package com.eid.wedjat.ui

interface BrowserActions {
    fun navigate(input: String)
    fun back()
    fun forward()
    fun reload()
    fun newTab()
    fun selectTab(tabId: String)
    fun closeTab(tabId: String)

    fun openSettings()
    fun closeSettings()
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
}
