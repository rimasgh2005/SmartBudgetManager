package com.example.smartbudget;

import android.content.Context;

import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.messaging.FirebaseMessaging;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cloud synchronisation with Cloud Firestore (Stage 3).
 * Structure:  users/{uid}/budget/current   and   users/{uid}/expenses/{uuid}
 *
 * Offline behaviour: expenses are always saved in SQLite first (synced = 0).
 * They are marked as synced when Firestore confirms the write. Pending expenses are sent
 * again by syncPending() the next time the app starts. Guests (no account) are not synced.
 */
public class SyncManager {

    private static DocumentReference userDoc(Context c) {
        FirebaseUser user = AuthHelper.currentUser(c);
        if (user == null) {
            return null;
        }
        try {
            return FirebaseFirestore.getInstance().collection("users").document(user.getUid());
        } catch (Exception e) {
            return null;
        }
    }

    public static void pushBudget(Context c) {
        DocumentReference doc = userDoc(c);
        if (doc == null) {
            return;
        }
        BudgetData d = BudgetData.get();
        Map<String, Object> m = new HashMap<>();
        m.put("title", d.getTitle());
        m.put("salary", d.getSalary());
        m.put("extra", d.getExtra());
        m.put("distBase", d.getDistBase());
        List<Integer> percents = new ArrayList<>();
        for (int p : d.getPercents()) {
            percents.add(p);
        }
        m.put("percents", percents);
        doc.collection("budget").document("current").set(m);
    }

    public static void pushExpense(final Context c, final BudgetData.ExpenseItem e) {
        DocumentReference doc = userDoc(c);
        if (doc == null) {
            return;
        }
        Map<String, Object> m = new HashMap<>();
        m.put("uuid", e.uuid);
        m.put("bucket", e.bucket);
        m.put("title", e.title);
        m.put("category", e.category);
        m.put("date", e.date);
        m.put("amount", e.amount);
        m.put("payment", e.payment);
        m.put("location", e.location);
        m.put("createdAt", e.createdAt);
        doc.collection("expenses").document(e.uuid).set(m)
                .addOnSuccessListener(new OnSuccessListener<Void>() {
                    @Override
                    public void onSuccess(Void unused) {
                        DBHelper.get(c).markSynced(e.uuid);
                    }
                });
    }

    public static void deleteExpense(Context c, String uuid) {
        DocumentReference doc = userDoc(c);
        if (doc != null) {
            doc.collection("expenses").document(uuid).delete();
        }
    }

    /** Sends the budget and every expense that was saved while offline. */
    public static void syncPending(Context c) {
        DocumentReference doc = userDoc(c);
        if (doc == null) {
            return;
        }
        BudgetData d = BudgetData.get();
        if (d.hasBudget()) {
            pushBudget(c);
        }
        for (BudgetData.ExpenseItem e : d.getDb().loadUnsyncedExpenses(d.getUserId())) {
            pushExpense(c, e);
        }
        // Save the FCM token so the console / a server can notify this device
        final Context app = c.getApplicationContext();
        FirebaseMessaging.getInstance().getToken().addOnSuccessListener(new OnSuccessListener<String>() {
            @Override
            public void onSuccess(String token) {
                saveToken(app, token);
            }
        });
    }

    public static void saveToken(Context c, String token) {
        DocumentReference doc = userDoc(c);
        if (doc == null || token == null) {
            return;
        }
        Map<String, Object> m = new HashMap<>();
        m.put("fcmToken", token);
        doc.set(m, SetOptions.merge());
    }

    /**
     * New device / reinstall: if this account has no local data, download the budget and the
     * expenses from Firestore, then run "done" on the main thread.
     */
    public static void restoreIfEmpty(final Context c, final Runnable done) {
        final DocumentReference doc = userDoc(c);
        if (doc == null) {
            return;
        }
        final BudgetData d = BudgetData.get();
        if (d.hasBudget() || !d.getExpenses().isEmpty()) {
            return;
        }
        doc.collection("budget").document("current").get()
                .addOnSuccessListener(new OnSuccessListener<DocumentSnapshot>() {
                    @Override
                    public void onSuccess(DocumentSnapshot s) {
                        if (s.exists()) {
                            int[] p = new int[BudgetData.BUCKETS];
                            Object raw = s.get("percents");
                            if (raw instanceof List) {
                                List<?> list = (List<?>) raw;
                                for (int i = 0; i < list.size() && i < p.length; i++) {
                                    if (list.get(i) instanceof Number) {
                                        p[i] = ((Number) list.get(i)).intValue();
                                    }
                                }
                            }
                            String title = s.getString("title");
                            d.restoreBudget(title == null ? "" : title, num(s.getDouble("salary")),
                                    num(s.getDouble("extra")), num(s.getDouble("distBase")), p);
                        }
                        restoreExpenses(doc, d, done);
                    }
                });
    }

    private static void restoreExpenses(DocumentReference doc, final BudgetData d, final Runnable done) {
        doc.collection("expenses").get().addOnSuccessListener(new OnSuccessListener<QuerySnapshot>() {
            @Override
            public void onSuccess(QuerySnapshot q) {
                for (DocumentSnapshot e : q.getDocuments()) {
                    Long bucket = e.getLong("bucket");
                    Long created = e.getLong("createdAt");
                    d.restoreExpense(e.getId(),
                            bucket == null ? 0 : bucket.intValue(),
                            e.getString("title"), e.getString("category"), e.getString("date"),
                            num(e.getDouble("amount")), e.getString("payment"),
                            e.getString("location"),
                            created == null ? System.currentTimeMillis() : created);
                }
                d.reload();
                if (done != null) {
                    done.run();
                }
            }
        });
    }

    private static double num(Double value) {
        return value == null ? 0 : value;
    }
}
