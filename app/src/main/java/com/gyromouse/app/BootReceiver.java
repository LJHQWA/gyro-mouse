package com.gyromouse.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * Boot autostart: launches the keep-alive service. The accessibility service
 * itself is restored by the system from the secure setting; this is a second
 * line of defense. Listens for LOCKED_BOOT_COMPLETED (direct boot, before the
 * first unlock) as well as BOOT_COMPLETED, so the pointer is usable on the
 * lock screen PIN pad right after a reboot.
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            Log.i("GyroMouse", "boot (" + action + "), starting keepalive");
            context.startForegroundService(new Intent(context, KeepAliveService.class));
        }
    }
}
