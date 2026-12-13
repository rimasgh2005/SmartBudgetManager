package com.example.smartbudget;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

/**
 * Screen 3: distribute the monthly salary among categories using percentages.
 * Stage 1: simple calculation to show the result in a TextView.
 */
public class SalaryDistributionActivity extends BaseActivity {

    private EditText etDistSalary;
    private EditText[] percentFields;
    private int[] categoryNames;
    private TextView tvDistTotal, tvDistResult;

    // Example from the project description: 40 / 20 / 15 / 10 / 10 / 5
    private final int[] defaultPercents = {40, 20, 15, 10, 10, 5};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_salary_distribution);
        enableBack();

        etDistSalary = findViewById(R.id.etDistSalary);

        // Use the income entered in the "Create Budget" screen (if any)
        double income = BudgetData.get().getIncome();
        if (income > 0) {
            etDistSalary.setText(income == Math.floor(income)
                    ? String.valueOf((long) income) : String.valueOf(income));
        }
        tvDistTotal = findViewById(R.id.tvDistTotal);
        tvDistResult = findViewById(R.id.tvDistResult);

        percentFields = new EditText[]{
                findViewById(R.id.etEssentials), findViewById(R.id.etFood),
                findViewById(R.id.etTransport), findViewById(R.id.etBills),
                findViewById(R.id.etSavings), findViewById(R.id.etEntertainment)};

        categoryNames = new int[]{R.string.cat_essentials, R.string.cat_food,
                R.string.cat_transport, R.string.cat_bills,
                R.string.cat_savings, R.string.cat_entertainment};

        findViewById(R.id.btnAuto).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                for (int i = 0; i < percentFields.length; i++) {
                    percentFields[i].setText(String.valueOf(defaultPercents[i]));
                }
                toast(R.string.toast_auto_applied);
                calculate();
            }
        });

        findViewById(R.id.btnCalculate).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                calculate();
            }
        });
    }

    private void calculate() {
        String salaryText = etDistSalary.getText().toString().trim();
        if (salaryText.isEmpty()) {
            etDistSalary.setError(getString(R.string.err_required));
            return;
        }
        double salary;
        try {
            salary = Double.parseDouble(salaryText);
        } catch (NumberFormatException e) {
            etDistSalary.setError(getString(R.string.err_amount));
            return;
        }

        int[] percents = new int[percentFields.length];
        int total = 0;
        for (int i = 0; i < percentFields.length; i++) {
            String p = percentFields[i].getText().toString().trim();
            percents[i] = p.isEmpty() ? 0 : Integer.parseInt(p);
            total += percents[i];
        }

        // The total distribution must not exceed 100% of the income
        if (total > 100) {
            tvDistTotal.setTextColor(Color.parseColor("#C0392B"));
            tvDistTotal.setText(R.string.err_over_100);
            tvDistResult.setText("");
            toast(R.string.err_over_100);
            return;
        }

        tvDistTotal.setTextColor(Color.parseColor("#26302B"));
        tvDistTotal.setText(getString(R.string.dist_total_fmt, total, 100 - total));

        StringBuilder result = new StringBuilder();
        for (int i = 0; i < percents.length; i++) {
            double amount = salary * percents[i] / 100.0;
            result.append(getString(R.string.dist_line_fmt,
                    getString(categoryNames[i]), amount, percents[i])).append("\n");
        }
        tvDistResult.setText(result.toString().trim());

        // Stage 2: save the planned amount of every category (used by the expense screen)
        BudgetData.get().setDistribution(salary, percents);
        BudgetData.get().setIncomeIfEmpty(salary);
        toast(R.string.toast_distribution_ok);
    }
}
