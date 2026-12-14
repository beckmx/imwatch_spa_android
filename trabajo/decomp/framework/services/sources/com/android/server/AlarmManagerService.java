package com.android.server;

import android.app.ActivityManagerNative;
import android.app.IAlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Message;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.SystemProperties;
import android.text.TextUtils;
import android.util.Log;
import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.TimeZone;

/* loaded from: classes.dex */
class AlarmManagerService extends IAlarmManager.Stub {
    private static final int ALARM_EVENT = 1;
    private static final String ClockReceiver_TAG = "ClockReceiver";
    private static final int ELAPSED_REALTIME_MASK = 8;
    private static final int ELAPSED_REALTIME_WAKEUP_MASK = 4;
    private static final long LATE_ALARM_THRESHOLD = 10000;
    private static final int RTC_MASK = 2;
    private static final int RTC_WAKEUP_MASK = 1;
    private static final String TAG = "AlarmManager";
    private static final String TIMEZONE_PROPERTY = "persist.sys.timezone";
    private static final int TIME_CHANGED_MASK = 65536;
    private static final boolean localLOGV = false;
    private static final Intent mBackgroundIntent = new Intent().addFlags(4);
    private static final long[] sInexactSlotIntervals = {900000, 1800000, 3600000, 43200000, 86400000};
    private ClockReceiver mClockReceiver;
    private final Context mContext;
    private final PendingIntent mDateChangeSender;
    private final PendingIntent mTimeTickSender;
    private UninstallReceiver mUninstallReceiver;
    private PowerManager.WakeLock mWakeLock;
    private Object mLock = new Object();
    private final ArrayList<Alarm> mRtcWakeupAlarms = new ArrayList<>();
    private final ArrayList<Alarm> mRtcAlarms = new ArrayList<>();
    private final ArrayList<Alarm> mElapsedRealtimeWakeupAlarms = new ArrayList<>();
    private final ArrayList<Alarm> mElapsedRealtimeAlarms = new ArrayList<>();
    private final IncreasingTimeOrder mIncreasingTimeOrder = new IncreasingTimeOrder();
    private long[] mInexactDeliveryTimes = {0, 0, 0, 0, 0};
    private int mBroadcastRefCount = 0;
    private final AlarmThread mWaitThread = new AlarmThread();
    private final AlarmHandler mHandler = new AlarmHandler();
    private final ResultReceiver mResultReceiver = new ResultReceiver();
    private final HashMap<String, BroadcastStats> mBroadcastStats = new HashMap<>();
    private int mDescriptor = init();

    private native void close(int i);

    private native int init();

    private native void set(int i, int i2, long j);

    /* JADX INFO: Access modifiers changed from: private */
    public native int setKernelTimezone(int i, int i2);

    /* JADX INFO: Access modifiers changed from: private */
    public native int waitForAlarm(int i);

    static /* synthetic */ int access$1408(AlarmManagerService x0) {
        int i = x0.mBroadcastRefCount;
        x0.mBroadcastRefCount = i + 1;
        return i;
    }

    static /* synthetic */ int access$1410(AlarmManagerService x0) {
        int i = x0.mBroadcastRefCount;
        x0.mBroadcastRefCount = i - 1;
        return i;
    }

    private static final class FilterStats {
        int count;

        private FilterStats() {
        }
    }

    private static final class BroadcastStats {
        long aggregateTime;
        HashMap<Intent.FilterComparison, FilterStats> filterStats;
        int nesting;
        int numWakeup;
        long startTime;

        private BroadcastStats() {
            this.filterStats = new HashMap<>();
        }
    }

    public AlarmManagerService(Context context) {
        this.mContext = context;
        PowerManager pm = (PowerManager) context.getSystemService("power");
        this.mWakeLock = pm.newWakeLock(1, TAG);
        this.mTimeTickSender = PendingIntent.getBroadcast(context, 0, new Intent("android.intent.action.TIME_TICK").addFlags(1073741824), 0);
        this.mDateChangeSender = PendingIntent.getBroadcast(context, 0, new Intent("android.intent.action.DATE_CHANGED"), 0);
        this.mClockReceiver = new ClockReceiver();
        this.mClockReceiver.scheduleTimeTickEvent();
        this.mClockReceiver.scheduleDateChangedEvent();
        this.mUninstallReceiver = new UninstallReceiver();
        if (this.mDescriptor != -1) {
            this.mWaitThread.start();
        } else {
            Log.w(TAG, "Failed to open alarm driver. Falling back to a handler.");
        }
    }

