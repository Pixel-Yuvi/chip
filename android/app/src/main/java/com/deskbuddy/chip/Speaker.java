package com.deskbuddy.chip;

import android.content.Context;
import android.speech.tts.TextToSpeech;

import java.util.Locale;

/** termux-tts-speak in Android's own voice. */
final class Speaker {

    private final Context ctx;
    private TextToSpeech tts;
    private boolean ready;
    private String pending;

    Speaker(Context context) {
        this.ctx = context.getApplicationContext();
    }

    void say(String text) {
        if (text == null) return;
        String line = text.trim();
        if (line.isEmpty()) return;
        if (line.length() > 300) line = line.substring(0, 300);
        if (tts == null) start();
        if (ready) speakNow(line);
        else pending = line;
    }

    private void start() {
        try {
            tts = new TextToSpeech(ctx, status -> {
                ready = status == TextToSpeech.SUCCESS;
                if (ready) {
                    try {
                        tts.setLanguage(Locale.getDefault());
                    } catch (Exception ignored) {
                    }
                    if (pending != null) {
                        speakNow(pending);
                        pending = null;
                    }
                }
            });
        } catch (Exception e) {
            tts = null;
            ready = false;
        }
    }

    private void speakNow(String line) {
        try {
            tts.speak(line, TextToSpeech.QUEUE_FLUSH, null, "chip");
        } catch (Exception ignored) {
        }
    }
}
