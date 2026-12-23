# البناء والاختبار · Build and test

من نسخة نضيفة من الريبو لحد APK موقّع، ومن أول اختبار وحدة لحد سير عمل
الإيميوليتر. كل الأوامر من جذر الريبو.

From a clean checkout to a signed APK, and from the first unit test to the
emulator workflow. Every command runs from the repo root.

---

## عربي

### اللي محتاجه

| الحاجة | النسخة | ليه |
| --- | --- | --- |
| JDK | 17 | `compileOptions` و`jvmTarget` الاتنين 17 |
| Android SDK | platform 37 (minor 2) | `compileSdk = 37` و`compileSdkMinor = 2` |
| build-tools | 36 | اللي الـAGP بيستخدمه |
| Gradle | 9.9.4 | الـwrapper موجود في الريبو (`./gradlew`) |
| Android Gradle Plugin | 9.5.3 | Kotlin مدمج جواه، **ماتضيفش** `kotlin.android` |
| GeckoView | 162.0.20261218144139 | من `maven.mozilla.org`، arm64-v8a بس |

ظبّط المسارات:

```
export JAVA_HOME=<jdk17>
export ANDROID_HOME=<android-sdk with platform 37.2 and build-tools 36>
# أو حط sdk.dir في local.properties (مستثنى من الريبو)
```

أول بناء بينزّل تبعيات GeckoView (حوالي ١٠٠ ميجا) من `maven.mozilla.org`، فمحتاج
شبكة. مفيش NDK ومفيش خطوة native.

### البناء

```
./gradlew :app:assembleDebug
# app/build/outputs/apk/debug/app-debug.apk

./gradlew :app:assembleRelease
# app/build/outputs/apk/release/app-release.apk
```

الـAPK كبير (حوالي ١٥٠ ميجا) لأن GeckoView بتتعبأ زي ما هي، ومفيش shrink أو
minify في الـrelease. ده مقصود: تقليل الحجم بيستهلك وقت ومخاطرة من غير مكسب
حقيقي في متصفح محركه كده.

**التوقيع:** الـrelease بيقرأ `keys/keystore.properties` (المجلد `keys/` مستثنى
من الريبو). الملف محتاج أربع قيم:

