package com.example.smartbudget;

import android.Manifest;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.Spinner;

import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseUser;

/**
 * Screen 7: settings. Stage 3: every switch is saved (SharedPreferences) and really changes the
 * behaviour of the app: notifications, budget alerts, shake sensor, location and auto dark mode.
 */
public class SettingsActivity extends BaseActivity {

    private static final String[] CURRENCY_CODES = {"SAR", "USD", "EUR"};

    private EditText etName, etEmail;
    private Spinner spCurrency;

    private final int[] switchIds = {R.id.swNotifications, R.id.swBudgetAlerts,
            R.id.swSavingReminders, R.id.swShake, R.id.swLocation, R.id.swDark};
    private final String[] switchKeys = {Prefs.NOTIFICATIONS, Prefs.BUDGET_ALERTS,
            Prefs.SAVING_REMINDERS, Prefs.SHAKE, Prefs.LOCATION, Prefs.AUTO_DARK};
    private final boolean[] switchDefaults = {true, true, false, false, false, false};

    private final ActivityResultLauncher<String> notificationLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            new ActivityResultCallback<Boolean>() {
                @Override
                public void onActivityResult(Boolean granted) {
                    if (!granted) {
                        toast(R.string.toast_notif_denied);
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        enableBack();

        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        spCurrency = findViewById(R.id.spCurrency);

        // Profile: saved values, or the Firebase account
        FirebaseUser user = AuthHelper.currentUser(this);
        String name = Prefs.getString(this, Prefs.NAME, "");
        String email = Prefs.getString(this, Prefs.EMAIL, "");
        if (name.isEmpty() && user != null && user.getDisplayName() != null) {
            name = user.getDisplayName();
        }
        if (email.isEmpty() && user != null && user.getEmail() != null) {
            email = user.getEmail();
        }
        etName.setText(name);
        etEmail.setText(email);
        spCurrency.setSelection(Prefs.getInt(this, Prefs.CURRENCY, 0));

        // Switches: set the saved state first, then attach the listener
        CompoundButton.OnCheckedChangeListener listener =
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton button, boolean isChecked) {
                        onSwitchChanged(button, isChecked);
                    }
                };
        for (int i = 0; i < switchIds.length; i++) {
            SwitchCompat sw = findViewById(switchIds[i]);
            sw.setChecked(Prefs.getBool(this, switchKeys[i], switchDefaults[i]));
            sw.setOnCheckedChangeListener(listener);
        }

        findViewById(R.id.btnSaveSettings).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveProfile();
            }
        });
    }

    private void onSwitchChanged(CompoundButton button, boolean isChecked) {
        for (int i = 0; i < switchIds.length; i++) {
            if (switchIds[i] != button.getId()) {
                continue;
            }
            String key = switchKeys[i];

            // Check that the device really has the sensor before enabling the feature
            if (isChecked && key.equals(Prefs.SHAKE) && !hasSensor(Sensor.TYPE_ACCELEROMETER)) {
                toast(R.string.toast_shake_unsupported);
                button.setChecked(false);
                return;
            }
            if (isChecked && key.equals(Prefs.AUTO_DARK) && !hasSensor(Sensor.TYPE_LIGHT)) {
                toast(R.string.toast_light_unsupported);
                button.setChecked(false);
                return;
            }

            Prefs.setBool(this, key, isChecked);
            toast(getString(isChecked ? R.string.toast_switch_on : R.string.toast_switch_off,
                    button.getText()));

            // Android 13+: ask for the notification permission when notifications are enabled
            if (isChecked && key.equals(Prefs.NOTIFICATIONS) && Build.VERSION.SDK_INT >= 33
                    && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
            return;
        }
    }

    private boolean hasSensor(int type) {
        SensorManager sm = (SensorManager) getSystemService(SENSOR_SERVICE);
        return sm != null && sm.getDefaultSensor(type) != null;
    }

    private void saveProfile() {
        String name = etName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        if (name.isEmpty()) {
            etName.setError(getString(R.string.err_required));
            return;
        }
        if (!email.isEmpty() && !email.contains("@")) {
            etEmail.setError(getString(R.string.err_email));
            return;
        }
        int currency = spCurrency.getSelectedItemPosition();
        Prefs.setString(this, Prefs.NAME, name);
        Prefs.setString(this, Prefs.EMAIL, email);
        Prefs.setInt(this, Prefs.CURRENCY, currency);

        // Users table in SQLite
        BudgetData data = BudgetData.get();
        data.getDb().upsertUser(data.getUserId(), name, email, CURRENCY_CODES[currency],
                data.getSalary());
        toast(R.string.toast_settings_saved);
    }
}
