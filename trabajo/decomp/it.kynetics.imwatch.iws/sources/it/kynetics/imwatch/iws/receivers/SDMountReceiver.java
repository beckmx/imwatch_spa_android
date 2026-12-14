package it.kynetics.imwatch.iws.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;
import android.util.Log;
import it.imwatch.common.util.DevicePropertiesHelper;
import it.kynetics.imwatch.iws.R;

/* loaded from: classes.dex */
public class SDMountReceiver extends BroadcastReceiver {
    private static final String TAG = "IWS_SDMountReceiver";

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        SharedPreferences defaultSharedPreferences = PreferenceManager.getDefaultSharedPreferences(context);
        if (defaultSharedPreferences.getBoolean(context.getString(R.string.bt_hidden_first_boot), false)) {
            return;
        }
        Log.d(TAG, "FirstCheck: Checking for the voice-disabled file");
        SharedPreferences.Editor edit = defaultSharedPreferences.edit();
        if (DevicePropertiesHelper.isCallVoiceAvailable()) {
            Log.d(TAG, "Voice enabled");
            edit.putBoolean(context.getString(R.string.call_voice_enabled), true);
        } else {
            Log.d(TAG, "Voice disabled");
            edit.putBoolean(context.getString(R.string.call_voice_enabled), false);
        }
        edit.putBoolean(context.getString(R.string.bt_hidden_first_boot), true);
        edit.commit();
    }
}
