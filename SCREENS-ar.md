# وصف كامل وتفصيلي لواجهات تطبيق My Budget Book Pro (com.onetwoapps.mybudgetbookprp — الإصدار 2.17.1 / 158)

هذا المستند موجّه لمطوّر أو ذكاء اصطناعي ليعيد بناء تجربة التطبيق المثبّت (My Budget Book Pro، الحزمة `com.onetwoapps.mybudgetbookprp`) داخل مشروع **ميزانيتي برو / MyBudgetBook-Pro** (المبني على MyExpenses). كل شاشة موصوفة من حيث: العناصر المرئية، الحقول، الأزرار، السلوك، والرسائل النصية المستخرجة من موارد التطبيق الأصلي (بالإنجليزية) لتسهيل المطابقة.

المصادر: الدليل الرسمي للتطبيق (hife_en.html)، نصوص الواجهة (strings.commonMain.cvr)، أسماء الأنشطة والـ Providers المستخرجة من APK.

---

## 0. الهوية العامة والتنقّل

- **اللغة الافتراضية**: إنجليزية، مع دعم 13 لغة إضافية (de, nl, pl, fr, tr, cs, es, it, pt, hu, ru, zh-rCN, pt-rPT). **لا توجد واجهة عربية** في التطبيق الأصلي؛ يجب إضافة العربية (RTL) في النسخة الجديدة.
- **الطابع البصري**: Material 3 / Compose، فاتح وداكن (Light / Dark / Automatic)، ألوان قابلة للتخصيص (Primary color، Secondary color)، خطوط قابلة للتخصيص (System font أو خط مخصص)، شاشة بداية Onboarding، بدون إنترنت (صلاحيات الإنترنت غير مطلوبة).
- **أنشطة Android**: `MainActivity` (نقطة الدخول الرئيسية، Compose)، `WidgetConfigurationActivity`، `CrashActivity`، `ProxyBillingActivity` (الشراء).
- **الهيكل الرئيسي (MainActivity)**:
  - **شريط علوي (Top app bar)**: أيقونة القائمة الجانبية (يسار/يمين بحسب اللغة)، عنوان الصفحة الحالية، أيقونة البحث، أيقونة الفلتر (Funnel) تتحوّل إلى **حمراء** عند وجود فلتر مفعّل، أيقونة العين (View options)، أيقونة الآلة الحاسبة، قائمة ثلاث نقاط.
  - **تبويبات (Tabs) قابلة للتهيئة**: Home / Start page، Overview، Transactions، Statistics، Diagram، Calendar، Budgets، Savings goals. التبويبات تُعرض في الوسط، ويمكن ترتيبها أو إخفاؤها أو إظهار أيقوناتها من `Configure tabs` (سحب وإفلات بالضغط المطوّل).
  - **مبدّل الفترة (Period selector)** أسفل الشريط العلوي في كل التبويبات: سهمان (السابق/التالي) + النقر على الشهر/السنة يفتح حوار اختيار الشهر (Months) أو السنة (Years) أو الأرباع (1. quarter … 4. quarter) أو أنصاف السنة (1./2. half-year) أو "All months" أو "All years". زر `Today` للعودة إلى الفترة الحالية.
  - **شريط الإجماليات السفلي (Bottom totals bar)** الظاهر دائمًا: يعرض "Cash Flow / Saldo" و"Current balance / Kontostand" واسم الحسابات المختارة؛ النقر عليه يفتح **حوار اختيار الحسابات**، والضغط المطوّل على حساب يفتح تعديله/حذفه.
  - **زر الإضافة العائم (FAB)**: يفتح **حوار المعاملة الجديدة** افتراضيًا على "Add expense"، مع قائمة للاختيار بين: Add expense (مصروف)، Add income (دخل)، Add transfer (تحويل)، وتُعرض "Recent entries" في القائمة الجانبية.
  - **القائمة الجانبية (Navigation Drawer)** — أقسام:
    1. **Management / Verwaltung**: Account management، Category management، Payment type management، Person management، Group management، Recurring transactions، Budget management، Savings goals، Templates، Rules (Rule editor).
    2. **Useful functions / Nützliche Funktionen**: Recent entries، Detailed search، Uncategorized، Watching (المُراقَبة)، Reminders، Calculator، Last CSV imports، Export data، Import data (CSV import)، Create backup، Restore backup.
    3. **Settings**: General, Input, Design, Security, Language & currency, View options, Backup, About/Help, Support, Donate.
  - **حوار الخيارات (Filter dialog)** الذي يفتح من أيقونة الفلتر: حقول الفلترة + الأزرار `Filter` (تطبيق)، `Reset / Clear fields` (مسح)، `Cancel`، وحفظ الفلاتر الأخيرة (`Previous filters`). كما يوجد `Search period` (Period search) الذي يجعل الأسهم تتحرك بعدد الأيام في الفترة المختارة (مثلًا التحرك أسبوعًا أسبوعًا).
  - **Eye icon / View options**: قائمة يمكن فيها تفعيل/تعطيل: Daily balance، Hide future transactions، Ignore uncleared transactions (عند تفعيل حالة المطابقة)، Ignore transfers، Show comment، Show account balance، Show percent، Show negative amounts in parentheses.
  - **واجهة الاستخدام الفعلية (من المعاينة على الجهاز)** — تختلف عن الوصف الرسمي أعلاه، وتشمل:
    - الشريط العلوي: زر Back، `Open side menu`، أدوات `View options` و`Sort by` و`Group by` ورمز بحث.
    - شريط التبويب (قابل للتمرير أفقيًا): HOME | TRANSACTIONS | OVERVIEW | STATISTICS | DIAGRAM | CALENDAR | BUDGETS | SAVINGS GOALS.
    - شريط الفترة (Period bar): `Previous month`، اسم الشهر (مثل: ديسمبر)، السنة (مثل: 2026)، `Filter`، `Next month`.
    - الشريط السفلي (Bottom summary bar): إجمالي، `Remaining budget: ٠`، `Cash Flow`، `Current balance`، ومواعيد النقلات القادمة (مثل: نقل شهر 11/2026 الدفعة الثانية).
    - FAB `New`.

---

## 3. تبويب المعاملات Transactions

