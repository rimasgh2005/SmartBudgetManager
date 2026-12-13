package com.example.smartbudget;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.Spinner;
import android.widget.TextView;

/**
 * Screen 6 (our group feature - Group 9: Budget challenges).
 * Stage 3: challenges and achievements are saved in SQLite, and the progress is calculated
 * automatically from the real expenses (see ChallengeEngine).
 */
public class ChallengesActivity extends BaseActivity {

    private RadioButton rbWeekly;
    private Spinner spChallenge;
    private EditText etTarget;
    private TextView tvCurrentChallenge, tvProgress, tvBadgeFirst, tvBadgeSaver, tvBadgeStreak;
    private ProgressBar pbChallenge;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_challenges);
        enableBack();

        rbWeekly = findViewById(R.id.rbWeekly);
        spChallenge = findViewById(R.id.spChallenge);
        etTarget = findViewById(R.id.etTarget);
        tvCurrentChallenge = findViewById(R.id.tvCurrentChallenge);
        tvProgress = findViewById(R.id.tvProgress);
        tvBadgeFirst = findViewById(R.id.tvBadgeFirst);
        tvBadgeSaver = findViewById(R.id.tvBadgeSaver);
        tvBadgeStreak = findViewById(R.id.tvBadgeStreak);
        pbChallenge = findViewById(R.id.pbChallenge);

        findViewById(R.id.btnStartChallenge).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startChallenge();
            }
        });

        findViewById(R.id.btnBackHomeC).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshUi();
    }

    private void startChallenge() {
        BudgetData data = BudgetData.get();
        int kind = spChallenge.getSelectedItemPosition();
        int days = rbWeekly.isChecked() ? 7 : 30;
        double target = 0;

        if (kind == ChallengeEngine.KIND_SAVE_PERCENT) {
            // 10% of the income (a weekly challenge uses a quarter of it)
            if (!data.hasBudget()) {
                toast(R.string.toast_need_budget);
                return;
            }
            target = data.getIncome() * 0.10 * (days == 7 ? 0.25 : 1.0);
        } else if (kind == ChallengeEngine.KIND_SAVE_AMOUNT
                || kind == ChallengeEngine.KIND_FOOD_LIMIT) {
            String text = etTarget.getText().toString().trim();
            if (text.isEmpty()) {
                etTarget.setError(getString(R.string.err_required));
                return;
            }
            try {
                target = Double.parseDouble(text);
            } catch (NumberFormatException e) {
                etTarget.setError(getString(R.string.err_amount));
                return;
            }
            if (target <= 0) {
                etTarget.setError(getString(R.string.err_amount));
                return;
            }
        }

        ChallengeEngine.start(kind, days, target);
        toast(R.string.toast_challenge_started);
        refreshUi();
    }

    // Event style: android:onClick="addProgress" in the XML layout ("Check progress" button)
    public void addProgress(View view) {
        refreshUi();
        toast(R.string.toast_progress_updated);
    }

    private void refreshUi() {
        DBHelper.ChallengeRow row = ChallengeEngine.refresh(this);

        if (row == null) {
            tvCurrentChallenge.setText(R.string.challenge_none);
            pbChallenge.setProgress(0);
            tvProgress.setText(getString(R.string.progress_fmt, 0));
        } else {
            String name = getResources().getStringArray(R.array.challenge_list)[row.kind];
            if (row.status == ChallengeEngine.COMPLETED) {
                tvCurrentChallenge.setText(getString(R.string.challenge_done_fmt, name));
            } else if (row.status == ChallengeEngine.FAILED) {
                tvCurrentChallenge.setText(getString(R.string.challenge_failed_fmt, name));
            } else {
                String duration = getString(row.duration == 7 ? R.string.rb_weekly : R.string.rb_monthly);
                tvCurrentChallenge.setText(getString(R.string.challenge_active_fmt, name, duration));
            }
            pbChallenge.setProgress(row.progress);
            tvProgress.setText(getString(R.string.progress_fmt, row.progress));
        }

        // Achievements are unlocked from the completed challenges saved in SQLite
        BudgetData data = BudgetData.get();
        int completed = data.getDb().countChallenges(data.getUserId(), ChallengeEngine.COMPLETED, -1);
        int weekly = data.getDb().countChallenges(data.getUserId(), ChallengeEngine.COMPLETED, 7);
        tvBadgeFirst.setText(completed >= 1 ? R.string.badge_first_unlocked : R.string.badge_first_locked);
        tvBadgeSaver.setText(completed >= 3 ? R.string.badge_saver_unlocked : R.string.badge_saver);
        tvBadgeStreak.setText(weekly >= 4 ? R.string.badge_streak_unlocked : R.string.badge_streak);
    }
}
