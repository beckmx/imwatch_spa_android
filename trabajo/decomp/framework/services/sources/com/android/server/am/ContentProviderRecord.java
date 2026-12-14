package com.android.server.am;

import android.app.IActivityManager;
import android.content.pm.ApplicationInfo;
import android.content.pm.ProviderInfo;
import java.io.PrintWriter;
import java.util.HashSet;

/* loaded from: classes.dex */
class ContentProviderRecord extends IActivityManager.ContentProviderHolder {
    ProcessRecord app;
    final ApplicationInfo appInfo;
    final HashSet<ProcessRecord> clients;
    int externals;
    ProcessRecord launchingApp;
    String stringName;
    final int uid;

    public ContentProviderRecord(ProviderInfo _info, ApplicationInfo ai) {
        super(_info);
        this.clients = new HashSet<>();
        this.uid = ai.uid;
        this.appInfo = ai;
        this.noReleaseNeeded = this.uid == 0 || this.uid == 1000;
    }

    public ContentProviderRecord(ContentProviderRecord cpr) {
        super(cpr.info);
        this.clients = new HashSet<>();
        this.uid = cpr.uid;
        this.appInfo = cpr.appInfo;
        this.noReleaseNeeded = cpr.noReleaseNeeded;
    }

    public boolean canRunHere(ProcessRecord app) {
        return (this.info.multiprocess || this.info.processName.equals(app.processName)) && (this.uid == 1000 || this.uid == app.info.uid);
    }

    void dump(PrintWriter pw, String prefix) {
        pw.print(prefix);
        pw.print("package=");
        pw.print(this.info.applicationInfo.packageName);
        pw.print("process=");
        pw.println(this.info.processName);
        pw.print(prefix);
        pw.print("app=");
        pw.println(this.app);
        if (this.launchingApp != null) {
            pw.print(prefix);
            pw.print("launchingApp=");
            pw.println(this.launchingApp);
        }
        pw.print(prefix);
        pw.print("uid=");
        pw.print(this.uid);
        pw.print(" provider=");
        pw.println(this.provider);
        pw.print(prefix);
        pw.print("name=");
        pw.println(this.info.authority);
        if (this.info.isSyncable || this.info.multiprocess || this.info.initOrder != 0) {
            pw.print(prefix);
            pw.print("isSyncable=");
            pw.print(this.info.isSyncable);
            pw.print("multiprocess=");
            pw.print(this.info.multiprocess);
            pw.print(" initOrder=");
            pw.println(this.info.initOrder);
        }
        if (this.clients.size() > 0) {
            pw.print(prefix);
            pw.print("clients=");
            pw.println(this.clients);
        }
        if (this.externals != 0) {
            pw.print(prefix);
            pw.print("externals=");
            pw.println(this.externals);
        }
    }

    public String toString() {
        if (this.stringName != null) {
            return this.stringName;
        }
        StringBuilder sb = new StringBuilder(128);
        sb.append("ContentProviderRecord{");
        sb.append(Integer.toHexString(System.identityHashCode(this)));
        sb.append(' ');
        sb.append(this.info.name);
        sb.append('}');
        String sb2 = sb.toString();
        this.stringName = sb2;
        return sb2;
    }
}
