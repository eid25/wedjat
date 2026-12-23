# التنزيلات ووضع القراءة — قواعد مشتركة واختبارات

Downloads and reader mode already ship in 0.3.3; this branch makes their rules
shared, saved and tested. It adds no new screen and no new engine surface.

## إيه اللي اتغير

- **التسمية والاستكمال في مكان واحد.** `DownloadNames` (اسم الملف من الهيدر أو
  اللينك، مجلد التنزيل، نوع الملف)، `DownloadHistory` (السجل اللي بيتحفظ بين
  التشغيلات) و`ResumePlan` (قرار الاستكمال من رد السيرفر) بقوا كود Kotlin عادي،
  و`DownloadManager` بيكمّل التنزيل نفسه بس.
- **416 بقى يبدأ الملف من الأول** بدل ما يسيب جزء ناقص يعيد نفس الفشل كل مرة.
- **الـ referer بقى صفحة الموقع** اللي طلبت الملف (كان بيقرأ هيدر مش موجود في
  الردود)، فالاستكمال بعد إعادة التشغيل بيعدّي على المواقع اللي بتفحص Referer.
- **وضع القراءة بيفتكر:** حجم الخط والثيم (ورق/سيبيا/ليلي) في مخزن `wedjat_reader`
  ويرجعوا بعد إعادة التشغيل.
- **القوائم المرقّمة بتعرض أرقامها** (بأرقام عربية-هندية في RTL) بدل «•» لكل عنصر.
- **الباك اب بقى شامل:** قايمة المخازن انتقلت لـ `core/PrefsFiles.kt` وضافت
  `wedjat_downloads`، `wedjat_library`، `wedjat_extras`، `wedjat_privacy`،
  `wedjat_reader`. قبل كده الاسترجاع كان بيرمي سجل التنزيلات وقائمة القراءة
  وإعدادات الإضافات والخصوصية.

## الاختبارات

`app/src/test/java/com/eid/wedjat/` — 53 اختبار JUnit 4 على JVM، من غير جهاز:

| الملف | بيغطي |
| --- | --- |
| `core/PrefsFilesTest` | كل مخزن بيتكتب إما في الباك اب أو مستبعد بسبب، ومفيش اسم مكرر |
| `engine/DownloadNamesTest` | أسماء من الهيدر (UTF-8 ومقتبسة)، من اللينك، عربي ومشفّر، المجلد، نوع الملف |
| `engine/DownloadHistoryTest` | السجل بيرجع زي ما كان، الجاري يتحفظ متوقف، الملغي بيتشال، الصفوف القديمة ما تكسرش القايمة |
| `engine/ResumePlanTest` | 206 / 200 / 416 / أخطاء، ومع/بدون Content-Length |
| `engine/ReaderExtractorTest` | ترقيم القوائم، اتجاه النص، عدد الكلمات، وقت القراءة، تقطيع الصوت، الجداول |
| `engine/ReaderDisplayTest` | حدود حجم الخط، القيم التالفة، رجوع الإعداد المحفوظ |

التشغيل: `gradle :app:testDebugUnitTest` (محتاج JDK 17 وAndroid SDK 37.2 زي البناء).
