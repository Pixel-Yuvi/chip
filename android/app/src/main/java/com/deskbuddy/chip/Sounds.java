package com.deskbuddy.chip;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * alert.py's four alert sounds, made from the same formulas instead of shipped sound files:
 * one cycle per style, repeated for as long as the dashboard asks.
 */
final class Sounds {

    private static final int RATE = 16000;
    private static final Map<String, short[]> CACHE = new HashMap<>();

    private Sounds() {
    }

    static synchronized short[] cycle(String style) {
        short[] cached = CACHE.get(style);
        if (cached != null) return cached;
        List<Double> samples = build(style);
        short[] out = new short[samples.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = (short) Math.round(26000 * Math.max(-1.0, Math.min(1.0, samples.get(i))));
        }
        CACHE.put(style, out);
        return out;
    }

    private static List<Double> build(String style) {
        switch (style) {
            case "beep": {
                List<Double> out = new ArrayList<>();
                for (int i = 0; i < 2; i++) {
                    add(out, note(880, 120, 0.5, null));
                    add(out, rest(90));
                }
                add(out, rest(560));
                return out;
            }
            case "alarm": {
                List<Double> out = new ArrayList<>();
                for (int i = 0; i < 3; i++) {
                    add(out, note(988, 110, 0.3, new double[]{1, 0.3, 0.15}));
                    add(out, note(1319, 110, 0.3, new double[]{1, 0.3, 0.15}));
                }
                add(out, rest(260));
                return out;
            }
            case "ping": {
                List<Double> out = new ArrayList<>();
                add(out, note(1760, 600, 5, null));
                add(out, rest(500));
                return out;
            }
            case "chime":
            default: {
                List<Double> out = new ArrayList<>();
                add(out, note(1319, 160, 4, null));
                add(out, note(1568, 160, 4, null));
                add(out, note(2093, 420, 4, null));
                add(out, rest(400));
                return out;
            }
        }
    }

    /** A struck tone: quick fade-in, then it rings out. */
    private static double[] note(double freq, int ms, double decay, double[] harmonics) {
        double[] weights = harmonics == null ? new double[]{1.0} : harmonics;
        int n = (int) (RATE * ms / 1000.0);
        double total = 0;
        for (double weight : weights) total += weight;
        double[] out = new double[n];
        for (int i = 0; i < n; i++) {
            double envelope = Math.exp(-decay * i / n) * Math.min(1.0, i / 80.0);
            double value = 0;
            for (int k = 0; k < weights.length; k++) {
                value += weights[k] * Math.sin(2 * Math.PI * freq * (k + 1) * i / RATE);
            }
            out[i] = envelope * value / total;
        }
        return out;
    }

    private static double[] rest(int ms) {
        return new double[(int) (RATE * ms / 1000.0)];
    }

    private static void add(List<Double> out, double[] samples) {
        for (double sample : samples) out.add(sample);
    }
}
