package it.kynetics.imwatch.imagent;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import it.kynetics.imwatch.iws.IwsConstants;

/* loaded from: classes.dex */
public class IWSBroadcastReceiver extends BroadcastReceiver {
    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        if (intent.getAction().equals(IwsConstants.IMAGENT_IWS_BROADCASTRECEIVER_ACTION)) {
            context.startService(new Intent(context, (Class<?>) ImAgentService.class));
        }
    }
}
