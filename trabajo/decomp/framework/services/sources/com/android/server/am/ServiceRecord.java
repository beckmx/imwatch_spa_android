package com.android.server.am;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.ServiceInfo;
import android.os.Binder;
import android.os.IBinder;
import android.os.SystemClock;
import com.android.internal.os.BatteryStatsImpl;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/* loaded from: classes.dex */
class ServiceRecord extends Binder {
    ProcessRecord app;
    final ApplicationInfo appInfo;
    final String baseDir;
    int crashCount;
    final long createTime;
    final String dataDir;
    int executeNesting;
    long executingStart;
    final boolean exported;
    final Intent.FilterComparison intent;
    boolean isForeground;
    long lastActivity;
    int lastStartId;
    final ComponentName name;
    long nextRestartTime;
    final String packageName;
    final String permission;
    final String processName;
    final String resDir;
    int restartCount;
    long restartDelay;
    long restartTime;
    final Runnable restarter;
    final ServiceInfo serviceInfo;
    final String shortName;
    boolean startRequested;
    final BatteryStatsImpl.Uid.Pkg.Serv stats;
    String stringName;
    int totalRestartCount;
    final HashMap<Intent.FilterComparison, IntentBindRecord> bindings = new HashMap<>();
    final HashMap<IBinder, ConnectionRecord> connections = new HashMap<>();
    final List<Intent> startArgs = new ArrayList();

    void dump(PrintWriter pw, String prefix) {
        pw.print(prefix);
        pw.print("intent={");
        pw.print(this.intent.getIntent().toShortString(true, false));
        pw.println('}');
        pw.print(prefix);
        pw.print("packageName=");
        pw.println(this.packageName);
        pw.print(prefix);
        pw.print("processName=");
        pw.println(this.processName);
        if (this.permission != null) {
            pw.print(prefix);
            pw.print("permission=");
            pw.println(this.permission);
        }
        long now = SystemClock.uptimeMillis();
        pw.print(prefix);
        pw.print("baseDir=");
        pw.print(this.baseDir);
        if (!this.resDir.equals(this.baseDir)) {
            pw.print(" resDir=");
        }
        pw.print(this.resDir);
        pw.print(" dataDir=");
        pw.println(this.dataDir);
        pw.print(prefix);
        pw.print("app=");
        pw.println(this.app);
        pw.print(prefix);
        pw.print("isForeground=");
        pw.print(this.isForeground);
        pw.print(" lastActivity=");
        pw.println(this.lastActivity - now);
        pw.print(prefix);
        pw.print("startRequested=");
        pw.print(this.startRequested);
        pw.print(" startId=");
        pw.print(this.lastStartId);
        pw.print(" executeNesting=");
        pw.print(this.executeNesting);
        pw.print(" executingStart=");
        pw.print(this.executingStart - now);
        pw.print(" crashCount=");
        pw.println(this.crashCount);
        pw.print(prefix);
        pw.print("totalRestartCount=");
        pw.print(this.totalRestartCount);
        pw.print(" restartCount=");
        pw.print(this.restartCount);
        pw.print(" restartDelay=");
        pw.print(this.restartDelay);
        pw.print(" restartTime=");
        pw.print(this.restartTime - now);
        pw.print(" nextRestartTime=");
        pw.println(this.nextRestartTime - now);
        if (this.bindings.size() > 0) {
            for (IntentBindRecord b : this.bindings.values()) {
                pw.print(prefix);
                pw.print("* IntentBindRecord{");
                pw.print(Integer.toHexString(System.identityHashCode(b)));
                pw.println("}:");
                b.dumpInService(pw, prefix + "  ");
            }
        }
        if (this.connections.size() > 0) {
            pw.print(prefix);
            pw.println("All Connections:");
            for (ConnectionRecord c : this.connections.values()) {
                pw.print(prefix);
                pw.print("  ");
                pw.println(c);
            }
        }
    }

    ServiceRecord(BatteryStatsImpl.Uid.Pkg.Serv servStats, ComponentName name, Intent.FilterComparison intent, ServiceInfo sInfo, Runnable restarter) {
        this.stats = servStats;
        this.name = name;
        this.shortName = name.flattenToShortString();
        this.intent = intent;
        this.serviceInfo = sInfo;
        this.appInfo = sInfo.applicationInfo;
        this.packageName = sInfo.applicationInfo.packageName;
        this.processName = sInfo.processName;
        this.permission = sInfo.permission;
        this.baseDir = sInfo.applicationInfo.sourceDir;
        this.resDir = sInfo.applicationInfo.publicSourceDir;
        this.dataDir = sInfo.applicationInfo.dataDir;
        this.exported = sInfo.exported;
        this.restarter = restarter;
        long uptimeMillis = SystemClock.uptimeMillis();
        this.lastActivity = uptimeMillis;
        this.createTime = uptimeMillis;
    }

    public AppBindRecord retrieveAppBindingLocked(Intent intent, ProcessRecord app) {
        Intent.FilterComparison filter = new Intent.FilterComparison(intent);
        IntentBindRecord i = this.bindings.get(filter);
        if (i == null) {
            i = new IntentBindRecord(this, filter);
            this.bindings.put(filter, i);
        }
        AppBindRecord a = i.apps.get(app);
        if (a != null) {
            return a;
        }
        AppBindRecord a2 = new AppBindRecord(this, i, app);
        i.apps.put(app, a2);
        return a2;
    }

    public void resetRestartCounter() {
        this.restartCount = 0;
        this.restartDelay = 0L;
        this.restartTime = 0L;
    }

    public String toString() {
        if (this.stringName != null) {
            return this.stringName;
        }
        StringBuilder sb = new StringBuilder(128);
        sb.append("ServiceRecord{").append(Integer.toHexString(System.identityHashCode(this))).append(' ').append(this.shortName).append('}');
        String sb2 = sb.toString();
        this.stringName = sb2;
        return sb2;
    }
}
