package com.deskbuddy.chip;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * The weather place: a fix from the phone's own location providers, or a city typed in settings.
 * Blocking calls, so only ever from an HTTP worker thread.
 */
final class Place {

    static final class Spot {
        final String name;
        final double lat;
        final double lon;

        Spot(String name, double lat, double lon) {
            this.name = name;
            this.lat = lat;
            this.lon = lon;
        }
    }

    private Place() {
    }

    /** The phone's own fix, named after its town. Null when location is off or not permitted. */
    static Spot detect(Context ctx) {
        LocationManager manager = (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE);
        if (manager == null) return null;
        Location fix = lastKnown(manager);
        if (fix == null) fix = waitForFix(manager);
        if (fix == null) return null;
        String town = town(ctx, fix.getLatitude(), fix.getLongitude());
        return new Spot(town == null ? "My location" : town, fix.getLatitude(), fix.getLongitude());
    }

    /** A city by name, through the same weather service the face already uses. Null when there is no match. */
    static Spot find(String query) {
        try {
            String address = "https://geocoding-api.open-meteo.com/v1/search?count=1&language=en&format=json&name="
                    + URLEncoder.encode(query.trim(), "UTF-8");
            JSONObject body = new JSONObject(new String(get(address), StandardCharsets.UTF_8));
            JSONArray results = body.optJSONArray("results");
            if (results == null || results.length() == 0) return null;
            JSONObject first = results.getJSONObject(0);
            String name = first.optString("name", "").trim();
            if (name.isEmpty()) name = query.trim();
            return new Spot(name, first.getDouble("latitude"), first.getDouble("longitude"));
        } catch (Exception e) {
            Log.w(ChipApp.TAG, "place lookup failed: " + e);
            return null;
        }
    }

    private static Location lastKnown(LocationManager manager) {
        Location best = null;
        try {
            for (String provider : manager.getProviders(true)) {
                Location last = manager.getLastKnownLocation(provider);
                if (last != null && (best == null || last.getTime() > best.getTime())) best = last;
            }
        } catch (SecurityException denied) {
            Log.w(ChipApp.TAG, "location is not permitted", denied);
        }
        return best;
    }

    /** No cached fix: ask the cheapest provider for one and wait a few seconds for it. */
    private static Location waitForFix(LocationManager manager) {
        String provider;
        try {
            provider = manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ? LocationManager.NETWORK_PROVIDER
                    : manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ? LocationManager.GPS_PROVIDER : null;
        } catch (Exception e) {
            return null;
        }
        if (provider == null) return null;

        final CountDownLatch latch = new CountDownLatch(1);
        final Location[] got = new Location[1];
        LocationListener listener = new LocationListener() {
            @Override
            public void onLocationChanged(Location location) {
                if (location == null) return;
                got[0] = location;
                latch.countDown();
            }

            @Override
            public void onStatusChanged(String provider, int status, Bundle extras) {
            }

            @Override
            public void onProviderEnabled(String provider) {
            }

            @Override
            public void onProviderDisabled(String provider) {
            }
        };
        try {
            manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper());
            latch.await(6, TimeUnit.SECONDS);
        } catch (Exception e) {
            Log.w(ChipApp.TAG, "no location fix: " + e);
        } finally {
            try {
                manager.removeUpdates(listener);
            } catch (Exception ignored) {
            }
        }
        return got[0];
    }

    /** The town the fix is in, for the clock screen. Needs the network; without it the place stays unnamed. */
    private static String town(Context ctx, double lat, double lon) {
        try {
            Geocoder geocoder = new Geocoder(ctx, Locale.getDefault());
            List<Address> found = geocoder.getFromLocation(lat, lon, 1);
            if (found == null || found.isEmpty()) return null;
            Address address = found.get(0);
            for (String name : new String[]{address.getLocality(), address.getSubAdminArea(), address.getAdminArea()}) {
                if (name != null && !name.trim().isEmpty()) return name.trim();
            }
        } catch (Exception e) {
            Log.w(ChipApp.TAG, "place name unavailable: " + e);
        }
        return null;
    }

    private static byte[] get(String address) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setConnectTimeout(6000);
        connection.setReadTimeout(8000);
        connection.setRequestProperty("Accept", "application/json");
        try (InputStream in = connection.getInputStream()) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream(4096);
            byte[] chunk = new byte[4096];
            int read;
            while ((read = in.read(chunk)) > 0) buffer.write(chunk, 0, read);
            return buffer.toByteArray();
        } finally {
            connection.disconnect();
        }
    }
}
