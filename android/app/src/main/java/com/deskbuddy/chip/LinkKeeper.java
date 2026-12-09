package com.deskbuddy.chip;

import android.util.Log;

/**
 * Keeps the paired PC reachable without a new QR scan: it knocks on the saved address now and then, and when that
 * stops answering it looks for the PC at its new address and reloads the face with it.
 * <p>
 * It runs only while Chip is in front (started by {@link MainActivity#onResume}), so nothing polls the network
 * while the phone sits in a pocket — the same promise the rest of the app keeps.
 */
final class LinkKeeper {

    /** The first knock waits for the page to settle: a link that is fine should not cost a search. */
    private static final long FIRST_MS = 8000;
    private static final long CHECK_MS = 30000;
    /** Nothing answered, so wait longer before trying again: a PC that is off for an hour costs 60 looks. */
    private static final long RETRY_MS = 60000;

    private volatile boolean running;
    private Thread thread;

    synchronized void start() {
        if (running) return;
        running = true;
        thread = new Thread(this::loop, "chip-link");
        thread.setDaemon(true);
        thread.start();
    }

    synchronized void stop() {
        running = false;
        Thread open = thread;
        thread = null;
        if (open != null) open.interrupt();
    }

    private void loop() {
        pause(FIRST_MS);
        while (running) {
            boolean ok;
            try {
                ok = check();
            } catch (Exception error) {
                Log.w(ChipApp.TAG, "link check failed", error);
                ok = false;
            }
            pause(ok ? CHECK_MS : RETRY_MS);
        }
    }

    /** True when the PC answers, or was found again at a new address and saved. */
    private boolean check() {
        Prefs prefs = ChipApp.get().prefs();
        String url = prefs.laptopUrl();
        LanFind.Target target = LanFind.parse(url);
        if (target == null) {
            running = false;   // standalone Chip: there is no PC to keep
            return true;
        }
        if (LanFind.alive(target)) return true;

        String moved = LanFind.find(target);
        if (moved == null || moved.equals(url)) return false;
        prefs.setLaptopUrl(moved);
        ChipApp.get().laptopMoved();
        Log.i(ChipApp.TAG, "the PC moved to " + moved + "; the face reloads with it");
        return true;
    }

    /** Sleep that notices stop() within a quarter of a second, so leaving Chip stops the thread. */
    private void pause(long ms) {
        long end = System.currentTimeMillis() + ms;
        while (running) {
            long left = end - System.currentTimeMillis();
            if (left <= 0) return;
            try {
                Thread.sleep(Math.min(250, left));
            } catch (InterruptedException stop) {
                return;
            }
        }
    }
}
