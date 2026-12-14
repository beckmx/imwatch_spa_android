package com.android.server;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Debug;
import android.os.Handler;
import android.os.Message;
import android.os.Power;
import android.os.Process;
import android.os.SystemClock;
import android.os.SystemProperties;
import android.provider.Settings;
import android.util.EventLog;
import android.util.Log;
import com.android.server.am.ActivityManagerService;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Calendar;

/* loaded from: classes.dex */
public class Watchdog extends Thread {
    static final String CHECKUP_ACTION = "com.android.service.Watchdog.CHECKUP";
    static final boolean DB = false;
    static final int EVENT_LOG_HARD_RESET_TAG = 2805;
    static final int EVENT_LOG_MEMINFO_TAG = 2809;
    static final int EVENT_LOG_PROC_PSS_TAG = 2803;
    static final int EVENT_LOG_PROC_STATS_TAG = 2807;
    static final int EVENT_LOG_PSS_STATS_TAG = 2806;
    static final int EVENT_LOG_REQUESTED_REBOOT_TAG = 2811;
    static final int EVENT_LOG_SCHEDULED_REBOOT_TAG = 2808;
    static final int EVENT_LOG_SOFT_RESET_TAG = 2804;
    static final int EVENT_LOG_TAG = 2802;
    static final int EVENT_LOG_VMSTAT_TAG = 2810;
    static final int GLOBAL_PSS = 2719;
    static final int MEMCHECK_DEFAULT_EXEC_END_TIME = 18000;
    static final int MEMCHECK_DEFAULT_EXEC_START_TIME = 3600;
    static final int MEMCHECK_DEFAULT_INTERVAL = 1800;
    static final int MEMCHECK_DEFAULT_LOG_REALTIME_INTERVAL = 7200;
    static final int MEMCHECK_DEFAULT_MIN_ALARM = 180;
    static final int MEMCHECK_DEFAULT_MIN_SCREEN_OFF = 300;
    static final int MEMCHECK_DEFAULT_PHONE_HARD_THRESHOLD = 12582912;
    static final int MEMCHECK_DEFAULT_PHONE_SOFT_THRESHOLD = 8388608;
    static final int MEMCHECK_DEFAULT_RECHECK_INTERVAL = 300;
    static final int MEMCHECK_DEFAULT_SYSTEM_HARD_THRESHOLD = 20971520;
    static final int MEMCHECK_DEFAULT_SYSTEM_SOFT_THRESHOLD = 16777216;
    static final int MONITOR = 2718;
    static final String REBOOT_ACTION = "com.android.service.Watchdog.REBOOT";
    static final int REBOOT_DEFAULT_INTERVAL = 0;
    static final int REBOOT_DEFAULT_START_TIME = 10800;
    static final int REBOOT_DEFAULT_WINDOW = 3600;
    static final String TAG = "Watchdog";
    static final int TIME_TO_WAIT = 60000;
    static final boolean localLOGV = false;
    static Watchdog sWatchdog;
    ActivityManagerService mActivity;
    AlarmManagerService mAlarm;
    BatteryService mBattery;
    long mBootTime;
    final Calendar mCalendar;
    PendingIntent mCheckupIntent;
    boolean mCompleted;
    Monitor mCurrentMonitor;
    boolean mForceKillSystem;
    final Runnable mGlobalPssCollected;
    final Handler mHandler;
    boolean mHaveGlobalPss;
    boolean mHavePss;
    long mLastLogGlobalMemoryTime;
    long mLastMemCheckRealtime;
    long mLastMemCheckTime;
    final String[] mMemInfoFields;
    final long[] mMemInfoSizes;
    long mMemcheckExecEndTime;
    long mMemcheckExecStartTime;
    long mMemcheckLastTime;
    int mMinAlarm;
    int mMinScreenOff;
    final ArrayList<Monitor> mMonitors;
    boolean mNeedScheduledCheck;
    final MemMonitor mPhoneMemMonitor;
    int mPhonePid;
    int mPhonePss;
    PssRequestor mPhoneReq;
    PowerManagerService mPower;
    final long[] mPrevVMStatSizes;
    final PssStats mPssStats;
    PendingIntent mRebootIntent;
    int mRebootInterval;
    int mReqMinNextAlarm;
    int mReqMinScreenOff;
    int mReqRebootInterval;
    boolean mReqRebootNoWait;
    int mReqRebootStartTime;
    int mReqRebootWindow;
    int mReqRecheckInterval;
    ContentResolver mResolver;
    final MemMonitor mSystemMemMonitor;
    final String[] mVMStatFields;
    final long[] mVMStatSizes;

