package it.kynetics.imwatch.iws.receivers;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.RemoteException;
import android.preference.PreferenceManager;
import android.provider.Settings;
import android.util.Log;
import it.kynetics.imwatch.iws.IwsInterface;
import it.kynetics.imwatch.iws.R;
import it.kynetics.imwatch.util.HomeManager;
import it.kynetics.imwatch.util.SimpleChronometer;
import java.util.ArrayList;

/* loaded from: classes.dex */
public final class BatteryBroadcastReceiver extends BroadcastReceiver {
    private static final int HOME_SWITCH_BATTERY_THRESHOLD = 15;
    private static final int SCREEN_BRIGHTNESS_MIN_VALUE = 20;
    public static final int SCREEN_TIMEOUT_DEFAULT_VALUE = 15000;
    private static final int SCREEN_TIMEOUT_MIN_VALUE = 10000;
    private static final long WAIT_BEFORE_HOME_SWITCH_TIME = 30000;
    private final IwsInterface.Stub mBinder;
    private boolean mBtWasOn;
    private static final ComponentName LAUNCHER_COMPONENT_NAME = new ComponentName("it.imwatch.launcher.bertha", "it.imwatch.launcher.bertha.LauncherActivity");
    private static final ComponentName WATCH_COMPONENT_NAME = new ComponentName("it.kynetics.imwatch.watch", "it.kynetics.imwatch.watch.WatchActivity");
    private static final ComponentName MUSIC_COMPONENT_NAME = new ComponentName("it.kynetics.imwatch.music", "it.kynetics.imwatch.music.MediaPlaybackService");
    private static final ComponentName FIRSTBOOT_COMPONENT_NAME = new ComponentName("it.kynetics.imwatch.firstboot", "it.kynetics.imwatch.firstboot.ProgressDialogActivity");
    private static final String TAG = BatteryBroadcastReceiver.class.getSimpleName();
    private final IntentFilter mHomeIntentFilter = new IntentFilter();
    private final Intent mMusicServiceIntent = new Intent("android.intent.action.MAIN");
    private final SimpleChronometer mChrono = new SimpleChronometer();
    private ComponentName mComponentName = null;

    public BatteryBroadcastReceiver(IwsInterface.Stub stub) {
        this.mHomeIntentFilter.addAction("android.intent.action.MAIN");
        this.mHomeIntentFilter.addCategory("android.intent.category.HOME");
        this.mHomeIntentFilter.addCategory("android.intent.category.DEFAULT");
        this.mMusicServiceIntent.setComponent(MUSIC_COMPONENT_NAME);
        this.mBinder = stub;
    }

    private void changeLauncher(Context context) {
        Log.d(TAG, "Current Launcher: " + this.mComponentName);
        boolean equals = WATCH_COMPONENT_NAME.equals(this.mComponentName);
        ComponentName componentName = equals ? LAUNCHER_COMPONENT_NAME : WATCH_COMPONENT_NAME;
        Log.d(TAG, "Timer completed: changing HOME to " + componentName);
        if (equals) {
            setUserBrightness(context);
            setUserTimeout(context);
        } else {
            setLowestScreenBrightness(context);
            setLowestScreenTimeout(context);
        }
        HomeManager.setPreferredHome(context, componentName);
        Intent intent = new Intent("android.intent.action.MAIN");
        intent.setComponent(componentName);
        intent.setFlags(268435456);
        intent.putExtra("startFromBatteryReceiver", true);
        context.startActivity(intent);
        if (equals) {
            boolean z = PreferenceManager.getDefaultSharedPreferences(context).getBoolean(context.getString(R.string.bt_enabled), false);
            try {
                Log.w(TAG, "Turning BT " + this.mBtWasOn);
                this.mBinder.setBluetoothPower(this.mBtWasOn);
            } catch (RemoteException e) {
                Log.e(TAG, "Error changing BT power status back to " + (z ? "ON" : "OFF"), e);
            }
        } else {
            SharedPreferences defaultSharedPreferences = PreferenceManager.getDefaultSharedPreferences(context);
            try {
                Log.w(TAG, "Turning BT OFF");
                this.mBtWasOn = defaultSharedPreferences.getBoolean(context.getString(R.string.bt_enabled), false);
                this.mBinder.setBluetoothPower(false);
            } catch (RemoteException e2) {
                Log.e(TAG, "Error changing BT power status (going into LP mode)", e2);
            }
            Log.d(TAG, "Stopping music service: " + MUSIC_COMPONENT_NAME);
            try {
                context.stopService(this.mMusicServiceIntent);
            } catch (SecurityException e3) {
                Log.e(TAG, "Error trying to stop the music service", e3);
            }
        }
        this.mComponentName = componentName;
        this.mChrono.stop();
    }

