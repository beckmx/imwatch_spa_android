package com.android.server.am;

import android.net.Uri;
import java.io.PrintWriter;
import java.util.HashSet;
import java.util.Iterator;

/* loaded from: classes.dex */
class UriPermission {
    String stringName;
    final int uid;
    final Uri uri;
    int modeFlags = 0;
    int globalModeFlags = 0;
    final HashSet<HistoryRecord> readActivities = new HashSet<>();
    final HashSet<HistoryRecord> writeActivities = new HashSet<>();

    UriPermission(int _uid, Uri _uri) {
        this.uid = _uid;
        this.uri = _uri;
    }

    void clearModes(int modeFlags) {
        if ((modeFlags & 1) != 0) {
            this.globalModeFlags &= -2;
            modeFlags &= -2;
            if (this.readActivities.size() > 0) {
                Iterator i$ = this.readActivities.iterator();
                while (i$.hasNext()) {
                    HistoryRecord r = i$.next();
                    r.readUriPermissions.remove(this);
                    if (r.readUriPermissions.size() == 0) {
                        r.readUriPermissions = null;
                    }
                }
                this.readActivities.clear();
            }
        }
        if ((modeFlags & 2) != 0) {
            this.globalModeFlags &= -3;
            int i = modeFlags & (-3);
            if (this.readActivities.size() > 0) {
                Iterator i$2 = this.readActivities.iterator();
                while (i$2.hasNext()) {
                    HistoryRecord r2 = i$2.next();
                    r2.writeUriPermissions.remove(this);
                    if (r2.writeUriPermissions.size() == 0) {
                        r2.writeUriPermissions = null;
                    }
                }
                this.readActivities.clear();
            }
        }
    }

    public String toString() {
        if (this.stringName != null) {
            return this.stringName;
        }
        StringBuilder sb = new StringBuilder(128);
        sb.append("UriPermission{");
        sb.append(Integer.toHexString(System.identityHashCode(this)));
        sb.append(' ');
        sb.append(this.uri);
        sb.append('}');
        String sb2 = sb.toString();
        this.stringName = sb2;
        return sb2;
    }

    void dump(PrintWriter pw, String prefix) {
        pw.print(prefix);
        pw.print("modeFlags=0x");
        pw.print(Integer.toHexString(this.modeFlags));
        pw.print(" uid=");
        pw.print(this.uid);
        pw.print(" globalModeFlags=0x");
        pw.println(Integer.toHexString(this.globalModeFlags));
        if (this.readActivities.size() != 0) {
            pw.print(prefix);
            pw.print("readActivities=");
            pw.println(this.readActivities);
        }
        if (this.writeActivities.size() != 0) {
            pw.print(prefix);
            pw.print("writeActivities=");
            pw.println(this.writeActivities);
        }
    }
}