    public interface Monitor {
        void monitor();
    }

    public interface PssRequestor {
        void requestPss();
    }

    final class MemMonitor {
        static final int STATE_HARD = 2;
        static final int STATE_OK = 0;
        static final int STATE_SOFT = 1;
        boolean mEnabled;
        final String mEnabledSetting;
        final String mHardSetting;
        int mHardThreshold;
        long mLastPss;
        final String mProcessName;
        final String mSoftSetting;
        int mSoftThreshold;
        int mState;

        MemMonitor(String processName, String enabledSetting, String softSetting, int defSoftThreshold, String hardSetting, int defHardThreshold) {
            this.mProcessName = processName;
            this.mEnabledSetting = enabledSetting;
            this.mSoftSetting = softSetting;
            this.mHardSetting = hardSetting;
            this.mSoftThreshold = defSoftThreshold;
            this.mHardThreshold = defHardThreshold;
        }

        void retrieveSettings(ContentResolver resolver) {
            this.mSoftThreshold = Settings.Gservices.getInt(resolver, this.mSoftSetting, this.mSoftThreshold);
            this.mHardThreshold = Settings.Gservices.getInt(resolver, this.mHardSetting, this.mHardThreshold);
            this.mEnabled = Settings.Gservices.getInt(resolver, this.mEnabledSetting, 0) != 0;
        }

        boolean checkLocked(long curTime, int pid, int pss) {
            String skipReason;
            this.mLastPss = pss;
            if (this.mLastPss < this.mSoftThreshold) {
                this.mState = 0;
            } else if (this.mLastPss < this.mHardThreshold) {
                this.mState = 1;
            } else {
                this.mState = 2;
            }
            EventLog.writeEvent(Watchdog.EVENT_LOG_PROC_PSS_TAG, this.mProcessName, Integer.valueOf(pid), Long.valueOf(this.mLastPss));
            if (this.mState == 0) {
                return Watchdog.DB;
            }
            if (this.mState == 2) {
                EventLog.writeEvent(Watchdog.EVENT_LOG_HARD_RESET_TAG, this.mProcessName, Integer.valueOf(pid), Integer.valueOf(this.mHardThreshold), Long.valueOf(this.mLastPss));
                return this.mEnabled;
            }
            Watchdog.this.computeMemcheckTimesLocked(curTime);
            if (curTime < Watchdog.this.mMemcheckExecStartTime || curTime > Watchdog.this.mMemcheckExecEndTime) {
                skipReason = "time";
            } else {
                skipReason = Watchdog.this.shouldWeBeBrutalLocked(curTime);
            }
            Object[] objArr = new Object[5];
            objArr[0] = this.mProcessName;
            objArr[1] = Integer.valueOf(pid);
            objArr[2] = Integer.valueOf(this.mSoftThreshold);
            objArr[3] = Long.valueOf(this.mLastPss);
            objArr[4] = skipReason != null ? skipReason : "";
            EventLog.writeEvent(Watchdog.EVENT_LOG_SOFT_RESET_TAG, objArr);
            if (skipReason != null) {
                Watchdog.this.mNeedScheduledCheck = true;
                return Watchdog.DB;
            }
            return this.mEnabled;
        }

        void clear() {
            this.mLastPss = 0L;
            this.mState = 0;
        }
    }

    final class HeartbeatHandler extends Handler {
        HeartbeatHandler() {
        }

