# معمارية وِجات · Wedjat architecture

إزاي التطبيق متقسّم، وإيه اللي بيملك إيه: المحرك، الحاويات، الخزنة، والإضافات.
اقرأ ده قبل ما تلمس `engine/` أو `ui/`.

How the app is split and what owns what: the engine, containers, the vault and
extensions. Read this before touching `engine/` or `ui/`.

---

## عربي

### الطبقات واتجاه الاعتماد

```
MainActivity            Compose host + permission and file-picker launchers
  └── BrowserHost       state + actions + engine slot
        ├── ui/skin     الشكل: WedjatSkin وكل الشاشات
        └── engine/EngineSurface   الملف الوحيد في ui/ اللي بيعرف GeckoView

BrowserPresenter        الجسر الوحيد بين المحرك والواجهة (StateFlow + أفعال)
  ├── engine/           كل حاجة بتعرف GeckoView
  └── core/             الإعدادات ومحركات البحث واللغة

AppContainer            DI يدوي: كل singleton بيتعمل هنا وبالترتيب
```

القاعدة: `ui/skin` بيقرأ `ui/model` بينادي `ui/BrowserActions` وبس. مفيش أي ملف
تحت `ui/` بينادي `org.mozilla.geckoview` غير `engine/EngineSurface.kt`. التفاصيل
الكاملة في [`ui-seam.md`](ui-seam.md) وقواعد الشغل في [`contributing.md`](contributing.md).

### المحرك

- **`EngineProvider`** بيملك `GeckoRuntime` واحد للعملية كلها. كل حاجة الخصوصية
  بتتحكم فيها بتتظبط هنا في مكانين: `ContentBlocking.Settings` (سلوك الكوكيز،
  ETP صارم، anti-tracking صارم، تنقية الكوكيز والباراميترات)، وتفضيلات Gecko عن
  طريق `GeckoPreferenceController` للحاجات اللي GeckoView مش بي-modellingها
  (الصور، referrer، الفيديو التلقائي، النوافذ المنبثقة، منع البصمة، JavaScript).
  التفضيلات بتتطبق تاني مع كل تغيير في `PrivacySettings`، فالمفتاح مش محتاج
  إعادة تشغيل، ما عدا منع البصمة اللي Gecko بيقراه وقت الإقلاع بس.
- **`SessionFactory`** هو المكان الوحيد اللي بيحدد شكل الجلسة: viewport موبايل،
  UA موبايل، JavaScript، حماية التتبع، الوضع الخاص، و`contextId` (جرة الكوكيز).
- **`TabManager`** بيملك التابات والجلسات. القائمة بلا سقف، بس **٤ جلسات حيّة**
  (`MAX_LIVE_SESSIONS`)، والباقي بيتحفظ (لينك، عنوان، سكرول، مجموعة، تثبيت) عن
  طريق `PrefsTabPersistence` ويرجع زي ما كان. عنده كمان آخر ٢٥ تاب مقفول
  (`MAX_CLOSED`)، وربط التنزيلات، وتسجيل السجل، وفحص المواقع المتشابهة.
- **`EngineSurface`** هو الكومبوزابل الوحيد اللي بيعمل `GeckoView`، والواجهة
  بتستقبله كـslot.
- **`NavigationPolicy`** بيقرر أي scheme يفتح: `http`, `https`, `about`, `data`,
  `blob`, `moz-extension`, `file`. أي حاجة تانية بتترفض، والنافذة الجديدة من غير
  ضغطة من المستخدم بتتعامل كـpopup وبتترفض قبل ما تبقى تاب.
- **`GeckoAwait`** بيحوّل `GeckoResult` لـcoroutines.

### الحاويات (حاويات الكوكيز لكل موقع)

المشكلة: GeckoView بيفصل الكوكيز والـstorage والدخول بالـ`contextId`. من غير
حاويات، كل تاب بياخد نفس الـid، فاللي متتبع بيكتبه في موقع بيقعد في نفس الجرة
اللي فيها جلسة الموقع اللي بعده.

الحل في `library/SiteContainers.kt`:

