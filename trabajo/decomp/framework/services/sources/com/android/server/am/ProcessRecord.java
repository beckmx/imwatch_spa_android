package com.android.server.am;

import android.app.ActivityManager;
import android.app.Dialog;
import android.app.IApplicationThread;
import android.app.IInstrumentationWatcher;
import android.content.ComponentName;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.PrintWriterPrinter;
import com.android.internal.os.BatteryStatsImpl;
import com.android.server.Watchdog;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;

/* loaded from: classes.dex */
class ProcessRecord implements Watchdog.PssRequestor {
    int adjSeq;
    Object adjSource;
    Object adjTarget;
    String adjType;
    Dialog anrDialog;
    boolean bad;
    final BatteryStatsImpl.Uid.Proc batteryStats;
    Dialog crashDialog;
    boolean crashing;
    ActivityManager.ProcessErrorStateInfo crashingReport;
    int curAdj;
    int curRawAdj;
    BroadcastRecord curReceiver;
    int curSchedGroup;
    boolean debugging;
    ComponentName errorReportReceiver;
    IBinder forcingToForeground;
    boolean foregroundServices;
    int hiddenAdj;
    final ApplicationInfo info;
    Bundle instrumentationArguments;
    ComponentName instrumentationClass;
    ApplicationInfo instrumentationInfo;
    String instrumentationProfileFile;
    ComponentName instrumentationResultClass;
    IInstrumentationWatcher instrumentationWatcher;
    long lastLowMemory;
    int lastPss;
    long lastRequestedGc;
    int maxAdj;
    boolean notResponding;
    ActivityManager.ProcessErrorStateInfo notRespondingReport;
    boolean persistent;
    int persistentActivities;
    int pid;
    final String processName;
    boolean removed;
    boolean reportLowMemory;
    int setAdj;
    boolean setIsForeground;
    int setRawAdj;
    int setSchedGroup;
    boolean starting;
    String stringName;
    IApplicationThread thread;
    Dialog waitDialog;
    boolean waitedForDebugger;
    final HashSet<String> pkgList = new HashSet<>();
    final ArrayList activities = new ArrayList();
    final HashSet services = new HashSet();
    final HashSet<ServiceRecord> executingServices = new HashSet<>();
    final HashSet<ConnectionRecord> connections = new HashSet<>();
    final HashSet<ReceiverList> receivers = new HashSet<>();
    final HashMap pubProviders = new HashMap();
    final HashSet conProviders = new HashSet();

    void dump(PrintWriter pw, String prefix) {
        if (this.info.className != null) {
            pw.print(prefix);
            pw.print("class=");
            pw.println(this.info.className);
        }
        if (this.info.manageSpaceActivityName != null) {
            pw.print(prefix);
            pw.print("manageSpaceActivityName=");
            pw.println(this.info.manageSpaceActivityName);
        }
        pw.print(prefix);
        pw.print("dir=");
        pw.print(this.info.sourceDir);
        pw.print(" publicDir=");
        pw.print(this.info.publicSourceDir);
        pw.print(" data=");
        pw.println(this.info.dataDir);
        pw.print(prefix);
        pw.print("packageList=");
        pw.println(this.pkgList);
        if (this.instrumentationClass != null || this.instrumentationProfileFile != null || this.instrumentationArguments != null) {
            pw.print(prefix);
            pw.print("instrumentationClass=");
            pw.print(this.instrumentationClass);
            pw.print(" instrumentationProfileFile=");
            pw.println(this.instrumentationProfileFile);
            pw.print(prefix);
            pw.print("instrumentationArguments=");
            pw.println(this.instrumentationArguments);
            pw.print(prefix);
            pw.print("instrumentationInfo=");
            pw.println(this.instrumentationInfo);
            if (this.instrumentationInfo != null) {
                this.instrumentationInfo.dump(new PrintWriterPrinter(pw), prefix + "  ");
            }
        }
        pw.print(prefix);
        pw.print("thread=");
        pw.print(this.thread);
        pw.print(" curReceiver=");
        pw.println(this.curReceiver);
        pw.print(prefix);
        pw.print("pid=");
        pw.print(this.pid);
        pw.print(" starting=");
        pw.print(this.starting);
        pw.print(" lastPss=");
        pw.println(this.lastPss);
        pw.print(prefix);
        pw.print("oom: max=");
        pw.print(this.maxAdj);
        pw.print(" hidden=");
        pw.print(this.hiddenAdj);
        pw.print(" curRaw=");
        pw.print(this.curRawAdj);
        pw.print(" setRaw=");
        pw.print(this.setRawAdj);
        pw.print(" cur=");
        pw.print(this.curAdj);
        pw.print(" set=");
        pw.println(this.setAdj);
        pw.print(prefix);
        pw.print("curSchedGroup=");
        pw.print(this.curSchedGroup);
        pw.print(" setSchedGroup=");
        pw.println(this.setSchedGroup);
        pw.print(prefix);
        pw.print("setIsForeground=");
        pw.print(this.setIsForeground);
        pw.print(" foregroundServices=");
        pw.print(this.foregroundServices);
        pw.print(" forcingToForeground=");
        pw.println(this.forcingToForeground);
        pw.print(prefix);
        pw.print("persistent=");
        pw.print(this.persistent);
        pw.print(" removed=");
        pw.print(this.removed);
        pw.print(" persistentActivities=");
        pw.println(this.persistentActivities);
        if (this.debugging || this.crashing || this.crashDialog != null || this.notResponding || this.anrDialog != null || this.bad) {
            pw.print(prefix);
            pw.print("debugging=");
            pw.print(this.debugging);
            pw.print(" crashing=");
            pw.print(this.crashing);
            pw.print(" ");
            pw.print(this.crashDialog);
            pw.print(" notResponding=");
            pw.print(this.notResponding);
            pw.print(" ");
            pw.print(this.anrDialog);
            pw.print(" bad=");
            pw.print(this.bad);
            if (this.errorReportReceiver != null) {
                pw.print(" errorReportReceiver=");
                pw.print(this.errorReportReceiver.flattenToShortString());
            }
            pw.println();
        }
        if (this.activities.size() > 0) {
            pw.print(prefix);
            pw.print("activities=");
            pw.println(this.activities);
        }
        if (this.services.size() > 0) {
            pw.print(prefix);
            pw.print("services=");
            pw.println(this.services);
        }
        if (this.executingServices.size() > 0) {
            pw.print(prefix);
            pw.print("executingServices=");
            pw.println(this.executingServices);
        }
        if (this.connections.size() > 0) {
            pw.print(prefix);
            pw.print("connections=");
            pw.println(this.connections);
        }
        if (this.pubProviders.size() > 0) {
            pw.print(prefix);
            pw.print("pubProviders=");
            pw.println(this.pubProviders);
        }
        if (this.conProviders.size() > 0) {
            pw.print(prefix);
            pw.print("conProviders=");
            pw.println(this.conProviders);
        }
        if (this.receivers.size() > 0) {
            pw.print(prefix);
            pw.print("receivers=");
            pw.println(this.receivers);
        }
    }

