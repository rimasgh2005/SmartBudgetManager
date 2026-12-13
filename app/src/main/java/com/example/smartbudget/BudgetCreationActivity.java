package com.example.smartbudget;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;

/**
 * Screen 2: create a monthly budget (month, income, categories).
 * Stage 1: only basic validation and events, no database yet.
 */
public class BudgetCreationActivity extends BaseActivity {

    private Spinner spMonth;
    private EditText etYear, etSalary, etExtraIncome, etCustom;
    private RadioButton rbFamily;
    private TextView tvCustomList, tvBudgetSummary;
    private View btnNextDistribution;
    private final ArrayList<String> customCategories = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_budget_creation);
        enableBack();

        spMonth = findViewById(R.id.spMonth);
        etYear = findViewById(R.id.etYear);
        etSalary = findViewById(R.id.etSalary);
        etExtraIncome = findViewById(R.id.etExtraIncome);
        etCustom = findViewById(R.id.etCustom);
        rbFamily = findViewById(R.id.rbFamily);
        tvCustomList = findViewById(R.id.tvCustomList);
        tvBudgetSummary = findViewById(R.id.tvBudgetSummary);
        btnNextDistribution = findViewById(R.id.btnNextDistribution);

        // Event style: anonymous listener
        findViewById(R.id.btnSaveBudget).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveBudget();
            }
        });

        btnNextDistribution.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(BudgetCreationActivity.this,
                        SalaryDistributionActivity.class));
            }
        });
    }

    // Event style: android:onClick="addCustomCategory" in the XML layout
    public void addCustomCategory(View view) {
        String name = etCustom.getText().toString().trim();
        if (name.isEmpty()) {
            etCustom.setError(getString(R.string.err_required));
            return;
        }
        customCategories.add(name);
        etCustom.setText("");
        tvCustomList.setText(getString(R.string.custom_list_fmt,
                TextUtils.join(", ", customCategories)));
    }

    private void saveBudget() {
        String yearText = etYear.getText().toString().trim();
        String salaryText = etSalary.getText().toString().trim();

        if (yearText.isEmpty()) {
            etYear.setError(getString(R.string.err_required));
            return;
        }
        if (salaryText.isEmpty()) {
            etSalary.setError(getString(R.string.err_required));
            return;
        }

        double salary, extra = 0;
        try {
            salary = Double.parseDouble(salaryText);
            String extraText = etExtraIncome.getText().toString().trim();
            if (!extraText.isEmpty()) {
                extra = Double.parseDouble(extraText);
            }
        } catch (NumberFormatException e) {
            etSalary.setError(getString(R.string.err_amount));
            return;
        }
        if (salary <= 0) {
            etSalary.setError(getString(R.string.err_amount));
            return;
        }

        String month = spMonth.getSelectedItem().toString();
        String type = getString(rbFamily.isChecked() ? R.string.rb_family : R.string.rb_personal);

        // Stage 2: keep the budget so the other screens can use it
        BudgetData.get().setBudget(month + " " + yearText + " (" + type + ")", salary, extra);

        tvBudgetSummary.setText(getString(R.string.budget_summary_fmt,
                month, yearText, type, salary + extra));
        tvBudgetSummary.setVisibility(View.VISIBLE);
        btnNextDistribution.setVisibility(View.VISIBLE);
        toast(R.string.toast_budget_saved);
    }
}