    protected void finalize() throws Throwable {
        try {
            close(this.mDescriptor);
        } finally {
            super.finalize();
        }
    }

    public void set(int type, long triggerAtTime, PendingIntent operation) {
        setRepeating(type, triggerAtTime, 0L, operation);
    }

    public void setRepeating(int type, long triggerAtTime, long interval, PendingIntent operation) {
        if (operation == null) {
            Log.w(TAG, "set/setRepeating ignored because there is no intent");
            return;
        }
        synchronized (this.mLock) {
            Alarm alarm = new Alarm();
            alarm.type = type;
            alarm.when = triggerAtTime;
            alarm.repeatInterval = interval;
            alarm.operation = operation;
            removeLocked(operation);
            int index = addAlarmLocked(alarm);
            if (index == 0) {
                setLocked(alarm);
            }
        }
    }

    public void setInexactRepeating(int type, long triggerAtTime, long interval, PendingIntent operation) {
        if (operation == null) {
            Log.w(TAG, "setInexactRepeating ignored because there is no intent");
            return;
        }
        int intervalSlot = 0;
        while (intervalSlot < sInexactSlotIntervals.length && sInexactSlotIntervals[intervalSlot] != interval) {
            intervalSlot++;
        }
        if (intervalSlot >= sInexactSlotIntervals.length) {
            setRepeating(type, triggerAtTime, interval, operation);
            return;
        }
        long bucketTime = 0;
        int slot = 0;
        while (true) {
            if (slot >= this.mInexactDeliveryTimes.length) {
                break;
            }
            if (this.mInexactDeliveryTimes[slot] <= 0) {
                slot++;
            } else {
                bucketTime = this.mInexactDeliveryTimes[slot];
                break;
            }
        }
        if (bucketTime == 0) {
            bucketTime = triggerAtTime;
        } else {
            long adjustment = interval <= sInexactSlotIntervals[intervalSlot] ? interval : sInexactSlotIntervals[intervalSlot];
            while (bucketTime < triggerAtTime) {
                bucketTime += adjustment;
            }
            while (bucketTime > triggerAtTime + adjustment) {
                bucketTime -= adjustment;
            }
        }
        this.mInexactDeliveryTimes[intervalSlot] = bucketTime;
        setRepeating(type, bucketTime, interval, operation);
    }

