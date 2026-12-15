package org.openpmca.bracketlab;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.Shader;

/**
 * The whole interface over the live view: the frames of the bracket drawn from dark to bright, the
 * settings under them, and the run. Coordinates are square pixels on a screen 480 high. Time comes
 * in from outside, so every frame of every animation can be drawn on a desktop.
 */
final class Brackets {
    static final int SETUP = 0, COUNTDOWN = 1, RUNNING = 2, DONE = 3;
    static final int H = 480;
    static final long CHANGE_MS = 240, DONE_MS = 1600, POP_MS = 360;

    static final int INK = 0xff0f0d14, PANEL = 0xff1b1824, CREAM = 0xfff4f1fa, DIM = 0xff8f88a3,
            VIOLET = 0xffb18cff, MINT = 0xff57e3b2, CORAL = 0xffff6b6b;

    Bracket bracket = new Bracket();
    int setting;
    int state = SETUP;
    long since;
    /** frames taken in the current run, and when the last one was */
    int taken;
    long takenAt = -10000;
    /** the camera's exposure compensation, in thirds either side */
    int range = 9;
    String error;
    int width = 854;

    private final float[] tileX = new float[9];
    private final float[] tileIn = new float[9];
    private long drawnAt, changedAt = -10000;
    private String oldValue = "";
    private int changedSetting = -1;
    private final Ink ink = new Ink();
    private Shader shade;

    // ------------------------------------------------------------------ input

    private void go(int to, long now) { state = to; since = now; }

    void left(long now) { if (state == SETUP) setting = Math.max(0, setting - 1); }

    void right(long now) { if (state == SETUP) setting = Math.min(Bracket.SETTINGS.length - 1, setting + 1); }

    /** up, down or a dial: the chosen setting */
    void change(int by, long now) {
        if (state != SETUP) return;
        oldValue = bracket.value(setting);
        changedSetting = setting;
        changedAt = now;
        bracket.change(setting, by);
    }

    /** the shutter or centre: start, through the timer when one is set */
    boolean start(long now) {
        if (state != SETUP || !bracket.fits(range)) return false;
        taken = 0;
        go(Bracket.TIMERS[bracket.timer] > 0 ? COUNTDOWN : RUNNING, now);
        return true;
    }

    /** MENU: stops a run; false when idle and the app should close */
    boolean back(long now) {
        if (state == SETUP) return false;
        go(SETUP, now);
        return true;
    }

    /** a frame of the run was taken */
    void took(long now) {
        if (state != RUNNING) return;
        taken++;
        takenAt = now;
        if (taken >= bracket.frameCount()) go(DONE, now);
    }

    /** the frame to shoot next, as an offset in thirds; only meaningful while running */
    int next() { return bracket.offsets()[Math.min(taken, bracket.frameCount() - 1)]; }

    void tick(long now) {
        if (state == COUNTDOWN && now - since >= Bracket.TIMERS[bracket.timer] * 1000L) go(RUNNING, now);
        else if (state == DONE && now - since >= DONE_MS) go(SETUP, now);
    }

    // ------------------------------------------------------------------ drawing

    boolean draw(Canvas c, long now) {
        tick(now);
        long dt = Math.min(100, Math.max(0, now - drawnAt));
        drawnAt = now;
        c.drawColor(0, PorterDuff.Mode.CLEAR);
        boolean moving = false;

        if (shade == null) shade = new LinearGradient(0, 230, 0, 330, 0x000f0d14, 0xf20f0d14, Shader.TileMode.CLAMP);
        ink.paint.setShader(shade);
        ink.paint.setStyle(Paint.Style.FILL);
        c.drawRect(0, 230, width, 330, ink.paint);
        ink.paint.setShader(null);
        ink.fill(c, 0, 330, width, H, 0xf20f0d14);

        moving |= span(c);
        moving |= tiles(c, now, dt);
        float k = Ink.out((now - since) / 260f);
        float chipsShown = state == SETUP ? k : 1 - k;
        if (chipsShown > 0) moving |= chips(c, now, chipsShown);
        if (state != SETUP) moving |= progress(c, now, k);
        if (state == COUNTDOWN) moving |= countdown(c, now);
        if (state == DONE) moving |= done(c, now);
        if (k < 1) moving = true;
        if (error != null) {
            ink.fill(c, 0, 0, width, 36, 0xe0a02820);
            ink.text(c, error, width / 2f, 24, 16, CREAM, Paint.Align.CENTER, Ink.BOLD);
        }
        return moving;
    }

