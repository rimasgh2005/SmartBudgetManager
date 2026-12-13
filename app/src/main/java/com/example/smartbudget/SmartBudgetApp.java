package com.example.smartbudget;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * Application class: runs once when the app process starts.
 * It restores the Dark Mode choice that the user selected from the App Bar menu.
 */
public class SmartBudgetApp extends Application {

    private static final String PREFS = "settings";
    private static final String KEY_DARK = "dark_mode";

    @Override
    public void onCreate() {
        super.onCreate();
        apply(isDark(this));
    }

    public static boolean isDark(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, MODE_PRIVATE);
        return prefs.getBoolean(KEY_DARK, false);
    }

    public static void setDark(Context context, boolean dark) {
        context.getSharedPreferences(PREFS, MODE_PRIVATE)
                .edit().putBoolean(KEY_DARK, dark).apply();
        apply(dark);   // recreates the visible screens with the new theme
    }

    private static void apply(boolean dark) {
        AppCompatDelegate.setDefaultNightMode(dark
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO);
    }
}