- `siteKey(host)` بيرجّع الجزء القابل للتسجيل من الاسم: `news.bbc.co.uk` →
  `bbc.co.uk`، و`m.facebook.com` → `facebook.com`. فيه قائمة قصيرة من اللواحق
  اللي الجزء القابل للتسجيل فيها ٣ ليفلات (`co.uk`, `com.eg`, `com.sa`, ...).
  القائمة دي مش ملف اللواحق العام الكامل: الغلط فيها بيوسّع الجرة، مش بيضيّقها.
- `containerFor(host, enabled)` بيرجّع `site:<الاسم>`، أو `wedjat-shared` لما
  الحاويات تكون مقفولة أو الاسم ما ينفعش يملك حاوية (`localhost` مثلًا).
- الـid مش متخزّن في أي مكان: مشتق من الاسم، فبيفضل زي ما هو بعد إعادة التشغيل.
- `SessionFactory.containerFor(url)` هو اللي بيستخدمه، و`crossesContainer` بيقول
  هل الانتقال ده بيغيّر الجرة.

النتيجة: تابين على نفس الموقع بيتشاركوا الدخول، وموقعين مختلفين عمرهم ما
بيتشاركوا جرة. الحاويات **مقفولة افتراضيًا** (زرار في الإعدادات،
`BatchOneSettings.containers`)، والحفظ في ملف تفضيلات منفصل.

### الخزنة

- **`PasswordVault`** بيحفظ الدخول في `filesDir/vault.enc`: blob واحد AES-GCM
  (بايت نسخة، ١٢ بايت nonce، وبعده ciphertext)، والمفتاح في Android Keystore
  وعمره ما بيطلع منه. مفيش سيرفر ومفيش نسخة سحابية.
- **`VaultAutofill`** بيوصل `Autofill.Delegate` بتاع GeckoView بالخزنة:
  `onNodeFocus` بيقول إيه الدخول المتاح للموقع، و`autofill(values)` بيملا الحقول
  بالـnode ids بتاعة المتصفح نفسه، من غير أي JavaScript محقون. `onSessionCommit`
  هي إشارة المتصفح إن الفورم اتبعت، ومنها بييجي سؤال «أحفظ الباسورد؟».
- **`VaultLock`** بيملك حالة القفل بس؛ الشاشة هي اللي بتعرض `BiometricPrompt`
  لأنها محتاجة activity شغالة. القرار نفسه في `library/VaultLockPolicy.kt`:
  مهلة صفر = اسأل كل مرة، ومهلة N = القفل بيفضل مفتوح N ثانية وبعدها بيتقفل حتى
  لو التليفون ما اتسابش.
- **مطابقة الموقع** في `PrivacySettings.matches` و`normalizeHost`: باسورد محفوظ
  لـ`login.example.com` بيخصه هو بس، ومحفوظ لـ`example.com` بيغطي فروعه.
  الاتجاه واحد ومتحادي (`library/HostMatch.kt` عليه اختبارات).

### الإضافات

- **`ExtensionManager`** بيملك كل `WebExtension`: uBlock Origin المدمج (من
  `app/src/main/assets/extensions/ublock`) وأي حاجة المستخدم بيركّبها من
  addons.mozilla.org أو من XPI محلي.
- **`PromptDelegate`** بتاع GeckoView هو بوابة التركيب والتحديث:
  `ExtensionPermissionRequest` بيوصف الصلاحيات والمواقع والبيانات اللي الإضافة
  بتجمعها، و`ExtensionPermissions` بيترجمها لعربي مقروء (وأي id مش معروف
  بيتعرض زي ما هو، مش بيتخفي). **مفيش إجابة = رفض**، ومفيش سماح بالتصفح الخاص،
  وuBlock المدمج هو الاستثناء الوحيد لأنه جزء من التطبيق.
- **`AdBlockCounter`** بياخد أرقامه من مصدرين شرفاء: badge الإضافة نفسه (اللي
  بيظهر في الكبسولة)، و`ContentBlocking.Delegate` (اللي بيقول أي موقع دفع
  التمن). ولا واحد فيهم بيقول حجم الرد، فـ«الميجا الموفّرة» تقدير من نوع الملف.

