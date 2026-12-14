package it.kynetics.imwatch.iws.shutdown;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/* loaded from: classes.dex */
public class ScreenOnBroadcastReceiver extends BroadcastReceiver {
    private static final String TAG = AutomaticShutdownService.class.getSimpleName();
    AutomaticShutdownService autoShutdownService;

    public ScreenOnBroadcastReceiver(AutomaticShutdownService automaticShutdownService) {
        this.autoShutdownService = automaticShutdownService;
    }

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        if (intent.getAction().equals("android.intent.action.SCREEN_ON")) {
            this.autoShutdownService.resetStandardDeviation();
            Log.d(TAG, "Reset starndard deviation");
        }
    }
}
