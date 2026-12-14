package it.kynetics.imwatch.iws.shutdown;

import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.util.Log;

/* loaded from: classes.dex */
public class ShutdownBroadcastReceiver extends BroadcastReceiver {
    public static final String ACTION_SHUTDOWN_SERVICE = "it.kynetics.imwatch.iws.SHUTDOWN";
    private static final String ACTION_SHUT_DOWN_SETTINGS = "it.kynetics.imwatch.ACTION_SHUT_DOWN_SETTINGS";
    private static final String KEY_SHUT_DOWN_SETTING = "SHUT_DOWN_SETTING";
    private static final int KEY_SHUT_DOWN_SETTING_DEFAULT_VALUE = 0;
    private static final String SETTINGS_PACKAGE_CONTEXT = "it.kynetics.imwatch.settings";
    private static final String SETTINGS_PREFERENCES = "it.kynetics.imwatch.settings.preferences";
    private static final String TAG = ShutdownBroadcastReceiver.class.getSimpleName();
    private static final long TIME_FROM_NOW = 0;

    @SuppressLint({"WorldReadableFiles"})
    private ShutdownChoice getShutdownChoiceFromSettings(Context context) {
        try {
            int i = context.createPackageContext(SETTINGS_PACKAGE_CONTEXT, 0).getSharedPreferences(SETTINGS_PREFERENCES, 1).getInt(KEY_SHUT_DOWN_SETTING, 0);
            Log.i(TAG, "Shutdown settings value [" + i + "]");
            return ShutdownChoice.getChoice(i);
        } catch (Exception e) {
            Log.e(TAG, "Error getting shutdown settings", e);
            return ShutdownChoice.NEVER;
        }
    }

    private void setAlarm(Context context, long j, ShutdownChoice shutdownChoice) {
        Intent intent = new Intent(ACTION_SHUTDOWN_SERVICE);
        intent.putExtra("choice_id", shutdownChoice.getChoiceId());
        PendingIntent service = PendingIntent.getService(context, 1, intent, 134217728);
        AlarmManager alarmManager = (AlarmManager) context.getSystemService("alarm");
        alarmManager.cancel(service);
        long uptimeMillis = SystemClock.uptimeMillis();
        if (shutdownChoice == ShutdownChoice.NEVER) {
            Log.i(TAG, "Alarm is disabled");
            alarmManager.set(2, uptimeMillis + j, service);
        } else {
            alarmManager.setInexactRepeating(2, uptimeMillis + j, shutdownChoice.getInexactInterval(), service);
            Log.i(TAG, "Alarm set at [" + j + "] millis from now");
        }
    }

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) {
            return;
        }
        String action = intent.getAction();
        if (action.equals("android.intent.action.BOOT_COMPLETED") || action.equals(ACTION_SHUT_DOWN_SETTINGS)) {
            setAlarm(context, 0L, getShutdownChoiceFromSettings(context));
        }
    }
}
