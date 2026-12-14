package it.kynetics.imwatch.iws.utils;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.RemoteException;
import android.os.SystemClock;
import android.preference.PreferenceManager;
import android.util.Log;
import it.imwatch.common.Configuration;
import it.imwatch.common.util.DebugHelper;
import it.kynetics.imwatch.iws.ImWatchService;
import it.kynetics.imwatch.iws.IwsConstants;
import it.kynetics.imwatch.iws.IwsInterface;
import it.kynetics.imwatch.iws.R;
import it.kynetics.imwatch.iws.wakeagent.ImAgentStatus;
import it.kynetics.imwatch.iws.wakeagent.TetheringConnectionStatus;

/* loaded from: classes.dex */
public class AlarmConnectionManager {
    private static final int DHCP_WAIT_TIME = 5000;
    public static final String INTENT_BOOLEAN = "SCREEN";
    private static final int INTERVAL_BACKOFF_STARTING = 120000;
    private static final long INTERVAL_BT_OFF = 7200000;
    private static final int INTERVAL_MIN = 30000;
    private static final int INTERVAL_SCREEN_ON_TIME = 10000;
    private static final int LIMIT_BACKOFF_MAX = 240000;
    private static final int LIMIT_BEFORE_BACK_OFF = 900000;
    public static AlarmManager mAlarmManager;
    private static IwsInterface.Stub mBinder;
    private static BT_ACTION mBtAction;
    private static Context mContext;
    private static long mInterval;
    private static int mIntervalBackOff;
    public static boolean mIsScreenOn;
    private static PendingIntent mPendingIntent;
    private static SharedPreferences mPrefs;
    private boolean mBtWasOn;
    private static final String TAG = AlarmConnectionManager.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();

    private enum BT_ACTION {
        IDLE,
        NEED_TO_REBOOT,
        HAS_REBOOTED
    }

    public enum PAN_STATUS {
        ON,
        OFF,
        DISABLED
    }

    public AlarmConnectionManager(Context context, IwsInterface.Stub stub) {
        mPrefs = PreferenceManager.getDefaultSharedPreferences(context);
        mContext = context;
        mBinder = stub;
    }

    private void init(Context context) {
        Intent intent = new Intent(context, (Class<?>) ImWatchService.class);
        intent.putExtra(INTENT_BOOLEAN, true);
        mPendingIntent = PendingIntent.getService(context, 0, intent, 0);
        mAlarmManager = (AlarmManager) context.getSystemService("alarm");
        mContext = context;
        mBtAction = BT_ACTION.IDLE;
    }

    private boolean isBelowBackoffInterval() {
        if (mInterval >= 900000) {
            return false;
        }
        mIntervalBackOff = INTERVAL_BACKOFF_STARTING;
        return true;
    }

    private boolean isSmartTetheringEnabled() {
        return mPrefs.getBoolean(mContext.getString(R.string.bt_smart_tethering), true);
    }

    private void manageImAgent() {
        if (ImAgentStatus.hasPassedMinimumInterval()) {
            if (DEBUG) {
                Log.d(TAG, "Starting imagent service because the minimum interval has passed");
            }
            new Thread(new Runnable() { // from class: it.kynetics.imwatch.iws.utils.AlarmConnectionManager.1
                @Override // java.lang.Runnable
                public void run() {
                    try {
                        Thread.sleep(5000L);
                    } catch (InterruptedException e) {
                        e.printStackTrace();
                    }
                    if (!ProfilesConnectionStatus.isTetheringConnected()) {
                        Log.d(AlarmConnectionManager.TAG, "Tethering is not connected. Aborting imAgent routine");
                        return;
                    }
                    Intent intent = new Intent("android.intent.action.MAIN");
                    intent.setAction(IwsConstants.IMAGENT_IWS_BROADCASTRECEIVER_ACTION);
                    AlarmConnectionManager.mContext.sendBroadcast(intent);
                }
            }).start();
        }
    }

    private void resetAlarm() {
        mInterval = 30000L;
        mIntervalBackOff = INTERVAL_BACKOFF_STARTING;
        setAlarm();
    }

    private void setAlarm() {
        ImWatchService.acquireAlarmWakeLock();
        mAlarmManager.cancel(mPendingIntent);
        if (isBelowBackoffInterval()) {
            mAlarmManager.setInexactRepeating(2, SystemClock.elapsedRealtime() + 30000, 30000L, mPendingIntent);
            if (DEBUG) {
                Log.d(TAG, "Routine: Alarm set at " + (((SystemClock.elapsedRealtime() + 30000) - SystemClock.elapsedRealtime()) / 1000) + " seconds from now");
            }
            mInterval += 30000;
        } else if (mIntervalBackOff / LIMIT_BACKOFF_MAX < 1) {
            mAlarmManager.set(2, SystemClock.elapsedRealtime() + mIntervalBackOff, mPendingIntent);
            if (DEBUG) {
                Log.d(TAG, "Routine: Alarm set at " + (mInterval / 1000) + " seconds from now");
            }
            mInterval += mIntervalBackOff;
            mIntervalBackOff *= 2;
        } else {
            mAlarmManager.setInexactRepeating(2, SystemClock.elapsedRealtime() + 240000, 240000L, mPendingIntent);
            if (DEBUG) {
                Log.d(TAG, "Reached the max value of 240 seconds from now");
            }
            mInterval += 240000;
        }
        if (mInterval >= INTERVAL_BT_OFF) {
            turnBluetoothOff();
        }
        ImWatchService.releaseAlarmWakeLock();
    }