- **القائمة**: كل المعاملات ضمن الفترة + الحسابات + الفلتر. الدخل **أخضر** والمصروف **أحمر**، التحويلات والقيود المستقبلية بالرمادي، أيقونة 🔁 للمعاملات المتكررة وأيقونة ⇄ للتحويلات.
- **الصف الواحد**: التاريخ، العنوان (أو اسم التصنيف إن لم يوجد عنوان)، التصنيف/التصنيف الفرعي، الحساب، المبلغ (+/-)، حالة Cleared (✓)، Watch (👁)، وأيقونة المرفقات إن وُجدت. عند تفعيل "Show comment" يظهر التعليق تحت العنوان.
- **الترويسات**: عند الفرز حسب "Date (grouped with balance and account balance)" تظهر ترويسات شهر/تاريخ + الرصيد الجاري + رصيد الحساب.
- **الترتيب (Sort by)**: Date، Date (grouped with balance and account balance)، Amount، Title، Category، Account، ascending/descending.
- **النقر على صف**: يفتح **تفاصيل المعاملة** (نفس حوار الإضافة في وضع التعديل) مع عرض التصنيفات الفرعية للـ Split.
- **الضغط المطوّل**: يبدأ **التحديد المتعدد (Multi-selection)**: يظهر في الشريط العلوي مجموع المبالغ المحددة (ويمكن نسخه للـ clipboard بالضغط المطوّل)، ويظهر شريط إجراءات سفلي/علوي:
  - لمعاملة واحدة: Edit، Copy، Save as template، Delete، Reconcile.
  - لأكثر من معاملة: Assign new title / comment / category / account / payment type / person / group / amount / date، Delete all marked transactions (مع تأكيد).
- **حالة فارغة**: "No transactions could be found for the selected period and the selected accounts."

### 0.1 تفاصيل واجهة المعاملات من المعاينة
- **عند عدم وجود بيانات**: النص `There is no data available`.
- **مع وجود بيانات**: تقسيم لكل يوم (day header): رقم اليوم، اسم اليوم (مثل: الثلاثاء)، التاريخ (مثل: ديسمبر 2026)، إجمالي اليوم.
- **الصفوف**: العنوان (Title)، السطر الثاني: `category (account)` ثم التعليق (comment)، التاريخ في الزاوية العلوية اليمنى، المبلغ في الزاوية السفلية اليمنى (مثل: -١٠.٠٠.٠).
- **نافذة View options**: خيارات Daily balance، Hide future transactions، Consider budgets in balance، Use up budgets completely، Ignore transfers، مع زر OK؛ في التبويب Transactions تُعرض أول 3 فقط.
- **نافذة Sort by**: 18 خيارًا (ترتيب تاريخ/مبلغ/عنوان/فئة/حساب بـ A–Z / Z–A).

### 3.1 حوار المعاملة الجديدة/التعديل (Add expense / income / transfer)

يعرض حسب النوع (شريط تبويبات علوي أو Toggle: Expense | Income | Transfer):

**حقول المصروف/الدخل**:
- **Title** (إلزامي، عنوان أو تصنيف): مع إكمال تلقائي (Autocomplete)؛ وعند اختيار عنوان سابق يُطبَّق Autofill على باقي الحقول (تعليق، مبلغ، تصنيف، حساب) حسب إعدادات Autofill.
- زر **Pre-populate transaction** (سهم): يعرض قائمة المعاملات السابقة بنفس العنوان لتعبئة الحقول منها؛ مع أيقونة إعدادات لاختيار الحقول التي تُنسخ.
- **Category**: فتح **حوار اختيار التصنيف** (شجرة رئيسية/فرعية مع تبويبات Favorites / A-Z / Hauptkategorien، وبحث)؛ في أسفل الحوار خيار **"Add split transaction"**.
- **Date**: التاريخ الافتراضي اليوم، مع تقويم. نطاق التاريخ من/إلى.
- **Amount**: حقل رقمي مع زر الآلة الحاسبة (يدعم العمليات الحسابية، الأقواس، النسبة المئوية، أسعار الصرف)، نسخ/لصق المبلغ من الحافظة (`Copy amount to clipboard` / `Paste amount from clipboard`)، ورسالة "No valid amount in the clipboard" عند الفشل.
- **Account**: الحساب الافتراضي (Default account)؛ اختيار حساب.
- **Payment type** (اختياري، عند تفعيله)، **Person** (اختياري)، **Group** (اختياري).
- **Comment**: نص حر متعدد الأسطر.
- **Watch** (عند تفعيله): مفتاح لمتابعة المعاملة في قائمة Watching.
- **Cleared** (عند تفعيل حالة المطابقة): مفتاح "مدفوع/مطابق" (الافتراضي حسب `Cleared by default`).
- **Reminder**: زر/حقل لضبط تذكير (1 minute / X minutes / 1 second / X seconds / 1 day before / X days before) — يتطلب صلاحية الإشعارات ورسالة "Permission required".
- **Recurring**: مفتاح/زر لتحويل المعاملة إلى **متكررة**، يفتح قسم التكرار: Repeat (Every day / every week / … / every 7 weeks / every 10 weeks / every 12 weeks / every month / 2,3,4,5,6,7,8,9,10,11 months / every year / every 2 years / Every Mon - Fri / Every Mon - Sat / Once)، وتاريخ البدء/الأول، وDuration: Forever / Certain number / Until expiration date، مع أوقات التنفيذ: Execute on weekend / a day before weekend / a day after weekend، وعدد التكرارات.
- **Photo/PDF**: "Add photo or PDF" → Take photo، Select photo from gallery، Select PDF؛ عرض المرفقات الحالية مع خيارات Open photo in gallery / Remove file / Delete file / Reselect file، ورسالة "DateiNichtGefunden".
- **أزرار الحفظ**: Save، **Save & new** (لإضافة عدة معاملات متتالية)، Cancel/Discard مع تأكيد "Do you want to discard the new entry?".

**حوار التحويل (Transfer)**:
- بدل Category: **Source account** و**Target account** (إلزاميان ومختلفان: "Source and target accounts cannot be identical"), مع زر **Swap accounts**.
- نفس حقول التاريخ والمبلغ والتعليق والدفع/الشخص/المجموعة والتكرار.
- إنشاء قيدين مرتبطين (مصروف في المصدر/دخل في الهدف)، ويُعدّل/يُحذفان معًا.

**قواعد التحقق (Errors)**:
- "Please enter a title or category." — "Please enter a category." — "Please enter a search criterion." — "The date range was specified incorrectly." — "The template already exists!" — "The budget already exists." — "The savings goal already exists." — "The account already exists." — "The category already exists." — "There is already a rule with the text …" — "Please enter a payment type/group/person/account name."

### 3.2 حوار المعاملة Split (حوار التصنيفات الفرعية)

- يُفتح من "Add split transaction" داخل حوار التصنيف، أو عند تعديل معاملة Split.
- قائمة صفوف: **Category** + **Amount** لكل صف، مع إمكانية إضافة صفوف جديدة (+) أو حذفها.
- إجمالي المبالغ يجب أن يساوي مبلغ المعاملة (أو يتم توليد الفرق كـ "Differenzbetrag").
- عند عدم إدخال عنوان تكون القيمة الافتراضية "Split transaction".
- في قائمة المعاملات تظهر التصنيفات الفرعية مباشرة تحت المعاملة الأم، وفي الإحصائيات تُحتسب كل فئة فرعية بمبلغها.

