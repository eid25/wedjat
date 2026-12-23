package com.eid.wedjat.ui

/**
 * Everything a skin is allowed to ask for. Implemented by the presenter.
 */
interface BrowserActions {
    fun navigate(input: String)
    fun back()
    fun forward()
    fun reload()
    fun newTab()
    fun selectTab(tabId: String)
    fun closeTab(tabId: String)
}
