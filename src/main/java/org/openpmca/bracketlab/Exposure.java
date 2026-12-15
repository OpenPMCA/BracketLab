package org.openpmca.bracketlab;

import java.util.Locale;

/** Sony's shutter speeds in third stops, fastest first, as numerator and denominator. No Android here. */
public final class Exposure {
    public static final int[][] SPEEDS = {
        {1, 8000}, {1, 6400}, {1, 5000}, {1, 4000}, {1, 3200}, {1, 2500}, {1, 2000}, {1, 1600}, {1, 1250},
        {1, 1000}, {1, 800}, {1, 640}, {1, 500}, {1, 400}, {1, 320}, {1, 250}, {1, 200}, {1, 160}, {1, 125},
        {1, 100}, {1, 80}, {1, 60}, {1, 50}, {1, 40}, {1, 30}, {1, 25}, {1, 20}, {1, 15}, {1, 13}, {1, 10},
        {1, 8}, {1, 6}, {1, 5}, {1, 4}, {1, 3}, {10, 25}, {1, 2}, {10, 16}, {4, 5}, {1, 1}, {13, 10}, {16, 10},
        {2, 1}, {25, 10}, {16, 5}, {4, 1}, {5, 1}, {6, 1}, {8, 1}, {10, 1}, {13, 1}, {15, 1}, {20, 1}, {25, 1},
        {30, 1},
    };

    private Exposure() {}

    public static float seconds(int[] speed) { return speed[0] / (float) speed[1]; }

    public static float seconds(int n, int d) { return d == 0 ? 0 : n / (float) d; }

    /** the listed speed closest to the given seconds, on a log scale */
    public static int[] nearest(float seconds) { return SPEEDS[index(seconds)]; }

    public static int index(float seconds) {
        int best = 0;
        double bestGap = Double.MAX_VALUE;
        for (int i = 0; i < SPEEDS.length; i++) {
            double gap = Math.abs(Math.log(seconds(SPEEDS[i]) / seconds));
            if (gap < bestGap) { bestGap = gap; best = i; }
        }
        return best;
    }

    /** third stops from a to b: positive when b is the slower */
    public static int thirds(float a, float b) { return (int) Math.round(3 * Math.log(b / a) / Math.log(2)); }

    public static String format(int[] speed) { return format(speed[0], speed[1]); }

    public static String format(int n, int d) {
        if (n == 65535 && d == 1) return "BULB";
        if (d == 0) return "--";
        if (n == 1 && d > 2) return "1/" + d;
        if (n % d == 0) return n / d + "\"";
        return String.format(Locale.US, "%.1f\"", n / (float) d);
    }

    /** an f-number x100 as Sony shows it: 2, 2.8, 11 */
    public static String fNumber(int x100) {
        if (x100 <= 0) return "--";
        if (x100 >= 1000) return String.valueOf(Math.round(x100 / 100f));
        String s = String.format(Locale.US, "%.1f", x100 / 100f);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }

    /** exposure compensation in thirds as +0.3, -1.0, ±0 */
    public static String ev(int thirds) {
        if (thirds == 0) return "\u00b10";
        return (thirds > 0 ? "+" : "-") + String.format(Locale.US, "%.1f", Math.abs(thirds) / 3f);
    }
}
