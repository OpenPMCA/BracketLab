package org.openpmca.bracketlab;

import android.content.SharedPreferences;
import android.hardware.Camera;
import android.util.Log;
import android.view.SurfaceHolder;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

/**
 * Sony's camera, reached by reflection so no Sony classes are needed to build. Every parameter the
 * app changes is put back on close, and the starting values are kept in preferences so a crash is
 * undone at the next start. Call from the main thread only.
 */
final class Sony {
    static final String TAG = "OpenPMCA", CX = "com.sony.scalar.hardware.CameraEx", SAVED = "restore:";

    /** what a Sony listener reports: the method's name and its arguments */
    interface Heard { void heard(String method, Object[] args); }

    private final SharedPreferences prefs;
    Object cameraEx;
    Camera camera;

    Sony(SharedPreferences prefs) { this.prefs = prefs; }

    boolean isOpen() { return camera != null; }

    void open() throws Exception {
        Class<?> cx = Class.forName(CX);
        cameraEx = cx.getMethod("open", int.class, Class.forName(CX + "$OpenOptions")).invoke(null, 0, null);
        camera = (Camera) call("getNormalCamera");
        restore();                                     // left over from a run that did not close
    }

    void preview(SurfaceHolder holder) throws Exception {
        camera.setPreviewDisplay(holder);
        camera.startPreview();
    }

