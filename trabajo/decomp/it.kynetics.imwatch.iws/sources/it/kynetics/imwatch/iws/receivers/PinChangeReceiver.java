package it.kynetics.imwatch.iws.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import it.imwatch.common.util.DebugHelper;
import it.kynetics.imwatch.iws.IwsConstants;
import it.kynetics.imwatch.iws.devm.DevmHelper;

/* loaded from: classes.dex */
public class PinChangeReceiver extends BroadcastReceiver {
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final String TAG = PinChangeReceiver.class.getSimpleName();

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        if (intent.getAction().equals(IwsConstants.PIN_CHANGE_ACTION)) {
            Bundle extras = intent.getExtras();
            if (extras == null) {
                if (DEBUG) {
                    Log.w(TAG, "No bundle saved");
                    return;
                }
                return;
            }
            byte[] byteArray = extras.getByteArray(IwsConstants.PIN_CHANGE_BUNDLE_KEY);
            if (byteArray == null) {
                if (DEBUG) {
                    Log.w(TAG, "There is a bundle but not a byte array");
                }
            } else {
                DevmHelper.TMP_PIN = byteArray;
                if (DEBUG) {
                    Log.i(TAG, "Pin changed succesfully!");
                }
            }
        }
    }
}