### 3.3 حوار Pre-populate transaction

- قائمة المعاملات المطابقة للعنوان المُدخل، مع بحث؛ النقر يملأ الحقول فورًا. عند عدم وجود نتائج: "There are no transactions for the entered title."

---

## 1. شاشة البداية Onboarding (OnboardingActivity)

تظهر في أول تشغيل فقط، على شكل 5 صفحات أفقية مع زر Next / Skip ونقاط تقدّم:

1. **Welcome**: شعار + "Welcome to My Budget Book Pro" + نص "Manage your income and expenses and get a complete overview of your finances." + زر Get started.
2. **More overview**: عنوان "More overview of your finances?" + 5 نقاط:
   - "Offline! For security reasons no internet permission is available"
   - "Record recurring payments and revenues via the recurring transactions"
   - "Various evaluation options to see the distribution of your money"
   - "Set limits on budgets or create savings goals"
   - "Split a transaction into multiple categories and much much more"
3. **Accounts & categories**: "A few accounts and categories have already been created…" + بطاقتان: Account management (مثال: إنشاء حساب "Cash")، Category management (إسناد تصنيف لكل معاملة).
4. **Many more settings**: 6 نقاط: كلمة سر، تهيئة التبويبات، تفعيل حقول الدفع/الأشخاص/المجموعات، مطابقة كشف الحساب البنكي، تخصيص الألوان والخط، استيراد CSV.
5. **Try it out**: "Data already available?" إن وُجد ملف نسخة احتياطية `.mhs` يمكن تحميله مباشرة + زر "Restore backup" وزر "Start".

> ملاحظة: نص "Premium" و"7 days trial" في التطبيق الأصلي يجب **إلغاؤه** في النسخة الجديدة (كل الميزات مجانية).

---

## 2. الشاشة الرئيسية Home / Start page

شاشة قابلة للتمرير تحتوي **بطاقات (Cards)** قابلة للتهيئة بالكامل:

| البطاقة (المفتاح الأصلي) | العنوان الإنجليزي | المحتوى |
|---|---|---|
| SaldoKreisdiagramm | Cash flow pie chart | مخطط دائري للدخل/المصروف للفترة المختارة |
| SaldoBalkendiagramm | Cash flow bar chart | مخطط أعمدة للدخل/المصروف |
| AusgabenNachKategorien | Top 5 costs by category | أعلى 5 تصنيفات مصروفات مع نسب |
| EinnahmenNachKategorien | Top 5 income by category | أعلى 5 تصنيفات دخل |
| Kontostandsentwicklung | Account balance development | تطوّر رصيد الحسابات |
| Saldoentwicklung | Cash flow development | تطوّر التدفق النقدي |
| Durchschnittswerte | Average values | Average income / Average expenses + شهري/سنوي |
| AusgabenDerLetzten7Tage / EinnahmenDerLetzten7Tage / SaldenDerLetzten7Tage / BuchungenDerLetzten7Tage / KontostaendeDerLetzten7Tage | Costs/Income/Cash flow/Transactions/Account balances of the last 7 days | بطاقات آخر 7 أيام |
| SummeDerBudgets | Sum of the budgets | مجموع الميزانيات (متبقّي/مصروف) |
| Monatliche/Jaehrliche Gesamt… | Total monthly income/expenses/balance, Total annual income/expenses/balance | إجماليات |
| AnzahlEinnahmen / AnzahlAusgaben / AnzahlGesamt | Number of income / Number of expenses / Number total | عدّادات |

- **Configure home** (في أسفل الشاشة أو من القائمة): قائمة بالبطاقات مع مفاتيح إظهار/إخفاء (Show card)، اختيار `Height of the cards` (Very small / Small / Medium / Large / Very large)، وإعادة الترتيب بالسحب المطوّل.
- البطاقات تتحدّث تلقائيًا مع الفترة والحسابات والفلتر المختار.
- لا توجد بطاقة "Widget" هنا (الودجات في شاشة الهوم).

---

## 4. تبويب Overview (نظرة عامة)

- **مخطط أعمدة أفقي/زمني** على عدد الأشهر المحدّد في الإعدادات (Number of months، Number of months in the past):
  - الشريط الأخضر (دخل/credit) يمتدّ من اليسار إلى اليمين، والأحمر (مصروف/costs) ينمو بحسب المصروفات.
  - رصيد سالب ← الشريط أحمر بالكامل، مع **خط أصفر** عند نقطة تجاوز الدخل لبيان مقدار السحب على المكشوف.
  - عند عدم وجود دخل ← الشريط أحمر بالكامل.
- **Current balance** يُحتسب مع الأشهر السابقة ورصيد البداية، و**Balance** المعروض يخصّ الشهر المحدد.
- النقر على عمود يفتح **قائمة معاملات الشهر** (تعديل/حذف).
- ترتيب القائمة تصاعديًا/تنازليًا حسب التاريخ.
- مع الفلتر Type of transaction → Costs تُعرض المصروفات باللون الأحمر فقط، ومع Income تُعرض الإيرادات بالأخضر فقط.
- حالة فارغة: "There is no data available".

---

## 5. تبويب Statistics (الإحصائيات)

- تجميع المعاملات **حسب الفئات**: التصنيف الرئيسي + تصنيفاته الفرعية، مع إظهار ما يُسجَّل مباشرة على الرئيسي.
- لكل صف: اسم الفئة، المبلغ، النسبة المئوية (عند الفلترة حسب النوع)، وعدد المعاملات.
- النقر على فئة يفتح **قائمة معاملات هذه الفئة/الفئة الفرعية**.
- **Group by** (قائمة أعلى): Category (افتراضي)، Account، Person، Group، Payment type (إن كانت مفعّلة).
- حالة فارغة: "You have not created any transactions for the selected period and the selected accounts." مع نص توضيحي.

---

## 6. تبويب Diagram (الرسوم البيانية)

- النقر مرة أخرى على تبويب Diagram يبدّل بين ثلاثة أنواع (وتُعرض رسالة توضيحية في أول مرة):
  1. **Pie chart** — Kreisdiagramm
  2. **Bar chart** — Balkendiagramm
  3. **Line chart** — Liniendiagramm
