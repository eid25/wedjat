package com.eid.wedjat.engine

/**
 * What an extension asks for before it is installed or updated.
 *
 * Nothing here talks to GeckoView: the manager builds one of these and waits for
 * the user's answer, so the decision can be tested on the JVM.
 */
data class ExtensionPermissionRequest(
    val extensionId: String,
    val name: String,
    val isUpdate: Boolean,
    val permissions: List<String> = emptyList(),
    val origins: List<String> = emptyList(),
    val dataCollection: List<String> = emptyList(),
    /**
     * True only when GeckoView says this extension came from the app's own assets.
     *
     * The id is free text inside the manifest, so an XPI can call itself
     * `uBlock0@raymondhill.net` and skip the question. The engine's flag cannot be
     * forged that way.
     */
    val builtInByEngine: Boolean = false,
) {
    val isBuiltIn: Boolean get() = builtInByEngine

    /** Only a real, user-initiated install needs a question. */
    val needsUserDecision: Boolean get() = !builtInByEngine

    val isEmpty: Boolean get() = permissions.isEmpty() && origins.isEmpty()
}

/**
 * Turns GeckoView's permission ids into words a person can decide on.
 * Unknown ids are shown as they are rather than hidden: hiding a permission the
 * extension asked for would make the prompt a lie.
 */
object ExtensionPermissionLabels {

    private val known = mapOf(
        "tabs" to "قراءة عناوين التبويبات المفتوحة",
        "activeTab" to "الوصول للتبويب النشط لما تطلبها",
        "storage" to "تخزين بيانات خاصة بها",
        "unlimitedStorage" to "تخزين بلا حد",
        "cookies" to "قراءة وتعديل الكوكيز",
        "history" to "قراءة سجل التصفح",
        "bookmarks" to "قراءة وتعديل الإشارات",
        "downloads" to "إدارة التنزيلات",
        "webNavigation" to "متابعة التنقل بين الصفحات",
        "webRequest" to "مراقبة طلبات الشبكة",
        "webRequestBlocking" to "منع طلبات الشبكة",
        "notifications" to "إظهار إشعارات",
        "clipboardWrite" to "الكتابة في الحافظة",
        "clipboardRead" to "قراءة الحافظة",
        "contextMenus" to "إضافة عناصر للقائمة",
        "menus" to "إضافة عناصر للقائمة",
        "alarms" to "الجدولة في الخلفية",
        "idle" to "معرفة إذا كنت تستخدم الجهاز",
        "scripting" to "حقن سكربتات في الصفحات",
        "nativeMessaging" to "التواصل مع برامج على الجهاز",
        "privacy" to "تعديل إعدادات الخصوصية",
        "proxy" to "تعديل إعدادات البروكسي",
        "sessions" to "قراءة التبويبات المغلقة",
        "topSites" to "قراءة المواقع الأكثر زيارة",
        "search" to "تعديل محركات البحث",
        "management" to "إدارة الإضافات التانية",
        "geolocation" to "معرفة موقعك",
        "dns" to "تعديل إعدادات DNS",
        "declarativeNetRequest" to "حجب طلبات الشبكة",
        "declarativeNetRequestWithHostAccess" to "حجب طلبات الشبكة على مواقع محددة",
        "unlimited_storage" to "تخزين بلا حد",
    )

    /** <all_urls> and friends mean "every site you visit". */
    private val allSites = setOf("<all_urls>", "*://*/*", "http://*/*", "https://*/*", "*://*")

    fun of(raw: List<String>): List<String> = raw
        .filter { it.isNotBlank() }
        .map { known[it] ?: it }
        .distinct()

    fun origins(raw: List<String>): List<String> {
        if (raw.isEmpty()) return emptyList()
        val everySite = raw.any { it in allSites }
        val hosts = raw.filterNot { it in allSites }.map { it.trim() }.filter { it.isNotBlank() }
        return buildList {
            if (everySite) add("كل المواقع اللي تزورها")
            hosts.forEach { add(it) }
        }.distinct()
    }

    /** One line for the prompt header. */
    fun headline(request: ExtensionPermissionRequest): String {
        val verb = if (request.isUpdate) "عايزة تتحدّث" else "عايزة تتركّب"
        return "«${request.name}» $verb"
    }
}
