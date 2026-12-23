package com.eid.wedjat.engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoSession

data class PageImage(val src: String, val alt: String)

data class SearchUi(
    val open: Boolean = false,
    val query: String = "",
    val suggestions: List<String> = emptyList(),
    val history: List<String> = emptyList(),
    val engines: List<EngineDef> = emptyList(),
    val selectedEngineId: String = "google",
    val suggestionsEnabled: Boolean = true,
    val loadingSuggestions: Boolean = false,
    val findOpen: Boolean = false,
    val findQuery: String = "",
    val findResult: String = "",
    val imagesOpen: Boolean = false,
    val images: List<PageImage> = emptyList(),
    val imagesLoading: Boolean = false,
    val message: String? = null,
)

/**
 * The quick-search overlay, typing suggestions, find-in-page and image search.
 *
 * Suggestions talk to the selected engine's suggestion endpoint, so they are
 * only fetched when the user has them on. Find-in-page uses GeckoView's own
 * finder, which highlights matches without touching the page.
 */
class SearchController(
    private val tabs: TabManager,
    private val library: ReadingLibrary,
    private val engines: EngineStore,
    private val companion: CompanionBridge,
    private val scope: CoroutineScope,
    private val navigate: (String) -> Unit,
) {

    private val _state = MutableStateFlow(
        SearchUi(
            engines = engines.all,
            selectedEngineId = engines.selectedId.value,
            history = library.searchHistory.value,
            suggestionsEnabled = engines.suggestionsEnabled.value,
        ),
    )
    val state: StateFlow<SearchUi> = _state.asStateFlow()

    private var suggestJob: Job? = null

    fun refreshEngines() = _state.update {
        it.copy(
            engines = engines.all,
            selectedEngineId = engines.selectedId.value,
            suggestionsEnabled = engines.suggestionsEnabled.value,
        )
    }

    /* ------------------------------ overlay ------------------------------ */

    fun open() {
        refreshEngines()
        _state.update { it.copy(open = true, history = library.searchHistory.value, message = null) }
    }

    fun close() {
        suggestJob?.cancel()
        _state.update { it.copy(open = false, suggestions = emptyList(), loadingSuggestions = false) }
    }

    fun setQuery(query: String) {
        _state.update { it.copy(query = query) }
        suggestJob?.cancel()
        val engine = engines.selected()
        if (query.trim().length < 2 || !engines.suggestionsEnabled.value) {
            _state.update { it.copy(suggestions = emptyList(), loadingSuggestions = false) }
            return
        }
        suggestJob = scope.launch {
            delay(260)
            _state.update { it.copy(loadingSuggestions = true) }
            val list = SearchEngines.fetchSuggestions(engine, query.trim())
            _state.update { it.copy(suggestions = list, loadingSuggestions = false) }
        }
    }

    /** Runs whatever is in the field: a URL, or a search on the selected engine. */
    fun submit(text: String = _state.value.query) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val target = SearchEngines.resolve(engines.selected(), trimmed)
        if (!SearchEngines.looksLikeUrl(trimmed) && !trimmed.contains("://")) {
            library.recordSearch(trimmed)
        }
        close()
        navigate(target)
    }

    fun useSuggestion(text: String) {
        _state.update { it.copy(query = text) }
        submit(text)
    }

    fun removeHistory(query: String) {
        library.removeSearch(query)
        _state.update { it.copy(history = library.searchHistory.value) }
    }

    fun clearHistory() {
        library.clearSearchHistory()
        _state.update { it.copy(history = emptyList()) }
    }

    fun onVoiceResult(text: String?) {
        if (text.isNullOrBlank()) {
            _state.update { it.copy(message = "مفيش كلام اتسمع — جرّب تاني") }
            return
        }
        _state.update { it.copy(query = text) }
        submit(text)
    }

    fun note(text: String) = _state.update { it.copy(message = text) }

    fun clearMessage() = _state.update { it.copy(message = null) }

    /* ------------------------------- engines ------------------------------- */

    fun selectEngine(id: String) {
        engines.select(id)
        refreshEngines()
        setQuery(_state.value.query)
    }

    fun addEngine(name: String, template: String) {
        val id = engines.add(name, template)
        if (id == null) {
            _state.update { it.copy(message = "اسم المحرك أو الرابط مش مظبوط — الرابط لازم يبدأ بـ https") }
            return
        }
        engines.select(id)
        refreshEngines()
        _state.update { it.copy(message = "المحرك اتضاف") }
    }

    fun removeEngine(id: String) {
        engines.remove(id)
        refreshEngines()
    }

    fun setSuggestionsEnabled(enabled: Boolean) {
        engines.setSuggestionsEnabled(enabled)
        refreshEngines()
        if (!enabled) _state.update { it.copy(suggestions = emptyList()) }
    }

    /* --------------------------- find in page --------------------------- */

    fun openFind() {
        _state.update { it.copy(findOpen = true, findQuery = "", findResult = "") }
    }

    fun closeFind() {
        val session = activeSession()
        runCatching { session?.finder?.clear() }
        _state.update { it.copy(findOpen = false, findQuery = "", findResult = "") }
    }

    fun find(query: String, forward: Boolean = true) {
        _state.update { it.copy(findQuery = query) }
        val session = activeSession() ?: return
        if (query.isBlank()) {
            runCatching { session.finder.clear() }
            _state.update { it.copy(findResult = "") }
            return
        }
        scope.launch {
            val flags = GeckoSession.FINDER_FIND_MATCH_CASE or
                (if (forward) GeckoSession.FINDER_FIND_FORWARD else GeckoSession.FINDER_FIND_BACKWARDS)
            val result = runCatching {
                session.finder.displayFlags = GeckoSession.FINDER_DISPLAY_HIGHLIGHT_ALL
                session.finder.find(query, flags).await()
            }.getOrNull()
            _state.update {
                it.copy(
                    findResult = when {
                        result == null -> "مش قادر أدور"
                        !result.found -> "مفيش نتائج"
                        else -> "${result.current} من ${result.total}"
                    },
                )
            }
        }
    }

    fun findNext() = find(_state.value.findQuery, forward = true)

    fun findPrevious() = find(_state.value.findQuery, forward = false)

    /* ----------------------------- image search ----------------------------- */

    fun openImages() {
        val tabId = tabs.activeId.value ?: return
        tabs.session(tabId)?.let { companion.attach(it) }
        _state.update { it.copy(imagesOpen = true, imagesLoading = true, images = emptyList()) }
        scope.launch {
            val data = companion.command("images", tabId)
            val array = data?.optJSONArray("images")
            val list = ArrayList<PageImage>()
            if (array != null) {
                for (i in 0 until array.length()) {
                    val o = array.optJSONObject(i) ?: continue
                    val src = o.optString("src", "")
                    if (src.isNotBlank()) list.add(PageImage(src, o.optString("alt", "")))
                }
            }
            _state.update { it.copy(images = list, imagesLoading = false) }
        }
    }

    fun closeImages() = _state.update { it.copy(imagesOpen = false) }

    fun reverseSearch(imageUrl: String) {
        val engine = engines.selected()
        val target = SearchEngines.reverseImageUrl(engine, imageUrl)
        if (target == null) {
            _state.update { it.copy(message = "المحرك ده مش بيدعم البحث بالصورة — اختار جوجل أو بينج أو ياندكس") }
            return
        }
        _state.update { it.copy(imagesOpen = false) }
        navigate(target)
    }

    private fun activeSession(): GeckoSession? = tabs.activeId.value?.let { tabs.session(it) }
}
