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

### عبر GitHub Actions

رفع الشيفرة إلى `main` يشغّل تلقائيًا سير العمل **Build MyBudgetBook Pro APK** (أو يدويًا عبر `workflow_dispatch`)، ثم تُنزّل الحزمة من **Artifacts** باسم `MyBudgetBook-Pro-extern-release-universal-apk`.

### محليًا

يتطلب Java 21 و Android SDK (platform 37.2):
```sh
./gradlew myExpenses:packageExternReleaseUniversalApk
```

## الرخصة

GPL-3.0 — انظر [Licence.md](Licence.md). المشروع الأصلي: https://github.com/mtotschnig/MyExpenses