- **Pie/Bar**: يعرضان الدخل والمصروف إجماليًا، أو التصنيفات الرئيسية عند الفلترة حسب النوع، أو التصنيفات الفرعية عند الفلترة على تصنيف رئيسي.
- **التنقّل الهيكلي (Drill-down)**: النقر على Costs/Income ← التصنيفات الرئيسية ← التصنيفات الفرعية ← قائمة المعاملات مجمّعة حسب العنوان (قابلة للتوسيع). النقر خارج عنصر أو زر الرجوع يعود مستوى واحدًا للخلف.
- **Group by**: Account / Person / Group / Payment type.
- **Line chart**: منحنى الدخل أو المصروف عبر الزمن، مع مفتاح **Show current balance** لعرض تاريخ رصيد الحسابات للفترة.
- عنوان الشاشة: "Diagram".

---

## 7. تبويب Calendar (التقويم)

- شبكة تقويم شهرية: كل يوم يعرض إجمالي الدخل (أخضر) والمصروف (أحمر) والرصيد الصافي، ويُبسّط العرض عند وجود نوع واحد فقط (لتفادي تكرار المبالغ).
- النقر على يوم ← قائمة معاملات اليوم (تعديل/حذف مباشرة) مع عرض **Cash flow** و**Current balance** اليوميين.
- أسهم/سحب للتنقل بين الأيام أو الأشهر، وزر Today.

---

## 8. تبويب Budgets (الميزانيات)

### 8.1 شاشة عرض الميزانيات
- الميزانيات المولّدة للفترة المختارة تُعرض على شكل **مخطط أعمدة**: المتبقّي بالأخضر والمصروف بالأحمر؛ عند استنفاد الميزانية يكون الشريط أحمر بالكامل + **خط أصفر** لتجاوز الميزانية.
- الرقم الأول تحت الشريط = المتبقّي، وبين قوسين: (الميزانية المحددة + مجموع المعاملات المخصومة). في حالة Rollover يظهر المُرحَّل من الفترة السابقة بين قوسين.
- النقر على ميزانية: قائمة سياقية: **Show transactions**، **Change this budget** (تعديل ميزانية فترة واحدة دون غيرها + تعليق)، **Change multiple entries of this budget** (تعديل الدفعات المستقبلية: "All future budgets from: …" أو "All budgets")، **Delete** (تأكيدات: "Delete future budgets from:" / "Do you want to delete the budget?").
- مفتاح **Consider in total** لكل ميزانية (لتجنّب الاحتساب المزدوج عند تداخل الميزانيات).
- إعدادان عامّان: **Consider budgets in balance** (يُحتسب مجموع الميزانيات في الرصيد إذا كانت الفترة مستقبلية والميزانية لم تُستهلك) و**Use up budgets completely**.
- **Filter budgets**: فلترة الميزانيات.
- حالات فارغة: "No budgets have been defined yet." + "No budgets could be found for the selected period."

### 8.2 حوار إنشاء/تعديل ميزانية
الحقول:
- **Name** (إن تُرك فارغًا ومُختار تصنيف يُستخدم اسمه).
- **Comment** (وصف/كلمات مفتاحية).
- **Amount** (المبلغ الذي يجب ألّا تتجاوزه الميزانية).
- **Category** (اختياري، رئيسية أو فرعية).
- **Account** (اختياري)، **Payment type** (اختياري)، **Person/Group** (إن فعّلت).
- **Date (from)**: تاريخ بدء الاحتساب.
- **Period**: مرة واحدة / أبدًا / كل يوم / كل أسبوع / كل 2–12 أسبوعًا / كل 7 أسابيع / كل شهر / كل 2–12 شهرًا / كل سنة / كل سنتين، مع خيارات نهاية الأسبوع (Execute on the weekend / a day before/after).
- **Budget ends on** (اختياري) لإنهاء الميزانية المتكررة.
- **Rollover balance** (ترحيل المتبقّي للفترة التالية، مثال: 50 ميزانية، صرف 30 ← المتبقّي 20 يُرحَّل ليصبح 70).
- **Consider in total**.
- أزرار: Save، Save & send? لا — Save فقط، Cancel.

### 8.3 إدارة الميزانيات Budget management
- قائمة بكل الميزانيات بغض النظر عن الفترة (المنتهية باهتة/رمادية).
- عند تعديل ميزانية: اختيار All future budgets from: (تاريخ) أو All budgets.
- حذف مستقبلي: Delete future budgets from: … + تأكيد.
- إضافة جديدة (+) تفتح حوار 8.2.

---

## 9. تبويب Savings goals (أهداف الادخار)

### 9.1 عرض الأهداف
- كل هدف: **Name**، **Account(s)** (يمكن تعيين عدة حسابات للهدف)، **Category** (منذ 2.17.1 تستطيع إضافة تصنيف لإنشاء عدة أهداف لنفس الحساب)، **Target amount**، **Date (from/to)**، شريط تقدّم **أخضر** محسوب على أساس الفترة المنقضية، وشريط **أحمر** إضافي عندما يكون الرصيد المتوقع في التاريخ الحالي أعلى من الرصيد الفعلي (يبين كم يجب أن يكون الرصيد للوصول للهدف).
- نص الحالة "Goal achieved" عند بلوغ الهدف، و"Remaining amount" للمتبقّي.
- النقر يفتح التعديل؛ الضغط المطوّل/قائمة: Edit، Delete (تأكيد "Do you want to delete the savings goal?").
- **Filter savings goals**؛ حالة فارغة: "You have not yet created any savings goals for the selected period."

### 9.2 حوار إنشاء/تعديل هدف ادخار
- **Name** (إلزامي: "Please enter a name for the savings goal.")، **Amount** (إلزامي: "Please enter an amount for the savings goal.")، **Account(s)**، **Category**، **Date (from / to)**، **Comment**، وHelp نصي: "SparzielHilfe".

---

## 10. الإدارة (Management) — الشاشات الفرعية

### 10.1 إدارة الحسابات Account management
- قائمة الحسابات: الاسم، النوع/الأيقونة (Girokonto / Kreditkarte / Sparkonto / Bargeld…)، الرصيد الحالي، وعلامة "Account closed" للحسابات المغلقة (باهتة).
- **+ (New account)**: حوار بحقول: **Name** (إلزامي: "Please enter an account name.")، **Opening balance** (Startsaldo)، **Account type/icon**، **Currency** (إن تعددت)، **Comment**، **Closed** (Close account مع تأكيد)، **Hide closed account completely** (مع تأكيد: "The account will no longer be displayed except via the menu item Account management…").
- **Update account balance** (Kontostand aktualisieren): إدخال "New account balance" وتاريخ؛ عند الحفظ يُنشأ **قيد تسوية (Compensation transaction)** بقيمة الفرق ("Difference amount")، قابل للتعديل/الحذف. رسالة "You have not entered a new account balance." إن لم يتغيّر شيء.
- حذف الحساب: يحذف كل معاملاته والتحويلات المرتبطة به؛ "The account cannot be deleted because there must be at least one active account." (Last account cannot be deleted) و"The account cannot be closed. There must be at least one active account available."
- الترتيب (Sort by: Name، Balance…) والتبديل بين العرض المختصر والموسّع (Compact / Extended view).
- من قائمة الحسابات: الضغط المطوّل يفتح تعديل/حذف الحساب مباشرة.