    /** sets the listener of the given Sony interface; false when this body does not have it */
    boolean listen(String name, final Heard to) {
        try {
            Class<?> type = Class.forName(CX + "$" + name);
            Object proxy = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, new InvocationHandler() {
                public Object invoke(Object self, Method method, Object[] args) {
                    String m = method.getName();
                    if ("hashCode".equals(m)) return System.identityHashCode(self);
                    if ("equals".equals(m)) return self == args[0];
                    if ("toString".equals(m)) return "listener";
                    try { to.heard(m, args); } catch (RuntimeException e) { Log.w(TAG, "listener " + m, e); }
                    return null;
                }
            });
            cameraEx.getClass().getMethod("set" + name, type).invoke(cameraEx, proxy);
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "no " + name, t);
            return false;
        }
    }

    /** each setter of Sony's ParametersModifier given by name, with its one value, in a single change */
    boolean modify(Object... nameThenValue) {
        Map<String, String> before = split(camera.getParameters().flatten());
        try { return change(nameThenValue); } finally { remember(before); }
    }

    private boolean change(Object... nameThenValue) {
        Camera.Parameters p = camera.getParameters();
        boolean all = true;
        try {
            Object m = modifier(p);
            for (int i = 0; i < nameThenValue.length; i += 2)
                all &= apply(m, (String) nameThenValue[i], nameThenValue[i + 1]);
            camera.setParameters(p);
            return all;
        } catch (Throwable t) {                        // one at a time, so one refusal does not lose the rest
            Log.w(TAG, "modify", t);
            all = false;
            for (int i = 0; i < nameThenValue.length; i += 2) {
                try {
                    Camera.Parameters one = camera.getParameters();
                    if (apply(modifier(one), (String) nameThenValue[i], nameThenValue[i + 1])) camera.setParameters(one);
                } catch (Throwable refused) { Log.w(TAG, "refused " + nameThenValue[i]); }
            }
            return all;
        }
    }

    /** a getter of Sony's ParametersModifier, or fallback when this body does not have it */
    Object read(String getter, Object fallback) {
        try {
            Object m = modifier(camera.getParameters());
            Object value = m.getClass().getMethod(getter).invoke(m);
            return value == null ? fallback : value;
        } catch (Throwable t) {
            return fallback;
        }
    }

    /** plain Android parameters, set together */
    void set(String... keyThenValue) {
        Map<String, String> before = split(camera.getParameters().flatten());
        put(keyThenValue);
        remember(before);
    }

    private void put(String... keyThenValue) {
        Camera.Parameters p = camera.getParameters();
        for (int i = 0; i < keyThenValue.length; i += 2) p.set(keyThenValue[i], keyThenValue[i + 1]);
        try {
            camera.setParameters(p);
        } catch (RuntimeException e) {
            for (int i = 0; i < keyThenValue.length; i += 2) {
                try {
                    Camera.Parameters one = camera.getParameters();
                    one.set(keyThenValue[i], keyThenValue[i + 1]);
                    camera.setParameters(one);
                } catch (RuntimeException refused) { Log.w(TAG, "refused " + keyThenValue[i]); }
            }
        }
    }

    String get(String key) {
        try { return camera.getParameters().get(key); } catch (RuntimeException e) { return null; }
    }

    private static boolean apply(Object modifier, String name, Object value) throws Exception {
        for (Method m : modifier.getClass().getMethods()) {
            if (!m.getName().equals(name) || m.getParameterTypes().length != 1) continue;
            Class<?> type = m.getParameterTypes()[0];
            boolean fits = type == int.class ? value instanceof Integer : type == boolean.class ? value instanceof Boolean
                    : type.isInstance(value);
            if (!fits) continue;
            m.invoke(modifier, value);
            return true;
        }
        Log.w(TAG, "no setter " + name);
        return false;
    }

    private Object modifier(Camera.Parameters p) throws Exception {
        return cameraEx.getClass().getMethod("createParametersModifier", Camera.Parameters.class).invoke(cameraEx, p);
    }

    Object call(String name) throws Exception { return cameraEx.getClass().getMethod(name).invoke(cameraEx); }

    /** a no-argument CameraEx method that may not exist on every body */
    boolean tryCall(String name) {
        try { call(name); return true; } catch (Throwable t) { Log.w(TAG, name, t); return false; }
    }

    boolean tryCall(String name, int value) {
        try {
            cameraEx.getClass().getMethod(name, int.class).invoke(cameraEx, value);
            return true;
        } catch (Throwable t) { Log.w(TAG, name, t); return false; }
    }

    /** a CameraEx step such as incrementAperture, remembered so it is put back on close */
    boolean nudge(String name) {
        Map<String, String> before = split(camera.getParameters().flatten());
        try { return tryCall(name); } finally { remember(before); }
    }

    boolean nudge(String name, int by) {
        Map<String, String> before = split(camera.getParameters().flatten());
        try { return tryCall(name, by); } finally { remember(before); }
    }

    private Object review;
    private int reviewWas = -1;

    /** no picture shown after each shot, until reviewBack */
    void reviewOff() {
        try {
            if (review == null) {
                review = Class.forName(CX + "$AutoPictureReviewControl").newInstance();
                cameraEx.getClass().getMethod("setAutoPictureReviewControl", review.getClass()).invoke(cameraEx, review);
            }
            if (reviewWas < 0) reviewWas = (Integer) review.getClass().getMethod("getPictureReviewTime").invoke(review);
            review.getClass().getMethod("setPictureReviewTime", int.class).invoke(review, 0);
        } catch (Throwable t) { Log.w(TAG, "review", t); }
    }

    void reviewBack() {
        if (review == null || reviewWas < 0) return;
        try { review.getClass().getMethod("setPictureReviewTime", int.class).invoke(review, reviewWas); }
        catch (Throwable t) { Log.w(TAG, "review back", t); }
        reviewWas = -1;
    }

    void focus() { try { camera.autoFocus(null); } catch (RuntimeException e) { Log.w(TAG, "focus", e); } }

    void unfocus() { try { camera.cancelAutoFocus(); } catch (RuntimeException e) { Log.w(TAG, "unfocus", e); } }

    /** a picture, as the shutter key would take it */
    boolean shoot() {
        try { camera.takePicture(null, null, null); return true; }
        catch (RuntimeException e) { Log.w(TAG, "shutter", e); return false; }
    }

    /** a picture taken by the app, one of a series */
    boolean burst() { return tryCall("burstableTakePicture"); }

    /** the shutter key is up: without this Sony's camera does not take the next picture */
    void shutterDone() { if (cameraEx != null) tryCall("cancelTakePicture"); }

    void close() {
        if (cameraEx == null) return;
        reviewBack();
        try { restore(); } catch (RuntimeException e) { Log.e(TAG, "settings not restored", e); }
        try { camera.stopPreview(); } catch (RuntimeException e) { Log.w(TAG, "stop", e); }
        tryCall("release");
        cameraEx = null;
        camera = null;
        review = null;
    }

    /** the first value of each parameter the app has changed, kept until it is put back */
    private void remember(Map<String, String> before) {
        try {
            Map<String, String> now = split(camera.getParameters().flatten());
            SharedPreferences.Editor keep = prefs.edit();
            for (Map.Entry<String, String> e : before.entrySet())
                if (!e.getValue().equals(now.get(e.getKey())) && !prefs.contains(SAVED + e.getKey()))
                    keep.putString(SAVED + e.getKey(), e.getValue());
            keep.commit();
        } catch (RuntimeException e) { Log.w(TAG, "remember", e); }
    }

    /** every parameter the app changed goes back, one at a time if they will not go together */
    void restore() {
        if (camera == null) return;
        Map<String, ?> all = prefs.getAll();
        java.util.List<String> pairs = new java.util.ArrayList<String>();
        for (Map.Entry<String, ?> e : all.entrySet())
            if (e.getKey().startsWith(SAVED)) { pairs.add(e.getKey().substring(SAVED.length())); pairs.add(String.valueOf(e.getValue())); }
        if (pairs.isEmpty()) return;
        put(pairs.toArray(new String[pairs.size()]));
        SharedPreferences.Editor gone = prefs.edit();
        for (int i = 0; i < pairs.size(); i += 2) gone.remove(SAVED + pairs.get(i));
        gone.commit();
    }

    static Map<String, String> split(String flat) {
        Map<String, String> out = new HashMap<String, String>();
        for (String pair : flat.split(";")) {
            int eq = pair.indexOf('=');
            if (eq > 0) out.put(pair.substring(0, eq), pair.substring(eq + 1));
        }
        return out;
    }

    // ------------------------------------------------------------------ the screen

    /** the panel's shape: its pixels are not square on every body; 0 when unknown */
    static float displayAspect() {
        try {
            Class<?> c = Class.forName("com.sony.scalar.hardware.avio.DisplayManager");
            Object manager = c.newInstance();
            Object device = c.getMethod("getActiveDevice").invoke(manager);
            Object info = c.getMethod("getDeviceInfo", String.class).invoke(manager, device);
            switch (info.getClass().getField("aspect").getInt(info)) {
                case 1: return 3f / 2;
                case 2: return 16f / 9;
                case 3: return 4f / 3;
                case 4: return 5f / 3;
                case 5: return 11f / 9;
                default: return 0;
            }
        } catch (Throwable notSony) {
            return 0;
        }
    }

    /** where on the panel the live view sits, in panel pixels {left, top, right, bottom}; null when unknown */
    static int[] videoRect() {
        try {
            Class<?> c = Class.forName("com.sony.scalar.hardware.avio.DisplayManager");
            Object r = c.getMethod("getDisplayedVideoRect").invoke(c.newInstance());
            Class<?> t = r.getClass();
            return new int[]{t.getField("pxLeft").getInt(r), t.getField("pxTop").getInt(r),
                    t.getField("pxRight").getInt(r), t.getField("pxBottom").getInt(r)};
        } catch (Throwable notSony) {
            return null;
        }
    }

    /** tells the camera this app is in front, as Sony's own apps do */
    static void announce(android.content.Context context, Class<?> activity) {
        android.content.Intent info = new android.content.Intent("com.android.server.DAConnectionManagerService.AppInfoReceive");
        info.putExtra("package_name", context.getPackageName());
        info.putExtra("class_name", activity.getName());
        context.sendBroadcast(info);
    }

    // Sony's key scan codes (com.sony.scalar.sysutil.ScalarInput)
    static final int UP = 103, DOWN = 108, LEFT = 105, RIGHT = 106, CENTRE = 232, MENU = 514, SK1 = 229,
            TRASH = 595, SK2 = 513, PLAY = 207, HALF = 516, FULL = 518;

    /** a dial or the wheel turned: -1, 1, or 0 when the code is not a dial */
    static int dial(int code) {
        switch (code) {
            case 523: case 526: case 529: case 634: return -1;
            case 522: case 525: case 528: case 635: return 1;
            default: return 0;
        }
    }
}
