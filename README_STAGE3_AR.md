# Smart Budget Manager - Stage 3 (SQLite + Firebase + الحساسات + Web API)

هذا المشروع يحتوي **Stage 1 + Stage 2 + Stage 3** معاً. افتحوه مباشرة في Android Studio (File > Open) أو انسخوا الملفات فوق مشروعكم.

## ما الجديد في Stage 3
| المتطلب | التنفيذ | الملفات |
|---|---|---|
| SQLite (إضافة/تعديل/حذف/استرجاع) | 9 جداول: users, budgets, income, budget_categories, salary_distribution, expenses, alerts, recommendations, challenges + exchange_rates (كاش الـ API). البيانات ترجع عند إعادة فتح التطبيق، ولكل مستخدم بياناته | `DBHelper.java`, `BudgetData.java` |
| Firebase Firestore (مزامنة) | الميزانية والتوزيع والمصروفات تُرفع إلى `users/{uid}/...`، وعلى جهاز جديد تُسترجع بعد تسجيل الدخول | `SyncManager.java` |
| وضع Offline | المصروف يُحفظ أولاً في SQLite بعلامة synced=0، ويُرسل عندما يرجع الإنترنت أو عند فتح التطبيق | `SyncManager.syncPending()` |
| Firebase Cloud Messaging | استقبال الإشعارات من Firebase Console | `BudgetMessagingService.java` |
| حساس 1: Accelerometer | هز الجوال يفتح شاشة إضافة مصروف (من الإعدادات) | `BaseActivity.java` |
| حساس 2: GPS | حفظ موقع المصروف مع طلب الصلاحية | `LocationHelper.java`, `ExpenseActivity.java` |
| حساس 3: Light | الوضع الليلي التلقائي حسب الإضاءة (من الإعدادات) | `BaseActivity.java` |
| Web API | أسعار الصرف من ExchangeRate-API (بدون مفتاح) + حفظ آخر أسعار + معالجة انقطاع الإنترنت/الأخطاء | `RatesService.java`, الداشبورد |
| النصائح والتوصيات | قواعد مبنية على الصرف الفعلي وتظهر في الداشبورد والرئيسية | `Recommender.java` |
| التنبيهات في شريط الإشعارات | تظهر إذا فعّل المستخدم الإشعارات من الإعدادات | `NotificationHelper.java` |
| الإعدادات تعمل فعلاً | كل Switch يُحفظ ويؤثر على التطبيق | `SettingsActivity.java`, `Prefs.java` |
| تعديل/حذف مصروف | اضغط على المصروف في الداشبورد للتعديل، واضغط مطولاً للحذف | `DashboardActivity.java` |
| ميزة المجموعة 9: Budget Challenges | 4 أنواع تحديات يحسب تقدمها من المصروفات الفعلية، وتُحفظ التحديات والإنجازات في SQLite | `ChallengeEngine.java`, `ChallengesActivity.java` |

### أنواع التحديات
1. ادخار مبلغ محدد: ينجح عندما مجموع مصروفات فئة Savings بعد بداية التحدي يصل للهدف.
2. ادخار 10% من الراتب (أسبوعي = ربع النسبة): نفس القاعدة والهدف محسوب تلقائياً.
3. إبقاء الطعام تحت حد معين: يفشل إذا تجاوزتم الحد، وينجح عند نهاية المدة (7 أو 30 يوم).
4. بدون مصروفات ترفيه: يفشل عند أول مصروف ترفيه، وينجح عند نهاية المدة.
الإنجازات: أول تحدي مكتمل / 3 تحديات مكتملة / 4 تحديات أسبوعية مكتملة.

## إعداد Firebase (إضافة على إعداد Stage 2)
1. ملف `google-services.json` داخل مجلد **app/** (راجعوا README_STAGE2_AR.md).
2. Authentication > Sign-in method > فعّلوا **Email/Password**.
3. **Firestore Database** > Create database (أي منطقة). ثم من تبويب Rules ضعوا:
```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{uid}/{document=**} {
      allow read, write: if request.auth != null && request.auth.uid == uid;
    }
  }
}
```
4. لتجربة FCM: Firebase Console > Messaging > New campaign > Notification، وأرسلوها لتطبيقكم. (بدون الحساب/الملف لا تعمل المزامنة والإشعارات السحابية، لكن بقية التطبيق يعمل.)
5. المزامنة تعمل للحسابات فقط (الضيف يحفظ محلياً في SQLite فقط).

## سيناريو تجربة للعرض
1. أنشئوا حساباً، ثم Create Budget براتب 8000، ثم Auto distribute.
2. Expense: Food بمبلغ 1700 (يطلع تحذير)، وفعّلوا "Attach location" (اسمحوا بالصلاحية).
3. أغلقوا التطبيق وافتحوه: البيانات موجودة (SQLite).
4. Dashboard: النصائح الذكية + أسعار الصرف (جربوا Airplane mode لإظهار الأسعار المحفوظة) + اضغطوا على مصروف لتعديله.
5. Settings: فعّلوا Shake ثم هزّوا الـ emulator (Extended controls > Virtual sensors).
6. Challenges: ابدأوا "ادخار مبلغ محدد = 100"، ثم سجلوا مصروف Savings بمبلغ 100 فيكتمل التحدي وتُفتح الإنجازات.
7. جرّبوا الدخول بنفس الحساب على emulator ثاني: البيانات ترجع من Firestore.

## ملاحظات مهمة
- أسعار الصرف من `open.er-api.com` (مجاني وبدون مفتاح، يحدّث مرة يومياً، ويشترط ذكر المصدر وهو مكتوب في البطاقة).
- Education و Health تُحسبان ضمن "Essential living".
- الخيار "Monthly saving reminders" في الإعدادات يُحفظ فقط، والتذكير الفعلي يُرسل من FCM Console.
- المتبقي غير منفذ: شاشة أهداف الادخار (Savings Goals) كجدول وواجهة، ومزامنة التحديات مع Firestore، والتحديث اللحظي بين جهازين (حالياً الاسترجاع عند الدخول من جهاز جديد).
