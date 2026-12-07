package com.deskbuddy.chip;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import org.json.JSONObject;

import java.util.ArrayList;

/**
 * Hold-to-talk with Android's own recogniser (dictation.py's place).
 * <p>
 * Termux recorded a clip and ran whisper.cpp on the phone; there is no whisper build here, so the phone engine is
 * the platform recogniser and the laptop/cloud engines report "offline" — they need a recorded clip and the bridge.
 */
final class Dictation {

    private static final int MAX_SECONDS = 60;
    private static final long STOP_TIMEOUT_MS = 12000;

    private final Context ctx;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable autoStop;

    private SpeechRecognizer recognizer;
    private String state = "idle";
    private long started;
    private volatile float level;
    private volatile String text;
    private volatile int error;
    private volatile boolean finished;

    Dictation(Context context) {
        this.ctx = context.getApplicationContext();
        this.autoStop = () -> {
            if ("listening".equals(state) && recognizer != null) {
                try {
                    recognizer.stopListening();
                } catch (Exception ignored) {
                }
            }
        };
    }

    synchronized JSONObject start() {
        if (!"idle".equals(state)) return error("busy");
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) return error("provider_error");
        if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ChipApp.get().requestMic();
            JSONObject out = new JSONObject();
            try {
                out.put("ok", false);
                out.put("error", "permission");
            } catch (Exception ignored) {
            }
            return out;
        }
        text = null;
        error = 0;
        finished = false;
        level = 0f;
        started = SystemClock.elapsedRealtime();
        state = "listening";
        main.post(this::listen);
        JSONObject out = new JSONObject();
        try {
            out.put("ok", true);
        } catch (Exception ignored) {
        }
        return out;
    }

    JSONObject stop(String engine, String lang, boolean fast) {
        if (engine != null && !"phone".equals(engine)) {
            return error("offline");  // laptop/cloud need a recorded clip and the bridge, as in dictation.py
        }
        synchronized (this) {
            if (!"listening".equals(state)) return error("not listening");
            long elapsed = SystemClock.elapsedRealtime() - started;
            state = "thinking";
            main.removeCallbacks(autoStop);
            main.post(() -> {
                if (recognizer != null) {
                    try {
                        recognizer.stopListening();
                    } catch (Exception ignored) {
                    }
                }
            });
            long until = System.currentTimeMillis() + STOP_TIMEOUT_MS;
            while (!finished) {
                long left = until - System.currentTimeMillis();
                if (left <= 0) break;
                try {
                    wait(left);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            state = "idle";
            reset();
            if (elapsed < 500) return error("too_short");
            String heard = text;
            if (!finished) return error("timeout");
            if (heard == null) return error("silence");
            heard = heard.trim();
            if (heard.isEmpty()) return error("no_words");
            JSONObject out = new JSONObject();
            try {
                out.put("text", heard);
                out.put("engine", "phone");
                out.put("lang", lang == null ? "auto" : lang);
                out.put("ms", elapsed);
            } catch (Exception ignored) {
            }
            return out;
        }
    }

    synchronized JSONObject cancel() {
        state = "idle";
        finished = true;
        notifyAll();
        reset();
        JSONObject out = new JSONObject();
        try {
            out.put("ok", true);
        } catch (Exception ignored) {
        }
        return out;
    }

    synchronized JSONObject status() {
        JSONObject out = new JSONObject();
        try {
            boolean listening = "listening".equals(state);
            out.put("state", state);
            out.put("level", listening ? Math.round(level * 100) / 100.0 : 0);
            out.put("elapsed", listening
                    ? Math.round((SystemClock.elapsedRealtime() - started) / 100.0) / 10.0
                    : 0);
        } catch (Exception ignored) {
        }
        return out;
    }

    private void listen() {
        try {
            if (recognizer == null) {
                recognizer = SpeechRecognizer.createSpeechRecognizer(ctx);
                recognizer.setRecognitionListener(new Listener());
            }
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
            intent.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.getPackageName());
            recognizer.startListening(intent);
            main.postDelayed(autoStop, MAX_SECONDS * 1000L);
        } catch (Exception e) {
            error = -1;
            finished = true;
            synchronized (this) {
                notifyAll();
            }
        }
    }

    private void reset() {
        main.removeCallbacks(autoStop);
        main.post(() -> {
            if (recognizer != null) {
                try {
                    recognizer.cancel();
                    recognizer.destroy();
                } catch (Exception ignored) {
                }
                recognizer = null;
            }
        });
    }

    private static JSONObject error(String code) {
        JSONObject out = new JSONObject();
        try {
            out.put("error", code);
        } catch (Exception ignored) {
        }
        return out;
    }

    private final class Listener implements RecognitionListener {

        @Override
        public void onReadyForSpeech(android.os.Bundle params) {
        }

        @Override
        public void onBeginningOfSpeech() {
        }

        @Override
        public void onRmsChanged(float rmsdB) {
            level = Math.max(0f, Math.min(1f, (rmsdB + 2f) / 12f));
        }

        @Override
        public void onBufferReceived(byte[] buffer) {
        }

        @Override
        public void onEndOfSpeech() {
        }

        @Override
        public void onError(int code) {
            error = code;
            finished = true;
            synchronized (Dictation.this) {
                Dictation.this.notifyAll();
            }
        }

        @Override
        public void onResults(android.os.Bundle results) {
            ArrayList<String> matches = results == null ? null
                    : results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (matches != null && !matches.isEmpty()) text = matches.get(0);
            finished = true;
            synchronized (Dictation.this) {
                Dictation.this.notifyAll();
            }
        }

        @Override
        public void onPartialResults(android.os.Bundle partial) {
            ArrayList<String> matches = partial == null ? null
                    : partial.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (matches != null && !matches.isEmpty()) text = matches.get(0);
        }

        @Override
        public void onEvent(int type, android.os.Bundle params) {
        }
    }
}
