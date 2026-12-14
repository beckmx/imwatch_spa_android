package com.android.internal.policy.impl;

import android.R;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Message;
import android.provider.Settings;
import com.android.internal.app.ShutdownThread;
import com.android.internal.telephony.IccCard;
import com.google.android.collect.Lists;
import java.util.ArrayList;

/* loaded from: classes.dex */
public class KeyguardUpdateMonitor {
    private static final boolean DEBUG = false;
    private static final int LOW_BATTERY_THRESHOLD = 20;
    private static final int MSG_BATTERY_UPDATE = 302;
    private static final int MSG_CARRIER_INFO_UPDATE = 303;
    private static final int MSG_CONFIGURATION_CHANGED = 300;
    private static final int MSG_SIM_STATE_CHANGE = 304;
    private static final int MSG_TIME_UPDATE = 301;
    private static final String TAG = "KeyguardUpdateMonitor";
    private int mBatteryLevel;
    private ContentObserver mContentObserver;
    private final Context mContext;
    private boolean mDevicePluggedIn;
    private boolean mDeviceProvisioned;
    private boolean mInPortrait;
    private boolean mKeyboardOpen;
    private IccCard.State mSimState;
    private CharSequence mTelephonyPlmn;
    private CharSequence mTelephonySpn;
    private int mFailedAttempts = 0;
    private ArrayList<ConfigurationChangeCallback> mConfigurationChangeCallbacks = Lists.newArrayList();
    private ArrayList<InfoCallback> mInfoCallbacks = Lists.newArrayList();
    private ArrayList<SimStateCallback> mSimStateCallbacks = Lists.newArrayList();
    private Handler mHandler = new Handler() { // from class: com.android.internal.policy.impl.KeyguardUpdateMonitor.1
        @Override // android.os.Handler
        public void handleMessage(Message msg) {
            switch (msg.what) {
                case KeyguardUpdateMonitor.MSG_CONFIGURATION_CHANGED /* 300 */:
                    KeyguardUpdateMonitor.this.handleConfigurationChange();
                    break;
                case KeyguardUpdateMonitor.MSG_TIME_UPDATE /* 301 */:
                    KeyguardUpdateMonitor.this.handleTimeUpdate();
                    break;
                case KeyguardUpdateMonitor.MSG_BATTERY_UPDATE /* 302 */:
                    KeyguardUpdateMonitor.this.handleBatteryUpdate(msg.arg1, msg.arg2);
                    break;
                case KeyguardUpdateMonitor.MSG_CARRIER_INFO_UPDATE /* 303 */:
                    KeyguardUpdateMonitor.this.handleCarrierInfoUpdate();
                    break;
                case KeyguardUpdateMonitor.MSG_SIM_STATE_CHANGE /* 304 */:
                    KeyguardUpdateMonitor.this.handleSimStateChange((SimArgs) msg.obj);
                    break;
            }
        }
    };

    interface ConfigurationChangeCallback {
        void onKeyboardChange(boolean z);

        void onOrientationChange(boolean z);
    }

    interface InfoCallback {
        void onRefreshBatteryInfo(boolean z, boolean z2, int i);

        void onRefreshCarrierInfo(CharSequence charSequence, CharSequence charSequence2);

        void onTimeChanged();
    }

    interface SimStateCallback {
        void onSimStateChanged(IccCard.State state);
    }

    private static class SimArgs {
        public final IccCard.State simState;

