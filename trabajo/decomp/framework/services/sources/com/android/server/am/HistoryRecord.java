package com.android.server.am;

import android.R;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Message;
import android.os.Process;
import android.os.SystemClock;
import android.util.EventLog;
import android.util.Log;
import android.view.IApplicationToken;
import com.android.server.AttributeCache;
import com.android.server.am.ActivityManagerService;
import java.io.PrintWriter;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashSet;

/* loaded from: classes.dex */
class HistoryRecord extends IApplicationToken.Stub {
    ProcessRecord app;
    final String baseDir;
    final boolean componentSpecified;
    int configChangeFlags;
    Configuration configuration;
    HashSet<ConnectionRecord> connections;
    long cpuTimeAtResume;
    final String dataDir;
    CharSequence description;
    boolean frozenBeforeDestroy;
    final boolean fullscreen;
    Bundle icicle;
    int icon;
    final ActivityInfo info;
    final Intent intent;
    final boolean isHomeActivity;
    int labelRes;
    int launchMode;
    final int launchedFromUid;
    ArrayList newIntents;
    CharSequence nonLocalizedLabel;
    final String packageName;
    HashSet<WeakReference<PendingIntentRecord>> pendingResults;
    final String processName;
    HashSet<UriPermission> readUriPermissions;
    final ComponentName realActivity;
    final int requestCode;
    final String resDir;
    final String resolvedType;
    HistoryRecord resultTo;
    final String resultWho;
    ArrayList results;
    final ActivityManagerService service;
    final String shortComponentName;
    long startTime;
    final boolean stateNotNeeded;
    String stringName;
    TaskRecord task;
    final String taskAffinity;
    int theme;
    Bitmap thumbnail;
    HashSet<UriPermission> writeUriPermissions;
    ActivityManagerService.ActivityState state = ActivityManagerService.ActivityState.INITIALIZING;
    boolean frontOfTask = false;
    boolean launchFailed = false;
    boolean haveState = false;
    boolean stopped = false;
    boolean delayedResume = false;
    boolean finishing = false;
    boolean configDestroy = false;
    boolean keysPaused = false;
    boolean inHistory = false;
    boolean persistent = false;
    boolean visible = true;
    boolean waitingVisible = false;
    boolean nowVisible = false;
    boolean thumbnailNeeded = false;
    boolean idle = false;
    boolean hasBeenLaunched = false;

