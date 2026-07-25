package com.gyromouse.app;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.GestureDescription;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.os.Build;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

/**
 * Gyroscope virtual mouse for any Android 8.0+ phone whose touch screen is
 * broken but whose display still works:
 *  - Tilting the phone (relative to a calibrated neutral pose) drives the
 *    pointer velocity, with a dead zone; all parameters are density-scaled,
 *    so the feel is device-independent.
 *  - Volume up: short press = tap, long press = long-press.
 *  - Volume down: short press = re-center (pointer returns to screen center);
 *    hold + tilt = drag / swipe.
 *  - Flick left = Back, flick down = Home (thresholds adjustable or can be
 *    disabled in the app).
 *  - Handles display rotation by remapping the sensor coordinate system.
 *
 * Direction convention ("marble" model): think of the pointer as a marble on
 * the screen — it rolls toward whichever side the phone is tilted.
 */
public class GyroMouseService extends AccessibilityService implements SensorEventListener {

    private static final String TAG = "GyroMouse";

    /** Probed by the keep-alive watchdog to detect whether the service is alive. */
    private static volatile boolean running = false;

    public static boolean isRunning() {
        return running;
    }

    // ---- Baseline feel parameters (device-independent: effective value =
    //      dp x screen density x user sensitivity setting) ----
    private static final float DEAD_ZONE_RAD = 0.03f;   // ~1.7 deg; smaller tilts are ignored
    private static final float GAIN_DP = 2900f;         // velocity gain, dp/s per rad
    private static final float MAX_SPEED_DP = 950f;     // pointer speed cap, dp/s
    private static final int CURSOR_SIZE_DP = 44;       // pointer view side length, dp
    private static final long LONG_PRESS_KEY_MS = 450;  // volume-up hold time for a long-press
    private static final float DRAG_START_DP = 7f;      // movement needed to enter drag mode, dp
    private static final long DRAG_SEG_MS = 50;         // duration of each drag gesture segment

    // ---- Preferences (written by MainActivity, observed here and applied
    //      instantly; stored in device-protected storage so they are readable
    //      before the first unlock after boot) ----
    static final String PREFS_NAME = "gyromouse";
    static final String PREF_SENSITIVITY = "sensitivity";     // 0.3 - 3.0, default 1.0
    static final String PREF_FLICK_ENABLED = "flick_enabled"; // default true
    static final String PREF_FLICK_SCALE = "flick_scale";     // threshold multiplier 0.5 - 2.0, default 1.0

    // ---- Flick gestures. Default thresholds were derived from recorded
    //      real-gesture sensor data: left-flick peaks around +8..+16 rad/s on
    //      gyro Z, down-flick around -10..-17 rad/s on gyro X, while normal
    //      pointer use stays below ~5 rad/s on both axes. ----
    private static final float FLICK_BACK_Z = 6.0f;      // left flick: gyro z above this -> Back
    private static final float FLICK_HOME_X = -7.0f;     // down flick: gyro x below this -> Home
    private static final long FLICK_REFRACTORY_MS = 900; // ignore further flicks for this long
    private static final long FLICK_FREEZE_MS = 700;     // freeze the pointer so the flick doesn't fling it

    private WindowManager wm;
    private CursorView cursor;
    private WindowManager.LayoutParams lp;
    private SensorManager sensorManager;
    private Sensor rotationSensor;

    private int screenW, screenH;
    private float cx, cy;                 // pointer center position

    // Runtime parameters derived from screen density and user preferences
    private float density = 1f;
    private int cursorSizePx = 120;
    private float gainPx, maxSpeedPx, dragStartPx;
    private float sensitivity = 1f;
    private boolean flickEnabled = true;
    private float flickScale = 1f;
    private android.content.SharedPreferences prefs;
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener prefListener =
            (p, key) -> loadPrefs();

    // Display rotation (keeps tilt direction correct in landscape)
    private int lastRotation = -1;
    private final float[] rotMatRaw = new float[9];

    // Neutral pose
    private final float[] rotMat = new float[9];
    private final float[] orient = new float[3];
    private float neutralPitch, neutralRoll;
    private boolean haveNeutral = false;
    private long lastSensorTs = 0;