### 10.2 حوار اختيار الحسابات (Account selection)
- يُفتح من شريط الإجماليات السفلي أو من عنوان الحسابات.
- قائمة بمربعات اختيار لكل حساب مع رصيده؛ خيار "All accounts" / "Deselect all" / "Invert selection"؛ الحسابات المغلقة تظهر باهتة (إلا إذا فُعّل Hide closed account completely).
- زر OK/Cancel. التبديل في شريط الإجماليات بين عرض Cash flow / Current balance / Monthly balance.

### 10.3 إدارة التصنيفات Category management
- قائمتان/تبويبان: **Favorites** (تُملأ تلقائيًا بأكثر التصنيفات استخدامًا) و**A–Z / Main categories**.
- شجرة: تصنيف رئيسي ← تصنيفات فرعية. لكل صف: الاسم، اللون/الأيقونة، عدد الاستخدامات.
- **+ New category** ينشئ تصنيفًا رئيسيًا، و**New subcategory** داخل تصنيف يُنشئ فرعيًا؛ حوار: **Name**، **Main category** (أو None)، **Comment/Color** إن وُجد.
- تعديل (إعادة تسمية) وحذف؛ حذف رئيسي له فروع ← تأكيد "There are subcategories available for this category. These subcategories are also deleted. All transactions are maintained. Are you really sure?".
- حالة فارغة: "Create your own main and subcategories…" + "The favorites list is automatically filled with the most frequently used categories."
- تكرار الاسم: "The category already exists".

### 10.4 إدارة طرق الدفع Payment type management
- قائمة طرق الدفع مع الأيقونة؛ القيم الافتراضية: Barzahlung/Cash، EC card، Kreditkarte/Credit card، Lastschrift/Direct debit، Überweisung/Transfer، PayPal، VISA، MasterCard، American Express، Diners Club، Scheck/Cheque، Dauerauftrag/Recurring transaction.
- + New payment type: Name (إلزامي "Please enter a payment type.")، أيقونة/لون؛ تكرار: "The payment type already exists"; تأكيد الحذف.
- حالة فارغة: "Create your own payment types…".

### 10.5 إدارة الأشخاص Persons management
- قائمة الأشخاص مع + New person (اسم إلزامي "Please enter a person.")، تعديل/حذف، تكرار "The person already exists"، حالة فارغة "Create persons…".
- فعّال فقط عند تشغيل خيار Person في الإعدادات.

### 10.6 إدارة المجموعات Group management
- نفس نمط الأشخاص: + New group، اسم، تعديل/حذف، "Please enter a group"، "The group already exists"، حالة فارغة "Create groups…".

### 10.7 المعاملات المتكررة Recurring transactions
- قائمة القيود المتكررة (العنوان، المبلغ، الدورة، الحساب، التصنيف، تاريخ البدء/النهاية).
- **+**: حوار بنفس حقول المعاملة (Title, Amount, Category, Account, Comment…) + قسم التكرار:
  - **First execution / Date (from)**، **Repeat** (كل الخيارات المذكورة في 3.1)، **Period**، **Duration**: Forever (تُولَّد 2 سنوات مقدمًا وتُجدَّد عند بدء التطبيق) / Certain number (Number of repetitions) / Until expiration date (تاريخ مستقبلي، وتُولَّد كل القيود حتى تاريخ الانتهاء)، **Execute on the weekend** ("Execute a day before/after the weekend")،
  - **Next execution / Repeats** عرض ملخص.
- عند تعديل متكرر: حوار "This is a recurring transaction. What do you want to change?" مع الخيارات: **Change this entry** / **Change multiple entries / all future transactions** (All future transactions أو All transactions incl. past — تحذير أن القيود الماضية ستُستبدل)، و"Change future transactions from: …".
- عند الحذف: "This is a recurring transaction. What do you want to delete?" — هذا القيد فقط / كل القيود المستقبلية / كل القيود بما فيها الماضية (تأكيدات).
- حالة فارغة: "Here you can create and manage recurring transactions such as salary, rent or insurance."

### 10.8 القوالب Templates
- قائمة القوالب (مثل: شراء، تزويد وقود…).
- **+**: حوار بحقول معدة مسبقًا (Title, Amount, Category, Account, Payment type, Person, Group, Comment, Recurring إن أُريد)؛ عند الاستخدام تظهر "Use template" في حوار المعاملة.
- تعديل، حذف ("Delete the template?" / "Delete all templates?" مع "All templates will be deleted. Are you really sure?").
- حالة فارغة: "Here you can define templates for irregularly recurring transactions such as purchases or fuel to speed up the creation of transactions."

### 10.9 محرر القواعد Rule editor
- قائمة القواعد: **Text** (TitelOderKommentarEnthaelt: "If the title or comment contains the following text:") ← **Category** (FolgendeKategorieZuordnen: "then the following category should be assigned:").
- **+**: حوار القاعدة: نص المطابقة، الحقول التي يُطبَّق عليها (Titel / Kommentar)، التصنيف المراد الإسناد إليه.
- **Execute rules** ("Do you want to execute the rules and change the corresponding transactions without category?") تُطبَّق على المعاملات بدون تصنيف فقط، وتُطبَّق تلقائيًا عند استيراد CSV إذا كان التصنيف فارغًا.
- تكرار: "There is already a rule with the text …"؛ حالة فارغة: "Here you can enter rules to assign transactions without category to a category based on a title or comment."

### 10.10 إدارة المخزّن / مواقع التخزين Manage Storage Locations
- شاشة قائمة بمواقع التخزين (Photos/PDFs folder، Backup folder، Export folder) مع زر **Select storage location for files** (SAF / Google Drive)، "Storage location for photos and PDFs"، "Click here to select a folder"، "There are no storage locations available".

---

## 11. الوظائف المفيدة (Useful functions)

### 11.1 Recent entries / Letzte Einträge
- قائمة بالمعاملات التي أُنشئت أو عُدّلت مؤخرًا (الأحدث أولًا)، مع زر إضافة معاملة مباشرة.
- نص توضيحي: "This dialog shows the last added or modified transactions… For analysis, you should always use the Transactions tab."
- حالة فارغة: "There are no transactions could be found…".