    void dump(PrintWriter pw, String prefix) {
        pw.print(prefix);
        pw.print("packageName=");
        pw.print(this.packageName);
        pw.print(" processName=");
        pw.println(this.processName);
        pw.print(prefix);
        pw.print("launchedFromUid=");
        pw.print(this.launchedFromUid);
        pw.print(" app=");
        pw.println(this.app);
        pw.print(prefix);
        pw.println(this.intent);
        pw.print(prefix);
        pw.print("frontOfTask=");
        pw.print(this.frontOfTask);
        pw.print(" task=");
        pw.println(this.task);
        pw.print(prefix);
        pw.print("taskAffinity=");
        pw.println(this.taskAffinity);
        pw.print(prefix);
        pw.print("realActivity=");
        pw.println(this.realActivity.flattenToShortString());
        pw.print(prefix);
        pw.print("base=");
        pw.print(this.baseDir);
        if (!this.resDir.equals(this.baseDir)) {
            pw.print(" res=");
        }
        pw.print(this.resDir);
        pw.print(" data=");
        pw.println(this.dataDir);
        pw.print(prefix);
        pw.print("labelRes=0x");
        pw.print(Integer.toHexString(this.labelRes));
        pw.print(" icon=0x");
        pw.print(Integer.toHexString(this.icon));
        pw.print(" theme=0x");
        pw.println(Integer.toHexString(this.theme));
        pw.print(prefix);
        pw.print("stateNotNeeded=");
        pw.print(this.stateNotNeeded);
        pw.print(" componentSpecified=");
        pw.print(this.componentSpecified);
        pw.print(" isHomeActivity=");
        pw.println(this.isHomeActivity);
        pw.print(prefix);
        pw.print("configuration=");
        pw.println(this.configuration);
        if (this.resultTo != null || this.resultWho != null) {
            pw.print(prefix);
            pw.print("resultTo=");
            pw.print(this.resultTo);
            pw.print(" resultWho=");
            pw.print(this.resultWho);
            pw.print(" resultCode=");
            pw.println(this.requestCode);
        }
        if (this.results != null) {
            pw.print(prefix);
            pw.print("results=");
            pw.println(this.results);
        }
        if (this.pendingResults != null) {
            pw.print(prefix);
            pw.print("pendingResults=");
            pw.println(this.pendingResults);
        }
        if (this.readUriPermissions != null) {
            pw.print(prefix);
            pw.print("readUriPermissions=");
            pw.println(this.readUriPermissions);
        }
        if (this.writeUriPermissions != null) {
            pw.print(prefix);
            pw.print("writeUriPermissions=");
            pw.println(this.writeUriPermissions);
        }
        pw.print(prefix);
        pw.print("launchFailed=");
        pw.print(this.launchFailed);
        pw.print(" haveState=");
        pw.print(this.haveState);
        pw.print(" icicle=");
        pw.println(this.icicle);
        pw.print(prefix);
        pw.print("state=");
        pw.print(this.state);
        pw.print(" stopped=");
        pw.print(this.stopped);
        pw.print(" delayedResume=");
        pw.print(this.delayedResume);
        pw.print(" finishing=");
        pw.println(this.finishing);
        pw.print(prefix);
        pw.print("keysPaused=");
        pw.print(this.keysPaused);
        pw.print(" inHistory=");
        pw.print(this.inHistory);
        pw.print(" persistent=");
        pw.print(this.persistent);
        pw.print(" launchMode=");
        pw.println(this.launchMode);
        pw.print(prefix);
        pw.print("fullscreen=");
        pw.print(this.fullscreen);
        pw.print(" visible=");
        pw.print(this.visible);
        pw.print(" frozenBeforeDestroy=");
        pw.print(this.frozenBeforeDestroy);
        pw.print(" thumbnailNeeded=");
        pw.print(this.thumbnailNeeded);
        pw.print(" idle=");
        pw.println(this.idle);
        if (this.waitingVisible || this.nowVisible) {
            pw.print(prefix);
            pw.print("waitingVisible=");
            pw.print(this.waitingVisible);
            pw.print(" nowVisible=");
            pw.println(this.nowVisible);
        }
        if (this.configDestroy || this.configChangeFlags != 0) {
            pw.print(prefix);
            pw.print("configDestroy=");
            pw.print(this.configDestroy);
            pw.print(" configChangeFlags=");
            pw.println(Integer.toHexString(this.configChangeFlags));
        }
        if (this.connections != null) {
            pw.print(prefix);
            pw.print("connections=");
            pw.println(this.connections);
        }
    }

    HistoryRecord(ActivityManagerService _service, ProcessRecord _caller, int _launchedFromUid, Intent _intent, String _resolvedType, ActivityInfo aInfo, Configuration _configuration, HistoryRecord _resultTo, String _resultWho, int _reqCode, boolean _componentSpecified) {
        this.service = _service;
        this.info = aInfo;
        this.launchedFromUid = _launchedFromUid;
        this.intent = _intent;
        this.shortComponentName = _intent.getComponent().flattenToShortString();
        this.resolvedType = _resolvedType;
        this.componentSpecified = _componentSpecified;
        this.configuration = _configuration;
        this.resultTo = _resultTo;
        this.resultWho = _resultWho;
        this.requestCode = _reqCode;
        if (aInfo != null) {
            if (aInfo.targetActivity == null || aInfo.launchMode == 0 || aInfo.launchMode == 1) {
                this.realActivity = _intent.getComponent();
            } else {
                this.realActivity = new ComponentName(aInfo.packageName, aInfo.targetActivity);
            }
            this.taskAffinity = aInfo.taskAffinity;
            this.stateNotNeeded = (aInfo.flags & 16) != 0;
            this.baseDir = aInfo.applicationInfo.sourceDir;
            this.resDir = aInfo.applicationInfo.publicSourceDir;
            this.dataDir = aInfo.applicationInfo.dataDir;
            this.nonLocalizedLabel = aInfo.nonLocalizedLabel;
            this.labelRes = aInfo.labelRes;
            if (this.nonLocalizedLabel == null && this.labelRes == 0) {
                ApplicationInfo app = aInfo.applicationInfo;
                this.nonLocalizedLabel = app.nonLocalizedLabel;
                this.labelRes = app.labelRes;
            }
            this.icon = aInfo.getIconResource();
            this.theme = aInfo.getThemeResource();
            if ((aInfo.flags & 1) != 0 && _caller != null && (aInfo.applicationInfo.uid == 1000 || aInfo.applicationInfo.uid == _caller.info.uid)) {
                this.processName = _caller.processName;
            } else {
                this.processName = aInfo.processName;
            }
            if (this.intent != null && (aInfo.flags & 32) != 0) {
                this.intent.addFlags(8388608);
            }
            this.packageName = aInfo.applicationInfo.packageName;
            this.launchMode = aInfo.launchMode;
            AttributeCache.Entry ent = AttributeCache.instance().get(this.packageName, this.theme != 0 ? this.theme : R.style.Theme, com.android.internal.R.styleable.Window);
            this.fullscreen = (ent == null || ent.array.getBoolean(4, false) || ent.array.getBoolean(5, false)) ? false : true;
            if (!_componentSpecified || _launchedFromUid == Process.myUid() || _launchedFromUid == 0) {
                if ("android.intent.action.MAIN".equals(_intent.getAction()) && _intent.hasCategory("android.intent.category.HOME") && _intent.getCategories().size() == 1 && _intent.getData() == null && _intent.getType() == null && (this.intent.getFlags() & 268435456) != 0 && !"android".equals(this.realActivity.getClassName())) {
                    this.isHomeActivity = true;
                    return;
                } else {
                    this.isHomeActivity = false;
                    return;
                }
            }
            this.isHomeActivity = false;
            return;
        }
        this.realActivity = null;
        this.taskAffinity = null;
        this.stateNotNeeded = false;
        this.baseDir = null;
        this.resDir = null;
        this.dataDir = null;
        this.processName = null;
        this.packageName = null;
        this.fullscreen = true;
        this.isHomeActivity = false;
    }

