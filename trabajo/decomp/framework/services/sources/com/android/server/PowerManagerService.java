package com.android.server;

import android.app.ActivityManagerNative;
import android.app.IActivityManager;
import android.content.BroadcastReceiver;
import android.content.ContentQueryMap;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.os.Binder;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.IPowerManager;
import android.os.LocalPowerManager;
import android.os.Power;
import android.os.Process;
import android.os.RemoteException;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.EventLog;
import android.util.Log;
import android.view.WindowManagerPolicy;
import com.android.internal.app.IBatteryStats;
import com.android.server.Watchdog;
import com.android.server.WindowManagerService;
import com.android.server.am.BatteryStatsService;
import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Observable;
import java.util.Observer;

/* loaded from: classes.dex */
class PowerManagerService extends IPowerManager.Stub implements LocalPowerManager, Watchdog.Monitor {
    private static final int ALL_BRIGHT = 15;
    static final boolean ANIMATE_BUTTON_LIGHTS = false;
    static final boolean ANIMATE_KEYBOARD_LIGHTS = false;
    static final boolean ANIMATE_SCREEN_LIGHTS = true;
    static final int ANIM_STEPS = 15;
    private static final int BATTERY_LOW_BIT = 16;
    private static final int BUTTON_BRIGHT_BIT = 4;
    static final int INITIAL_BUTTON_BRIGHTNESS = 0;
    static final int INITIAL_KEYBOARD_BRIGHTNESS = 0;
    static final int INITIAL_SCREEN_BRIGHTNESS = 255;
    private static final int KEYBOARD_BRIGHT_BIT = 8;
    private static final int LIGHTS_MASK = 14;
    private static final int LOCK_MASK = 31;
    private static final boolean LOG_PARTIAL_WL = false;
    static final int LOG_POWER_PARTIAL_WAKE_STATE = 2729;
    static final int LOG_POWER_SCREEN_BROADCAST_DONE = 2726;
    static final int LOG_POWER_SCREEN_BROADCAST_SEND = 2725;
    static final int LOG_POWER_SCREEN_BROADCAST_STOP = 2727;
    static final int LOG_POWER_SCREEN_STATE = 2728;
    static final int LOG_POWER_SLEEP_REQUESTED = 2724;
    private static final boolean LOG_TOUCH_DOWNS = true;
    private static final int LONG_DIM_TIME = 7000;
    private static final int LONG_KEYLIGHT_DELAY = 6000;
    private static final int MEDIUM_KEYLIGHT_DELAY = 15000;
    static final String PARTIAL_NAME = "PowerManagerService";
    private static final int SCREEN_BRIGHT = 3;
    private static final int SCREEN_BRIGHT_BIT = 2;
    private static final int SCREEN_BUTTON_BRIGHT = 7;
    private static final int SCREEN_DIM = 1;
    private static final int SCREEN_OFF = 0;
    private static final int SCREEN_ON_BIT = 1;
    private static final int SHORT_KEYLIGHT_DELAY_DEFAULT = 6000;
    private static final String TAG = "PowerManagerService";
    private static final boolean mSpew = false;
    private final int MY_UID;
    private IActivityManager mActivityService;
    private BatteryService mBatteryService;
    private IBatteryStats mBatteryStats;
    private UnsynchronizedWakeLock mBroadcastWakeLock;
    private Context mContext;
    private int mDimDelay;
    private Handler mHandler;
    private HandlerThread mHandlerThread;
    private HardwareService mHardware;
    private int mKeylightDelay;
    private long mLastTouchDown;
    private LightAnimator mLightAnimator;
    private final LockList mLocks;
    private long mNextTimeout;
    private boolean mOffBecauseOfUser;
    private volatile WindowManagerPolicy mPolicy;
    private int mPowerState;
    private boolean mPreventScreenOn;
    private UnsynchronizedWakeLock mPreventScreenOnPartialLock;
    private int mScreenOffDelay;
    private Intent mScreenOffIntent;
    long mScreenOffStart;
    private long mScreenOffTime;
    private Intent mScreenOnIntent;
    long mScreenOnStart;
    private long mScreenOnStartTime;
    private long mScreenOnTime;
    private ContentQueryMap mSettings;
    private UnsynchronizedWakeLock mStayOnWhilePluggedInPartialLock;
    private UnsynchronizedWakeLock mStayOnWhilePluggedInScreenDimLock;
    private boolean mStillNeedSleepNotification;
    private TimeoutTask mTimeoutTask;
    private int mTotalDelaySetting;
    private long mTotalTouchDownTime;
    private int mTouchCycles;
    private int mUserState;
    private int mWakeLockState;
    private int mShortKeylightDelay = 6000;
    private boolean mDoneBooting = false;
    private int mStayOnConditions = 0;
    private int[] mBroadcastQueue = {-1, -1, -1};
    private int[] mBroadcastWhy = new int[3];
    private int mPartialCount = 0;
    private boolean mKeyboardVisible = false;
    private boolean mUserActivityAllowed = true;
    private long mLastEventTime = 0;
    private final BrightnessState mScreenBrightness = new BrightnessState(2);
    private final BrightnessState mKeyboardBrightness = new BrightnessState(8);
    private final BrightnessState mButtonBrightness = new BrightnessState(4);
    private boolean mIsPowered = false;
    private boolean mDimScreen = true;
    private volatile int mPokey = 0;
    private volatile boolean mPokeAwakeOnSet = false;
    private volatile boolean mInitComplete = false;
    private HashMap<IBinder, PokeLock> mPokeLocks = new HashMap<>();
    private int mScreenBrightnessOverride = -1;
    private Runnable mNotificationTask = new Runnable() { // from class: com.android.server.PowerManagerService.2
        @Override // java.lang.Runnable
        public void run() {
            int value;
            int why;
            WindowManagerPolicy policy;
            while (true) {
                synchronized (PowerManagerService.this.mLocks) {
                    value = PowerManagerService.this.mBroadcastQueue[0];
                    why = PowerManagerService.this.mBroadcastWhy[0];
                    for (int i = 0; i < 2; i++) {
                        PowerManagerService.this.mBroadcastQueue[i] = PowerManagerService.this.mBroadcastQueue[i + 1];
                        PowerManagerService.this.mBroadcastWhy[i] = PowerManagerService.this.mBroadcastWhy[i + 1];
                    }
                    policy = PowerManagerService.this.getPolicyLocked();
                }
                if (value == 1) {
                    PowerManagerService.this.mScreenOnStart = SystemClock.uptimeMillis();
                    policy.screenTurnedOn();
                    try {
                        ActivityManagerNative.getDefault().wakingUp();
                    } catch (RemoteException e) {
                    }
                    if (PowerManagerService.this.mContext == null || !ActivityManagerNative.isSystemReady()) {
                        synchronized (PowerManagerService.this.mLocks) {
                            EventLog.writeEvent(PowerManagerService.LOG_POWER_SCREEN_BROADCAST_STOP, 2, Integer.valueOf(PowerManagerService.this.mBroadcastWakeLock.mCount));
                            PowerManagerService.this.mBroadcastWakeLock.release();
                        }
                    } else {
                        PowerManagerService.this.mContext.sendOrderedBroadcast(PowerManagerService.this.mScreenOnIntent, null, PowerManagerService.this.mScreenOnBroadcastDone, PowerManagerService.this.mHandler, 0, null, null);
                    }
                } else if (value == 0) {
                    PowerManagerService.this.mScreenOffStart = SystemClock.uptimeMillis();
                    policy.screenTurnedOff(why);
                    try {
                        ActivityManagerNative.getDefault().goingToSleep();
                    } catch (RemoteException e2) {
                    }
                    if (PowerManagerService.this.mContext == null || !ActivityManagerNative.isSystemReady()) {
                        synchronized (PowerManagerService.this.mLocks) {
                            EventLog.writeEvent(PowerManagerService.LOG_POWER_SCREEN_BROADCAST_STOP, 3, Integer.valueOf(PowerManagerService.this.mBroadcastWakeLock.mCount));
                            PowerManagerService.this.mBroadcastWakeLock.release();
                        }
                    } else {
                        PowerManagerService.this.mContext.sendOrderedBroadcast(PowerManagerService.this.mScreenOffIntent, null, PowerManagerService.this.mScreenOffBroadcastDone, PowerManagerService.this.mHandler, 0, null, null);
                    }
                } else {
                    return;
                }
            }
        }
    };
    private BroadcastReceiver mScreenOnBroadcastDone = new BroadcastReceiver() { // from class: com.android.server.PowerManagerService.3
        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            synchronized (PowerManagerService.this.mLocks) {
                EventLog.writeEvent(PowerManagerService.LOG_POWER_SCREEN_BROADCAST_DONE, 1, Long.valueOf(SystemClock.uptimeMillis() - PowerManagerService.this.mScreenOnStart), Integer.valueOf(PowerManagerService.this.mBroadcastWakeLock.mCount));
                PowerManagerService.this.mBroadcastWakeLock.release();
            }
        }
    };
    private BroadcastReceiver mScreenOffBroadcastDone = new BroadcastReceiver() { // from class: com.android.server.PowerManagerService.4
        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            synchronized (PowerManagerService.this.mLocks) {
                EventLog.writeEvent(PowerManagerService.LOG_POWER_SCREEN_BROADCAST_DONE, 0, Long.valueOf(SystemClock.uptimeMillis() - PowerManagerService.this.mScreenOffStart), Integer.valueOf(PowerManagerService.this.mBroadcastWakeLock.mCount));
                PowerManagerService.this.mBroadcastWakeLock.release();
            }
        }
    };
    private Runnable mForceReenableScreenTask = new Runnable() { // from class: com.android.server.PowerManagerService.5
        @Override // java.lang.Runnable
        public void run() {
            PowerManagerService.this.forceReenableScreen();
        }
    };

    private class UnsynchronizedWakeLock {
        int mFlags;
        boolean mRefCounted;
        String mTag;
        int mCount = 0;
        IBinder mToken = new Binder();

        UnsynchronizedWakeLock(int flags, String tag, boolean refCounted) {
            this.mFlags = flags;
            this.mTag = tag;
            this.mRefCounted = refCounted;
        }

        public void acquire() {
            if (this.mRefCounted) {
                int i = this.mCount;
                this.mCount = i + 1;
                if (i != 0) {
                    return;
                }
            }
            long ident = Binder.clearCallingIdentity();
            try {
                PowerManagerService.this.acquireWakeLockLocked(this.mFlags, this.mToken, PowerManagerService.this.MY_UID, this.mTag);
            } finally {
                Binder.restoreCallingIdentity(ident);
            }
        }

        /* JADX WARN: Code restructure failed: missing block: B:4:0x000a, code lost:
        
            if (r0 == 0) goto L6;
         */
        /*
            Code decompiled incorrectly, please refer to instructions dump.
            To view partially-correct add '--show-bad-code' argument
        */
        public void release() {
            /*
                r3 = this;
                boolean r0 = r3.mRefCounted
                if (r0 == 0) goto Lc
                int r0 = r3.mCount
                r1 = 1
                int r0 = r0 - r1
                r3.mCount = r0
                if (r0 != 0) goto L14
            Lc:
                com.android.server.PowerManagerService r0 = com.android.server.PowerManagerService.this
                android.os.IBinder r1 = r3.mToken
                r2 = 0
                com.android.server.PowerManagerService.access$400(r0, r1, r2)
            L14:
                int r0 = r3.mCount
                if (r0 >= 0) goto L33
                java.lang.RuntimeException r0 = new java.lang.RuntimeException
                java.lang.StringBuilder r1 = new java.lang.StringBuilder
                r1.<init>()
                java.lang.String r2 = "WakeLock under-locked "
                java.lang.StringBuilder r1 = r1.append(r2)
                java.lang.String r2 = r3.mTag
                java.lang.StringBuilder r1 = r1.append(r2)
                java.lang.String r1 = r1.toString()
                r0.<init>(r1)
                throw r0
            L33:
                return
            */
            throw new UnsupportedOperationException("Method not decompiled: com.android.server.PowerManagerService.UnsynchronizedWakeLock.release():void");
        }

        public String toString() {
            return "UnsynchronizedWakeLock(mFlags=0x" + Integer.toHexString(this.mFlags) + " mCount=" + this.mCount + ")";
        }
    }

    private final class BatteryReceiver extends BroadcastReceiver {
        private BatteryReceiver() {
        }

        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            synchronized (PowerManagerService.this.mLocks) {
                boolean wasPowered = PowerManagerService.this.mIsPowered;
                PowerManagerService.this.mIsPowered = PowerManagerService.this.mBatteryService.isPowered();
                if (PowerManagerService.this.mIsPowered != wasPowered) {
                    PowerManagerService.this.updateWakeLockLocked();
                    synchronized (PowerManagerService.this.mLocks) {
                        boolean savedActivityAllowed = PowerManagerService.this.mUserActivityAllowed;
                        PowerManagerService.this.mUserActivityAllowed = true;
                        PowerManagerService.this.userActivity(SystemClock.uptimeMillis(), false);
                        PowerManagerService.this.mUserActivityAllowed = savedActivityAllowed;
                    }
                }
            }
        }
    }

    public void setStayOnSetting(int val) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.WRITE_SETTINGS", null);
        Settings.System.putInt(this.mContext.getContentResolver(), "stay_on_while_plugged_in", val);
    }

    private class SettingsObserver implements Observer {
        private SettingsObserver() {
        }

        private int getInt(String name) {
            return PowerManagerService.this.mSettings.getValues(name).getAsInteger("value").intValue();
        }

        @Override // java.util.Observer
        public void update(Observable o, Object arg) {
            synchronized (PowerManagerService.this.mLocks) {
                PowerManagerService.this.mStayOnConditions = getInt("stay_on_while_plugged_in");
                PowerManagerService.this.updateWakeLockLocked();
                PowerManagerService.this.mTotalDelaySetting = getInt("screen_off_timeout");
                PowerManagerService.this.setScreenOffTimeoutsLocked();
            }
        }
    }

    PowerManagerService() {
        this.mLocks = new LockList();
        this.mTimeoutTask = new TimeoutTask();
        this.mLightAnimator = new LightAnimator();
        long token = Binder.clearCallingIdentity();
        this.MY_UID = Binder.getCallingUid();
        Binder.restoreCallingIdentity(token);
        Power.setLastUserActivityTimeout(604800000L);
        this.mPowerState = 0;
        this.mUserState = 0;
        Watchdog.getInstance().addMonitor(this);
        this.mScreenOnStartTime = SystemClock.elapsedRealtime();
    }

    void init(Context context, HardwareService hardware, IActivityManager activity, BatteryService battery) {
        this.mHardware = hardware;
        this.mContext = context;
        this.mActivityService = activity;
        this.mBatteryStats = BatteryStatsService.getService();
        this.mBatteryService = battery;
        this.mHandlerThread = new HandlerThread("PowerManagerService") { // from class: com.android.server.PowerManagerService.1
            @Override // android.os.HandlerThread
            protected void onLooperPrepared() {
                super.onLooperPrepared();
                PowerManagerService.this.initInThread();
            }
        };
        this.mHandlerThread.start();
        synchronized (this.mHandlerThread) {
            while (!this.mInitComplete) {
                try {
                    this.mHandlerThread.wait();
                } catch (InterruptedException e) {
                }
            }
        }
    }

    void initInThread() {
        this.mHandler = new Handler();
        this.mBroadcastWakeLock = new UnsynchronizedWakeLock(1, "sleep_broadcast", true);
        this.mStayOnWhilePluggedInScreenDimLock = new UnsynchronizedWakeLock(6, "StayOnWhilePluggedIn Screen Dim", false);
        this.mStayOnWhilePluggedInPartialLock = new UnsynchronizedWakeLock(1, "StayOnWhilePluggedIn Partial", false);
        this.mPreventScreenOnPartialLock = new UnsynchronizedWakeLock(1, "PreventScreenOn Partial", false);
        this.mScreenOnIntent = new Intent("android.intent.action.SCREEN_ON");
        this.mScreenOnIntent.addFlags(1073741824);
        this.mScreenOffIntent = new Intent("android.intent.action.SCREEN_OFF");
        this.mScreenOffIntent.addFlags(1073741824);
        ContentResolver resolver = this.mContext.getContentResolver();
        Cursor settingsCursor = resolver.query(Settings.System.CONTENT_URI, null, "(name=?) or (name=?) or (name=?)", new String[]{"stay_on_while_plugged_in", "screen_off_timeout", "dim_screen"}, null);
        this.mSettings = new ContentQueryMap(settingsCursor, "name", true, this.mHandler);
        SettingsObserver settingsObserver = new SettingsObserver();
        this.mSettings.addObserver(settingsObserver);
        settingsObserver.update(this.mSettings, null);
        IntentFilter filter = new IntentFilter();
        filter.addAction("android.intent.action.BATTERY_CHANGED");
        this.mContext.registerReceiver(new BatteryReceiver(), filter);
        IntentFilter gservicesChangedFilter = new IntentFilter("com.google.gservices.intent.action.GSERVICES_CHANGED");
        this.mContext.registerReceiver(new GservicesChangedReceiver(), gservicesChangedFilter);
        updateGservicesValues();
        setPowerState(15);
        synchronized (this.mHandlerThread) {
            this.mInitComplete = true;
            this.mHandlerThread.notifyAll();
        }
    }

    private class WakeLock implements IBinder.DeathRecipient {
        boolean activated = true;
        final IBinder binder;
        final int flags;
        int minState;
        final int monitorType;
        final String tag;
        final int uid;

        WakeLock(int f, IBinder b, String t, int u) {
            this.flags = f;
            this.binder = b;
            this.tag = t;
            this.uid = u == PowerManagerService.this.MY_UID ? 1000 : u;
            if (u != PowerManagerService.this.MY_UID || (!"KEEP_SCREEN_ON_FLAG".equals(this.tag) && !"KeyInputQueue".equals(this.tag))) {
                this.monitorType = (f & PowerManagerService.LOCK_MASK) == 1 ? 0 : 1;
            } else {
                this.monitorType = -1;
            }
            try {
                b.linkToDeath(this, 0);
            } catch (RemoteException e) {
                binderDied();
            }
        }

        @Override // android.os.IBinder.DeathRecipient
        public void binderDied() {
            synchronized (PowerManagerService.this.mLocks) {
                PowerManagerService.this.releaseWakeLockLocked(this.binder, true);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateWakeLockLocked() {
        if (this.mStayOnConditions != 0 && this.mBatteryService.isPowered(this.mStayOnConditions)) {
            this.mStayOnWhilePluggedInScreenDimLock.acquire();
            this.mStayOnWhilePluggedInPartialLock.acquire();
        } else {
            this.mStayOnWhilePluggedInScreenDimLock.release();
            this.mStayOnWhilePluggedInPartialLock.release();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean isScreenLock(int flags) {
        int n = flags & LOCK_MASK;
        return n == 26 || n == 10 || n == 6;
    }

    public void acquireWakeLock(int flags, IBinder lock, String tag) {
        int uid = Binder.getCallingUid();
        if (uid != Process.myUid()) {
            this.mContext.enforceCallingOrSelfPermission("android.permission.WAKE_LOCK", null);
        }
        long ident = Binder.clearCallingIdentity();
        try {
            synchronized (this.mLocks) {
                acquireWakeLockLocked(flags, lock, uid, tag);
            }
        } finally {
            Binder.restoreCallingIdentity(ident);
        }
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    public void acquireWakeLockLocked(int flags, IBinder lock, int uid, String tag) {
        WakeLock wl;
        boolean newlock;
        int acquireUid = -1;
        String acquireName = null;
        int acquireType = -1;
        int index = this.mLocks.getIndex(lock);
        if (index < 0) {
            wl = new WakeLock(flags, lock, tag, uid);
            switch (wl.flags & LOCK_MASK) {
                case 1:
                    this.mLocks.addLock(wl);
                    newlock = true;
                    break;
                case WindowManagerService.H.REMOVE_STARTING /* 6 */:
                    wl.minState = 1;
                    this.mLocks.addLock(wl);
                    newlock = true;
                    break;
                case 10:
                    wl.minState = 3;
                    this.mLocks.addLock(wl);
                    newlock = true;
                    break;
                case 26:
                    wl.minState = this.mKeyboardVisible ? 15 : 7;
                    this.mLocks.addLock(wl);
                    newlock = true;
                    break;
                default:
                    Log.e("PowerManagerService", "bad wakelock type for lock '" + tag + "'  flags=" + flags);
                    break;
            }
            return;
        }
        wl = this.mLocks.get(index);
        newlock = false;
        if (isScreenLock(flags)) {
            if ((wl.flags & 268435456) != 0) {
                int i = this.mWakeLockState;
                this.mWakeLockState = this.mLocks.reactivateScreenLocksLocked();
            } else {
                this.mWakeLockState = (this.mUserState | this.mWakeLockState) & this.mLocks.gatherState();
            }
            setPowerState(this.mWakeLockState | this.mUserState);
        } else if ((flags & LOCK_MASK) == 1) {
            if (newlock) {
                this.mPartialCount++;
                if (this.mPartialCount == 1) {
                }
            }
            Power.acquireWakeLock(1, "PowerManagerService");
        }
        if (newlock) {
            acquireUid = wl.uid;
            acquireName = wl.tag;
            acquireType = wl.monitorType;
        }
        if (acquireType >= 0) {
            try {
                this.mBatteryStats.noteStartWakelock(acquireUid, acquireName, acquireType);
            } catch (RemoteException e) {
            }
        }
    }

    public void releaseWakeLock(IBinder lock) {
        int uid = Binder.getCallingUid();
        if (uid != Process.myUid()) {
            this.mContext.enforceCallingOrSelfPermission("android.permission.WAKE_LOCK", null);
        }
        synchronized (this.mLocks) {
            releaseWakeLockLocked(lock, false);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void releaseWakeLockLocked(IBinder lock, boolean death) {
        WakeLock wl = this.mLocks.removeLock(lock);
        if (wl != null) {
            if (isScreenLock(wl.flags)) {
                this.mWakeLockState = this.mLocks.gatherState();
                if ((wl.flags & 536870912) != 0) {
                    userActivity(SystemClock.uptimeMillis(), false);
                }
                setPowerState(this.mWakeLockState | this.mUserState);
            } else if ((wl.flags & LOCK_MASK) == 1) {
                this.mPartialCount--;
                if (this.mPartialCount == 0) {
                    Power.releaseWakeLock("PowerManagerService");
                }
            }
            wl.binder.unlinkToDeath(wl, 0);
            int releaseUid = wl.uid;
            String releaseName = wl.tag;
            int releaseType = wl.monitorType;
            if (releaseType >= 0) {
                long origId = Binder.clearCallingIdentity();
                try {
                    this.mBatteryStats.noteStopWakelock(releaseUid, releaseName, releaseType);
                } catch (RemoteException e) {
                } finally {
                    Binder.restoreCallingIdentity(origId);
                }
            }
        }
    }

    private class PokeLock implements IBinder.DeathRecipient {
        boolean awakeOnSet;
        IBinder binder;
        int pokey;
        String tag;

        PokeLock(int p, IBinder b, String t) {
            this.pokey = p;
            this.binder = b;
            this.tag = t;
            try {
                b.linkToDeath(this, 0);
            } catch (RemoteException e) {
                binderDied();
            }
        }

        @Override // android.os.IBinder.DeathRecipient
        public void binderDied() {
            PowerManagerService.this.setPokeLock(0, this.binder, this.tag);
        }
    }

    public void setPokeLock(int pokey, IBinder token, String tag) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.DEVICE_POWER", null);
        if (token == null) {
            Log.e("PowerManagerService", "setPokeLock got null token for tag='" + tag + "'");
            return;
        }
        if ((pokey & 6) == 6) {
            throw new IllegalArgumentException("setPokeLock can't have both POKE_LOCK_SHORT_TIMEOUT and POKE_LOCK_MEDIUM_TIMEOUT");
        }
        synchronized (this.mLocks) {
            if (pokey != 0) {
                PokeLock p = this.mPokeLocks.get(token);
                int oldPokey = 0;
                if (p != null) {
                    oldPokey = p.pokey;
                    p.pokey = pokey;
                } else {
                    p = new PokeLock(pokey, token, tag);
                    this.mPokeLocks.put(token, p);
                }
                int oldTimeout = oldPokey & 6;
                int newTimeout = pokey & 6;
                if ((this.mPowerState & 1) == 0 && oldTimeout != newTimeout) {
                    p.awakeOnSet = true;
                }
            } else {
                PokeLock rLock = this.mPokeLocks.remove(token);
                if (rLock != null) {
                    token.unlinkToDeath(rLock, 0);
                }
            }
            int oldPokey2 = this.mPokey;
            int cumulative = 0;
            boolean z = this.mPokeAwakeOnSet;
            boolean awakeOnSet = false;
            for (PokeLock p2 : this.mPokeLocks.values()) {
                cumulative |= p2.pokey;
                if (p2.awakeOnSet) {
                    awakeOnSet = true;
                }
            }
            this.mPokey = cumulative;
            this.mPokeAwakeOnSet = awakeOnSet;
            int oldCumulativeTimeout = oldPokey2 & 6;
            int newCumulativeTimeout = pokey & 6;
            if (oldCumulativeTimeout != newCumulativeTimeout) {
                setScreenOffTimeoutsLocked();
                setTimeoutLocked(SystemClock.uptimeMillis(), this.mTimeoutTask.nextState);
            }
        }
    }

    private static String lockType(int type) {
        switch (type) {
            case 1:
                return "PARTIAL_WAKE_LOCK      ";
            case WindowManagerService.H.REMOVE_STARTING /* 6 */:
                return "SCREEN_DIM_WAKE_LOCK   ";
            case 10:
                return "SCREEN_BRIGHT_WAKE_LOCK";
            case 26:
                return "FULL_WAKE_LOCK         ";
            default:
                return "???                    ";
        }
    }

    private static String dumpPowerState(int state) {
        return ((state & 8) != 0 ? "KEYBOARD_BRIGHT_BIT " : "") + ((state & 2) != 0 ? "SCREEN_BRIGHT_BIT " : "") + ((state & 1) != 0 ? "SCREEN_ON_BIT " : "") + ((state & 16) != 0 ? "BATTERY_LOW_BIT " : "");
    }

    public void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.DUMP") != 0) {
            pw.println("Permission Denial: can't dump PowerManager from from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid());
            return;
        }
        long now = SystemClock.uptimeMillis();
        pw.println("Power Manager State:");
        pw.println("  mIsPowered=" + this.mIsPowered + " mPowerState=" + this.mPowerState + " mScreenOffTime=" + (SystemClock.elapsedRealtime() - this.mScreenOffTime) + " ms");
        pw.println("  mPartialCount=" + this.mPartialCount);
        pw.println("  mWakeLockState=" + dumpPowerState(this.mWakeLockState));
        pw.println("  mUserState=" + dumpPowerState(this.mUserState));
        pw.println("  mPowerState=" + dumpPowerState(this.mPowerState));
        pw.println("  mLocks.gather=" + dumpPowerState(this.mLocks.gatherState()));
        pw.println("  mNextTimeout=" + this.mNextTimeout + " now=" + now + " " + ((this.mNextTimeout - now) / 1000) + "s from now");
        pw.println("  mDimScreen=" + this.mDimScreen + " mStayOnConditions=" + this.mStayOnConditions);
        pw.println("  mOffBecauseOfUser=" + this.mOffBecauseOfUser + " mUserState=" + this.mUserState);
        pw.println("  mBroadcastQueue={" + this.mBroadcastQueue[0] + ',' + this.mBroadcastQueue[1] + ',' + this.mBroadcastQueue[2] + "}");
        pw.println("  mBroadcastWhy={" + this.mBroadcastWhy[0] + ',' + this.mBroadcastWhy[1] + ',' + this.mBroadcastWhy[2] + "}");
        pw.println("  mPokey=" + this.mPokey + " mPokeAwakeonSet=" + this.mPokeAwakeOnSet);
        pw.println("  mKeyboardVisible=" + this.mKeyboardVisible + " mUserActivityAllowed=" + this.mUserActivityAllowed);
        pw.println("  mKeylightDelay=" + this.mKeylightDelay + " mDimDelay=" + this.mDimDelay + " mScreenOffDelay=" + this.mScreenOffDelay);
        pw.println("  mPreventScreenOn=" + this.mPreventScreenOn + "  mScreenBrightnessOverride=" + this.mScreenBrightnessOverride);
        pw.println("  mTotalDelaySetting=" + this.mTotalDelaySetting);
        pw.println("  mBroadcastWakeLock=" + this.mBroadcastWakeLock);
        pw.println("  mStayOnWhilePluggedInScreenDimLock=" + this.mStayOnWhilePluggedInScreenDimLock);
        pw.println("  mStayOnWhilePluggedInPartialLock=" + this.mStayOnWhilePluggedInPartialLock);
        pw.println("  mPreventScreenOnPartialLock=" + this.mPreventScreenOnPartialLock);
        this.mScreenBrightness.dump(pw, "  mScreenBrightness: ");
        this.mKeyboardBrightness.dump(pw, "  mKeyboardBrightness: ");
        this.mButtonBrightness.dump(pw, "  mButtonBrightness: ");
        int N = this.mLocks.size();
        pw.println();
        pw.println("mLocks.size=" + N + ":");
        for (int i = 0; i < N; i++) {
            WakeLock wl = this.mLocks.get(i);
            String type = lockType(wl.flags & LOCK_MASK);
            String acquireCausesWakeup = "";
            if ((wl.flags & 268435456) != 0) {
                acquireCausesWakeup = "ACQUIRE_CAUSES_WAKEUP ";
            }
            String activated = "";
            if (wl.activated) {
                activated = " activated";
            }
            pw.println("  " + type + " '" + wl.tag + "'" + acquireCausesWakeup + activated + " (minState=" + wl.minState + ")");
        }
        pw.println();
        pw.println("mPokeLocks.size=" + this.mPokeLocks.size() + ":");
        for (PokeLock p : this.mPokeLocks.values()) {
            pw.println("    poke lock '" + p.tag + "':" + ((p.pokey & 1) != 0 ? " POKE_LOCK_IGNORE_CHEEK_EVENTS" : "") + ((p.pokey & 8) != 0 ? " POKE_LOCK_IGNORE_TOUCH_AND_CHEEK_EVENTS" : "") + ((p.pokey & 2) != 0 ? " POKE_LOCK_SHORT_TIMEOUT" : "") + ((p.pokey & 4) != 0 ? " POKE_LOCK_MEDIUM_TIMEOUT" : ""));
        }
        pw.println();
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    /* JADX WARN: Removed duplicated region for block: B:15:0x004e A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public void setTimeoutLocked(long r6, int r8) {
        /*
            r5 = this;
            boolean r2 = r5.mDoneBooting
            if (r2 == 0) goto L1c
            android.os.Handler r2 = r5.mHandler
            com.android.server.PowerManagerService$TimeoutTask r3 = r5.mTimeoutTask
            r2.removeCallbacks(r3)
            com.android.server.PowerManagerService$TimeoutTask r2 = r5.mTimeoutTask
            r2.nextState = r8
            r0 = r6
            switch(r8) {
                case 0: goto L4b;
                case 1: goto L22;
                case 2: goto L13;
                case 3: goto L1d;
                default: goto L13;
            }
        L13:
            android.os.Handler r2 = r5.mHandler
            com.android.server.PowerManagerService$TimeoutTask r3 = r5.mTimeoutTask
            r2.postAtTime(r3, r0)
            r5.mNextTimeout = r0
        L1c:
            return
        L1d:
            int r2 = r5.mKeylightDelay
            long r2 = (long) r2
            long r0 = r0 + r2
            goto L13
        L22:
            int r2 = r5.mDimDelay
            if (r2 < 0) goto L2b
            int r2 = r5.mDimDelay
            long r2 = (long) r2
            long r0 = r0 + r2
            goto L13
        L2b:
            java.lang.String r2 = "PowerManagerService"
            java.lang.StringBuilder r3 = new java.lang.StringBuilder
            r3.<init>()
            java.lang.String r4 = "mDimDelay="
            java.lang.StringBuilder r3 = r3.append(r4)
            int r4 = r5.mDimDelay
            java.lang.StringBuilder r3 = r3.append(r4)
            java.lang.String r4 = " while trying to dim"
            java.lang.StringBuilder r3 = r3.append(r4)
            java.lang.String r3 = r3.toString()
            android.util.Log.w(r2, r3)
        L4b:
            com.android.server.PowerManagerService$LockList r2 = r5.mLocks
            monitor-enter(r2)
            int r3 = r5.mScreenOffDelay     // Catch: java.lang.Throwable -> L54
            long r3 = (long) r3     // Catch: java.lang.Throwable -> L54
            long r0 = r0 + r3
            monitor-exit(r2)     // Catch: java.lang.Throwable -> L54
            goto L13
        L54:
            r3 = move-exception
            monitor-exit(r2)     // Catch: java.lang.Throwable -> L54
            throw r3
        */
        throw new UnsupportedOperationException("Method not decompiled: com.android.server.PowerManagerService.setTimeoutLocked(long, int):void");
    }

    private void cancelTimerLocked() {
        this.mHandler.removeCallbacks(this.mTimeoutTask);
        this.mTimeoutTask.nextState = -1;
    }

    private class TimeoutTask implements Runnable {
        int nextState;

        private TimeoutTask() {
        }

        /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
        @Override // java.lang.Runnable
        public void run() {
            synchronized (PowerManagerService.this.mLocks) {
                if (this.nextState != -1) {
                    PowerManagerService.this.mUserState = this.nextState;
                    PowerManagerService.this.setPowerState(this.nextState | PowerManagerService.this.mWakeLockState);
                    long now = SystemClock.uptimeMillis();
                    switch (this.nextState) {
                        case 1:
                            PowerManagerService.this.setTimeoutLocked(now, 0);
                            break;
                        case 3:
                            if (PowerManagerService.this.mDimDelay >= 0) {
                                PowerManagerService.this.setTimeoutLocked(now, 1);
                                break;
                            }
                            PowerManagerService.this.setTimeoutLocked(now, 0);
                            break;
                    }
                }
            }
        }
    }

    private void sendNotificationLocked(boolean on, int why) {
        if (!on) {
            this.mStillNeedSleepNotification = false;
        }
        int index = 0;
        while (this.mBroadcastQueue[index] != -1) {
            index++;
        }
        this.mBroadcastQueue[index] = on ? 1 : 0;
        this.mBroadcastWhy[index] = why;
        if (index == 2) {
            if (!on && why == 1) {
                this.mBroadcastWhy[0] = 1;
            }
            this.mBroadcastQueue[0] = on ? 1 : 0;
            this.mBroadcastQueue[1] = -1;
            this.mBroadcastQueue[2] = -1;
            index = 0;
        }
        if (index == 1 && !on) {
            this.mBroadcastQueue[0] = -1;
            this.mBroadcastQueue[1] = -1;
            index = -1;
            EventLog.writeEvent(LOG_POWER_SCREEN_BROADCAST_STOP, 1, Integer.valueOf(this.mBroadcastWakeLock.mCount));
            this.mBroadcastWakeLock.release();
        }
        if (index >= 0) {
            this.mBroadcastWakeLock.acquire();
            EventLog.writeEvent(LOG_POWER_SCREEN_BROADCAST_SEND, this.mBroadcastWakeLock.mCount);
            this.mHandler.post(this.mNotificationTask);
        }
    }

    void logPointerUpEvent() {
        this.mTotalTouchDownTime += SystemClock.elapsedRealtime() - this.mLastTouchDown;
        this.mLastTouchDown = 0L;
    }

    void logPointerDownEvent() {
        if (this.mLastTouchDown == 0) {
            this.mLastTouchDown = SystemClock.elapsedRealtime();
            this.mTouchCycles++;
        }
    }

    public void preventScreenOn(boolean prevent) {
        int err;
        this.mContext.enforceCallingOrSelfPermission("android.permission.DEVICE_POWER", null);
        synchronized (this.mLocks) {
            if (prevent) {
                this.mPreventScreenOnPartialLock.acquire();
                this.mHandler.removeCallbacks(this.mForceReenableScreenTask);
                this.mHandler.postDelayed(this.mForceReenableScreenTask, 5000L);
                this.mPreventScreenOn = true;
            } else {
                this.mPreventScreenOn = false;
                this.mHandler.removeCallbacks(this.mForceReenableScreenTask);
                if ((this.mPowerState & 1) != 0 && (err = Power.setScreenState(true)) != 0) {
                    Log.w("PowerManagerService", "preventScreenOn: error from Power.setScreenState(): " + err);
                }
                this.mPreventScreenOnPartialLock.release();
            }
        }
    }

    public void setScreenBrightnessOverride(int brightness) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.DEVICE_POWER", null);
        synchronized (this.mLocks) {
            if (this.mScreenBrightnessOverride != brightness) {
                this.mScreenBrightnessOverride = brightness;
                updateLightsLocked(this.mPowerState, 1);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void forceReenableScreen() {
        if (this.mPreventScreenOn) {
            Log.w("PowerManagerService", "App called preventScreenOn(true) but didn't promptly reenable the screen! Forcing the screen back on...");
            preventScreenOn(false);
        } else {
            Log.w("PowerManagerService", "forceReenableScreen: mPreventScreenOn is false, nothing to do");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void setPowerState(int state) {
        setPowerState(state, false, false);
    }

    private void setPowerState(int newState, boolean noChangeLights, boolean becauseOfUser) {
        int newState2;
        long identity;
        int err;
        synchronized (this.mLocks) {
            if (noChangeLights) {
                newState = (newState & (-15)) | (this.mPowerState & 14);
            }
            if (batteryIsLow()) {
                newState2 = newState | 16;
            } else {
                newState2 = newState & (-17);
            }
            if (newState2 != this.mPowerState) {
                if (!this.mDoneBooting) {
                    newState2 |= 15;
                }
                boolean oldScreenOn = (this.mPowerState & 1) != 0;
                boolean newScreenOn = (newState2 & 1) != 0;
                if (this.mPowerState != newState2) {
                    updateLightsLocked(newState2, 0);
                    this.mPowerState = (this.mPowerState & (-15)) | (newState2 & 14);
                }
                if (oldScreenOn != newScreenOn) {
                    if (newScreenOn) {
                        if (this.mStillNeedSleepNotification) {
                            sendNotificationLocked(false, 1);
                        }
                        boolean reallyTurnScreenOn = true;
                        if (this.mPreventScreenOn) {
                            reallyTurnScreenOn = false;
                        }
                        if (reallyTurnScreenOn) {
                            err = Power.setScreenState(true);
                            identity = Binder.clearCallingIdentity();
                            try {
                                try {
                                    this.mBatteryStats.noteScreenBrightness(getPreferredBrightness());
                                    this.mBatteryStats.noteScreenOn();
                                } finally {
                                }
                            } catch (RemoteException e) {
                                Log.w("PowerManagerService", "RemoteException calling noteScreenOn on BatteryStatsService", e);
                                Binder.restoreCallingIdentity(identity);
                            }
                        } else {
                            Power.setScreenState(false);
                            err = 0;
                        }
                        this.mScreenOnStartTime = SystemClock.elapsedRealtime();
                        this.mLastTouchDown = 0L;
                        this.mTotalTouchDownTime = 0L;
                        this.mTouchCycles = 0;
                        Object[] objArr = new Object[4];
                        objArr[0] = 1;
                        objArr[1] = Integer.valueOf(becauseOfUser ? 1 : 0);
                        objArr[2] = Long.valueOf(this.mTotalTouchDownTime);
                        objArr[3] = Integer.valueOf(this.mTouchCycles);
                        EventLog.writeEvent(LOG_POWER_SCREEN_STATE, objArr);
                        if (err == 0) {
                            this.mPowerState |= 1;
                            sendNotificationLocked(true, -1);
                        }
                    } else {
                        this.mScreenOffTime = SystemClock.elapsedRealtime();
                        identity = Binder.clearCallingIdentity();
                        try {
                            try {
                                this.mBatteryStats.noteScreenOff();
                            } finally {
                            }
                        } catch (RemoteException e2) {
                            Log.w("PowerManagerService", "RemoteException calling noteScreenOff on BatteryStatsService", e2);
                            Binder.restoreCallingIdentity(identity);
                        }
                        this.mPowerState &= -2;
                        if (!this.mScreenBrightness.animating) {
                            screenOffFinishedAnimatingLocked(becauseOfUser);
                        } else {
                            this.mOffBecauseOfUser = becauseOfUser;
                            this.mLastTouchDown = 0L;
                        }
                    }
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int screenOffFinishedAnimatingLocked(boolean becauseOfUser) {
        Object[] objArr = new Object[4];
        objArr[0] = 0;
        objArr[1] = Integer.valueOf(becauseOfUser ? 1 : 0);
        objArr[2] = Long.valueOf(this.mTotalTouchDownTime);
        objArr[3] = Integer.valueOf(this.mTouchCycles);
        EventLog.writeEvent(LOG_POWER_SCREEN_STATE, objArr);
        this.mLastTouchDown = 0L;
        int err = Power.setScreenState(false);
        if (this.mScreenOnStartTime != 0) {
            this.mScreenOnTime += SystemClock.elapsedRealtime() - this.mScreenOnStartTime;
            this.mScreenOnStartTime = 0L;
        }
        if (err == 0) {
            int why = becauseOfUser ? 1 : 2;
            sendNotificationLocked(false, why);
        }
        return err;
    }

    private boolean batteryIsLow() {
        return !this.mIsPowered && this.mBatteryService.getBatteryLevel() <= 10;
    }

    private void updateLightsLocked(int newState, int forceState) {
        int oldState = this.mPowerState;
        int realDifference = newState ^ oldState;
        int difference = realDifference | forceState;
        if (difference != 0) {
            int offMask = 0;
            int onMask = 0;
            int preferredBrightness = getPreferredBrightness();
            boolean startAnimation = false;
            if ((difference & 8) != 0) {
                if ((newState & 8) == 0) {
                    offMask = 0 | 8;
                } else {
                    onMask = 0 | 8;
                }
            }
            if ((difference & 4) != 0) {
                if ((newState & 4) == 0) {
                    offMask |= 4;
                } else {
                    onMask |= 4;
                }
            }
            if ((difference & 3) != 0) {
                int nominalCurrentValue = -1;
                if ((realDifference & 3) != 0) {
                    switch (oldState & 3) {
                        case 0:
                            nominalCurrentValue = 0;
                            break;
                        case 1:
                            nominalCurrentValue = 20;
                            break;
                        case 2:
                        default:
                            nominalCurrentValue = (int) this.mScreenBrightness.curValue;
                            break;
                        case 3:
                            nominalCurrentValue = preferredBrightness;
                            break;
                    }
                }
                int brightness = preferredBrightness;
                int steps = 15;
                if ((newState & 2) == 0) {
                    float ratio = 20.0f / preferredBrightness;
                    if (ratio > 1.0f) {
                        ratio = 1.0f;
                    }
                    if ((newState & 1) == 0) {
                        if ((oldState & 2) != 0) {
                            steps = 15;
                        } else {
                            steps = (int) (15.0f * ratio * 1.5f);
                        }
                        brightness = 0;
                    } else {
                        if ((oldState & 1) != 0) {
                            steps = (int) (15.0f * (1.0f - ratio) * 1.5f);
                        } else {
                            steps = (int) (15.0f * ratio);
                        }
                        if (this.mStayOnConditions != 0 && this.mBatteryService.isPowered(this.mStayOnConditions)) {
                            this.mScreenOffTime = SystemClock.elapsedRealtime();
                        }
                        brightness = 20;
                    }
                }
                long identity = Binder.clearCallingIdentity();
                try {
                    this.mBatteryStats.noteScreenBrightness(brightness);
                } catch (RemoteException e) {
                } finally {
                    Binder.restoreCallingIdentity(identity);
                }
                this.mScreenBrightness.setTargetLocked(brightness, steps, INITIAL_SCREEN_BRIGHTNESS, nominalCurrentValue);
                startAnimation = true;
            }
            if (startAnimation) {
                this.mHandler.removeCallbacks(this.mLightAnimator);
                this.mHandler.post(this.mLightAnimator);
            }
            if (offMask != 0) {
                setLightBrightness(offMask, 0);
            }
            if (0 != 0) {
                int brightness2 = 20;
                if ((newState & 16) != 0 && 20 > 10) {
                    brightness2 = 10;
                }
                setLightBrightness(0, brightness2);
            }
            if (onMask != 0) {
                int brightness3 = getPreferredBrightness();
                if ((newState & 16) != 0 && brightness3 > 10) {
                    brightness3 = 10;
                }
                setLightBrightness(onMask, brightness3);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void setLightBrightness(int mask, int value) {
        if ((mask & 2) != 0) {
            this.mHardware.setLightBrightness_UNCHECKED(0, value);
        }
        if ((mask & 4) != 0) {
            this.mHardware.setLightBrightness_UNCHECKED(2, value);
        }
        if ((mask & 8) != 0) {
            this.mHardware.setLightBrightness_UNCHECKED(1, value);
        }
    }

    class BrightnessState {
        boolean animating;
        float curValue;
        float delta;
        boolean initialized;
        final int mask;
        int targetValue;

        BrightnessState(int m) {
            this.mask = m;
        }

        public void dump(PrintWriter pw, String prefix) {
            pw.println(prefix + "animating=" + this.animating + " targetValue=" + this.targetValue + " curValue=" + this.curValue + " delta=" + this.delta);
        }

        void setTargetLocked(int target, int stepsToTarget, int initialValue, int nominalCurrentValue) {
            if (!this.initialized) {
                this.initialized = true;
                this.curValue = initialValue;
            }
            this.targetValue = target;
            this.delta = (this.targetValue - (nominalCurrentValue >= 0 ? nominalCurrentValue : this.curValue)) / stepsToTarget;
            this.animating = true;
        }

        boolean stepLocked() {
            if (!this.animating) {
                return false;
            }
            this.curValue += this.delta;
            int curIntValue = (int) this.curValue;
            boolean more = true;
            if (this.delta == 0.0f) {
                curIntValue = this.targetValue;
                this.curValue = curIntValue;
                more = false;
            } else if (this.delta > 0.0f) {
                if (curIntValue >= this.targetValue) {
                    curIntValue = this.targetValue;
                    this.curValue = curIntValue;
                    more = false;
                }
            } else if (curIntValue <= this.targetValue) {
                curIntValue = this.targetValue;
                this.curValue = curIntValue;
                more = false;
            }
            PowerManagerService.this.setLightBrightness(this.mask, curIntValue);
            this.animating = more;
            if (!more && this.mask == 2 && curIntValue == 0) {
                PowerManagerService.this.screenOffFinishedAnimatingLocked(PowerManagerService.this.mOffBecauseOfUser);
            }
            return more;
        }
    }

    private class LightAnimator implements Runnable {
        private LightAnimator() {
        }

        @Override // java.lang.Runnable
        public void run() {
            synchronized (PowerManagerService.this.mLocks) {
                long now = SystemClock.uptimeMillis();
                boolean more = PowerManagerService.this.mScreenBrightness.stepLocked();
                if (PowerManagerService.this.mKeyboardBrightness.stepLocked()) {
                    more = true;
                }
                if (PowerManagerService.this.mButtonBrightness.stepLocked()) {
                    more = true;
                }
                if (more) {
                    PowerManagerService.this.mHandler.postAtTime(PowerManagerService.this.mLightAnimator, 16 + now);
                }
            }
        }
    }

    private int getPreferredBrightness() {
        int max;
        try {
            if (this.mScreenBrightnessOverride >= 0) {
                max = this.mScreenBrightnessOverride;
            } else {
                int brightness = Settings.System.getInt(this.mContext.getContentResolver(), "screen_brightness");
                max = Math.max(brightness, 20);
            }
            return max;
        } catch (Settings.SettingNotFoundException e) {
            return INITIAL_SCREEN_BRIGHTNESS;
        }
    }

    boolean screenIsOn() {
        boolean z;
        synchronized (this.mLocks) {
            z = (this.mPowerState & 1) != 0;
        }
        return z;
    }

    boolean screenIsBright() {
        boolean z;
        synchronized (this.mLocks) {
            z = (this.mPowerState & 3) == 3;
        }
        return z;
    }

    public void userActivityWithForce(long time, boolean noChangeLights, boolean force) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.DEVICE_POWER", null);
        userActivity(time, noChangeLights, 0, force);
    }

    public void userActivity(long time, boolean noChangeLights) {
        userActivity(time, noChangeLights, 0, false);
    }

    public void userActivity(long time, boolean noChangeLights, int eventType) {
        userActivity(time, noChangeLights, eventType, false);
    }

    public void userActivity(long time, boolean noChangeLights, int eventType, boolean force) {
        if ((this.mPokey & 1) == 0 || (eventType != 1 && eventType != 2)) {
            if ((this.mPokey & 8) == 0 || (eventType != 2 && eventType != 4 && eventType != 3 && eventType != 1)) {
                synchronized (this.mLocks) {
                    if (this.mLastEventTime <= time || force) {
                        this.mLastEventTime = time;
                        if (this.mUserActivityAllowed || force) {
                            if (eventType == 5) {
                                this.mUserState = this.mKeyboardVisible ? 15 : 7;
                            } else {
                                this.mUserState |= 3;
                            }
                            int uid = Binder.getCallingUid();
                            long ident = Binder.clearCallingIdentity();
                            try {
                                try {
                                    this.mBatteryStats.noteUserActivity(uid, eventType);
                                } finally {
                                    Binder.restoreCallingIdentity(ident);
                                }
                            } catch (RemoteException e) {
                                Binder.restoreCallingIdentity(ident);
                            }
                            this.mWakeLockState = this.mLocks.reactivateScreenLocksLocked();
                            setPowerState(this.mUserState | this.mWakeLockState, noChangeLights, true);
                            setTimeoutLocked(time, 3);
                        }
                    }
                }
            }
        }
    }

    public void goToSleep(long time) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.DEVICE_POWER", null);
        synchronized (this.mLocks) {
            goToSleepLocked(time);
        }
    }

    public long getScreenOnTime() {
        synchronized (this.mLocks) {
            if (this.mScreenOnStartTime == 0) {
                return this.mScreenOnTime;
            }
            return (SystemClock.elapsedRealtime() - this.mScreenOnStartTime) + this.mScreenOnTime;
        }
    }

    private void goToSleepLocked(long time) {
        if (this.mLastEventTime <= time) {
            this.mLastEventTime = time;
            this.mWakeLockState = 0;
            int N = this.mLocks.size();
            int numCleared = 0;
            for (int i = 0; i < N; i++) {
                WakeLock wl = this.mLocks.get(i);
                if (isScreenLock(wl.flags)) {
                    this.mLocks.get(i).activated = false;
                    numCleared++;
                }
            }
            EventLog.writeEvent(LOG_POWER_SLEEP_REQUESTED, numCleared);
            this.mStillNeedSleepNotification = true;
            this.mUserState = 0;
            setPowerState(0, false, true);
            cancelTimerLocked();
        }
    }

    public long timeSinceScreenOn() {
        synchronized (this.mLocks) {
            if ((this.mPowerState & 1) != 0) {
                return 0L;
            }
            return SystemClock.elapsedRealtime() - this.mScreenOffTime;
        }
    }

    public void setKeyboardVisibility(boolean visible) {
        this.mKeyboardVisible = visible;
    }

    public void enableUserActivity(boolean enabled) {
        synchronized (this.mLocks) {
            this.mUserActivityAllowed = enabled;
            this.mLastEventTime = SystemClock.uptimeMillis();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void setScreenOffTimeoutsLocked() {
        if ((this.mPokey & 2) != 0) {
            this.mKeylightDelay = this.mShortKeylightDelay;
            this.mDimDelay = -1;
            this.mScreenOffDelay = 0;
            return;
        }
        if ((this.mPokey & 4) != 0) {
            this.mKeylightDelay = MEDIUM_KEYLIGHT_DELAY;
            this.mDimDelay = -1;
            this.mScreenOffDelay = 0;
            return;
        }
        int totalDelay = this.mTotalDelaySetting;
        this.mKeylightDelay = 6000;
        if (totalDelay < 0) {
            this.mScreenOffDelay = Integer.MAX_VALUE;
        } else if (this.mKeylightDelay < totalDelay) {
            this.mScreenOffDelay = totalDelay - this.mKeylightDelay;
        } else {
            this.mScreenOffDelay = 0;
        }
        if (this.mDimScreen && totalDelay >= 13000) {
            this.mDimDelay = this.mScreenOffDelay - LONG_DIM_TIME;
            this.mScreenOffDelay = LONG_DIM_TIME;
        } else {
            this.mDimDelay = -1;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateGservicesValues() {
        this.mShortKeylightDelay = Settings.Gservices.getInt(this.mContext.getContentResolver(), "short_keylight_delay_ms", 6000);
    }

    private class GservicesChangedReceiver extends BroadcastReceiver {
        private GservicesChangedReceiver() {
        }

        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            PowerManagerService.this.updateGservicesValues();
        }
    }

    private class LockList extends ArrayList<WakeLock> {
        private LockList() {
        }

        void addLock(WakeLock wl) {
            int index = getIndex(wl.binder);
            if (index < 0) {
                add(wl);
            }
        }

        WakeLock removeLock(IBinder binder) {
            int index = getIndex(binder);
            if (index >= 0) {
                return remove(index);
            }
            return null;
        }

        int getIndex(IBinder binder) {
            int N = size();
            for (int i = 0; i < N; i++) {
                if (get(i).binder == binder) {
                    return i;
                }
            }
            return -1;
        }

        int gatherState() {
            int result = 0;
            int N = size();
            for (int i = 0; i < N; i++) {
                WakeLock wl = get(i);
                if (wl.activated && PowerManagerService.this.isScreenLock(wl.flags)) {
                    result |= wl.minState;
                }
            }
            return result;
        }

        int reactivateScreenLocksLocked() {
            int result = 0;
            int N = size();
            for (int i = 0; i < N; i++) {
                WakeLock wl = get(i);
                if (PowerManagerService.this.isScreenLock(wl.flags)) {
                    wl.activated = true;
                    result |= wl.minState;
                }
            }
            return result;
        }
    }

    void setPolicy(WindowManagerPolicy p) {
        synchronized (this.mLocks) {
            this.mPolicy = p;
            this.mLocks.notifyAll();
        }
    }

    WindowManagerPolicy getPolicyLocked() {
        while (true) {
            if (this.mPolicy == null || !this.mDoneBooting) {
                try {
                    this.mLocks.wait();
                } catch (InterruptedException e) {
                }
            } else {
                return this.mPolicy;
            }
        }
    }

    void systemReady() {
        synchronized (this.mLocks) {
            Log.d("PowerManagerService", "system ready!");
            this.mDoneBooting = true;
            long identity = Binder.clearCallingIdentity();
            try {
                try {
                    this.mBatteryStats.noteScreenBrightness(getPreferredBrightness());
                    this.mBatteryStats.noteScreenOn();
                } catch (RemoteException e) {
                    Binder.restoreCallingIdentity(identity);
                }
                userActivity(SystemClock.uptimeMillis(), false, 5, true);
                updateWakeLockLocked();
                this.mLocks.notifyAll();
            } finally {
                Binder.restoreCallingIdentity(identity);
            }
        }
    }

    @Override // com.android.server.Watchdog.Monitor
    public void monitor() {
        synchronized (this.mLocks) {
        }
    }
}
