package it.imwatch.launcher.bertha;

import android.app.IntentService;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.provider.CallLog;
import android.text.TextUtils;
import android.util.Log;

/* loaded from: classes.dex */
public class CallLogHandlerService extends IntentService {
    public static final String ACTION_LOG_ACK_ALL = "it.imwatch.calllog.ACK_ALL";
    public static final String ACTION_LOG_ACK_ENTRY = "it.imwatch.calllog.ACK_ENTRY";
    public static final String ACTION_LOG_CALL_MISSED = "it.imwatch.calllog.CALL_MISSED";
    public static final String ACTION_LOG_CLEAR = "it.imwatch.calllog.CLEAR";
    public static final String ACTION_LOG_CLEAR_NOTIFICATION = "it.imwatch.calllog.CLEAR_NOTIFICATION";
    public static final String ACTION_LOG_REMOVE_ENTRY = "it.imwatch.calllog.REMOVE_ENTRY";
    public static final String ACTION_LOG_UPDATE_NOTIFICATION = "it.imwatch.calllog.UPDATE_NOTIFICATION";
    public static final String EXTRA_ENTRY_ID = "entry_id";
    private static final int NOTIF_MISSED_CALLS = 121;
    private static final int REQUEST_CODE_CALL_LOG = 121;
    private static final String TAG = CallLogHandlerService.class.getSimpleName();
    private NotificationManager mNotificationMgr;

    public CallLogHandlerService() {
        super(TAG);
    }

    private void handleAckAllIntent() {
        Log.v(TAG, "Received an ack all log entries");
        ContentValues contentValues = new ContentValues();
        contentValues.put("new", (Boolean) false);
        int update = getContentResolver().update(CallLog.Calls.CONTENT_URI, contentValues, null, null);
        if (isNotificationVisible()) {
            handleUpdateNotificationIntent();
        }
        Log.d(TAG, "Call log \"mark all read\" result:\n\t> " + update + " rows marked as read.");
    }

    private void handleAckEntryIntent(long j) {
        Log.v(TAG, "Received a set ack Intent for call log entry " + j);
        if (j < 0) {
            Log.w(TAG, "Negative ID received for log entry ack, ignoring");
            return;
        }
        ContentValues contentValues = new ContentValues();
        contentValues.put("new", (Integer) 0);
        int update = getContentResolver().update(CallLog.Calls.CONTENT_URI, contentValues, "_id=?", new String[]{Long.toString(j)});
        getContentResolver().notifyChange(CallLog.Calls.CONTENT_URI, null);
        if (update == 0) {
            Log.w(TAG, "Could not set \"new\" state to false for call log row with ID " + j);
            return;
        }
        Log.i(TAG, "Call log \"mark ack\" result:\n\t> " + update + " rows marked as read.");
        if (isNotificationVisible()) {
            handleUpdateNotificationIntent();
        }
    }

    private void handleCallMissedIntent() {
        Log.v(TAG, "Received missed call intent");
        handleUpdateNotificationIntent();
    }

    private void handleClearLogIntent() {
        Log.v(TAG, "Received a clear log intent");
        int delete = getContentResolver().delete(CallLog.Calls.CONTENT_URI, "DURATION >= 0", null);
        if (isNotificationVisible()) {
            handleUpdateNotificationIntent();
        }
        Log.d(TAG, "Call log clearing result:\n\t> " + delete + " rows deleted.");
    }

    private void handleClearNotificationIntent() {
        Log.v(TAG, "Received a clear missed calls notification Intent");
        this.mNotificationMgr.cancel(121);
    }

    private void handleRemoveEntryIntent(long j) {
        Log.v(TAG, "Received a remove Intent for call log entry " + j);
        if (j < 0) {
            Log.w(TAG, "Negative ID received for log entry remove, ignoring");
            return;
        }
        int delete = getContentResolver().delete(CallLog.Calls.CONTENT_URI, "_id=?", new String[]{Long.toString(j)});
        getContentResolver().notifyChange(CallLog.Calls.CONTENT_URI, null);
        if (delete == 0) {
            Log.w(TAG, "Could not remove the call log row with ID " + j);
            return;
        }
        Log.i(TAG, "Call log \"remove entry\" result:\n\t> " + delete + " rows removed.");
        if (isNotificationVisible()) {
            handleUpdateNotificationIntent();
        }
    }