### التخزين والنسخة الاحتياطية

- **`core/PrefsFiles.kt`** هو قايمة كل ملفات `SharedPreferences`. النسخة
  الاحتياطية بتصدّر الأسماء اللي في `BACKED_UP` بس، فأي مخزن جديد لازم يتضاف
  هناك في نفس التغيير، وإلا هيضيع عند الاسترجاع. `wedjat_blocked` مستثنى بقرار:
  عدادات المواقع بتوصف تصفح التليفون ده، مش بيانات المستخدم.
- **السجل والإشارات** في `wedjat_library.db` (SQLite) عن طريق `WedjatLibraryDb`،
  وقواعدهم في `library/` (بدون أي import لأندرويد، فبتتختبر على JVM). التفاصيل
  في [`library.md`](library.md).
- **الخزنة** في `vault.enc`، والقارئ في `wedjat_reader`، والتنزيلات في
  `wedjat_downloads`. النسخة الاحتياطية بتغطي المخازن دي كلها ما عدا الخزنة نفسها
  (اللي ليها تصديرها الخاص).

### الخيوط

كل حاجة بتحصل على الـmain thread إلا اللي متوسّم بـ`Dispatchers.IO` (الخزنة،
الملفات، التنزيلات). `AppContainer` بيعمل `CoroutineScope` واحد بـ
`SupervisorJob` على `Main.immediate`، والـengine بيكلّم الواجهة عن طريق
`StateFlow` بس.

---

## English

### Layers and dependency direction

```
MainActivity            Compose host + permission and file-picker launchers
  └── BrowserHost       state + actions + engine slot
        ├── ui/skin     the design: WedjatSkin and every screen
        └── engine/EngineSurface   the only file under ui/ that knows GeckoView

BrowserPresenter        the only bridge between engine and UI (StateFlows + actions)
  ├── engine/           everything that knows GeckoView
  └── core/             settings, search engines, language

AppContainer            manual DI: every singleton is created here, in order
```

The rule: `ui/skin` reads `ui/model` and calls `ui/BrowserActions`, nothing else.
No file under `ui/` imports `org.mozilla.geckoview` except
`engine/EngineSurface.kt`. The seam is spelled out in [`ui-seam.md`](ui-seam.md)
and the working rules in [`contributing.md`](contributing.md).

### The engine

- **`EngineProvider`** owns one `GeckoRuntime` for the whole process. Everything
  the privacy module can switch on is set here, in two places:
  `ContentBlocking.Settings` (cookie behaviour, strict ETP, strict anti-tracking,
  cookie and query-parameter stripping) and Gecko preferences through
  `GeckoPreferenceController` for what GeckoView does not model (images, referrer,
  autoplay, popups, fingerprinting resistance, JavaScript). Preferences are
  re-applied on every change, so a switch needs no restart, except fingerprinting
  resistance, which Gecko reads at startup only.
- **`SessionFactory`** is the one place that decides how a session is configured:
  mobile viewport, mobile UA, JavaScript, tracking protection, private mode, and
  the `contextId` (the cookie jar).
- **`TabManager`** owns tabs and sessions. The list has no cap, but **4 sessions
  stay live** (`MAX_LIVE_SESSIONS`); the rest is saved (URL, title, scroll, group,
  pin) through `PrefsTabPersistence` and restored exactly. It also keeps the last
  25 closed tabs (`MAX_CLOSED`), hooks downloads, records history and runs the
  lookalike check.
- **`EngineSurface`** is the only composable that creates a `GeckoView`; the skin
  receives it as a slot.
- **`NavigationPolicy`** decides which schemes open: `http`, `https`, `about`,
  `data`, `blob`, `moz-extension`, `file`. Anything else is denied, and a new
  window with no user gesture behind it is treated as a popup and denied before
  the tab manager can turn it into a tab.
- **`GeckoAwait`** turns `GeckoResult` into coroutines.

### Containers (one cookie jar per site)