### 11.2 Detailed search / Detailsuche
- حوار بحث متقدّم بحقول مرتبطة بـ AND:
  - Title، Comment، Amount (from/to)، Date (from/to)، Category (رئيسي/فرعي)، Account، Type of transaction (Expense/Income/Transfer)، Payment type، Person، Group، Reminder، Watching/Cleared.
  - **Full text search** (يبحث في العنوان والتعليق والتصنيف…، دون الحاجة لرمز `%`)، مع إمكانية استخدام `%` كحرف بدل.
  - أزرار: **Search**، Clear fields / Reset، Cancel، و**Save search** (تظهر في Previous searches).
- النتائج معروضة كقائمة مع إمكانية تعديل/حذف أي عنصر؛ حالة فارغة: "No transactions could be found with the given search criteria. Please try again with other search criteria."؛ "Please enter a search criterion." عند البحث الفارغ.

### 11.3 Uncategorized / Ohne Kategorie
- قائمة بكل المعاملات بدون تصنيف؛ النقر يفتح تعديل المعاملة (لإسناد التصنيف).
- حالة فارغة: "Congratulations! There are no uncategorized transactions for the selected accounts."

### 11.4 Watching / Merkzettel
- قائمة المعاملات المعلَّمة بـ Watch؛ تتطلب تفعيل خيار Watch في الإعدادات.
- حالة فارغة: "There are no watched transactions for the selected accounts. To watch a transaction, you must activate the “Watch” switch in a transaction."

### 11.5 Reminders / Erinnerungen
- قائمة التذكيرات (المعاملات التي لها تذكير)؛ إمكانية إضافة/تعديل التذكير (1 minute / X minutes / 1 second / X seconds / 1 day before / X days before).
- صلاحية الإشعارات: حوارات "Permission required" / "Permission rejected" مع روابط لإعدادات التطبيق.
- تصنيفات الفلتر والبحث تشمل التذكيرات (منذ 2.15).

### 11.6 الآلة الحاسبة Calculator
- تُفتح من شريط الأدوات أو من Useful functions؛ حاسبة كاملة: ترتيب العمليات، الأقواس، النسب المئوية، معاينة النتيجة الحيّة، إظهار/إخفاء الأزرار الخاصة (SondertastenEinblenden/Ausblenden)، التحويل بين العملات (أسعار صرف حتى 8 منازل عشرية)، نسخ/لصق المبالغ.
- رسالة "The expression cannot be calculated." عند خطأ.

### 11.7 آخر عمليات استيراد CSV Last CSV imports
- قائمة بآخر عمليات الاستيراد مع إمكانية **Delete import** (وحذف معاملات الاستيراد: "Should all transactions from this import also be deleted?")؛ حالة فارغة "There are no CSV imports available".

### 11.8 Export data (تصدير البيانات)
حوار التصدير:
- **Export type / Export format**: HTML، Excel (XLSX)، CSV (بفاصلات/فواصل متعددة) — مع خيار تصدير الإحصائيات مع المعاملات في Excel/HTML.
- **الفترة** (من/إلى) والمعايير (نفس حقول البحث) لتحديد النطاق.
- **Filename** (إلزامي: "Please enter a filename"، "There are invalid characters!")، **Export path** (مجلد "My Budget Book Pro"، أو اختيار عبر SAF/Google Drive)، رسالة المسار الدقيق.
- خيار تجاوز الملف الموجود: "The file already exists. Do you want to overwrite the file?".
- أزرار: **Save**، **Save & send** (بريد/بلوتوث/Dropbox/Drive).
- ملاحظة توضيحية: "Please note that an export of transactions is no backup…".

### 11.9 CSV Import (استيراد CSV)
- قائمة ملفات CSV الموجودة في مجلد "My Budget Book Pro" ("There are no CSV files available." / "Format not found"). 
- اختيار **Account** للاستيراد (يُتجاهل إن وُجد عمود Account في الملف)، **Ignore existing transactions**، ملفات الفلتر المنسّقة تلقائيًا (تنسيقات بنوك/برامج عديدة)؛ تُنشأ الحسابات/التصنيفات غير الموجودة تلقائيًا، وتُطبَّق القواعد.
- تأكيد "Do you really want to import the data?"؛ أخطاء: "There was no CSV file selected." / "The import could not be completed. Please contact support.".
- بعد الاستيراد تظهر الملفات في "Last CSV imports" لإمكانية التراجع.

### 11.10 Create Backup / Restore Backup (النسخ الاحتياطي)
**حوار Create backup**:
- **Filename of the backup**، **Folder** (اختيار عبر SAF / Google Drive)، رسالة المسار.
- خيارات: **Back up photos and PDFs** (تحذير: الملفات قد تكون كبيرة) و**Optimize photos** (تصغير إلى 2560×1440)، **Automatic backup** (إنشاء تلقائي عند الخروج بالزر Back إذا تغيّرت البيانات)، **Max auto backups** (الحد الأقصى للنسخ التلقائية).
- أزرار: Save / **Save & send**؛ رسالة النجاح، ورسالة "The data was exported successfully. However, not all photos and PDFs could be exported…" عند نقص الملفات.
- نوع الملف: `.mhs` (نسخة مشفّرة).

**حوار Restore backup**:
- قائمة **Available files / backups** مع التواريخ والأحجام ("There are no backups available." / "There was no backup file (*.mhs) selected.")، تأكيد الاستبدال، رسالة "The data was imported successfully. However, not all photos and PDFs could be imported…".
- **New backup available**: عند بدء التطبيق إن وُجدت نسخة أحدث: "There is already a backup available. Do you want to load it?" مع خيار تحميل/تجاهل.
- استعادة من ملف ملحق بالبريد: فتح `.mhs` بـ "My Budget Book Pro" عبر Intent filter.

---

## 12. الإعدادات Settings (شاشة رئيسية بأقسام)

### 12.1 General / Allgemein
- **Design**: Theme (Light / Dark / Automatic light-dark)، **Primary color**، **Secondary color**، **Font** (System font أو خطوط مخصّصة)، **Show tab icons**، **Configure tabs** (ترتيب/إظهار التبويبات: Show tab، TabConfigHilfe "Press and hold to move the order of the tabs.")، **Configure home**.
- **Language**: System language / قائمة اللغات (14 لغة).
- **Currency**: قائمة العملات + **Custom currency** (رمز العملة، موضع الرمز، عدد المنازل العشرية Decimal places، **Thousands separator**، **Decimal separator**، **Show negative amounts in parentheses**، **Show percent**).
- **The month starts on**: يوم بدء الشهر للفترة المختارة (مثلًا 15 إن كان الراتب يوم 15).
- **Default account**: الحساب الافتراضي للمعاملات الجديدة.
- **Confirm exit?: Prompt on exiting application?** + رسالة "Press again to exit the app".
- **View options**: Daily balance، Hide future transactions، Ignore uncleared transactions، Ignore transfers، Show comment، Show account balance، Consider budgets in balance، Use up budgets completely.
- **Configure tabs / tabs config** و**Height of the cards**.
- **Automatic backup** + مجلد النسخ الاحتياطي + Max auto backups + **Consider also in the widget** (FilterInWidgetBeruecksichtigen) + **Use selected accounts** في الودجات.
- **Keep screen on** إن وُجد، **Full text search**, **Clear attributes**.