        @Override // android.os.Handler
        public void handleMessage(Message msg) {
            switch (msg.what) {
                case Watchdog.MONITOR /* 2718 */:
                    if (Watchdog.this.mHavePss) {
                        Watchdog.this.mHavePss = Watchdog.DB;
                        Watchdog.this.checkMemory();
                    }
                    if (Watchdog.this.mHaveGlobalPss) {
                        Watchdog.this.mHaveGlobalPss = Watchdog.DB;
                        Watchdog.this.logGlobalMemory();
                    }
                    long now = SystemClock.uptimeMillis();
                    int rebootInterval = Watchdog.this.mReqRebootInterval >= 0 ? Watchdog.this.mReqRebootInterval : Settings.Gservices.getInt(Watchdog.this.mResolver, "reboot_interval", 0);
                    if (Watchdog.this.mRebootInterval != rebootInterval) {
                        Watchdog.this.mRebootInterval = rebootInterval;
                        Watchdog.this.checkReboot(Watchdog.DB);
                    }
                    long memCheckInterval = Settings.Gservices.getLong(Watchdog.this.mResolver, "memcheck_interval", 1800L) * 1000;
                    if (Watchdog.this.mLastMemCheckTime + memCheckInterval < now) {
                        Watchdog.this.mLastMemCheckTime = now;
                        Watchdog.this.collectMemory();
                        Watchdog.this.mHavePss = true;
                        long memCheckRealtimeInterval = Settings.Gservices.getLong(Watchdog.this.mResolver, "memcheck_log_realtime_interval", 7200L) * 1000;
                        long realtimeNow = SystemClock.elapsedRealtime();
                        if (Watchdog.this.mLastMemCheckRealtime + memCheckRealtimeInterval < realtimeNow) {
                            Watchdog.this.mLastMemCheckRealtime = realtimeNow;
                            Watchdog.this.collectGlobalMemory();
                            Watchdog.this.mHaveGlobalPss = true;
                        }
                    }
                    int size = Watchdog.this.mMonitors.size();
                    for (int i = 0; i < size; i++) {
                        Watchdog.this.mCurrentMonitor = Watchdog.this.mMonitors.get(i);
                        Watchdog.this.mCurrentMonitor.monitor();
                    }
                    synchronized (Watchdog.this) {
                        Watchdog.this.mCompleted = true;
                        Watchdog.this.mCurrentMonitor = null;
                    }
                    return;
                case Watchdog.GLOBAL_PSS /* 2719 */:
                    if (Watchdog.this.mHaveGlobalPss) {
                        Watchdog.this.mHaveGlobalPss = Watchdog.DB;
                        Watchdog.this.logGlobalMemory();
                        return;
                    }
                    return;
                default:
                    return;
            }
        }
    }

    final class GlobalPssCollected implements Runnable {
        GlobalPssCollected() {
        }

        @Override // java.lang.Runnable
        public void run() {
            Watchdog.this.mHandler.sendEmptyMessage(Watchdog.GLOBAL_PSS);
        }
    }

    final class CheckupReceiver extends BroadcastReceiver {
        CheckupReceiver() {
        }

        @Override // android.content.BroadcastReceiver
        public void onReceive(Context c, Intent intent) {
            Watchdog.this.checkMemory();
        }
    }

    final class RebootReceiver extends BroadcastReceiver {
        RebootReceiver() {
        }

        @Override // android.content.BroadcastReceiver
        public void onReceive(Context c, Intent intent) {
            Watchdog.this.checkReboot(true);
        }
    }

    final class RebootRequestReceiver extends BroadcastReceiver {
        RebootRequestReceiver() {
        }

        @Override // android.content.BroadcastReceiver
        public void onReceive(Context c, Intent intent) {
            Watchdog.this.mReqRebootNoWait = intent.getIntExtra("nowait", 0) != 0;
            Watchdog.this.mReqRebootInterval = intent.getIntExtra("interval", -1);
            Watchdog.this.mReqRebootStartTime = intent.getIntExtra("startTime", -1);
            Watchdog.this.mReqRebootWindow = intent.getIntExtra("window", -1);
            Watchdog.this.mReqMinScreenOff = intent.getIntExtra("minScreenOff", -1);
            Watchdog.this.mReqMinNextAlarm = intent.getIntExtra("minNextAlarm", -1);
            Watchdog.this.mReqRecheckInterval = intent.getIntExtra("recheckInterval", -1);
            Object[] objArr = new Object[7];
            objArr[0] = Integer.valueOf(Watchdog.this.mReqRebootNoWait ? 1 : 0);
            objArr[1] = Integer.valueOf(Watchdog.this.mReqRebootInterval);
            objArr[2] = Integer.valueOf(Watchdog.this.mReqRecheckInterval);
            objArr[3] = Integer.valueOf(Watchdog.this.mReqRebootStartTime);
            objArr[4] = Integer.valueOf(Watchdog.this.mReqRebootWindow);
            objArr[5] = Integer.valueOf(Watchdog.this.mReqMinScreenOff);
            objArr[6] = Integer.valueOf(Watchdog.this.mReqMinNextAlarm);
            EventLog.writeEvent(Watchdog.EVENT_LOG_REQUESTED_REBOOT_TAG, objArr);
            Watchdog.this.checkReboot(true);
        }
    }

