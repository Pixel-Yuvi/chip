package com.deskbuddy.chip;

import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** The /api routes phone/server.py answers, with Android in place of Termux:API. */
final class Api {

    private static final String JSON = "application/json; charset=utf-8";
    private static final String UNKNOWN_APP = "{\"error\":\"unknown app\"}";
    private static final String OK = "{\"ok\":true}";

    static final class Reply {
        final int status;
        final String mime;
        final byte[] body;

        Reply(int status, String mime, byte[] body) {
            this.status = status;
            this.mime = mime;
            this.body = body;
        }
    }

    private Api() {
    }

    static Reply handle(Context ctx, String method, String path, Uri uri) {
        ChipApp app = ChipApp.get();
        try {
            if ("GET".equals(method)) {
                if (path.equals("/api/status")) return json(status(ctx), 200);
                if (path.equals("/api/dictate/status")) return json(app.dictation().status(), 200);
                if (path.equals("/api/settings")) return json(settings(ctx), 200);
            } else if ("POST".equals(method)) {
                switch (path) {
                    case "/api/brightness":
                        return brightness(app, uri);
                    case "/api/say":
                        return say(app, uri);
                    case "/api/alert":
                        return alert(app, uri);
                    case "/api/alert/stop":
                        app.alerts().stop();
                        return ok();
                    case "/api/torch":
                        Torch.set(ctx, "1".equals(uri.getQueryParameter("on")));
                        return ok();
                    case "/api/launch":
                        return launch(ctx, uri);
                    case "/api/settings/laptop":
                        return laptop(app, uri);
                    case "/api/settings/test":
                        return test(uri);
                    case "/api/settings/relink":
                        return relink(app);
                    case "/api/settings/update":
                        return update(ctx);
                    case "/api/settings/place":
                        return place(app, uri);
                    case "/api/settings/place/auto":
                        return autoPlace(app);
                    case "/api/settings/place/clear":
                        app.prefs().clearPlace();
                        app.reloadUi();
                        return ok();
                    case "/api/settings/find":
                        return find(uri);
                    case "/api/dictate/start":
                        return json(app.dictation().start(), 200);
                    case "/api/dictate/stop":
                        return json(app.dictation().stop(uri.getQueryParameter("on"),
                                uri.getQueryParameter("lang"),
                                "1".equals(uri.getQueryParameter("fast"))), 200);
                    case "/api/dictate/cancel":
                        return json(app.dictation().cancel(), 200);
                    default:
                        break;
                }
            }
            return null;
        } catch (Exception e) {
            return new Reply(500, JSON, ("{\"error\":\"" + e.getClass().getSimpleName() + "\"}")
                    .getBytes(StandardCharsets.UTF_8));
        }
    }

    private static JSONObject status(Context ctx) throws Exception {
        Battery.Snapshot battery = Battery.read(ctx);
        JSONObject out = new JSONObject();
        if (battery.percent > 0) out.put("battery", battery.percent);
        else out.put("battery", JSONObject.NULL);
        out.put("charging", battery.charging);
        if (battery.temp != null) out.put("temp", battery.temp);
        else out.put("temp", JSONObject.NULL);
        out.put("flashlight", Torch.isOn());
        JSONObject wifi = Battery.wifi(ctx);
        out.put("wifi", wifi == null ? JSONObject.NULL : wifi);
        return out;
    }

    private static Reply brightness(ChipApp app, Uri uri) {
        Integer level = intParam(uri, "level", null);
        if (level == null) return jsonString("{\"error\":\"level must be 0-255\"}", 400);
        int clamped = Math.max(0, Math.min(255, level));
        app.setBrightness(clamped / 255f);
        return ok();
    }

    private static Reply say(ChipApp app, Uri uri) {
        String text = uri.getQueryParameter("text");
        if (text != null && !text.trim().isEmpty()) app.speaker().say(text);
        return ok();
    }

    private static Reply alert(ChipApp app, Uri uri) {
        Integer torch = intParam(uri, "torch", 0);
        Integer sound = intParam(uri, "sound", 0);
        Integer volume = intParam(uri, "volume", 80);
        if (torch == null || sound == null || volume == null) {
            return jsonString("{\"error\":\"torch, sound and volume must be numbers\"}", 400);
        }
        String style = uri.getQueryParameter("style");
        if (style == null || style.isEmpty()) style = "chime";
        if (!Alerts.styleExists(style)) {
            return jsonString("{\"error\":\"unknown sound\"}", 400);
        }
        app.alerts().start(clamp(torch, 0, 120), clamp(sound, 0, 120), style, clamp(volume, 5, 100));
        return ok();
    }