        private SimArgs(Intent intent) {
            if (!"android.intent.action.SIM_STATE_CHANGED".equals(intent.getAction())) {
                throw new IllegalArgumentException("only handles intent ACTION_SIM_STATE_CHANGED");
            }
            String stateExtra = intent.getStringExtra("ss");
            if ("ABSENT".equals(stateExtra)) {
                this.simState = IccCard.State.ABSENT;
                return;
            }
            if ("READY".equals(stateExtra)) {
                this.simState = IccCard.State.READY;
                return;
            }
            if ("LOCKED".equals(stateExtra)) {
                String lockedReason = intent.getStringExtra(PhoneWindowManager.SYSTEM_DIALOG_REASON_KEY);
                if ("PIN".equals(lockedReason)) {
                    this.simState = IccCard.State.PIN_REQUIRED;
                    return;
                } else if ("PUK".equals(lockedReason)) {
                    this.simState = IccCard.State.PUK_REQUIRED;
                    return;
                } else {
                    this.simState = IccCard.State.UNKNOWN;
                    return;
                }
            }
            if ("NETWORK".equals(stateExtra)) {
                this.simState = IccCard.State.NETWORK_LOCKED;
            } else {
                this.simState = IccCard.State.UNKNOWN;
            }
        }

        public String toString() {
            return this.simState.toString();
        }
    }

