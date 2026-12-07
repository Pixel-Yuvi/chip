package com.deskbuddy.chip;

import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;

import org.json.JSONObject;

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
                intent = new Intent(Settings.ACTION_SETTINGS);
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