    /** the span of the bracket, top left, red when the camera cannot reach it */
    private boolean span(Canvas c) {
        boolean fits = bracket.fits(range);
        int s = bracket.span();
        String text = fits ? Bracket.signed(-s) + " \u2026 " + Bracket.signed(s) + " EV"
                : "Beyond \u00b1" + Bracket.stops(range) + " EV \u2014 use Shutter in M";
        float w = ink.width(text, 16, Ink.BOLD) + 44;
        ink.round(c, 14, 14, 14 + w, 48, 17, 0xd90f0d14);
        ink.dot(c, 32, 31, 5, fits ? MINT : CORAL);
        ink.text(c, text, 46, 37, 16, CREAM, Paint.Align.LEFT, Ink.BOLD);
        return false;
    }

    private boolean tiles(Canvas c, long now, long dt) {
        int[] offsets = bracket.sorted();
        int[] order = bracket.offsets();
        int n = offsets.length;
        float gap = 12, tw = Math.min(118, (width - 60 - gap * (n - 1)) / n), th = tw * 2 / 3;
        float total = n * tw + (n - 1) * gap, left = (width - total) / 2;
        float top = 300 - th / 2 + 8;
        boolean moving = false;
        for (int i = 0; i < 9; i++) {
            float target = i < n ? left + i * (tw + gap) : width / 2f - tw / 2;
            if (tileIn[i] == 0 && i < n) tileX[i] = width / 2f - tw / 2;
            tileX[i] = Ink.follow(tileX[i], target, dt, 70);
            tileIn[i] = Ink.follow(tileIn[i], i < n ? 1 : 0, dt, 60);
            moving |= tileX[i] != target || tileIn[i] != (i < n ? 1 : 0);
        }
        for (int i = 0; i < 9; i++) {
            if (tileIn[i] <= 0.01f) continue;
            int offset = i < n ? offsets[i] : 0;
            int shotAt = indexOf(order, offset);
            boolean done = state != SETUP && shotAt < taken;
            boolean current = (state == RUNNING || state == COUNTDOWN) && shotAt == taken;
            float lift = current ? 10 + 3 * (float) Math.sin(now / 180.0) : 0;
            if (current) moving = true;
            float s = 0.7f + 0.3f * tileIn[i];
            float cx = tileX[i] + tw / 2, cy = top + th / 2 - lift;
            c.save();
            c.translate(cx, cy);
            c.scale(s, s);
            float a = tileIn[i] * (state != SETUP && !done && !current ? 0.5f : 1);
            if (current) ink.outline(c, -tw / 2 - 5, -th / 2 - 5, tw / 2 + 5, th / 2 + 5, 13, Ink.alpha(VIOLET, a), 3);
            tile(c, -tw / 2, -th / 2, tw / 2, th / 2, offset, a);
            if (offset == 0) ink.outline(c, -tw / 2, -th / 2, tw / 2, th / 2, 9, Ink.alpha(CREAM, a * 0.7f), 2);
            if (done) {
                float pop = Ink.bounce((now - takenAt) / (float) POP_MS);
                if (shotAt < taken - 1) pop = 1;
                else if (pop < 1) moving = true;
                check(c, tw / 2 - 12, -th / 2 + 12, 12 * pop);
            }
            c.restore();
            ink.text(c, Bracket.signed(offset), cx, top + th + 30, 15, Ink.alpha(offset == 0 ? CREAM : DIM, tileIn[i]),
                    Paint.Align.CENTER, Ink.BOLD);
        }
        return moving;
    }

    private static int indexOf(int[] a, int v) {
        for (int i = 0; i < a.length; i++) if (a[i] == v) return i;
        return 0;
    }

    /** a little landscape exposed by the offset: darker to the left, brighter to the right */
    private void tile(Canvas c, float l, float t, float r, float b, int offset, float a) {
        float f = (float) Math.pow(2, offset / 3.0);
        float w = r - l, h = b - t;
        ink.round(c, l, t, r, b, 9, Ink.alpha(expose(0xff6f9fd8, f), a));
        ink.dot(c, l + w * 0.74f, t + h * 0.3f, h * 0.13f, Ink.alpha(expose(0xfffff1c8, f), a));
        ink.path.reset();
        ink.path.moveTo(l, t + h * 0.78f);
        ink.path.lineTo(l + w * 0.3f, t + h * 0.38f);
        ink.path.lineTo(l + w * 0.5f, t + h * 0.6f);
        ink.path.lineTo(l + w * 0.66f, t + h * 0.46f);
        ink.path.lineTo(r, t + h * 0.8f);
        ink.path.lineTo(r, b - 9);
        ink.path.lineTo(l, b - 9);
        ink.path.close();
        ink.shape(c, Ink.alpha(expose(0xff4f7a55, f), a));
        ink.round(c, l, b - 18, r, b, 9, Ink.alpha(expose(0xff3a5a3e, f), a));
    }

    /** a colour as it would come out of the camera this many times brighter, clipping at white */
    static int expose(int colour, float f) {
        int out = 0xff000000;
        for (int shift = 0; shift < 24; shift += 8) {
            float v = (colour >>> shift & 0xff) / 255f;
            float lin = (float) Math.pow(v, 2.2) * f;
            out |= Math.round(255 * (float) Math.pow(Math.min(1, lin), 1 / 2.2)) << shift;
        }
        return out;
    }