    public class PssStats {
        public int mBackgroundCount;
        public int mBackgroundPss;
        public int mEmptyCount;
        public int mEmptyPss;
        public int mForegroundCount;
        public int mForegroundPss;
        public int mNoPssCount;
        public int[] mProcDeaths = new int[10];
        public int mServiceCount;
        public int mServicePss;
        public int mVisibleCount;
        public int mVisiblePss;

        public PssStats() {
        }
    }

    public static Watchdog getInstance() {
        if (sWatchdog == null) {
            sWatchdog = new Watchdog();
        }
        return sWatchdog;
    }

    private Watchdog() {
        super("watchdog");
        this.mMonitors = new ArrayList<>();
        this.mLastMemCheckTime = -1800000L;
        this.mLastMemCheckRealtime = -7200000L;
        this.mSystemMemMonitor = new MemMonitor("system", "memcheck_system_enabled", "memcheck_system_soft", MEMCHECK_DEFAULT_SYSTEM_SOFT_THRESHOLD, "memcheck_system_hard", MEMCHECK_DEFAULT_SYSTEM_HARD_THRESHOLD);
        this.mPhoneMemMonitor = new MemMonitor("com.android.phone", "memcheck_phone_enabled", "memcheck_phone_soft", MEMCHECK_DEFAULT_PHONE_SOFT_THRESHOLD, "memcheck_phone_hard", MEMCHECK_DEFAULT_PHONE_HARD_THRESHOLD);
        this.mCalendar = Calendar.getInstance();
        this.mMinScreenOff = 300;
        this.mMinAlarm = MEMCHECK_DEFAULT_MIN_ALARM;
        this.mReqRebootInterval = -1;
        this.mReqRebootStartTime = -1;
        this.mReqRebootWindow = -1;
        this.mReqMinScreenOff = -1;
        this.mReqMinNextAlarm = -1;
        this.mReqRecheckInterval = -1;
        this.mPssStats = new PssStats();
        this.mMemInfoFields = new String[]{"MemFree:", "Buffers:", "Cached:", "Active:", "Inactive:", "AnonPages:", "Mapped:", "Slab:", "SReclaimable:", "SUnreclaim:", "PageTables:"};
        this.mMemInfoSizes = new long[this.mMemInfoFields.length];
        this.mVMStatFields = new String[]{"pgfree ", "pgactivate ", "pgdeactivate ", "pgfault ", "pgmajfault "};
        this.mVMStatSizes = new long[this.mVMStatFields.length];
        this.mPrevVMStatSizes = new long[this.mVMStatFields.length];
        this.mHandler = new HeartbeatHandler();
        this.mGlobalPssCollected = new GlobalPssCollected();
    }

    public void init(Context context, BatteryService battery, PowerManagerService power, AlarmManagerService alarm, ActivityManagerService activity) {
        this.mResolver = context.getContentResolver();
        this.mBattery = battery;
        this.mPower = power;
        this.mAlarm = alarm;
        this.mActivity = activity;
        context.registerReceiver(new CheckupReceiver(), new IntentFilter(CHECKUP_ACTION));
        this.mCheckupIntent = PendingIntent.getBroadcast(context, 0, new Intent(CHECKUP_ACTION), 0);
        context.registerReceiver(new RebootReceiver(), new IntentFilter(REBOOT_ACTION));
        this.mRebootIntent = PendingIntent.getBroadcast(context, 0, new Intent(REBOOT_ACTION), 0);
        context.registerReceiver(new RebootRequestReceiver(), new IntentFilter("android.intent.action.REBOOT"), "android.permission.REBOOT", null);
        this.mBootTime = System.currentTimeMillis();
    }

    public void processStarted(PssRequestor req, String name, int pid) {
        synchronized (this) {
            if ("com.android.phone".equals(name)) {
                this.mPhoneReq = req;
                this.mPhonePid = pid;
                this.mPhonePss = 0;
            }
        }
    }

    public void reportPss(PssRequestor req, String name, int pss) {
        synchronized (this) {
            if (this.mPhoneReq == req) {
                this.mPhonePss = pss;
            }
        }
    }

