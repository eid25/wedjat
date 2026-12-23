package com.eid.wedjat.engine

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
    fun checkAddress(url: String?, warnFake: Boolean) {
        if (!warnFake) {
            clear()
            return
        }
        val host = hostOf(url) ?: run {
            clear()
            return
        }
        val punycode = host.contains("xn--", ignoreCase = true)
        val nonAscii = host.any { it.code > 127 }
        if (!punycode && !nonAscii) {
            if (_warning.value?.certProblem != true) clear()
            return
        }
        _warning.value = Warning(
            host = host,
            title = "العنوان شكله مش طبيعي",
            detail = if (punycode) {
                "الموقع ده بيستخدم حروف مش لاتينية بتشبه حروف إنجليزية عادية — ده أسلوب مشهور في انتحال المواقع."
            } else {
                "اسم الموقع فيه حروف مش لاتينية. اتأكد إنه الموقع اللي تقصده قبل ما تدخل أي بيانات."
            },
            certProblem = false,
        )
    }

    /** Called from the progress delegate with Gecko's verdict on the connection. */
    fun checkCertificate(url: String?, info: GeckoSession.ProgressDelegate.SecurityInformation?, warnWeak: Boolean) {
        if (info == null || !warnWeak) return
        val host = hostOf(url) ?: info.host ?: return
        val mixed = info.mixedModeActive == GeckoSession.ProgressDelegate.SecurityInformation.CONTENT_LOADED ||
            info.mixedModePassive == GeckoSession.ProgressDelegate.SecurityInformation.CONTENT_LOADED
        val insecure = !info.isSecure && (url?.startsWith("https", ignoreCase = true) == true)
        if (!mixed && !insecure) {
            if (_warning.value?.certProblem == true) clear()
            return
        }
        _warning.value = Warning(
            host = host,
            title = if (insecure) "الاتصال مش مؤمّن" else "الصفحة بتحمّل حاجات مش مؤمّنة",
            detail = if (insecure) {
                "الشهادة مش سليمة أو الاتصال مش مشفّر. متبعتش كلمة سر ولا بيانات هنا."
            } else {
                "الصفحة https بس فيه محتوى بيتحمّل من غير تشفير، وممكن حد يتلاعب فيه."
            },
            certProblem = true,
        )
    }

    private fun hostOf(url: String?): String? {
        val raw = url?.trim().orEmpty()
        if (raw.isEmpty() || !raw.contains("://")) return null
        val host = runCatching { android.net.Uri.parse(raw).host }.getOrNull() ?: return null
        return host.lowercase().removePrefix("www.").takeIf { it.isNotEmpty() }
    }
}
