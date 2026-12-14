package com.android.server.am;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.os.SystemClock;
import java.io.PrintWriter;

/* loaded from: classes.dex */
class TaskRecord {
    final String affinity;
    Intent affinityIntent;
    final boolean clearOnBackground;
    Intent intent;
    long lastActiveTime;
    int numActivities;
    ComponentName origActivity;
    ComponentName realActivity;
    boolean rootWasReset;
    String stringName;
    final int taskId;

    TaskRecord(int _taskId, ActivityInfo info, Intent _intent, boolean _clearOnBackground) {
        this.taskId = _taskId;
        this.affinity = info.taskAffinity;
        this.clearOnBackground = _clearOnBackground;
        setIntent(_intent, info);
    }

    void touchActiveTime() {
        this.lastActiveTime = SystemClock.elapsedRealtime();
    }

    long getInactiveDuration() {
        return SystemClock.elapsedRealtime() - this.lastActiveTime;
    }

    void setIntent(Intent _intent, ActivityInfo info) {
        this.stringName = null;
        if (info.targetActivity == null) {
            this.intent = _intent;
            this.realActivity = _intent != null ? _intent.getComponent() : null;
            this.origActivity = null;
        } else {
            ComponentName targetComponent = new ComponentName(info.packageName, info.targetActivity);
            if (_intent != null) {
                Intent targetIntent = new Intent(_intent);
                targetIntent.setComponent(targetComponent);
                this.intent = targetIntent;
                this.realActivity = targetComponent;
                this.origActivity = _intent.getComponent();
            } else {
                this.intent = null;
                this.realActivity = targetComponent;
                this.origActivity = new ComponentName(info.packageName, info.name);
            }
        }
        if (this.intent != null && (this.intent.getFlags() & 2097152) != 0) {
            this.rootWasReset = true;
        }
    }

    void dump(PrintWriter pw, String prefix) {
        if (this.clearOnBackground || this.numActivities != 0 || this.rootWasReset) {
            pw.print(prefix);
            pw.print("clearOnBackground=");
            pw.print(this.clearOnBackground);
            pw.print(" numActivities=");
            pw.print(this.numActivities);
            pw.print(" rootWasReset=");
            pw.println(this.rootWasReset);
        }
        if (this.affinity != null) {
            pw.print(prefix);
            pw.print("affinity=");
            pw.println(this.affinity);
        }
        if (this.intent != null) {
            StringBuilder sb = new StringBuilder(128);
            sb.append(prefix);
            sb.append("intent={");
            this.intent.toShortString(sb, true, false);
            sb.append('}');
            pw.println(sb.toString());
        }
        if (this.affinityIntent != null) {
            StringBuilder sb2 = new StringBuilder(128);
            sb2.append(prefix);
            sb2.append("affinityIntent={");
            this.affinityIntent.toShortString(sb2, true, false);
            sb2.append('}');
            pw.println(sb2.toString());
        }
        if (this.origActivity != null) {
            pw.print(prefix);
            pw.print("origActivity=");
            pw.println(this.origActivity.flattenToShortString());
        }
        if (this.realActivity != null) {
            pw.print(prefix);
            pw.print("realActivity=");
            pw.println(this.realActivity.flattenToShortString());
        }
        pw.print(prefix);
        pw.print("lastActiveTime=");
        pw.print(this.lastActiveTime);
        pw.print(" (inactive for ");
        pw.print(getInactiveDuration() / 1000);
        pw.println("s)");
    }

    public String toString() {
        if (this.stringName != null) {
            return this.stringName;
        }
        StringBuilder sb = new StringBuilder(128);
        sb.append("TaskRecord{");
        sb.append(Integer.toHexString(System.identityHashCode(this)));
        sb.append(" #");
        sb.append(this.taskId);
        if (this.affinity != null) {
            sb.append(" A ");
            sb.append(this.affinity);
        } else if (this.intent != null) {
            sb.append(" I ");
            sb.append(this.intent.getComponent().flattenToShortString());
        } else if (this.affinityIntent != null) {
            sb.append(" aI ");
            sb.append(this.affinityIntent.getComponent().flattenToShortString());
        } else {
            sb.append(" ??");
        }
        sb.append('}');
        String sb2 = sb.toString();
        this.stringName = sb2;
        return sb2;
    }
}
