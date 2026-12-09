package com.deskbuddy.chip;

import android.app.AlarmManager;
import android.app.Application;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.SystemClock;
import android.util.Log;

import java.lang.ref.WeakReference;

/** Everything Chip needs on the phone, in place of Termux and Termux:API. */
public final class ChipApp extends Application {

    static final String TAG = "Chip";

    /** A crashed kiosk has no way back to itself, so it is reopened this soon after the process dies. */
    private static final int RESTART_DELAY_MS = 1200;

    private static ChipApp instance;

    private Prefs prefs;
    private Alerts alerts;
    private Speaker speaker;
    private Dictation dictation;
    private HttpServer server;
    private final LinkKeeper keeper = new LinkKeeper();
    private WeakReference<MainActivity> ui = new WeakReference<>(null);
    private float brightness = -1f;
    private volatile boolean pendingReload;

    public static ChipApp get() {
        return instance;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        prefs = new Prefs(this);
        alerts = new Alerts(this);
        speaker = new Speaker(this);
        dictation = new Dictation(this);
        restartAfterCrash();
    }

    /**
     * Reopens Chip after a crash: the alarm outlives this process, so a dead WebView or a bad frame does not leave
     * the phone on a black screen.
     */
    private void restartAfterCrash() {
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                restartSoon();
            } catch (Exception ignored) {
                // a failed restart must not swallow the crash reported below
            } finally {
                Log.e(TAG, "Chip stopped unexpectedly", error);
                if (previous != null) previous.uncaughtException(thread, error);
            }
        });
    }

    private void restartSoon() {
        if (!prefs.mayRestartAfterCrash()) return;
        Intent again = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent pending = PendingIntent.getActivity(this, 3, again,
                PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_IMMUTABLE);
        getSystemService(AlarmManager.class).set(AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + RESTART_DELAY_MS, pending);
    }

    Prefs prefs() {
        return prefs;
    }

    Alerts alerts() {
        return alerts;
    }

    Speaker speaker() {
        return speaker;
    }

    Dictation dictation() {
        return dictation;
    }

    /** Starts the loopback face server. Returns null on success, else why it didn't start. */
    synchronized String startServer() {
        if (server != null && server.isRunning()) return null;
        HttpServer next = new HttpServer(this);
        try {
            next.start();
            server = next;
            return null;
        } catch (Exception e) {
            server = null;
            Log.w(TAG, "face server did not start", e);
            return e.getClass().getSimpleName() + ": " + e.getMessage();
        }
    }

    void attach(MainActivity activity) {
        ui = new WeakReference<>(activity);
        if (brightness >= 0) activity.setBrightness(brightness);
    }

    void detach(MainActivity activity) {
        if (ui.get() == activity) ui = new WeakReference<>(null);
    }

    /** The page's /api/brightness, applied to this app's own window (no WRITE_SETTINGS permission). */
    void setBrightness(float value) {
        brightness = value;
        MainActivity activity = ui.get();
        if (activity != null) activity.setBrightness(value);
    }

    void reloadUi() {
        MainActivity activity = ui.get();
        if (activity != null) activity.reloadPage();
    }

    /** The paired PC answered at a new address: reload the face so its page is built with it. */
    void laptopMoved() {
        pendingReload = true;
        reloadUi();
    }

    /** True once after the laptop address changed while the face was not in front (e.g. from Settings). */
    synchronized boolean takePendingReload() {
        boolean had = pendingReload;
        pendingReload = false;
        return had;
    }

    /** The PC-moved check runs only while the face is in front, so nothing polls the network in the background. */
    void startLinkKeeper() {
        keeper.start();
    }

    void stopLinkKeeper() {
        keeper.stop();
    }

    void requestMic() {
        MainActivity activity = ui.get();
        if (activity != null) activity.requestMic();
    }
}
