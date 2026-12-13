package com.example.smartbudget;

import android.content.Context;
import android.content.SharedPreferences;

/** Small helper for the values saved from the Settings screen (SharedPreferences). */
public class Prefs {

    public static final String NOTIFICATIONS = "pref_notifications";
    public static final String BUDGET_ALERTS = "pref_budget_alerts";
    public static final String SAVING_REMINDERS = "pref_saving_reminders";
    public static final String SHAKE = "pref_shake";
    public static final String LOCATION = "pref_location";
    public static final String AUTO_DARK = "pref_auto_dark";
    public static final String NAME = "pref_name";
    public static final String EMAIL = "pref_email";
    public static final String CURRENCY = "pref_currency";

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    public static boolean getBool(Context c, String key, boolean def) {
        return prefs(c).getBoolean(key, def);
    }

    public static void setBool(Context c, String key, boolean value) {
        prefs(c).edit().putBoolean(key, value).apply();
    }

    public static String getString(Context c, String key, String def) {
        return prefs(c).getString(key, def);
    }

    public static void setString(Context c, String key, String value) {
        prefs(c).edit().putString(key, value).apply();
    }

    public static int getInt(Context c, String key, int def) {
        return prefs(c).getInt(key, def);
    }

    public static void setInt(Context c, String key, int value) {
        prefs(c).edit().putInt(key, value).apply();
    }

    // Defaults: notifications and budget alerts are ON, everything else is OFF
    public static boolean notifications(Context c) {
        return getBool(c, NOTIFICATIONS, true);
    }

    public static boolean budgetAlerts(Context c) {
        return getBool(c, BUDGET_ALERTS, true);
    }
}
