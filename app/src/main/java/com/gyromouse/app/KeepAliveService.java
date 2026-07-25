package com.gyromouse.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.Log;

/**
 * Keep-alive foreground service:
 *  - Holds a persistent notification, raising the process to foreground priority.
 *  - Holds a partial wake lock (staying alive is prioritized over battery life
 *    by explicit design: the target device typically stays plugged in).
 *  - Watchdog: periodically checks whether the accessibility service is alive;
 *    if it was killed, removes and re-adds it in enabled_accessibility_services
 *    (requires WRITE_SECURE_SETTINGS, granted once via adb) to force the system
 *    to rebind it.
 */
public class KeepAliveService extends Service {

    private static final String TAG = "GyroMouse";
    private static final String CHANNEL_ID = "gyromouse_keepalive";
    private static final int NOTIF_ID = 1;
    private static final long WATCHDOG_INTERVAL_MS = 20_000;
    private static final long REBIND_DELAY_MS = 800;
    private static final String SERVICE_COMPONENT =
            "com.gyromouse.app/com.gyromouse.app.GyroMouseService";

    private PowerManager.WakeLock wakeLock;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable watchdog = new Runnable() {
        @Override
        public void run() {
            checkAndRevive();
            handler.postDelayed(this, WATCHDOG_INTERVAL_MS);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();

        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);

        PendingIntent pi = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(getString(R.string.notif_title))
                .setContentText(getString(R.string.notif_text))
                .setOngoing(true)
                .setContentIntent(pi)
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, n);
        }

        PowerManager pm = getSystemService(PowerManager.class);
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "gyromouse:keepalive");
        wakeLock.acquire();

        handler.postDelayed(watchdog, WATCHDOG_INTERVAL_MS);
        Log.i(TAG, "keepalive foreground service started");
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    private void checkAndRevive() {
        if (GyroMouseService.isRunning()) return;
        Log.w(TAG, "watchdog: accessibility service dead, reviving");
        final ContentResolver cr = getContentResolver();
        try {
            String cur = Settings.Secure.getString(
                    cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            // Remove ourselves first, then re-add after a delay: this forces a
            // rebind even when the setting still lists the service
            Settings.Secure.putString(cr,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, stripSelf(cur));
            handler.postDelayed(() -> {
                try {
                    String now = Settings.Secure.getString(
                            cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
                    String next = (now == null || now.isEmpty())
                            ? SERVICE_COMPONENT : now + ":" + SERVICE_COMPONENT;
                    if (now == null || !now.contains(SERVICE_COMPONENT)) {
                        Settings.Secure.putString(cr,
                                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, next);
                    }
                    Settings.Secure.putString(cr, "accessibility_enabled", "1");
                    Log.i(TAG, "watchdog: re-enabled accessibility service");
                } catch (SecurityException e) {
                    Log.e(TAG, "watchdog: WRITE_SECURE_SETTINGS not granted", e);
                }
            }, REBIND_DELAY_MS);
        } catch (SecurityException e) {
            Log.e(TAG, "watchdog: WRITE_SECURE_SETTINGS not granted, cannot revive", e);
        }
    }

    private static String stripSelf(String cur) {
        if (cur == null) return "";
        StringBuilder sb = new StringBuilder();
        for (String c : cur.split(":")) {
            if (c.isEmpty() || c.contains("com.gyromouse.app")) continue;
            if (sb.length() > 0) sb.append(':');
            sb.append(c);
        }
        return sb.toString();
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        Log.w(TAG, "keepalive service destroyed");
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