    private static Reply launch(Context ctx, Uri uri) {
        String id = uri.getQueryParameter("app");
        if (id == null) return jsonString(UNKNOWN_APP, 404);
        Intent intent;
        switch (id) {
            case "browser":
                intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER);
                break;
            case "termux":
                intent = ctx.getPackageManager().getLaunchIntentForPackage("com.termux");
                if (intent == null) return ok();  // no Termux installed: the tile does nothing
                break;
            case "files":
                intent = new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS);
                break;
            case "settings":
                intent = new Intent(ctx, com.deskbuddy.chip.SettingsActivity.class);
                break;
            case "scan":
                intent = new Intent(ctx, com.deskbuddy.chip.QrScanActivity.class);
                break;
            case "home":
                intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
                break;
            default:
                return jsonString(UNKNOWN_APP, 404);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            ctx.startActivity(intent);
            return ok();
        } catch (Exception e) {
            return jsonString("{\"error\":\"could not open\"}", 500);
        }
    }

    /** What the settings page shows: the laptop link, the weather place (null = config.js's own), and the version. */
    private static JSONObject settings(Context ctx) throws Exception {
        ChipApp app = ChipApp.get();
        String laptop = app.prefs().laptopUrl();
        JSONObject out = new JSONObject();
        out.put("laptop", laptop);
        out.put("laptopDefault", Prefs.DEFAULT_LAPTOP.equals(laptop));
        out.put("version", version(ctx));
        Place.Spot spot = app.prefs().place();
        out.put("place", spot == null ? JSONObject.NULL : spotJson(spot));
        return out;
    }

    /** The version the phone actually runs, so the About card never drifts from the APK. */
    private static String version(Context ctx) {
        try {
            String name = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName;
            return name == null ? "" : name;
        } catch (Exception e) {
            return "";
        }
    }

    private static Reply laptop(ChipApp app, Uri uri) {
        String url = uri.getQueryParameter("url");
        if (url == null) return jsonString("{\"error\":\"url missing\"}", 400);
        app.prefs().setLaptopUrl(url);
        app.reloadUi();
        return ok();
    }

    /** The address is fetched here, not in the page, so the laptop link needs no CORS. */
    private static Reply test(Uri uri) throws Exception {
        String address = Prefs.sanitize(uri.getQueryParameter("url"));
        if (address.isEmpty()) return jsonString("{\"error\":\"paste the address first\"}", 400);
        JSONObject out = new JSONObject();
        try {
            HttpURLConnection connection = (HttpURLConnection) new URL(address + "/stats").openConnection();
            connection.setConnectTimeout(4000);
            connection.setReadTimeout(6000);
            connection.setRequestProperty("Accept", "application/json");
            int code = connection.getResponseCode();
            connection.disconnect();
            out.put("ok", code == 200).put("status", code);
        } catch (Exception e) {
            out.put("ok", false);
        }
        return json(out, 200);
    }

    /**
     * Look for the paired PC at a new address. The app does this by itself while the face is open; this is the same
     * search on demand, from Settings, so a user who is already there does not have to wait or scan again.
     */
    private static Reply relink(ChipApp app) throws Exception {
        String url = app.prefs().laptopUrl();
        LanFind.Target target = LanFind.parse(url);
        if (target == null) {
            return jsonString("{\"error\":\"no laptop is linked yet. Scan its QR code first\"}", 200);
        }
        String found = LanFind.find(target);
        if (found == null) {
            return jsonString("{\"error\":\"no PC answered with this code. Is Chip for Windows running, "
                    + "on the same Wi-Fi?\"}", 200);
        }
        if (!found.equals(url)) {
            app.prefs().setLaptopUrl(found);
            app.laptopMoved();
        }
        return json(new JSONObject().put("found", found), 200);
    }

    /**
     * Ask GitHub for the newest release, only when the user taps Check for updates in Settings. The release tag
     * carries the version (v1.3.8), so no second version list can drift from the APK.
     */
    private static Reply update(Context ctx) throws Exception {
        JSONObject out = new JSONObject();
        String current = version(ctx);
        out.put("current", current);
        try {
            HttpURLConnection connection = (HttpURLConnection) new URL(
                    "https://api.github.com/repos/Pixel-Yuvi/chip/releases/latest").openConnection();
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("User-Agent", "Chip-Android");
            if (connection.getResponseCode() != 200) {
                connection.disconnect();
                out.put("ok", false).put("error", "GitHub did not answer");
                return json(out, 200);
            }
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            try (InputStream stream = connection.getInputStream()) {
                byte[] chunk = new byte[4096];
                int read;
                while ((read = stream.read(chunk)) >= 0) buffer.write(chunk, 0, read);
            }
            connection.disconnect();
            JSONObject release = new JSONObject(buffer.toString(StandardCharsets.UTF_8.name()));
            String tag = release.optString("tag_name", "");
            out.put("ok", true)
                    .put("latest", tag)
                    .put("url", release.optString("html_url", ""))
                    .put("update", isNewer(current, tag));
        } catch (Exception e) {
            out.put("ok", false).put("error", "no answer from GitHub");
        }
        return json(out, 200);
    }

    /** True when the release tag is a higher dotted version than the one running. Old tags (v3) never count. */
    static boolean isNewer(String current, String tag) {
        int[] latest = dotted(tag);
        int[] mine = dotted(current);
        if (latest == null || mine == null) return false;
        for (int i = 0; i < Math.max(latest.length, mine.length); i++) {
            int a = i < latest.length ? latest[i] : 0;
            int b = i < mine.length ? mine[i] : 0;
            if (a != b) return a > b;
        }
        return false;
    }

    private static int[] dotted(String version) {
        if (version == null) return null;
        String value = version.trim();
        if (value.startsWith("v") || value.startsWith("V")) value = value.substring(1);
        if (!value.matches("[0-9]+(\\.[0-9]+)+")) return null;
        String[] parts = value.split("\\.");
        int[] numbers = new int[parts.length];
        try {
            for (int i = 0; i < parts.length; i++) numbers[i] = Integer.parseInt(parts[i]);
        } catch (NumberFormatException e) {
            return null;
        }
        return numbers;
    }

    private static Reply place(ChipApp app, Uri uri) throws Exception {
        String name = uri.getQueryParameter("name");
        String lat = uri.getQueryParameter("lat");
        String lon = uri.getQueryParameter("lon");
        if (name == null || lat == null || lon == null) {
            return jsonString("{\"error\":\"name, lat and lon are required\"}", 400);
        }
        double latitude;
        double longitude;
        try {
            latitude = Double.parseDouble(lat.trim());
            longitude = Double.parseDouble(lon.trim());
        } catch (NumberFormatException e) {
            return jsonString("{\"error\":\"lat and lon must be numbers\"}", 400);
        }
        if (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) {
            return jsonString("{\"error\":\"lat and lon are out of range\"}", 400);
        }
        String clean = name.trim();
        app.prefs().setPlace(clean.isEmpty() ? "My location" : clean, latitude, longitude);
        app.reloadUi();
        return ok();
    }

    /** One fix from the phone's providers, saved as the place. */
    private static Reply autoPlace(ChipApp app) throws Exception {
        Place.Spot spot = Place.detect(app);
        if (spot == null) {
            return jsonString("{\"error\":\"no location fix — allow Location for Chip, or type a city\"}", 200);
        }
        app.prefs().setPlace(spot.name, spot.lat, spot.lon);
        app.reloadUi();
        return json(spotJson(spot), 200);
    }

    private static Reply find(Uri uri) throws Exception {
        String query = uri.getQueryParameter("q");
        if (query == null || query.trim().isEmpty()) return jsonString("{\"error\":\"type a city first\"}", 400);
        Place.Spot spot = Place.find(query);
        if (spot == null) return jsonString("{\"error\":\"no place called that\"}", 200);
        return json(spotJson(spot), 200);
    }

    private static JSONObject spotJson(Place.Spot spot) throws Exception {
        return new JSONObject().put("name", spot.name).put("lat", spot.lat).put("lon", spot.lon);
    }

    private static Integer intParam(Uri uri, String name, Integer fallback) {
        String raw = uri.getQueryParameter(name);
        if (raw == null || raw.trim().isEmpty()) return fallback;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static Reply ok() {
        return jsonString(OK, 200);
    }

    private static Reply json(JSONObject body, int status) {
        return new Reply(status, JSON, body.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static Reply jsonString(String body, int status) {
        return new Reply(status, JSON, body.getBytes(StandardCharsets.UTF_8));
    }
}
