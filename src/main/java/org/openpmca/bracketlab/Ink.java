package org.openpmca.bracketlab;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;

/** Small drawing helpers shared by the screens, and the easing curves every animation runs on. */
final class Ink {
    static final Typeface BOLD = Typeface.DEFAULT_BOLD, PLAIN = Typeface.DEFAULT, MONO = Typeface.MONOSPACE;

    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint image = new Paint(Paint.FILTER_BITMAP_FLAG);
    final RectF rect = new RectF();
    private final Rect src = new Rect();
    final Path path = new Path();

    Paint solid(int colour) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(colour);
        return paint;
    }

    Paint line(int colour, float width) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(colour);
        return paint;
    }

    void fill(Canvas c, float l, float t, float r, float b, int colour) { c.drawRect(l, t, r, b, solid(colour)); }

    void round(Canvas c, float l, float t, float r, float b, float radius, int colour) {
        rect.set(l, t, r, b);
        c.drawRoundRect(rect, radius, radius, solid(colour));
    }

    void outline(Canvas c, float l, float t, float r, float b, float radius, int colour, float width) {
        rect.set(l, t, r, b);
        c.drawRoundRect(rect, radius, radius, line(colour, width));
    }

    void dot(Canvas c, float x, float y, float radius, int colour) { c.drawCircle(x, y, radius, solid(colour)); }

    void ring(Canvas c, float x, float y, float radius, int colour, float width) { c.drawCircle(x, y, radius, line(colour, width)); }

    void stroke(Canvas c, float x1, float y1, float x2, float y2, int colour, float width) {
        c.drawLine(x1, y1, x2, y2, line(colour, width));
    }

    void shape(Canvas c, int colour) { c.drawPath(path, solid(colour)); }

    void trace(Canvas c, int colour, float width) { c.drawPath(path, line(colour, width)); }

    void text(Canvas c, String s, float x, float y, float size, int colour, Paint.Align align, Typeface face) {
        solid(colour);
        paint.setTextSize(size);
        paint.setTextAlign(align);
        paint.setTypeface(face);
        c.drawText(s, x, y, paint);
    }

    float width(String s, float size, Typeface face) {
        paint.setTextSize(size);
        paint.setTypeface(face);
        return paint.measureText(s);
    }

    /** a rounded label sized to its text, centred on x; returns its width */
    float pill(Canvas c, String s, float x, float y, float size, int back, int fore) {
        float w = width(s, size, BOLD) + size * 1.4f;
        round(c, x - w / 2, y - size * 1.05f, x + w / 2, y + size * 0.55f, size, back);
        text(c, s, x, y, size, fore, Paint.Align.CENTER, BOLD);
        return w;
    }

    void blit(Canvas c, Bitmap bitmap, float l, float t, float r, float b) {
        src.set(0, 0, bitmap.getWidth(), bitmap.getHeight());
        rect.set(l, t, r, b);
        c.drawBitmap(bitmap, src, rect, image);
    }

    /** the whole picture inside the box, keeping its shape */
    void fit(Canvas c, Bitmap bitmap, float l, float t, float r, float b) {
        float s = Math.min((r - l) / bitmap.getWidth(), (b - t) / bitmap.getHeight());
        float w = bitmap.getWidth() * s, h = bitmap.getHeight() * s;
        float x = (l + r - w) / 2, y = (t + b - h) / 2;
        blit(c, bitmap, x, y, x + w, y + h);
    }

    /** the box filled by the middle of the picture, keeping its shape */
    void cover(Canvas c, Bitmap bitmap, float l, float t, float r, float b) {
        float s = Math.max((r - l) / bitmap.getWidth(), (b - t) / bitmap.getHeight());
        int w = Math.round((r - l) / s), h = Math.round((b - t) / s);
        int x = (bitmap.getWidth() - w) / 2, y = (bitmap.getHeight() - h) / 2;
        src.set(Math.max(0, x), Math.max(0, y), Math.min(bitmap.getWidth(), x + w), Math.min(bitmap.getHeight(), y + h));
        rect.set(l, t, r, b);
        c.drawBitmap(bitmap, src, rect, image);
    }

    static int alpha(int colour, float a) {
        int full = colour >>> 24;
        return (colour & 0xffffff) | (int) (full * clamp(a)) << 24;
    }

    /** from colour a to colour b */
    static int mix(int a, int b, float t) {
        t = clamp(t);
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int x = a >>> shift & 0xff, y = b >>> shift & 0xff;
            out |= Math.round(x + (y - x) * t) << shift;
        }
        return out;
    }

    static float clamp(float t) { return t < 0 ? 0 : t > 1 ? 1 : t; }

    /** slow out of the start and into the end */
    static float ease(float t) {
        if (t <= 0) return 0;
        if (t >= 1) return 1;
        return t * t * (3 - 2 * t);
    }

    /** fast out, slow in */
    static float out(float t) {
        t = clamp(t);
        float u = 1 - t;
        return 1 - u * u * u;
    }

    /** overshoots a little and settles */
    static float bounce(float t) {
        if (t <= 0) return 0;
        if (t >= 1) return 1;
        float u = t - 1;
        return u * u * (2.4f * u + 1.4f) + 1;
    }

    /** a step of a critically damped follow: where value is after dt milliseconds chasing target */
    static float follow(float value, float target, long dt, float ms) {
        float next = value + (target - value) * (1 - (float) Math.exp(-dt / ms));
        return Math.abs(target - next) < 0.002f ? target : next;
    }
}