    // Volume key state
    private long volUpDownTime = 0;

    // Flick gesture state
    private long lastFlickTime = 0;
    private long cursorFreezeUntil = 0;

    // Drag state (hold volume down + tilt)
    private boolean dragKeyHeld = false;
    private boolean dragStarted = false;
    private float dragAnchorX, dragAnchorY;
    private float dragLastX, dragLastY;
    private GestureDescription.StrokeDescription dragStroke;

    // ---- Sensor data recording (for offline analysis of flick thresholds) ----
    // adb shell am broadcast -a com.gyromouse.RECORD_START --es label mygesture
    // adb shell am broadcast -a com.gyromouse.RECORD_STOP
    private static final String ACTION_REC_START = "com.gyromouse.RECORD_START";
    private static final String ACTION_REC_STOP = "com.gyromouse.RECORD_STOP";
    private java.io.BufferedWriter recWriter;
    private volatile boolean recording = false;
    private Sensor gyroSensor, linAccSensor;
    private BroadcastReceiver recReceiver;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();

        AccessibilityServiceInfo info = getServiceInfo();
        if (info != null) {
            info.flags |= AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
            setServiceInfo(info);
        }

        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        density = getResources().getDisplayMetrics().density;
        cursorSizePx = Math.round(CURSOR_SIZE_DP * density);
        prefs = createDeviceProtectedStorageContext()
                .getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        prefs.registerOnSharedPreferenceChangeListener(prefListener);
        loadPrefs();

        refreshScreenSize();
        cx = screenW / 2f;
        cy = screenH / 2f;