```
storeFile=keys/wedjat-release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

لو الملف مش موجود، الـrelease بيتبني من غير توقيع وبيقعد غير قابل للتركيب.
بصمة الشهادة الحالية موجودة في [`../README.md`](../README.md).

**الإيميوليتر:** الـrelease arm64 بس. لو عايز تبني لجهاز إيميوليتر x86_64:

```
./gradlew :app:assembleDebug -PciAbi=true
```

`-PciAbi=true` بيضيف `geckoview-x86_64` جنب نسخة arm64، ومستخدم في سير العمل
اللي تحت.

### الاختبارات

```
./gradlew :app:testDebugUnitTest
```

**١٣٩ اختبار JUnit 4** على JVM، من غير جهاز ولا إيميوليتر. القاعدة اللي
بتخلّي ده ممكن: `com.eid.wedjat.library` مفيهوش أي import لأندرويد، فقواعد
التصفح بتتختبر ككود Kotlin عادي. `app/src/test` فيه كمان DAOs في الذاكرة بنفس
عقد النسخ اللي في SQLite.

| الملف | بيغطي |
| --- | --- |
| `library/SiteContainersTest` | اسم الموقع القابل للتسجيل، اللواحق المتعددة، والحاوية المشتركة |
| `library/HostMatchTest` | مطابقة الموقع في اتجاه واحد |
| `library/TyposquatTest` | الحروف المتشابهة، الشرطة، فرق حرف، واللاحقة الغلط |
| `library/GestureBarModelTest` | الحفظ والقراءة، والتبادل عند تعارض فعلين |
| `library/ClipboardPolicyTest` | المدد، والمسح لما النص لسه بتاعنا |
| `library/VaultLockPolicyTest` | مهلة القفل، وإعادة القفل |
| `library/HistoryStoreTest`, `HistoryDaysTest`, `HistoryRank` | دمج الزيارات، تجميع الأيام، والترتيب |
| `library/BookmarkStoreTest`, `AddressSuggestionsTest` | الإشارات والمجلدات، واقتراحات الشريط |
| `library/TextFoldTest`, `JsonTest`, `UrlToolsTest` | طي العربي، JSON، وأدوات اللينك |
| `engine/DownloadNamesTest`, `DownloadHistoryTest`, `ResumePlanTest` | التسمية، السجل، وقرار الاستكمال (206/200/416) |
| `engine/ReaderExtractorTest`, `ReaderDisplayTest` | استخراج المقال، القوايم، وحجم الخط |
| `engine/ExtensionPermissionsTest` | وصف صلاحيات الإضافة، والرفض لما مفيش إجابة |
| `core/PrefsFilesTest` | كل مخزن إما في النسخة الاحتياطية أو مستبعد بسبب |

**اختبارات الصور** (الواجهة مرسومة على JVM وبتطلع PNG): الشرح الكامل في
[`screenshot-tests.md`](screenshot-tests.md). الهارنس نفسه على فرع
`test/screenshots`، مش على `release-0.5.0`:

```
./gradlew :app:testDebugUnitTest --tests 'com.eid.wedjat.screenshots.*'
```

أول تشغيل بينزّل `android-all` بتاع Robolectric لـAPI 35 (حوالي ١٢٠ ميجا).

**الإيميوليتر على GitHub Actions:** `.github/workflows/emulator.yml` بيبني
`-PciAbi=true`، يشغّل إيميوليتر API 34 (Pixel 6)، ويمشي
`.github/scripts/emulator-checks.sh` اللي بيدوس على الشاشة ويصوّر ويسجّل كل
فحص في `ci-out/summary.txt`، والصور بتتحفظ كـartifact. بيشتغل على `main` و
`fix/insets` ويدوي من تبويب Actions.

### نضّف وابنِ من الأول

```
./gradlew clean
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

### لو البناء وقع

- **`SDK location not found`:** مفيش `ANDROID_HOME` ولا `local.properties`.
- **`Could not resolve org.mozilla.geckoview`:** الشبكة أو `maven.mozilla.org`
  مش متاح؛ المستودع مضاف في `settings.gradle.kts`.
- **إضافة uBlock بتشتغل من غير لغات:** الـ`ignoreAssetsPattern` في
  `app/build.gradle.kts` موجود عشان مايشيلش `_locales`؛ متغيّرهوش.
- **`kotlin-android` plugin error:** AGP 9.5.3 جواه Kotlin، والإضافة الزيادة
  بتكسر البناء.

---

## English

### What you need

| Thing | Version | Why |
| --- | --- | --- |
| JDK | 17 | `compileOptions` and `jvmTarget` are both 17 |
| Android SDK | platform 37 (minor 2) | `compileSdk = 37`, `compileSdkMinor = 2` |
| build-tools | 36 | what AGP uses here |
| Gradle | 9.9.4 | the wrapper is in the repo (`./gradlew`) |
| Android Gradle Plugin | 9.5.3 | Kotlin is built in, do **not** add `kotlin.android` |
| GeckoView | 162.0.20261218144139 | from `maven.mozilla.org`, arm64-v8a only |

Set the paths:

```
export JAVA_HOME=<jdk17>
export ANDROID_HOME=<android-sdk with platform 37.2 and build-tools 36>
# or put sdk.dir in local.properties (not in the repo)
```

The first build downloads the GeckoView artifacts (around 100 MB) from
`maven.mozilla.org`, so it needs a network. There is no NDK and no native step.

### Build

```
./gradlew :app:assembleDebug
# app/build/outputs/apk/debug/app-debug.apk

./gradlew :app:assembleRelease
# app/build/outputs/apk/release/app-release.apk
```

