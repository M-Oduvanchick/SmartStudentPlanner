package ru.pstu.smartplanner;

import android.content.Context;
import android.content.SharedPreferences;

final class Session {
    private final SharedPreferences preferences;

    Session(Context context) {
        preferences = context.getSharedPreferences("session", Context.MODE_PRIVATE);
    }

    String token() {
        return preferences.getString("access_token", null);
    }

    void save(String token) {
        preferences.edit().putString("access_token", token).apply();
    }

    String account() {
        return preferences.getString("account", null);
    }

    void saveAccount(String id) {
        preferences.edit().putString("account", id).apply();
    }

    boolean remindersEnabled() {
        return preferences.getBoolean("reminders_enabled", false);
    }

    void setRemindersEnabled(boolean enabled) {
        preferences.edit().putBoolean("reminders_enabled", enabled).apply();
    }

    void clear() {
        preferences.edit().clear().apply();
    }
}