    public void setTimeZone(String tz) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.SET_TIME_ZONE", "setTimeZone");
        if (!TextUtils.isEmpty(tz)) {
            TimeZone zone = TimeZone.getTimeZone(tz);
            boolean timeZoneWasChanged = false;
            synchronized (this) {
                String current = SystemProperties.get(TIMEZONE_PROPERTY);
                if (current == null || !current.equals(zone.getID())) {
                    timeZoneWasChanged = true;
                    SystemProperties.set(TIMEZONE_PROPERTY, zone.getID());
                }
                int gmtOffset = (zone.getRawOffset() + zone.getDSTSavings()) / 60000;
                setKernelTimezone(this.mDescriptor, -gmtOffset);
            }
            TimeZone.setDefault(null);
            if (timeZoneWasChanged) {
                Intent intent = new Intent("android.intent.action.TIMEZONE_CHANGED");
                intent.putExtra("time-zone", zone.getID());
                this.mContext.sendBroadcast(intent);
            }
        }
    }

    public void remove(PendingIntent operation) {
        if (operation != null) {
            synchronized (this.mLock) {
                removeLocked(operation);
            }
        }
    }

    public void removeLocked(PendingIntent operation) {
        removeLocked(this.mRtcWakeupAlarms, operation);
        removeLocked(this.mRtcAlarms, operation);
        removeLocked(this.mElapsedRealtimeWakeupAlarms, operation);
        removeLocked(this.mElapsedRealtimeAlarms, operation);
    }

    private void removeLocked(ArrayList<Alarm> alarmList, PendingIntent operation) {
        if (alarmList.size() > 0) {
            Iterator<Alarm> it = alarmList.iterator();
            while (it.hasNext()) {
                Alarm alarm = it.next();
                if (alarm.operation.equals(operation)) {
                    it.remove();
                }
            }
        }
    }

    public void removeLocked(String packageName) {
        removeLocked(this.mRtcWakeupAlarms, packageName);
        removeLocked(this.mRtcAlarms, packageName);
        removeLocked(this.mElapsedRealtimeWakeupAlarms, packageName);
        removeLocked(this.mElapsedRealtimeAlarms, packageName);
    }

    private void removeLocked(ArrayList<Alarm> alarmList, String packageName) {
        if (alarmList.size() > 0) {
            Iterator<Alarm> it = alarmList.iterator();
            while (it.hasNext()) {
                Alarm alarm = it.next();
                if (alarm.operation.getTargetPackage().equals(packageName)) {
                    it.remove();
                }
            }
        }
    }

    private ArrayList<Alarm> getAlarmList(int type) {
        switch (type) {
            case 0:
                return this.mRtcWakeupAlarms;
            case 1:
                return this.mRtcAlarms;
            case 2:
                return this.mElapsedRealtimeWakeupAlarms;
            case 3:
                return this.mElapsedRealtimeAlarms;
            default:
                return null;
        }
    }

    private int addAlarmLocked(Alarm alarm) {
        ArrayList<Alarm> alarmList = getAlarmList(alarm.type);
        int index = Collections.binarySearch(alarmList, alarm, this.mIncreasingTimeOrder);
        if (index < 0) {
            index = (0 - index) - 1;
        }
        alarmList.add(index, alarm);
        return index;
    }

    public long timeToNextAlarm() {
        long nextAlarm = 1152921504606846975L;
        synchronized (this.mLock) {
            for (int i = 0; i <= 3; i++) {
                ArrayList<Alarm> alarmList = getAlarmList(i);
                if (alarmList.size() > 0) {
                    Alarm a = alarmList.get(0);
                    if (a.when < nextAlarm) {
                        nextAlarm = a.when;
                    }
                }
            }
        }
        return nextAlarm;
    }

    private void setLocked(Alarm alarm) {
        if (this.mDescriptor != -1) {
            set(this.mDescriptor, alarm.type, alarm.when * 1000 * 1000);
            return;
        }
        Message msg = Message.obtain();
        msg.what = 1;
        this.mHandler.removeMessages(1);
        this.mHandler.sendMessageAtTime(msg, alarm.when);
    }

    protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.DUMP") != 0) {
            pw.println("Permission Denial: can't dump AlarmManager from from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid());
            return;
        }
        synchronized (this.mLock) {
            pw.println("Current Alarm Manager state:");
            if (this.mRtcWakeupAlarms.size() > 0 || this.mRtcAlarms.size() > 0) {
                pw.println(" ");
                pw.print("  Realtime wakeup (now=");
                pw.print(System.currentTimeMillis());
                pw.println("):");
                if (this.mRtcWakeupAlarms.size() > 0) {
                    dumpAlarmList(pw, this.mRtcWakeupAlarms, "  ", "RTC_WAKEUP");
                }
                if (this.mRtcAlarms.size() > 0) {
                    dumpAlarmList(pw, this.mRtcAlarms, "  ", "RTC");
                }
            }
            if (this.mElapsedRealtimeWakeupAlarms.size() > 0 || this.mElapsedRealtimeAlarms.size() > 0) {
                pw.println(" ");
                pw.print("  Elapsed realtime wakeup (now=");
                pw.print(SystemClock.elapsedRealtime());
                pw.println("):");
                if (this.mElapsedRealtimeWakeupAlarms.size() > 0) {
                    dumpAlarmList(pw, this.mElapsedRealtimeWakeupAlarms, "  ", "ELAPSED_WAKEUP");
                }
                if (this.mElapsedRealtimeAlarms.size() > 0) {
                    dumpAlarmList(pw, this.mElapsedRealtimeAlarms, "  ", "ELAPSED");
                }
            }
            pw.println(" ");
            pw.print("  Broadcast ref count: ");
            pw.println(this.mBroadcastRefCount);
            pw.println(" ");
            pw.println("  Alarm Stats:");
            for (Map.Entry<String, BroadcastStats> be : this.mBroadcastStats.entrySet()) {
                BroadcastStats bs = be.getValue();
                pw.print("  ");
                pw.println(be.getKey());
                pw.print("    ");
                pw.print(bs.aggregateTime);
                pw.print("ms running, ");
                pw.print(bs.numWakeup);
                pw.println(" wakeups");
                for (Map.Entry<Intent.FilterComparison, FilterStats> fe : bs.filterStats.entrySet()) {
                    pw.print("    ");
                    pw.print(fe.getValue().count);
                    pw.print(" alarms: ");
                    pw.println(fe.getKey().getIntent().toShortString(true, false));
                }
            }
        }
    }

    private static final void dumpAlarmList(PrintWriter pw, ArrayList<Alarm> list, String prefix, String label) {
        for (int i = list.size() - 1; i >= 0; i--) {
            Alarm a = list.get(i);
            pw.print(prefix);
            pw.print(label);
            pw.print(" #");
            pw.print(i);
            pw.print(": ");
            pw.println(a);
            a.dump(pw, prefix + "  ");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void triggerAlarmsLocked(ArrayList<Alarm> alarmList, ArrayList<Alarm> triggerList, long now) {
        Iterator<Alarm> it = alarmList.iterator();
        ArrayList<Alarm> repeats = new ArrayList<>();
        while (it.hasNext()) {
            Alarm alarm = it.next();
            if (alarm.when > now) {
                break;
            }
            alarm.count = 1;
            if (alarm.repeatInterval > 0) {
                alarm.count = (int) (alarm.count + ((now - alarm.when) / alarm.repeatInterval));
            }
            triggerList.add(alarm);
            it.remove();
            if (alarm.repeatInterval > 0) {
                repeats.add(alarm);
            }
        }
        Iterator<Alarm> it2 = repeats.iterator();
        while (it2.hasNext()) {
            Alarm alarm2 = it2.next();
            alarm2.when += alarm2.count * alarm2.repeatInterval;
            addAlarmLocked(alarm2);
        }
        if (alarmList.size() > 0) {
            setLocked(alarmList.get(0));
        }
    }

    public static class IncreasingTimeOrder implements Comparator<Alarm> {
        @Override // java.util.Comparator
        public int compare(Alarm a1, Alarm a2) {
            long when1 = a1.when;
            long when2 = a2.when;
            if (when1 - when2 > 0) {
                return 1;
            }
            if (when1 - when2 < 0) {
                return -1;
            }
            return 0;
        }
    }

    private static class Alarm {
        public int count;
        public int type;
        public long when = 0;
        public long repeatInterval = 0;
        public PendingIntent operation = null;

        public String toString() {
            StringBuilder sb = new StringBuilder(128);
            sb.append("Alarm{");
            sb.append(Integer.toHexString(System.identityHashCode(this)));
            sb.append(" type ");
            sb.append(this.type);
            sb.append(" ");
            sb.append(this.operation.getTargetPackage());
            sb.append('}');
            return sb.toString();
        }

        public void dump(PrintWriter pw, String prefix) {
            pw.print(prefix);
            pw.print("type=");
            pw.print(this.type);
            pw.print(" when=");
            pw.print(this.when);
            pw.print(" repeatInterval=");
            pw.print(this.repeatInterval);
            pw.print(" count=");
            pw.println(this.count);
            pw.print(prefix);
            pw.print("operation=");
            pw.println(this.operation);
        }
    }

    private class AlarmThread extends Thread {
        public AlarmThread() {
            super(AlarmManagerService.TAG);
        }

        @Override // java.lang.Thread, java.lang.Runnable
        public void run() {
            while (true) {
                int result = AlarmManagerService.this.waitForAlarm(AlarmManagerService.this.mDescriptor);
                ArrayList<Alarm> triggerList = new ArrayList<>();
                if ((AlarmManagerService.TIME_CHANGED_MASK & result) != 0) {
                    AlarmManagerService.this.remove(AlarmManagerService.this.mTimeTickSender);
                    AlarmManagerService.this.mClockReceiver.scheduleTimeTickEvent();
                    AlarmManagerService.this.mContext.sendBroadcast(new Intent("android.intent.action.TIME_SET"));
                }
                synchronized (AlarmManagerService.this.mLock) {
                    long nowRTC = System.currentTimeMillis();
                    long nowELAPSED = SystemClock.elapsedRealtime();
                    if ((result & 1) != 0) {
                        AlarmManagerService.this.triggerAlarmsLocked(AlarmManagerService.this.mRtcWakeupAlarms, triggerList, nowRTC);
                    }
                    if ((result & 2) != 0) {
                        AlarmManagerService.this.triggerAlarmsLocked(AlarmManagerService.this.mRtcAlarms, triggerList, nowRTC);
                    }
                    if ((result & 4) != 0) {
                        AlarmManagerService.this.triggerAlarmsLocked(AlarmManagerService.this.mElapsedRealtimeWakeupAlarms, triggerList, nowELAPSED);
                    }
                    if ((result & 8) != 0) {
                        AlarmManagerService.this.triggerAlarmsLocked(AlarmManagerService.this.mElapsedRealtimeAlarms, triggerList, nowELAPSED);
                    }
                    Iterator<Alarm> it = triggerList.iterator();
                    while (it.hasNext()) {
                        Alarm alarm = it.next();
                        try {
                            alarm.operation.send(AlarmManagerService.this.mContext, 0, AlarmManagerService.mBackgroundIntent.putExtra("android.intent.extra.ALARM_COUNT", alarm.count), AlarmManagerService.this.mResultReceiver, AlarmManagerService.this.mHandler);
                            if (AlarmManagerService.this.mBroadcastRefCount == 0) {
                                AlarmManagerService.this.mWakeLock.acquire();
                            }
                            AlarmManagerService.access$1408(AlarmManagerService.this);
                            BroadcastStats bs = AlarmManagerService.this.getStatsLocked(alarm.operation);
                            if (bs.nesting == 0) {
                                bs.startTime = nowELAPSED;
                            } else {
                                bs.nesting++;
                            }
                            if (alarm.type == 2 || alarm.type == 0) {
                                bs.numWakeup++;
                                ActivityManagerNative.noteWakeupAlarm(alarm.operation);
                            }
                        } catch (PendingIntent.CanceledException e) {
                            if (alarm.repeatInterval > 0) {
                                AlarmManagerService.this.remove(alarm.operation);
                            }
                        } catch (RuntimeException e2) {
                            Log.w(AlarmManagerService.TAG, "Failure sending alarm.", e2);
                        }
                    }
                }
            }
        }
    }

    private class AlarmHandler extends Handler {
        public static final int ALARM_EVENT = 1;
        public static final int DATE_CHANGE_EVENT = 3;
        public static final int MINUTE_CHANGE_EVENT = 2;

        public AlarmHandler() {
        }

        @Override // android.os.Handler
        public void handleMessage(Message msg) {
            if (msg.what == 1) {
                ArrayList<Alarm> triggerList = new ArrayList<>();
                synchronized (AlarmManagerService.this.mLock) {
                    long nowRTC = System.currentTimeMillis();
                    AlarmManagerService.this.triggerAlarmsLocked(AlarmManagerService.this.mRtcWakeupAlarms, triggerList, nowRTC);
                    AlarmManagerService.this.triggerAlarmsLocked(AlarmManagerService.this.mRtcAlarms, triggerList, nowRTC);
                    AlarmManagerService.this.triggerAlarmsLocked(AlarmManagerService.this.mElapsedRealtimeWakeupAlarms, triggerList, nowRTC);
                    AlarmManagerService.this.triggerAlarmsLocked(AlarmManagerService.this.mElapsedRealtimeAlarms, triggerList, nowRTC);
                }
                Iterator<Alarm> it = triggerList.iterator();
                while (it.hasNext()) {
                    Alarm alarm = it.next();
                    try {
                        alarm.operation.send();
                    } catch (PendingIntent.CanceledException e) {
                        if (alarm.repeatInterval > 0) {
                            AlarmManagerService.this.remove(alarm.operation);
                        }
                    }
                }
            }
        }
    }

    class ClockReceiver extends BroadcastReceiver {
        public ClockReceiver() {
            IntentFilter filter = new IntentFilter();
            filter.addAction("android.intent.action.TIME_TICK");
            filter.addAction("android.intent.action.DATE_CHANGED");
            AlarmManagerService.this.mContext.registerReceiver(this, filter);
        }

        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            if (intent.getAction().equals("android.intent.action.TIME_TICK")) {
                scheduleTimeTickEvent();
            } else if (intent.getAction().equals("android.intent.action.DATE_CHANGED")) {
                TimeZone zone = TimeZone.getTimeZone(SystemProperties.get(AlarmManagerService.TIMEZONE_PROPERTY));
                int gmtOffset = (zone.getRawOffset() + zone.getDSTSavings()) / 60000;
                AlarmManagerService.this.setKernelTimezone(AlarmManagerService.this.mDescriptor, -gmtOffset);
                scheduleDateChangedEvent();
            }
        }

        public void scheduleTimeTickEvent() {
            Calendar calendar = Calendar.getInstance();
            calendar.setTimeInMillis(System.currentTimeMillis());
            calendar.add(12, 1);
            calendar.set(13, 0);
            calendar.set(14, 0);
            AlarmManagerService.this.set(1, calendar.getTimeInMillis(), AlarmManagerService.this.mTimeTickSender);
        }

        public void scheduleDateChangedEvent() {
            Calendar calendar = Calendar.getInstance();
            calendar.setTimeInMillis(System.currentTimeMillis());
            calendar.set(10, 0);
            calendar.set(12, 0);
            calendar.set(13, 0);
            calendar.set(14, 0);
            calendar.add(5, 1);
            AlarmManagerService.this.set(1, calendar.getTimeInMillis(), AlarmManagerService.this.mDateChangeSender);
        }
    }

    class UninstallReceiver extends BroadcastReceiver {
        public UninstallReceiver() {
            IntentFilter filter = new IntentFilter();
            filter.addAction("android.intent.action.PACKAGE_REMOVED");
            filter.addAction("android.intent.action.PACKAGE_RESTARTED");
            filter.addDataScheme("package");
            AlarmManagerService.this.mContext.registerReceiver(this, filter);
        }

        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            synchronized (AlarmManagerService.this.mLock) {
                Uri data = intent.getData();
                if (data != null) {
                    String pkg = data.getSchemeSpecificPart();
                    AlarmManagerService.this.removeLocked(pkg);
                    AlarmManagerService.this.mBroadcastStats.remove(pkg);
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final BroadcastStats getStatsLocked(PendingIntent pi) {
        String pkg = pi.getTargetPackage();
        BroadcastStats bs = this.mBroadcastStats.get(pkg);
        if (bs == null) {
            BroadcastStats bs2 = new BroadcastStats();
            this.mBroadcastStats.put(pkg, bs2);
            return bs2;
        }
        return bs;
    }

    class ResultReceiver implements PendingIntent.OnFinished {
        ResultReceiver() {
        }

        @Override // android.app.PendingIntent.OnFinished
        public void onSendFinished(PendingIntent pi, Intent intent, int resultCode, String resultData, Bundle resultExtras) {
            synchronized (AlarmManagerService.this.mLock) {
                BroadcastStats bs = AlarmManagerService.this.getStatsLocked(pi);
                if (bs != null) {
                    bs.nesting--;
                    if (bs.nesting <= 0) {
                        bs.nesting = 0;
                        bs.aggregateTime += SystemClock.elapsedRealtime() - bs.startTime;
                        Intent.FilterComparison fc = new Intent.FilterComparison(intent);
                        FilterStats fs = bs.filterStats.get(fc);
                        if (fs == null) {
                            fs = new FilterStats();
                            bs.filterStats.put(fc, fs);
                        }
                        fs.count++;
                    }
                }
                AlarmManagerService.access$1410(AlarmManagerService.this);
                if (AlarmManagerService.this.mBroadcastRefCount == 0) {
                    AlarmManagerService.this.mWakeLock.release();
                }
            }
        }
    }
}
