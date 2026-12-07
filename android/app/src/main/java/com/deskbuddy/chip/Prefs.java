package com.deskbuddy.chip;

import android.content.Context;
import android.content.SharedPreferences;

/** The few settings that live on the phone. Everything else comes from the laptop dashboard. */
final class Prefs {

    /** Where the bridge lives when there is no laptop link (standalone Chip). */
    static final String DEFAULT_LAPTOP = "http://127.0.0.1:8765";

    private static final String NAME = "chip";

    private final SharedPreferences sp;

    Prefs(Context context) {
        sp = context.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    /** The base URL the face page calls for laptop stats, typing and media. */
    String laptopUrl() {
        String value = sp.getString("laptop", DEFAULT_LAPTOP);
        if (value == null) return DEFAULT_LAPTOP;
        value = value.trim();
        return value.isEmpty() ? DEFAULT_LAPTOP : value;
    }

    void setLaptopUrl(String url) {
        sp.edit().putString("laptop", sanitize(url)).apply();
    }

    /**
     * What to store for a pasted address: a scheme if it was left off, no trailing slash (the page appends
     * "/stats"), or "" for a standalone Chip.
     */
    static String sanitize(String url) {
        if (url == null) return "";
        String value = url.trim();
        if (value.isEmpty()) return "";
        if (!value.startsWith("http://") && !value.startsWith("https://")) {
            value = "http://" + value;
        }
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        return value;
    }

    boolean askedBattery() {
        return sp.getBoolean("askedBattery", false);
    }

    void setAskedBattery() {
        sp.edit().putBoolean("askedBattery", true).apply();
    }

    boolean askedLocation() {
        return sp.getBoolean("askedLocation", false);
    }

    void setAskedLocation() {
        sp.edit().putBoolean("askedLocation", true).apply();
    }

    /** Up to three times a minute: enough to come back from a one-off crash, not enough to loop all night. */
    boolean mayRestartAfterCrash() {
        long now = System.currentTimeMillis();
        long start = sp.getLong("crashStart", 0);
        int count = sp.getInt("crashCount", 0);
        if (now - start > 60000) {
            start = now;
            count = 0;
        }
        count++;
        sp.edit().putLong("crashStart", start).putInt("crashCount", count).apply();
        return count <= 3;
    }
}
