# MyBudgetBook Pro — ميزانيتي برو

نسخة **مستقلة ومعاد تسميتها** من تطبيق MyExpenses مفتوح المصدر (GPL-3.0)، مع واجهة عربية كاملة ودعم RTL.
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

<!-- coderabbit-ai-generated-section:v1:158d151e3b8d4661cac7302b648deb58b46ca390166ec01ea830eb1fcb3d0f54 -->

<!-- coderabbit-ai-generated:v1 -->

<!-- coderabbit-ai-generated-section:v1:05e82ca39582557222f542f7c4ddbd76110782be6e55dc6e3e92e43dd4a78ed6 -->

### عبر GitHub Actions

الرفع إلى `main` يشغّل **Build MyBudgetBook Pro APK**، ويمكن أيضًا تشغيله يدويًا عبر `workflow_dispatch`. ينشئ سير العمل حزمة APK واحدة للمعماريات `arm64-v8a` و`armeabi-v7a` و`x86` و`x86_64`. يتحقق من وجود المكتبات لكل معمارية وألا يتجاوز الحجم 16 ميغابايت، ويشغّل اختبارات JVM.

من **Artifacts** اختر `MyBudgetBook-Pro-universal-apk`.

### محليًا

يتطلب البناء Java 21 وAndroid SDK (platform 37.2). لبناء حزمة تشمل المعماريات الأربع:
```sh
./gradlew myExpenses:packageExternReleaseUniversalApk
./gradlew myExpenses:testExternDebugUnitTest
```

<!-- /coderabbit-ai-generated:v1 -->

<!-- /coderabbit-ai-generated:v1 -->

## الرخصة

GPL-3.0 — انظر [Licence.md](Licence.md).