### 12.2 Input / Eingabe
- **Autofill**: Enable autofill + اختيار الحقول التي تُعبَّأ (comment, amount, category, account…) + **Sort auto-completion by**: Alphabet / Most frequent transaction.
- **Payment type**: تفعيل الحقل + **Payment type (default)**.
- **Person**: تفعيل حقل الشخص.
- **Group**: تفعيل حقل المجموعة.
- **Watch**: تفعيل المراقبة.
- **Clearing status**: تفعيل المطابقة + **Cleared by default** + **Ignore uncleared transactions**.
- **Start day** specifics (The month starts on) إن لم يكن في General.
- **Decimal places**, **Paste amount from clipboard** إن وُجدت.

### 12.3 Design (وصف مستقل في التطبيق)
- Class/Theme (Light/Dark/Automatic)، الألوان (Primary / Secondary), Schriftart (Font)، **Show tab icons**، **Configure tabs**، **Configure home**، حجم البطاقات (Height of the cards: Very small…Very large).

### 12.4 Security / Sicherheit
- **Enable password prompt**: حوار تعريف كلمة السر (Password + Repeat + تأكيد + رسالة خطأ عند عدم التطابق) + **Change password** + **Confirm password automatically when entering** + **Password timeout** (1 second / X seconds / X minutes) مع الشرح: الخروج بزر Home يطلب كلمة السر بعد المدة المختارة، أما Back فيطلبها دائمًا بعد ثانية.
- **Change password question**: السؤال + الجواب (Enter a question / Enter an answer)؛ بعد 3 محاولات خاطئة يُعرض السؤال الأمني ("You have entered the wrong password 3 times. Maybe you remember your safety question and answer?").
- **Biometric authentication** (يتطلب كلمة سر مسبقًا) + **Use biometrics in future**.
- **Forbid screenshots** (منع لقطات الشاشة والمعاينة في التطبيقات الأخيرة).
- شاشة القفل عند الفتح: إدخال كلمة السر ("Please enter your password"، "The entered password is wrong!").
- خيارات إضافية: حماية التطبيق، إخفاء المحتوى.

### 12.5 Backup / Sicherung
- **Create backup**، **Restore backup**، **Automatic backup**، **Max auto backups**، **Back up photos and PDFs**، **Optimize photos**، **Folder** (Storage location)، **Export data**، **CSV import**، **Last CSV imports**.

### 12.6 About / Über & Support
- **What's New** (Letzte Aenderungen) — صفحة ما الجديد.
- **Help / Hilfe** (دليل الاستخدام المدمج بلغات متعددة).
- **Contact support** (بريد موجّه بموضوع يتضمّن الجهاز والإصدار واللغة)، **Feedback**، **Rate app** (BitteBewerten).
- **Open source licenses**، **Privacy Policy**، **Developed by**، **Version**.
- **Donate** (Spenden): شراء قهوة/بيتزا/برجر/شريحة لحم — اختياري (في النسخة الجديدة يُزال أو يبقى اختياريًا بلا قيود).

---

## 13. الودجات (Widgets) واختصارات التطبيق

### 13.1 الودجات (4×1)
- **KontostandWidgetProvider**، **SaldoWidgetProvider**، **SummenleisteWidgetProvider** (شريط الإجماليات) + **WidgetConfigurationActivity**.
- المحتوى: الرصيد و/أو رصيد الحساب/التدفق النقدي، أزرار سريعة للدخل/المصروف/التحويل، النقر على الحسابات لاختيارها.
- التخصيص: اختيار الحسابات لكل ودجة (أو استخدام الحسابات المختارة في التطبيق)، **Widget transparency**، **Consider also in the widget** (تطبيق الفترة والفلتر في الودجة)، إمكانية إضافة عدة ودجات بحسابات مختلفة.
- بعد إدخال معاملة من الودجة لا تُطلب كلمة السر مجددًا.

### 13.2 اختصارات التطبيق (App shortcuts)
- الضغط المطوّل على أيقونة التطبيق يعرض: **Add expense**، **Add income**، **Add transfer** (واختصارات أخرى)، ويمكن سحب أي منها كأيقونة مستقلة على الشاشة الرئيسية (ShortcutManager، ثابت في res/xml).

---

## 14. الإشعارات والتذكيرات (Notifications)
- **NotificationManagerReceiver**: جدولة تذكيرات المعاملات عبر AlarmManager + قناة إشعارات.
- عند إنشاء تذكير: طلب صلاحية POST_NOTIFICATIONS إن لم تُمنح (Android 13+)، مع حوارات "Permission required" / "Permission rejected" وروابط لإعدادات التطبيق.
- إشعار عند حلول موعد المعاملة/التذكير يفتح المعاملة مباشرة.
- إعدادات إضافية: تنبيهات النسخ الاحتياطي التلقائي (إن وُجدت).

---

## 15. الحوارات والتأكيدات العامة

| الحوار | النص الإنجليزي | السلوك |
|---|---|---|
| Confirm exit | "Confirm exit?" | تأكيد الخروج بزر الرجوع + "Press again to exit the app" عند عدم التأكيد |
| Discard changes | "Do you want to discard the changes?" / "Do you want to discard the new entry?" | عند الخروج من نموذج به تغييرات |
| Delete confirmations | "Do you want to delete the entry?" / "…budget?" / "…savings goal?" / "…template?" / "…all data?" / "…all transactions?" / "…all categories?" / "…all templates?" / "…marked transactions?" | حوارات Yes / No قبل الحذف |
| Assign to marked | "All marked transactions will be assigned to the … “%1$s”. Are you really sure?" | عند الإسناد الجماعي في التحديد المتعدد |
| Recurring change | "This is a recurring transaction. What do you want to change?" | هذا القيد / كل المستقبلية / الكل بما فيها الماضية |
| Recurring delete | "This is a recurring transaction. What do you want to delete?" | هذا القيد / كل المستقبلية / الكل |
| Budget change | "Change this budget" vs "Change multiple entries of this budget" → "All future budgets from:" / "All budgets" | تعديل ميزانية فترة/دفعات |
| Rules execute | "Do you want to execute the rules and change the corresponding transactions without category?" | تنفيذ القواعد على غير المصنّفة |
| Overwrite export | "The file already exists. Do you want to overwrite the file?" | عند تصدير/نسخ بنفس الاسم |
| Import/backup confirmations | "Do you really want to import the data?" / "Do you really want to delete the file?" | تأكيد قبل الاستيراد/حذف الملف |
| Reset | "Do you want to reset all the values?" / "Do you want to delete the fields?" | إعادة تعيين الفلاتر/النماذج |
| Error | "An error has occurred. Please contact support." / "Oops! Something went wrong." | CrashActivity + شاشة إعادة تشغيل |

