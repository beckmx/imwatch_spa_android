package com.android.server.am;

import android.content.ComponentName;
import android.content.IIntentReceiver;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ResolveInfo;
import android.os.Binder;
import android.os.Bundle;
import android.os.IBinder;
import android.os.SystemClock;
import android.util.PrintWriterPrinter;
import java.io.PrintWriter;
import java.util.List;

/* loaded from: classes.dex */
class BroadcastRecord extends Binder {
    static final int APP_RECEIVE = 1;
    static final int CALL_DONE_RECEIVE = 3;
    static final int CALL_IN_RECEIVE = 2;
    static final int IDLE = 0;
    int anrCount;
    final ProcessRecord callerApp;
    final String callerPackage;
    final int callingPid;
    final int callingUid;
    ProcessRecord curApp;
    ComponentName curComponent;
    BroadcastFilter curFilter;
    ActivityInfo curReceiver;
    long dispatchTime;
    final Intent intent;
    boolean ordered;
    IBinder receiver;
    final List receivers;
    String requiredPermission;
    boolean resultAbort;
    int resultCode;
    String resultData;
    Bundle resultExtras;
    final IIntentReceiver resultTo;
    long startTime;
    int nextReceiver = 0;
    int state = 0;

    void dump(PrintWriter pw, String prefix) {
        pw.println(prefix + this);
        pw.println(prefix + this.intent);
        pw.println(prefix + "proc=" + this.callerApp);
        pw.println(prefix + "caller=" + this.callerPackage + " callingPid=" + this.callingPid + " callingUid=" + this.callingUid);
        pw.println(prefix + "requiredPermission=" + this.requiredPermission);
        pw.println(prefix + "dispatchTime=" + this.dispatchTime + " (" + (SystemClock.uptimeMillis() - this.dispatchTime) + " since now)");
        pw.println(prefix + "startTime=" + this.startTime + " (" + (SystemClock.uptimeMillis() - this.startTime) + " since now)");
        pw.println(prefix + "anrCount=" + this.anrCount);
        pw.println(prefix + "resultTo=" + this.resultTo + " resultCode=" + this.resultCode + " resultData=" + this.resultData);
        pw.println(prefix + "resultExtras=" + this.resultExtras);
        pw.println(prefix + "resultAbort=" + this.resultAbort + " ordered=" + this.ordered);
        pw.println(prefix + "nextReceiver=" + this.nextReceiver + " receiver=" + this.receiver);
        pw.println(prefix + "curFilter=" + this.curFilter);
        pw.println(prefix + "curReceiver=" + (this.curReceiver != null ? this.curReceiver : "(null)"));
        pw.println(prefix + "curApp=" + this.curApp);
        if (this.curApp != null) {
            pw.println(prefix + "curComponent=" + (this.curComponent != null ? this.curComponent.toShortString() : "--"));
            pw.println(prefix + "curSourceDir=" + this.curReceiver.applicationInfo.sourceDir);
        }
        String stateStr = " (?)";
        switch (this.state) {
            case 0:
                stateStr = " (IDLE)";
                break;
            case 1:
                stateStr = " (APP_RECEIVE)";
                break;
            case 2:
                stateStr = " (CALL_IN_RECEIVE)";
                break;
            case 3:
                stateStr = " (CALL_DONE_RECEIVE)";
                break;
        }
        pw.println(prefix + "state=" + this.state + stateStr);
        int N = this.receivers != null ? this.receivers.size() : 0;
        String p2 = prefix + "  ";
        PrintWriterPrinter printer = new PrintWriterPrinter(pw);
        for (int i = 0; i < N; i++) {
            Object o = this.receivers.get(i);
            pw.println(prefix + "Receiver #" + i + ": " + o);
            if (o instanceof BroadcastFilter) {
                ((BroadcastFilter) o).dump(pw, p2);
            } else if (o instanceof ResolveInfo) {
                ((ResolveInfo) o).dump(printer, p2);
            }
        }
    }

    BroadcastRecord(Intent _intent, ProcessRecord _callerApp, String _callerPackage, int _callingPid, int _callingUid, String _requiredPermission, List _receivers, IIntentReceiver _resultTo, int _resultCode, String _resultData, Bundle _resultExtras, boolean _serialized) {
        this.intent = _intent;
        this.callerApp = _callerApp;
        this.callerPackage = _callerPackage;
        this.callingPid = _callingPid;
        this.callingUid = _callingUid;
        this.requiredPermission = _requiredPermission;
        this.receivers = _receivers;
        this.resultTo = _resultTo;
        this.resultCode = _resultCode;
        this.resultData = _resultData;
        this.resultExtras = _resultExtras;
        this.ordered = _serialized;
    }

    public String toString() {
        return "BroadcastRecord{" + Integer.toHexString(System.identityHashCode(this)) + " " + this.intent.getAction() + "}";
    }
}