    private void check(Canvas c, float x, float y, float r) {
        if (r <= 0) return;
        ink.dot(c, x, y, r, MINT);
        ink.path.reset();
        ink.path.moveTo(x - r * 0.45f, y);
        ink.path.lineTo(x - r * 0.1f, y + r * 0.38f);
        ink.path.lineTo(x + r * 0.48f, y - r * 0.35f);
        ink.trace(c, INK, Math.max(1, r * 0.22f));
    }

    /** the settings in a row; the chosen one outlined, a changed value rolling in from below */
    private boolean chips(Canvas c, long now, float shown) {
        int n = Bracket.SETTINGS.length;
        float gap = 10, cw = Math.min(140, (width - 40 - gap * (n - 1)) / n), ch = 54;
        float left = (width - n * cw - (n - 1) * gap) / 2, top = 410 + (1 - shown) * 20;
        boolean moving = false;
        for (int i = 0; i < n; i++) {
            float l = left + i * (cw + gap);
            boolean on = i == setting;
            ink.round(c, l, top, l + cw, top + ch, 14, Ink.alpha(on ? 0xff2a2338 : PANEL, shown));
            if (on) ink.outline(c, l, top, l + cw, top + ch, 14, Ink.alpha(VIOLET, shown), 2);
            ink.text(c, Bracket.SETTINGS[i].toUpperCase(java.util.Locale.US), l + cw / 2, top + 19, 10,
                    Ink.alpha(on ? VIOLET : DIM, shown), Paint.Align.CENTER, Ink.BOLD);
            String value = bracket.value(i);
            float k = i == changedSetting ? Ink.out((now - changedAt) / (float) CHANGE_MS) : 1;
            moving |= k < 1;
            c.save();
            c.clipRect(l, top + 22, l + cw, top + ch - 4);
            if (k < 1) ink.text(c, oldValue, l + cw / 2, top + 44 - k * 22, 19, Ink.alpha(CREAM, shown * (1 - k)), Paint.Align.CENTER, Ink.BOLD);
            ink.text(c, value, l + cw / 2, top + 44 + (1 - k) * 22, 19, Ink.alpha(CREAM, shown), Paint.Align.CENTER, Ink.BOLD);
            c.restore();
        }
        return moving;
    }

    /** frame m of n and a bar, in place of the settings while running */
    private boolean progress(Canvas c, long now, float k) {
        int n = bracket.frameCount();
        float a = state == SETUP ? 1 - k : k;
        String text = state == COUNTDOWN ? "Hands off" : state == DONE ? n + " frames" : "Frame " + Math.min(n, taken + 1) + " of " + n;
        ink.text(c, text, width / 2f, 440, 22, Ink.alpha(CREAM, a), Paint.Align.CENTER, Ink.BOLD);
        float bw = Math.min(360, width - 80), l = (width - bw) / 2;
        ink.round(c, l, 456, l + bw, 460, 2, Ink.alpha(0xff2a2338, a));
        float done = taken / (float) n;
        ink.round(c, l, 456, l + bw * done, 460, 2, Ink.alpha(state == DONE ? MINT : VIOLET, a));
        return false;
    }

    /** a ring that empties once a second around the seconds left */
    private boolean countdown(Canvas c, long now) {
        long age = now - since, total = Bracket.TIMERS[bracket.timer] * 1000L;
        long left = total - age;
        int seconds = (int) Math.ceil(left / 1000.0);
        float within = (left % 1000) / 1000f;
        float cx = width / 2f, cy = 150;
        ink.dot(c, cx, cy, 64, 0xcc0f0d14);
        ink.rect.set(cx - 56, cy - 56, cx + 56, cy + 56);
        c.drawArc(ink.rect, -90, 360 * within, false, ink.line(VIOLET, 6));
        float pop = Ink.bounce(1 - within + 0.0001f);
        c.save();
        c.translate(cx, cy + 20);
        c.scale(0.8f + 0.2f * Math.min(1, pop * 3), 0.8f + 0.2f * Math.min(1, pop * 3));
        ink.text(c, String.valueOf(Math.max(1, seconds)), 0, 0, 58, CREAM, Paint.Align.CENTER, Ink.BOLD);
        c.restore();
        return true;
    }

    private boolean done(Canvas c, long now) {
        float k = Ink.bounce((now - since) / 420f);
        float out = 1 - Ink.ease((now - since - DONE_MS + 300) / 300f);
        float a = Math.min(Ink.clamp(k * 2), out);
        float cx = width / 2f, cy = 150;
        ink.dot(c, cx, cy, 58 * Math.max(0.01f, k), Ink.alpha(0xcc0f0d14, a));
        check(c, cx, cy, 36 * Math.max(0.01f, k) * a);
        return true;
    }
}
