package com.eid.wedjat.engine

import com.eid.wedjat.core.UiLang
import com.eid.wedjat.library.Typosquat
import com.eid.wedjat.library.UrlTools
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.mozilla.geckoview.GeckoSession

/**
 * The two warnings the engine can honestly raise about a page:
 *
 *  - a certificate that is not what it claims (not secure, or a page mixing
 *    insecure content into a secure one);
 *  - a host that is trying to look like another one, either through punycode
 *    (`xn--...`) or through non-ASCII characters that render like Latin letters.
 *
 * There is no phishing-database lookup here, and none is pretended: a warning
 * means "the address itself is suspicious", not "this site is known to be fake".
 */
object SecurityWatch {

    data class Warning(
        val host: String,
        val title: String,
        val detail: String,
        val certProblem: Boolean,
    )

    private val _warning = MutableStateFlow<Warning?>(null)
    val warning: StateFlow<Warning?> = _warning.asStateFlow()

    fun clear() {
        if (_warning.value != null) _warning.value = null
    }

    /** Called on every location change: the address-level check. */
    fun checkAddress(url: String?, warnFake: Boolean, lang: UiLang = UiLang.current()) {
        if (!warnFake) {
            clear()
            return
        }
        val host = hostOf(url) ?: run {
            clear()
            return
        }
        val spoofKind = classifyHost(host)
        if (spoofKind == null) {
            if (_warning.value?.certProblem != true) clear()
            return
        }
        val en = lang == UiLang.EN
        val detail = when (spoofKind) {
            is SpoofKind.Lookalike -> if (en) {
                "This address looks very close to ${spoofKind.looksLike}. Double-check before entering any password."
            } else {
                "العنوان ده شبه ${spoofKind.looksLike} جدًا. اتأكد إنه الموقع الحقيقي قبل ما تدخل أي بيانات."
            }
            SpoofKind.MixedScript -> if (en) {
                "This address mixes letters from different alphabets, a common trick for spoofing sites."
            } else {
                "الموقع ده بيخلط حروف من أبجديات مختلفة بتشبه بعض — ده أسلوب مشهور في انتحال المواقع."
            }
            SpoofKind.MalformedPunycode -> if (en) {
                "This address uses an unusual encoded domain label. Check it carefully before continuing."
            } else {
                "اسم الموقع فيه ترميز غير طبيعي. اتأكد إنه الموقع اللي تقصده قبل ما تدخل أي بيانات."
            }
        }
        _warning.value = Warning(
            host = host,
            title = if (en) "This address looks unusual" else "العنوان شكله مش طبيعي",
            detail = detail,
            certProblem = false,
        )
    }

    /** Called from the progress delegate with Gecko's verdict on the connection. */
    fun checkCertificate(
        url: String?,
        info: GeckoSession.ProgressDelegate.SecurityInformation?,
        warnWeak: Boolean,
        lang: UiLang = UiLang.current(),
    ) {
        if (info == null || !warnWeak) return
        val host = hostOf(url) ?: info.host.takeIf { it.isNotBlank() } ?: return
        val mixed = info.mixedModeActive == GeckoSession.ProgressDelegate.SecurityInformation.CONTENT_LOADED ||
            info.mixedModePassive == GeckoSession.ProgressDelegate.SecurityInformation.CONTENT_LOADED
        val insecure = !info.isSecure && (url?.startsWith("https", ignoreCase = true) == true)
        if (!mixed && !insecure) {
            if (_warning.value?.certProblem == true) clear()
            return
        }
        val en = lang == UiLang.EN
        _warning.value = Warning(
            host = host,
            title = if (en) {
                if (insecure) "Connection is not secure" else "Page loads insecure content"
            } else {
                if (insecure) "الاتصال مش مؤمّن" else "الصفحة بتحمّل حاجات مش مؤمّنة"
            },
            detail = if (en) {
                if (insecure) {
                    "The certificate is invalid or the connection is unencrypted. Do not send passwords or personal data here."
                } else {
                    "This HTTPS page loads some content without encryption, which could be tampered with."
                }
            } else {
                if (insecure) {
                    "الشهادة مش سليمة أو الاتصال مش مشفّر. متبعتش كلمة سر ولا بيانات هنا."
                } else {
                    "الصفحة https بس فيه محتوى بيتحمّل من غير تشفير، وممكن حد يتلاعب فيه."
                }
            },
            certProblem = true,
        )
    }

    internal sealed interface SpoofKind {
        data class Lookalike(val looksLike: String) : SpoofKind
        data object MixedScript : SpoofKind
        data object MalformedPunycode : SpoofKind
    }

    /**
     * Distinguishes real spoofing signals (brand lookalikes, mixed-script labels like
     * Latin + Cyrillic, malformed punycode) from legitimate single-script IDNs such as
     * Arabic domains (`مصر.مصر` / `xn--wgbh1c.xn--wgbh1c`).
     */
    internal fun classifyHost(host: String): SpoofKind? {
        Typosquat.check(host)?.let { return SpoofKind.Lookalike(it.looksLike) }
        val labels = host.split('.').filter { it.isNotEmpty() }
        for (rawLabel in labels) {
            val label = rawLabel.lowercase()
            val decoded = if (label.startsWith("xn--")) {
                val out = Typosquat.decodeLabel(label)
                if (out == label) return SpoofKind.MalformedPunycode
                out
            } else {
                label
            }
            if (hasMixedScripts(decoded)) return SpoofKind.MixedScript
        }
        return null
    }

    private fun hasMixedScripts(label: String): Boolean {
        var seen: Character.UnicodeScript? = null
        var index = 0
        while (index < label.length) {
            val cp = label.codePointAt(index)
            index += Character.charCount(cp)
            val script = Character.UnicodeScript.of(cp)
            if (script == Character.UnicodeScript.COMMON ||
                script == Character.UnicodeScript.INHERITED ||
                script == Character.UnicodeScript.UNKNOWN
            ) {
                continue
            }
            if (seen == null) {
                seen = script
            } else if (seen != script) {
                return true
            }
        }
        return false
    }

    private fun hostOf(url: String?): String? {
        val raw = url?.trim().orEmpty()
        if (raw.isEmpty() || !raw.contains("://")) return null
        return UrlTools.host(raw).takeIf { it.isNotEmpty() }
    }
}
