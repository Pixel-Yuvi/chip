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

    /** The weather place set on the phone, or null while the face page's config.js is still the one in use. */
    Place.Spot place() {
        String name = sp.getString("placeName", "").trim();
        String lat = sp.getString("placeLat", "");
        String lon = sp.getString("placeLon", "");
        if (name.isEmpty() || lat.isEmpty() || lon.isEmpty()) return null;
        try {
            return new Place.Spot(name, Double.parseDouble(lat), Double.parseDouble(lon));
        } catch (NumberFormatException bad) {
            return null;
        }
    }

    void setPlace(String name, double lat, double lon) {
        sp.edit()
                .putString("placeName", name)
                .putString("placeLat", String.valueOf(lat))
                .putString("placeLon", String.valueOf(lon))
                .apply();
    }

    void clearPlace() {
        sp.edit().remove("placeName").remove("placeLat").remove("placeLon").apply();
    }

    boolean askedLocation() {
        return sp.getBoolean("askedLocation", false);
    }

    void setAskedLocation() {
        sp.edit().putBoolean("askedLocation", true).apply();
    }

    /** At most one restart a minute: enough for a one-off crash, never a loop that keeps the phone awake. */
    boolean mayRestartAfterCrash() {
        long now = System.currentTimeMillis();
        if (now - sp.getLong("crashAt", 0) < 60000) return false;
        sp.edit().putLong("crashAt", now).apply();
        return true;
    }
}
