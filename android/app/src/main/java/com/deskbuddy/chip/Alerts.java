package com.deskbuddy.chip;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.util.concurrent.atomic.AtomicBoolean;

/** alert.py's blink-and-play for the phone, with no PulseAudio: CameraManager and AudioTrack. */
final class Alerts {

    private static final int RATE = 16000;

    private final Context ctx;
    private final AtomicBoolean stopped = new AtomicBoolean();
    private volatile AudioTrack track;

    Alerts(Context context) {
        this.ctx = context.getApplicationContext();
    }

    static boolean styleExists(String style) {
        return "chime".equals(style) || "beep".equals(style) || "alarm".equals(style) || "ping".equals(style);
    }

    void start(int torchSeconds, int soundSeconds, String style, int volume) {
        stop();
        stopped.set(false);
        if (torchSeconds > 0) {
            Thread blinker = new Thread(() -> blink(torchSeconds), "chip-blink");
            blinker.setDaemon(true);
            blinker.start();
        }
        if (soundSeconds > 0) {
            Thread player = new Thread(() -> play(style, soundSeconds, volume), "chip-sound");
            player.setDaemon(true);
            player.start();
        }
    }

    void stop() {
        stopped.set(true);
        AudioTrack current = track;
        track = null;
        if (current != null) {
            try {
                current.pause();
                current.flush();
                current.release();
            } catch (Exception ignored) {
            }
        }
    }

    private void blink(int seconds) {
        if (!Torch.available(ctx)) return;
        long end = System.currentTimeMillis() + seconds * 1000L;
        try {
            while (System.currentTimeMillis() < end && !stopped.get()) {
                Torch.hardware(ctx, true);
                if (sleep(250)) return;
                Torch.hardware(ctx, false);
                if (sleep(300)) return;
            }
        } finally {
            // never leave the LED on by accident: back to the drawer's switch state
            Torch.hardware(ctx, Torch.isOn());
        }
    }

    private void play(String style, int seconds, int volume) {
        short[] cycle = Sounds.cycle(style);
        if (cycle.length == 0) return;
        float gain = Math.max(5, Math.min(100, volume)) / 100f;
        int repeats = Math.max(1, Math.round(seconds * (float) RATE / cycle.length));
        byte[] pcm = new byte[cycle.length * repeats * 2];
        int at = 0;
        for (int r = 0; r < repeats; r++) {
            for (short sample : cycle) {
                int value = (int) (sample * gain);
                pcm[at++] = (byte) (value & 0xff);
                pcm[at++] = (byte) ((value >> 8) & 0xff);
            }
        }

        AudioTrack player = null;
        try {
            int min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT);
            player = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(Math.max(pcm.length, Math.max(min, 4096)))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();
            track = player;
            player.write(pcm, 0, pcm.length);
            player.play();
            long end = System.currentTimeMillis() + seconds * 1000L + 500;
            while (System.currentTimeMillis() < end && !stopped.get()) {
                if (sleep(100)) return;
            }
        } catch (Exception ignored) {
            // no usable output, or the track was released under us
        } finally {
            if (player != null && track == player) {
                track = null;
                try {
                    player.stop();
                } catch (Exception ignored) {
                }
                player.release();
            }
        }
    }

    /** Returns true when the alert was stopped (so the caller should give up). */
    private boolean sleep(long ms) {
        long until = System.currentTimeMillis() + ms;
        while (System.currentTimeMillis() < until) {
            if (stopped.get()) return true;
            try {
                Thread.sleep(Math.min(50, until - System.currentTimeMillis()));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return true;
            }
        }
        return stopped.get();
    }
}