    void addResultLocked(HistoryRecord from, String resultWho, int requestCode, int resultCode, Intent resultData) {
        ActivityResult r = new ActivityResult(from, resultWho, requestCode, resultCode, resultData);
        if (this.results == null) {
            this.results = new ArrayList();
        }
        this.results.add(r);
    }

    /* JADX WARN: Removed duplicated region for block: B:12:0x0028  */
    /* JADX WARN: Removed duplicated region for block: B:15:0x001b A[SYNTHETIC] */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    void removeResultsLocked(com.android.server.am.HistoryRecord r5, java.lang.String r6, int r7) {
        /*
            r4 = this;
            java.util.ArrayList r2 = r4.results
            if (r2 == 0) goto L37
            java.util.ArrayList r2 = r4.results
            int r2 = r2.size()
            r3 = 1
            int r0 = r2 - r3
        Ld:
            if (r0 < 0) goto L37
            java.util.ArrayList r2 = r4.results
            java.lang.Object r1 = r2.get(r0)
            com.android.server.am.ActivityResult r1 = (com.android.server.am.ActivityResult) r1
            com.android.server.am.HistoryRecord r2 = r1.mFrom
            if (r2 == r5) goto L1e
        L1b:
            int r0 = r0 + (-1)
            goto Ld
        L1e:
            java.lang.String r2 = r1.mResultWho
            if (r2 != 0) goto L2e
            if (r6 != 0) goto L1b
        L24:
            int r2 = r1.mRequestCode
            if (r2 != r7) goto L1b
            java.util.ArrayList r2 = r4.results
            r2.remove(r0)
            goto L1b
        L2e:
            java.lang.String r2 = r1.mResultWho
            boolean r2 = r2.equals(r6)
            if (r2 != 0) goto L24
            goto L1b
        L37:
            return
        */
        throw new UnsupportedOperationException("Method not decompiled: com.android.server.am.HistoryRecord.removeResultsLocked(com.android.server.am.HistoryRecord, java.lang.String, int):void");
    }

    void addNewIntentLocked(Intent intent) {
        if (this.newIntents == null) {
            this.newIntents = new ArrayList();
        }
        this.newIntents.add(intent);
    }

    /* JADX WARN: Multi-variable type inference failed */
    void pauseKeyDispatchingLocked() {
        if (!this.keysPaused) {
            this.keysPaused = true;
            this.service.mWindowManager.pauseKeyDispatching(this);
        }
    }

    /* JADX WARN: Multi-variable type inference failed */
    void resumeKeyDispatchingLocked() {
        if (this.keysPaused) {
            this.keysPaused = false;
            this.service.mWindowManager.resumeKeyDispatching(this);
        }
    }

    public boolean mayFreezeScreenLocked(ProcessRecord app) {
        return app == null || !(app.crashing || app.notResponding);
    }

