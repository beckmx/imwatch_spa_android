package com.android.server;

import android.R;
import android.app.ActivityManagerNative;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.SystemClock;
import android.os.UEventObserver;
import android.provider.Checkin;
import android.provider.Settings;
import android.util.EventLog;
import android.util.Log;
import com.android.internal.app.IBatteryStats;
import com.android.server.am.BatteryStatsService;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;

/* loaded from: classes.dex */
class BatteryService extends Binder {
    private static final int BATTERY_PLUGGED_NONE = 0;
    static final int BATTERY_SCALE = 100;
    private static final String BATTERY_STATS_SERVICE_NAME = "batteryinfo";
    private static final int CRITICAL_BATTERY_LEVEL = 4;
    private static final String DUMPSYS_DATA_PATH = "/data/system/";
    private static final int DUMP_MAX_LENGTH = 24576;
    private static final boolean LOCAL_LOGV = false;
    static final int LOG_BATTERY_DISCHARGE_STATUS = 2730;
    static final int LOG_BATTERY_LEVEL = 2722;
    static final int LOG_BATTERY_STATUS = 2723;
    private boolean mAcOnline;
    private int mBatteryHealth;
    private int mBatteryLevel;
    private boolean mBatteryLevelCritical;
    private boolean mBatteryPresent;
    private int mBatteryStatus;
    private String mBatteryTechnology;
    private int mBatteryTemperature;
    private int mBatteryVoltage;
    private final Context mContext;
    private int mDischargeStartLevel;
    private long mDischargeStartTime;
    private int mLastBatteryHealth;
    private int mLastBatteryLevel;
    private boolean mLastBatteryLevelCritical;
    private boolean mLastBatteryPresent;
    private int mLastBatteryStatus;
    private int mLastBatteryTemperature;
    private int mLastBatteryVoltage;
    private int mPlugType;
    private boolean mUsbOnline;
    private static final String TAG = BatteryService.class.getSimpleName();
    private static final String[] DUMPSYS_ARGS = {"--checkin", "-u"};
    private int mLastPlugType = -1;
    private UEventObserver mUEventObserver = new UEventObserver() { // from class: com.android.server.BatteryService.1
        public void onUEvent(UEventObserver.UEvent event) {
            BatteryService.this.update();
        }
    };
    private final IBatteryStats mBatteryStats = BatteryStatsService.getService();

    private native void native_update();

    public BatteryService(Context context) {
        this.mContext = context;
        this.mUEventObserver.startObserving("SUBSYSTEM=power_supply");
        update();
    }

    final boolean isPowered() {
        if (this.mAcOnline || this.mUsbOnline || this.mBatteryStatus == 1) {
            return true;
        }
        return LOCAL_LOGV;
    }

    final boolean isPowered(int plugTypeSet) {
        if (this.mBatteryStatus == 1) {
            return true;
        }
        if (plugTypeSet == 0) {
            return LOCAL_LOGV;
        }
        int plugTypeBit = 0;
        if (this.mAcOnline) {
            plugTypeBit = 0 | 1;
        }
        if (this.mUsbOnline) {
            plugTypeBit |= 2;
        }
        if ((plugTypeSet & plugTypeBit) != 0) {
            return true;
        }
        return LOCAL_LOGV;
    }

    final int getPlugType() {
        return this.mPlugType;
    }

