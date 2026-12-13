package com.example.smartbudget;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Local SQLite database (Stage 3). Every row belongs to a user_id
 * (the Firebase uid, or "guest"), so different accounts do not mix their data.
 *
 * Tables: users, budgets, income, budget_categories, salary_distribution, expenses,
 * alerts, recommendations, challenges (our group feature), exchange_rates (API cache).
 */
public class DBHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "smartbudget.db";
    private static final int DB_VERSION = 1;

    private static DBHelper instance;

    public static synchronized DBHelper get(Context context) {
        if (instance == null) {
            instance = new DBHelper(context.getApplicationContext());
        }
        return instance;
    }

    private DBHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE users (user_id TEXT PRIMARY KEY, name TEXT, email TEXT, "
                + "currency TEXT, monthly_salary REAL)");
        db.execSQL("CREATE TABLE budgets (user_id TEXT PRIMARY KEY, title TEXT, salary REAL, "
                + "extra REAL, total_income REAL, dist_base REAL DEFAULT 0)");
        db.execSQL("CREATE TABLE income (income_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id TEXT, amount REAL, source TEXT, date TEXT, description TEXT)");
        db.execSQL("CREATE TABLE budget_categories (category_id INTEGER, user_id TEXT, "
                + "category_name TEXT, planned_amount REAL DEFAULT 0, spending_limit REAL DEFAULT 0, "
                + "PRIMARY KEY (category_id, user_id))");
        db.execSQL("CREATE TABLE salary_distribution (distribution_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id TEXT, category_id INTEGER, percentage INTEGER, amount REAL, "
                + "month INTEGER, year INTEGER)");
        db.execSQL("CREATE TABLE expenses (expense_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "uuid TEXT UNIQUE, user_id TEXT, category_id INTEGER, amount REAL, date TEXT, "
                + "description TEXT, category_label TEXT, payment_method TEXT, location TEXT, "
                + "created_at INTEGER, synced INTEGER DEFAULT 0)");
        db.execSQL("CREATE TABLE alerts (alert_id INTEGER PRIMARY KEY AUTOINCREMENT, user_id TEXT, "
                + "alert_type INTEGER, message TEXT, date INTEGER, status INTEGER DEFAULT 0, "
                + "category_id INTEGER)");
        db.execSQL("CREATE TABLE recommendations (recommendation_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id TEXT, recommendation_text TEXT, generated_date INTEGER)");
        db.execSQL("CREATE TABLE challenges (challenge_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id TEXT, kind INTEGER, duration INTEGER, target_amount REAL, "
                + "progress INTEGER DEFAULT 0, status INTEGER DEFAULT 0, start_time INTEGER)");
        db.execSQL("CREATE TABLE exchange_rates (currency TEXT PRIMARY KEY, rate REAL, updated TEXT)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        String[] tables = {"users", "budgets", "income", "budget_categories", "salary_distribution",
                "expenses", "alerts", "recommendations", "challenges", "exchange_rates"};
        for (String t : tables) {
            db.execSQL("DROP TABLE IF EXISTS " + t);
        }
        onCreate(db);
    }

    private static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    // ================= Users =================

    public void upsertUser(String userId, String name, String email, String currency, double salary) {
        ContentValues v = new ContentValues();
        v.put("user_id", userId);
        v.put("name", name);
        v.put("email", email);
        v.put("currency", currency);
        v.put("monthly_salary", salary);
        getWritableDatabase().insertWithOnConflict("users", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    // ================= Budget and income =================

    public static class BudgetRow {
        public String title;
        public double salary, extra, income, distBase;
    }

    public void saveBudget(String userId, String title, double salary, double extra) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            double oldBase = 0;
            BudgetRow old = loadBudget(userId);
            if (old != null) {
                oldBase = old.distBase;
            }
            ContentValues b = new ContentValues();
            b.put("user_id", userId);
            b.put("title", title);
            b.put("salary", salary);
            b.put("extra", extra);
            b.put("total_income", salary + extra);
            b.put("dist_base", oldBase);
            db.insertWithOnConflict("budgets", null, b, SQLiteDatabase.CONFLICT_REPLACE);

            db.delete("income", "user_id=?", new String[]{userId});
            insertIncome(db, userId, salary, "Salary");
            if (extra > 0) {
                insertIncome(db, userId, extra, "Additional income");
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private void insertIncome(SQLiteDatabase db, String userId, double amount, String source) {
        ContentValues v = new ContentValues();
        v.put("user_id", userId);
        v.put("amount", amount);
        v.put("source", source);
        v.put("date", today());
        v.put("description", source);
        db.insert("income", null, v);
    }


    public BudgetRow loadBudget(String userId) {
        Cursor c = getReadableDatabase().query("budgets", null, "user_id=?",
                new String[]{userId}, null, null, null);
        try {
            if (c.moveToFirst()) {
                BudgetRow r = new BudgetRow();
                r.title = c.getString(c.getColumnIndexOrThrow("title"));
                r.salary = c.getDouble(c.getColumnIndexOrThrow("salary"));
                r.extra = c.getDouble(c.getColumnIndexOrThrow("extra"));
                r.income = c.getDouble(c.getColumnIndexOrThrow("total_income"));
                r.distBase = c.getDouble(c.getColumnIndexOrThrow("dist_base"));
                if (r.title == null) {
                    r.title = "";
                }
                return r;
            }
            return null;
        } finally {
            c.close();
        }
    }

    // ================= Categories and salary distribution =================

    public void ensureCategories(String userId, String[] names) {
        SQLiteDatabase db = getWritableDatabase();
        for (int i = 0; i < names.length; i++) {
            ContentValues v = new ContentValues();
            v.put("category_id", i);
            v.put("user_id", userId);
            v.put("category_name", names[i]);
            db.insertWithOnConflict("budget_categories", null, v, SQLiteDatabase.CONFLICT_IGNORE);
        }
    }

    public void saveDistribution(String userId, String[] names, double base, int[] percents) {
        SQLiteDatabase db = getWritableDatabase();
        Calendar cal = Calendar.getInstance();
        db.beginTransaction();
        try {
            db.delete("salary_distribution", "user_id=?", new String[]{userId});
            for (int i = 0; i < percents.length; i++) {
                double amount = base * percents[i] / 100.0;

                ContentValues d = new ContentValues();
                d.put("user_id", userId);
                d.put("category_id", i);
                d.put("percentage", percents[i]);
                d.put("amount", amount);
                d.put("month", cal.get(Calendar.MONTH) + 1);
                d.put("year", cal.get(Calendar.YEAR));
                db.insert("salary_distribution", null, d);

                ContentValues c = new ContentValues();
                c.put("category_id", i);
                c.put("user_id", userId);
                c.put("category_name", names[i]);
                c.put("planned_amount", amount);
                c.put("spending_limit", amount);
                db.insertWithOnConflict("budget_categories", null, c, SQLiteDatabase.CONFLICT_REPLACE);
            }
            ContentValues b = new ContentValues();
            b.put("dist_base", base);
            db.update("budgets", b, "user_id=?", new String[]{userId});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public double[] loadPlanned(String userId, int count) {
        double[] out = new double[count];
        Cursor c = getReadableDatabase().query("budget_categories", null, "user_id=?",
                new String[]{userId}, null, null, "category_id");
        try {
            while (c.moveToNext()) {
                int id = c.getInt(c.getColumnIndexOrThrow("category_id"));
                if (id >= 0 && id < count) {
                    out[id] = c.getDouble(c.getColumnIndexOrThrow("planned_amount"));
                }
            }
        } finally {
            c.close();
        }
        return out;
    }

    public int[] loadPercents(String userId, int count) {
        int[] out = new int[count];
        Cursor c = getReadableDatabase().query("salary_distribution", null, "user_id=?",
                new String[]{userId}, null, null, "category_id");
        try {
            while (c.moveToNext()) {
                int id = c.getInt(c.getColumnIndexOrThrow("category_id"));
                if (id >= 0 && id < count) {
                    out[id] = c.getInt(c.getColumnIndexOrThrow("percentage"));
                }
            }
        } finally {
            c.close();
        }
        return out;
    }

    // ================= Expenses =================

    public long insertExpense(String userId, String uuid, int bucket, String title, String category,
                              String date, double amount, String payment, String location,
                              long createdAt, boolean synced) {
        ContentValues v = new ContentValues();
        v.put("uuid", uuid);
        v.put("user_id", userId);
        v.put("category_id", bucket);
        v.put("amount", amount);
        v.put("date", date);
        v.put("description", title);
        v.put("category_label", category);
        v.put("payment_method", payment);
        v.put("location", location);
        v.put("created_at", createdAt);
        v.put("synced", synced ? 1 : 0);
        return getWritableDatabase().insert("expenses", null, v);
    }

    public void updateExpenseAmount(long id, double amount) {
        ContentValues v = new ContentValues();
        v.put("amount", amount);
        v.put("synced", 0);
        getWritableDatabase().update("expenses", v, "expense_id=?", new String[]{String.valueOf(id)});
    }

    public void deleteExpense(long id) {
        getWritableDatabase().delete("expenses", "expense_id=?", new String[]{String.valueOf(id)});
    }

    public void markSynced(String uuid) {
        ContentValues v = new ContentValues();
        v.put("synced", 1);
        getWritableDatabase().update("expenses", v, "uuid=?", new String[]{uuid});
    }

    public boolean hasExpense(String uuid) {
        Cursor c = getReadableDatabase().query("expenses", new String[]{"expense_id"}, "uuid=?",
                new String[]{uuid}, null, null, null);
        try {
            return c.moveToFirst();
        } finally {
            c.close();
        }
    }

    public List<BudgetData.ExpenseItem> loadExpenses(String userId) {
        return queryExpenses("user_id=?", new String[]{userId});
    }

    public List<BudgetData.ExpenseItem> loadUnsyncedExpenses(String userId) {
        return queryExpenses("user_id=? AND synced=0", new String[]{userId});
    }

    private List<BudgetData.ExpenseItem> queryExpenses(String where, String[] args) {
        ArrayList<BudgetData.ExpenseItem> list = new ArrayList<>();
        Cursor c = getReadableDatabase().query("expenses", null, where, args, null, null,
                "created_at DESC");
        try {
            while (c.moveToNext()) {
                list.add(new BudgetData.ExpenseItem(
                        c.getLong(c.getColumnIndexOrThrow("expense_id")),
                        c.getString(c.getColumnIndexOrThrow("uuid")),
                        c.getInt(c.getColumnIndexOrThrow("category_id")),
                        c.getString(c.getColumnIndexOrThrow("description")),
                        c.getString(c.getColumnIndexOrThrow("category_label")),
                        c.getString(c.getColumnIndexOrThrow("date")),
                        c.getDouble(c.getColumnIndexOrThrow("amount")),
                        c.getString(c.getColumnIndexOrThrow("payment_method")),
                        c.getString(c.getColumnIndexOrThrow("location")),
                        c.getLong(c.getColumnIndexOrThrow("created_at"))));
            }
        } finally {
            c.close();
        }
        return list;
    }

    /** Total of one category since a time (used by the challenges). */
    public double sumBucketSince(String userId, int bucket, long since) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT SUM(amount) FROM expenses WHERE user_id=? AND category_id=? AND created_at>=?",
                new String[]{userId, String.valueOf(bucket), String.valueOf(since)});
        try {
            return c.moveToFirst() ? c.getDouble(0) : 0;
        } finally {
            c.close();
        }
    }

    // ================= Alerts =================

    public void insertAlert(String userId, int type, String message, int bucket) {
        ContentValues v = new ContentValues();
        v.put("user_id", userId);
        v.put("alert_type", type);
        v.put("message", message);
        v.put("date", System.currentTimeMillis());
        v.put("status", 0);
        v.put("category_id", bucket);
        getWritableDatabase().insert("alerts", null, v);
    }

    public List<BudgetData.AlertItem> loadUnreadAlerts(String userId) {
        ArrayList<BudgetData.AlertItem> list = new ArrayList<>();
        Cursor c = getReadableDatabase().query("alerts", null, "user_id=? AND status=0",
                new String[]{userId}, null, null, "alert_id DESC");
        try {
            while (c.moveToNext()) {
                list.add(new BudgetData.AlertItem(
                        c.getInt(c.getColumnIndexOrThrow("alert_type")),
                        c.getString(c.getColumnIndexOrThrow("message"))));
            }
        } finally {
            c.close();
        }
        return list;
    }

    public void markAlertsRead(String userId) {
        ContentValues v = new ContentValues();
        v.put("status", 1);
        getWritableDatabase().update("alerts", v, "user_id=?", new String[]{userId});
    }

    // ================= Recommendations =================

    public void replaceRecommendations(String userId, List<String> texts) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("recommendations", "user_id=?", new String[]{userId});
            for (String t : texts) {
                ContentValues v = new ContentValues();
                v.put("user_id", userId);
                v.put("recommendation_text", t);
                v.put("generated_date", System.currentTimeMillis());
                db.insert("recommendations", null, v);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // ================= Challenges (Group 9 feature) =================

    public static class ChallengeRow {
        public long id;
        public int kind;
        public int duration;     // days: 7 weekly, 30 monthly
        public double target;
        public int progress;
        public int status;       // 0 active, 1 completed, 2 failed/cancelled
        public long start;
    }

    public long insertChallenge(String userId, int kind, int duration, double target, long start) {
        // a new challenge replaces the active one
        ContentValues old = new ContentValues();
        old.put("status", 2);
        getWritableDatabase().update("challenges", old, "user_id=? AND status=0", new String[]{userId});

        ContentValues v = new ContentValues();
        v.put("user_id", userId);
        v.put("kind", kind);
        v.put("duration", duration);
        v.put("target_amount", target);
        v.put("progress", 0);
        v.put("status", 0);
        v.put("start_time", start);
        return getWritableDatabase().insert("challenges", null, v);
    }

    /** The active challenge, or the most recent one if none is active (null if none at all). */
    public ChallengeRow currentChallenge(String userId) {
        Cursor c = getReadableDatabase().query("challenges", null, "user_id=?",
                new String[]{userId}, null, null,
                "CASE WHEN status=0 THEN 0 ELSE 1 END, challenge_id DESC", "1");
        try {
            if (c.moveToFirst()) {
                ChallengeRow r = new ChallengeRow();
                r.id = c.getLong(c.getColumnIndexOrThrow("challenge_id"));
                r.kind = c.getInt(c.getColumnIndexOrThrow("kind"));
                r.duration = c.getInt(c.getColumnIndexOrThrow("duration"));
                r.target = c.getDouble(c.getColumnIndexOrThrow("target_amount"));
                r.progress = c.getInt(c.getColumnIndexOrThrow("progress"));
                r.status = c.getInt(c.getColumnIndexOrThrow("status"));
                r.start = c.getLong(c.getColumnIndexOrThrow("start_time"));
                return r;
            }
            return null;
        } finally {
            c.close();
        }
    }

    public void updateChallenge(long id, int progress, int status) {
        ContentValues v = new ContentValues();
        v.put("progress", progress);
        v.put("status", status);
        getWritableDatabase().update("challenges", v, "challenge_id=?", new String[]{String.valueOf(id)});
    }

    /** Number of challenges with a status (duration = -1 means any duration). */
    public int countChallenges(String userId, int status, int duration) {
        String sql = "SELECT COUNT(*) FROM challenges WHERE user_id=? AND status=?";
        String[] args;
        if (duration > 0) {
            sql += " AND duration=?";
            args = new String[]{userId, String.valueOf(status), String.valueOf(duration)};
        } else {
            args = new String[]{userId, String.valueOf(status)};
        }
        Cursor c = getReadableDatabase().rawQuery(sql, args);
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    // ================= Exchange-rate cache (web service) =================

    public void saveRates(Map<String, Double> rates, String updated) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("exchange_rates", null, null);
            for (Map.Entry<String, Double> e : rates.entrySet()) {
                ContentValues v = new ContentValues();
                v.put("currency", e.getKey());
                v.put("rate", e.getValue());
                v.put("updated", updated);
                db.insert("exchange_rates", null, v);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public Map<String, Double> loadRates() {
        LinkedHashMap<String, Double> map = new LinkedHashMap<>();
        Cursor c = getReadableDatabase().query("exchange_rates", null, null, null, null, null, "currency");
        try {
            while (c.moveToNext()) {
                map.put(c.getString(c.getColumnIndexOrThrow("currency")),
                        c.getDouble(c.getColumnIndexOrThrow("rate")));
            }
        } finally {
            c.close();
        }
        return map;
    }

    public String loadRatesUpdated() {
        Cursor c = getReadableDatabase().query("exchange_rates", new String[]{"updated"}, null, null,
                null, null, null, "1");
        try {
            return c.moveToFirst() ? c.getString(0) : "";
        } finally {
            c.close();
        }
    }
}
