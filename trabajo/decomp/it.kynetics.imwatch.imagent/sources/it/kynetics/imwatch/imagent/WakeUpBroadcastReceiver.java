package it.kynetics.imwatch.imagent;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.util.Log;
import it.imwatch.common.Configuration;
import it.kynetics.imwatch.iws.IwsConstants;

/* loaded from: classes.dex */
public class WakeUpBroadcastReceiver extends BroadcastReceiver {
    private static final int DEFAULT_VALUE = 900000;
    private static final String KEY_WAKE_UP_SETTING = "KEY_WAKE_UP_SETTING";
    private static final long TIME_FROM_NOW_IMAGENT = 0;
    private static final String WAKE_UP_PREFERENCES = "it.kynetics.imwatch.settings.wakeup";

    private int getWakeUpRepeatTimeFromSettings(Context context) {
        int i = DEFAULT_VALUE;
        try {
            i = context.createPackageContext("it.kynetics.imwatch.settings", 0).getSharedPreferences(WAKE_UP_PREFERENCES, 1).getInt(KEY_WAKE_UP_SETTING, DEFAULT_VALUE);
            if (Configuration.LOG_ENABLED) {
                Log.i(ImAgentService.TAG, "Wake up settings value [" + i + "]");
            }
        } catch (Exception e) {
            Log.e(ImAgentService.TAG, "Error getting wake up settings", e);
        }
        return i;
    }

    private void setAlarm(Context context, long j, int i) {
        Intent intent = new Intent(IwsConstants.IWS_IMAGENT_ALARM_ACTION);
        intent.setPackage("it.kynetics.imwatch.iws");
        PendingIntent service = PendingIntent.getService(context, 1, intent, 134217728);
        AlarmManager alarmManager = (AlarmManager) context.getSystemService("alarm");
        alarmManager.cancel(service);
        alarmManager.setRepeating(2, SystemClock.uptimeMillis() + j, i, service);
        if (Configuration.LOG_ENABLED) {
            Log.i(ImAgentService.TAG, "Alarm set at [" + j + "] millis from now");
        }
    }

    private void showSyncStatusNotification(Context context) {
        Intent intent = new Intent();
        intent.setComponent(new ComponentName("it.kynetics.imwatch.iws", "it.kynetics.imwatch.iws.activities.SyncStatusActivity"));
        intent.putExtra(ImAgentService.KEY_CLOUD_REGISTERED, ImAgentService.isWatchAlreadyRegistered(context));
        PendingIntent activity = PendingIntent.getActivity(context, 0, intent, 134217728);
        Notification notification = new Notification(R.drawable.ic_notif_cloud, context.getString(R.string.sync_status_notif_title), System.currentTimeMillis());
        notification.setLatestEventInfo(context, context.getString(R.string.sync_status_notif_title), context.getString(R.string.sync_status_notif_summary), activity);
        NotificationManager notificationManager = (NotificationManager) context.getSystemService("notification");
        notification.flags = 8;
        notification.defaults |= 1;
        notificationManager.notify(27, notification);
    }

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) {
            return;
        }
        String action = intent.getAction();
        if (action.equals("android.intent.action.BOOT_COMPLETED") || action.equals("it.kynetics.imwatch.ACTION_WAKE_UP_SETTINGS")) {
            if (intent.getBooleanExtra("first_agent_check", false)) {
                showSyncStatusNotification(context);
                return;
            }
            int wakeUpRepeatTimeFromSettings = getWakeUpRepeatTimeFromSettings(context);
            setAlarm(context, TIME_FROM_NOW_IMAGENT, wakeUpRepeatTimeFromSettings);
            if (wakeUpRepeatTimeFromSettings == 0 && Configuration.LOG_ENABLED) {
                Log.i(ImAgentService.TAG, "Alarm is disabled");
            }
        }
    }
}