The problem: GeckoView separates cookies, storage and logins by `contextId`.
Without containers every tab uses the same id, so whatever a tracker writes on one
site sits in the same jar as the next site's session.

The rules live in `library/SiteContainers.kt`:

- `siteKey(host)` returns the registrable part of the host: `news.bbc.co.uk` →
  `bbc.co.uk`, `m.facebook.com` → `facebook.com`. A short list covers the public
  suffixes where the registrable part is three labels (`co.uk`, `com.eg`,
  `com.sa`, ...). It is not the full public-suffix file on purpose: a miss widens
  the jar, it never narrows it.
- `containerFor(host, enabled)` returns `site:<key>`, or `wedjat-shared` when
  containers are off or the host cannot own a jar (`localhost`, a bare word).
- The id is stored nowhere: it is derived from the host, so it survives a
  restart.
- `SessionFactory.containerFor(url)` is the call site, and `crossesContainer`
  answers whether a navigation moves to another jar.

The result: two tabs on the same site share a login, two different sites never
share a jar. Containers are **off by default** (a switch in settings,
`BatchOneSettings.containers`) and their settings live in their own prefs file.

### The vault

- **`PasswordVault`** stores logins in `filesDir/vault.enc`: one AES-GCM blob (a
  version byte, a 12-byte nonce, then the ciphertext). The key lives in the
  Android Keystore and never leaves it. No server, no cloud copy.
- **`VaultAutofill`** connects GeckoView's `Autofill.Delegate` to the vault:
  `onNodeFocus` reports what fits the site, `autofill(values)` fills the fields by
  the browser's own node ids with no injected JavaScript, and
  `onSessionCommit` is the browser's signal that a form was submitted, which is
  where "save this login?" comes from.
- **`VaultLock`** owns the lock state only; the screen shows the
  `BiometricPrompt` because it needs a running activity. The rule itself is
  `library/VaultLockPolicy.kt`: a timeout of zero asks every time, a timeout of N
  keeps the vault open for N seconds and then locks it even if the phone was never
  put down.
- **Host matching** is `PrivacySettings.matches` and `normalizeHost`: a login saved
  for `login.example.com` belongs to that host alone, a login saved for
  `example.com` covers its subdomains. One way, and tested in
  `library/HostMatch.kt`.

### Extensions

- **`ExtensionManager`** owns every `WebExtension`: the built-in uBlock Origin
  (from `app/src/main/assets/extensions/ublock`) plus anything installed from
  addons.mozilla.org or a local XPI.
- GeckoView's **`PromptDelegate`** is the gate for install and update.
  `ExtensionPermissionRequest` describes the permissions, the sites and the data
  the extension says it collects, and `ExtensionPermissions` turns that into
  readable Arabic. An unknown permission id is shown as it is rather than hidden.
  **No answer means refusal**, private browsing is never granted, and the built-in
  uBlock is the one exception because it ships inside the app.
- **`AdBlockCounter`** takes its numbers from two honest sources: the extension's
  own badge (the number in the capsule) and `ContentBlocking.Delegate` (which site
  paid). Neither reports response sizes, so "MB saved" is an estimate built from
  the type of each blocked URL.

### Storage and backup

- **`core/PrefsFiles.kt`** lists every `SharedPreferences` file. The backup exports
  exactly the names in `BACKED_UP`, so a new store has to be added there in the
  same change or a restore will lose it. `wedjat_blocked` is left out on purpose:
  per-site counters describe this phone's browsing, not the user's data.
- **History and bookmarks** live in `wedjat_library.db` (SQLite) behind
  `WedjatLibraryDb`, with the rules in `library/` (no Android imports, so they run
  as JVM tests). See [`library.md`](library.md).
- **The vault** is `vault.enc`, the reader is `wedjat_reader`, downloads are
  `wedjat_downloads`. The backup carries all of those stores except the vault
  itself, which has its own export.

### Threading

Everything runs on the main thread except what is marked `Dispatchers.IO` (the
vault, files, downloads). `AppContainer` creates one `CoroutineScope` on
`Main.immediate` with a `SupervisorJob`, and the engine talks to the UI through
`StateFlow` only.
