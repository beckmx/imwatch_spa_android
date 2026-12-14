package com.android.internal.policy.impl;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.StatusBarManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.LocalPowerManager;
import android.os.Message;
import android.os.PowerManager;
import android.os.SystemClock;
import android.telephony.TelephonyManager;
import android.util.EventLog;
import android.util.Log;
import android.view.WindowManagerImpl;
import android.view.WindowManagerPolicy;
import com.android.internal.policy.impl.KeyguardUpdateMonitor;
import com.android.internal.telephony.IccCard;
import com.android.internal.widget.LockPatternUtils;

/* loaded from: classes.dex */
public class KeyguardViewMediator implements KeyguardViewCallback, KeyguardUpdateMonitor.ConfigurationChangeCallback, KeyguardUpdateMonitor.SimStateCallback {
    protected static final int AWAKE_INTERVAL_DEFAULT_KEYBOARD_OPEN_MS = 10000;
    protected static final int AWAKE_INTERVAL_DEFAULT_MS = 5000;
    private static final boolean DBG_WAKE = true;
    private static final boolean DEBUG = false;
    private static final String DELAYED_KEYGUARD_ACTION = "com.android.internal.policy.impl.PhoneWindowManager.DELAYED_KEYGUARD";
    private static final int HIDE = 3;
    private static final int KEYGUARD_DELAY_MS = 0;
    private static final int KEYGUARD_DONE = 9;
    private static final int KEYGUARD_DONE_DRAWING = 10;
    private static final int KEYGUARD_DONE_DRAWING_TIMEOUT_MS = 2000;
    private static final int NOTIFY_SCREEN_OFF = 6;
    private static final int NOTIFY_SCREEN_ON = 7;
    private static final int RESET = 4;
    private static final int SHOW = 2;
    private static final String TAG = "KeyguardViewMediator";
    private static final int TIMEOUT = 1;
    private static final int VERIFY_UNLOCK = 5;
    private static final int WAKE_WHEN_READY = 8;
    private AlarmManager mAlarmManager;
    private PhoneWindowManager mCallback;
    private Context mContext;
    private int mDelayedShowingSequence;
    private WindowManagerPolicy.OnKeyguardExitResult mExitSecureCallback;
    private KeyguardViewManager mKeyguardViewManager;
    private KeyguardViewProperties mKeyguardViewProperties;
    private PowerManager mPM;
    LocalPowerManager mRealPowerManager;
    private StatusBarManager mStatusBarManager;
    private boolean mSystemReady;
    private KeyguardUpdateMonitor mUpdateMonitor;
    private Intent mUserPresentIntent;
    private PowerManager.WakeLock mWakeAndHandOff;
    private PowerManager.WakeLock mWakeLock;
    private int mWakelockSequence;
    private boolean mExternallyEnabled = DBG_WAKE;
    private boolean mNeedToReshowWhenReenabled = DEBUG;
    private boolean mShowing = DEBUG;
    private boolean mKeyboardOpen = DEBUG;
    private boolean mScreenOn = DEBUG;
    private boolean mWaitingUntilKeyguardVisible = DEBUG;
    private BroadcastReceiver mBroadCastReceiver = new BroadcastReceiver() { // from class: com.android.internal.policy.impl.KeyguardViewMediator.1
        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (action.equals(KeyguardViewMediator.DELAYED_KEYGUARD_ACTION)) {
                int sequence = intent.getIntExtra("seq", KeyguardViewMediator.KEYGUARD_DELAY_MS);
                if (KeyguardViewMediator.this.mDelayedShowingSequence == sequence) {
                    KeyguardViewMediator.this.doKeyguard();
                    return;
                }
                return;
            }
            if ("android.intent.action.PHONE_STATE".equals(action) && TelephonyManager.EXTRA_STATE_IDLE.equals(intent.getStringExtra("state")) && !KeyguardViewMediator.this.mScreenOn && KeyguardViewMediator.this.mExternallyEnabled) {
                KeyguardViewMediator.this.doKeyguard();
            }
        }
    };
    private Handler mHandler = new Handler() { // from class: com.android.internal.policy.impl.KeyguardViewMediator.2
        @Override // android.os.Handler
        public void handleMessage(Message msg) {
            switch (msg.what) {
                case KeyguardViewMediator.TIMEOUT /* 1 */:
                    KeyguardViewMediator.this.handleTimeout(msg.arg1);
                    break;
                case KeyguardViewMediator.SHOW /* 2 */:
                    KeyguardViewMediator.this.handleShow();
                    break;
                case KeyguardViewMediator.HIDE /* 3 */:
                    KeyguardViewMediator.this.handleHide();
                    break;
                case KeyguardViewMediator.RESET /* 4 */:
                    KeyguardViewMediator.this.handleReset();
                    break;
                case KeyguardViewMediator.VERIFY_UNLOCK /* 5 */:
                    KeyguardViewMediator.this.handleVerifyUnlock();
                    break;
                case KeyguardViewMediator.NOTIFY_SCREEN_OFF /* 6 */:
                    KeyguardViewMediator.this.handleNotifyScreenOff();
                    break;
                case KeyguardViewMediator.NOTIFY_SCREEN_ON /* 7 */:
                    KeyguardViewMediator.this.handleNotifyScreenOn();
                    break;
                case KeyguardViewMediator.WAKE_WHEN_READY /* 8 */:
                    KeyguardViewMediator.this.handleWakeWhenReady(msg.arg1);
                    break;
                case KeyguardViewMediator.KEYGUARD_DONE /* 9 */:
                    KeyguardViewMediator.this.handleKeyguardDone();
                    break;
                case KeyguardViewMediator.KEYGUARD_DONE_DRAWING /* 10 */:
                    KeyguardViewMediator.this.handleKeyguardDoneDrawing();
                    break;
            }
        }
    };

    public KeyguardViewMediator(Context context, PhoneWindowManager callback, LocalPowerManager powerManager) {
        this.mContext = context;
        this.mRealPowerManager = powerManager;
        this.mPM = (PowerManager) context.getSystemService("power");
        this.mWakeLock = this.mPM.newWakeLock(268435482, "keyguard");
        this.mWakeLock.setReferenceCounted(DEBUG);
        this.mWakeAndHandOff = this.mPM.newWakeLock(TIMEOUT, "keyguardWakeAndHandOff");
        this.mWakeAndHandOff.setReferenceCounted(DEBUG);
        IntentFilter filter = new IntentFilter();
        filter.addAction(DELAYED_KEYGUARD_ACTION);
        filter.addAction("android.intent.action.PHONE_STATE");
        context.registerReceiver(this.mBroadCastReceiver, filter);
        this.mAlarmManager = (AlarmManager) context.getSystemService("alarm");
        this.mCallback = callback;
        this.mUpdateMonitor = new KeyguardUpdateMonitor(context);
        this.mUpdateMonitor.registerConfigurationChangeCallback(this);
        this.mUpdateMonitor.registerSimStateCallback(this);
        this.mKeyguardViewProperties = new LockPatternKeyguardViewProperties(new LockPatternUtils(this.mContext.getContentResolver()), this.mUpdateMonitor);
        this.mKeyguardViewManager = new KeyguardViewManager(context, WindowManagerImpl.getDefault(), this, this.mKeyguardViewProperties, this.mUpdateMonitor);
        this.mUserPresentIntent = new Intent("android.intent.action.USER_PRESENT");
    }

    public void onSystemReady() {
        synchronized (this) {
            this.mSystemReady = DBG_WAKE;
            doKeyguard();
        }
    }

    public void onScreenTurnedOff(int why) {
        synchronized (this) {
            this.mScreenOn = DEBUG;
            if (this.mExitSecureCallback != null) {
                this.mExitSecureCallback.onKeyguardExitResult(DEBUG);
                this.mExitSecureCallback = null;
                if (!this.mExternallyEnabled) {
                    hideLocked();
                }
            } else if (this.mShowing) {
                notifyScreenOffLocked();
                resetStateLocked();
            } else if (why == SHOW) {
                long when = SystemClock.elapsedRealtime() + 0;
                Intent intent = new Intent(DELAYED_KEYGUARD_ACTION);
                intent.putExtra("seq", this.mDelayedShowingSequence);
                PendingIntent sender = PendingIntent.getBroadcast(this.mContext, KEYGUARD_DELAY_MS, intent, 268435456);
                this.mAlarmManager.set(SHOW, when, sender);
            } else {
                doKeyguard();
            }
        }
    }

    public void onScreenTurnedOn() {
        synchronized (this) {
            this.mScreenOn = DBG_WAKE;
            this.mDelayedShowingSequence += TIMEOUT;
            notifyScreenOnLocked();
        }
    }

    public void setKeyguardEnabled(boolean enabled) {
        synchronized (this) {
            this.mExternallyEnabled = enabled;
            if (!enabled && this.mShowing) {
                if (this.mExitSecureCallback == null) {
                    this.mNeedToReshowWhenReenabled = DBG_WAKE;
                    setStatusBarExpandable(DEBUG);
                    hideLocked();
                }
            } else if (enabled && this.mNeedToReshowWhenReenabled) {
                this.mNeedToReshowWhenReenabled = DEBUG;
                setStatusBarExpandable(DBG_WAKE);
                if (this.mExitSecureCallback != null) {
                    this.mExitSecureCallback.onKeyguardExitResult(DEBUG);
                    this.mExitSecureCallback = null;
                    resetStateLocked();
                } else {
                    showLocked();
                    this.mWaitingUntilKeyguardVisible = DBG_WAKE;
                    this.mHandler.sendEmptyMessageDelayed(KEYGUARD_DONE_DRAWING, 2000L);
                    while (this.mWaitingUntilKeyguardVisible) {
                        try {
                            wait();
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    }
                }
            }
        }
    }

    public void verifyUnlock(WindowManagerPolicy.OnKeyguardExitResult callback) {
        synchronized (this) {
            if (!this.mUpdateMonitor.isDeviceProvisioned()) {
                callback.onKeyguardExitResult(DEBUG);
            } else if (this.mExternallyEnabled) {
                Log.w(TAG, "verifyUnlock called when not externally disabled");
                callback.onKeyguardExitResult(DEBUG);
            } else if (this.mExitSecureCallback != null) {
                callback.onKeyguardExitResult(DEBUG);
            } else {
                this.mExitSecureCallback = callback;
                verifyUnlockLocked();
            }
        }
    }

    private void setStatusBarExpandable(boolean isExpandable) {
        if (this.mStatusBarManager == null) {
            this.mStatusBarManager = (StatusBarManager) this.mContext.getSystemService("statusbar");
        }
        this.mStatusBarManager.disable(isExpandable ? KEYGUARD_DELAY_MS : TIMEOUT);
    }

    public boolean isShowing() {
        return this.mShowing;
    }

    public boolean isInputRestricted() {
        return (this.mShowing || this.mNeedToReshowWhenReenabled) ? DBG_WAKE : DEBUG;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void doKeyguard() {
        synchronized (this) {
            if (this.mExternallyEnabled) {
                if (!this.mKeyguardViewManager.isShowing()) {
                    boolean provisioned = this.mUpdateMonitor.isDeviceProvisioned();
                    IccCard.State state = this.mUpdateMonitor.getSimState();
                    boolean lockedOrMissing = (state.isPinLocked() || state == IccCard.State.ABSENT) ? TIMEOUT : KEYGUARD_DELAY_MS;
                    if (lockedOrMissing || provisioned) {
                        showLocked();
                    }
                }
            }
        }
    }

    private void resetStateLocked() {
        Message msg = this.mHandler.obtainMessage(RESET);
        this.mHandler.sendMessage(msg);
    }

    private void verifyUnlockLocked() {
        this.mHandler.sendEmptyMessage(VERIFY_UNLOCK);
    }

    private void notifyScreenOffLocked() {
        this.mHandler.sendEmptyMessage(NOTIFY_SCREEN_OFF);
    }

    private void notifyScreenOnLocked() {
        this.mHandler.sendEmptyMessage(NOTIFY_SCREEN_ON);
    }

    private void wakeWhenReadyLocked(int keyCode) {
        Log.d(TAG, "wakeWhenReadyLocked(" + keyCode + ")");
        this.mWakeAndHandOff.acquire();
        Message msg = this.mHandler.obtainMessage(WAKE_WHEN_READY, keyCode, KEYGUARD_DELAY_MS);
        this.mHandler.sendMessage(msg);
    }

    private void showLocked() {
        Message msg = this.mHandler.obtainMessage(SHOW);
        this.mHandler.sendMessage(msg);
    }

    private void hideLocked() {
        Message msg = this.mHandler.obtainMessage(HIDE);
        this.mHandler.sendMessage(msg);
    }

    @Override // com.android.internal.policy.impl.KeyguardUpdateMonitor.ConfigurationChangeCallback
    public void onOrientationChange(boolean inPortrait) {
    }

    @Override // com.android.internal.policy.impl.KeyguardUpdateMonitor.ConfigurationChangeCallback
    public void onKeyboardChange(boolean isKeyboardOpen) {
        this.mKeyboardOpen = isKeyboardOpen;
        if (this.mKeyboardOpen && !this.mKeyguardViewProperties.isSecure() && this.mKeyguardViewManager.isShowing()) {
            keyguardDone(DBG_WAKE);
        }
    }

    /* renamed from: com.android.internal.policy.impl.KeyguardViewMediator$3, reason: invalid class name */
    static /* synthetic */ class AnonymousClass3 {
        static final /* synthetic */ int[] $SwitchMap$com$android$internal$telephony$IccCard$State = new int[IccCard.State.values().length];

        static {
            try {
                $SwitchMap$com$android$internal$telephony$IccCard$State[IccCard.State.ABSENT.ordinal()] = KeyguardViewMediator.TIMEOUT;
            } catch (NoSuchFieldError e) {
            }
            try {
                $SwitchMap$com$android$internal$telephony$IccCard$State[IccCard.State.PIN_REQUIRED.ordinal()] = KeyguardViewMediator.SHOW;
            } catch (NoSuchFieldError e2) {
            }
            try {
                $SwitchMap$com$android$internal$telephony$IccCard$State[IccCard.State.PUK_REQUIRED.ordinal()] = KeyguardViewMediator.HIDE;
            } catch (NoSuchFieldError e3) {
            }
            try {
                $SwitchMap$com$android$internal$telephony$IccCard$State[IccCard.State.READY.ordinal()] = KeyguardViewMediator.RESET;
            } catch (NoSuchFieldError e4) {
            }
        }
    }

    @Override // com.android.internal.policy.impl.KeyguardUpdateMonitor.SimStateCallback
    public void onSimStateChanged(IccCard.State simState) {
        switch (AnonymousClass3.$SwitchMap$com$android$internal$telephony$IccCard$State[simState.ordinal()]) {
            case TIMEOUT /* 1 */:
                if (!this.mUpdateMonitor.isDeviceProvisioned()) {
                    if (!isShowing()) {
                        doKeyguard();
                        break;
                    } else {
                        resetStateLocked();
                        break;
                    }
                }
                break;
            case SHOW /* 2 */:
            case HIDE /* 3 */:
                if (!isShowing()) {
                    doKeyguard();
                    break;
                } else {
                    resetStateLocked();
                    break;
                }
            case RESET /* 4 */:
                if (isShowing()) {
                    resetStateLocked();
                    break;
                }
                break;
        }
    }

    public boolean onWakeKeyWhenKeyguardShowingTq(int keyCode) {
        if (!isWakeKeyWhenKeyguardShowing(keyCode)) {
            return DEBUG;
        }
        wakeWhenReadyLocked(keyCode);
        return DBG_WAKE;
    }

    private boolean isWakeKeyWhenKeyguardShowing(int keyCode) {
        switch (keyCode) {
            case 24:
            case 25:
            case 27:
            case 79:
            case 85:
            case 86:
            case 87:
            case 88:
            case 89:
            case 90:
            case 91:
                return DEBUG;
            default:
                return DBG_WAKE;
        }
    }

    @Override // com.android.internal.policy.impl.KeyguardViewCallback
    public void pokeWakelock() {
        pokeWakelock(this.mKeyboardOpen ? AWAKE_INTERVAL_DEFAULT_KEYBOARD_OPEN_MS : AWAKE_INTERVAL_DEFAULT_MS);
    }

    @Override // com.android.internal.policy.impl.KeyguardViewCallback
    public void pokeWakelock(int holdMs) {
        synchronized (this) {
            Log.d(TAG, "pokeWakelock(" + holdMs + ")");
            this.mWakeLock.acquire();
            this.mHandler.removeMessages(TIMEOUT);
            this.mWakelockSequence += TIMEOUT;
            Message msg = this.mHandler.obtainMessage(TIMEOUT, this.mWakelockSequence, KEYGUARD_DELAY_MS);
            this.mHandler.sendMessageDelayed(msg, holdMs);
        }
    }

    @Override // com.android.internal.policy.impl.KeyguardViewCallback
    public void keyguardDone(boolean authenticated) {
        synchronized (this) {
            EventLog.writeEvent(70000, SHOW);
            Message msg = this.mHandler.obtainMessage(KEYGUARD_DONE);
            this.mHandler.sendMessage(msg);
            if (authenticated) {
                this.mUpdateMonitor.clearFailedAttempts();
            }
            if (this.mExitSecureCallback != null) {
                this.mExitSecureCallback.onKeyguardExitResult(authenticated);
                this.mExitSecureCallback = null;
                if (authenticated) {
                    this.mExternallyEnabled = DBG_WAKE;
                    this.mNeedToReshowWhenReenabled = DEBUG;
                    setStatusBarExpandable(DBG_WAKE);
                }
            }
        }
    }

    @Override // com.android.internal.policy.impl.KeyguardViewCallback
    public void keyguardDoneDrawing() {
        this.mHandler.sendEmptyMessage(KEYGUARD_DONE_DRAWING);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleKeyguardDone() {
        handleHide();
        this.mPM.userActivity(SystemClock.uptimeMillis(), DBG_WAKE);
        this.mWakeLock.release();
        this.mContext.sendBroadcast(this.mUserPresentIntent);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleKeyguardDoneDrawing() {
        synchronized (this) {
            if (this.mWaitingUntilKeyguardVisible) {
                this.mWaitingUntilKeyguardVisible = DEBUG;
                notifyAll();
                this.mHandler.removeMessages(KEYGUARD_DONE_DRAWING);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleTimeout(int seq) {
        synchronized (this) {
            if (seq == this.mWakelockSequence) {
                this.mWakeLock.release();
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleShow() {
        synchronized (this) {
            if (this.mSystemReady) {
                this.mRealPowerManager.enableUserActivity(DEBUG);
                this.mKeyguardViewManager.show();
                this.mShowing = DBG_WAKE;
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleHide() {
        synchronized (this) {
            this.mRealPowerManager.enableUserActivity(DBG_WAKE);
            this.mKeyguardViewManager.hide();
            this.mShowing = DEBUG;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleWakeWhenReady(int keyCode) {
        synchronized (this) {
            Log.d(TAG, "handleWakeWhenReady(" + keyCode + ")");
            this.mKeyguardViewManager.wakeWhenReadyTq(keyCode);
            this.mWakeAndHandOff.release();
            if (!this.mWakeLock.isHeld()) {
                Log.w(TAG, "mKeyguardViewManager.wakeWhenReadyTq did not poke wake lock");
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleReset() {
        synchronized (this) {
            this.mKeyguardViewManager.reset();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleVerifyUnlock() {
        synchronized (this) {
            this.mKeyguardViewManager.verifyUnlock();
            this.mShowing = DBG_WAKE;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleNotifyScreenOff() {
        synchronized (this) {
            this.mKeyguardViewManager.onScreenTurnedOff();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleNotifyScreenOn() {
        synchronized (this) {
            this.mKeyguardViewManager.onScreenTurnedOn();
        }
    }
}
