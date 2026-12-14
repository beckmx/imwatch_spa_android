package it.kynetics.imwatch.imagent.otherapps;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.util.Log;
import it.imwatch.common.Configuration;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;

/* loaded from: classes.dex */
public class NetworkStats {
    private static final long NETWORK_INTERVAL = 1000;
    private final String TAG = "Network_Stats";
    private int actual_rcv;
    private int actual_snd;
    private String process;
    private int uid;

    public NetworkStats(String str, Context context) {
        this.process = checkFatherProcess(str, context);
        this.uid = getUid(this.process, context);
        getActualBytes();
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

    private void getActualBytes() {
        this.actual_snd = getSentBytes();
        this.actual_rcv = getReceivedBytes();
    }

    private int getReceivedBytes() {
        try {
            BufferedReader bufferedReader = new BufferedReader(new FileReader(new File("/proc/uid_stat/" + this.uid + "/tcp_rcv")), 8192);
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

    private int getSentBytes() {
        try {
            BufferedReader bufferedReader = new BufferedReader(new FileReader(new File("/proc/uid_stat/" + this.uid + "/tcp_snd")), 8192);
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

    public boolean valuesIncreased() {
        int receivedBytes = getReceivedBytes() + getSentBytes();
        try {
            Thread.sleep(NETWORK_INTERVAL);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        int receivedBytes2 = getReceivedBytes() + getSentBytes();
        if (receivedBytes2 <= receivedBytes || receivedBytes2 - receivedBytes <= 30) {
            return false;
        }
        if (Configuration.LOG_ENABLED) {
            Log.i("Network_Stats", "Traffic: " + (receivedBytes2 - receivedBytes) + " bytes in " + NETWORK_INTERVAL + " seconds");
        }
        return true;
    }
}
