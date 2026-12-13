package com.example.smartbudget;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/**
 * Rule-based financial tips (Stage 3). The rules use the planned budget and the real expenses
 * of the user. The generated tips are also saved in the "recommendations" table.
 */
public class Recommender {

    public static List<String> generate(Context c, BudgetData d) {
        ArrayList<String> tips = new ArrayList<>();

        if (!d.isDistributed()) {
            tips.add(c.getString(R.string.rec_distribute));
        } else {
            int food = d.usedPercent(1);
            if (food >= 80) {
                tips.add(c.getString(R.string.rec_food_fmt, food));
            }
            int transport = d.usedPercent(2);
            if (transport >= 80) {
                tips.add(c.getString(R.string.rec_transport_fmt, transport));
            }
            int fun = d.usedPercent(5);
            if (fun >= 80) {
                tips.add(c.getString(R.string.rec_entertainment_fmt, fun));
            }
            if (d.getPlanned(4) > 0 && d.spentIn(4) <= 0 && d.totalSpent() > 0) {
                tips.add(c.getString(R.string.rec_no_savings));
            }
            if (d.remainingBudget() < 0) {
                tips.add(c.getString(R.string.rec_total_exceeded));
            }
            int saved = d.usedPercent(4);
            if (d.getPlanned(4) > 0 && saved >= 75) {
                tips.add(c.getString(R.string.rec_savings_good_fmt, saved));
            }
        }

        if (tips.size() < 2) {
            tips.add(c.getString(R.string.rec_subscriptions));
        }
        if (tips.size() < 2) {
            tips.add(c.getString(R.string.rec_general));
        }
        d.getDb().replaceRecommendations(d.getUserId(), tips);
        return tips;
    }
}
