package org.openpmca.bracketlab;

import java.util.Locale;

/** A bracket: how many frames, how far apart, in what order, after what delay. No Android here. */
public final class Bracket {
    public static final int[] FRAMES = {3, 5, 7, 9};
    /** steps in thirds of a stop */
    public static final int[] STEPS = {1, 2, 3, 4, 5, 6, 9};
    public static final String[] ORDERS = {"0 \u2212 +", "\u2212 0 +", "+ 0 \u2212"};
    public static final int[] TIMERS = {0, 2, 5, 10};
    /** exposure compensation in P, A or S; or shutter speed in M */
    public static final String[] METHODS = {"EV", "Shutter"};
    public static final int EV = 0, SHUTTER = 1;

    public static final int SETTING_FRAMES = 0, SETTING_STEP = 1, SETTING_ORDER = 2, SETTING_TIMER = 3, SETTING_METHOD = 4;
    public static final String[] SETTINGS = {"Frames", "Step", "Order", "Timer", "Method"};

    public int frames = 1, step = 2, order, timer, method;

    public int frameCount() { return FRAMES[frames]; }

    public int stepThirds() { return STEPS[step]; }

    /** furthest frame from the middle, in thirds */
    public int span() { return (frameCount() - 1) / 2 * stepThirds(); }

    /** each frame's offset from the metered exposure, in thirds, in shooting order; positive is brighter */
    public int[] offsets() {
        int n = frameCount(), s = stepThirds(), half = n / 2;
        int[] out = new int[n];
        if (order == 0) {
            out[0] = 0;
            for (int i = 1; i <= half; i++) { out[2 * i - 1] = -i * s; out[2 * i] = i * s; }
        } else {
            for (int i = 0; i < n; i++) out[i] = (i - half) * s * (order == 1 ? 1 : -1);
        }
        return out;
    }

    /** the offsets from darkest to brightest, as drawn */
    public int[] sorted() {
        int n = frameCount(), s = stepThirds(), half = n / 2;
        int[] out = new int[n];
        for (int i = 0; i < n; i++) out[i] = (i - half) * s;
        return out;
    }

    /** turns one setting by a step, wrapping round */
    public void change(int setting, int by) {
        switch (setting) {
            case SETTING_FRAMES: frames = wrap(frames + by, FRAMES.length); break;
            case SETTING_STEP: step = wrap(step + by, STEPS.length); break;
            case SETTING_ORDER: order = wrap(order + by, ORDERS.length); break;
            case SETTING_TIMER: timer = wrap(timer + by, TIMERS.length); break;
            case SETTING_METHOD: method = wrap(method + by, METHODS.length); break;
        }
    }

    public String value(int setting) {
        switch (setting) {
            case SETTING_FRAMES: return String.valueOf(frameCount());
            case SETTING_STEP: return stops(stepThirds()) + " EV";
            case SETTING_ORDER: return ORDERS[order];
            case SETTING_TIMER: return TIMERS[timer] == 0 ? "Off" : TIMERS[timer] + " s";
            default: return METHODS[method];
        }
    }

    /** whether the outer frames fit in the camera's exposure compensation, given in thirds either side */
    public boolean fits(int range) { return method == SHUTTER || span() <= range; }

    /** thirds as stops: 0.3, 1, 1.7 */
    public static String stops(int thirds) {
        int a = Math.abs(thirds);
        String s = a % 3 == 0 ? String.valueOf(a / 3) : String.format(Locale.US, "%.1f", a / 3f);
        return s;
    }

    /** thirds as a signed offset: −1.3, 0, +2 */
    public static String signed(int thirds) {
        return thirds == 0 ? "0" : (thirds > 0 ? "+" : "\u2212") + stops(thirds);
    }

    public String save() { return frames + "," + step + "," + order + "," + timer + "," + method; }

    public static Bracket load(String saved) {
        Bracket b = new Bracket();
        try {
            String[] p = saved.split(",");
            b.frames = wrap(Integer.parseInt(p[0]), FRAMES.length);
            b.step = wrap(Integer.parseInt(p[1]), STEPS.length);
            b.order = wrap(Integer.parseInt(p[2]), ORDERS.length);
            b.timer = wrap(Integer.parseInt(p[3]), TIMERS.length);
            b.method = wrap(Integer.parseInt(p[4]), METHODS.length);
        } catch (RuntimeException e) { return new Bracket(); }
        return b;
    }

    private static int wrap(int i, int n) { return ((i % n) + n) % n; }
}
