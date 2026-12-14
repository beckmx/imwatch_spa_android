package com.android.server;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Binder;
import android.os.Handler;
import android.os.Hardware;
import android.os.IBinder;
import android.os.IHardwareService;
import android.os.Message;
import android.os.PowerManager;
import android.os.Process;
import android.os.RemoteException;
import android.os.SystemClock;
import android.util.Log;
import com.android.internal.app.IBatteryStats;
import com.android.server.am.BatteryStatsService;

/* loaded from: classes.dex */
public class HardwareService extends IHardwareService.Stub {
    static final int LIGHT_FLASH_NONE = 0;
    static final int LIGHT_FLASH_TIMED = 1;
    static final int LIGHT_ID_ATTENTION = 5;
    static final int LIGHT_ID_BACKLIGHT = 0;
    static final int LIGHT_ID_BATTERY = 3;
    static final int LIGHT_ID_BUTTONS = 2;
    static final int LIGHT_ID_KEYBOARD = 1;
    static final int LIGHT_ID_NOTIFICATIONS = 4;
    private static final String TAG = "HardwareService";
    private boolean mAttentionLightOn;
    private final IBatteryStats mBatteryStats;
    private final Context mContext;
    volatile Death mDeath;
    private Handler mH = new Handler() { // from class: com.android.server.HardwareService.1
        @Override // android.os.Handler
        public void handleMessage(Message msg) {
            synchronized (this) {
                if (HardwareService.this.mPulsing) {
                    HardwareService.this.mPulsing = false;
                    HardwareService.setLight_native(HardwareService.this.mNativePointer, 5, HardwareService.this.mAttentionLightOn ? -1 : 0, 0, 0, 0);
                }
            }
        }
    };
    BroadcastReceiver mIntentReceiver = new BroadcastReceiver() { // from class: com.android.server.HardwareService.2
        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            if (intent.getAction().equals("android.intent.action.SCREEN_OFF")) {
                HardwareService.this.doCancelVibrate();
            }
        }
    };
    private int mNativePointer;
    private boolean mPulsing;
    volatile VibrateThread mThread;
    volatile IBinder mToken;
    private final PowerManager.WakeLock mWakeLock;

    private static native void finalize_native(int i);

    private static native int init_native();

    /* JADX INFO: Access modifiers changed from: private */
    public static native void setLight_native(int i, int i2, int i3, int i4, int i5, int i6);

    static native void vibratorOff();

    static native void vibratorOn(long j);

    HardwareService(Context context) {
        vibratorOff();
        this.mNativePointer = init_native();
        this.mContext = context;
        PowerManager pm = (PowerManager) context.getSystemService("power");
        this.mWakeLock = pm.newWakeLock(1, TAG);
        this.mWakeLock.setReferenceCounted(true);
        this.mBatteryStats = BatteryStatsService.getService();
        IntentFilter filter = new IntentFilter();
        filter.addAction("android.intent.action.SCREEN_OFF");
        context.registerReceiver(this.mIntentReceiver, filter);
    }

    protected void finalize() throws Throwable {
        finalize_native(this.mNativePointer);
        super.finalize();
    }

    public void vibrate(long milliseconds) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.VIBRATE") != 0) {
            throw new SecurityException("Requires VIBRATE permission");
        }
        doCancelVibrate();
        vibratorOn(milliseconds);
    }

    private boolean isAll0(long[] pattern) {
        for (long j : pattern) {
            if (j != 0) {
                return false;
            }
        }
        return true;
    }

    public void vibratePattern(long[] pattern, int repeat, IBinder token) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.VIBRATE") != 0) {
            throw new SecurityException("Requires VIBRATE permission");
        }
        long identity = Binder.clearCallingIdentity();
        if (pattern != null) {
            try {
                if (pattern.length != 0 && !isAll0(pattern) && repeat < pattern.length && token != null) {
                    synchronized (this) {
                        Death death = new Death(token);
                        try {
                            token.linkToDeath(death, 0);
                            Thread oldThread = this.mThread;
                            if (oldThread != null) {
                                synchronized (this.mThread) {
                                    this.mThread.mDone = true;
                                    this.mThread.notify();
                                }
                            }
                            if (this.mDeath != null) {
                                this.mToken.unlinkToDeath(this.mDeath, 0);
                            }
                            this.mDeath = death;
                            this.mToken = token;
                            this.mThread = new VibrateThread(pattern, repeat);
                            this.mThread.start();
                        } catch (RemoteException e) {
                        }
                    }
                }
            } finally {
                Binder.restoreCallingIdentity(identity);
            }
        }
    }

    public void cancelVibrate() {
        this.mContext.enforceCallingOrSelfPermission("android.permission.VIBRATE", "cancelVibrate");
        long identity = Binder.clearCallingIdentity();
        try {
            doCancelVibrate();
        } finally {
            Binder.restoreCallingIdentity(identity);
        }
    }

    public boolean getFlashlightEnabled() {
        return Hardware.getFlashlightEnabled();
    }

    public void setFlashlightEnabled(boolean on) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.FLASHLIGHT") != 0 && this.mContext.checkCallingOrSelfPermission("android.permission.HARDWARE_TEST") != 0) {
            throw new SecurityException("Requires FLASHLIGHT or HARDWARE_TEST permission");
        }
        Hardware.setFlashlightEnabled(on);
    }

    public void enableCameraFlash(int milliseconds) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.CAMERA") != 0 && this.mContext.checkCallingOrSelfPermission("android.permission.HARDWARE_TEST") != 0) {
            throw new SecurityException("Requires CAMERA or HARDWARE_TEST permission");
        }
        Hardware.enableCameraFlash(milliseconds);
    }

    public void setBacklights(int brightness) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.HARDWARE_TEST") != 0) {
            throw new SecurityException("Requires HARDWARE_TEST permission");
        }
        int brightness2 = Math.max(brightness, 20);
        setLightBrightness_UNCHECKED(0, brightness2);
        setLightBrightness_UNCHECKED(1, brightness2);
        setLightBrightness_UNCHECKED(2, brightness2);
        long identity = Binder.clearCallingIdentity();
        try {
            this.mBatteryStats.noteScreenBrightness(brightness2);
        } catch (RemoteException e) {
            Log.w(TAG, "RemoteException calling noteScreenBrightness on BatteryStatsService", e);
        } finally {
            Binder.restoreCallingIdentity(identity);
        }
    }

    void setLightOff_UNCHECKED(int light) {
        setLight_native(this.mNativePointer, light, 0, 0, 0, 0);
    }

    void setLightBrightness_UNCHECKED(int light, int brightness) {
        int b = brightness & 255;
        setLight_native(this.mNativePointer, light, b | (-16777216) | (b << 16) | (b << 8), 0, 0, 0);
    }

    void setLightColor_UNCHECKED(int light, int color) {
        setLight_native(this.mNativePointer, light, color, 0, 0, 0);
    }

    void setLightFlashing_UNCHECKED(int light, int color, int mode, int onMS, int offMS) {
        setLight_native(this.mNativePointer, light, color, mode, onMS, offMS);
    }

    public void setAttentionLight(boolean on) {
        synchronized (this) {
            this.mAttentionLightOn = on;
            this.mPulsing = false;
            setLight_native(this.mNativePointer, 5, on ? -1 : 0, 0, 0, 0);
        }
    }

    public void pulseBreathingLight() {
        synchronized (this) {
            if (!this.mAttentionLightOn && !this.mPulsing) {
                this.mPulsing = true;
                setLight_native(this.mNativePointer, 5, -15724528, 0, 0, 0);
                this.mH.sendMessageDelayed(Message.obtain(this.mH, 1), 3000L);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void doCancelVibrate() {
        synchronized (this) {
            if (this.mThread != null) {
                synchronized (this.mThread) {
                    this.mThread.mDone = true;
                    this.mThread.notify();
                }
                this.mThread = null;
            }
            vibratorOff();
        }
    }

    private class VibrateThread extends Thread {
        boolean mDone;
        long[] mPattern;
        int mRepeat;

        VibrateThread(long[] pattern, int repeat) {
            this.mPattern = pattern;
            this.mRepeat = repeat;
            HardwareService.this.mWakeLock.acquire();
        }

        private void delay(long duration) {
            if (duration > 0) {
                long bedtime = SystemClock.uptimeMillis();
                do {
                    try {
                        wait(duration);
                    } catch (InterruptedException e) {
                    }
                    if (!this.mDone) {
                        duration = (duration - SystemClock.uptimeMillis()) - bedtime;
                    } else {
                        return;
                    }
                } while (duration > 0);
            }
        }

        @Override // java.lang.Thread, java.lang.Runnable
        public void run() {
            Process.setThreadPriority(-8);
            synchronized (this) {
                int index = 0;
                try {
                    long[] pattern = this.mPattern;
                    int len = pattern.length;
                    long duration = 0;
                    while (true) {
                        try {
                            int index2 = index;
                            if (!this.mDone) {
                                if (index2 < len) {
                                    int index3 = index2 + 1;
                                    duration += pattern[index2];
                                    index2 = index3;
                                }
                                delay(duration);
                                if (this.mDone) {
                                    break;
                                }
                                if (index2 < len) {
                                    index = index2 + 1;
                                    duration = pattern[index2];
                                    if (duration > 0) {
                                        HardwareService hardwareService = HardwareService.this;
                                        HardwareService.vibratorOn(duration);
                                    }
                                } else {
                                    if (this.mRepeat < 0) {
                                        break;
                                    }
                                    index = this.mRepeat;
                                    duration = 0;
                                }
                            } else {
                                break;
                            }
                        } catch (Throwable th) {
                            th = th;
                            throw th;
                        }
                    }
                    if (this.mDone) {
                        HardwareService hardwareService2 = HardwareService.this;
                        HardwareService.vibratorOff();
                    }
                    HardwareService.this.mWakeLock.release();
                    synchronized (HardwareService.this) {
                        if (HardwareService.this.mThread == this) {
                            HardwareService.this.mThread = null;
                        }
                    }
                } catch (Throwable th2) {
                    th = th2;
                }
            }
        }
    }

    private class Death implements IBinder.DeathRecipient {
        IBinder mMe;

        Death(IBinder me) {
            this.mMe = me;
        }

        @Override // android.os.IBinder.DeathRecipient
        public void binderDied() {
            synchronized (HardwareService.this) {
                if (this.mMe == HardwareService.this.mToken) {
                    HardwareService.this.doCancelVibrate();
                }
            }
        }
    }
}
