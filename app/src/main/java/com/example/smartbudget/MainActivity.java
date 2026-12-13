package com.example.smartbudget;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

/**
 * Home screen: signed-in user name, live balance summary, smart tip and quick actions.
 * Event handling style: the Activity implements View.OnClickListener.
 */
public class MainActivity extends BaseActivity implements View.OnClickListener {

    private TextView tvWelcome, tvTip, tvBalance, tvIncome, tvExpenses, tvRemaining;
    private final int[] staticTips = {R.string.tip_1, R.string.tip_2, R.string.tip_3};
    private final List<String> tips = new ArrayList<>();
    private int tipIndex = 0;

    // Android 13+: notifications need a runtime permission
    private final ActivityResultLauncher<String> notificationLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            new ActivityResultCallback<Boolean>() {
                @Override
                public void onActivityResult(Boolean granted) {
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvWelcome = findViewById(R.id.tvWelcome);
        tvTip = findViewById(R.id.tvTip);
        tvBalance = findViewById(R.id.tvBalance);
        tvIncome = findViewById(R.id.tvIncome);
        tvExpenses = findViewById(R.id.tvExpenses);
        tvRemaining = findViewById(R.id.tvRemaining);

        int[] ids = {R.id.btnNewTip, R.id.btnCreateBudget, R.id.btnDistribution,
                R.id.btnAddExpense, R.id.btnDashboard, R.id.btnChallenges,
                R.id.btnSettings, R.id.cardBalance};
        for (int id : ids) {
            findViewById(id).setOnClickListener(this);
        }

        // Firebase Authentication: show the signed-in user (name or email)
        String name = AuthHelper.displayName(this);
        if (name != null) {
            tvWelcome.setText(getString(R.string.welcome_user_fmt, name));
        }

        if (Build.VERSION.SDK_INT >= 33 && Prefs.notifications(this)
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }

        // Firestore: restore the data on a new device, and send what was saved offline
        SyncManager.restoreIfEmpty(this, new Runnable() {
            @Override
            public void run() {
                refreshSummary();
            }
        });
        SyncManager.syncPending(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshSummary();
        buildTips();
    }

    private void refreshSummary() {
        BudgetData data = BudgetData.get();
        tvBalance.setText(BudgetData.money(this, data.balance()));
        tvIncome.setText(BudgetData.money(this, data.getIncome()));
        tvExpenses.setText(BudgetData.money(this, data.totalSpent()));
        tvRemaining.setText(BudgetData.money(this, data.remainingBudget()));
    }

    // Smart tips (based on spending) first, then the general tips
    private void buildTips() {
        tips.clear();
        tips.addAll(Recommender.generate(this, BudgetData.get()));
        for (int t : staticTips) {
            tips.add(getString(t));
        }
        tipIndex = tipIndex % tips.size();
        tvTip.setText(tips.get(tipIndex));
    }

    @Override
    public void onClick(View v) {
        int id = v.getId();
        if (id == R.id.btnNewTip) {
            tipIndex = (tipIndex + 1) % tips.size();
            tvTip.setText(tips.get(tipIndex));
        } else if (id == R.id.cardBalance) {
            open(DashboardActivity.class);
        } else if (id == R.id.btnCreateBudget) {
            open(BudgetCreationActivity.class);
        } else if (id == R.id.btnDistribution) {
            open(SalaryDistributionActivity.class);
        } else if (id == R.id.btnAddExpense) {
            open(ExpenseActivity.class);
        } else if (id == R.id.btnDashboard) {
            open(DashboardActivity.class);
        } else if (id == R.id.btnChallenges) {
            open(ChallengesActivity.class);
        } else if (id == R.id.btnSettings) {
            open(SettingsActivity.class);
        }
    }

    // Explicit Intent: open another screen
    private void open(Class<?> target) {
        startActivity(new Intent(this, target));
    }
}