    public void addMonitor(Monitor monitor) {
        synchronized (this) {
            if (isAlive()) {
                throw new RuntimeException("Monitors can't be added while the Watchdog is running");
            }
            this.mMonitors.add(monitor);
        }
    }

    void collectMemory() {
        synchronized (this) {
            if (this.mPhoneReq != null) {
                this.mPhoneReq.requestPss();
            }
        }
    }

    void collectGlobalMemory() {
        this.mActivity.requestPss(this.mGlobalPssCollected);
    }

    void checkMemory() {
        long nextTime = 0;
        long recheckInterval = Settings.Gservices.getLong(this.mResolver, "memcheck_recheck_interval", 300L) * 1000;
        this.mSystemMemMonitor.retrieveSettings(this.mResolver);
        this.mPhoneMemMonitor.retrieveSettings(this.mResolver);
        retrieveBrutalityAmount();
        synchronized (this) {
            long curTime = System.currentTimeMillis();
            this.mNeedScheduledCheck = DB;
            if (this.mSystemMemMonitor.checkLocked(curTime, Process.myPid(), (int) Process.getPss(Process.myPid()))) {
                this.mForceKillSystem = true;
                notifyAll();
                return;
            }
            if (this.mPhoneReq != null) {
                if (this.mPhoneMemMonitor.checkLocked(curTime, this.mPhonePid, this.mPhonePss)) {
                    Log.i(TAG, "Watchdog is killing the phone process");
                    Process.killProcess(this.mPhonePid);
                }
            } else {
                this.mPhoneMemMonitor.clear();
            }
            boolean needScheduledCheck = this.mNeedScheduledCheck;
            if (needScheduledCheck) {
                nextTime = curTime + recheckInterval;
                if (nextTime < this.mMemcheckExecStartTime) {
                    nextTime = this.mMemcheckExecStartTime;
                } else if (nextTime >= this.mMemcheckExecEndTime) {
                    computeMemcheckTimesLocked(nextTime);
                    nextTime = this.mMemcheckExecStartTime;
                }
            }
            if (needScheduledCheck) {
                this.mAlarm.remove(this.mCheckupIntent);
                this.mAlarm.set(0, nextTime, this.mCheckupIntent);
            } else {
                this.mAlarm.remove(this.mCheckupIntent);
            }
        }
    }

    void logGlobalMemory() {
        PssStats stats = this.mPssStats;
        this.mActivity.collectPss(stats);
        EventLog.writeEvent(EVENT_LOG_PSS_STATS_TAG, Integer.valueOf(stats.mEmptyPss), Integer.valueOf(stats.mEmptyCount), Integer.valueOf(stats.mBackgroundPss), Integer.valueOf(stats.mBackgroundCount), Integer.valueOf(stats.mServicePss), Integer.valueOf(stats.mServiceCount), Integer.valueOf(stats.mVisiblePss), Integer.valueOf(stats.mVisibleCount), Integer.valueOf(stats.mForegroundPss), Integer.valueOf(stats.mForegroundCount), Integer.valueOf(stats.mNoPssCount));
        EventLog.writeEvent(EVENT_LOG_PROC_STATS_TAG, Integer.valueOf(stats.mProcDeaths[0]), Integer.valueOf(stats.mProcDeaths[1]), Integer.valueOf(stats.mProcDeaths[2]), Integer.valueOf(stats.mProcDeaths[3]), Integer.valueOf(stats.mProcDeaths[4]));
        Process.readProcLines("/proc/meminfo", this.mMemInfoFields, this.mMemInfoSizes);
        for (int i = 0; i < this.mMemInfoSizes.length; i++) {
            long[] jArr = this.mMemInfoSizes;
            jArr[i] = jArr[i] * 1024;
        }
        EventLog.writeEvent(EVENT_LOG_MEMINFO_TAG, Integer.valueOf((int) this.mMemInfoSizes[0]), Integer.valueOf((int) this.mMemInfoSizes[1]), Integer.valueOf((int) this.mMemInfoSizes[2]), Integer.valueOf((int) this.mMemInfoSizes[3]), Integer.valueOf((int) this.mMemInfoSizes[4]), Integer.valueOf((int) this.mMemInfoSizes[5]), Integer.valueOf((int) this.mMemInfoSizes[6]), Integer.valueOf((int) this.mMemInfoSizes[7]), Integer.valueOf((int) this.mMemInfoSizes[8]), Integer.valueOf((int) this.mMemInfoSizes[9]), Integer.valueOf((int) this.mMemInfoSizes[10]));
        long now = SystemClock.uptimeMillis();
        long dur = now - this.mLastLogGlobalMemoryTime;
        this.mLastLogGlobalMemoryTime = now;
        Process.readProcLines("/proc/vmstat", this.mVMStatFields, this.mVMStatSizes);
        for (int i2 = 0; i2 < this.mVMStatSizes.length; i2++) {
            long v = this.mVMStatSizes[i2];
            long[] jArr2 = this.mVMStatSizes;
            jArr2[i2] = jArr2[i2] - this.mPrevVMStatSizes[i2];
            this.mPrevVMStatSizes[i2] = v;
        }
        EventLog.writeEvent(EVENT_LOG_VMSTAT_TAG, Long.valueOf(dur), Integer.valueOf((int) this.mVMStatSizes[0]), Integer.valueOf((int) this.mVMStatSizes[1]), Integer.valueOf((int) this.mVMStatSizes[2]), Integer.valueOf((int) this.mVMStatSizes[3]), Integer.valueOf((int) this.mVMStatSizes[4]));
    }