    private ComponentName getPreferredHome(Context context) {
        PackageManager packageManager = context.getPackageManager();
        ArrayList arrayList = new ArrayList();
        arrayList.add(this.mHomeIntentFilter);
        ArrayList arrayList2 = new ArrayList();
        if (packageManager == null) {
            return null;
        }
        packageManager.getPreferredActivities(arrayList, arrayList2, null);
        if (arrayList2.isEmpty()) {
            return null;
        }
        Log.d(TAG, "Activities for HOME: " + arrayList2);
        return arrayList2.get(0);
    }

    private void setLowestScreenBrightness(Context context) {
        try {
            int i = Settings.System.getInt(context.getContentResolver(), "screen_brightness");
            SharedPreferences.Editor edit = PreferenceManager.getDefaultSharedPreferences(context).edit();
            edit.putInt(context.getString(R.string.screen_brightness), i);
            edit.commit();
            Log.d(TAG, "Changing screen brightness from " + i + " to 20");
        } catch (Settings.SettingNotFoundException e) {
        }
        Settings.System.putInt(context.getContentResolver(), "screen_brightness", 20);
    }

    private void setLowestScreenTimeout(Context context) {
        try {
            int i = Settings.System.getInt(context.getContentResolver(), "screen_off_timeout");
            SharedPreferences.Editor edit = PreferenceManager.getDefaultSharedPreferences(context).edit();
            edit.putInt(context.getString(R.string.screen_timeout), i);
            edit.commit();
            Log.d(TAG, "Changing screen timeout from " + i + " to 10000 seconds");
        } catch (Settings.SettingNotFoundException e) {
        }
        Settings.System.putInt(context.getContentResolver(), "screen_off_timeout", 10000);
    }

    private void setUserBrightness(Context context) {
        int i = PreferenceManager.getDefaultSharedPreferences(context).getInt(context.getString(R.string.screen_brightness), -1);
        if (i == -1) {
            Log.d(TAG, "User-defined brightness not found. Leaving the current one");
        } else {
            Log.d(TAG, "Restoring screen brightness to " + i);
            Settings.System.putInt(context.getContentResolver(), "screen_brightness", i);
        }
    }

    private void setUserTimeout(Context context) {
        int i = PreferenceManager.getDefaultSharedPreferences(context).getInt(context.getString(R.string.screen_timeout), SCREEN_TIMEOUT_DEFAULT_VALUE);
        Log.d(TAG, "Restoring screen timeout to " + i + " seconds");
        Settings.System.putInt(context.getContentResolver(), "screen_off_timeout", i);
    }

    private boolean shouldChangeHome(int i) {
        if (!stillInFirstboot()) {
            return WATCH_COMPONENT_NAME.equals(this.mComponentName) ? i > HOME_SWITCH_BATTERY_THRESHOLD : i <= HOME_SWITCH_BATTERY_THRESHOLD;
        }
        Log.d(TAG, "Firstboot not finished yet. Ignoring battery level");
        return false;
    }

    private boolean stillInFirstboot() {
        return this.mComponentName == null || FIRSTBOOT_COMPONENT_NAME.equals(this.mComponentName);
    }

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        if (this.mComponentName == null) {
            this.mComponentName = getPreferredHome(context);
        }
        String action = intent.getAction();
        boolean booleanExtra = intent.getBooleanExtra("DEBUG", false);
        if ("android.intent.action.BATTERY_CHANGED".equals(action)) {
            int intExtra = intent.getIntExtra("level", -1);
            int intExtra2 = intent.getIntExtra("scale", -1);
            if (intExtra < 0 || intExtra2 <= 0) {
                Log.e(TAG, "Unexpected battery level");
                return;
            }
            if (!shouldChangeHome((intExtra * 100) / intExtra2)) {
                if (this.mChrono.isRunning()) {
                    this.mChrono.stop();
                    Log.d(TAG, "Resetting battery threshold timer");
                    return;
                }
                return;
            }
            if (booleanExtra) {
                changeLauncher(context);
            }
            if (!this.mChrono.isRunning()) {
                Log.d(TAG, "Starting battery threshold timer");
                this.mChrono.startOrReset();
            } else if (this.mChrono.getElapsedTime() > WAIT_BEFORE_HOME_SWITCH_TIME) {
                changeLauncher(context);
            } else {
                Log.d(TAG, "Timer running: " + this.mChrono.getElapsedTime() + "ms");
            }
        }
    }
}
