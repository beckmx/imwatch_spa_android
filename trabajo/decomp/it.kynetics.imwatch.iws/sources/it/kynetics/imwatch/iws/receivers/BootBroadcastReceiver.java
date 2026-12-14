package it.kynetics.imwatch.iws.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import it.kynetics.imwatch.iws.ImWatchService;

/* loaded from: classes.dex */
public final class BootBroadcastReceiver extends BroadcastReceiver {
    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        if ("android.intent.action.BOOT_COMPLETED".equals(intent.getAction())) {
            Intent intent2 = new Intent(context, (Class<?>) ImWatchService.class);
            intent2.setAction(intent.getAction());
            context.startService(intent2);
        }
    }
}
