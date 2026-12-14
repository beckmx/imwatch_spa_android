package com.android.server;

import android.R;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.IPackageDataObserver;
import android.content.pm.IPackageManager;
import android.os.Binder;
import android.os.Handler;
import android.os.Message;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.StatFs;
import android.os.SystemClock;
import android.os.SystemProperties;
import android.provider.Settings;
import android.util.EventLog;
import android.util.Log;

/* loaded from: classes.dex */
class DeviceStorageMonitorService extends Binder {
    private static final String CACHE_PATH = "/cache";
    private static final String DATA_PATH = "/data";
    private static final boolean DEBUG = false;
    private static final long DEFAULT_CHECK_INTERVAL = 60000;
    private static final long DEFAULT_DISK_FREE_CHANGE_REPORTING_THRESHOLD = 2097152;
    private static final int DEFAULT_FREE_STORAGE_LOG_INTERVAL_IN_MINUTES = 720;
    private static final int DEFAULT_THRESHOLD_PERCENTAGE = 10;
    private static final int DEVICE_MEMORY_WHAT = 1;
    private static final int EVENT_LOG_FREE_STORAGE_LEFT = 2746;
    private static final int EVENT_LOG_LOW_STORAGE_NOTIFICATION = 2745;
    private static final int EVENT_LOG_STORAGE_BELOW_THRESHOLD = 2744;
    private static final int LOW_MEMORY_NOTIFICATION_ID = 1;
    private static final int MONITOR_INTERVAL = 1;
    static final String SERVICE = "devicestoragemonitor";
    private static final String SYSTEM_PATH = "/system";
    private static final String TAG = "DeviceStorageMonitorService";
    private static final int _FALSE = 0;
    private static final int _TRUE = 1;
    private static final boolean localLOGV = false;
    private CachePackageDataObserver mClearCacheObserver;
    private boolean mClearingCache;
    private ContentResolver mContentResolver;
    private Context mContext;
    private long mFreeMem;
    private long mLastReportedFreeMem;
    private boolean mLowMemFlag = DEBUG;
    private long mThreadStartTime = -1;
    private boolean mClearSucceeded = DEBUG;
    Handler mHandler = new Handler() { // from class: com.android.server.DeviceStorageMonitorService.1
        @Override // android.os.Handler
        public void handleMessage(Message msg) {
            if (msg.what == 1) {
                DeviceStorageMonitorService.this.checkMemory(msg.arg1 == 1 ? true : DeviceStorageMonitorService.DEBUG);
            } else {
                Log.e(DeviceStorageMonitorService.TAG, "Will not process invalid message");
            }
        }
    };
    private long mLastReportedFreeMemTime = 0;
    private StatFs mDataFileStats = new StatFs(DATA_PATH);
    private StatFs mSystemFileStats = new StatFs(SYSTEM_PATH);
    private StatFs mCacheFileStats = new StatFs(CACHE_PATH);
    private long mTotalMemory = (this.mDataFileStats.getBlockCount() * this.mDataFileStats.getBlockSize()) / 100;
    private Intent mStorageLowIntent = new Intent("android.intent.action.DEVICE_STORAGE_LOW");
    private Intent mStorageOkIntent = new Intent("android.intent.action.DEVICE_STORAGE_OK");

    class CachePackageDataObserver extends IPackageDataObserver.Stub {
        CachePackageDataObserver() {
        }

        public void onRemoveCompleted(String packageName, boolean succeeded) {
            DeviceStorageMonitorService.this.mClearSucceeded = succeeded;
            DeviceStorageMonitorService.this.mClearingCache = DeviceStorageMonitorService.DEBUG;
            DeviceStorageMonitorService.this.postCheckMemoryMsg(DeviceStorageMonitorService.DEBUG, 0L);
        }
    }

    private final void restatDataDir() {
        try {
            this.mDataFileStats.restat(DATA_PATH);
            this.mFreeMem = this.mDataFileStats.getAvailableBlocks() * this.mDataFileStats.getBlockSize();
        } catch (IllegalArgumentException e) {
        }
        String debugFreeMem = SystemProperties.get("debug.freemem");
        if (!"".equals(debugFreeMem)) {
            this.mFreeMem = Long.parseLong(debugFreeMem);
        }
        long freeMemLogInterval = Settings.Gservices.getLong(this.mContentResolver, "sys_free_storage_log_interval", 720L) * 60 * 1000;
        long currTime = SystemClock.elapsedRealtime();
        if (this.mLastReportedFreeMemTime == 0 || currTime - this.mLastReportedFreeMemTime >= freeMemLogInterval) {
            this.mLastReportedFreeMemTime = currTime;
            long mFreeSystem = -1;
            long mFreeCache = -1;
            try {
                this.mSystemFileStats.restat(SYSTEM_PATH);
                mFreeSystem = this.mSystemFileStats.getAvailableBlocks() * this.mSystemFileStats.getBlockSize();
            } catch (IllegalArgumentException e2) {
            }
            try {
                this.mCacheFileStats.restat(CACHE_PATH);
                mFreeCache = this.mCacheFileStats.getAvailableBlocks() * this.mCacheFileStats.getBlockSize();
            } catch (IllegalArgumentException e3) {
            }
            this.mCacheFileStats.restat(CACHE_PATH);
            EventLog.writeEvent(EVENT_LOG_FREE_STORAGE_LEFT, Long.valueOf(this.mFreeMem), Long.valueOf(mFreeSystem), Long.valueOf(mFreeCache));
        }
        long threshold = Settings.Gservices.getLong(this.mContentResolver, "disk_free_change_reporting_threshold", DEFAULT_DISK_FREE_CHANGE_REPORTING_THRESHOLD);
        long delta = this.mFreeMem - this.mLastReportedFreeMem;
        if (delta > threshold || delta < (-threshold)) {
            this.mLastReportedFreeMem = this.mFreeMem;
            EventLog.writeEvent(EVENT_LOG_STORAGE_BELOW_THRESHOLD, this.mFreeMem);
        }
    }

