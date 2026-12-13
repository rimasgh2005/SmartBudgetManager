package com.example.smartbudget;

import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Screen 5: dashboard with budget progress, recent expenses, savings, smart tips,
 * exchange rates (web service) and alerts.
 * Stage 3: tap an expense to edit it, hold it to delete it (SQLite update / delete).
 */
public class DashboardActivity extends BaseActivity {

    private ProgressBar pbFood, pbTransport, pbEntertainment, pbSavings;
    private TextView tvPctFood, tvPctTransport, tvPctEntertainment, tvPctSavings;
    private TextView tvRecommendations, tvRatesStatus, tvRates;
    private TextView[] recent;
    private TextView[] alertViews;
    private View llAlerts, tvNoAlerts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);
        enableBack();

        pbFood = findViewById(R.id.pbFood);
        pbTransport = findViewById(R.id.pbTransport);
        pbEntertainment = findViewById(R.id.pbEntertainment);
        pbSavings = findViewById(R.id.pbSavings);
        tvPctFood = findViewById(R.id.tvPctFood);
        tvPctTransport = findViewById(R.id.tvPctTransport);
        tvPctEntertainment = findViewById(R.id.tvPctEntertainment);
        tvPctSavings = findViewById(R.id.tvPctSavings);
        tvRecommendations = findViewById(R.id.tvRecommendations);
        tvRatesStatus = findViewById(R.id.tvRatesStatus);
        tvRates = findViewById(R.id.tvRates);

        recent = new TextView[]{findViewById(R.id.tvRecent1), findViewById(R.id.tvRecent2),
                findViewById(R.id.tvRecent3), findViewById(R.id.tvRecent4)};
        alertViews = new TextView[]{findViewById(R.id.tvAlert1), findViewById(R.id.tvAlert2),
                findViewById(R.id.tvAlert3)};
        llAlerts = findViewById(R.id.llAlerts);
        tvNoAlerts = findViewById(R.id.tvNoAlerts);

        findViewById(R.id.btnClearAlerts).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                BudgetData.get().clearAlerts();
                refresh();
                toast(R.string.toast_alerts_read);
            }
        });

        findViewById(R.id.btnRefreshRates).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadRates();
            }
        });

        findViewById(R.id.btnBackHome).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        loadRates();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ChallengeEngine.refresh(this);   // a finished challenge adds an alert
        refresh();
    }

    private void refresh() {
        BudgetData data = BudgetData.get();

        showBar(pbFood, tvPctFood, data.usedPercent(1));
        showBar(pbTransport, tvPctTransport, data.usedPercent(2));
        showBar(pbEntertainment, tvPctEntertainment, data.usedPercent(5));

        // Savings progress = amount saved / planned savings
        int savedPercent = data.usedPercent(4);
        pbSavings.setProgress(Math.min(100, savedPercent));
        tvPctSavings.setText(getString(R.string.pct_fmt, savedPercent));

        // Recent expenses (newest first, maximum 4)
        List<BudgetData.ExpenseItem> expenses = data.getExpenses();
        for (int i = 0; i < recent.length; i++) {
            final TextView view = recent[i];
            if (i < expenses.size()) {
                final BudgetData.ExpenseItem e = expenses.get(i);
                String amount = BudgetData.money(this, e.amount);
                view.setText(e.location != null
                        ? getString(R.string.recent_item_loc_fmt, e.title, amount)
                        : getString(R.string.recent_item_fmt, e.title, amount));
                view.setVisibility(View.VISIBLE);
                view.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        editExpense(e);
                    }
                });
                view.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        confirmDelete(e);
                        return true;
                    }
                });
            } else {
                view.setOnClickListener(null);
                view.setOnLongClickListener(null);
                view.setClickable(false);
                view.setLongClickable(false);
                if (i == 0) {
                    view.setText(R.string.no_expenses);
                    view.setVisibility(View.VISIBLE);
                } else {
                    view.setVisibility(View.GONE);
                }
            }
        }

        // Smart tips
        StringBuilder sb = new StringBuilder();
        for (String tip : Recommender.generate(this, data)) {
            sb.append("• ").append(tip).append("\n");
        }
        tvRecommendations.setText(sb.toString().trim());

        // Alerts (newest first, maximum 3). Visibility hides/shows the cards.
        List<BudgetData.AlertItem> alerts = data.getAlerts();
        for (int i = 0; i < alertViews.length; i++) {
            if (i < alerts.size()) {
                BudgetData.AlertItem a = alerts.get(i);
                alertViews[i].setText(a.message);
                if (a.type == BudgetData.TYPE_EXCEEDED) {
                    alertViews[i].setBackgroundColor(Color.parseColor("#FEF2F2"));
                    alertViews[i].setTextColor(Color.parseColor("#B91C1C"));
                } else if (a.type == BudgetData.TYPE_SUCCESS) {
                    alertViews[i].setBackgroundColor(Color.parseColor("#ECFDF5"));
                    alertViews[i].setTextColor(Color.parseColor("#065F46"));
                } else {
                    alertViews[i].setBackgroundColor(Color.parseColor("#FFF7ED"));
                    alertViews[i].setTextColor(Color.parseColor("#92400E"));
                }
                alertViews[i].setVisibility(View.VISIBLE);
            } else {
                alertViews[i].setVisibility(View.GONE);
            }
        }
        boolean hasAlerts = !alerts.isEmpty();
        llAlerts.setVisibility(hasAlerts ? View.VISIBLE : View.GONE);
        tvNoAlerts.setVisibility(hasAlerts ? View.GONE : View.VISIBLE);
    }

    // Green < 80%, orange 80-99%, red >= 100%
    private void showBar(ProgressBar bar, TextView label, int percent) {
        int color = Color.parseColor(percent >= 100 ? "#DC2626"
                : percent >= 80 ? "#D97706" : "#059669");
        bar.setProgress(Math.min(100, percent));
        bar.setProgressTintList(ColorStateList.valueOf(color));
        label.setText(getString(R.string.pct_fmt, percent));
        label.setTextColor(color);
    }

    // ---------- Edit / delete an expense (SQLite update and delete) ----------

    private void editExpense(final BudgetData.ExpenseItem e) {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setText(e.amount == Math.floor(e.amount)
                ? String.valueOf((long) e.amount) : String.valueOf(e.amount));
        input.setSelection(input.getText().length());

        new AlertDialog.Builder(this)
                .setTitle(R.string.dlg_edit_title)
                .setView(input)
                .setPositiveButton(R.string.btn_save, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        try {
                            double value = Double.parseDouble(input.getText().toString().trim());
                            if (value > 0) {
                                BudgetData.get().updateExpenseAmount(e.id, value);
                                toast(R.string.toast_expense_updated);
                                refresh();
                                return;
                            }
                        } catch (NumberFormatException ignored) {
                            // falls through to the error message
                        }
                        toast(R.string.err_amount);
                    }
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void confirmDelete(final BudgetData.ExpenseItem e) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.dlg_delete_title)
                .setMessage(getString(R.string.dlg_delete_msg, e.title))
                .setPositiveButton(R.string.btn_delete, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        BudgetData.get().deleteExpense(e.id);
                        toast(R.string.toast_expense_deleted);
                        refresh();
                    }
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    // ---------- Web service: exchange rates ----------

    private void loadRates() {
        tvRatesStatus.setText(R.string.rates_loading);
        tvRates.setText("");
        RatesService.fetch(this, new RatesService.Callback() {
            @Override
            public void onResult(Map<String, Double> rates, int status, String updated) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                showRates(rates, status, updated);
            }
        });
    }

    private void showRates(Map<String, Double> rates, int status, String updated) {
        if (status == RatesService.NONE) {
            tvRatesStatus.setText(R.string.rates_none);
            tvRates.setText("");
            return;
        }
        tvRatesStatus.setText(status == RatesService.LIVE
                ? getString(R.string.rates_live)
                : getString(R.string.rates_cached, updated));

        double balance = BudgetData.get().balance();
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Double> entry : rates.entrySet()) {
            sb.append(entry.getKey()).append(": ")
                    .append(String.format(Locale.US, "%,.2f", balance * entry.getValue()))
                    .append("\n");
        }
        tvRates.setText(sb.toString().trim());
    }
}
