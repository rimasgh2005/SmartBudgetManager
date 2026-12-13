package com.example.smartbudget;

import android.content.Context;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * The data of the signed-in user (or the guest) used by all screens.
 * Stage 3: the data is stored in SQLite (DBHelper) and loaded again when the app is reopened.
 * Every change is also pushed to Firestore (SyncManager) when the user is signed in.
 *
 * The salary is distributed over 6 "buckets" (same order as the distribution screen):
 * 0 Essential living, 1 Food, 2 Transportation, 3 Bills, 4 Savings, 5 Entertainment.
 */
public class BudgetData {

    public static final int BUCKETS = 6;
    public static final int TYPE_WARNING = 0;
    public static final int TYPE_EXCEEDED = 1;
    public static final int TYPE_SUCCESS = 2;

    public static final int[] BUCKET_NAMES = {
            R.string.cat_essentials, R.string.cat_food, R.string.cat_transport,
            R.string.cat_bills, R.string.cat_savings, R.string.cat_entertainment};

    // Order of R.array.category_list -> bucket (Education and Health belong to Essential living)
    private static final int[] SPINNER_TO_BUCKET = {1, 2, 3, 0, 0, 5, 4};

    public static class ExpenseItem {
        public final long id;
        public final String uuid;
        public final int bucket;
        public final String title;
        public final String category;
        public final String date;
        public final double amount;
        public final String payment;
        public final String location;   // "lat,lon" or null
        public final long createdAt;

        public ExpenseItem(long id, String uuid, int bucket, String title, String category,
                           String date, double amount, String payment, String location,
                           long createdAt) {
            this.id = id;
            this.uuid = uuid;
            this.bucket = bucket;
            this.title = title;
            this.category = category;
            this.date = date;
            this.amount = amount;
            this.payment = payment;
            this.location = location;
            this.createdAt = createdAt;
        }
    }

    public static class AlertItem {
        public final int type;
        public final String message;

        public AlertItem(int type, String message) {
            this.type = type;
            this.message = message;
        }
    }

    private static BudgetData instance;

    public static BudgetData get() {
        if (instance == null) {
            instance = new BudgetData();
        }
        return instance;
    }

    /** Loads the data of the current user from SQLite (does nothing if it is already loaded). */
    public static void load(Context context) {
        BudgetData d = get();
        String uid = AuthHelper.userId(context);
        if (d.loadedFor != null && d.loadedFor.equals(uid)) {
            return;
        }
        d.app = context.getApplicationContext();
        d.db = DBHelper.get(d.app);
        d.userId = uid;
        d.loadedFor = uid;
        d.reload();
    }

    private Context app;
    private DBHelper db;
    private String userId = "guest";
    private String loadedFor = null;

    private String budgetTitle = "";
    private double salary = 0, extra = 0, income = 0, distBase = 0;
    private boolean distributed = false;
    private boolean totalAlerted = false;
    private int[] percents = new int[BUCKETS];
    private final double[] planned = new double[BUCKETS];
    private final double[] spent = new double[BUCKETS];
    private final ArrayList<ExpenseItem> expenses = new ArrayList<>();   // newest first
    private final ArrayList<AlertItem> alerts = new ArrayList<>();       // newest first

    private BudgetData() {
    }

    private String[] categoryNames() {
        String[] names = new String[BUCKETS];
        for (int i = 0; i < BUCKETS; i++) {
            names[i] = app.getString(BUCKET_NAMES[i]);
        }
        return names;
    }

    /** Reads everything again from the database. */
    public void reload() {
        DBHelper.BudgetRow b = db.loadBudget(userId);
        if (b != null) {
            budgetTitle = b.title;
            salary = b.salary;
            extra = b.extra;
            income = b.income;
            distBase = b.distBase;
        } else {
            budgetTitle = "";
            salary = 0;
            extra = 0;
            income = 0;
            distBase = 0;
        }
        db.ensureCategories(userId, categoryNames());
        double[] p = db.loadPlanned(userId, BUCKETS);
        System.arraycopy(p, 0, planned, 0, BUCKETS);
        percents = db.loadPercents(userId, BUCKETS);
        distributed = totalPlanned() > 0;

        expenses.clear();
        expenses.addAll(db.loadExpenses(userId));
        Arrays.fill(spent, 0);
        for (ExpenseItem e : expenses) {
            spent[e.bucket] += e.amount;
        }

        alerts.clear();
        alerts.addAll(db.loadUnreadAlerts(userId));
        totalAlerted = false;
    }

    // ---------- Accessors used by the database / cloud layers ----------

    public DBHelper getDb() {
        return db;
    }

    public String getUserId() {
        return userId;
    }

    public String getTitle() {
        return budgetTitle;
    }

    public double getSalary() {
        return salary;
    }

    public double getExtra() {
        return extra;
    }

    public double getDistBase() {
        return distBase;
    }

    public int[] getPercents() {
        return percents;
    }

    // ---------- Budget and distribution ----------

    public void setBudget(String title, double newSalary, double newExtra) {
        budgetTitle = title;
        salary = newSalary;
        extra = newExtra;
        income = newSalary + newExtra;
        db.saveBudget(userId, title, newSalary, newExtra);
        SyncManager.pushBudget(app);
    }

    public void setIncomeIfEmpty(double value) {
        if (income <= 0) {
            setBudget(budgetTitle, value, 0);
        }
    }