    /* JADX WARN: Multi-variable type inference failed */
    public void startFreezingScreenLocked(ProcessRecord app, int configChanges) {
        if (mayFreezeScreenLocked(app)) {
            this.service.mWindowManager.startAppFreezingScreen(this, configChanges);
        }
    }

    /* JADX WARN: Multi-variable type inference failed */
    public void stopFreezingScreenLocked(boolean force) {
        if (force || this.frozenBeforeDestroy) {
            this.frozenBeforeDestroy = false;
            this.service.mWindowManager.stopAppFreezingScreen(this, force);
        }
    }

    public void windowsVisible() {
        synchronized (this.service) {
            if (this.startTime != 0) {
                long curTime = SystemClock.uptimeMillis();
                long thisTime = curTime - this.startTime;
                long totalTime = this.service.mInitialStartTime != 0 ? curTime - this.service.mInitialStartTime : thisTime;
                EventLog.writeEvent(30009, Integer.valueOf(System.identityHashCode(this)), this.shortComponentName, Long.valueOf(thisTime), Long.valueOf(totalTime));
                StringBuilder sb = this.service.mStringBuilder;
                sb.setLength(0);
                sb.append("Displayed activity ");
                sb.append(this.shortComponentName);
                sb.append(": ");
                sb.append(thisTime);
                sb.append(" ms (total ");
                sb.append(totalTime);
                sb.append(" ms)");
                Log.i("ActivityManager", sb.toString());
                if (totalTime > 0) {
                    this.service.mUsageStatsService.noteLaunchTime(this.realActivity, (int) totalTime);
                }
                this.startTime = 0L;
                this.service.mInitialStartTime = 0L;
            }
            if (!this.nowVisible) {
                this.nowVisible = true;
                if (!this.idle) {
                    this.service.processStoppingActivitiesLocked(false);
                } else {
                    int N = this.service.mWaitingVisibleActivities.size();
                    if (N > 0) {
                        for (int i = 0; i < N; i++) {
                            HistoryRecord r = (HistoryRecord) this.service.mWaitingVisibleActivities.get(i);
                            r.waitingVisible = false;
                        }
                        this.service.mWaitingVisibleActivities.clear();
                        Message msg = Message.obtain();
                        msg.what = 11;
                        this.service.mHandler.sendMessage(msg);
                    }
                }
                this.service.scheduleAppGcsLocked();
            }
        }
    }

    public void windowsGone() {
        this.nowVisible = false;
    }

    private HistoryRecord getWaitingHistoryRecordLocked() {
        if (!this.waitingVisible) {
            return this;
        }
        HistoryRecord r = this.service.mResumedActivity;
        if (r == null) {
            r = this.service.mPausingActivity;
        }
        if (r == null) {
            return this;
        }
        return r;
    }

    public boolean keyDispatchingTimedOut() {
        synchronized (this.service) {
            HistoryRecord r = getWaitingHistoryRecordLocked();
            if (r != null && r.app != null) {
                if (r.app.debugging) {
                    return false;
                }
                if (this.service.mDidDexOpt) {
                    this.service.mDidDexOpt = false;
                    return false;
                }
                if (r.app.instrumentationClass == null) {
                    this.service.appNotRespondingLocked(r.app, r, this, "keyDispatchingTimedOut");
                } else {
                    Bundle info = new Bundle();
                    info.putString("shortMsg", "keyDispatchingTimedOut");
                    info.putString("longMsg", "Timed out while dispatching key event");
                    this.service.finishInstrumentationLocked(r.app, 0, info);
                }
            }
            return true;
        }
    }

    public long getKeyDispatchingTimeout() {
        synchronized (this.service) {
            HistoryRecord r = getWaitingHistoryRecordLocked();
            return (r == null || r.app == null || r.app.instrumentationClass == null) ? 5000L : 60000L;
        }
    }

    public boolean isInterestingToUserLocked() {
        return this.visible || this.nowVisible || this.state == ActivityManagerService.ActivityState.PAUSING || this.state == ActivityManagerService.ActivityState.RESUMED;
    }

    public String toString() {
        if (this.stringName != null) {
            return this.stringName;
        }
        StringBuilder sb = new StringBuilder(128);
        sb.append("HistoryRecord{");
        sb.append(Integer.toHexString(System.identityHashCode(this)));
        sb.append(' ');
        sb.append(this.intent.getComponent().flattenToShortString());
        sb.append('}');
        String sb2 = sb.toString();
        this.stringName = sb2;
        return sb2;
    }
}