    private void handleUpdateNotificationIntent() {
        Cursor query = getContentResolver().query(CallLog.Calls.CONTENT_URI, null, "new=1 AND type=3", null, "date DESC");
        if (query == null) {
            return;
        }
        int count = query.getCount();
        if (count > 0) {
            String str = null;
            if (query.moveToFirst() && ((str = query.getString(query.getColumnIndexOrThrow("name"))) == null || str.length() == 0)) {
                str = query.getString(query.getColumnIndexOrThrow("number"));
            }
            notifyMissedCall(str, count);
        } else {
            Log.w(TAG, "No unread missed call in call log to show the notification for. Hiding it...");
            handleClearNotificationIntent();
        }
        query.close();
    }

    private boolean isNotificationVisible() {
        Intent intent = new Intent(this, (Class<?>) LauncherActivity.class);
        intent.putExtra(LauncherActivity.EXTRA_STARTUP_FRAGMENT, 0);
        return PendingIntent.getActivity(this, 121, intent, 536870912) != null;
    }

    void notifyMissedCall(String str, int i) {
        int i2;
        String string;
        String string2 = (str == null || !TextUtils.isGraphic(str)) ? getString(R.string.unknown) : str;
        if (i == 1) {
            i2 = R.string.notif_missedCallTitle;
            string = string2;
        } else {
            i2 = R.string.notif_missedCallsTitle;
            string = getString(R.string.notif_missedCallsMsg, new Object[]{Integer.valueOf(i)});
        }
        Intent intent = new Intent(this, (Class<?>) LauncherActivity.class);
        intent.putExtra(LauncherActivity.EXTRA_STARTUP_FRAGMENT, 0);
        intent.setFlags(67108864);
        PendingIntent activity = PendingIntent.getActivity(this, 121, intent, 134217728);
        Notification notification = new Notification(R.drawable.ic_notif_missed_call, getString(R.string.notif_missedCallTicker, new Object[]{string2}), System.currentTimeMillis());
        notification.setLatestEventInfo(this, getText(i2), string, activity);
        notification.number = i;
        notification.defaults = 0;
        notification.sound = null;
        notification.flags = 16;
        this.mNotificationMgr.notify(121, notification);
    }

    @Override // android.app.IntentService, android.app.Service
    public void onCreate() {
        super.onCreate();
        this.mNotificationMgr = (NotificationManager) getSystemService("notification");
    }

    @Override // android.app.IntentService
    protected void onHandleIntent(Intent intent) {
        String action = intent.getAction();
        if (action == null) {
            Log.w(TAG, "Received an Intent with no action, ignoring...");
            return;
        }
        if (action.equals(ACTION_LOG_CALL_MISSED)) {
            handleCallMissedIntent();
            return;
        }
        if (action.equals(ACTION_LOG_CLEAR)) {
            handleClearLogIntent();
            return;
        }
        if (action.equals(ACTION_LOG_ACK_ALL)) {
            handleAckAllIntent();
            return;
        }
        if (action.equals(ACTION_LOG_ACK_ENTRY)) {
            if (intent.hasExtra(EXTRA_ENTRY_ID)) {
                handleAckEntryIntent(intent.getLongExtra(EXTRA_ENTRY_ID, -1L));
                return;
            } else {
                Log.w(TAG, "Received an \"ack entry\" Intent with no entry ID, ignoring...");
                return;
            }
        }
        if (action.equals(ACTION_LOG_REMOVE_ENTRY)) {
            if (intent.hasExtra(EXTRA_ENTRY_ID)) {
                handleRemoveEntryIntent(intent.getLongExtra(EXTRA_ENTRY_ID, -1L));
                return;
            } else {
                Log.w(TAG, "Received a \"remove entry\" Intent with no entry ID, ignoring...");
                return;
            }
        }
        if (action.equals(ACTION_LOG_CLEAR_NOTIFICATION)) {
            handleClearNotificationIntent();
        } else if (action.equals(ACTION_LOG_UPDATE_NOTIFICATION)) {
            handleUpdateNotificationIntent();
        }
    }
}