        cursor = new CursorView(this);
        lp = new WindowManager.LayoutParams(
                cursorSizePx, cursorSizePx,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        moveCursorWindow();
        wm.addView(cursor, lp);

        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR);
        if (rotationSensor == null) {
            rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        }
        if (rotationSensor == null) {
            Toast.makeText(this, R.string.toast_no_sensor, Toast.LENGTH_LONG).show();
            Log.e(TAG, "no rotation vector sensor");
            return;
        }
        sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_GAME);

        gyroSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        linAccSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION);
        if (gyroSensor != null) {
            // Permanent angular-velocity listener for flick detection
            sensorManager.registerListener(this, gyroSensor, SensorManager.SENSOR_DELAY_GAME);
        }
        recReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (ACTION_REC_START.equals(intent.getAction())) {
                    startRecording(intent.getStringExtra("label"));
                } else if (ACTION_REC_STOP.equals(intent.getAction())) {
                    stopRecording();
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(ACTION_REC_START);
        filter.addAction(ACTION_REC_STOP);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(recReceiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(recReceiver, filter);
        }

        running = true;
        startForegroundService(new Intent(this, KeepAliveService.class));

        Toast.makeText(this, R.string.toast_started, Toast.LENGTH_LONG).show();
        Log.i(TAG, "service connected, screen " + screenW + "x" + screenH);
    }

    private void refreshScreenSize() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        screenW = dm.widthPixels;
        screenH = dm.heightPixels;
    }

    private void moveCursorWindow() {
        lp.x = Math.round(cx - cursorSizePx / 2f);
        lp.y = Math.round(cy - cursorSizePx / 2f);
    }

    /** Reads user preferences and converts them into density-scaled runtime values. */
    private void loadPrefs() {
        sensitivity = prefs.getFloat(PREF_SENSITIVITY, 1f);
        flickEnabled = prefs.getBoolean(PREF_FLICK_ENABLED, true);
        flickScale = prefs.getFloat(PREF_FLICK_SCALE, 1f);
        gainPx = GAIN_DP * density * sensitivity;
        maxSpeedPx = MAX_SPEED_DP * density * Math.max(1f, sensitivity);
        dragStartPx = DRAG_START_DP * density;
    }

    /** Refreshes bounds on orientation / foldable posture changes. */
    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (wm == null || cursor == null || lp == null) return;
        refreshScreenSize();
        cx = clamp(cx, 0, screenW - 1);
        cy = clamp(cy, 0, screenH - 1);
        moveCursorWindow();
        try {
            wm.updateViewLayout(cursor, lp);
        } catch (IllegalArgumentException ignored) {
        }
    }

    // ------------------------------------------------------------------ sensors

    @Override
    public void onSensorChanged(SensorEvent event) {
        int type = event.sensor.getType();
        if (type == Sensor.TYPE_GYROSCOPE || type == Sensor.TYPE_LINEAR_ACCELERATION) {
            if (recording) {
                writeRecordLine(type == Sensor.TYPE_GYROSCOPE ? "G" : "A", event);
            } else if (type == Sensor.TYPE_GYROSCOPE) {
                detectFlick(event.values[0], event.values[2]);
            }
            return;
        }

        if (cursor == null) return;

        // After a flick fires, freeze the pointer briefly while the pose settles
        if (android.os.SystemClock.elapsedRealtime() < cursorFreezeUntil) {
            lastSensorTs = event.timestamp;
            return;
        }

        SensorManager.getRotationMatrixFromVector(rotMatRaw, event.values);

        // Remap the coordinate system for the current display rotation so that
        // tilt directions always match the screen orientation
        int rotation = wm.getDefaultDisplay().getRotation();
        if (rotation != lastRotation) {
            lastRotation = rotation;
            refreshScreenSize();
            haveNeutral = false; // recalibrate neutral for the new orientation
            cx = clamp(cx, 0, screenW - 1);
            cy = clamp(cy, 0, screenH - 1);
            return;
        }
        switch (rotation) {
            case android.view.Surface.ROTATION_90:
                SensorManager.remapCoordinateSystem(rotMatRaw,
                        SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, rotMat);
                break;
            case android.view.Surface.ROTATION_180:
                SensorManager.remapCoordinateSystem(rotMatRaw,
                        SensorManager.AXIS_MINUS_X, SensorManager.AXIS_MINUS_Y, rotMat);
                break;
            case android.view.Surface.ROTATION_270:
                SensorManager.remapCoordinateSystem(rotMatRaw,
                        SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X, rotMat);
                break;
            default:
                System.arraycopy(rotMatRaw, 0, rotMat, 0, 9);
        }
        SensorManager.getOrientation(rotMat, orient);
        float pitch = orient[1];
        float roll = orient[2];

        if (!haveNeutral) {
            neutralPitch = pitch;
            neutralRoll = roll;
            haveNeutral = true;
            lastSensorTs = event.timestamp;
            return;
        }

        float dt = (event.timestamp - lastSensorTs) * 1e-9f;
        lastSensorTs = event.timestamp;
        if (dt <= 0f || dt > 0.1f) return;

        float dPitch = pitch - neutralPitch;
        float dRoll = roll - neutralRoll;

        // Marble model: the pointer rolls toward the lowered side
        // (axis signs calibrated empirically on real hardware)
        float vx = tiltToVelocity(dRoll);
        float vy = -tiltToVelocity(dPitch);

        cx = clamp(cx + vx * dt, 0, screenW - 1);
        cy = clamp(cy + vy * dt, 0, screenH - 1);
        moveCursorWindow();
        try {
            wm.updateViewLayout(cursor, lp);
        } catch (IllegalArgumentException ignored) {
            return; // view already removed (service is shutting down)
        }

        maybeStartDrag();
    }

    // ------------------------------------------------------------------ flick gestures

    /** Left flick (positive gyro-z peak) = Back; down flick (negative gyro-x peak) = Home. */
    private void detectFlick(float gyroX, float gyroZ) {
        if (!flickEnabled) return;
        if (dragKeyHeld || dragStarted) return; // no flicks while dragging
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - lastFlickTime < FLICK_REFRACTORY_MS) return;

        if (gyroZ >= FLICK_BACK_Z * flickScale) {
            lastFlickTime = now;
            cursorFreezeUntil = now + FLICK_FREEZE_MS;
            performGlobalAction(GLOBAL_ACTION_BACK);
            Toast.makeText(this, R.string.toast_back, Toast.LENGTH_SHORT).show();
            Log.i(TAG, "flick BACK, gyroZ=" + gyroZ);
        } else if (gyroX <= FLICK_HOME_X * flickScale) {
            lastFlickTime = now;
            cursorFreezeUntil = now + FLICK_FREEZE_MS;
            performGlobalAction(GLOBAL_ACTION_HOME);
            Toast.makeText(this, R.string.toast_home, Toast.LENGTH_SHORT).show();
            Log.i(TAG, "flick HOME, gyroX=" + gyroX);
        }
    }

    // ------------------------------------------------------------------ sensor data recording

    private void startRecording(String label) {
        if (recording) stopRecording();
        try {
            java.io.File dir = getExternalFilesDir(null);
            java.io.File out = new java.io.File(dir,
                    "rec_" + (label == null ? "unnamed" : label) + "_" + System.currentTimeMillis() + ".csv");
            recWriter = new java.io.BufferedWriter(new java.io.FileWriter(out));
            recWriter.write("timestamp_ns,type,x,y,z\n");
        } catch (java.io.IOException e) {
            Log.e(TAG, "start recording failed", e);
            Toast.makeText(this, getString(R.string.toast_rec_failed, e.getMessage()),
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (gyroSensor != null) {
            sensorManager.unregisterListener(this, gyroSensor);
            sensorManager.registerListener(this, gyroSensor, SensorManager.SENSOR_DELAY_FASTEST);
        }
        if (linAccSensor != null) {
            sensorManager.registerListener(this, linAccSensor, SensorManager.SENSOR_DELAY_FASTEST);
        }
        recording = true;
        Toast.makeText(this, getString(R.string.toast_rec_started, label), Toast.LENGTH_SHORT).show();
        Log.i(TAG, "recording started, label=" + label);
    }

    private void writeRecordLine(String type, SensorEvent event) {
        try {
            recWriter.write(event.timestamp + "," + type + ","
                    + event.values[0] + "," + event.values[1] + "," + event.values[2] + "\n");
        } catch (java.io.IOException e) {
            Log.e(TAG, "record write failed", e);
            stopRecording();
        }
    }

    private void stopRecording() {
        if (!recording && recWriter == null) return;
        recording = false;
        if (linAccSensor != null) sensorManager.unregisterListener(this, linAccSensor);
        if (gyroSensor != null) {
            // Restore the normal sampling rate used for flick detection
            sensorManager.unregisterListener(this, gyroSensor);
            sensorManager.registerListener(this, gyroSensor, SensorManager.SENSOR_DELAY_GAME);
        }
        if (recWriter != null) {
            try {
                recWriter.close();
            } catch (java.io.IOException ignored) {
            }
            recWriter = null;
        }
        Toast.makeText(this, R.string.toast_rec_stopped, Toast.LENGTH_SHORT).show();
        Log.i(TAG, "recording stopped");
    }

    /** Tilt angle (rad) -> pointer velocity (px/s), with dead zone and speed cap. */
    private float tiltToVelocity(float angle) {
        float a = Math.abs(angle);
        if (a <= DEAD_ZONE_RAD) return 0f;
        float v = (a - DEAD_ZONE_RAD) * gainPx;
        v = Math.min(v, maxSpeedPx);
        return angle > 0 ? v : -v;
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    // ------------------------------------------------------------------ gesture injection

    private void performTap(float x, float y, boolean longPress) {
        Path path = new Path();
        path.moveTo(clamp(x, 1, screenW - 2), clamp(y, 1, screenH - 2));
        long duration = longPress ? 650 : 60;
        GestureDescription.Builder b = new GestureDescription.Builder();
        b.addStroke(new GestureDescription.StrokeDescription(path, 0, duration));
        boolean ok = dispatchGesture(b.build(), null, null);
        cursor.flashClick();
        Log.i(TAG, (longPress ? "longpress" : "tap") + " at " + (int) x + "," + (int) y + " dispatched=" + ok);
    }

    // ------------------------------------------------------------------ volume keys

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return false;
        }

        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (event.getRepeatCount() > 0) return true;
            if (code == KeyEvent.KEYCODE_VOLUME_UP) {
                volUpDownTime = event.getEventTime();
            } else {
                // Volume down held: arm drag mode; tilting past the threshold starts the drag
                dragKeyHeld = true;
                dragStarted = false;
                dragAnchorX = cx;
                dragAnchorY = cy;
            }
            return true;
        }

        if (event.getAction() == KeyEvent.ACTION_UP) {
            if (code == KeyEvent.KEYCODE_VOLUME_UP) {
                long held = event.getEventTime() - volUpDownTime;
                performTap(cx, cy, held >= LONG_PRESS_KEY_MS);
            } else {
                dragKeyHeld = false;
                // No drag happened while held -> treat as a short press (re-center);
                // if a drag is in progress, the callback chain finishes it (finger up)
                if (!dragStarted) {
                    recenter();
                }
            }
            return true;
        }
        return true;
    }

    /** Makes the current grip the new neutral pose and returns the pointer to screen center. */
    private void recenter() {
        haveNeutral = false;
        cx = screenW / 2f;
        cy = screenH / 2f;
        moveCursorWindow();
        if (cursor != null) {
            try {
                wm.updateViewLayout(cursor, lp);
            } catch (IllegalArgumentException ignored) {
            }
        }
        Toast.makeText(this, R.string.toast_recentered, Toast.LENGTH_SHORT).show();
        Log.i(TAG, "recenter");
    }

    // ------------------------------------------------------------------ drag (hold volume down + tilt)

    private final GestureResultCallback dragCallback = new GestureResultCallback() {
        @Override
        public void onCompleted(GestureDescription gestureDescription) {
            continueDrag();
        }

        @Override
        public void onCancelled(GestureDescription gestureDescription) {
            dragStroke = null;
            dragStarted = false;
            Log.w(TAG, "drag cancelled by system");
        }
    };

    private void maybeStartDrag() {
        if (!dragKeyHeld || dragStarted) return;
        if (Math.hypot(cx - dragAnchorX, cy - dragAnchorY) < dragStartPx) return;
        dragStarted = true;
        Path p = new Path();
        p.moveTo(clamp(dragAnchorX, 1, screenW - 2), clamp(dragAnchorY, 1, screenH - 2));
        p.lineTo(clamp(cx, 1, screenW - 2), clamp(cy, 1, screenH - 2));
        dragStroke = new GestureDescription.StrokeDescription(p, 0, DRAG_SEG_MS, true);
        dragLastX = cx;
        dragLastY = cy;
        dispatchGesture(new GestureDescription.Builder().addStroke(dragStroke).build(),
                dragCallback, null);
        Log.i(TAG, "drag start at " + (int) dragAnchorX + "," + (int) dragAnchorY);
    }

    /** Chains the next stroke segment once the previous one finishes: the virtual
     *  finger stays down and follows the pointer. */
    private void continueDrag() {
        if (dragStroke == null) return;
        boolean keepGoing = dragKeyHeld;
        Path p = new Path();
        p.moveTo(clamp(dragLastX, 1, screenW - 2), clamp(dragLastY, 1, screenH - 2));
        if (dragLastX != cx || dragLastY != cy) {
            p.lineTo(clamp(cx, 1, screenW - 2), clamp(cy, 1, screenH - 2));
        }
        dragStroke = dragStroke.continueStroke(p, 0, DRAG_SEG_MS, keepGoing);
        dragLastX = cx;
        dragLastY = cy;
        dispatchGesture(new GestureDescription.Builder().addStroke(dragStroke).build(),
                dragCallback, null);
        if (!keepGoing) {
            dragStroke = null;
            dragStarted = false;
            Log.i(TAG, "drag end at " + (int) cx + "," + (int) cy);
        }
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        cleanup();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        cleanup();
        super.onDestroy();
    }

    private void cleanup() {
        running = false;
        if (prefs != null) {
            prefs.unregisterOnSharedPreferenceChangeListener(prefListener);
        }
        stopRecording();
        if (recReceiver != null) {
            try {
                unregisterReceiver(recReceiver);
            } catch (IllegalArgumentException ignored) {
            }
            recReceiver = null;
        }
        if (sensorManager != null) sensorManager.unregisterListener(this);
        if (wm != null && cursor != null) {
            try {
                wm.removeView(cursor);
            } catch (IllegalArgumentException ignored) {
            }
            cursor = null;
        }
    }
}
