package com.example.smartbudget;

import android.Manifest;
import android.app.DatePickerDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.CheckBox;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import java.util.Calendar;

/**
 * Screen 4: record a daily expense.
 * Stage 2: remaining budget + warning when the category budget is exceeded.
 * Stage 3: the expense is saved in SQLite (and Firestore), the GPS location can be attached,
 * alerts are also shown in the notification bar, and the active challenge is re-checked.
 */
public class ExpenseActivity extends BaseActivity {

    private static class Pending {
        String title, category, payment;
        double amount;
        int bucket;
    }

    private EditText etAmount, etDescription;
    private Spinner spCategory;
    private RadioGroup rgPayment;
    private TextView tvDate, tvCategoryRemaining;
    private CheckBox chkLocation;
    private View btnSave;
    private String selectedDate = null;
    private Pending pending = null;
    private final BudgetData data = BudgetData.get();

    // GPS permission (runtime permission)
    private final ActivityResultLauncher<String> locationLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            new ActivityResultCallback<Boolean>() {
                @Override
                public void onActivityResult(Boolean granted) {
                    if (pending == null) {
                        return;
                    }
                    if (granted) {
                        fetchLocationThenSave();
                    } else {
                        toast(R.string.toast_location_denied);
                        saveWithLocation(null);
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_expense);
        enableBack();

        etAmount = findViewById(R.id.etAmount);
        etDescription = findViewById(R.id.etDescription);
        spCategory = findViewById(R.id.spCategory);
        rgPayment = findViewById(R.id.rgPayment);
        tvDate = findViewById(R.id.tvDate);
        tvCategoryRemaining = findViewById(R.id.tvCategoryRemaining);
        chkLocation = findViewById(R.id.chkLocation);
        btnSave = findViewById(R.id.btnSaveExpense);

        chkLocation.setChecked(Prefs.getBool(this, Prefs.LOCATION, false));

        spCategory.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updateRemainingInfo();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        findViewById(R.id.btnPickDate).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickDate();
            }
        });

        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveExpense();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateRemainingInfo();
    }

    // Event style: android:onClick="cancelExpense" in the XML layout
    public void cancelExpense(View view) {
        finish();
    }

    private int currentBucket() {
        return BudgetData.bucketOf(spCategory.getSelectedItemPosition());
    }

    private void updateRemainingInfo() {
        if (!data.isDistributed()) {
            tvCategoryRemaining.setText(R.string.no_distribution_hint);
            tvCategoryRemaining.setTextColor(getColor(R.color.text_muted));
            return;
        }
        int bucket = currentBucket();
        double remaining = data.remainingIn(bucket);
        tvCategoryRemaining.setText(getString(R.string.remaining_cat_fmt,
                getString(BudgetData.BUCKET_NAMES[bucket]),
                BudgetData.money(this, remaining),
                BudgetData.money(this, data.getPlanned(bucket))));
        tvCategoryRemaining.setTextColor(getColor(remaining < 0
                ? R.color.danger : R.color.text_green));
    }

    private void pickDate() {
        Calendar c = Calendar.getInstance();
        DatePickerDialog dialog = new DatePickerDialog(this,
                new DatePickerDialog.OnDateSetListener() {
                    @Override
                    public void onDateSet(DatePicker picker, int year, int month, int day) {
                        selectedDate = day + "/" + (month + 1) + "/" + year;
                        tvDate.setText(selectedDate);
                    }
                }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        dialog.show();
    }

    private String selectedPayment() {
        int id = rgPayment.getCheckedRadioButtonId();
        if (id == R.id.rbCard) {
            return getString(R.string.pay_card);
        } else if (id == R.id.rbTransfer) {
            return getString(R.string.pay_transfer);
        }
        return getString(R.string.pay_cash);
    }

    private void saveExpense() {
        String amountText = etAmount.getText().toString().trim();
        if (amountText.isEmpty()) {
            etAmount.setError(getString(R.string.err_required));
            return;
        }
        final double amount;
        try {
            amount = Double.parseDouble(amountText);
        } catch (NumberFormatException e) {
            etAmount.setError(getString(R.string.err_amount));
            return;
        }
        if (amount <= 0) {
            etAmount.setError(getString(R.string.err_amount));
            return;
        }
        if (selectedDate == null) {
            toast(R.string.toast_pick_date);
            return;
        }
        if (!data.isDistributed()) {
            toast(R.string.toast_no_distribution);
            return;
        }

        final int bucket = currentBucket();
        final String category = spCategory.getSelectedItem().toString();
        String description = etDescription.getText().toString().trim();
        final String title = description.isEmpty() ? category : description;

        // Warning: the expense is bigger than what is left in this category
        double remaining = data.remainingIn(bucket);
        if (amount > remaining) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.dlg_exceed_title)
                    .setMessage(getString(R.string.dlg_exceed_msg,
                            BudgetData.money(this, amount),
                            BudgetData.money(this, Math.max(0, remaining)),
                            getString(BudgetData.BUCKET_NAMES[bucket])))
                    .setPositiveButton(R.string.btn_save_anyway, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            beginSave(title, category, amount, bucket);
                        }
                    })
                    .setNegativeButton(R.string.btn_cancel, null)
                    .show();
        } else {
            beginSave(title, category, amount, bucket);
        }
    }

    // Step 1: remember the expense, get the GPS location if the user wants it
    private void beginSave(String title, String category, double amount, int bucket) {
        pending = new Pending();
        pending.title = title;
        pending.category = category;
        pending.amount = amount;
        pending.bucket = bucket;
        pending.payment = selectedPayment();

        if (!chkLocation.isChecked()) {
            saveWithLocation(null);
        } else if (LocationHelper.hasPermission(this)) {
            fetchLocationThenSave();
        } else {
            btnSave.setEnabled(false);
            locationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
        }
    }

    private void fetchLocationThenSave() {
        btnSave.setEnabled(false);
        toast(R.string.toast_getting_location);
        LocationHelper.fetch(this, new LocationHelper.Callback() {
            @Override
            public void onResult(String locationText) {
                if (isFinishing() || isDestroyed()) {
                    pending = null;
                    return;
                }
                if (locationText == null) {
                    toast(R.string.toast_location_unavailable);
                }
                saveWithLocation(locationText);
            }
        });
    }

    // Step 2: save in SQLite, create alerts, update the challenge
    private void saveWithLocation(String location) {
        btnSave.setEnabled(true);
        if (pending == null) {
            return;
        }
        Pending p = pending;
        pending = null;

        data.addExpense(p.title, p.category, selectedDate, p.amount, p.bucket, p.payment, location);

        String bucketName = getString(BudgetData.BUCKET_NAMES[p.bucket]);
        String message = getString(R.string.toast_expense_saved2,
                BudgetData.money(this, data.remainingBudget()));
        boolean alertsOn = Prefs.budgetAlerts(this);

        double left = data.remainingIn(p.bucket);
        int used = data.usedPercent(p.bucket);
        if (left < 0) {
            message = getString(R.string.alert_exceeded_fmt, bucketName,
                    BudgetData.money(this, -left));
            raiseAlert(BudgetData.TYPE_EXCEEDED, message, p.bucket, alertsOn);
        } else if (used >= 80) {
            message = getString(R.string.alert_near_fmt, bucketName, used);
            raiseAlert(BudgetData.TYPE_WARNING, message, p.bucket, alertsOn);
        }

        // Alert when the total monthly budget is exceeded (only once)
        if (data.remainingBudget() < 0 && !data.isTotalAlerted()) {
            data.setTotalAlerted(true);
            message = getString(R.string.alert_total_exceeded);
            raiseAlert(BudgetData.TYPE_EXCEEDED, message, -1, alertsOn);
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();

        // The active challenge may be completed (savings) or failed (food / entertainment)
        ChallengeEngine.refresh(this);

        // Reset the form for the next expense
        etAmount.setText("");
        etDescription.setText("");
        chkLocation.setChecked(Prefs.getBool(this, Prefs.LOCATION, false));
        selectedDate = null;
        tvDate.setText(R.string.date_none);
        updateRemainingInfo();
    }

    private void raiseAlert(int type, String message, int bucket, boolean alertsOn) {
        if (!alertsOn) {
            return;   // the user turned off budget alerts in Settings
        }
        data.addAlert(type, message, bucket);
        NotificationHelper.show(this, getString(R.string.app_name), message);
    }
}