The APK is large (about 150 MB) because GeckoView is packaged as it is, and the
release build does no shrinking or minifying. That is deliberate: shrinking costs
build time and adds risk for little gain in a browser whose engine is that size.

**Signing:** the release build reads `keys/keystore.properties` (the `keys/`
folder is git-ignored). It needs four values:

```
storeFile=keys/wedjat-release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Without that file the release build produces an unsigned APK that will not
install. The current certificate fingerprint is in [`../README.md`](../README.md).

**Emulator:** releases are arm64 only. For an x86_64 emulator:

```
./gradlew :app:assembleDebug -PciAbi=true
```

`-PciAbi=true` adds `geckoview-x86_64` next to the arm64 one and is what the
workflow below uses.

### Tests

```
./gradlew :app:testDebugUnitTest
```

**139 JUnit 4 tests** on the JVM, no device and no emulator. What makes that
possible is the rule that `com.eid.wedjat.library` has no Android imports, so the
browser's rules run as ordinary Kotlin. `app/src/test` also holds in-memory DAOs
that follow the same contract as the SQLite ones.

| File | Covers |
| --- | --- |
| `library/SiteContainersTest` | registrable host, multi-part suffixes, the shared jar |
| `library/HostMatchTest` | one-way host matching |
| `library/TyposquatTest` | homoglyphs, hyphenation, one edit, wrong TLD |
| `library/GestureBarModelTest` | save and read back, swapping on a conflict |
| `library/ClipboardPolicyTest` | the durations, and clearing only our own copy |
| `library/VaultLockPolicyTest` | the lock timeout and the relock |
| `library/HistoryStoreTest`, `HistoryDaysTest`, `HistoryRank` | visit merging, day grouping, ranking |
| `library/BookmarkStoreTest`, `AddressSuggestionsTest` | bookmarks and folders, address suggestions |
| `library/TextFoldTest`, `JsonTest`, `UrlToolsTest` | Arabic folding, JSON, URL tools |
| `engine/DownloadNamesTest`, `DownloadHistoryTest`, `ResumePlanTest` | naming, the kept list, resume decisions (206/200/416) |
| `engine/ReaderExtractorTest`, `ReaderDisplayTest` | article extraction, lists, font size |
| `engine/ExtensionPermissionsTest` | describing an extension's permissions, refusal when unanswered |
| `core/PrefsFilesTest` | every store is either backed up or skipped with a reason |

**Screenshot tests** (the UI drawn on the JVM to PNG) are documented in
[`screenshot-tests.md`](screenshot-tests.md). The harness lives on the
`test/screenshots` branch, not on `release-0.5.0`:

```
./gradlew :app:testDebugUnitTest --tests 'com.eid.wedjat.screenshots.*'
```

The first run downloads Robolectric's `android-all` for API 35 (about 120 MB).

**Emulator on GitHub Actions:** `.github/workflows/emulator.yml` builds with
`-PciAbi=true`, boots an API 34 Pixel 6 emulator and runs
`.github/scripts/emulator-checks.sh`, which taps through the screens, takes
screenshots and writes one line per check to `ci-out/summary.txt`; the images are
kept as an artifact. It runs on `main` and `fix/insets`, and by hand from the
Actions tab.

### Clean build

```
./gradlew clean
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

### When the build fails

- **`SDK location not found`:** no `ANDROID_HOME` and no `local.properties`.
- **`Could not resolve org.mozilla.geckoview`:** the network, or
  `maven.mozilla.org` is unreachable; the repository is declared in
  `settings.gradle.kts`.
- **uBlock loads without its languages:** the `ignoreAssetsPattern` in
  `app/build.gradle.kts` exists so `_locales` survives packaging. Do not change
  it.
- **`kotlin-android` plugin error:** AGP 9.5.3 already brings Kotlin; the extra
  plugin breaks the build.
