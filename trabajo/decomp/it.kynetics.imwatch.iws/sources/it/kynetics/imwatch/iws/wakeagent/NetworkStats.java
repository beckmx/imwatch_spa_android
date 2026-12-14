package it.kynetics.imwatch.iws.wakeagent;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.util.Log;
import it.imwatch.common.Configuration;
import it.imwatch.common.util.DebugHelper;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;

/* loaded from: classes.dex */
public class NetworkStats {
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final long NETWORK_INTERVAL = 5000;
    private final String TAG = "Network_Stats";
    private Context mContext;
    private String[] processes;

    public NetworkStats(String[] strArr, Context context) {
        this.processes = strArr;
        this.mContext = context;
    }

    private String checkFatherProcess(String str, Context context) {
        for (ActivityManager.RunningAppProcessInfo runningAppProcessInfo : ((ActivityManager) context.getSystemService("activity")).getRunningAppProcesses()) {
            if (runningAppProcessInfo.processName.equals(str) && !runningAppProcessInfo.pkgList[0].equals(runningAppProcessInfo.processName)) {
                if (Configuration.LOG_ENABLED) {
                    Log.w("Network_Stats", "[" + runningAppProcessInfo.processName + "] belongs to [" + runningAppProcessInfo.pkgList[0] + "]");
                }
                return runningAppProcessInfo.pkgList[0];
            }
        }
        return str;
    }

    private int getReceivedBytes(int i) {
        try {
            BufferedReader bufferedReader = new BufferedReader(new FileReader(new File("/proc/uid_stat/" + i + "/tcp_rcv")), 8192);
            try {
                String readLine = bufferedReader.readLine();
                bufferedReader.close();
                return Integer.parseInt(readLine);
            } catch (FileNotFoundException e) {
                return 0;
            } catch (IOException e2) {
                e = e2;
                e.printStackTrace();
                return 0;
            }
        } catch (FileNotFoundException e3) {
            return 0;
        } catch (IOException e4) {
            e = e4;
        }
    }

    private int getSentBytes(int i) {
        try {
            BufferedReader bufferedReader = new BufferedReader(new FileReader(new File("/proc/uid_stat/" + i + "/tcp_snd")), 8192);
            try {
                String readLine = bufferedReader.readLine();
                bufferedReader.close();
                return Integer.parseInt(readLine);
            } catch (FileNotFoundException e) {
                return 0;
            } catch (IOException e2) {
                e = e2;
                e.printStackTrace();
                return 0;
            }
        } catch (FileNotFoundException e3) {
            return 0;
        } catch (IOException e4) {
            e = e4;
        }
    }

    private int getUid(String str, Context context) {
        int i = -1;
        for (ApplicationInfo applicationInfo : context.getPackageManager().getInstalledApplications(128)) {
            if (applicationInfo.packageName.equals(str)) {
                i = applicationInfo.uid;
            }
        }
        return i;
    }

    public long getTrafficBytes() {
        long j = 0;
        for (String str : this.processes) {
            int uid = getUid(checkFatherProcess(str, this.mContext), this.mContext);
            j += getReceivedBytes(uid) + getSentBytes(uid);
        }
        return j;
    }

    public boolean valuesIncreased() {
        long trafficBytes = getTrafficBytes();
        if (DEBUG) {
            Log.i("Network_Stats", "Actual bytes: " + trafficBytes);
        }
        try {
            Thread.sleep(NETWORK_INTERVAL);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        long trafficBytes2 = getTrafficBytes();
        if (DEBUG) {
            Log.i("Network_Stats", "Actual bytes: " + trafficBytes2);
        }
        return trafficBytes2 > trafficBytes;
    }
}
