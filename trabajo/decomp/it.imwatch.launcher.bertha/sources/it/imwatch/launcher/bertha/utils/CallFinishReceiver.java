package it.imwatch.launcher.bertha.utils;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import it.imwatch.launcher.bertha.CallLogHandlerService;

/* loaded from: classes.dex */
public class CallFinishReceiver extends BroadcastReceiver {
    private static final String EXTRA_MISSED = "missed";

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        if (intent.getBooleanExtra(EXTRA_MISSED, false)) {
            Log.v(CallFinishReceiver.class.getSimpleName(), "Missed call broadcast received.");
            Intent intent2 = new Intent(context, (Class<?>) CallLogHandlerService.class);
            intent2.setAction(CallLogHandlerService.ACTION_LOG_CALL_MISSED);
            intent2.putExtras(intent);
            context.startService(intent2);
        }
    }
}