    ProcessRecord(BatteryStatsImpl.Uid.Proc _batteryStats, IApplicationThread _thread, ApplicationInfo _info, String _processName) {
        this.batteryStats = _batteryStats;
        this.info = _info;
        this.processName = _processName;
        this.pkgList.add(_info.packageName);
        this.thread = _thread;
        this.maxAdj = ActivityManagerService.EMPTY_APP_ADJ;
        this.hiddenAdj = ActivityManagerService.HIDDEN_APP_MIN_ADJ;
        this.setRawAdj = -100;
        this.curRawAdj = -100;
        this.setAdj = -100;
        this.curAdj = -100;
        this.persistent = false;
        this.removed = false;
        this.persistentActivities = 0;
    }

    public void setPid(int _pid) {
        this.pid = _pid;
        this.stringName = null;
    }

    public boolean isInterestingToUserLocked() {
        int size = this.activities.size();
        for (int i = 0; i < size; i++) {
            HistoryRecord r = (HistoryRecord) this.activities.get(i);
            if (r.isInterestingToUserLocked()) {
                return true;
            }
        }
        return false;
    }

    public void stopFreezingAllLocked() {
        int i = this.activities.size();
        while (i > 0) {
            i--;
            ((HistoryRecord) this.activities.get(i)).stopFreezingScreenLocked(true);
        }
    }

    @Override // com.android.server.Watchdog.PssRequestor
    public void requestPss() {
        IApplicationThread localThread = this.thread;
        if (localThread != null) {
            try {
                localThread.requestPss();
            } catch (RemoteException e) {
            }
        }
    }

    public String toString() {
        if (this.stringName != null) {
            return this.stringName;
        }
        StringBuilder sb = new StringBuilder(128);
        sb.append("ProcessRecord{");
        sb.append(Integer.toHexString(System.identityHashCode(this)));
        sb.append(' ');
        sb.append(this.pid);
        sb.append(':');
        sb.append(this.processName);
        sb.append('/');
        sb.append(this.info.uid);
        sb.append('}');
        String sb2 = sb.toString();
        this.stringName = sb2;
        return sb2;
    }

    public boolean addPackage(String pkg) {
        if (this.pkgList.contains(pkg)) {
            return false;
        }
        this.pkgList.add(pkg);
        return true;
    }

    public void resetPackageList() {
        this.pkgList.clear();
        this.pkgList.add(this.info.packageName);
    }

    public String[] getPackageList() {
        int size = this.pkgList.size();
        if (size == 0) {
            return null;
        }
        String[] list = new String[size];
        this.pkgList.toArray(list);
        return list;
    }
}
