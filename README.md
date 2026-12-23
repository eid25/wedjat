# Wedjat · وِجات

عين حورس اللي رجعت سليمة. متصفح أندرويد بيشتغل على محرك فايرفوكس (GeckoView)،
وحجب الإعلانات جواه مش إضافة اختيارية — هو أساس التطبيق.

A private Android browser built on Firefox's engine (GeckoView). Ad blocking is
not an optional add-on: it is the point.

---

## عربي

### المميزات الحالية

- **محرك GeckoView 162** (محرك فايرفوكس) — مش WebView.
- **uBlock Origin 1.78 مدمج** جوه التطبيق، بيتحمّل مع أول تشغيل.
- **عدّاد حجب حقيقي** جوه الكبسولة: الرقم جاي من badge الإضافة نفسها، مش تمثيل.
- **تشغيل/إيقاف الحجب** من الكبسولة أو من الإعدادات، وبيوقف الإضافة فعليًا.
- **تبويبات متعددة** (حتى ٢٠)، كل واحد بجلسة GeckoView منفصلة، وإغلاق التبويبات
  الخلفية لما الذاكرة تقل.
- **إعدادات** بنفس لغة التصميم: محرك البحث (جوجل/دك دك جو/بينج/ياندكس)، الإشعارات،
  الإضافات، الخصوصية.
- **تركيب إضافات** من addons.mozilla.org أو من ملف XPI محلي، مع تعطيل/مسح.
- **إشعارات**: لما التنزيل يخلص، ولإشعارات المواقع اللي تسمح لها.
- **تنزيل الملفات** لمجلد Downloads مع إشعار عند الانتهاء.
- **خصوصية**: حماية تتبع صارمة، عزل كوكيز لكل موقع، حذف كوكيز التبويب عند قفله،
  منع الإعلانات المنبثقة والتشغيل التلقائي، رفض إشعارات المواقع افتراضيًا.
- **أيقونة adaptive** بخلفية `#2B3FD6` ورمز عين حورس، مع نسخة monochrome.

### التركيب

1. نزّل الـ APK.
2. افتحه واسمح بالتثبيت من مصدر غير معروف لما أندرويد يطلب.
3. أول تشغيل: التطبيق بيركّب uBlock ويجهّز المحرك — ثانية أو اتنين.

### البناء من المصدر

```
export JAVA_HOME=<jdk17>
export ANDROID_HOME=<android-sdk-37.2>
./gradlew assembleRelease
```

يحتاج JDK 17، Android SDK platform 37.2، build-tools 36. التفاصيل في `docs/contributing.md`.

---

## English

### What works today

- **GeckoView 162** engine (Firefox's engine), not WebView.
- **uBlock Origin 1.78 built in**, installed on first launch.
- **A real blocked counter** inside the capsule, fed by the extension's own badge.
- **Blocking on/off** from the capsule or settings; it disables the extension itself.
- **Tabs** up to 20, each with its own GeckoView session; background sessions are
  closed when memory is tight.
- **Settings** in the same visual language: search engine (Google / DuckDuckGo /
  Bing / Yandex), notifications, extensions, privacy.
- **Extension installs** from addons.mozilla.org or a local XPI, with disable/remove.
- **Notifications**: download finished, and web notifications for sites you allow.
- **Downloads** saved to Downloads with a completion notification.
- **Privacy**: strict tracking protection, cookie isolation per site, cookies cleared
  when a tab closes, popup and autoplay blocking, web notifications denied by default.
- **Adaptive icon** (`#2B3FD6` background, Eye of Horus mark, monochrome variant).

### Install

1. Download the APK.
2. Open it and allow installs from unknown sources when Android asks.
3. First launch installs uBlock and boots the engine.

### Build

Needs JDK 17, Android SDK platform 37.2 and build-tools 36. See `docs/contributing.md`.

---

## الرخصة / License

كود التطبيق ملك أحمد عيد. uBlock Origin مضمّن بترخيص GPLv3 (انظر
`app/src/main/assets/extensions/ublock/LICENSE.txt`). خط Almarai بترخيص OFL
(`app/src/main/assets/almarai-OFL.txt`).