    private void turnBluetoothOff() {
        if (DEBUG) {
            Log.d(TAG, "Interval has reached the BT_OFF limit");
        }
        if (mBtAction == BT_ACTION.NEED_TO_REBOOT) {
            if (DEBUG) {
                Log.e(TAG, "Turning BT OFF...");
            }
            ProfilesConnectionStatus.setBluetoothEnabled(false);
            this.mBtWasOn = mPrefs.getBoolean(mContext.getString(R.string.bt_enabled), false);
            if (mBinder != null) {
                try {
                    mBinder.setBluetoothPower(false);
                } catch (RemoteException e) {
                    e.printStackTrace();
                }
            }
            mAlarmManager.cancel(mPendingIntent);
            mBtAction = BT_ACTION.HAS_REBOOTED;
            mAlarmManager.cancel(mPendingIntent);
        }
        mInterval = INTERVAL_BT_OFF;
    }

    private void turnBluetoothOn() {
        if (DEBUG) {
            Log.d(TAG, "Turning BT On..");
        }
        ProfilesConnectionStatus.setBluetoothEnabled(true);
        try {
            mBinder.setBluetoothPower(this.mBtWasOn);
        } catch (RemoteException e) {
            e.printStackTrace();
        }
    }

    public void connectedEvent() {
        if (mIsScreenOn) {
            return;
        }
        setAlarmToMaxInterval();
    }

    public void disconnectedEvent() {
        if (!mIsScreenOn) {
            resetAlarm();
        }
        if (DEBUG) {
            Log.d(TAG, "Resetting alarms...");
        }
    }

    public void screenOff(Context context) {
        init(context);
        if (DEBUG) {
            Log.d(TAG, "Screen OFF");
        }
        mInterval = 30000L;
        if (isSmartTetheringEnabled()) {
            if (ImAgentStatus.getImAgentRunning()) {
                Log.w(TAG, "imAgent is running. Waiting...");
            } else if (ProfilesConnectionStatus.isTetheringEnabled()) {
                TetheringConnectionStatus.changeTetheringState(TetheringConnectionStatus.PAN_STATUS.OFF, context);
            } else {
                TetheringConnectionStatus.changeTetheringState(TetheringConnectionStatus.PAN_STATUS.DISABLED, context);
            }
        }
        setAlarm();
        mIsScreenOn = false;
    }

    public void screenOn(Context context) {
        if (mBtAction == BT_ACTION.HAS_REBOOTED) {
            turnBluetoothOn();
        }
        init(context);
        if (isSmartTetheringEnabled()) {
            if (!ProfilesConnectionStatus.isTetheringEnabled() || ProfilesConnectionStatus.isTetheringConnected()) {
                TetheringConnectionStatus.changeTetheringState(TetheringConnectionStatus.PAN_STATUS.DISABLED, context);
            } else {
                TetheringConnectionStatus.changeTetheringState(TetheringConnectionStatus.PAN_STATUS.ON, context);
            }
        }
        mInterval = 30000L;
        mAlarmManager.cancel(mPendingIntent);
        mAlarmManager.setInexactRepeating(2, SystemClock.elapsedRealtime(), Configuration.NOTIFICATION_WAKE_LOCK_TIMEOUT_MILLIS, mPendingIntent);
        if (DEBUG) {
            Log.d(TAG, "Screen ON: Alarm setted at 10 seconds from now");
        }
        mIsScreenOn = true;
    }

    public void setAlarm(boolean z, boolean z2, boolean z3, boolean z4) {
        if (DEBUG) {
            Log.d(TAG, "PAN: Enabled: " + z + " Connected: " + z2 + "");
        }
        if (DEBUG) {
            Log.d(TAG, "HFP: Enabled: " + z3 + " Connected: " + z4 + "");
        }
        if (z2 || !z) {
            if (!z4 && z3 && !z2) {
                mBtAction = BT_ACTION.NEED_TO_REBOOT;
            }
        } else if (!z4) {
            mBtAction = BT_ACTION.NEED_TO_REBOOT;
        }
        setAlarm();
    }

    public void setAlarmToMaxInterval() {
        mInterval = 240000L;
        setAlarm();
    }
}
