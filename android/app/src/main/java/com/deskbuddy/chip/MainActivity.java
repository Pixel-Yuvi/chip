package com.deskbuddy.chip;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * The kiosk: a fullscreen WebView on the loopback face page. Phone/server.py + kiFOSSk in one app.
 */
public final class MainActivity extends Activity {

    static final String PAGE = "http://127.0.0.1:" + HttpServer.PORT + "/";

    private static final int REQ_PERMISSIONS = 11;

    private final Handler ui = new Handler(Looper.getMainLooper());

    private FrameLayout root;
    private WebView web;
    private TextView problem;
    private boolean retrying;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ChipApp.get().attach(this);

        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        setContentView(root);

        startChipService();
        String failure = ChipApp.get().startServer();
        if (failure == null) showFace();
        else showProblem(failure);

        firstRun();
    }

    @Override
    protected void onResume() {
        super.onResume();
        immersive();
        keepScreenOn();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) immersive();
    }

    @Override
    protected void onDestroy() {
        ChipApp.get().detach(this);
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        // a kiosk has nowhere to go back to; leave Chip in the background instead of closing it
        moveTaskToBack(true);
    }

    void reloadPage() {
        ui.post(() -> {
            if (web != null) web.reload();
        });
    }

    void setBrightness(float value) {
        float level = Math.max(0.01f, Math.min(1f, value));
        ui.post(() -> {
            WindowManager.LayoutParams params = getWindow().getAttributes();
            params.screenBrightness = level;
            getWindow().setAttributes(params);
        });
    }

    void requestMic() {
        ui.post(() -> {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_PERMISSIONS);
            }
        });
    }

    private void startChipService() {
        Intent intent = new Intent(this, ChipService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent);
            else startService(intent);
        } catch (Exception e) {
            Log.w(ChipApp.TAG, "could not start the service", e);
        }
    }

    private void showFace() {
        if (web == null) {
            web = buildWebView();
            root.removeAllViews();
            root.addView(web, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            web.loadUrl(PAGE);
            return;
        }
        if (root.indexOfChild(web) < 0) {
            root.removeAllViews();
            root.addView(web, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }
        web.reload();
    }

    private WebView buildWebView() {
        WebView view = new WebView(this);
        view.setBackgroundColor(0xFF000000);
        WebSettings settings = view.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);  // deploys rely on reloads, never a cached copy
        // The page offers its app drawer only inside a WebView; make that deterministic.
        String agent = settings.getUserAgentString();
        if (agent != null && !agent.contains("; wv)")) {
            settings.setUserAgentString(agent.replace(") AppleWebKit", "; wv) AppleWebKit"));
        }
        view.setWebViewClient(new WebViewClient() {
            @Override
            public void onReceivedError(WebView v, int code, String description, String url) {
                Log.w(ChipApp.TAG, "page load failed: " + description + " " + url);
            }
        });
        return view;
    }

    private void showProblem(String message) {
        if (problem == null) {
            problem = new TextView(this);
            problem.setTextColor(0xFFFFFFFF);
            problem.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            problem.setPadding(dp(28), dp(28), dp(28), dp(28));
            problem.setText("Chip can't open its face page.\n\n"
                    + (message == null || message.isEmpty() ? "" : message + "\n\n")
                    + "Port " + HttpServer.PORT + " is probably taken by Chip running in Termux:"
                    + " stop it there (chip-stop) or reboot. This screen retries by itself.");
            root.removeAllViews();
            root.addView(problem, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }
        if (retrying) return;
        retrying = true;
        ui.postDelayed(() -> {
            retrying = false;
            String failure = ChipApp.get().startServer();
            if (failure == null) {
                problem = null;
                showFace();
            } else {
                showProblem(failure);
            }
        }, 2000);
    }

    /** Permissions asked once, up front: the notification and the Wi-Fi name Chip shows. */
    private void firstRun() {
        Prefs prefs = ChipApp.get().prefs();
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_PERMISSIONS);
        }
        if (!prefs.askedLocation()
                && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            prefs.setAskedLocation();
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, REQ_PERMISSIONS);
        }
        if (!prefs.askedBattery()) {
            prefs.setAskedBattery();
            ui.postDelayed(this::askBattery, 1500);
        }
    }

    private void askBattery() {
        try {
            PowerManager power = getSystemService(PowerManager.class);
            if (power != null && power.isIgnoringBatteryOptimizations(getPackageName())) return;
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception ignored) {
            // the prompt is a convenience; Chip runs without it, Android just may sleep it sooner
        }
    }

    private void immersive() {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                getWindow().setDecorFitsSystemWindows(false);
                WindowInsetsController controller = getWindow().getInsetsController();
                if (controller != null) {
                    controller.hide(WindowInsets.Type.systemBars());
                    controller.setSystemBarsBehavior(
                            WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                }
            } else {
                getWindow().getDecorView().setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                                | View.SYSTEM_UI_FLAG_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
            }
        } catch (Exception ignored) {
        }
    }

    private void keepScreenOn() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
