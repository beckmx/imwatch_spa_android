package com.android.server;

import android.content.ContentResolver;
import android.database.ContentObserver;
import android.os.SystemProperties;
import android.provider.Settings;

/* compiled from: SystemServer.java */
/* loaded from: classes.dex */
class ServerThread extends Thread {
    private static final boolean INCLUDE_BACKUP = false;
    private static final boolean INCLUDE_DEMO = false;
    private static final int LOG_BOOT_PROGRESS_SYSTEM_RUN = 3010;
    private static final String TAG = "SystemServer";
    private ContentResolver mContentResolver;

    ServerThread() {
    }

    /* compiled from: SystemServer.java */
    private class AdbSettingsObserver extends ContentObserver {
        public AdbSettingsObserver() {
            super(null);
        }

        @Override // android.database.ContentObserver
        public void onChange(boolean selfChange) {
            boolean enableAdb = Settings.Secure.getInt(ServerThread.this.mContentResolver, "adb_enabled", 0) > 0;
            SystemProperties.set("persist.service.adb.enable", enableAdb ? "1" : "0");
        }
    }

    /* JADX WARN: Can't wrap try/catch for region: R(25:(5:51|52|53|54|55)|(2:56|57)|58|59|(3:61|62|63)|64|65|(2:67|68)|(2:69|70)|(5:72|73|74|75|76)|77|78|79|80|82|83|(2:85|86)|(3:87|88|(1:90))|(2:92|93)|(2:94|95)|96|97|98|(5:99|100|101|102|103)|(2:104|105)) */
    /* JADX WARN: Can't wrap try/catch for region: R(26:(5:51|52|53|54|55)|56|57|58|59|(3:61|62|63)|64|65|(2:67|68)|(2:69|70)|(5:72|73|74|75|76)|77|78|79|80|82|83|(2:85|86)|(3:87|88|(1:90))|(2:92|93)|(2:94|95)|96|97|98|(5:99|100|101|102|103)|(2:104|105)) */
    /* JADX WARN: Code restructure failed: missing block: B:117:0x03df, code lost:
    
        r5 = move-exception;
     */
    /* JADX WARN: Code restructure failed: missing block: B:118:0x03e0, code lost:
    
        android.util.Log.e(com.android.server.ServerThread.TAG, "Failure starting HeadsetObserver", r5);
     */
    /* JADX WARN: Code restructure failed: missing block: B:130:0x03a8, code lost:
    
        r5 = move-exception;
     */
    /* JADX WARN: Code restructure failed: missing block: B:131:0x03a9, code lost:
    
        android.util.Log.e(com.android.server.ServerThread.TAG, "Failure starting Location Manager", r5);
     */
    /* JADX WARN: Code restructure failed: missing block: B:132:0x039d, code lost:
    
        r5 = move-exception;
     */
    /* JADX WARN: Code restructure failed: missing block: B:133:0x039e, code lost:
    
        android.util.Log.e(com.android.server.ServerThread.TAG, "Failure starting DeviceStorageMonitor service", r5);
     */
    /* JADX WARN: Code restructure failed: missing block: B:135:0x0392, code lost:
    
        r5 = move-exception;
     */
    /* JADX WARN: Code restructure failed: missing block: B:136:0x0393, code lost:
    
        android.util.Log.e(com.android.server.ServerThread.TAG, "Failure starting Mount Service", r5);
     */
    /* JADX WARN: Code restructure failed: missing block: B:149:0x0366, code lost:
    
        r5 = move-exception;
     */
    /* JADX WARN: Code restructure failed: missing block: B:150:0x0367, code lost:
    
        android.util.Log.e(com.android.server.ServerThread.TAG, "Failure starting NetStat Service", r5);
     */
    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Removed duplicated region for block: B:28:0x02be  */
    /* JADX WARN: Removed duplicated region for block: B:31:0x02df  */
    /* JADX WARN: Removed duplicated region for block: B:33:0x02e4  */
    /* JADX WARN: Removed duplicated region for block: B:35:0x02e9  */
    /* JADX WARN: Removed duplicated region for block: B:40:0x02f7  */
    /* JADX WARN: Removed duplicated region for block: B:50:0x03ff  */
    /* JADX WARN: Removed duplicated region for block: B:51:0x0153 A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /* JADX WARN: Removed duplicated region for block: B:90:0x024d A[Catch: Throwable -> 0x03be, TRY_LEAVE, TryCatch #16 {Throwable -> 0x03be, blocks: (B:88:0x022b, B:90:0x024d), top: B:87:0x022b }] */
    /* JADX WARN: Type inference failed for: r17v0, types: [android.os.IBinder, com.android.server.HardwareService] */
    /* JADX WARN: Type inference failed for: r30v2, types: [android.os.IBinder, com.android.server.WindowManagerService] */
    /* JADX WARN: Type inference failed for: r8v3, types: [android.os.IBinder, com.android.server.PowerManagerService] */
    /* JADX WARN: Type inference failed for: r9v6, types: [android.os.IBinder, com.android.server.AlarmManagerService] */
    @Override // java.lang.Thread, java.lang.Runnable
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public void run() {
        /*
            Method dump skipped, instructions count: 1064
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: com.android.server.ServerThread.run():void");
    }
}
