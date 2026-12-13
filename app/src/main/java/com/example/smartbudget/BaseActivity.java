package com.example.smartbudget;

import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.graphics.Typeface;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.List;

/**
 * Parent class of all main screens (Inheritance).
 * Stage 1: Up arrow + Toast helpers.
 * Stage 2: it also gives every screen
 *   - the App Bar menu (Settings, Reports, Notifications, Dark mode, About, Sign out)
 *   - the Bottom Navigation bar (Home, Budget, Expense, Dashboard, Challenges)
 */
public abstract class BaseActivity extends AppCompatActivity {

    private SensorManager sensorManager;
    private SensorEventListener sensorListener;
    private long lastShake = 0;
    private static long lastLightChange = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        BudgetData.load(this);   // Stage 3: loads the data of the current user from SQLite
    }

    @Override
    protected void onResume() {
        super.onResume();
        registerSensors();
    }

    @Override
    protected void onPause() {
        super.onPause();
        unregisterSensors();
    }

    // ---------- Sensors (Stage 3) ----------
    // Accelerometer: shake the phone to open "Add Expense" (Settings > Shake phone).
    // Light sensor: automatic dark mode (Settings > Auto dark mode).

    private void registerSensors() {
        boolean shake = Prefs.getBool(this, Prefs.SHAKE, false);
        boolean autoDark = Prefs.getBool(this, Prefs.AUTO_DARK, false);
        if (!shake && !autoDark) {
            return;
        }
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensorManager == null) {
            return;
        }
        sensorListener = new SensorEventListener() {
            @Override
            public void onSensorChanged(SensorEvent event) {
                if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
                    handleShake(event.values);
                } else if (event.sensor.getType() == Sensor.TYPE_LIGHT) {
                    handleLight(event.values[0]);
                }
            }

            @Override
            public void onAccuracyChanged(Sensor sensor, int accuracy) {
            }
        };
        if (shake) {
            Sensor acc = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (acc != null) {
                sensorManager.registerListener(sensorListener, acc, SensorManager.SENSOR_DELAY_UI);
            }
        }
        if (autoDark) {
            Sensor light = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT);
            if (light != null) {
                sensorManager.registerListener(sensorListener, light, SensorManager.SENSOR_DELAY_NORMAL);
            }
        }
    }

    private void unregisterSensors() {
        if (sensorManager != null && sensorListener != null) {
            sensorManager.unregisterListener(sensorListener);
        }
        sensorListener = null;
    }

    private void handleShake(float[] v) {
        float gx = v[0] / SensorManager.GRAVITY_EARTH;
        float gy = v[1] / SensorManager.GRAVITY_EARTH;
        float gz = v[2] / SensorManager.GRAVITY_EARTH;
        double gForce = Math.sqrt(gx * gx + gy * gy + gz * gz);
        if (gForce < 2.7) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastShake < 1500) {
            return;
        }
        lastShake = now;
        if (!(this instanceof ExpenseActivity)) {
            toast(R.string.toast_shake_expense);
            startActivity(new Intent(this, ExpenseActivity.class));
        }
    }

    private void handleLight(float lux) {
        long now = System.currentTimeMillis();
        if (now - lastLightChange < 5000) {
            return;
        }
        boolean dark = SmartBudgetApp.isDark(this);
        if (lux < 10 && !dark) {
            lastLightChange = now;
            SmartBudgetApp.setDark(this, true);
        } else if (lux > 40 && dark) {
            lastLightChange = now;
            SmartBudgetApp.setDark(this, false);
        }
    }

    // ---------- Layout: screen content + bottom navigation ----------

    @Override
    public void setContentView(int layoutResId) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);

        View content = getLayoutInflater().inflate(layoutResId, root, false);
        content.setFitsSystemWindows(false);   // the root handles the system bars
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        getLayoutInflater().inflate(R.layout.nav_bottom, root, true);

        super.setContentView(root);
        setupBottomNav();
    }

    private void setupBottomNav() {
        bindNav(R.id.navHome, R.id.navLabelHome, MainActivity.class);
        bindNav(R.id.navBudget, R.id.navLabelBudget, BudgetCreationActivity.class);
        bindNav(R.id.navExpense, R.id.navLabelExpense, ExpenseActivity.class);
        bindNav(R.id.navDashboard, R.id.navLabelDashboard, DashboardActivity.class);
        bindNav(R.id.navChallenges, R.id.navLabelChallenges, ChallengesActivity.class);
    }

    private void bindNav(int itemId, int labelId, final Class<?> target) {
        findViewById(itemId).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openTab(target);
            }
        });

        // The distribution screen belongs to the "Budget" tab
        Class<?> current = getClass() == SalaryDistributionActivity.class
                ? BudgetCreationActivity.class : getClass();
        boolean selected = current == target;

        TextView label = findViewById(labelId);
        label.setTextColor(getColor(selected ? R.color.text_green : R.color.text_muted));
        label.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
    }

    private void openTab(Class<?> target) {
        if (getClass() == target) {
            return;
        }
        Intent intent = new Intent(this, target);
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        if (target == MainActivity.class) {
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        }
        startActivity(intent);
        if (!(this instanceof MainActivity)) {
            finish();
        }
    }

    // ---------- App Bar menu ----------

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem dark = menu.findItem(R.id.action_dark_mode);
        if (dark != null) {
            dark.setChecked(SmartBudgetApp.isDark(this));
        }
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_settings) {
            if (!(this instanceof SettingsActivity)) {
                startActivity(new Intent(this, SettingsActivity.class));
            }
            return true;
        } else if (id == R.id.action_reports) {
            showInfoDialog(R.string.report_title, BudgetData.get().buildReport(this));
            return true;
        } else if (id == R.id.action_notifications) {
            showNotifications();
            return true;
        } else if (id == R.id.action_dark_mode) {
            SmartBudgetApp.setDark(this, !SmartBudgetApp.isDark(this));
            return true;
        } else if (id == R.id.action_about) {
            showInfoDialog(R.string.about_title, getString(R.string.about_message));
            return true;
        } else if (id == R.id.action_signout) {
            signOut();
            return true;
        }
        return super.onOptionsItemSelected(item);   // handles the Up arrow
    }

    private void showNotifications() {
        List<BudgetData.AlertItem> alerts = BudgetData.get().getAlerts();
        String message;
        if (alerts.isEmpty()) {
            message = getString(R.string.notif_empty);
        } else {
            StringBuilder sb = new StringBuilder();
            for (BudgetData.AlertItem alert : alerts) {
                sb.append("• ").append(alert.message).append("\n\n");
            }
            message = sb.toString().trim();
        }
        showInfoDialog(R.string.notif_title, message);
    }

    private void signOut() {
        AuthHelper.signOut(this);
        BudgetData.get().reset();
        toast(R.string.toast_signed_out);
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    // ---------- Helpers ----------

    protected void showInfoDialog(int titleRes, String message) {
        new AlertDialog.Builder(this)
                .setTitle(titleRes)
                .setMessage(message)
                .setPositiveButton(R.string.btn_ok, null)
                .show();
    }

    protected void enableBack() {
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    protected void toast(int resId) {
        Toast.makeText(this, resId, Toast.LENGTH_SHORT).show();
    }

    protected void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
