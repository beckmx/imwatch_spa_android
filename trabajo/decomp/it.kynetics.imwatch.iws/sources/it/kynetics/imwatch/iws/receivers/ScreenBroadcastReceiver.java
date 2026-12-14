package it.kynetics.imwatch.iws.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;
import it.kynetics.imwatch.iws.ImWatchService;

/* loaded from: classes.dex */
public class ScreenBroadcastReceiver extends BroadcastReceiver {
    private static ImWatchService mImwatchService;

    public static void setImWatchService(ImWatchService imWatchService) {
        mImwatchService = imWatchService;
    }

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        PowerManager.WakeLock newWakeLock = ((PowerManager) context.getSystemService("power")).newWakeLock(1, "Smart Tethering");
        newWakeLock.acquire();
        if (intent.getAction().equals("android.intent.action.SCREEN_ON")) {
            if (mImwatchService != null) {
                mImwatchService.getAlarmConnectionManager().screenOn(context);
            }
        } else if (mImwatchService != null) {
            mImwatchService.getAlarmConnectionManager().screenOff(context);
        }
        newWakeLock.release();
    }
}