    private final void clearCache() {
        if (this.mClearCacheObserver == null) {
            this.mClearCacheObserver = new CachePackageDataObserver();
        }
        this.mClearingCache = true;
        try {
            IPackageManager.Stub.asInterface(ServiceManager.getService("package")).freeStorageAndNotify(getMemThreshold(), this.mClearCacheObserver);
        } catch (RemoteException e) {
            Log.w(TAG, "Failed to get handle for PackageManger Exception: " + e);
            this.mClearingCache = DEBUG;
            this.mClearSucceeded = DEBUG;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void checkMemory(boolean checkCache) {
        if (this.mClearingCache) {
            long diffTime = System.currentTimeMillis() - this.mThreadStartTime;
            if (diffTime > 600000) {
                Log.w(TAG, "Thread that clears cache file seems to run for ever");
            }
        } else {
            restatDataDir();
            long memThreshold = getMemThreshold();
            if (this.mFreeMem < memThreshold) {
                if (!this.mLowMemFlag) {
                    if (checkCache) {
                        this.mThreadStartTime = System.currentTimeMillis();
                        this.mClearSucceeded = DEBUG;
                        clearCache();
                    } else {
                        Log.i(TAG, "Running low on memory. Sending notification");
                        sendNotification();
                        this.mLowMemFlag = true;
                    }
                }
            } else if (this.mLowMemFlag) {
                Log.i(TAG, "Memory available. Cancelling notification");
                cancelNotification();
                this.mLowMemFlag = DEBUG;
            }
        }
        postCheckMemoryMsg(true, DEFAULT_CHECK_INTERVAL);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void postCheckMemoryMsg(boolean clearCache, long delay) {
        this.mHandler.removeMessages(1);
        this.mHandler.sendMessageDelayed(this.mHandler.obtainMessage(1, clearCache ? 1 : 0, 0), delay);
    }

    private long getMemThreshold() {
        int value = Settings.Gservices.getInt(this.mContentResolver, "sys_storage_threshold_percentage", DEFAULT_THRESHOLD_PERCENTAGE);
        return this.mTotalMemory * value;
    }

    public DeviceStorageMonitorService(Context context) {
        this.mContext = context;
        this.mContentResolver = this.mContext.getContentResolver();
        checkMemory(true);
    }

    private final void sendNotification() {
        EventLog.writeEvent(EVENT_LOG_LOW_STORAGE_NOTIFICATION, this.mFreeMem);
        Intent lowMemIntent = new Intent("android.intent.action.MANAGE_PACKAGE_STORAGE");
        lowMemIntent.putExtra("memory", this.mFreeMem);
        lowMemIntent.addFlags(268435456);
        NotificationManager mNotificationMgr = (NotificationManager) this.mContext.getSystemService("notification");
        CharSequence title = this.mContext.getText(R.string.config_hapticFeedbackCustomizationFile);
        CharSequence details = this.mContext.getText(R.string.config_hdmiCecActiveSourceLostActivity);
        PendingIntent intent = PendingIntent.getActivity(this.mContext, 0, lowMemIntent, 0);
        Notification notification = new Notification();
        notification.icon = R.drawable.btn_search_dialog_pressed;
        notification.tickerText = title;
        notification.flags |= 32;
        notification.setLatestEventInfo(this.mContext, title, details, intent);
        mNotificationMgr.notify(1, notification);
        this.mContext.sendStickyBroadcast(this.mStorageLowIntent);
    }

    private final void cancelNotification() {
        NotificationManager mNotificationMgr = (NotificationManager) this.mContext.getSystemService("notification");
        mNotificationMgr.cancel(1);
        this.mContext.removeStickyBroadcast(this.mStorageLowIntent);
        this.mContext.sendBroadcast(this.mStorageOkIntent);
    }

    public void updateMemory() {
        int callingUid = getCallingUid();
        if (callingUid == 1000) {
            postCheckMemoryMsg(true, 0L);
        }
    }
}
