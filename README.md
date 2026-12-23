# Wedjat · وِجات

عين حورس اللي رجعت سليمة. متصفح أندرويد على محرك فايرفوكس (GeckoView)، والحجب
جواه جزء من التطبيق نفسه، مش إضافة بتركبها بعدين.

A private Android browser built on Firefox's engine (GeckoView). Blocking is part
of the browser, not an add-on you install later.

**آخر إصدار / latest release:** [v0.5.0](https://github.com/eid25/wedjat/releases/tag/v0.5.0)

**توثيق / Docs:** [المعمارية](docs/architecture.md) ·
[البناء والاختبار](docs/build-and-test.md) · [المساهمة](docs/contributing.md) ·
[حدود الواجهة](docs/ui-seam.md) · [السجل والإشارات](docs/library.md) ·
[التنزيل والقارئ](docs/downloads-and-reader.md) ·
[اختبارات الصور](docs/screenshot-tests.md)

---

## عربي

### المميزات الحالية (0.5.0)

**المحرك والحجب**
- **GeckoView 162** (محرك فايرفوكس)، مش WebView.
- **uBlock Origin 1.78 مدمج** جوه التطبيق وبيتركّب مع أول تشغيل.
- **عدّاد حجب حقيقي** جوه الكبسولة، الرقم جاي من badge الإضافة نفسها.
- **شاشة خصوصية كاملة:** إعلانات ومتتبعات (ETP صارم)، سكربتات، صور، صور على
  الداتا، نوافذ منبثقة، فيديو تلقائي، referrer، منع البصمة (مقفول افتراضيًا)،
  عزل كوكيز، حذف الكوكيز عند القفل، ورفض إشعارات المواقع.
- **قائمة بيضاء لكل موقع**، و**«الموقع مش شغال»** (إيقاف الحماية ٣٠ دقيقة لموقع واحد).
- **تقرير أسبوعي:** إعلانات ومتتبعات وميجا موفّرة (تقدير) وأكتر المواقع.

**التبويبات**
- **بلا سقف:** القائمة بتاخد كل التابات، ٤ جلسات Gecko حيّة بس، والباقي بيتحفظ
  (لينك + عنوان + سكرول + مجموعة + تثبيت) ويرجع زي ما كان.
- مجموعات، تثبيت، بحث في التبويبات، استرجاع بعد قفل التطبيق، وإعادة فتح آخر
  ٢٥ تبويب مقفول.
- شريط تقدم حقيقي فوق الصفحة، وفتح لينك في تبويب خلفي من الضغط المطوّل.

**حاويات الكوكيز (جديد في 0.5.0، اختياري ومقفول افتراضيًا)**
- كل موقع له جرة كوكيز لوحده: تابين على نفس الموقع بيتشاركوا الدخول، وموقعين
  مختلفين عمرهم ما بيتشاركوا جرة.
- الحاوية بتتحدد من اسم الموقع نفسه، فبتفضل زي ما هي بعد إعادة تشغيل التطبيق.

**الخزنة والباسوردات**
- **خزنة محلية مشفّرة** (AES-GCM ومفتاحها في Android Keystore). مفيش سيرفر
  ومفيش نسخة سحابية: الباسورد اللي بيتحفظ هنا موجود على التليفون ده بس.
- **تعبئة تلقائية** عن طريق واجهة Autofill بتاعة GeckoView نفسها، من غير أي
  JavaScript محقون في الصفحة، وسؤال «أحفظ الباسورد؟» لما الفورم يتبعت.
- **قفل ببصمة الإصبع مع مهلة:** كل مرة، دقيقة، ٥ دقايق، أو ربع ساعة.
- **تصدير واستيراد** بصيغة JSON أو CSV (زي Chrome وBitwarden)، والتصدير بيمر على
  منتقي الملفات مع تحذير صريح إن الملف فيه باسوردات مكشوفة.
- مطابقة الموقع في اتجاه واحد: باسورد محفوظ لـ`example.com` بيغطي فروعه، مش العكس.

**الإيماءات (جديد في 0.5.0)**
- **شريط إيماءات تحت الكبسولة:** سحب لليسار، لليمين، لفوق، لتحت، وضغطة، وكل
  واحدة بتتربط بأي فعل من ٩ أفعال (رجوع، تقدّم، تحميل، تاب جديد، قفل التاب،
  التابات، بحث، أول الصفحة، آخر الصفحة).
- لو الفعل محجوز لإيماءة تانية، الاتنين بيتبادلوا مكانهم بدل ما واحدة تبقى ميتة.
- الإعداد بيتحفظ، والشريط نفسه ينفع يتقفل.

**الحافظة والمواقع المتشابهة (جديد في 0.5.0)**
- **مسح الحافظة تلقائيًا** بعد ١٥ أو ٣٠ ثانية، دقيقة، أو دقيقتين، أو أبدًا. وبيمسح
  النسخة اللي هو حطها بس: لو نسخت حاجة تانية، بتاعتك هي اللي بتفضل.
- **تحذير من المواقع المتشابهة:** `faceb00k.com`، `pay-pal.com`، `gooogle.com`،
  `google.cm`. المقارنة بتتم مع قائمة مواقع مشهورة (منها بنوك ومحافظ مصرية)،
  والتحذير بيظهر قبل ما الصفحة تفتح. ينفع يتقفل من الإعدادات.

**التنزيل**
- مدير تنزيل بإيقاف واستكمال، إشعارات تقدّم، ومجلد مخصص.
- حفظ الصفحة أوفلاين، «حوّلها PDF»، تنزيل كل صور الصفحة، وفيديو الصفحة.

**القراءة والبحث**
- **وضع قراءة** بيستخرج المقال بنفسه (Mozilla Readability): عنوان، كاتب، وقت
  قراءة، جداول، صور.
- **قائمة قراءة واقتباسات**، قراءة صوتية، ترجمة على الجهاز (ML Kit).
- **بحث سريع** بمحرّكات مبدلة (جوجل، دك دك جو، بينج، ياندكس) وإضافة محرّك مخصص،
  بحث في الصفحة، بحث بالصورة، واقتراحات في شريط العنوان من السجل والإشارات.

**الإضافات**
- تركيب من addons.mozilla.org أو من ملف XPI على تليفونك.
- أي تركيب أو تحديث بيسألك الأول: الصلاحيات بالعربي، كل المواقع اللي توصلها،
  البيانات اللي بتجمعها، والوضع الخاص (مش مسموح). «متسمحش» يعني مفيش تثبيت.
- تعطيل ومسح أي إضافة، وuBlock المدمج مستثنى من السؤال لأنه جزء من التطبيق.

**الواجهة**
- كبسولة زجاجية ٦٨dp والعدّاد جواها، خط Almarai، أرقام عربية-هندية.
- **مبدّل عربي/إنجليزي:** الافتراضي لغة الجهاز، والاتجاه (RTL/LTR) بيتبع الاختيار.
- أيقونة adaptive بخلفية `#2B3FD6` ورمز عين حورس، مع نسخة monochrome.

**النسخة الاحتياطية**
- نسخة كاملة مشفّرة بكلمة سر (١٢ حرف على الأقل): ملف واحد بيوصف نفسه، إيه اللي
  اتضمّن وإيه اللي اتخطى وليه.
- زر «تحقق من النسخة» بيفك الملف ويعرض الأقسام من غير ما يلمس بياناتك.

### التركيب

1. نزّل الـAPK من [صفحة الإصدارات](https://github.com/eid25/wedjat/releases).
2. افتحه واسمح بالتثبيت من مصدر غير معروف لما أندرويد يطلب.
3. أول تشغيل: التطبيق بيركّب uBlock وإضافة صفحاته ويجهّز المحرك.

### البناء والاختبار

```
export JAVA_HOME=<jdk17>
export ANDROID_HOME=<android-sdk with platform 37.2 + build-tools 36>
./gradlew :app:assembleDebug          # بناء
./gradlew :app:testDebugUnitTest      # ١٣٩ اختبار وحدة
```

التفاصيل الكاملة (التوقيع، الـrelease، اختبارات الصور، وسير عمل الإيميوليتر) في
[`docs/build-and-test.md`](docs/build-and-test.md).

### حدود معروفة

- **لسه مفيش تجربة كاملة على تليفون حقيقي:** كل إصدار بيتأكد بالبناء، واختبارات
  JVM، واختبارات صور للواجهة، وسير عمل على إيميوليتر، مش بتشغيل يومي على جهاز.
- **حاويات الكوكيز مقفولة افتراضيًا**، وبتتحدد من عنوان التاب.
- الترجمة بتنزّل موديل ~٣٠ ميجا أول استخدام ومحتاجة خدمات جوجل بلاي.
- القراءة الصوتية محتاجة صوت عربي مثبّت على الجهاز.
- «ميجا موفّرة» **تقدير** من نوع الملف الممنوع، Gecko مش بيقول حجم الرد اللي منعه.

---

## English

### What works today (0.5.0)

**Engine and blocking**
- **GeckoView 162** (Firefox's engine), not WebView.
- **uBlock Origin 1.78 built in**, installed on first launch.
- **A real blocked counter** inside the capsule, fed by the extension's own badge.
- **A full privacy screen:** ads and trackers (strict ETP), scripts, images, images
  on mobile data, popups, autoplay, referrer, fingerprinting resistance (off by
  default), cookie isolation, clear-on-close, and site notifications denied.
- **A per-site allow list**, and **"this site is broken"** (a 30-minute pause for
  one site).
- **A weekly report:** ads, trackers, estimated MB saved, and the top sites.

**Tabs**
- **No cap:** every tab lives in the list, 4 live Gecko sessions, the rest saved (URL,
  title, scroll, group, pin) and restored exactly where they were.
- Groups, pinning, tab search, restore after the app is killed, and reopening the
  last 25 closed tabs.
- A real progress bar above the page, and long-press to open a link in a
  background tab.

**Cookie containers (new in 0.5.0, opt-in and off by default)**
- Each site gets its own cookie jar: two tabs on the same site share a login, two
  different sites never share a jar.
- The jar is derived from the site name itself, so it survives a restart.

**Vault and passwords**
- **A local, encrypted vault** (AES-GCM, key held by the Android Keystore). No
  server and no cloud copy: a password saved here exists on this phone.
- **Autofill through GeckoView's own Autofill API**, with no JavaScript injected
  into the page, and a "save this login?" prompt when a form is submitted.
- **A fingerprint lock with a timeout:** every time, 1 minute, 5 minutes, or 15.
- **Export and import** as JSON or CSV (Chrome and Bitwarden style). Export goes
  through the file picker with an explicit warning that the file holds passwords
  in clear text.
- Host matching runs one way: a login saved for `example.com` covers its
  subdomains, not the reverse.

**Gestures (new in 0.5.0)**
- **A gesture bar under the capsule:** swipe left, right, up, down and tap, each
  bound to any of 9 actions (back, forward, reload, new tab, close tab, tabs,
  search, top of page, bottom of page).
- If an action is already taken, the two gestures swap instead of leaving one
  dead. The setup is saved, and the bar itself can be turned off.

**Clipboard and lookalike sites (new in 0.5.0)**
- **The clipboard clears itself** after 15 or 30 seconds, a minute, two minutes,
  or never. It only removes the copy it made: if you copied something else, yours
  stays.
- **A lookalike-domain warning** for `faceb00k.com`, `pay-pal.com`, `gooogle.com`,
  `google.cm`. Hosts are compared against a list of everyday sites (Egyptian banks
  and wallets included), and the warning shows before the page loads. It can be
  turned off in settings.

**Downloads**
- A download manager with pause and resume, progress notifications, and a custom
  folder.
- Save page offline, save as PDF, all page images, and the page video.

**Reader and search**
- **Reader mode** with its own article extraction (Mozilla Readability): title,
  byline, reading time, tables, images.
- **A reading list and quotes**, read-aloud, and on-device translation (ML Kit).
- **Quick search** with switchable engines (Google, DuckDuckGo, Bing, Yandex) and a
  custom one, find in page, reverse image search, and address suggestions ranked
  from history and bookmarks.

**Extensions**
- Install from addons.mozilla.org or from a local XPI file.
- Every install or update asks first: permissions in Arabic, every site it can
  reach, the data it says it collects, and private browsing (not granted).
  Declining means no install.
- Disable or remove any extension. The built-in uBlock is exempt because it ships
  with the app.

**Interface**
- A 68dp glass capsule with the counter inside it, Almarai, Arabic-Indic digits.
- **An Arabic/English switcher:** the default follows the phone, and the layout
  direction follows the choice.
- Adaptive icon (`#2B3FD6` background, Eye of Horus mark, monochrome variant).

**Backup**
- One password-encrypted full backup (12 characters minimum) that describes what
  it contains and what it skipped.
- **Check a backup** decrypts the file and lists its sections without touching
  your data.

### Install

1. Download the APK from [Releases](https://github.com/eid25/wedjat/releases).
2. Open it and allow installs from unknown sources when Android asks.
3. First launch installs uBlock and its page-tools extension and boots the engine.

### Build and test

```
export JAVA_HOME=<jdk17>
export ANDROID_HOME=<android-sdk with platform 37.2 + build-tools 36>
./gradlew :app:assembleDebug          # build
./gradlew :app:testDebugUnitTest      # 139 unit tests
```

Signing, the release build, the screenshot tests and the emulator workflow are in
[`docs/build-and-test.md`](docs/build-and-test.md).

### Known limits

- **No full run on a real phone yet:** every release is verified by the build, the
  JVM tests, the screenshot tests and the emulator workflow, not by daily use on a
  device.
- **Cookie containers are off by default**, and the jar is picked from the tab's
  address.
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

App code is Ahmed Eid's. uBlock Origin ships under GPLv3, Almarai under the OFL,
and Mozilla Readability under Apache-2.0 (paths above).

---

## النسخة الاحتياطية والتوقيع · Backup and signing

- **نسخة احتياطية كاملة** من الإعدادات: صفحة الإعدادات ← «نسخة احتياطية كاملة».
  ملف واحد مشفّر بكلمة سر (١٢ حرف على الأقل) بيتحفظ في المكان اللي تختاره.
- الملف **فيه كوكيز جلسات دخول**: خزّنه في مكان آمن ومتشاركوش.
- زر **«تحقق من النسخة»** بيفك الملف ويعرض الأقسام من غير ما يلمس بياناتك.
- نزّل الـAPK من صفحة الإصدارات الرسمية بس.
- بصمة شهادة التوقيع (SHA-256): `aa5859367210fff08e67c143bcdacf8661cff963c3466b1b926819116b62ee97`
- **المفتاح القديم مكشوف** (كان في تاريخ الريبو). من 0.4.0 التوقيع بمفتاح جديد،
  فالترقية لـ0.4.0 أو بعدها من 0.3.7 أو أقدم بتحتاج إعادة تثبيت. اعمل نسخة
  احتياطية الأول.

- **Full backup** lives in Settings: one password-encrypted file (12 characters
  minimum) saved to a folder you pick.
- That file **contains login session cookies**: keep it safe, never share it.
- **Check a backup** decrypts the file and lists its sections without touching
  your data.
- Download the APK only from the official releases page.
- Signing certificate SHA-256: `aa5859367210fff08e67c143bcdacf8661cff963c3466b1b926819116b62ee97`
- **The old signing key is exposed** (it lived in this repository's history). From
  0.4.0 releases are signed with a new key, so moving to 0.4.0 or later from 0.3.7
  or older needs a reinstall. Make a backup first.