---

## 16. رسائل الحالات الفارغة (Empty states) — يجب توفيرها في كل شاشة
- Transactions: "No transactions could be found for the selected period and the selected accounts."
- Statistics: "You have not created any transactions for the selected period and the selected accounts. The statistics will be calculated when you create transactions…"
- Search: "No transactions could be found with the given search criteria…"
- Uncategorized: "Congratulations! There are no uncategorized transactions for the selected accounts."
- Watching: "There are no watched transactions for the selected accounts…"
- Budgets: "No budgets have been defined yet…" / "No budgets could be found for the selected period…"
- Savings goals: "You have not yet created any savings goals for the selected period…"
- Categories: "Create your own main and subcategories…"
- Templates / Recurring / Payment types / Persons / Groups / Rules / CSV imports: نصوص مخصصة لكل منها (مذكورة في مواضعها).
- Dashboard: "There is no data available" / "KeineDatenVorhanden".

---

## 17. قائمة كاملة بهيكل التنقّل المقترح للتنفيذ في MyExpenses

> في مشروع **ميزانيتي برو** القائم على MyExpenses، يمكن المواءمة كالتالي:
> - Home cards → Dashboard/Overview cards جديدة (Start page).
> - Transactions → TransactionsListFragment (موجود) + Filter/View options + Multi-selection (يُضاف).
> - Overview → Summary/ChartFragment (موجود Chart) مع تعديل ليعرض أعمدة الدخل/المصروف بالأخضر/الأحمر.
> - Statistics → StatsFragment (موجود) مع Group by (Accounts/Persons/Groups/Payment types).
> - Diagram → ChartFragment (Pie/Bar/Line + Drill-down).
> - Calendar → CalendarFragment جديد.
> - Budgets → BudgetsFragment جديد (MyExpenses الحالي يملك …).
> - Savings goals → شاشة جديدة.
> - Management screens → ManageCategoriesFragment، ManageAccountsFragment، ManagePaymentTypesFragment، ManagePeopleFragment، ManageTemplatesFragment، ManageRecurringFragment + Person/Group/Rule editor.
> - Settings → PreferenceActivity مع الأقسام (General, Input, Design, Security, Backup, About/Help/Support).
> - Backup/Export/Import → Backup/Export/Import بالصيغ `.mhs` (أو صيغة MyExpenses `.tsv`/`.qif`/… + إضافة `.mhs`)، HTML/Excel/CSV.
> - Widgets → AppWidgetProvider (موجود MyExpenses widget) + WidgetConfigurationActivity + Transparency/Accounts.
> - Security → Password + Biometric + Timeout + Forbid screenshots (MyExpenses لديه SecureAppFragment).
> - Notifications → Reminders + NotificationManagerReceiver.

**ملاحظات ترجمة/تسمية**: يجب استخدام التسميات العربية في `values-ar/strings.xml` (مثل: الرئيسية، المعاملات، نظرة عامة، الإحصائيات، الرسوم البيانية، التقويم، الميزانيات، أهداف الادخار، إدارة الحسابات، التصنيفات، طرق الدفع، الأشخاص، المجموعات، المتكررة، القوالب، القواعد، النسخ الاحتياطي، الاستعادة، بحث مفصل، بدون تصنيف، المراقبة، التذكيرات).

---

## 18. أولوية التنفيذ المقترحة للذكاء الاصطناعي
1. إلغاء القيود المدفوعة (Premium) في المشروع الحالي (كل الميزات مجانية).
2. شاشة البداية Home بالبطاقات القابلة للتهيئة.
3. حوار المعاملة الكامل (Expense/Income/Transfer + Split + Autofill + Pre-populate + Attachment + Recurrence + Reminder).
4. الفلترة الموحّدة (Funnel) + View options + Period selector.
5. Overview/Statistics/Diagram/Calendar/Statistics drill-down.
6. Budgets + Savings goals.
7. إدارة (حسابات/تصنيفات/دفع/أشخاص/مجموعات/متكرر/قوالب/قواعد).
8. الوظائف المفيدة (بحث مفصل، بدون تصنيف، مراقبة، تذكيرات، آلة حاسبة، تصدير/استيراد CSV، نسخ احتياطي `.mhs`).
9. الإعدادات (Design, Language, Currency, Input, Security, Backup, About).
10. الودجات والاختصارات والإشعارات.

## 19. واجهات إضافية من المعاينة (التفاصيل المكتشفة على الجهاز)

### 19.1 نموذج الإنشاء/التعديل (نموذج المعاملات)
- شريط علوي: `Add expense`، وأزرار من اليسار: `Use template` و`Clear fields`.
- اختيار النوع: Income / Transfer / Expense (Expense مفعّل افتراضيًا).
- حقول Title وComment.
- أزرار محددة حقول أخرى: Date (يفتح نافذة تاريخ)، category، account، amount.
- خيار `Recurring transaction`، `Reminder` (No)، `Add photo or PDF`.
- أزرار الإنفاذ: `Save & new` و`Save`.

### 19.2 نافذة التاريخ
- `Date`، `Current selection: <يوم>, <تاريخ>`.
- تقويم الشهر بأسطر أيام الأسبوع، تنقل الشهر/السنة، خيارات: `Today` و`OK` و`Cancel` و`Switch to text input mode`.

### 19.3 قائمة الجانب
- المجموعة Management: Account management، Category management، Recurring transactions، Templates، Budget management.
- المجموعة Useful functions: Recent entries، Detailed search، Uncategorized، Calculator، Create backup، Restore backup، Export data، CSV import، Last CSV imports، Settings، Help، What's New، Support، Premium، Donate، About.

### 19.4 شاشات الإعدادات (مختصرة)
- General (Sort auto-completion by: Alphabet/Autofill/Full text search، Default account، Payment type/default، Person/Person(default)/Not assigned، Group/Group(default)/Not assigned، Watch important transactions).
- Design (System font، Automatic light/dark، Light/Dark، Primary color، Secondary color، Expenses/Income colors).
- Security (Change password، Change password question، Biometric authentication، Confirm password automatically when entering، Password timeout (10 minutes)، Other (Forbid screenshots)).
- Other sections: Overview، Transactions، Filter، Widgets، Language، Currency، Backup، Delete app data.
