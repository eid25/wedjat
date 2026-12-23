# Wedjat · وِجات

عين حورس اللي رجعت سليمة. متصفح أندرويد بيشتغل على محرك فايرفوكس (GeckoView)،
وحجب الإعلانات جواه مش إضافة اختيارية — هو أساس التطبيق.

A private Android browser built on Firefox's engine (GeckoView). Ad blocking is
not an optional add-on: it is the point.

**آخر إصدار / latest release:** [v0.6.2](https://github.com/eid25/wedjat/releases)

---

## عربي

### المميزات الحالية

**المحرك والحجب**
- **محرك GeckoView 162** (محرك فايرفوكس) — مش WebView.
- **uBlock Origin 1.78 مدمج** جوه التطبيق، بيتحمّل مع أول تشغيل.
- **عدّاد حجب حقيقي** جوه الكبسولة: الرقم جاي من badge الإضافة نفسها، مش تمثيل.
- **شاشة خصوصية كاملة:** إعلانات ومتتبعات، سكربتات، صور، صور على الداتا، نوافذ
  منبثقة، فيديو تلقائي، referrer، منع البصمة (مقفول افتراضيًا)، عزل كوكيز، حذف
  الكوكيز عند القفل، رفض إشعارات المواقع.
- **قائمة بيضاء لكل موقع** — بتوقف حماية Gecko وJS للموقع ده بس، وuBlock بيكمل شغل.
- **«الموقع مش شغال»** — إيقاف الحماية ٣٠ دقيقة لموقع واحد.
- **تقرير أسبوعي:** إعلانات ومتتبعات وميجا موفّرة (تقدير) وأكتر المواقع.

**التبويبات**
- **بلا سقف** — ٢٠ تبويب في القائمة، ٤ جلسات Gecko حيّة بس، والباقي بيتحفظ
  (لينك + عنوان + سكرول + مجموعة + تثبيت) ويرجع زي ما كان.
- **مجموعات، تثبيت، بحث في التبويبات، سجل كامل، استرجاع بعد قفل التطبيق،
  إعادة فتح آخر ٢٥ تبويب مقفول.**
- **شريط تقدم حقيقي** فوق الصفحة، وفتح لينك في تبويب خلفي من الضغط المطوّل.

**التنزيل**
- مدير تنزيل عبر شبكة GeckoView (يحمل كوكيز الجلسة وDoH) بإيقاف واستكمال، إشعارات تقدّم، مجلد مخصص.
- حفظ الصفحة أوفلاين، «حوّلها PDF»، تنزيل كل صور الصفحة، وفيديو الصفحة.

**الخزنة والأمان والنسخ الاحتياطي**
- **خزنة كلمات مرور مشفّرة محليًا** (AES-256-GCM بمفتاح Android Keystore) مع قفل تلقائي، وتعبئة تلقائية مقيدة بالنطاق (آمنة ضد iframes الخارجية)، واستيراد/تصدير JSON وCSV.
- **DNS-over-HTTPS (DoH)** و**حماية WebRTC** و**عزل الحاويات لكل موقع** و**كشف المواقع المنتحلة** دون إنذارات كاذبة للنطاقات العربية.
- **نسخة احتياطية كاملة مشفّرة** (PBKDF2 + AES-256-GCM) مع التحقق من الملف قبل الاستعادة.

**القراءة والبحث**
- **وضع قراءة** بيستخرج المقال بنفسه (Mozilla Readability) — عنوان، كاتب، وقت
  قراءة، جداول، صور.
- **قائمة قراءة واقتباسات**، قراءة صوتية، ترجمة على الجهاز (ML Kit).
- **بحث سريع** بمحرّكات مبدلة وإضافة محرّك مخصص، بحث في الصفحة، بحث بالصورة.

**الواجهة**
- اتجاه A: كبسولة زجاجية ٦٨dp، العدّاد جواها، خط Almarai، أرقام عربية-هندية.
- **مبدّل عربي/إنجليزي** — الافتراضي لغة الجهاز، والاتجاه (RTL/LTR) بيتبع الاختيار.
- أيقونة adaptive بخلفية `#2B3FD6` ورمز عين حورس، مع نسخة monochrome.

### التركيب

1. نزّل الـ APK من [صفحة الإصدارات](https://github.com/eid25/wedjat/releases).
2. افتحه واسمح بالتثبيت من مصدر غير معروف لما أندرويد يطلب.
3. أول تشغيل: التطبيق بيركّب uBlock وإضافة صفحاته ويجهّز المحرك.

### البناء من المصدر

```
export JAVA_HOME=<jdk17>
export ANDROID_HOME=<android-sdk-37.2>
./gradlew :app:testDebugUnitTest
./gradlew assembleRelease
```

يحتاج JDK 17، Android SDK platform 37.2، build-tools 36، وملف `keys/keystore.properties` لبناء `assembleRelease`. التفاصيل في `docs/contributing.md`.

### حدود معروفة

- **الاختبارات الآلية:** يتم التحقق من المنطق بالاختبارات الوحدوية (`:app:testDebugUnitTest`) وبناء الـ APK في GitHub Actions؛ لا يزال الاختبار الميداني على جهاز حقيقي موصى به قبل النشر.
- الترجمة بتنزّل موديل ~٣٠ ميجا أول استخدام ومحتاجة خدمات جوجل بلاي.
- القراءة الصوتية محتاجة صوت عربي مثبّت على الجهاز.
- «ميجا موفّرة» **تقدير** من نوع الملف الممنوع — Gecko مش بيقول حجم الرد اللي منعه.

---

## English

### What works today

**Engine and blocking**
- **GeckoView 162** engine (Firefox's engine), not WebView.
- **uBlock Origin 1.78 built in**, installed on first launch.
- **A real blocked counter** inside the capsule, fed by the extension's own badge.
- **A full privacy screen:** ads and trackers, scripts, images, images on mobile
  data, popups, autoplay, referrer, fingerprinting resistance (off by default),
  cookie isolation, clear-on-close, and site notifications.
- **A per-site allow list** — it turns off Gecko's protection and JS for that site
  only, and uBlock keeps working.
- **"This site is broken"** — a 30-minute pause for one site.
- **A weekly report:** ads, trackers, estimated MB saved, and the top sites.

**Tabs**
- **No cap** — 20 tabs in the list, 4 live Gecko sessions, the rest saved
  (URL, title, scroll, group, pin) and restored exactly where they were.
- **Groups, pinning, tab search, full history, restore after the app is killed,
  and reopening the last 25 closed tabs.**
- **A real progress bar** above the page, and long-press to open a link in a
  background tab.

**Downloads**
- A download manager routed through GeckoView's network stack (carrying session cookies and DoH) with pause and resume, progress notifications, and a custom folder.
- Save page offline, save as PDF, all page images, and the page video.

**Vault, security & backup**
- **Local encrypted password vault** (AES-256-GCM backed by Android Keystore) with auto-lock, origin-scoped autofill (blocking cross-origin iframes), and JSON/CSV import & export.
- **DNS-over-HTTPS (DoH)**, **WebRTC leak protection**, **per-site containers**, and **lookalike/homograph detection** that respects legitimate Arabic IDNs.
- **Full password-encrypted backups** (PBKDF2 + AES-256-GCM) with non-destructive verification before restore.

**Reader and search**
- **Reader mode** with its own article extraction (Mozilla Readability): title,
  byline, reading time, tables, images.
- **Reading list and quotes**, read-aloud, on-device translation (ML Kit).
- **Quick search** with switchable and custom engines, find in page, reverse image search.

**Interface**
- Direction A: a 68dp glass capsule with the counter inside it, Almarai, Arabic-Indic digits.
- **An Arabic/English switcher** — the default follows the phone, and the layout
  direction follows the choice.
- Adaptive icon (`#2B3FD6` background, Eye of Horus mark, monochrome variant).

### Install

1. Download the APK from [Releases](https://github.com/eid25/wedjat/releases).
2. Open it and allow installs from unknown sources when Android asks.
3. First launch installs uBlock and its page-tools extension and boots the engine.

### Build

Needs JDK 17, Android SDK platform 37.2, build-tools 36, and `keys/keystore.properties` for signed release builds (`./gradlew :app:testDebugUnitTest` and `./gradlew assembleDebug` work without a keystore). See `docs/contributing.md`.

### Known limits

- **Automated checks:** core logic is covered by JVM unit tests (`:app:testDebugUnitTest`) and debug builds in GitHub Actions; on-device smoke testing is still recommended before tagging a release.
- Translation downloads a ~30 MB model on first use and needs Google Play services.
- Read-aloud needs an Arabic voice installed on the phone.
- The "MB saved" figure is an **estimate** from the blocked resource type; Gecko
  does not report the size of a request it never made.

---

## الرخصة / License

كود التطبيق ملك أحمد عيد. uBlock Origin مضمّن بترخيص GPLv3 (انظر
`app/src/main/assets/extensions/ublock/LICENSE.txt`). خط Almarai بترخيص OFL
(`app/src/main/assets/almarai-OFL.txt`). Mozilla Readability بترخيص Apache-2.0
(`app/src/main/assets/extensions/wedjat-pages/READABILITY-LICENSE.txt`).

---

## النسخة الاحتياطية والتوقيع · Backup and signing

- **نسخة احتياطية كاملة** من الإعدادات: صفحة الإعدادات ← «نسخة احتياطية كاملة». ملف واحد مشفّر بكلمة سر (12 حرف على الأقل) بيتحفظ في المكان اللي تختاره.
- الملف **فيه كوكيز جلسات دخول**: خزّنه في مكان آمن ومتشاركوش.
- زر **«تحقق من النسخة»** بيفك الملف ويعرض الأقسام من غير ما يلمس بياناتك.
- نزّل الـAPK من صفحة الإصدارات الرسمية بس.
- بصمة شهادة التوقيع (SHA-256): `aa5859367210fff08e67c143bcdacf8661cff963c3466b1b926819116b62ee97`
- **المفتاح القديم مكشوف** (كان في تاريخ الريبو). من 0.4.0 التوقيع بمفتاح جديد، فالترقية لـ0.4.0 بتحتاج إعادة تثبيت — اعمل نسخة احتياطية الأول.

- **Full backup** lives in Settings: one password-encrypted file (12 characters minimum) saved to a folder you pick.
- That file **contains login session cookies**: keep it safe, never share it.
- **Check a backup** decrypts the file and lists its sections without touching your data.
- Download the APK only from the official releases page.
- Signing certificate SHA-256: `aa5859367210fff08e67c143bcdacf8661cff963c3466b1b926819116b62ee97`
- **The old signing key is exposed** (it lived in this repository's history). From 0.4.0 releases are signed with a new key, so moving to 0.4.0 needs a reinstall. Make a backup first.
