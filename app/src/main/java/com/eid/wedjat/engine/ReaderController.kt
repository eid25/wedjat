package com.eid.wedjat.engine

import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale

data class ReaderUi(
    val visible: Boolean = false,
    val loading: Boolean = false,
    val article: Article? = null,
    val translated: Article? = null,
    val error: String? = null,
    val fontScale: Float = 1f,
    val theme: ReaderTheme = ReaderTheme.PAPER,
    val wideTables: Boolean = false,
    val autoScroll: Boolean = false,
    val scrollSpeed: Int = 2,
    val pageAutoScroll: Boolean = false,
    val speaking: Boolean = false,
    val speakingBlock: Int = -1,
    val translating: Boolean = false,
    val translationNote: String? = null,
    val forceDark: Boolean = false,
    val sepia: Boolean = false,
    val distractionFree: Boolean = false,
    val textScale: Int = 100,
    val savedInList: Boolean = false,
    val message: String? = null,
    val companionStatus: String = "",
) {
    val shown: Article? get() = translated ?: article
}

/**
 * Reader mode, text to speech and translation.
 *
 * The article is extracted in the page by the companion extension and rendered
 * natively here, so nothing is injected into the site and the reader keeps the
 * app's own type, spacing and themes.
 */
class ReaderController(
    private val context: Context,
    private val tabs: TabManager,
    private val companion: CompanionBridge,
    private val library: ReadingLibrary,
    private val scope: CoroutineScope,
) {

    /** Font size and theme are the reader's two habits; they survive a restart. */
    private val displayStore = ReaderSettingsStore(context)

    private val _state = MutableStateFlow(
        displayStore.load().let { saved -> ReaderUi(fontScale = saved.fontScale, theme = saved.theme) },
    )
    val state: StateFlow<ReaderUi> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsLocaleOk = false
    private var pendingSpeech = false
    private var chunks: List<Pair<Int, String>> = emptyList()
    private var chunkIndex = 0
    private var translator: Translator? = null
    private var translationJob: kotlinx.coroutines.Job? = null

    /* ------------------------------- reader ------------------------------- */

    fun open() {
        val tabId = tabs.activeId.value
        val session = tabId?.let { tabs.session(it) }
        if (tabId == null || session == null) {
            _state.update { it.copy(message = "افتح صفحة الأول") }
            return
        }
        companion.attach(session)
        _state.update {
            it.copy(visible = true, loading = true, error = null, message = null, translated = null)
        }
        scope.launch {
            val data = companion.command("extract", tabId)
            val article = ReaderExtractor.parse(data)
            _state.update { current ->
                current.copy(
                    loading = false,
                    article = article,
                    error = if (article == null) "مش قادر أطلع المقال من الصفحة دي — جرّب صفحة فيها نص أكتر" else null,
                    savedInList = article?.url?.let { url -> library.isSaved(url) } ?: false,
                    companionStatus = companion.status,
                )
            }
            if (article != null) {
                if (article.lang.startsWith("ar", true)) {
                    tts?.let { t -> t.language = Locale("ar") }
                }
            }
        }
    }

    fun close() {
        stopSpeaking()
        setPageAutoScroll(false)
        _state.update { it.copy(visible = false, loading = false) }
    }

    fun setFontScale(scale: Float) {
        val next = ReaderDisplay(ReaderDisplay.clamp(scale), _state.value.theme)
        displayStore.save(next)
        _state.update { it.copy(fontScale = next.fontScale) }
    }

    fun setTheme(theme: ReaderTheme) {
        displayStore.save(ReaderDisplay(_state.value.fontScale, theme))
        _state.update { it.copy(theme = theme) }
    }

    fun cycleTheme() {
        val next = when (_state.value.theme) {
            ReaderTheme.PAPER -> ReaderTheme.SEPIA
            ReaderTheme.SEPIA -> ReaderTheme.DARK
            ReaderTheme.DARK -> ReaderTheme.PAPER
        }
        setTheme(next)
    }

    fun toggleWideTables() = _state.update { it.copy(wideTables = !it.wideTables) }

    fun toggleAutoScroll() = _state.update { it.copy(autoScroll = !it.autoScroll) }

    fun setScrollSpeed(px: Int) = _state.update { it.copy(scrollSpeed = px.coerceIn(1, 6)) }

    fun clearMessage() = _state.update { it.copy(message = null, translationNote = null) }

    /* ------------------------------- quotes ------------------------------- */

    /** Saves the current page's selection; the companion reads it from the page. */
    fun saveSelectionAsQuote() {
        val tabId = tabs.activeId.value ?: return
        tabs.session(tabId)?.let { companion.attach(it) }
        scope.launch {
            val data = companion.command("selection", tabId)
            val text = data?.optString("text", "").orEmpty()
            val url = data?.optString("url", "").orEmpty()
            val title = data?.optString("title", "").orEmpty()
            if (text.length < 3) {
                _state.update { it.copy(message = "حدّد نص في الصفحة الأول") }
                return@launch
            }
            val saved = library.addQuote(text, url, title)
            _state.update {
                it.copy(message = if (saved) "الاقتباس اتحفظ" else "مش قادر أحفظ الاقتباس")
            }
        }
    }

    fun saveQuote(text: String, url: String, title: String) {
        val saved = library.addQuote(text, url, title)
        _state.update { it.copy(message = if (saved) "الاقتباس اتحفظ" else "مش قادر أحفظ الاقتباس") }
    }

    fun saveCurrentPage() {
        val url = _state.value.article?.url ?: tabs.tabs.value.firstOrNull { it.id == tabs.activeId.value }?.url
        val title = _state.value.article?.title ?: tabs.tabs.value.firstOrNull { it.id == tabs.activeId.value }?.title
        if (url.isNullOrBlank()) return
        val saved = library.addPage(url, title.orEmpty())
        _state.update {
            it.copy(
                savedInList = true,
                message = if (saved) "الصفحة بقت في قائمة القراءة" else "الصفحة محفوظة بالفعل",
            )
        }
    }

    fun removePage(url: String) = library.removePage(url)

    fun removeQuote(addedAt: Long) = library.removeQuote(addedAt)

    fun markRead(url: String, read: Boolean) = library.setRead(url, read)

    fun setPageCategory(url: String, category: String) = library.setCategory(url, category)

    /* ------------------------------ styling ------------------------------ */

    fun setForceDark(enabled: Boolean) {
        _state.update { it.copy(forceDark = enabled) }
        pushSettings()
    }

    fun setSepia(enabled: Boolean) {
        _state.update { it.copy(sepia = enabled) }
        pushSettings()
    }

    fun setDistractionFree(enabled: Boolean) {
        _state.update { it.copy(distractionFree = enabled) }
        pushSettings()
    }

    fun setGlobalTextScale(scale: Int) {
        _state.update { it.copy(textScale = scale.coerceIn(80, 160)) }
        pushSettings()
    }

    fun pushSettings() {
        val s = _state.value
        scope.launch {
            val settings = JSONObject()
                .put("forceDark", s.forceDark)
                .put("sepia", s.sepia)
                .put("distractionFree", s.distractionFree)
                .put("textScale", s.textScale)
            companion.command("settings", null, JSONObject().put("settings", settings))
        }
    }

    fun setPageAutoScroll(enabled: Boolean) {
        val tabId = tabs.activeId.value ?: return
        _state.update { it.copy(pageAutoScroll = enabled) }
        scope.launch {
            if (enabled) {
                companion.command("autoScroll", tabId, JSONObject().put("px", 1))
            } else {
                companion.command("autoScroll", tabId, JSONObject().put("stop", true))
            }
        }
    }

    /* --------------------------- text to speech --------------------------- */

    private fun ensureTts(): TextToSpeech? {
        if (tts != null) return tts
        tts = TextToSpeech(context) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (!ttsReady) {
                _state.update { it.copy(speaking = false, message = "محرك الصوت على الجهاز مش شغّال") }
                return@TextToSpeech
            }
            configureTtsLocale()
            if (pendingSpeech) {
                pendingSpeech = false
                startSpeaking()
            }
        }
        tts?.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) {
                    advanceSpeech()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    stopSpeaking()
                }
            },
        )
        return tts
    }

    private fun configureTtsLocale() {
        val engine = tts ?: return
        val article = _state.value.shown
        val locale = when {
            article == null -> Locale("ar")
            article.lang.startsWith("ar", true) || article.isRtl -> Locale("ar")
            article.lang.isNotBlank() -> Locale.forLanguageTag(article.lang.substringBefore('-'))
            else -> Locale.US
        }
        val result = runCatching { engine.isLanguageAvailable(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        ttsLocaleOk = result == TextToSpeech.LANG_AVAILABLE ||
            result == TextToSpeech.LANG_COUNTRY_AVAILABLE ||
            result == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE
        if (ttsLocaleOk) {
            engine.language = locale
        } else {
            engine.language = Locale.US
            _state.update {
                it.copy(
                    message = "مفيش صوت عربي مثبت على الجهاز — القراءة بصوت هتكون بالإنجليزي. تقدر تنزّل صوت عربي من إعدادات النطق",
                )
            }
        }
    }

    fun openTtsSettings() {
        runCatching {
            context.startActivity(
                Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    fun speak() {
        val article = _state.value.shown
        if (article == null) {
            _state.update { it.copy(message = "افتح وضع القارئ الأول") }
            return
        }
        chunks = ReaderExtractor.speechChunks(article)
        if (chunks.isEmpty()) {
            _state.update { it.copy(message = "مفيش نص يتقري") }
            return
        }
        chunkIndex = 0
        val engine = ensureTts()
        if (engine == null || !ttsReady) {
            pendingSpeech = true
            _state.update { it.copy(speaking = true) }
            return
        }
        configureTtsLocale()
        startSpeaking()
    }

    private fun startSpeaking() {
        val engine = tts ?: return
        chunkIndex = 0
        _state.update { it.copy(speaking = true) }
        speakChunk()
    }

    private fun speakChunk() {
        val engine = tts ?: return
        if (chunkIndex >= chunks.size) {
            stopSpeaking()
            return
        }
        val (block, text) = chunks[chunkIndex]
        _state.update { it.copy(speakingBlock = block) }
        val params = android.os.Bundle()
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, "wedjat-$chunkIndex")
    }

    private fun advanceSpeech() {
        if (!_state.value.speaking) return
        chunkIndex++
        speakChunk()
    }

    fun stopSpeaking() {
        chunkIndex = 0
        pendingSpeech = false
        runCatching { tts?.stop() }
        _state.update { it.copy(speaking = false, speakingBlock = -1) }
    }

    fun setSpeechRate(rate: Float) {
        runCatching { tts?.setSpeechRate(rate.coerceIn(0.6f, 1.6f)) }
    }

    /* ----------------------------- translation ----------------------------- */

    fun translateToArabic() {
        val article = _state.value.article ?: return
        if (_state.value.translating) return
        _state.update { it.copy(translating = true, translationNote = "بجهّز الترجمة… أول مرة بتنزّل موديل اللغة (~30 ميجا)") }
        translationJob = scope.launch {
            val source = when {
                article.lang.isNotBlank() -> article.lang.substringBefore('-').lowercase(Locale.ROOT)
                ReaderExtractor.arabicRatio(article.text()) > 0.3f -> "ar"
                else -> TranslateLanguage.ENGLISH
            }
            val sourceTag = if (source.length == 2) source else TranslateLanguage.ENGLISH
            if (sourceTag == TranslateLanguage.ARABIC) {
                _state.update { it.copy(translating = false, translationNote = "الصفحة عربي أصلاً") }
                return@launch
            }
            val ok = runCatching {
                val client = translator ?: Translation.getClient(
                    TranslatorOptions.Builder()
                        .setSourceLanguage(sourceTag)
                        .setTargetLanguage(TranslateLanguage.ARABIC)
                        .build(),
                ).also { translator = it }
                withContext(Dispatchers.IO) { Tasks.await(client.downloadModelIfNeeded()) }
                val translatedBlocks = ArrayList<ReaderBlock>(article.blocks.size)
                for (block in article.blocks) {
                    if (block.text.isBlank() || block.isImage) {
                        translatedBlocks.add(block)
                        continue
                    }
                    val out = withContext(Dispatchers.IO) { Tasks.await(client.translate(block.text)) }
                    translatedBlocks.add(block.copy(text = out))
                }
                article.copy(blocks = translatedBlocks, lang = "ar", dir = "rtl")
            }
            ok.onSuccess { translated ->
                _state.update {
                    it.copy(
                        translated = translated,
                        translating = false,
                        translationNote = "الترجمة اتعملت على الجهاز",
                    )
                }
            }.onFailure { error ->
                Log.w(TAG, "translation failed", error)
                _state.update {
                    it.copy(
                        translating = false,
                        translationNote = "الترجمة محتاجة تنزيل موديل اللغة (إنترنت) وخدمات جوجل بلاي على الجهاز: " +
                            (error.message ?: error::class.java.simpleName),
                    )
                }
            }
        }
    }

    /** Stops a translation the user no longer wants, model download included. */
    fun cancelTranslation() {
        translationJob?.cancel()
        translationJob = null
        _state.update { it.copy(translating = false, translationNote = "الترجمة اتلغت") }
    }

    fun clearTranslation() = _state.update { it.copy(translated = null, translationNote = null) }

    companion object {
        private const val TAG = "Wedjat"
    }
}
