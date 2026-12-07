package com.deskbuddy.chip;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;

import org.json.JSONObject;

/** Battery and Wi-Fi, once a minute in Termux:API's place. Read directly: both are cheap sticky/system calls. */
final class Battery {

    static final class Snapshot {
        int percent;
        boolean charging;
        Double temp;
    }

    private Battery() {
    }

    static Snapshot read(Context ctx) {
        Snapshot out = new Snapshot();
        try {
            Intent status = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (status == null) return out;
            int level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (level >= 0 && scale > 0) out.percent = Math.round(100f * level / scale);
            int state = status.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            out.charging = state == BatteryManager.BATTERY_STATUS_CHARGING
                    || state == BatteryManager.BATTERY_STATUS_FULL;
            int temp = status.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
            if (temp != Integer.MIN_VALUE) out.temp = temp / 10.0;
        } catch (Exception ignored) {
        }
        return out;
    }

    /** This phone's own connection only, never a scan of other networks. Null when it can't be read. */
    static JSONObject wifi(Context ctx) {
        try {
            if (ctx.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
                    != PackageManager.PERMISSION_GRANTED) return null;
            WifiManager manager = (WifiManager) ctx.getApplicationContext()
                    .getSystemService(Context.WIFI_SERVICE);
            if (manager == null) return null;
            WifiInfo info = manager.getConnectionInfo();
            if (info == null) return null;
            String ssid = info.getSSID();
            if (ssid != null) ssid = ssid.replace("\"", "").trim();
            if (ssid == null || ssid.isEmpty() || ssid.equals("<unknown ssid>")) return null;
            JSONObject out = new JSONObject();
            out.put("ssid", ssid.length() > 32 ? ssid.substring(0, 32) : ssid);
            out.put("rssi", info.getRssi());
            out.put("speed", info.getLinkSpeed());
            out.put("freq", info.getFrequency());
            String ip = ipv4(info.getIpAddress());
            out.put("ip", ip == null ? JSONObject.NULL : ip);
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    private static String ipv4(int address) {
        if (address == 0) return null;
        return (address & 0xff) + "." + ((address >> 8) & 0xff) + "."
                + ((address >> 16) & 0xff) + "." + ((address >> 24) & 0xff);
    }
}