    /** Basic salary distribution logic: amount = salary x percentage / 100. */
    public void setDistribution(double base, int[] newPercents) {
        percents = Arrays.copyOf(newPercents, BUCKETS);
        distBase = base;
        for (int i = 0; i < BUCKETS; i++) {
            planned[i] = base * percents[i] / 100.0;
        }
        distributed = true;
        db.saveDistribution(userId, categoryNames(), base, percents);
        SyncManager.pushBudget(app);
    }

    public boolean isDistributed() {
        return distributed;
    }

    public boolean hasBudget() {
        return income > 0;
    }

    public double getIncome() {
        return income;
    }

    public double getPlanned(int bucket) {
        return planned[bucket];
    }

    // ---------- Expenses ----------

    public ExpenseItem addExpense(String title, String category, String date, double amount,
                                  int bucket, String payment, String location) {
        String uuid = UUID.randomUUID().toString();
        long now = System.currentTimeMillis();
        long id = db.insertExpense(userId, uuid, bucket, title, category, date, amount,
                payment, location, now, false);
        ExpenseItem item = new ExpenseItem(id, uuid, bucket, title, category, date, amount,
                payment, location, now);
        expenses.add(0, item);
        spent[bucket] += amount;
        SyncManager.pushExpense(app, item);
        return item;
    }

    public void updateExpenseAmount(long id, double newAmount) {
        db.updateExpenseAmount(id, newAmount);
        reload();
        for (ExpenseItem e : expenses) {
            if (e.id == id) {
                SyncManager.pushExpense(app, e);
            }
        }
    }

    public void deleteExpense(long id) {
        String uuid = null;
        for (ExpenseItem e : expenses) {
            if (e.id == id) {
                uuid = e.uuid;
            }
        }
        db.deleteExpense(id);
        reload();
        if (uuid != null) {
            SyncManager.deleteExpense(app, uuid);
        }
    }

    public List<ExpenseItem> getExpenses() {
        return expenses;
    }

    public double spentSince(int bucket, long since) {
        return db.sumBucketSince(userId, bucket, since);
    }

    public double totalPlanned() {
        double sum = 0;
        for (double p : planned) {
            sum += p;
        }
        return sum;
    }

    public double totalSpent() {
        double sum = 0;
        for (double s : spent) {
            sum += s;
        }
        return sum;
    }

    /** Current balance = income - expenses. */
    public double balance() {
        return income - totalSpent();
    }

    /** Remaining budget = allocated budget - expenses. */
    public double remainingBudget() {
        return totalPlanned() - totalSpent();
    }

    public double remainingIn(int bucket) {
        return planned[bucket] - spent[bucket];
    }

    public double spentIn(int bucket) {
        return spent[bucket];
    }

    public int usedPercent(int bucket) {
        if (planned[bucket] <= 0) {
            return spent[bucket] > 0 ? 100 : 0;
        }
        return (int) Math.round(spent[bucket] / planned[bucket] * 100);
    }

    public static int bucketOf(int spinnerPosition) {
        if (spinnerPosition < 0 || spinnerPosition >= SPINNER_TO_BUCKET.length) {
            return 0;
        }
        return SPINNER_TO_BUCKET[spinnerPosition];
    }

    // ---------- Alerts ----------

    public void addAlert(int type, String message, int bucket) {
        db.insertAlert(userId, type, message, bucket);
        alerts.add(0, new AlertItem(type, message));
    }

    public List<AlertItem> getAlerts() {
        return alerts;
    }

    /** "Mark as read": the alerts stay in the database but are no longer shown. */
    public void clearAlerts() {
        db.markAlertsRead(userId);
        alerts.clear();
    }

    public boolean isTotalAlerted() {
        return totalAlerted;
    }

    public void setTotalAlerted(boolean value) {
        totalAlerted = value;
    }

    // ---------- Restore from the cloud (does not push back to Firestore) ----------

    public void restoreBudget(String title, double newSalary, double newExtra, double base,
                              int[] newPercents) {
        db.saveBudget(userId, title, newSalary, newExtra);
        if (base > 0 && newPercents != null && newPercents.length == BUCKETS) {
            db.saveDistribution(userId, categoryNames(), base, newPercents);
        }
    }

    public void restoreExpense(String uuid, int bucket, String title, String category, String date,
                               double amount, String payment, String location, long createdAt) {
        if (!db.hasExpense(uuid)) {
            db.insertExpense(userId, uuid, bucket, title, category, date, amount, payment,
                    location, createdAt, true);
        }
    }

    // ---------- Reports and helpers ----------

    private int topBucket() {
        int top = -1;
        double max = 0;
        for (int i = 0; i < BUCKETS; i++) {
            if (spent[i] > max) {
                max = spent[i];
                top = i;
            }
        }
        return top;
    }

    public String buildReport(Context c) {
        String top = c.getString(R.string.report_none);
        int t = topBucket();
        if (t >= 0) {
            top = c.getString(BUCKET_NAMES[t]) + " (" + money(c, spent[t]) + ")";
        }
        String body = c.getString(R.string.report_fmt,
                money(c, income), money(c, totalPlanned()), money(c, totalSpent()),
                money(c, remainingBudget()), money(c, spent[4]), top, expenses.size());
        return budgetTitle.isEmpty() ? body : budgetTitle + "\n\n" + body;
    }

    /** Formats an amount like 4,250.00 SAR (digits are always English). */
    public static String money(Context c, double value) {
        return String.format(Locale.US, "%,.2f", value) + " " + c.getString(R.string.currency);
    }

    /** Called when the user signs out: the next screen loads the data of the next user. */
    public void reset() {
        loadedFor = null;
        expenses.clear();
        alerts.clear();
        Arrays.fill(planned, 0);
        Arrays.fill(spent, 0);
        income = 0;
        distributed = false;
    }
}
