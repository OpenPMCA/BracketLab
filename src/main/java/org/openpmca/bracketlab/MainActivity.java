package org.openpmca.bracketlab;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.hardware.Camera;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.FrameLayout;

/**
 * Connects the keys and the camera to {@link Brackets}, and runs a bracket: set a frame's exposure,
 * wait for the camera to take it, take the picture, wait for the shutter, and on to the next.
 */
public class MainActivity extends Activity implements SurfaceHolder.Callback {
    private static final String TAG = "BracketLab";
    private static final int SETTLE_MS = 250, CONFIRM_MS = 1200, SPARE_MS = 6000;

    private final Brackets ui = new Brackets();
    private final Handler main = new Handler();
    private Sony sony;
    private View view;
    private SurfaceView live;
    private boolean surfaceReady, shutterHeld;
    private float aspect;
    private int state = Brackets.SETUP;
    /** what the camera reports */
    private volatile int shutterN, shutterD;
    /** the run: the metered starting point, the step of exposure compensation, and what is in flight */
    private int baseEv, baseShutter = -1, wantShutter = -1;
    private float evStep = 1 / 3f;
    private boolean exposing;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        sony = new Sony(getPreferences(MODE_PRIVATE));
        ui.bracket = Bracket.load(getPreferences(MODE_PRIVATE).getString("bracket", ""));
        FrameLayout root = new FrameLayout(this);
        live = new SurfaceView(this);
        live.getHolder().setType(SurfaceHolder.SURFACE_TYPE_PUSH_BUFFERS);
        live.getHolder().addCallback(this);
        root.addView(live);
        view = new BracketView(this);
        root.addView(view);
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        aspect = Sony.displayAspect();
        Sony.announce(this, getClass());
        openCamera();
        view.invalidate();
    }

    @Override
    protected void onPause() {
        stop();
        main.removeCallbacksAndMessages(null);
        getPreferences(MODE_PRIVATE).edit().putString("bracket", ui.bracket.save()).commit();
        sony.close();
        super.onPause();
    }

    private void openCamera() {
        if (sony.isOpen()) return;
        try {
            sony.open();
            sony.listen("ShutterListener", new Sony.Heard() {
                public void heard(String m, Object[] a) {
                    if (!"onShutter".equals(m)) return;
                    final boolean ok = (Integer) a[0] == 0;
                    main.post(new Runnable() { public void run() { shutter(ok); } });
                }
            });
            sony.listen("ShutterSpeedChangeListener", new Sony.Heard() {
                public void heard(String m, Object[] a) {
                    try {
                        shutterN = a[0].getClass().getField("currentShutterSpeed_n").getInt(a[0]);
                        shutterD = a[0].getClass().getField("currentShutterSpeed_d").getInt(a[0]);
                    } catch (Exception e) { Log.w(TAG, "shutter speed", e); }
                    main.post(new Runnable() { public void run() { if (wantShutter >= 0 && current() == wantShutter) fire(); } });
                }
            });
            Camera.Parameters p = sony.camera.getParameters();
            evStep = p.getExposureCompensationStep() > 0 ? p.getExposureCompensationStep() : 1 / 3f;
            ui.range = Math.round(p.getMaxExposureCompensation() * evStep * 3);
            ui.error = null;
            startPreview();
        } catch (Throwable t) {
            Log.e(TAG, "camera did not open", t);
            ui.error = "Camera unavailable";
        }
    }

    private void startPreview() {
        if (!surfaceReady || !sony.isOpen()) return;
        try {
            sony.preview(live.getHolder());
        } catch (Exception e) {
            Log.w(TAG, "preview", e);
            main.postDelayed(new Runnable() { public void run() { startPreview(); } }, 250);
        }
    }

    public void surfaceCreated(SurfaceHolder holder) { surfaceReady = true; startPreview(); }
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {}
    public void surfaceDestroyed(SurfaceHolder holder) { surfaceReady = false; }

    private int current() { return shutterD == 0 ? -1 : Exposure.index(Exposure.seconds(shutterN, shutterD)); }

    // ------------------------------------------------------------------ the run

    /** follows the screen: a run starts when it starts running, and stops when it leaves */
    private void sync() {
        if (ui.state == state) return;
        int from = state;
        state = ui.state;
        if (state == Brackets.RUNNING && sony.isOpen()) begin();
        else if (from == Brackets.RUNNING || from == Brackets.COUNTDOWN) stop();
    }

    private void begin() {
        sony.reviewOff();
        baseEv = sony.camera.getParameters().getExposureCompensation();
        baseShutter = -1;
        if (ui.bracket.method == Bracket.SHUTTER) {
            sony.set("scene-mode", "manual-exposure");
            baseShutter = current();
            if (baseShutter < 0) { fail("Shutter speed unknown"); return; }
        }
        frame();
    }

    /** puts the next frame's exposure on the camera; it fires when the camera has it */
    private void frame() {
        if (ui.state != Brackets.RUNNING) return;
        int offset = ui.next();
        if (baseShutter < 0) {
            int ev = baseEv + Math.round(offset / 3f / evStep);
            sony.set("exposure-compensation", String.valueOf(ev));
            main.postDelayed(fireNow, SETTLE_MS);
        } else {
            wantShutter = Math.max(0, Math.min(Exposure.SPEEDS.length - 1, baseShutter + offset));   // brighter is slower
            int by = wantShutter - current();
            if (by == 0) { fire(); return; }
            sony.nudge("adjustShutterSpeed", -by);                          // Sony: positive is faster
            main.postDelayed(fireNow, CONFIRM_MS);                          // fire anyway if no change is reported
        }
    }

    private final Runnable fireNow = new Runnable() { public void run() { fire(); } };

    private void fire() {
        main.removeCallbacks(fireNow);
        wantShutter = -1;
        if (ui.state != Brackets.RUNNING || exposing) return;
        exposing = true;
        if (!sony.burst()) { fail("Shutter refused"); return; }
        float seconds = Math.max(0, Exposure.seconds(shutterN, shutterD));
        main.postDelayed(stuck, (long) (seconds * 1000) + SPARE_MS);
    }

    private final Runnable stuck = new Runnable() { public void run() { fail("Camera did not answer"); } };

    private void shutter(boolean ok) {
        main.removeCallbacks(stuck);
        if (exposing || !shutterHeld) sony.shutterDone();
        if (!exposing) return;                             // a picture the photographer took
        exposing = false;
        if (!ok) { fail("Frame failed"); return; }
        ui.took(SystemClock.uptimeMillis());
        state = ui.state;
        if (ui.state == Brackets.RUNNING) frame();
        else stop();
        view.invalidate();
    }

    /** back to the metered exposure, however the run ended */
    private void stop() {
        main.removeCallbacks(fireNow);
        main.removeCallbacks(stuck);
        wantShutter = -1;
        exposing = false;
        if (!sony.isOpen()) return;
        if (baseShutter >= 0 && current() >= 0 && current() != baseShutter) sony.nudge("adjustShutterSpeed", current() - baseShutter);
        else if (baseShutter < 0) sony.set("exposure-compensation", String.valueOf(baseEv));
        baseShutter = -1;
        sony.reviewBack();
    }

    private void fail(String why) {
        Log.w(TAG, why);
        ui.error = why;
        ui.back(SystemClock.uptimeMillis());
        state = ui.state;
        stop();
        main.postDelayed(new Runnable() { public void run() { ui.error = null; view.invalidate(); } }, 2500);
        view.invalidate();
    }

    // ------------------------------------------------------------------ screen and keys

    private final class BracketView extends View {
        BracketView(Context context) { super(context); }

        @Override
        protected void onDraw(Canvas canvas) {
            float shape = aspect > 0 ? aspect : getWidth() / (float) getHeight();
            ui.width = Math.round(Brackets.H * shape);
            canvas.save();
            canvas.scale(getWidth() / (float) ui.width, getHeight() / (float) Brackets.H);
            boolean moving = ui.draw(canvas, SystemClock.uptimeMillis());
            canvas.restore();
            if (ui.state != state) main.post(new Runnable() { public void run() { sync(); } });
            if (moving) invalidate();
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        long now = SystemClock.uptimeMillis();
        boolean repeat = event.getRepeatCount() > 0;
        int code = event.getScanCode();
        int dial = Sony.dial(code);
        if (dial != 0) ui.change(dial, now);
        else switch (code) {
            case Sony.LEFT: ui.left(now); break;
            case Sony.RIGHT: ui.right(now); break;
            case Sony.UP: ui.change(1, now); break;
            case Sony.DOWN: ui.change(-1, now); break;
            case Sony.CENTRE: if (!repeat && sony.isOpen()) ui.start(now); break;
            case Sony.MENU: case Sony.SK1: case Sony.TRASH: case Sony.SK2:
                if (!repeat && !exposing && !ui.back(now)) finish();
                break;
            case Sony.HALF: if (!repeat && ui.state == Brackets.SETUP && sony.isOpen()) sony.focus(); break;
            case Sony.FULL:
                if (!repeat && sony.isOpen()) {
                    shutterHeld = true;
                    ui.start(now);
                }
                break;
            default: return super.onKeyDown(keyCode, event);
        }
        sync();
        view.invalidate();
        return true;
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        int code = event.getScanCode();
        switch (code) {
            case Sony.HALF: if (ui.state == Brackets.SETUP && sony.isOpen()) sony.unfocus(); return true;
            case Sony.FULL:
                shutterHeld = false;
                if (sony.isOpen() && !exposing) sony.shutterDone();
                return true;
            case Sony.LEFT: case Sony.RIGHT: case Sony.UP: case Sony.DOWN: case Sony.CENTRE: case Sony.MENU:
            case Sony.SK1: case Sony.TRASH: case Sony.SK2: case Sony.PLAY:
                return true;
            default: return Sony.dial(code) != 0 || super.onKeyUp(keyCode, event);
        }
    }

    @Override
    public void onBackPressed() {
        if (!ui.back(SystemClock.uptimeMillis())) finish();
        else { sync(); view.invalidate(); }
    }
}