    void checkReboot(boolean fromAlarm) {
        int rebootInterval = this.mReqRebootInterval >= 0 ? this.mReqRebootInterval : Settings.Gservices.getInt(this.mResolver, "reboot_interval", 0);
        this.mRebootInterval = rebootInterval;
        if (rebootInterval <= 0) {
            this.mAlarm.remove(this.mRebootIntent);
            return;
        }
        long rebootStartTime = this.mReqRebootStartTime >= 0 ? this.mReqRebootStartTime : Settings.Gservices.getLong(this.mResolver, "reboot_start_time", 10800L);
        long rebootWindowMillis = (this.mReqRebootWindow >= 0 ? this.mReqRebootWindow : Settings.Gservices.getLong(this.mResolver, "reboot_window", 3600L)) * 1000;
        long recheckInterval = (this.mReqRecheckInterval >= 0 ? this.mReqRecheckInterval : Settings.Gservices.getLong(this.mResolver, "memcheck_recheck_interval", 300L)) * 1000;
        retrieveBrutalityAmount();
        synchronized (this) {
            long now = System.currentTimeMillis();
            long realStartTime = computeCalendarTime(this.mCalendar, now, rebootStartTime);
            long rebootIntervalMillis = rebootInterval * 24 * 60 * 60 * 1000;
            if (this.mReqRebootNoWait || now - this.mBootTime >= rebootIntervalMillis - rebootWindowMillis) {
                if (fromAlarm && rebootWindowMillis <= 0) {
                    EventLog.writeEvent(EVENT_LOG_SCHEDULED_REBOOT_TAG, Long.valueOf(now), Integer.valueOf((int) rebootIntervalMillis), Integer.valueOf(((int) rebootStartTime) * 1000), Integer.valueOf((int) rebootWindowMillis), "");
                    rebootSystem("Checkin scheduled forced");
                    return;
                }
                if (now < realStartTime) {
                    realStartTime = computeCalendarTime(this.mCalendar, now, rebootStartTime);
                } else if (now < realStartTime + rebootWindowMillis) {
                    String doit = shouldWeBeBrutalLocked(now);
                    Object[] objArr = new Object[5];
                    objArr[0] = Long.valueOf(now);
                    objArr[1] = Integer.valueOf(rebootInterval);
                    objArr[2] = Integer.valueOf(((int) rebootStartTime) * 1000);
                    objArr[3] = Integer.valueOf((int) rebootWindowMillis);
                    objArr[4] = doit != null ? doit : "";
                    EventLog.writeEvent(EVENT_LOG_SCHEDULED_REBOOT_TAG, objArr);
                    if (doit == null) {
                        rebootSystem("Checked scheduled range");
                        return;
                    } else if (now + recheckInterval >= realStartTime + rebootWindowMillis) {
                        realStartTime = computeCalendarTime(this.mCalendar, now + rebootIntervalMillis, rebootStartTime);
                    } else {
                        realStartTime = now + recheckInterval;
                    }
                } else {
                    realStartTime = computeCalendarTime(this.mCalendar, now + rebootIntervalMillis, rebootStartTime);
                }
            }
            this.mAlarm.remove(this.mRebootIntent);
            this.mAlarm.set(0, realStartTime, this.mRebootIntent);
        }
    }

