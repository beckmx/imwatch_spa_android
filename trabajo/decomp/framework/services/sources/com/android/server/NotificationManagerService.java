package com.android.server;

import android.R;
import android.app.ActivityManagerNative;
import android.app.IActivityManager;
import android.app.INotificationManager;
import android.app.ITransientNotification;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.database.ContentObserver;
import android.media.AsyncPlayer;
import android.net.Uri;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.os.RemoteException;
import android.os.SystemProperties;
import android.os.Vibrator;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.EventLog;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import com.android.server.status.StatusBarService;
import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Arrays;

/* loaded from: classes.dex */
class NotificationManagerService extends INotificationManager.Stub {
    private static final int BATTERY_BLINK_OFF = 2875;
    private static final int BATTERY_BLINK_ON = 125;
    private static final int BATTERY_FULL_ARGB = -16711936;
    private static final int BATTERY_LOW_ARGB = -65536;
    private static final int BATTERY_MEDIUM_ARGB = -256;
    private static final boolean DBG = false;
    private static final int DEFAULT_STREAM_TYPE = 5;
    private static final long[] DEFAULT_VIBRATE_PATTERN = {0, 250, 250, 250};
    private static final int EVENT_LOG_CANCEL = 2751;
    private static final int EVENT_LOG_CANCEL_ALL = 2752;
    private static final int EVENT_LOG_ENQUEUE = 2750;
    private static final int LONG_DELAY = 3500;
    private static final int MESSAGE_TIMEOUT = 2;
    private static final int SHORT_DELAY = 2000;
    private static final String TAG = "NotificationService";
    private Notification mAdbNotification;
    private boolean mBatteryCharging;
    private boolean mBatteryFull;
    private boolean mBatteryLow;
    private int mBatteryPlugged;
    final Context mContext;
    private int mDisabledNotifications;
    private WorkerHandler mHandler;
    private HardwareService mHardware;
    private NotificationRecord mLedNotification;
    private ArrayList<NotificationRecord> mNotificationList;
    private final SettingsObserver mSettingsObserver;
    private NotificationRecord mSoundNotification;
    private StatusBarService mStatusBarService;
    private boolean mSystemReady;
    private ArrayList<ToastRecord> mToastQueue;
    private NotificationRecord mVibrateNotification;
    final IBinder mForegroundToken = new Binder();
    private Vibrator mVibrator = new Vibrator();
    private boolean mAdbEnabled = DBG;
    private boolean mAdbNotificationShown = DBG;
    private ArrayList<NotificationRecord> mLights = new ArrayList<>();
    private StatusBarService.NotificationCallbacks mNotificationCallbacks = new StatusBarService.NotificationCallbacks() { // from class: com.android.server.NotificationManagerService.1
        @Override // com.android.server.status.StatusBarService.NotificationCallbacks
        public void onSetDisabled(int status) {
            synchronized (NotificationManagerService.this.mNotificationList) {
                NotificationManagerService.this.mDisabledNotifications = status;
                if ((NotificationManagerService.this.mDisabledNotifications & 4) != 0) {
                    long identity = Binder.clearCallingIdentity();
                    try {
                        NotificationManagerService.this.mSound.stop();
                        Binder.restoreCallingIdentity(identity);
                        identity = Binder.clearCallingIdentity();
                        try {
                            NotificationManagerService.this.mVibrator.cancel();
                        } finally {
                        }
                    } finally {
                    }
                }
            }
        }

        @Override // com.android.server.status.StatusBarService.NotificationCallbacks
        public void onClearAll() {
            NotificationManagerService.this.cancelAll();
        }

        @Override // com.android.server.status.StatusBarService.NotificationCallbacks
        public void onNotificationClick(String pkg, int id) {
            NotificationManagerService.this.cancelNotification(pkg, id, 16);
        }

        @Override // com.android.server.status.StatusBarService.NotificationCallbacks
        public void onPanelRevealed() {
            synchronized (NotificationManagerService.this.mNotificationList) {
                NotificationManagerService.this.mSoundNotification = null;
                long identity = Binder.clearCallingIdentity();
                try {
                    NotificationManagerService.this.mSound.stop();
                    Binder.restoreCallingIdentity(identity);
                    NotificationManagerService.this.mVibrateNotification = null;
                    identity = Binder.clearCallingIdentity();
                    try {
                        NotificationManagerService.this.mVibrator.cancel();
                        Binder.restoreCallingIdentity(identity);
                        NotificationManagerService.this.mLights.clear();
                        NotificationManagerService.this.mLedNotification = null;
                        NotificationManagerService.this.updateLightsLocked();
                    } finally {
                    }
                } finally {
                }
            }
        }
    };
    private BroadcastReceiver mIntentReceiver = new BroadcastReceiver() { // from class: com.android.server.NotificationManagerService.2
        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            Uri uri;
            String pkgName;
            String action = intent.getAction();
            if (action.equals("android.intent.action.BATTERY_CHANGED")) {
                boolean batteryCharging = intent.getIntExtra("plugged", 0) != 0;
                int level = intent.getIntExtra("level", -1);
                boolean batteryLow = level >= 0 && level <= 10;
                int status = intent.getIntExtra("status", 1);
                boolean batteryFull = status == 5 || level >= 90;
                if (batteryCharging != NotificationManagerService.this.mBatteryCharging || batteryLow != NotificationManagerService.this.mBatteryLow || batteryFull != NotificationManagerService.this.mBatteryFull) {
                    NotificationManagerService.this.mBatteryCharging = batteryCharging;
                    NotificationManagerService.this.mBatteryLow = batteryLow;
                    NotificationManagerService.this.mBatteryFull = batteryFull;
                    NotificationManagerService.this.updateLights();
                }
                NotificationManagerService.this.mBatteryPlugged = intent.getIntExtra("plugged", 0);
                NotificationManagerService.this.updateAdbNotification();
                return;
            }
            if ((action.equals("android.intent.action.PACKAGE_REMOVED") || action.equals("android.intent.action.PACKAGE_RESTARTED")) && (uri = intent.getData()) != null && (pkgName = uri.getSchemeSpecificPart()) != null) {
                NotificationManagerService.this.cancelAllNotifications(pkgName);
            }
        }
    };
    final IActivityManager mAm = ActivityManagerNative.getDefault();
    private AsyncPlayer mSound = new AsyncPlayer(TAG);

    /* JADX INFO: Access modifiers changed from: private */
    public static String idDebugString(Context baseContext, String packageName, int id) {
        Context c;
        if (packageName != null) {
            try {
                c = baseContext.createPackageContext(packageName, 0);
            } catch (PackageManager.NameNotFoundException e) {
                c = baseContext;
            }
        } else {
            c = baseContext;
        }
        Resources r = c.getResources();
        try {
            return r.getResourceName(id);
        } catch (Resources.NotFoundException e2) {
            return "<name unknown>";
        }
    }

    private static final class NotificationRecord {
        ITransientNotification callback;
        int duration;
        int id;
        Notification notification;
        String pkg;
        IBinder statusBarKey;

        NotificationRecord(String pkg, int id, Notification notification) {
            this.pkg = pkg;
            this.id = id;
            this.notification = notification;
        }

        void dump(PrintWriter pw, String prefix, Context baseContext) {
            pw.println(prefix + this);
            pw.println(prefix + "  icon=0x" + Integer.toHexString(this.notification.icon) + " / " + NotificationManagerService.idDebugString(baseContext, this.pkg, this.notification.icon));
            pw.println(prefix + "  contentIntent=" + this.notification.contentIntent);
            pw.println(prefix + "  deleteIntent=" + this.notification.deleteIntent);
            pw.println(prefix + "  tickerText=" + ((Object) this.notification.tickerText));
            pw.println(prefix + "  contentView=" + this.notification.contentView);
            pw.println(prefix + "  defaults=0x" + Integer.toHexString(this.notification.defaults));
            pw.println(prefix + "  flags=0x" + Integer.toHexString(this.notification.flags));
            pw.println(prefix + "  sound=" + this.notification.sound);
            pw.println(prefix + "  vibrate=" + Arrays.toString(this.notification.vibrate));
            pw.println(prefix + "  ledARGB=0x" + Integer.toHexString(this.notification.ledARGB) + " ledOnMS=" + this.notification.ledOnMS + " ledOffMS=" + this.notification.ledOffMS);
        }

        public final String toString() {
            return "NotificationRecord{" + Integer.toHexString(System.identityHashCode(this)) + " pkg=" + this.pkg + " id=" + Integer.toHexString(this.id) + "}";
        }
    }

    private static final class ToastRecord {
        final ITransientNotification callback;
        int duration;
        final int pid;
        final String pkg;

        ToastRecord(int pid, String pkg, ITransientNotification callback, int duration) {
            this.pid = pid;
            this.pkg = pkg;
            this.callback = callback;
            this.duration = duration;
        }

        void update(int duration) {
            this.duration = duration;
        }

        void dump(PrintWriter pw, String prefix) {
            pw.println(prefix + this);
        }

        public final String toString() {
            return "ToastRecord{" + Integer.toHexString(System.identityHashCode(this)) + " pkg=" + this.pkg + " callback=" + this.callback + " duration=" + this.duration;
        }
    }

    class SettingsObserver extends ContentObserver {
        SettingsObserver(Handler handler) {
            super(handler);
        }

        void observe() {
            ContentResolver resolver = NotificationManagerService.this.mContext.getContentResolver();
            resolver.registerContentObserver(Settings.Secure.getUriFor("adb_enabled"), NotificationManagerService.DBG, this);
            update();
        }

        @Override // android.database.ContentObserver
        public void onChange(boolean selfChange) {
            update();
        }

        public void update() {
            ContentResolver resolver = NotificationManagerService.this.mContext.getContentResolver();
            NotificationManagerService.this.mAdbEnabled = Settings.Secure.getInt(resolver, "adb_enabled", 0) != 0;
            NotificationManagerService.this.updateAdbNotification();
        }
    }

    NotificationManagerService(Context context, StatusBarService statusBar, HardwareService hardware) {
        this.mContext = context;
        this.mHardware = hardware;
        this.mSound.setUsesWakeLock(context);
        this.mToastQueue = new ArrayList<>();
        this.mNotificationList = new ArrayList<>();
        this.mHandler = new WorkerHandler();
        this.mStatusBarService = statusBar;
        statusBar.setNotificationCallbacks(this.mNotificationCallbacks);
        if (Settings.Secure.getInt(this.mContext.getContentResolver(), "device_provisioned", 0) == 0) {
        }
        IntentFilter filter = new IntentFilter();
        filter.addAction("android.intent.action.BATTERY_CHANGED");
        filter.addAction("android.intent.action.PACKAGE_REMOVED");
        filter.addAction("android.intent.action.PACKAGE_RESTARTED");
        this.mContext.registerReceiver(this.mIntentReceiver, filter);
        this.mSettingsObserver = new SettingsObserver(this.mHandler);
        this.mSettingsObserver.observe();
    }

    void systemReady() {
        this.mSystemReady = true;
    }

    public void enqueueToast(String pkg, ITransientNotification callback, int duration) {
        Log.i(TAG, "enqueueToast pkg=" + pkg + " callback=" + callback + " duration=" + duration);
        if (pkg != null && callback != null) {
            synchronized (this.mToastQueue) {
                int callingPid = Binder.getCallingPid();
                long callingId = Binder.clearCallingIdentity();
                try {
                    int index = indexOfToastLocked(pkg, callback);
                    if (index >= 0) {
                        ToastRecord record = this.mToastQueue.get(index);
                        record.update(duration);
                    } else {
                        ToastRecord record2 = new ToastRecord(callingPid, pkg, callback, duration);
                        this.mToastQueue.add(record2);
                        index = this.mToastQueue.size() - 1;
                        keepProcessAliveLocked(callingPid);
                    }
                    if (index == 0) {
                        showNextToastLocked();
                    }
                } finally {
                    Binder.restoreCallingIdentity(callingId);
                }
            }
            return;
        }
        Log.e(TAG, "Not doing toast. pkg=" + pkg + " callback=" + callback);
    }

    public void cancelToast(String pkg, ITransientNotification callback) {
        Log.i(TAG, "cancelToast pkg=" + pkg + " callback=" + callback);
        if (pkg != null && callback != null) {
            synchronized (this.mToastQueue) {
                long callingId = Binder.clearCallingIdentity();
                try {
                    int index = indexOfToastLocked(pkg, callback);
                    if (index >= 0) {
                        cancelToastLocked(index);
                    } else {
                        Log.w(TAG, "Toast already cancelled. pkg=" + pkg + " callback=" + callback);
                    }
                } finally {
                    Binder.restoreCallingIdentity(callingId);
                }
            }
            return;
        }
        Log.e(TAG, "Not cancelling notification. pkg=" + pkg + " callback=" + callback);
    }

    private void showNextToastLocked() {
        ToastRecord record = this.mToastQueue.get(0);
        while (record != null) {
            try {
                record.callback.show();
                scheduleTimeoutLocked(record, DBG);
                return;
            } catch (RemoteException e) {
                Log.w(TAG, "Object died trying to show notification " + record.callback + " in package " + record.pkg);
                int index = this.mToastQueue.indexOf(record);
                if (index >= 0) {
                    this.mToastQueue.remove(index);
                }
                keepProcessAliveLocked(record.pid);
                if (this.mToastQueue.size() > 0) {
                    ToastRecord record2 = this.mToastQueue.get(0);
                    record = record2;
                } else {
                    record = null;
                }
            }
        }
    }

    private void cancelToastLocked(int index) {
        ToastRecord record = this.mToastQueue.get(index);
        try {
            record.callback.hide();
        } catch (RemoteException e) {
            Log.w(TAG, "Object died trying to hide notification " + record.callback + " in package " + record.pkg);
        }
        this.mToastQueue.remove(index);
        keepProcessAliveLocked(record.pid);
        if (this.mToastQueue.size() > 0) {
            showNextToastLocked();
        }
    }

    private void scheduleTimeoutLocked(ToastRecord r, boolean immediate) {
        long delay;
        Message m = Message.obtain(this.mHandler, 2, r);
        if (immediate) {
            delay = 0;
        } else {
            delay = r.duration == 1 ? LONG_DELAY : SHORT_DELAY;
        }
        this.mHandler.removeCallbacksAndMessages(r);
        this.mHandler.sendMessageDelayed(m, delay);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleTimeout(ToastRecord record) {
        synchronized (this.mToastQueue) {
            int index = indexOfToastLocked(record.pkg, record.callback);
            if (index >= 0) {
                cancelToastLocked(index);
            }
        }
    }

    private int indexOfToastLocked(String pkg, ITransientNotification callback) {
        IBinder cbak = callback.asBinder();
        ArrayList<ToastRecord> list = this.mToastQueue;
        int len = list.size();
        for (int i = 0; i < len; i++) {
            ToastRecord r = list.get(i);
            if (r.pkg.equals(pkg) && r.callback.asBinder() == cbak) {
                return i;
            }
        }
        return -1;
    }

    private void keepProcessAliveLocked(int pid) {
        int toastCount = 0;
        ArrayList<ToastRecord> list = this.mToastQueue;
        int N = list.size();
        for (int i = 0; i < N; i++) {
            ToastRecord r = list.get(i);
            if (r.pid == pid) {
                toastCount++;
            }
        }
        try {
            this.mAm.setProcessForeground(this.mForegroundToken, pid, toastCount > 0 ? true : DBG);
        } catch (RemoteException e) {
        }
    }

    private final class WorkerHandler extends Handler {
        private WorkerHandler() {
        }

        @Override // android.os.Handler
        public void handleMessage(Message msg) {
            switch (msg.what) {
                case 2:
                    NotificationManagerService.this.handleTimeout((ToastRecord) msg.obj);
                    break;
            }
        }
    }

    /* JADX WARN: Removed duplicated region for block: B:57:0x0248  */
    /* JADX WARN: Removed duplicated region for block: B:63:0x0258 A[Catch: all -> 0x0307, TryCatch #0 {, blocks: (B:21:0x0105, B:23:0x0118, B:24:0x0124, B:26:0x012c, B:28:0x0158, B:30:0x0164, B:31:0x0172, B:34:0x019d, B:36:0x01a9, B:38:0x01b3, B:39:0x01ba, B:41:0x01dd, B:43:0x01e4, B:46:0x0206, B:47:0x0209, B:48:0x0212, B:51:0x021e, B:53:0x0228, B:55:0x0230, B:59:0x024e, B:61:0x02a4, B:63:0x0258, B:64:0x025a, B:67:0x0268, B:69:0x0270, B:70:0x0275, B:76:0x02a1, B:78:0x037a, B:79:0x037d, B:82:0x0368, B:84:0x02ab, B:86:0x02c2, B:87:0x02ca, B:89:0x02d4, B:90:0x02e3, B:94:0x0380, B:96:0x038f, B:99:0x030f, B:100:0x0312, B:101:0x0313, B:104:0x0333, B:107:0x0339, B:108:0x033c, B:111:0x033f, B:113:0x0346, B:116:0x0358, B:119:0x035e, B:120:0x0361, B:121:0x02e9, B:103:0x0317, B:72:0x027e, B:74:0x028a, B:115:0x034a, B:45:0x01f2), top: B:20:0x0105, inners: #1, #2, #3, #4 }] */
    /* JADX WARN: Removed duplicated region for block: B:66:0x0264  */
    /* JADX WARN: Removed duplicated region for block: B:69:0x0270 A[Catch: all -> 0x0307, TryCatch #0 {, blocks: (B:21:0x0105, B:23:0x0118, B:24:0x0124, B:26:0x012c, B:28:0x0158, B:30:0x0164, B:31:0x0172, B:34:0x019d, B:36:0x01a9, B:38:0x01b3, B:39:0x01ba, B:41:0x01dd, B:43:0x01e4, B:46:0x0206, B:47:0x0209, B:48:0x0212, B:51:0x021e, B:53:0x0228, B:55:0x0230, B:59:0x024e, B:61:0x02a4, B:63:0x0258, B:64:0x025a, B:67:0x0268, B:69:0x0270, B:70:0x0275, B:76:0x02a1, B:78:0x037a, B:79:0x037d, B:82:0x0368, B:84:0x02ab, B:86:0x02c2, B:87:0x02ca, B:89:0x02d4, B:90:0x02e3, B:94:0x0380, B:96:0x038f, B:99:0x030f, B:100:0x0312, B:101:0x0313, B:104:0x0333, B:107:0x0339, B:108:0x033c, B:111:0x033f, B:113:0x0346, B:116:0x0358, B:119:0x035e, B:120:0x0361, B:121:0x02e9, B:103:0x0317, B:72:0x027e, B:74:0x028a, B:115:0x034a, B:45:0x01f2), top: B:20:0x0105, inners: #1, #2, #3, #4 }] */
    /* JADX WARN: Removed duplicated region for block: B:74:0x028a A[Catch: all -> 0x0379, TRY_LEAVE, TryCatch #2 {all -> 0x0379, blocks: (B:72:0x027e, B:74:0x028a), top: B:71:0x027e, outer: #0 }] */
    /* JADX WARN: Removed duplicated region for block: B:80:0x0376  */
    /* JADX WARN: Removed duplicated region for block: B:81:0x0370  */
    /* JADX WARN: Removed duplicated region for block: B:82:0x0368 A[Catch: all -> 0x0307, TryCatch #0 {, blocks: (B:21:0x0105, B:23:0x0118, B:24:0x0124, B:26:0x012c, B:28:0x0158, B:30:0x0164, B:31:0x0172, B:34:0x019d, B:36:0x01a9, B:38:0x01b3, B:39:0x01ba, B:41:0x01dd, B:43:0x01e4, B:46:0x0206, B:47:0x0209, B:48:0x0212, B:51:0x021e, B:53:0x0228, B:55:0x0230, B:59:0x024e, B:61:0x02a4, B:63:0x0258, B:64:0x025a, B:67:0x0268, B:69:0x0270, B:70:0x0275, B:76:0x02a1, B:78:0x037a, B:79:0x037d, B:82:0x0368, B:84:0x02ab, B:86:0x02c2, B:87:0x02ca, B:89:0x02d4, B:90:0x02e3, B:94:0x0380, B:96:0x038f, B:99:0x030f, B:100:0x0312, B:101:0x0313, B:104:0x0333, B:107:0x0339, B:108:0x033c, B:111:0x033f, B:113:0x0346, B:116:0x0358, B:119:0x035e, B:120:0x0361, B:121:0x02e9, B:103:0x0317, B:72:0x027e, B:74:0x028a, B:115:0x034a, B:45:0x01f2), top: B:20:0x0105, inners: #1, #2, #3, #4 }] */
    /* JADX WARN: Removed duplicated region for block: B:83:0x0362  */
    /* JADX WARN: Removed duplicated region for block: B:86:0x02c2 A[Catch: all -> 0x0307, TryCatch #0 {, blocks: (B:21:0x0105, B:23:0x0118, B:24:0x0124, B:26:0x012c, B:28:0x0158, B:30:0x0164, B:31:0x0172, B:34:0x019d, B:36:0x01a9, B:38:0x01b3, B:39:0x01ba, B:41:0x01dd, B:43:0x01e4, B:46:0x0206, B:47:0x0209, B:48:0x0212, B:51:0x021e, B:53:0x0228, B:55:0x0230, B:59:0x024e, B:61:0x02a4, B:63:0x0258, B:64:0x025a, B:67:0x0268, B:69:0x0270, B:70:0x0275, B:76:0x02a1, B:78:0x037a, B:79:0x037d, B:82:0x0368, B:84:0x02ab, B:86:0x02c2, B:87:0x02ca, B:89:0x02d4, B:90:0x02e3, B:94:0x0380, B:96:0x038f, B:99:0x030f, B:100:0x0312, B:101:0x0313, B:104:0x0333, B:107:0x0339, B:108:0x033c, B:111:0x033f, B:113:0x0346, B:116:0x0358, B:119:0x035e, B:120:0x0361, B:121:0x02e9, B:103:0x0317, B:72:0x027e, B:74:0x028a, B:115:0x034a, B:45:0x01f2), top: B:20:0x0105, inners: #1, #2, #3, #4 }] */
    /* JADX WARN: Removed duplicated region for block: B:89:0x02d4 A[Catch: all -> 0x0307, TryCatch #0 {, blocks: (B:21:0x0105, B:23:0x0118, B:24:0x0124, B:26:0x012c, B:28:0x0158, B:30:0x0164, B:31:0x0172, B:34:0x019d, B:36:0x01a9, B:38:0x01b3, B:39:0x01ba, B:41:0x01dd, B:43:0x01e4, B:46:0x0206, B:47:0x0209, B:48:0x0212, B:51:0x021e, B:53:0x0228, B:55:0x0230, B:59:0x024e, B:61:0x02a4, B:63:0x0258, B:64:0x025a, B:67:0x0268, B:69:0x0270, B:70:0x0275, B:76:0x02a1, B:78:0x037a, B:79:0x037d, B:82:0x0368, B:84:0x02ab, B:86:0x02c2, B:87:0x02ca, B:89:0x02d4, B:90:0x02e3, B:94:0x0380, B:96:0x038f, B:99:0x030f, B:100:0x0312, B:101:0x0313, B:104:0x0333, B:107:0x0339, B:108:0x033c, B:111:0x033f, B:113:0x0346, B:116:0x0358, B:119:0x035e, B:120:0x0361, B:121:0x02e9, B:103:0x0317, B:72:0x027e, B:74:0x028a, B:115:0x034a, B:45:0x01f2), top: B:20:0x0105, inners: #1, #2, #3, #4 }] */
    /* JADX WARN: Removed duplicated region for block: B:93:0x037e  */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public void enqueueNotification(java.lang.String r25, int r26, android.app.Notification r27, int[] r28) {
        /*
            Method dump skipped, instructions count: 916
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: com.android.server.NotificationManagerService.enqueueNotification(java.lang.String, int, android.app.Notification, int[]):void");
    }

    private void sendAccessibilityEvent(Notification notification, CharSequence packageName) {
        AccessibilityManager manager = AccessibilityManager.getInstance(this.mContext);
        if (manager.isEnabled()) {
            AccessibilityEvent event = AccessibilityEvent.obtain(64);
            event.setPackageName(packageName);
            event.setClassName(Notification.class.getName());
            event.setParcelableData(notification);
            CharSequence tickerText = notification.tickerText;
            if (!TextUtils.isEmpty(tickerText)) {
                event.getText().add(tickerText);
            }
            manager.sendAccessibilityEvent(event);
        }
    }

    private void cancelNotificationLocked(NotificationRecord r) {
        long identity;
        if (r.notification.icon != 0) {
            identity = Binder.clearCallingIdentity();
            try {
                this.mStatusBarService.removeIcon(r.statusBarKey);
                Binder.restoreCallingIdentity(identity);
                r.statusBarKey = null;
            } finally {
            }
        }
        if (this.mSoundNotification == r) {
            this.mSoundNotification = null;
            identity = Binder.clearCallingIdentity();
            try {
                this.mSound.stop();
            } finally {
            }
        }
        if (this.mVibrateNotification == r) {
            this.mVibrateNotification = null;
            identity = Binder.clearCallingIdentity();
            try {
                this.mVibrator.cancel();
            } finally {
            }
        }
        this.mLights.remove(r);
        if (this.mLedNotification == r) {
            this.mLedNotification = null;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void cancelNotification(String pkg, int id, int mustHaveFlags) {
        EventLog.writeEvent(EVENT_LOG_CANCEL, pkg, Integer.valueOf(id), Integer.valueOf(mustHaveFlags));
        synchronized (this.mNotificationList) {
            int index = indexOfNotificationLocked(pkg, id);
            if (index >= 0) {
                NotificationRecord r = this.mNotificationList.get(index);
                if ((r.notification.flags & mustHaveFlags) == mustHaveFlags) {
                    this.mNotificationList.remove(index);
                    cancelNotificationLocked(r);
                    updateLightsLocked();
                }
            }
        }
    }

    private void cancelAllNotificationsInt(String pkg, int mustHaveFlags) {
        EventLog.writeEvent(EVENT_LOG_CANCEL_ALL, pkg, Integer.valueOf(mustHaveFlags));
        synchronized (this.mNotificationList) {
            int N = this.mNotificationList.size();
            boolean canceledSomething = DBG;
            for (int i = N - 1; i >= 0; i--) {
                NotificationRecord r = this.mNotificationList.get(i);
                if ((r.notification.flags & mustHaveFlags) == mustHaveFlags && r.pkg.equals(pkg)) {
                    this.mNotificationList.remove(i);
                    cancelNotificationLocked(r);
                    canceledSomething = true;
                }
            }
            if (canceledSomething) {
                updateLightsLocked();
            }
        }
    }

    public void cancelNotification(String pkg, int id) {
        cancelNotification(pkg, id, 0);
    }

    public void cancelAllNotifications(String pkg) {
        cancelAllNotificationsInt(pkg, 0);
    }

    public void cancelAll() {
        synchronized (this.mNotificationList) {
            int N = this.mNotificationList.size();
            for (int i = N - 1; i >= 0; i--) {
                NotificationRecord r = this.mNotificationList.get(i);
                if ((r.notification.flags & 34) == 0) {
                    if (r.notification.deleteIntent != null) {
                        try {
                            r.notification.deleteIntent.send();
                        } catch (PendingIntent.CanceledException ex) {
                            Log.w(TAG, "canceled PendingIntent for " + r.pkg, ex);
                        }
                    }
                    this.mNotificationList.remove(i);
                    cancelNotificationLocked(r);
                }
            }
            updateLightsLocked();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateLights() {
        synchronized (this.mNotificationList) {
            updateLightsLocked();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateLightsLocked() {
        int n;
        if (this.mBatteryLow) {
            this.mHardware.setLightFlashing_UNCHECKED(3, BATTERY_LOW_ARGB, 1, BATTERY_BLINK_ON, BATTERY_BLINK_OFF);
        } else if (this.mBatteryCharging) {
            if (this.mBatteryFull) {
                this.mHardware.setLightColor_UNCHECKED(3, BATTERY_FULL_ARGB);
            } else {
                this.mHardware.setLightColor_UNCHECKED(3, BATTERY_MEDIUM_ARGB);
            }
        } else {
            this.mHardware.setLightOff_UNCHECKED(3);
        }
        if (this.mLedNotification == null && (n = this.mLights.size()) > 0) {
            this.mLedNotification = this.mLights.get(n - 1);
        }
        if (this.mLedNotification == null) {
            this.mHardware.setLightOff_UNCHECKED(4);
        } else {
            this.mHardware.setLightFlashing_UNCHECKED(4, this.mLedNotification.notification.ledARGB, 1, this.mLedNotification.notification.ledOnMS, this.mLedNotification.notification.ledOffMS);
        }
    }

    private int indexOfNotificationLocked(String pkg, int id) {
        ArrayList<NotificationRecord> list = this.mNotificationList;
        int len = list.size();
        for (int i = 0; i < len; i++) {
            NotificationRecord r = list.get(i);
            if (r.id == id && r.pkg.equals(pkg)) {
                return i;
            }
        }
        return -1;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateAdbNotification() {
        NotificationManager notificationManager;
        NotificationManager notificationManager2;
        if (this.mAdbEnabled && this.mBatteryPlugged == 2) {
            if (!"0".equals(SystemProperties.get("persist.adb.notify")) && !this.mAdbNotificationShown && (notificationManager2 = (NotificationManager) this.mContext.getSystemService("notification")) != null) {
                Resources r = this.mContext.getResources();
                CharSequence title = r.getText(R.string.config_searchKeyTargetActivity);
                CharSequence message = r.getText(R.string.config_secondaryBuiltInDisplayCutout);
                if (this.mAdbNotification == null) {
                    this.mAdbNotification = new Notification();
                    this.mAdbNotification.icon = R.drawable.btn_star_label_background;
                    this.mAdbNotification.when = 0L;
                    this.mAdbNotification.flags = 2;
                    this.mAdbNotification.tickerText = title;
                    this.mAdbNotification.defaults |= 1;
                }
                Intent intent = new Intent("android.settings.APPLICATION_DEVELOPMENT_SETTINGS");
                intent.setFlags(270532608);
                intent.setComponent(new ComponentName("com.android.settings", "com.android.settings.DevelopmentSettings"));
                PendingIntent pi = PendingIntent.getActivity(this.mContext, 0, intent, 0);
                this.mAdbNotification.setLatestEventInfo(this.mContext, title, message, pi);
                this.mAdbNotificationShown = true;
                notificationManager2.notify(R.string.config_searchKeyTargetActivity, this.mAdbNotification);
                return;
            }
            return;
        }
        if (this.mAdbNotificationShown && (notificationManager = (NotificationManager) this.mContext.getSystemService("notification")) != null) {
            this.mAdbNotificationShown = DBG;
            notificationManager.cancel(R.string.config_searchKeyTargetActivity);
        }
    }

    protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.DUMP") != 0) {
            pw.println("Permission Denial: can't dump NotificationManager from from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid());
            return;
        }
        pw.println("Current Notification Manager state:");
        synchronized (this.mToastQueue) {
            int N = this.mToastQueue.size();
            if (N > 0) {
                pw.println("  Toast Queue:");
                for (int i = 0; i < N; i++) {
                    this.mToastQueue.get(i).dump(pw, "    ");
                }
                pw.println("  ");
            }
        }
        synchronized (this.mNotificationList) {
            int N2 = this.mNotificationList.size();
            if (N2 > 0) {
                pw.println("  Notification List:");
                for (int i2 = 0; i2 < N2; i2++) {
                    this.mNotificationList.get(i2).dump(pw, "    ", this.mContext);
                }
                pw.println("  ");
            }
            int N3 = this.mLights.size();
            if (N3 > 0) {
                pw.println("  Lights List:");
                for (int i3 = 0; i3 < N3; i3++) {
                    this.mLights.get(i3).dump(pw, "    ", this.mContext);
                }
                pw.println("  ");
            }
            pw.println("  mSoundNotification=" + this.mSoundNotification);
            pw.println("  mSound=" + this.mSound);
            pw.println("  mVibrateNotification=" + this.mVibrateNotification);
            pw.println("  mDisabledNotifications=0x" + Integer.toHexString(this.mDisabledNotifications));
            pw.println("  mSystemReady=" + this.mSystemReady);
        }
    }
}
