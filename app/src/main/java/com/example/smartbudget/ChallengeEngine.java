package com.example.smartbudget;

import android.content.Context;

/**
 * Rules of the Budget Challenges (Group 9 feature). The progress is calculated automatically
 * from the expenses saved in SQLite after the challenge start time:
 *  0 Save a fixed amount        -> deposits in the Savings category reach the target
 *  1 Save 10% of my salary      -> same rule, target = 10% of income (2.5% for a weekly challenge)
 *  2 Keep Food under a limit    -> food expenses stay under the limit until the period ends
 *  3 No Entertainment spending  -> no Entertainment expense until the period ends
 */
public class ChallengeEngine {

    public static final int KIND_SAVE_AMOUNT = 0;
    public static final int KIND_SAVE_PERCENT = 1;
    public static final int KIND_FOOD_LIMIT = 2;
    public static final int KIND_NO_ENTERTAINMENT = 3;

    public static final int ACTIVE = 0;
    public static final int COMPLETED = 1;
    public static final int FAILED = 2;

    private static final long DAY = 24L * 60 * 60 * 1000;

    public static DBHelper.ChallengeRow start(int kind, int durationDays, double target) {
        BudgetData d = BudgetData.get();
        d.getDb().insertChallenge(d.getUserId(), kind, durationDays, target, System.currentTimeMillis());
        return d.getDb().currentChallenge(d.getUserId());
    }

    /**
     * Recalculates the active challenge. When it finishes (completed or failed) an alert and a
     * notification are created once. Returns the current challenge (or null).
     */
    public static DBHelper.ChallengeRow refresh(Context c) {
        BudgetData d = BudgetData.get();
        DBHelper db = d.getDb();
        DBHelper.ChallengeRow ch = db.currentChallenge(d.getUserId());
        if (ch == null || ch.status != ACTIVE) {
            return ch;
        }

        long elapsed = System.currentTimeMillis() - ch.start;
        int timePercent = (int) Math.min(100, elapsed * 100 / (ch.duration * DAY));
        int progress;
        int status = ACTIVE;

        switch (ch.kind) {
            case KIND_SAVE_AMOUNT:
            case KIND_SAVE_PERCENT: {
                double saved = d.spentSince(4, ch.start);
                progress = ch.target > 0 ? (int) Math.min(100, Math.round(saved * 100 / ch.target)) : 0;
                if (progress >= 100) {
                    status = COMPLETED;
                }
                break;
            }
            case KIND_FOOD_LIMIT: {
                double food = d.spentSince(1, ch.start);
                progress = timePercent;
                if (food > ch.target) {
                    status = FAILED;
                } else if (timePercent >= 100) {
                    status = COMPLETED;
                }
                break;
            }
            default: {
                double entertainment = d.spentSince(5, ch.start);
                progress = timePercent;
                if (entertainment > 0) {
                    status = FAILED;
                } else if (timePercent >= 100) {
                    status = COMPLETED;
                }
                break;
            }
        }

        ch.progress = progress;
        ch.status = status;
        db.updateChallenge(ch.id, progress, status);

        if (status == COMPLETED) {
            announce(c, d, BudgetData.TYPE_SUCCESS, R.string.alert_challenge_done);
        } else if (status == FAILED) {
            announce(c, d, BudgetData.TYPE_EXCEEDED, R.string.alert_challenge_failed);
        }
        return ch;
    }

    private static void announce(Context c, BudgetData d, int type, int messageRes) {
        String message = c.getString(messageRes);
        d.addAlert(type, message, -1);
        NotificationHelper.show(c, c.getString(R.string.app_name), message);
    }
}