    final int getBatteryLevel() {
        return this.mBatteryLevel;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final synchronized void update() {
        native_update();
        boolean logOutlier = LOCAL_LOGV;
        long dischargeDuration = 0;
        this.mBatteryLevelCritical = this.mBatteryLevel <= 4;
        if (this.mAcOnline) {
            this.mPlugType = 1;
        } else if (this.mUsbOnline) {
            this.mPlugType = 2;
        } else {
            this.mPlugType = 0;
        }
        if (this.mBatteryStatus != this.mLastBatteryStatus || this.mBatteryHealth != this.mLastBatteryHealth || this.mBatteryPresent != this.mLastBatteryPresent || this.mBatteryLevel != this.mLastBatteryLevel || this.mPlugType != this.mLastPlugType || this.mBatteryVoltage != this.mLastBatteryVoltage || this.mBatteryTemperature != this.mLastBatteryTemperature) {
            if (this.mPlugType != this.mLastPlugType) {
                if (this.mLastPlugType == 0) {
                    if (this.mDischargeStartTime != 0 && this.mDischargeStartLevel != this.mBatteryLevel) {
                        dischargeDuration = SystemClock.elapsedRealtime() - this.mDischargeStartTime;
                        logOutlier = true;
                        EventLog.writeEvent(LOG_BATTERY_DISCHARGE_STATUS, Long.valueOf(dischargeDuration), Integer.valueOf(this.mDischargeStartLevel), Integer.valueOf(this.mBatteryLevel));
                        this.mDischargeStartTime = 0L;
                    }
                } else if (this.mPlugType == 0) {
                    this.mDischargeStartTime = SystemClock.elapsedRealtime();
                    this.mDischargeStartLevel = this.mBatteryLevel;
                }
            }
            if (this.mBatteryStatus != this.mLastBatteryStatus || this.mBatteryHealth != this.mLastBatteryHealth || this.mBatteryPresent != this.mLastBatteryPresent || this.mPlugType != this.mLastPlugType) {
                Object[] objArr = new Object[5];
                objArr[0] = Integer.valueOf(this.mBatteryStatus);
                objArr[1] = Integer.valueOf(this.mBatteryHealth);
                objArr[2] = Integer.valueOf(this.mBatteryPresent ? 1 : 0);
                objArr[3] = Integer.valueOf(this.mPlugType);
                objArr[4] = this.mBatteryTechnology;
                EventLog.writeEvent(LOG_BATTERY_STATUS, objArr);
            }
            if (this.mBatteryLevel != this.mLastBatteryLevel || this.mBatteryVoltage != this.mLastBatteryVoltage || this.mBatteryTemperature != this.mLastBatteryTemperature) {
                EventLog.writeEvent(LOG_BATTERY_LEVEL, Integer.valueOf(this.mBatteryLevel), Integer.valueOf(this.mBatteryVoltage), Integer.valueOf(this.mBatteryTemperature));
            }
            if (this.mBatteryLevel != this.mLastBatteryLevel && this.mPlugType == 0) {
                try {
                    this.mBatteryStats.recordCurrentLevel(this.mBatteryLevel);
                } catch (RemoteException e) {
                }
            }
            if (this.mBatteryLevelCritical && !this.mLastBatteryLevelCritical && this.mPlugType == 0) {
                dischargeDuration = SystemClock.elapsedRealtime() - this.mDischargeStartTime;
                logOutlier = true;
            }
            if (this.mPlugType != 0 && this.mLastPlugType == 0) {
                Intent intent = new Intent("android.intent.action.ACTION_POWER_CONNECTED");
                intent.addFlags(536870912);
                this.mContext.sendBroadcast(intent);
            } else if (this.mPlugType == 0 && this.mLastPlugType != 0) {
                Intent intent2 = new Intent("android.intent.action.ACTION_POWER_DISCONNECTED");
                intent2.addFlags(536870912);
                this.mContext.sendBroadcast(intent2);
            }
            this.mLastBatteryStatus = this.mBatteryStatus;
            this.mLastBatteryHealth = this.mBatteryHealth;
            this.mLastBatteryPresent = this.mBatteryPresent;
            this.mLastBatteryLevel = this.mBatteryLevel;
            this.mLastPlugType = this.mPlugType;
            this.mLastBatteryVoltage = this.mBatteryVoltage;
            this.mLastBatteryTemperature = this.mBatteryTemperature;
            this.mLastBatteryLevelCritical = this.mBatteryLevelCritical;
            sendIntent();
            if (logOutlier && dischargeDuration != 0) {
                logOutlier(dischargeDuration);
            }
        }
    }

    private final void sendIntent() {
        Intent intent = new Intent("android.intent.action.BATTERY_CHANGED");
        intent.addFlags(1073741824);
        try {
            this.mBatteryStats.setOnBattery(this.mPlugType == 0 ? true : LOCAL_LOGV, this.mBatteryLevel);
        } catch (RemoteException e) {
        }
        int icon = getIcon(this.mBatteryLevel);
        intent.putExtra("status", this.mBatteryStatus);
        intent.putExtra("health", this.mBatteryHealth);
        intent.putExtra("present", this.mBatteryPresent);
        intent.putExtra("level", this.mBatteryLevel);
        intent.putExtra("scale", BATTERY_SCALE);
        intent.putExtra("icon-small", icon);
        intent.putExtra("plugged", this.mPlugType);
        intent.putExtra("voltage", this.mBatteryVoltage);
        intent.putExtra("temperature", this.mBatteryTemperature);
        intent.putExtra("technology", this.mBatteryTechnology);
        ActivityManagerNative.broadcastStickyIntent(intent, (String) null);
    }

    private final void logBatteryStats() {
        IOException e;
        RemoteException e2;
        IBinder batteryInfoService = ServiceManager.getService(BATTERY_STATS_SERVICE_NAME);
        if (batteryInfoService != null) {
            byte[] buffer = new byte[DUMP_MAX_LENGTH];
            File dumpFile = null;
            FileOutputStream dumpStream = null;
            try {
                try {
                    File dumpFile2 = new File("/data/system/batteryinfo.dump");
                    try {
                        FileOutputStream dumpStream2 = new FileOutputStream(dumpFile2);
                        try {
                            batteryInfoService.dump(dumpStream2.getFD(), DUMPSYS_ARGS);
                            dumpStream2.getFD().sync();
                            int length = (int) Math.min(dumpFile2.length(), 24576L);
                            FileInputStream fileInputStream = new FileInputStream(dumpFile2);
                            int nread = fileInputStream.read(buffer, 0, length);
                            if (nread > 0) {
                                Checkin.logEvent(this.mContext.getContentResolver(), Checkin.Events.Tag.BATTERY_DISCHARGE_INFO, new String(buffer, 0, nread));
                            }
                            if (dumpStream2 != null) {
                                try {
                                    dumpStream2.close();
                                } catch (IOException e3) {
                                    Log.e(TAG, "failed to close dumpsys output stream");
                                }
                            }
                            if (dumpFile2 != null && !dumpFile2.delete()) {
                                Log.e(TAG, "failed to delete temporary dumpsys file: " + dumpFile2.getAbsolutePath());
                            }
                        } catch (RemoteException e4) {
                            e2 = e4;
                            dumpStream = dumpStream2;
                            dumpFile = dumpFile2;
                            Log.e(TAG, "failed to dump service 'batteryinfo':" + e2);
                            if (dumpStream != null) {
                                try {
                                    dumpStream.close();
                                } catch (IOException e5) {
                                    Log.e(TAG, "failed to close dumpsys output stream");
                                }
                            }
                            if (dumpFile != null && !dumpFile.delete()) {
                                Log.e(TAG, "failed to delete temporary dumpsys file: " + dumpFile.getAbsolutePath());
                            }
                        } catch (IOException e6) {
                            e = e6;
                            dumpStream = dumpStream2;
                            dumpFile = dumpFile2;
                            Log.e(TAG, "failed to write dumpsys file: " + e);
                            if (dumpStream != null) {
                                try {
                                    dumpStream.close();
                                } catch (IOException e7) {
                                    Log.e(TAG, "failed to close dumpsys output stream");
                                }
                            }
                            if (dumpFile != null && !dumpFile.delete()) {
                                Log.e(TAG, "failed to delete temporary dumpsys file: " + dumpFile.getAbsolutePath());
                            }
                        } catch (Throwable th) {
                            th = th;
                            dumpStream = dumpStream2;
                            dumpFile = dumpFile2;
                            if (dumpStream != null) {
                                try {
                                    dumpStream.close();
                                } catch (IOException e8) {
                                    Log.e(TAG, "failed to close dumpsys output stream");
                                }
                            }
                            if (dumpFile != null && !dumpFile.delete()) {
                                Log.e(TAG, "failed to delete temporary dumpsys file: " + dumpFile.getAbsolutePath());
                            }
                            throw th;
                        }
                    } catch (RemoteException e9) {
                        e2 = e9;
                        dumpFile = dumpFile2;
                    } catch (IOException e10) {
                        e = e10;
                        dumpFile = dumpFile2;
                    } catch (Throwable th2) {
                        th = th2;
                        dumpFile = dumpFile2;
                    }
                } catch (Throwable th3) {
                    th = th3;
                }
            } catch (RemoteException e11) {
                e2 = e11;
            } catch (IOException e12) {
                e = e12;
            }
        }
    }

    private final void logOutlier(long duration) {
        ContentResolver cr = this.mContext.getContentResolver();
        String dischargeThresholdString = Settings.Gservices.getString(cr, "battery_discharge_threshold");
        String durationThresholdString = Settings.Gservices.getString(cr, "battery_discharge_duration_threshold");
        if (dischargeThresholdString != null && durationThresholdString != null) {
            try {
                long durationThreshold = Long.parseLong(durationThresholdString);
                int dischargeThreshold = Integer.parseInt(dischargeThresholdString);
                if (duration <= durationThreshold && this.mDischargeStartLevel - this.mBatteryLevel >= dischargeThreshold) {
                    logBatteryStats();
                }
            } catch (NumberFormatException e) {
                Log.e(TAG, "Invalid DischargeThresholds GService string: " + durationThresholdString + " or " + dischargeThresholdString);
            }
        }
    }

    private final int getIcon(int level) {
        if (this.mBatteryStatus == 2) {
            return R.drawable.btn_star_off_normal_holo_light;
        }
        if (this.mBatteryStatus == 3 || this.mBatteryStatus == 4 || this.mBatteryStatus == 5) {
            return R.drawable.btn_star_mtrl_alpha;
        }
        return R.drawable.btn_star_on_focused_holo_dark;
    }

    @Override // android.os.Binder
    protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.DUMP") != 0) {
            pw.println("Permission Denial: can't dump Battery service from from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid());
            return;
        }
        synchronized (this) {
            pw.println("Current Battery Service state:");
            pw.println("  AC powered: " + this.mAcOnline);
            pw.println("  USB powered: " + this.mUsbOnline);
            pw.println("  status: " + this.mBatteryStatus);
            pw.println("  health: " + this.mBatteryHealth);
            pw.println("  present: " + this.mBatteryPresent);
            pw.println("  level: " + this.mBatteryLevel);
            pw.println("  scale: 100");
            pw.println("  voltage:" + this.mBatteryVoltage);
            pw.println("  temperature: " + this.mBatteryTemperature);
            pw.println("  technology: " + this.mBatteryTechnology);
        }
    }
}