    void rebootSystem(String reason) {
        Log.i(TAG, "Rebooting system because: " + reason);
        try {
            Power.reboot(reason);
        } catch (IOException e) {
            Log.e(TAG, "Reboot failed!", e);
        }
    }

    void retrieveBrutalityAmount() {
        this.mMinScreenOff = (this.mReqMinScreenOff >= 0 ? this.mReqMinScreenOff : Settings.Gservices.getInt(this.mResolver, "memcheck_min_screen_off", 300)) * 1000;
        this.mMinAlarm = (this.mReqMinNextAlarm >= 0 ? this.mReqMinNextAlarm : Settings.Gservices.getInt(this.mResolver, "memcheck_min_alarm", MEMCHECK_DEFAULT_MIN_ALARM)) * 1000;
    }

    String shouldWeBeBrutalLocked(long curTime) {
        if (this.mBattery == null || !this.mBattery.isPowered()) {
            return "battery";
        }
        if (this.mMinScreenOff >= 0 && (this.mPower == null || this.mPower.timeSinceScreenOn() < this.mMinScreenOff)) {
            return "screen";
        }
        if (this.mMinAlarm >= 0 && (this.mAlarm == null || this.mAlarm.timeToNextAlarm() < this.mMinAlarm)) {
            return "alarm";
        }
        return null;
    }

    void computeMemcheckTimesLocked(long curTime) {
        if (this.mMemcheckLastTime != curTime) {
            this.mMemcheckLastTime = curTime;
            long memcheckExecStartTime = Settings.Gservices.getLong(this.mResolver, "memcheck_exec_start_time", 3600L);
            long memcheckExecEndTime = Settings.Gservices.getLong(this.mResolver, "memcheck_exec_end_time", 18000L);
            this.mMemcheckExecEndTime = computeCalendarTime(this.mCalendar, curTime, memcheckExecEndTime);
            if (this.mMemcheckExecEndTime < curTime) {
                memcheckExecStartTime += 86400;
                this.mMemcheckExecEndTime = computeCalendarTime(this.mCalendar, curTime, memcheckExecEndTime + 86400);
            }
            this.mMemcheckExecStartTime = computeCalendarTime(this.mCalendar, curTime, memcheckExecStartTime);
        }
    }

    static long computeCalendarTime(Calendar c, long curTime, long secondsSinceMidnight) {
        c.setTimeInMillis(curTime);
        int val = ((int) secondsSinceMidnight) / 3600;
        c.set(11, val);
        long secondsSinceMidnight2 = secondsSinceMidnight - (val * 3600);
        int val2 = ((int) secondsSinceMidnight2) / 60;
        c.set(12, val2);
        c.set(13, ((int) secondsSinceMidnight2) - (val2 * 60));
        c.set(14, 0);
        long newTime = c.getTimeInMillis();
        if (newTime < curTime) {
            c.add(5, 1);
            return c.getTimeInMillis();
        }
        return newTime;
    }

    @Override // java.lang.Thread, java.lang.Runnable
    public void run() {
        while (true) {
            this.mCompleted = DB;
            this.mHandler.sendEmptyMessage(MONITOR);
            synchronized (this) {
                long timeout = 60000;
                long start = SystemClock.uptimeMillis();
                do {
                    try {
                        wait(timeout);
                    } catch (InterruptedException e) {
                        if (SystemProperties.getBoolean("ro.secure", DB)) {
                            Log.e("WatchDog", "Woof! Woof! Interrupter!");
                        } else {
                            throw new AssertionError("Someone interrupted the watchdog");
                        }
                    }
                    timeout = 60000 - (SystemClock.uptimeMillis() - start);
                    if (timeout <= 0) {
                        break;
                    }
                } while (!this.mForceKillSystem);
                if (!this.mCompleted || this.mForceKillSystem) {
                    String name = this.mCurrentMonitor != null ? this.mCurrentMonitor.getClass().getName() : "null";
                    EventLog.writeEvent(EVENT_LOG_TAG, name);
                    Process.sendSignal(Process.myPid(), 3);
                    try {
                        Thread.sleep(10000L);
                    } catch (InterruptedException e2) {
                    }
                    if (!Debug.isDebuggerConnected()) {
                        Log.i(TAG, "Watchdog is killing the system process");
                        Process.killProcess(Process.myPid());
                    }
                }
            }
        }
    }
}
