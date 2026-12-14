package com.android.server;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.ICheckinService;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.util.Log;

/* loaded from: classes.dex */
public class MasterClearReceiver extends BroadcastReceiver {
    private static final String TAG = "MasterClear";

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        if (!intent.getAction().equals("android.intent.action.GTALK_DATA_MESSAGE_RECEIVED") || intent.getBooleanExtra("from_trusted_server", false)) {
            Log.w(TAG, "!!! FACTORY RESETTING DEVICE !!!");
            ICheckinService service = ICheckinService.Stub.asInterface(ServiceManager.getService("checkin"));
            if (service != null) {
                try {
                    service.masterClear();
                    return;
                } catch (RemoteException e) {
                    Log.w(TAG, "Unable to invoke ICheckinService.masterClear()");
                    return;
                }
            }
            return;
        }
        Log.w(TAG, "Ignoring master clear request -- not from trusted server.");
    }
}