    public KeyguardUpdateMonitor(Context context) {
        this.mSimState = IccCard.State.READY;
        this.mContext = context;
        this.mDeviceProvisioned = Settings.Secure.getInt(this.mContext.getContentResolver(), "device_provisioned", 0) != 0;
        if (!this.mDeviceProvisioned) {
            this.mContentObserver = new ContentObserver(this.mHandler) { // from class: com.android.internal.policy.impl.KeyguardUpdateMonitor.2
                @Override // android.database.ContentObserver
                public void onChange(boolean selfChange) {
                    super.onChange(selfChange);
                    KeyguardUpdateMonitor.this.mDeviceProvisioned = Settings.Secure.getInt(KeyguardUpdateMonitor.this.mContext.getContentResolver(), "device_provisioned", 0) != 0;
                    if (KeyguardUpdateMonitor.this.mDeviceProvisioned && KeyguardUpdateMonitor.this.mContentObserver != null) {
                        KeyguardUpdateMonitor.this.mContext.getContentResolver().unregisterContentObserver(KeyguardUpdateMonitor.this.mContentObserver);
                        KeyguardUpdateMonitor.this.mContentObserver = null;
                    }
                }
            };
            this.mContext.getContentResolver().registerContentObserver(Settings.Secure.getUriFor("device_provisioned"), DEBUG, this.mContentObserver);
            this.mDeviceProvisioned = Settings.Secure.getInt(this.mContext.getContentResolver(), "device_provisioned", 0) != 0;
        }
        this.mInPortrait = queryInPortrait();
        this.mKeyboardOpen = queryKeyboardOpen();
        this.mSimState = IccCard.State.READY;
        this.mDevicePluggedIn = true;
        this.mBatteryLevel = 100;
        this.mTelephonyPlmn = getDefaultPlmn();
        IntentFilter filter = new IntentFilter();
        filter.addAction("android.intent.action.CONFIGURATION_CHANGED");
        filter.addAction("android.intent.action.TIME_TICK");
        filter.addAction("android.intent.action.TIME_SET");
        filter.addAction("android.intent.action.BATTERY_CHANGED");
        filter.addAction("android.intent.action.TIMEZONE_CHANGED");
        filter.addAction("android.intent.action.SIM_STATE_CHANGED");
        filter.addAction("android.provider.Telephony.SPN_STRINGS_UPDATED");
        context.registerReceiver(new BroadcastReceiver() { // from class: com.android.internal.policy.impl.KeyguardUpdateMonitor.3
            @Override // android.content.BroadcastReceiver
            public void onReceive(Context context2, Intent intent) {
                String action = intent.getAction();
                if ("android.intent.action.CONFIGURATION_CHANGED".equals(action)) {
                    KeyguardUpdateMonitor.this.mHandler.sendMessage(KeyguardUpdateMonitor.this.mHandler.obtainMessage(KeyguardUpdateMonitor.MSG_CONFIGURATION_CHANGED));
                    return;
                }
                if ("android.intent.action.TIME_TICK".equals(action) || "android.intent.action.TIME_SET".equals(action) || "android.intent.action.TIMEZONE_CHANGED".equals(action)) {
                    KeyguardUpdateMonitor.this.mHandler.sendMessage(KeyguardUpdateMonitor.this.mHandler.obtainMessage(KeyguardUpdateMonitor.MSG_TIME_UPDATE));
                    return;
                }
                if ("android.provider.Telephony.SPN_STRINGS_UPDATED".equals(action)) {
                    KeyguardUpdateMonitor.this.mTelephonyPlmn = KeyguardUpdateMonitor.this.getTelephonyPlmnFrom(intent);
                    KeyguardUpdateMonitor.this.mTelephonySpn = KeyguardUpdateMonitor.this.getTelephonySpnFrom(intent);
                    KeyguardUpdateMonitor.this.mHandler.sendMessage(KeyguardUpdateMonitor.this.mHandler.obtainMessage(KeyguardUpdateMonitor.MSG_CARRIER_INFO_UPDATE));
                    return;
                }
                if ("android.intent.action.BATTERY_CHANGED".equals(action)) {
                    int pluggedInStatus = intent.getIntExtra("status", 1);
                    int batteryLevel = intent.getIntExtra("level", 0);
                    Message msg = KeyguardUpdateMonitor.this.mHandler.obtainMessage(KeyguardUpdateMonitor.MSG_BATTERY_UPDATE, pluggedInStatus, batteryLevel);
                    KeyguardUpdateMonitor.this.mHandler.sendMessage(msg);
                    return;
                }
                if ("android.intent.action.SIM_STATE_CHANGED".equals(action)) {
                    KeyguardUpdateMonitor.this.mHandler.sendMessage(KeyguardUpdateMonitor.this.mHandler.obtainMessage(KeyguardUpdateMonitor.MSG_SIM_STATE_CHANGE, new SimArgs(intent)));
                }
            }
        }, filter);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleConfigurationChange() {
        boolean inPortrait = queryInPortrait();
        if (this.mInPortrait != inPortrait) {
            this.mInPortrait = inPortrait;
            for (int i = 0; i < this.mConfigurationChangeCallbacks.size(); i++) {
                this.mConfigurationChangeCallbacks.get(i).onOrientationChange(inPortrait);
            }
        }
        boolean keyboardOpen = queryKeyboardOpen();
        if (this.mKeyboardOpen != keyboardOpen) {
            this.mKeyboardOpen = keyboardOpen;
            for (int i2 = 0; i2 < this.mConfigurationChangeCallbacks.size(); i2++) {
                this.mConfigurationChangeCallbacks.get(i2).onKeyboardChange(keyboardOpen);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleTimeUpdate() {
        for (int i = 0; i < this.mInfoCallbacks.size(); i++) {
            this.mInfoCallbacks.get(i).onTimeChanged();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleBatteryUpdate(int pluggedInStatus, int batteryLevel) {
        boolean pluggedIn = isPluggedIn(pluggedInStatus);
        if (isBatteryUpdateInteresting(pluggedIn, batteryLevel)) {
            this.mBatteryLevel = batteryLevel;
            this.mDevicePluggedIn = pluggedIn;
            for (int i = 0; i < this.mInfoCallbacks.size(); i++) {
                this.mInfoCallbacks.get(i).onRefreshBatteryInfo(shouldShowBatteryInfo(), pluggedIn, batteryLevel);
            }
        }
        if (batteryLevel == 0 && pluggedInStatus != 2 && pluggedInStatus != 1) {
            ShutdownThread.shutdown(this.mContext, DEBUG);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleCarrierInfoUpdate() {
        for (int i = 0; i < this.mInfoCallbacks.size(); i++) {
            this.mInfoCallbacks.get(i).onRefreshCarrierInfo(this.mTelephonyPlmn, this.mTelephonySpn);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleSimStateChange(SimArgs simArgs) {
        IccCard.State state = simArgs.simState;
        if (state != IccCard.State.UNKNOWN && state != this.mSimState) {
            this.mSimState = state;
            for (int i = 0; i < this.mSimStateCallbacks.size(); i++) {
                this.mSimStateCallbacks.get(i).onSimStateChanged(state);
            }
        }
    }

    private boolean isPluggedIn(int status) {
        if (status == 2 || status == 5) {
            return true;
        }
        return DEBUG;
    }

    private boolean isBatteryUpdateInteresting(boolean pluggedIn, int batteryLevel) {
        if (this.mDevicePluggedIn != pluggedIn) {
            return true;
        }
        if (pluggedIn && this.mBatteryLevel != batteryLevel) {
            return true;
        }
        if (!pluggedIn) {
            if (batteryLevel < LOW_BATTERY_THRESHOLD && this.mBatteryLevel >= LOW_BATTERY_THRESHOLD) {
                return true;
            }
            if (this.mBatteryLevel < LOW_BATTERY_THRESHOLD && batteryLevel >= LOW_BATTERY_THRESHOLD) {
                return true;
            }
        }
        return DEBUG;
    }

    boolean queryInPortrait() {
        Configuration configuration = this.mContext.getResources().getConfiguration();
        if (configuration.orientation == 1) {
            return true;
        }
        return DEBUG;
    }

    boolean queryKeyboardOpen() {
        Configuration configuration = this.mContext.getResources().getConfiguration();
        if (configuration.hardKeyboardHidden == 1) {
            return true;
        }
        return DEBUG;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public CharSequence getTelephonyPlmnFrom(Intent intent) {
        if (intent.getBooleanExtra("showPlmn", DEBUG)) {
            String plmn = intent.getStringExtra("plmn");
            return plmn != null ? plmn : getDefaultPlmn();
        }
        return null;
    }

    private CharSequence getDefaultPlmn() {
        return this.mContext.getResources().getText(R.string.config_clockFontFamily);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public CharSequence getTelephonySpnFrom(Intent intent) {
        String spn;
        if (!intent.getBooleanExtra("showSpn", DEBUG) || (spn = intent.getStringExtra("spn")) == null) {
            return null;
        }
        return spn;
    }

    public void removeCallback(Object observer) {
        this.mConfigurationChangeCallbacks.remove(observer);
        this.mInfoCallbacks.remove(observer);
        this.mSimStateCallbacks.remove(observer);
    }

    public void registerConfigurationChangeCallback(ConfigurationChangeCallback callback) {
        this.mConfigurationChangeCallbacks.add(callback);
    }

    public void registerInfoCallback(InfoCallback callback) {
        this.mInfoCallbacks.add(callback);
    }

    public void registerSimStateCallback(SimStateCallback callback) {
        this.mSimStateCallbacks.add(callback);
    }

    public IccCard.State getSimState() {
        return this.mSimState;
    }

    public void reportSimPinUnlocked() {
        this.mSimState = IccCard.State.READY;
    }

    public boolean isInPortrait() {
        return this.mInPortrait;
    }

    public boolean isKeyboardOpen() {
        return this.mKeyboardOpen;
    }

    public boolean isDevicePluggedIn() {
        return this.mDevicePluggedIn;
    }

    public int getBatteryLevel() {
        return this.mBatteryLevel;
    }

    public boolean shouldShowBatteryInfo() {
        if (this.mDevicePluggedIn || this.mBatteryLevel < LOW_BATTERY_THRESHOLD) {
            return true;
        }
        return DEBUG;
    }

    public CharSequence getTelephonyPlmn() {
        return this.mTelephonyPlmn;
    }

    public CharSequence getTelephonySpn() {
        return this.mTelephonySpn;
    }

    public boolean isDeviceProvisioned() {
        return this.mDeviceProvisioned;
    }

    public int getFailedAttempts() {
        return this.mFailedAttempts;
    }

    public void clearFailedAttempts() {
        this.mFailedAttempts = 0;
    }

    public void reportFailedAttempt() {
        this.mFailedAttempts++;
    }
}
