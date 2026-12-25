# MyBudgetBook Pro — ميزانيتي برو

نسخة **مستقلة ومعاد تسميتها** من تطبيق [MyExpenses](https://github.com/mtotschnig/MyExpenses) مفتوح المصدر (GPL-3.0)، مع واجهة عربية كاملة ودعم RTL.
المعرّف الجديد: `com.maxaseel.mybudgetpro` — الاسم الظاهر: **ميزانيتي برو** (MyBudgetBook Pro).

> التطبيق مبني من الشيفرة الأصلية لـ MyExpenses (Kotlin/Java، Jetpack Compose، Room، ميزات ديناميكية) مع تغيير الحزمة والهوية والاسم فقط. جميع الحقوق محفوظة لمؤلفي MyExpenses الأصليين بموجب GPL-3.0.

## المزايا

- إدارة حسابات متعددة (نقدي، بنك، بطاقات ائتمان، تحويلات، عملات متعددة).
- معاملات مصروفات ودخل، معاملات متكررة، قوالب، معاملات مجزأة (Split).
- فئات هرمية، أنواع دفع، أشخاص/مجموعات، وسوم.
- ميزانيات متكررة مع ترحيل الرصيد (Rollover) وتجاوزات مخصصة لكل فترة.
- أهداف ادخار، تقرير الرصيد، نظرة عامة شهرية، إحصائيات ورسم دائري/أعمدة/خطي.
- تقويم للمعاملات والتدفقات اليومية.
- تصدير PDF/HTML/Excel/CSV/QIF واستيراد CSV/QIF/Grisbi.
- نسخ احتياطي مشفّر بملفات *.mhs ومزامنة سحابية (Dropbox/WebDAV/OneDrive) وميزة OCR لمسح الإيصالات.
- حماية بكلمة مرور/بصمة، ودجت لتسجيل المعاملات من الشاشة الرئيسية، واختصارات سريعة.

## البناء

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:1f9dfa1acb04e784c5ace5dc05b7b4ee17cb87cc7d37ba8598242c1a1aff5c31 -->

### عبر GitHub Actions

الرفع إلى `main` يشغّل **Build MyBudgetBook Pro APK**، ويمكن أيضًا تشغيله يدويًا عبر `workflow_dispatch`. ينشر سير العمل حزمة موقعة لكل معمارية، ويتحقق من ألا تتجاوز كل حزمة 15 ميغابايت ويشغّل اختبارات JVM.

من **Artifacts** اختر `MyBudgetBook-Pro-arm64-v8a-apk` لمعظم الهواتف الحديثة. تتوفر أيضًا حزم `armeabi-v7a` و`x86_64` و`x86` للأجهزة المطابقة.

### محليًا

يتطلب Java 21 وAndroid SDK (platform 37.2). اختر المعمارية التي يستعملها جهازك:
```sh
./gradlew -PreleaseAbi=arm64-v8a myExpenses:packageExternReleaseUniversalApk
./gradlew myExpenses:testExternDebugUnitTest
```

<!-- /coderabbit-ai-generated:v1 -->

## الرخصة

GPL-3.0 — انظر [Licence.md](Licence.md). المشروع الأصلي: https://github.com/mtotschnig/MyExpenses
