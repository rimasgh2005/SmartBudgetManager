# Smart Budget Manager - Stage 2 (القوائم + التنقل + منطق الميزانية + Firebase Auth)

## ما الجديد في Stage 2 ومكانه في الكود
| متطلب الدكتورة | التنفيذ | الملفات |
|---|---|---|
| App Bar Menu (Settings, About, Reports, Notifications, Dark Mode) | قائمة في الشريط العلوي تظهر في كل الشاشات + Sign out | `res/menu/main_menu.xml`, `BaseActivity.java` |
| التنقل بين الشاشات | Bottom Navigation (5 تبويبات) بـ Explicit Intents | `res/layout/nav_bottom.xml`, `BaseActivity.java` |
| منطق توزيع الراتب بالنسب | المبلغ = الراتب × النسبة ÷ 100، ويُحفظ لكل فئة | `SalaryDistributionActivity.java`, `BudgetData.setDistribution()` |
| تسجيل المصروف وتحديث المتبقي | المصروف يُحفظ ويتحدث المتبقي في الرئيسية والمصروف واللوحة | `ExpenseActivity.java`, `BudgetData.java` |
| تحذير عند تجاوز ميزانية الفئة | AlertDialog قبل الحفظ + تنبيه عند 80% + تنبيه تجاوز الميزانية الكلية | `ExpenseActivity.saveExpense()` / `commitExpense()` |
| أول ربط مع Firebase Authentication | تسجيل دخول / إنشاء حساب، ويظهر الاسم أو الإيميل في الرئيسية | `LoginActivity.java`, `AuthHelper.java`, `MainActivity.java` |

## ملفات جديدة
`SmartBudgetApp.java` (يطبق الوضع الليلي عند فتح التطبيق)، `BudgetData.java` (البيانات المشتركة بين الشاشات)، `AuthHelper.java`، `LoginActivity.java`، `activity_login.xml`، `nav_bottom.xml`، `main_menu.xml`، `values-night/colors.xml`.

## ملفات تغيّرت
- `build.gradle.kts` و `app/build.gradle.kts` و `libs.versions.toml`: إضافة Firebase Auth.
- `AndroidManifest.xml`: شاشة الدخول أصبحت شاشة البداية + صلاحية الإنترنت.
- `themes.xml`: صار الثيم DayNight، وتم تحويل الألوان الثابتة في الـ layouts والـ drawables إلى `@color/...` عشان الوضع الليلي يشتغل.
- `activity_expense.xml` (نص المتبقي في الفئة) و `activity_dashboard.xml` (إضافة ids فقط).
- كل ملفات Java الرئيسية (Base, Main, Expense, Dashboard, BudgetCreation, SalaryDistribution).

## إعداد Firebase (لازم تسوونه مرة وحدة)
1. افتحوا https://console.firebase.google.com وأنشئوا مشروع جديد.
2. Add app > Android، وكتبوا Package name: `com.example.smartbudget`.
3. حمّلوا `google-services.json` وحطوه داخل مجلد **app/** (بجانب app/build.gradle.kts).
4. من Authentication > Sign-in method فعّلوا **Email/Password**.
5. اعملوا Sync Gradle ثم Run.

ملاحظة: بدون `google-services.json` المشروع يتبني ويشتغل، لكن زر الدخول يعطي رسالة "Firebase is not configured" ويمكن استخدام "المتابعة كضيف".

## سيناريو تجربة سريع للعرض
1. Create account (اسم + إيميل + كلمة مرور 6 أحرف+) فتظهر "Welcome, الاسم!".
2. Budget: الشهر + السنة + راتب 8000 > Save budget > Next.
3. Distribution: Auto distribute > Calculate.
4. Expense: Food، مبلغ 1700، اختاروا التاريخ > Save (ميزانية الطعام 1600 فيطلع تحذير Over budget).
5. Dashboard: شريط الطعام أحمر + التنبيه + آخر المصروفات. Home: الأرقام تغيّرت.
6. القائمة العلوية: Reports / Notifications / Dark mode / About.

## قرارات تصميم (للنقاش مع الدكتورة)
- فئتا Education و Health تُحسبان ضمن "Essential living" لأن شاشة التوزيع فيها 6 فئات فقط.
- البيانات الحالية في الذاكرة (تضيع عند إغلاق التطبيق)، وفي Stage 3 تنتقل إلى SQLite و Firebase.
- Remaining budget = الميزانية الموزعة − المصروفات، و Balance = الدخل − المصروفات.
- خيار "Auto dark mode (light sensor)" في الإعدادات مؤجل لـ Stage 3 (الحساسات)، أما Dark Mode في القائمة فيدوي.
