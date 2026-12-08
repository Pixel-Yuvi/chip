package com.deskbuddy.chip;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * Chip's own settings: the laptop link and the weather place. It is a page on the app's own server, so it
 * uses the very same font, palette and pixel boxes as the face instead of a second, foreign-looking screen.
 * Reached from the launcher shortcut or Chip's own app drawer.
 */
public final class SettingsActivity extends Activity {

    private static final String PAGE = "http://127.0.0.1:" + HttpServer.PORT + "/settings.html";

    private WebView web;
    /** Set while this page is left behind (for the QR scanner), so coming back shows the saved values. */
    private boolean away;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String failure = ChipApp.get().startServer();
        if (failure == null) showSettings();
        else showProblem(failure);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Back from the scanner: this same page, now showing the address it just saved.
        if (away) {
            away = false;
            if (web != null) web.reload();
        }
    }

    @Override
    protected void onPause() {
        away = web != null;
        super.onPause();
    }

    private void showSettings() {
        web = new WebView(this);
        web.setBackgroundColor(0xFF000000);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(false);
        settings.setAllowFileAccess(false);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        web.setWebViewClient(new WebViewClient());
        setContentView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        web.loadUrl(PAGE);
    }

    private void showProblem(String message) {
        TextView problem = new TextView(this);
        problem.setBackgroundColor(0xFF000000);
        problem.setTextColor(0xFFE9F7FF);
        problem.setTypeface(Typeface.MONOSPACE);
        problem.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        problem.setPadding(pad, pad, pad, pad);
        problem.setText("Chip's settings page could not open.\n\n" + message);
        setContentView(problem, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else finish();
    }
}
