package com.android.server.am;

import android.R;
import android.app.ActivityManager;
import android.app.ActivityManagerNative;
import android.app.ActivityThread;
import android.app.AlertDialog;
import android.app.ApplicationErrorReport;
import android.app.Dialog;
import android.app.IActivityController;
import android.app.IActivityManager;
import android.app.IActivityWatcher;
import android.app.IApplicationThread;
import android.app.IInstrumentationWatcher;
import android.app.IServiceConnection;
import android.app.IThumbnailReceiver;
import android.app.ResultInfo;
import android.backup.IBackupManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.IIntentReceiver;
import android.content.IIntentSender;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.ConfigurationInfo;
import android.content.pm.IPackageDataObserver;
import android.content.pm.IPackageManager;
import android.content.pm.InstrumentationInfo;
import android.content.pm.PackageManager;
import android.content.pm.PathPermission;
import android.content.pm.ProviderInfo;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Environment;
import android.os.FileUtils;
import android.os.Handler;
import android.os.IBinder;
import android.os.IPermissionController;
import android.os.Looper;
import android.os.Message;
import android.os.Parcel;
import android.os.ParcelFileDescriptor;
import android.os.PowerManager;
import android.os.Process;
import android.os.RemoteCallbackList;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.SystemClock;
import android.os.SystemProperties;
import android.provider.Checkin;
import android.provider.Settings;
import android.server.data.CrashData;
import android.server.data.StackTraceElementData;
import android.server.data.ThrowableData;
import android.text.TextUtils;
import android.util.EventLog;
import android.util.Log;
import android.util.PrintWriterPrinter;
import android.util.SparseArray;
import android.view.IApplicationToken;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import com.android.internal.os.BatteryStatsImpl;
import com.android.server.AttributeCache;
import com.android.server.IntentResolver;
import com.android.server.ProcessMap;
import com.android.server.ProcessStats;
import com.android.server.Watchdog;
import com.android.server.WindowManagerService;
import com.android.server.am.PendingIntentRecord;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.PrintWriter;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/* loaded from: classes.dex */
public final class ActivityManagerService extends ActivityManagerNative implements Watchdog.Monitor {
    static final long ACTIVITY_INACTIVE_RESET_TIME = 1800000;
    static final long APP_SWITCH_DELAY_TIME = 5000;
    static final long BATTERY_STATS_TIME = 1800000;
    static final int BROADCAST_INTENT_MSG = 7;
    static final int BROADCAST_TIMEOUT = 10000;
    static final int BROADCAST_TIMEOUT_MSG = 8;
    static int CONTENT_PROVIDER_ADJ = 0;
    static final int CORE_SERVER_ADJ = -12;
    static final boolean DEBUG = false;
    static final boolean DEBUG_BACKUP = true;
    static final boolean DEBUG_BROADCAST = false;
    static final boolean DEBUG_BROADCAST_LIGHT = false;
    static final boolean DEBUG_OOM_ADJ = false;
    static final boolean DEBUG_PAUSE = false;
    static final boolean DEBUG_PROCESSES = false;
    static final boolean DEBUG_RESULTS = false;
    static final boolean DEBUG_SERVICE = false;
    static final boolean DEBUG_SWITCH = false;
    static final boolean DEBUG_TASKS = false;
    static final boolean DEBUG_TRANSITION = false;
    static final boolean DEBUG_USER_LEAVING = false;
    static final boolean DEBUG_VISBILITY = false;
    static final int DESTROY_TIMEOUT = 10000;
    static final int DESTROY_TIMEOUT_MSG = 17;
    static final int DO_PENDING_ACTIVITY_LAUNCHES_MSG = 21;
    static int EMPTY_APP_ADJ = 0;
    static final boolean ENFORCE_PROCESS_LIMIT = false;
    private static final int FINISH_AFTER_PAUSE = 1;
    private static final int FINISH_AFTER_VISIBLE = 2;
    private static final int FINISH_IMMEDIATELY = 0;
    static final int GC_BACKGROUND_PROCESSES_MSG = 5;
    static final int GC_MIN_INTERVAL = 60000;
    static final int GC_TIMEOUT = 5000;
    static int HIDDEN_APP_MIN_ADJ = 0;
    static final int IDLE_NOW_MSG = 11;
    static final int IDLE_TIMEOUT = 10000;
    static final int IDLE_TIMEOUT_MSG = 10;
    static final int IM_FEELING_LUCKY_MSG = 15;
    static final int INSTRUMENTATION_KEY_DISPATCHING_TIMEOUT = 60000;
    static final int KEY_DISPATCHING_TIMEOUT = 5000;
    static final int KILL_APPLICATION_MSG = 22;
    static final int LAUNCH_TIMEOUT = 10000;
    static final int LAUNCH_TIMEOUT_MSG = 16;
    static final int LOG_ACTIVITY_LAUNCH_TIME = 30009;
    static final int LOG_AM_BROADCAST_DISCARD_APP = 30025;
    static final int LOG_AM_BROADCAST_DISCARD_FILTER = 30024;
    static final int LOG_AM_CREATE_ACTIVITY = 30005;
    static final int LOG_AM_CREATE_SERVICE = 30030;
    static final int LOG_AM_CREATE_TASK = 30004;
    static final int LOG_AM_DESTROY_ACTIVITY = 30018;
    static final int LOG_AM_DESTROY_SERVICE = 30031;
    static final int LOG_AM_DROP_PROCESS = 30033;
    static final int LOG_AM_FAILED_TO_PAUSE_ACTIVITY = 30012;
    static final int LOG_AM_FINISH_ACTIVITY = 30001;
    static final int LOG_AM_KILL_FOR_MEMORY = 30023;
    static final int LOG_AM_LOW_MEMORY = 30017;
    static final int LOG_AM_NEW_INTENT = 30003;
    static final int LOG_AM_PAUSE_ACTIVITY = 30013;
    static final int LOG_AM_PROCESS_BAD = 30015;
    static final int LOG_AM_PROCESS_BOUND = 30010;
    static final int LOG_AM_PROCESS_CRASHED_TOO_MUCH = 30032;
    static final int LOG_AM_PROCESS_DIED = 30011;
    static final int LOG_AM_PROCESS_GOOD = 30016;
    static final int LOG_AM_PROCESS_START = 30014;
    static final int LOG_AM_PROVIDER_LOST_PROCESS = 30036;
    static final int LOG_AM_RELAUNCH_ACTIVITY = 30020;
    static final int LOG_AM_RELAUNCH_RESUME_ACTIVITY = 30019;
    static final int LOG_AM_RESTART_ACTIVITY = 30006;
    static final int LOG_AM_RESUME_ACTIVITY = 30007;
    static final int LOG_AM_SCHEDULE_SERVICE_RESTART = 30035;
    static final int LOG_AM_SERVICE_CRASHED_TOO_MUCH = 30034;
    static final int LOG_ANR = 30008;
    static final int LOG_BOOT_PROGRESS_AMS_READY = 3040;
    static final int LOG_BOOT_PROGRESS_ENABLE_SCREEN = 3050;
    static final int LOG_CONFIGURATION_CHANGED = 2719;
    static final int LOG_CPU = 2721;
    static final int LOG_TASK_TO_FRONT = 30002;
    static final int MAX_ACTIVITIES = 20;
    static final int MAX_PROCESSES = 2;
    static final int MAX_RECENT_TASKS = 20;
    static final int MAX_SERVICE_INACTIVITY = 1800000;
    static final int MIN_CRASH_INTERVAL = 60000;
    static final long MONITOR_CPU_MAX_TIME = 268435455;
    static final long MONITOR_CPU_MIN_TIME = 5000;
    static final boolean MONITOR_CPU_USAGE = true;
    static final boolean MONITOR_THREAD_CPU_USAGE = false;
    static final int PAGE_SIZE = 4096;
    static final int PAUSE_TIMEOUT = 500;
    static final int PAUSE_TIMEOUT_MSG = 9;
    static final int PROC_START_TIMEOUT = 10000;
    static final int PROC_START_TIMEOUT_MSG = 20;
    static final int RESUME_TOP_ACTIVITY_MSG = 19;
    static final int SERVICE_ERROR_MSG = 18;
    static final int SERVICE_MIN_RESTART_TIME_BETWEEN = 10000;
    static final int SERVICE_RESET_RUN_DURATION = 60000;
    static final int SERVICE_RESTART_DURATION = 5000;
    static final int SERVICE_RESTART_DURATION_FACTOR = 4;
    static final int SERVICE_TIMEOUT = 20000;
    static final int SERVICE_TIMEOUT_MSG = 12;
    static final boolean SHOW_ACTIVITY_START_TIME = true;
    static final boolean SHOW_APP_STARTING_ICON = true;
    static final int SHOW_ERROR_MSG = 1;
    static final int SHOW_FACTORY_ERROR_MSG = 3;
    static final int SHOW_NOT_RESPONDING_MSG = 2;
    static final int SHOW_UID_ERROR_MSG = 14;
    static final int STOCK_PM_FLAGS = 1024;
    static final int SYSTEM_ADJ = -16;
    private static final String SYSTEM_SECURE = "ro.secure";
    static final String TAG = "ActivityManager";
    static final int UPDATE_CONFIGURATION_MSG = 4;
    static final int UPDATE_TIME_ZONE = 13;
    static final boolean VALIDATE_TOKENS = false;
    static final int WAIT_FOR_DEBUGGER_MSG = 6;
    static final boolean localLOGV = false;
    static ActivityManagerService mSelf;
    static ActivityThread mSystemThread;
    final int BACKUP_APP_ADJ;
    final int BACKUP_APP_MEM;
    final int EMPTY_APP_MEM;
    final int FOREGROUND_APP_ADJ;
    final int FOREGROUND_APP_MEM;
    final int GL_ES_VERSION;
    final int HIDDEN_APP_MAX_ADJ;
    final int HIDDEN_APP_MEM;
    final int HOME_APP_ADJ;
    final int HOME_APP_MEM;
    final int MY_PID;
    final int SECONDARY_SERVER_ADJ;
    final int SECONDARY_SERVER_MEM;
    final int VISIBLE_APP_ADJ;
    final int VISIBLE_APP_MEM;
    int mAdjSeq;
    boolean mAlwaysFinishActivities;
    HashMap<String, IBinder> mAppBindArgs;
    long mAppSwitchesAllowedTime;
    String mBackupAppName;
    BackupRecord mBackupTarget;
    final ProcessMap<Long> mBadProcesses;
    final BatteryStatsService mBatteryStatsService;
    boolean mBooted;
    boolean mBooting;
    boolean mBroadcastsScheduled;
    final ArrayList mCancelledThumbnails;
    boolean mCheckedForSetup;
    Configuration mConfiguration;
    Context mContext;
    IActivityController mController;
    int mCurTask;
    String mDebugApp;
    boolean mDebugTransient;
    boolean mDidAppSwitch;
    boolean mDidDexOpt;
    int mFactoryTest;
    final ArrayList mFinishingActivities;
    HistoryRecord mFocusedActivity;
    final SparseArray<ForegroundToken> mForegroundProcesses;
    PowerManager.WakeLock mGoingToSleep;
    private final SparseArray<HashMap<Uri, UriPermission>> mGrantedUriPermissions;
    final Handler mHandler;
    final ArrayList mHistory;
    private ProcessRecord mHomeProcess;
    long mInitialStartTime;
    final HashMap<PendingIntentRecord.Key, WeakReference<PendingIntentRecord>> mIntentSenderRecords;
    private final ArrayList mLRUActivities;
    final ArrayList<ProcessRecord> mLRUProcesses;
    long mLastCpuTime;
    HistoryRecord mLastPausedActivity;
    long mLastWriteTime;
    PowerManager.WakeLock mLaunchingActivity;
    final ArrayList mLaunchingProviders;
    final ArrayList<BroadcastRecord> mOrderedBroadcasts;
    String mOrigDebugApp;
    boolean mOrigWaitForDebugger;
    final ArrayList<BroadcastRecord> mParallelBroadcasts;
    HistoryRecord mPausingActivity;
    final ArrayList<PendingActivityLaunch> mPendingActivityLaunches;
    BroadcastRecord mPendingBroadcast;
    final HashSet mPendingResultRecords;
    final ArrayList<ServiceRecord> mPendingServices;
    final ArrayList mPendingThumbnails;
    final ArrayList<ProcessRecord> mPersistentStartingProcesses;
    final SparseArray<ProcessRecord> mPidsSelfLocked;
    int[] mProcDeaths;
    final ProcessMap<Long> mProcessCrashTimes;
    int mProcessLimit;
    final ProcessMap<ProcessRecord> mProcessNames;
    final ProcessStats mProcessStats;
    final Thread mProcessStatsThread;
    final ArrayList<ProcessRecord> mProcessesOnHold;
    final ArrayList<ProcessRecord> mProcessesToGc;
    final HashMap mProvidersByClass;
    final HashMap mProvidersByName;
    final IntentResolver<BroadcastFilter, BroadcastFilter> mReceiverResolver;
    final ArrayList<TaskRecord> mRecentTasks;
    final HashMap mRegisteredReceivers;
    final ArrayList<ProcessRecord> mRemovedProcesses;
    Runnable mRequestPssCallback;
    final ArrayList<ProcessRecord> mRequestPssList;
    final ArrayList<ServiceRecord> mRestartingServices;
    HistoryRecord mResumedActivity;
    final HashMap<IBinder, ConnectionRecord> mServiceConnections;
    final HashMap<ComponentName, ServiceRecord> mServices;
    final HashMap<Intent.FilterComparison, ServiceRecord> mServicesByIntent;
    boolean mShuttingDown;
    boolean mSimpleProcessManagement;
    boolean mSleeping;
    boolean mStartRunning;
    final ArrayList<ProcessRecord> mStartingProcesses;
    final HashMap<String, ArrayList<Intent>> mStickyBroadcasts;
    final ArrayList<HistoryRecord> mStoppingActivities;
    final ArrayList<ServiceRecord> mStoppingServices;
    final StringBuilder mStringBuilder;
    boolean mSystemReady;
    String mTopAction;
    ComponentName mTopComponent;
    String mTopData;
    AlertDialog mUidAlert;
    final UsageStatsService mUsageStatsService;
    boolean mUserLeaving;
    boolean mWaitForDebugger;
    final ArrayList mWaitingVisibleActivities;
    final RemoteCallbackList<IActivityWatcher> mWatchers;
    WindowManagerService mWindowManager;
    static final String[] EMPTY_STRING_ARRAY = new String[0];
    private static ThreadLocal<Identity> sCallerIdentity = new ThreadLocal<>();

    enum ActivityState {
        INITIALIZING,
        RESUMED,
        PAUSING,
        PAUSED,
        STOPPING,
        STOPPED,
        FINISHING,
        DESTROYING,
        DESTROYED
    }

    class PendingActivityLaunch {
        int grantedMode;
        Uri[] grantedUriPermissions;
        boolean onlyIfNeeded;
        HistoryRecord r;
        HistoryRecord sourceRecord;

        PendingActivityLaunch() {
        }
    }

    abstract class ForegroundToken implements IBinder.DeathRecipient {
        int pid;
        IBinder token;

        ForegroundToken() {
        }
    }

    private class Identity {
        public int pid;
        public int uid;

        Identity(int _pid, int _uid) {
            this.pid = _pid;
            this.uid = _uid;
        }
    }

    private final class AppDeathRecipient implements IBinder.DeathRecipient {
        final ProcessRecord mApp;
        final IApplicationThread mAppThread;
        final int mPid;

        AppDeathRecipient(ProcessRecord app, int pid, IApplicationThread thread) {
            this.mApp = app;
            this.mPid = pid;
            this.mAppThread = thread;
        }

        @Override // android.os.IBinder.DeathRecipient
        public void binderDied() {
            ActivityManagerService.this.removeRequestedPss(this.mApp);
            synchronized (ActivityManagerService.this) {
                ActivityManagerService.this.appDiedLocked(this.mApp, this.mPid, this.mAppThread);
            }
        }
    }

    boolean nessunoMiPuoGiudicareNemmenoTu(HistoryRecord historyRecord, ProcessRecord processRecord) {
        if (historyRecord != null) {
            Log.d(TAG, "ANR from " + historyRecord.toString());
        } else if (processRecord != null) {
            Log.d(TAG, "ANR from " + processRecord.processName);
        }
        String[] safePackages = SafePackages.ANR_IMMUNE_PACKAGES;
        String packageToMatch = "";
        if (historyRecord != null) {
            if (historyRecord.realActivity != null) {
                packageToMatch = historyRecord.realActivity.getPackageName();
            } else {
                packageToMatch = historyRecord.packageName;
            }
        } else if (processRecord != null) {
            packageToMatch = processRecord.processName;
        }
        if (packageToMatch != null) {
            for (String str : safePackages) {
                if (packageToMatch.startsWith(str)) {
                    return true;
                }
            }
        }
        return false;
    }

    /* JADX WARN: Type inference failed for: r3v0, types: [android.os.IBinder, com.android.server.am.ActivityManagerService] */
    public static void setSystemProcess() {
        try {
            ?? r3 = mSelf;
            ServiceManager.addService("activity", (IBinder) r3);
            ServiceManager.addService("meminfo", new MemBinder(r3));
            ServiceManager.addService("cpuinfo", new CpuBinder(r3));
            ServiceManager.addService("activity.broadcasts", new BroadcastsBinder(r3));
            ServiceManager.addService("activity.services", new ServicesBinder(r3));
            ServiceManager.addService("activity.senders", new SendersBinder(r3));
            ServiceManager.addService("activity.providers", new ProvidersBinder(r3));
            ServiceManager.addService("permission", new PermissionController(r3));
            ApplicationInfo info = mSelf.mContext.getPackageManager().getApplicationInfo("android", STOCK_PM_FLAGS);
            synchronized (mSelf) {
                ProcessRecord app = mSelf.newProcessRecordLocked(mSystemThread.getApplicationThread(), info, info.processName);
                app.persistent = true;
                app.pid = Process.myPid();
                app.maxAdj = SYSTEM_ADJ;
                mSelf.mProcessNames.put(app.processName, app.info.uid, app);
                synchronized (mSelf.mPidsSelfLocked) {
                    mSelf.mPidsSelfLocked.put(app.pid, app);
                }
                mSelf.updateLRUListLocked(app, true);
            }
        } catch (PackageManager.NameNotFoundException e) {
            throw new RuntimeException("Unable to find android system package", e);
        }
    }

    public void setWindowManager(WindowManagerService wm) {
        this.mWindowManager = wm;
    }

    public static final Context main(int factoryTest) {
        AThread thr = new AThread();
        thr.start();
        synchronized (thr) {
            while (thr.mService == null) {
                try {
                    thr.wait();
                } catch (InterruptedException e) {
                }
            }
        }
        ActivityManagerService m = thr.mService;
        mSelf = m;
        ActivityThread at = ActivityThread.systemMain();
        mSystemThread = at;
        Context context = at.getSystemContext();
        m.mContext = context;
        m.mFactoryTest = factoryTest;
        PowerManager pm = (PowerManager) context.getSystemService("power");
        m.mGoingToSleep = pm.newWakeLock(1, "ActivityManager-Sleep");
        m.mLaunchingActivity = pm.newWakeLock(1, "ActivityManager-Launch");
        m.mLaunchingActivity.setReferenceCounted(false);
        m.mBatteryStatsService.publish(context);
        m.mUsageStatsService.publish(context);
        synchronized (thr) {
            thr.mReady = true;
            thr.notifyAll();
        }
        m.startRunning(null, null, null, null);
        return context;
    }

    public static ActivityManagerService self() {
        return mSelf;
    }

    static class AThread extends Thread {
        boolean mReady;
        ActivityManagerService mService;

        public AThread() {
            super(ActivityManagerService.TAG);
            this.mReady = false;
        }

        @Override // java.lang.Thread, java.lang.Runnable
        public void run() {
            Looper.prepare();
            Process.setThreadPriority(-2);
            ActivityManagerService m = new ActivityManagerService();
            synchronized (this) {
                this.mService = m;
                notifyAll();
            }
            synchronized (this) {
                while (!this.mReady) {
                    try {
                        wait();
                    } catch (InterruptedException e) {
                    }
                }
            }
            Looper.loop();
        }
    }

    static class BroadcastsBinder extends Binder {
        ActivityManagerService mActivityManagerService;

        BroadcastsBinder(ActivityManagerService activityManagerService) {
            this.mActivityManagerService = activityManagerService;
        }

        @Override // android.os.Binder
        protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
            this.mActivityManagerService.dumpBroadcasts(pw);
        }
    }

    static class ServicesBinder extends Binder {
        ActivityManagerService mActivityManagerService;

        ServicesBinder(ActivityManagerService activityManagerService) {
            this.mActivityManagerService = activityManagerService;
        }

        @Override // android.os.Binder
        protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
            this.mActivityManagerService.dumpServices(pw);
        }
    }

    static class SendersBinder extends Binder {
        ActivityManagerService mActivityManagerService;

        SendersBinder(ActivityManagerService activityManagerService) {
            this.mActivityManagerService = activityManagerService;
        }

        @Override // android.os.Binder
        protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
            this.mActivityManagerService.dumpSenders(pw);
        }
    }

    static class ProvidersBinder extends Binder {
        ActivityManagerService mActivityManagerService;

        ProvidersBinder(ActivityManagerService activityManagerService) {
            this.mActivityManagerService = activityManagerService;
        }

        @Override // android.os.Binder
        protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
            this.mActivityManagerService.dumpProviders(pw);
        }
    }

    static class MemBinder extends Binder {
        ActivityManagerService mActivityManagerService;

        MemBinder(ActivityManagerService activityManagerService) {
            this.mActivityManagerService = activityManagerService;
        }

        @Override // android.os.Binder
        protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
            ArrayList<ProcessRecord> procs;
            ActivityManagerService service = this.mActivityManagerService;
            synchronized (this.mActivityManagerService) {
                if (args != null) {
                    if (args.length > 0 && args[0].charAt(0) != '-') {
                        procs = new ArrayList<>();
                        int pid = -1;
                        try {
                            pid = Integer.parseInt(args[0]);
                        } catch (NumberFormatException e) {
                        }
                        for (int i = 0; i < service.mLRUProcesses.size(); i++) {
                            ProcessRecord proc = service.mLRUProcesses.get(i);
                            if (proc.pid == pid) {
                                procs.add(proc);
                            } else if (proc.processName.equals(args[0])) {
                                procs.add(proc);
                            }
                        }
                        if (procs.size() <= 0) {
                            pw.println("No process found for: " + args[0]);
                            return;
                        }
                        ActivityManagerService.dumpApplicationMemoryUsage(fd, pw, procs, "  ", args);
                    }
                }
                procs = service.mLRUProcesses;
                ActivityManagerService.dumpApplicationMemoryUsage(fd, pw, procs, "  ", args);
            }
        }
    }

    static class CpuBinder extends Binder {
        ActivityManagerService mActivityManagerService;

        CpuBinder(ActivityManagerService activityManagerService) {
            this.mActivityManagerService = activityManagerService;
        }

        @Override // android.os.Binder
        protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
            synchronized (this.mActivityManagerService.mProcessStatsThread) {
                pw.print(this.mActivityManagerService.mProcessStats.printCurrentState());
            }
        }
    }

    private ActivityManagerService() {
        this.mHistory = new ArrayList();
        this.mPendingActivityLaunches = new ArrayList<>();
        this.mParallelBroadcasts = new ArrayList<>();
        this.mOrderedBroadcasts = new ArrayList<>();
        this.mBroadcastsScheduled = false;
        this.mUserLeaving = false;
        this.mPausingActivity = null;
        this.mResumedActivity = null;
        this.mFocusedActivity = null;
        this.mLastPausedActivity = null;
        this.mWaitingVisibleActivities = new ArrayList();
        this.mStoppingActivities = new ArrayList<>();
        this.mRecentTasks = new ArrayList<>();
        this.mFinishingActivities = new ArrayList();
        this.mProcessNames = new ProcessMap<>();
        this.mProcessCrashTimes = new ProcessMap<>();
        this.mBadProcesses = new ProcessMap<>();
        this.mPidsSelfLocked = new SparseArray<>();
        this.mForegroundProcesses = new SparseArray<>();
        this.mProcessesOnHold = new ArrayList<>();
        this.mStartingProcesses = new ArrayList<>();
        this.mPersistentStartingProcesses = new ArrayList<>();
        this.mRemovedProcesses = new ArrayList<>();
        this.mLRUProcesses = new ArrayList<>();
        this.mProcessesToGc = new ArrayList<>();
        this.mLRUActivities = new ArrayList();
        this.mPendingResultRecords = new HashSet();
        this.mIntentSenderRecords = new HashMap<>();
        this.mPendingBroadcast = null;
        this.mRegisteredReceivers = new HashMap();
        this.mReceiverResolver = new IntentResolver<BroadcastFilter, BroadcastFilter>() { // from class: com.android.server.am.ActivityManagerService.1
            /* JADX INFO: Access modifiers changed from: protected */
            @Override // com.android.server.IntentResolver
            public boolean allowFilterResult(BroadcastFilter filter, List<BroadcastFilter> dest) {
                IBinder target = filter.receiverList.receiver.asBinder();
                for (int i = dest.size() - 1; i >= 0; i--) {
                    if (dest.get(i).receiverList.receiver.asBinder() == target) {
                        return false;
                    }
                }
                return true;
            }
        };
        this.mStickyBroadcasts = new HashMap<>();
        this.mServices = new HashMap<>();
        this.mServicesByIntent = new HashMap<>();
        this.mServiceConnections = new HashMap<>();
        this.mPendingServices = new ArrayList<>();
        this.mRestartingServices = new ArrayList<>();
        this.mStoppingServices = new ArrayList<>();
        this.mBackupAppName = null;
        this.mBackupTarget = null;
        this.mPendingThumbnails = new ArrayList();
        this.mCancelledThumbnails = new ArrayList();
        this.mProvidersByName = new HashMap();
        this.mProvidersByClass = new HashMap();
        this.mLaunchingProviders = new ArrayList();
        this.mGrantedUriPermissions = new SparseArray<>();
        this.mConfiguration = new Configuration();
        this.mStringBuilder = new StringBuilder(256);
        this.mStartRunning = false;
        this.mSystemReady = false;
        this.mBooting = false;
        this.mSleeping = false;
        this.mShuttingDown = false;
        this.mCurTask = 1;
        this.mAdjSeq = 0;
        this.mSimpleProcessManagement = false;
        this.mProcDeaths = new int[20];
        this.mDebugApp = null;
        this.mWaitForDebugger = false;
        this.mDebugTransient = false;
        this.mOrigDebugApp = null;
        this.mOrigWaitForDebugger = false;
        this.mAlwaysFinishActivities = false;
        this.mController = null;
        this.mWatchers = new RemoteCallbackList<>();
        this.mRequestPssList = new ArrayList<>();
        this.mProcessStats = new ProcessStats(false);
        this.mLastCpuTime = 0L;
        this.mLastWriteTime = 0L;
        this.mInitialStartTime = 0L;
        this.mBooted = false;
        this.mProcessLimit = 0;
        this.mHandler = new Handler() { // from class: com.android.server.am.ActivityManagerService.2
            @Override // android.os.Handler
            public void handleMessage(Message msg) {
                switch (msg.what) {
                    case 1:
                        HashMap data = (HashMap) msg.obj;
                        byte[] crashData = (byte[]) data.get("crashData");
                        if (crashData != null) {
                            ContentResolver resolver = ActivityManagerService.this.mContext.getContentResolver();
                            Checkin.reportCrash(resolver, crashData);
                        }
                        synchronized (ActivityManagerService.this) {
                            ProcessRecord proc = (ProcessRecord) data.get("app");
                            if (proc != null && proc.crashDialog != null) {
                                Log.e(ActivityManagerService.TAG, "App already has crash dialog: " + proc);
                                return;
                            }
                            AppErrorResult res = (AppErrorResult) data.get("result");
                            if (!ActivityManagerService.this.mSleeping && !ActivityManagerService.this.mShuttingDown) {
                                Dialog d = new AppErrorDialog(ActivityManagerService.this.mContext, res, proc, ((Integer) data.get("flags")).intValue(), (String) data.get("shortMsg"), (String) data.get("longMsg"));
                                d.show();
                                proc.crashDialog = d;
                            } else {
                                res.set(0);
                            }
                            return;
                        }
                    case 2:
                        synchronized (ActivityManagerService.this) {
                            HashMap data2 = (HashMap) msg.obj;
                            ProcessRecord proc2 = (ProcessRecord) data2.get("app");
                            try {
                                if (ActivityManagerService.this.nessunoMiPuoGiudicareNemmenoTu((HistoryRecord) data2.get("activity"), proc2)) {
                                    if (((HistoryRecord) data2.get("activity")) != null) {
                                        Log.e(ActivityManagerService.TAG, "The activity " + ((HistoryRecord) data2.get("activity")).toString() + " is not responding, but the ANR dialog is hidden..");
                                    } else if (proc2 != null) {
                                        Log.e(ActivityManagerService.TAG, "The activity " + proc2.processName + " is not responding, but the ANR dialog is hidden..");
                                    }
                                    proc2.notResponding = false;
                                    proc2.notRespondingReport = null;
                                    return;
                                }
                            } catch (Exception e) {
                                Log.e(ActivityManagerService.TAG, "Exception during ANR check", e);
                            }
                            if (proc2 == null || proc2.anrDialog == null) {
                                ActivityManagerService.this.broadcastIntentLocked(null, null, new Intent("android.intent.action.ANR"), null, null, 0, null, null, null, false, false, ActivityManagerService.this.MY_PID, 1000);
                                Dialog d2 = new AppNotRespondingDialog(ActivityManagerService.this, ActivityManagerService.this.mContext, proc2, (HistoryRecord) data2.get("activity"));
                                d2.show();
                                proc2.anrDialog = d2;
                                ActivityManagerService.this.ensureScreenEnabled();
                                return;
                            }
                            Log.e(ActivityManagerService.TAG, "App already has anr dialog: " + proc2);
                            return;
                        }
                    case 3:
                        new FactoryErrorDialog(ActivityManagerService.this.mContext, msg.getData().getCharSequence("msg")).show();
                        ActivityManagerService.this.enableScreenAfterBoot();
                        return;
                    case WindowManagerService.H.ANIMATE /* 4 */:
                        ContentResolver resolver2 = ActivityManagerService.this.mContext.getContentResolver();
                        Settings.System.putConfiguration(resolver2, (Configuration) msg.obj);
                        return;
                    case 5:
                        synchronized (ActivityManagerService.this) {
                            ActivityManagerService.this.performAppGcsIfAppropriateLocked();
                        }
                        return;
                    case 6:
                        synchronized (ActivityManagerService.this) {
                            ProcessRecord app = (ProcessRecord) msg.obj;
                            if (msg.arg1 != 0) {
                                if (!app.waitedForDebugger) {
                                    Dialog d3 = new AppWaitingForDebuggerDialog(ActivityManagerService.this, ActivityManagerService.this.mContext, app);
                                    app.waitDialog = d3;
                                    app.waitedForDebugger = true;
                                    d3.show();
                                }
                            } else if (app.waitDialog != null) {
                                app.waitDialog.dismiss();
                                app.waitDialog = null;
                            }
                        }
                        return;
                    case 7:
                        ActivityManagerService.this.processNextBroadcast(true);
                        return;
                    case 8:
                        if (!ActivityManagerService.this.mDidDexOpt) {
                            ActivityManagerService.this.broadcastTimeout();
                            return;
                        } else {
                            ActivityManagerService.this.mDidDexOpt = false;
                            ActivityManagerService.this.mHandler.sendMessageDelayed(ActivityManagerService.this.mHandler.obtainMessage(8), 10000L);
                            return;
                        }
                    case ActivityManagerService.PAUSE_TIMEOUT_MSG /* 9 */:
                        IBinder token = (IBinder) msg.obj;
                        Log.w(ActivityManagerService.TAG, "Activity pause timeout for " + token);
                        ActivityManagerService.this.activityPaused(token, null, true);
                        return;
                    case ActivityManagerService.IDLE_TIMEOUT_MSG /* 10 */:
                        if (ActivityManagerService.this.mDidDexOpt) {
                            ActivityManagerService.this.mDidDexOpt = false;
                            Message nmsg = ActivityManagerService.this.mHandler.obtainMessage(ActivityManagerService.IDLE_TIMEOUT_MSG);
                            nmsg.obj = msg.obj;
                            ActivityManagerService.this.mHandler.sendMessageDelayed(nmsg, 10000L);
                            return;
                        }
                        IBinder token2 = (IBinder) msg.obj;
                        Log.w(ActivityManagerService.TAG, "Activity idle timeout for " + token2);
                        ActivityManagerService.this.activityIdleInternal(token2, true);
                        return;
                    case 11:
                        ActivityManagerService.this.activityIdle((IBinder) msg.obj);
                        return;
                    case 12:
                        if (ActivityManagerService.this.mDidDexOpt) {
                            ActivityManagerService.this.mDidDexOpt = false;
                            Message nmsg2 = ActivityManagerService.this.mHandler.obtainMessage(12);
                            nmsg2.obj = msg.obj;
                            ActivityManagerService.this.mHandler.sendMessageDelayed(nmsg2, 20000L);
                            return;
                        }
                        ActivityManagerService.this.serviceTimeout((ProcessRecord) msg.obj);
                        return;
                    case 13:
                        synchronized (ActivityManagerService.this) {
                            for (int i = ActivityManagerService.this.mLRUProcesses.size() - 1; i >= 0; i--) {
                                ProcessRecord r = ActivityManagerService.this.mLRUProcesses.get(i);
                                if (r.thread != null) {
                                    try {
                                        r.thread.updateTimeZone();
                                    } catch (RemoteException e2) {
                                        Log.w(ActivityManagerService.TAG, "Failed to update time zone for: " + r.info.processName);
                                    }
                                }
                            }
                        }
                        return;
                    case 14:
                        AlertDialog d4 = new BaseErrorDialog(ActivityManagerService.this.mContext);
                        d4.getWindow().setType(2010);
                        d4.setCancelable(false);
                        d4.setTitle("System UIDs Inconsistent");
                        d4.setMessage("UIDs on the system are inconsistent, you need to wipe your data partition or your device will be unstable.");
                        d4.setButton("I'm Feeling Lucky", ActivityManagerService.this.mHandler.obtainMessage(15));
                        ActivityManagerService.this.mUidAlert = d4;
                        d4.show();
                        return;
                    case 15:
                        if (ActivityManagerService.this.mUidAlert != null) {
                            ActivityManagerService.this.mUidAlert.dismiss();
                            ActivityManagerService.this.mUidAlert = null;
                            return;
                        }
                        return;
                    case 16:
                        if (ActivityManagerService.this.mDidDexOpt) {
                            ActivityManagerService.this.mDidDexOpt = false;
                            ActivityManagerService.this.mHandler.sendMessageDelayed(ActivityManagerService.this.mHandler.obtainMessage(16), 10000L);
                            return;
                        } else {
                            synchronized (ActivityManagerService.this) {
                                if (ActivityManagerService.this.mLaunchingActivity.isHeld()) {
                                    Log.w(ActivityManagerService.TAG, "Launch timeout has expired, giving up wake lock!");
                                    ActivityManagerService.this.mLaunchingActivity.release();
                                }
                            }
                            return;
                        }
                    case 17:
                        IBinder token3 = (IBinder) msg.obj;
                        Log.w(ActivityManagerService.TAG, "Activity destroy timeout for " + token3);
                        ActivityManagerService.this.activityDestroyed(token3);
                        return;
                    case 18:
                        ServiceRecord srv = (ServiceRecord) msg.obj;
                        Checkin.logEvent(ActivityManagerService.this.mContext.getContentResolver(), Checkin.Events.Tag.SYSTEM_SERVICE_LOOPING, srv.name.toShortString());
                        return;
                    case ActivityManagerService.RESUME_TOP_ACTIVITY_MSG /* 19 */:
                        synchronized (ActivityManagerService.this) {
                            ActivityManagerService.this.resumeTopActivityLocked(null);
                        }
                        return;
                    case 20:
                        if (ActivityManagerService.this.mDidDexOpt) {
                            ActivityManagerService.this.mDidDexOpt = false;
                            Message nmsg3 = ActivityManagerService.this.mHandler.obtainMessage(20);
                            nmsg3.obj = msg.obj;
                            ActivityManagerService.this.mHandler.sendMessageDelayed(nmsg3, 10000L);
                            return;
                        }
                        ProcessRecord app2 = (ProcessRecord) msg.obj;
                        synchronized (ActivityManagerService.this) {
                            ActivityManagerService.this.processStartTimedOutLocked(app2);
                        }
                        return;
                    case ActivityManagerService.DO_PENDING_ACTIVITY_LAUNCHES_MSG /* 21 */:
                        synchronized (ActivityManagerService.this) {
                            ActivityManagerService.this.doPendingActivityLaunchesLocked(true);
                        }
                        return;
                    case ActivityManagerService.KILL_APPLICATION_MSG /* 22 */:
                        synchronized (ActivityManagerService.this) {
                            int uid = msg.arg1;
                            boolean restart = msg.arg2 == 1;
                            String pkg = (String) msg.obj;
                            ActivityManagerService.this.uninstallPackageLocked(pkg, uid, restart);
                        }
                        return;
                    default:
                        return;
                }
            }
        };
        String v = System.getenv("ANDROID_SIMPLE_PROCESS_MANAGEMENT");
        if (v != null && Integer.getInteger(v).intValue() != 0) {
            this.mSimpleProcessManagement = true;
        }
        if (System.getenv("ANDROID_DEBUG_APP") != null) {
            this.mSimpleProcessManagement = true;
        }
        this.MY_PID = Process.myPid();
        File dataDir = Environment.getDataDirectory();
        File systemDir = new File(dataDir, "system");
        systemDir.mkdirs();
        this.mBatteryStatsService = new BatteryStatsService(new File(systemDir, "batterystats.bin").toString());
        this.mBatteryStatsService.getActiveStatistics().readLocked();
        this.mBatteryStatsService.getActiveStatistics().writeLocked();
        this.mUsageStatsService = new UsageStatsService(new File(systemDir, UsageStatsService.SERVICE_NAME).toString());
        this.GL_ES_VERSION = SystemProperties.getInt("ro.opengles.version", 0);
        this.mConfiguration.makeDefault();
        this.mProcessStats.init();
        Watchdog.getInstance().addMonitor(this);
        this.FOREGROUND_APP_ADJ = Integer.valueOf(SystemProperties.get("ro.FOREGROUND_APP_ADJ")).intValue();
        this.VISIBLE_APP_ADJ = Integer.valueOf(SystemProperties.get("ro.VISIBLE_APP_ADJ")).intValue();
        this.SECONDARY_SERVER_ADJ = Integer.valueOf(SystemProperties.get("ro.SECONDARY_SERVER_ADJ")).intValue();
        this.BACKUP_APP_ADJ = Integer.valueOf(SystemProperties.get("ro.BACKUP_APP_ADJ")).intValue();
        this.HOME_APP_ADJ = Integer.valueOf(SystemProperties.get("ro.HOME_APP_ADJ")).intValue();
        HIDDEN_APP_MIN_ADJ = Integer.valueOf(SystemProperties.get("ro.HIDDEN_APP_MIN_ADJ")).intValue();
        CONTENT_PROVIDER_ADJ = Integer.valueOf(SystemProperties.get("ro.CONTENT_PROVIDER_ADJ")).intValue();
        this.HIDDEN_APP_MAX_ADJ = CONTENT_PROVIDER_ADJ - 1;
        EMPTY_APP_ADJ = Integer.valueOf(SystemProperties.get("ro.EMPTY_APP_ADJ")).intValue();
        this.FOREGROUND_APP_MEM = Integer.valueOf(SystemProperties.get("ro.FOREGROUND_APP_MEM")).intValue() * PAGE_SIZE;
        this.VISIBLE_APP_MEM = Integer.valueOf(SystemProperties.get("ro.VISIBLE_APP_MEM")).intValue() * PAGE_SIZE;
        this.SECONDARY_SERVER_MEM = Integer.valueOf(SystemProperties.get("ro.SECONDARY_SERVER_MEM")).intValue() * PAGE_SIZE;
        this.BACKUP_APP_MEM = Integer.valueOf(SystemProperties.get("ro.BACKUP_APP_MEM")).intValue() * PAGE_SIZE;
        this.HOME_APP_MEM = Integer.valueOf(SystemProperties.get("ro.HOME_APP_MEM")).intValue() * PAGE_SIZE;
        this.HIDDEN_APP_MEM = Integer.valueOf(SystemProperties.get("ro.HIDDEN_APP_MEM")).intValue() * PAGE_SIZE;
        this.EMPTY_APP_MEM = Integer.valueOf(SystemProperties.get("ro.EMPTY_APP_MEM")).intValue() * PAGE_SIZE;
        this.mProcessStatsThread = new Thread("ProcessStats") { // from class: com.android.server.am.ActivityManagerService.3
            @Override // java.lang.Thread, java.lang.Runnable
            public void run() {
                while (true) {
                    try {
                        try {
                            synchronized (this) {
                                long now = SystemClock.uptimeMillis();
                                long nextCpuDelay = (ActivityManagerService.this.mLastCpuTime + ActivityManagerService.MONITOR_CPU_MAX_TIME) - now;
                                long nextWriteDelay = (ActivityManagerService.this.mLastWriteTime + 1800000) - now;
                                if (nextWriteDelay < nextCpuDelay) {
                                    nextCpuDelay = nextWriteDelay;
                                }
                                if (nextCpuDelay > 0) {
                                    wait(nextCpuDelay);
                                }
                            }
                        } catch (Exception e) {
                            Log.e(ActivityManagerService.TAG, "Unexpected exception collecting process stats", e);
                        }
                    } catch (InterruptedException e2) {
                    }
                    ActivityManagerService.this.updateCpuStatsNow();
                }
            }
        };
        this.mProcessStatsThread.start();
    }

    public boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
        try {
            return super.onTransact(code, data, reply, flags);
        } catch (RuntimeException e) {
            if (!(e instanceof SecurityException)) {
                Log.e(TAG, "Activity Manager Crash", e);
            }
            throw e;
        }
    }

    void updateCpuStats() {
        synchronized (this.mProcessStatsThread) {
            long now = SystemClock.uptimeMillis();
            if (this.mLastCpuTime < now - 5000) {
                this.mProcessStatsThread.notify();
            }
        }
    }

    void updateCpuStatsNow() {
        synchronized (this.mProcessStatsThread) {
            long now = SystemClock.uptimeMillis();
            boolean haveNewCpuStats = false;
            if (this.mLastCpuTime < now - 5000) {
                this.mLastCpuTime = now;
                haveNewCpuStats = true;
                this.mProcessStats.update();
                if ("true".equals(SystemProperties.get("events.cpu"))) {
                    int user = this.mProcessStats.getLastUserTime();
                    int system = this.mProcessStats.getLastSystemTime();
                    int iowait = this.mProcessStats.getLastIoWaitTime();
                    int irq = this.mProcessStats.getLastIrqTime();
                    int softIrq = this.mProcessStats.getLastSoftIrqTime();
                    int idle = this.mProcessStats.getLastIdleTime();
                    int total = user + system + iowait + irq + softIrq + idle;
                    if (total == 0) {
                        total = 1;
                    }
                    EventLog.writeEvent(LOG_CPU, Integer.valueOf((((((user + system) + iowait) + irq) + softIrq) * 100) / total), Integer.valueOf((user * 100) / total), Integer.valueOf((system * 100) / total), Integer.valueOf((iowait * 100) / total), Integer.valueOf((irq * 100) / total), Integer.valueOf((softIrq * 100) / total));
                }
            }
            BatteryStatsImpl bstats = this.mBatteryStatsService.getActiveStatistics();
            synchronized (bstats) {
                synchronized (this.mPidsSelfLocked) {
                    if (haveNewCpuStats) {
                        if (this.mBatteryStatsService.isOnBattery()) {
                            int N = this.mProcessStats.countWorkingStats();
                            for (int i = 0; i < N; i++) {
                                ProcessStats.Stats st = this.mProcessStats.getWorkingStats(i);
                                ProcessRecord pr = this.mPidsSelfLocked.get(st.pid);
                                if (pr != null) {
                                    pr.batteryStats.addCpuTimeLocked(st.rel_utime, st.rel_stime);
                                } else {
                                    BatteryStatsImpl.Uid.Proc ps = bstats.getProcessStatsLocked(st.name, st.pid);
                                    if (ps != null) {
                                        ps.addCpuTimeLocked(st.rel_utime, st.rel_stime);
                                    }
                                }
                            }
                        }
                    }
                }
                if (this.mLastWriteTime < now - 1800000) {
                    this.mLastWriteTime = now;
                    this.mBatteryStatsService.getActiveStatistics().writeLocked();
                }
            }
        }
    }

    private HashMap<String, IBinder> getCommonServicesLocked() {
        if (this.mAppBindArgs == null) {
            this.mAppBindArgs = new HashMap<>();
            this.mAppBindArgs.put("package", ServiceManager.getService("package"));
            this.mAppBindArgs.put("window", ServiceManager.getService("window"));
            this.mAppBindArgs.put("alarm", ServiceManager.getService("alarm"));
        }
        return this.mAppBindArgs;
    }

    /* JADX WARN: Multi-variable type inference failed */
    private final void setFocusedActivityLocked(HistoryRecord historyRecord) {
        if (this.mFocusedActivity != historyRecord) {
            this.mFocusedActivity = historyRecord;
            this.mWindowManager.setFocusedApp(historyRecord, true);
        }
    }

    private final void updateLRUListLocked(ProcessRecord app, boolean oomAdj) {
        int lrui = this.mLRUProcesses.indexOf(app);
        if (lrui >= 0) {
            this.mLRUProcesses.remove(lrui);
        }
        this.mLRUProcesses.add(app);
        if (oomAdj) {
            updateOomAdjLocked();
        }
    }

    private final boolean updateLRUListLocked(HistoryRecord r) {
        boolean hadit = this.mLRUActivities.remove(r);
        this.mLRUActivities.add(r);
        return hadit;
    }

    private final HistoryRecord topRunningActivityLocked(HistoryRecord notTop) {
        for (int i = this.mHistory.size() - 1; i >= 0; i--) {
            HistoryRecord r = (HistoryRecord) this.mHistory.get(i);
            if (!r.finishing && r != notTop) {
                return r;
            }
        }
        return null;
    }

    private final HistoryRecord topRunningNonDelayedActivityLocked(HistoryRecord notTop) {
        for (int i = this.mHistory.size() - 1; i >= 0; i--) {
            HistoryRecord r = (HistoryRecord) this.mHistory.get(i);
            if (!r.finishing && !r.delayedResume && r != notTop) {
                return r;
            }
        }
        return null;
    }

    private final HistoryRecord topRunningActivityLocked(IBinder token, int taskId) {
        for (int i = this.mHistory.size() - 1; i >= 0; i--) {
            HistoryRecord r = (HistoryRecord) this.mHistory.get(i);
            if (!r.finishing && token != r && taskId != r.task.taskId) {
                return r;
            }
        }
        return null;
    }

    private final ProcessRecord getProcessRecordLocked(String processName, int uid) {
        if (uid == 1000) {
            SparseArray<ProcessRecord> procs = this.mProcessNames.getMap().get(processName);
            if (procs != null) {
                return procs.valueAt(0);
            }
            return null;
        }
        ProcessRecord proc = this.mProcessNames.get(processName, uid);
        return proc;
    }

    private void ensurePackageDexOpt(String packageName) {
        IPackageManager pm = ActivityThread.getPackageManager();
        try {
            if (pm.performDexOpt(packageName)) {
                this.mDidDexOpt = true;
            }
        } catch (RemoteException e) {
        }
    }

    private boolean isNextTransitionForward() {
        int transit = this.mWindowManager.getPendingAppTransition();
        return transit == 6 || transit == 8 || transit == IDLE_TIMEOUT_MSG;
    }

    /* JADX WARN: Multi-variable type inference failed */
    private final boolean realStartActivityLocked(HistoryRecord historyRecord, ProcessRecord app, boolean andResume, boolean checkConfig) throws RemoteException {
        historyRecord.startFreezingScreenLocked(app, 0);
        this.mWindowManager.setAppVisibility(historyRecord, true);
        if (checkConfig) {
            Configuration config = this.mWindowManager.updateOrientationFromAppTokens(this.mConfiguration, historyRecord.mayFreezeScreenLocked(app) ? historyRecord : null);
            updateConfigurationLocked(config, historyRecord);
        }
        historyRecord.app = app;
        int idx = app.activities.indexOf(historyRecord);
        if (idx < 0) {
            app.activities.add(historyRecord);
        }
        updateLRUListLocked(app, true);
        try {
            if (app.thread == null) {
                throw new RemoteException();
            }
            List<ResultInfo> results = null;
            List<Intent> newIntents = null;
            if (andResume) {
                results = historyRecord.results;
                newIntents = historyRecord.newIntents;
            }
            if (andResume) {
                EventLog.writeEvent(LOG_AM_RESTART_ACTIVITY, Integer.valueOf(System.identityHashCode(historyRecord)), Integer.valueOf(historyRecord.task.taskId), historyRecord.shortComponentName);
            }
            if (historyRecord.isHomeActivity) {
                this.mHomeProcess = app;
            }
            ensurePackageDexOpt(historyRecord.intent.getComponent().getPackageName());
            app.thread.scheduleLaunchActivity(new Intent(historyRecord.intent), historyRecord, System.identityHashCode(historyRecord), historyRecord.info, historyRecord.icicle, results, newIntents, !andResume, isNextTransitionForward());
            historyRecord.launchFailed = false;
            if (updateLRUListLocked(historyRecord)) {
                Log.w(TAG, "Activity " + historyRecord + " being launched, but already in LRU list");
            }
            if (andResume) {
                historyRecord.state = ActivityState.RESUMED;
                historyRecord.icicle = null;
                historyRecord.haveState = false;
                historyRecord.stopped = false;
                this.mResumedActivity = historyRecord;
                historyRecord.task.touchActiveTime();
                completeResumeLocked(historyRecord);
                pauseIfSleepingLocked();
            } else {
                historyRecord.state = ActivityState.STOPPED;
                historyRecord.stopped = true;
            }
            startSetupActivityLocked();
            return true;
        } catch (RemoteException e) {
            if (historyRecord.launchFailed) {
                Log.e(TAG, "Second failure launching " + historyRecord.intent.getComponent().flattenToShortString() + ", giving up", e);
                appDiedLocked(app, app.pid, app.thread);
                requestFinishActivityLocked(historyRecord, 0, null, "2nd-crash");
                return false;
            }
            app.activities.remove(historyRecord);
            throw e;
        }
    }

    private final void startSpecificActivityLocked(HistoryRecord r, boolean andResume, boolean checkConfig) {
        ProcessRecord app = getProcessRecordLocked(r.processName, r.info.applicationInfo.uid);
        if (r.startTime == 0) {
            r.startTime = SystemClock.uptimeMillis();
            if (this.mInitialStartTime == 0) {
                this.mInitialStartTime = r.startTime;
            }
        } else if (this.mInitialStartTime == 0) {
            this.mInitialStartTime = SystemClock.uptimeMillis();
        }
        if (app != null && app.thread != null) {
            try {
                realStartActivityLocked(r, app, andResume, checkConfig);
                return;
            } catch (RemoteException e) {
                Log.w(TAG, "Exception when starting activity " + r.intent.getComponent().flattenToShortString(), e);
            }
        }
        startProcessLocked(r.processName, r.info.applicationInfo, true, 0, "activity", r.intent.getComponent());
    }

    private final ProcessRecord startProcessLocked(String processName, ApplicationInfo info, boolean knownToBeDead, int intentFlags, String hostingType, ComponentName hostingName) {
        ProcessRecord app = getProcessRecordLocked(processName, info.uid);
        if (app != null && ((!knownToBeDead || app.thread == null) && app.pid > 0)) {
            return app;
        }
        String hostingNameStr = hostingName != null ? hostingName.flattenToShortString() : null;
        if ((intentFlags & 4) != 0) {
            if (this.mBadProcesses.get(info.processName, info.uid) != null) {
                return null;
            }
        } else {
            this.mProcessCrashTimes.remove(info.processName, info.uid);
            if (this.mBadProcesses.get(info.processName, info.uid) != null) {
                EventLog.writeEvent(LOG_AM_PROCESS_GOOD, Integer.valueOf(info.uid), info.processName);
                this.mBadProcesses.remove(info.processName, info.uid);
                if (app != null) {
                    app.bad = false;
                }
            }
        }
        if (app == null) {
            app = newProcessRecordLocked(null, info, processName);
            this.mProcessNames.put(processName, info.uid, app);
        } else {
            app.addPackage(info.packageName);
        }
        if (!this.mSystemReady && (info.flags & 8) == 0) {
            if (!this.mProcessesOnHold.contains(app)) {
                this.mProcessesOnHold.add(app);
            }
            return app;
        }
        startProcessLocked(app, hostingType, hostingNameStr);
        if (app.pid != 0) {
            return app;
        }
        return null;
    }

    private final void startProcessLocked(ProcessRecord app, String hostingType, String hostingNameStr) {
        if (app.pid > 0 && app.pid != this.MY_PID) {
            synchronized (this.mPidsSelfLocked) {
                this.mPidsSelfLocked.remove(app.pid);
                this.mHandler.removeMessages(20, app);
            }
            app.pid = 0;
        }
        this.mProcessesOnHold.remove(app);
        updateCpuStats();
        System.arraycopy(this.mProcDeaths, 0, this.mProcDeaths, 1, this.mProcDeaths.length - 1);
        this.mProcDeaths[0] = 0;
        try {
            int uid = app.info.uid;
            int[] gids = null;
            try {
                gids = this.mContext.getPackageManager().getPackageGids(app.info.packageName);
            } catch (PackageManager.NameNotFoundException e) {
                Log.w(TAG, "Unable to retrieve gids", e);
            }
            if (this.mFactoryTest != 0) {
                if (this.mFactoryTest == 1 && this.mTopComponent != null && app.processName.equals(this.mTopComponent.getPackageName())) {
                    uid = 0;
                }
                if (this.mFactoryTest == 2 && (app.info.flags & 16) != 0) {
                    uid = 0;
                }
            }
            int debugFlags = 0;
            if ((app.info.flags & 2) != 0) {
                debugFlags = 0 | 1;
            }
            if ("1".equals(SystemProperties.get("debug.checkjni"))) {
                debugFlags |= 2;
            }
            if ("1".equals(SystemProperties.get("debug.assert"))) {
                debugFlags |= 4;
            }
            int pid = Process.start("android.app.ActivityThread", this.mSimpleProcessManagement ? app.processName : null, uid, uid, gids, debugFlags, null);
            BatteryStatsImpl bs = app.batteryStats.getBatteryStats();
            synchronized (bs) {
                if (bs.isOnBattery()) {
                    app.batteryStats.incStartsLocked();
                }
            }
            Object[] objArr = new Object[5];
            objArr[0] = Integer.valueOf(pid);
            objArr[1] = Integer.valueOf(uid);
            objArr[2] = app.processName;
            objArr[3] = hostingType;
            objArr[4] = hostingNameStr != null ? hostingNameStr : "";
            EventLog.writeEvent(LOG_AM_PROCESS_START, objArr);
            if (app.persistent) {
                Watchdog.getInstance().processStarted(app, app.processName, pid);
            }
            StringBuilder buf = this.mStringBuilder;
            buf.setLength(0);
            buf.append("Start proc ");
            buf.append(app.processName);
            buf.append(" for ");
            buf.append(hostingType);
            if (hostingNameStr != null) {
                buf.append(" ");
                buf.append(hostingNameStr);
            }
            buf.append(": pid=");
            buf.append(pid);
            buf.append(" uid=");
            buf.append(uid);
            buf.append(" gids={");
            if (gids != null) {
                for (int gi = 0; gi < gids.length; gi++) {
                    if (gi != 0) {
                        buf.append(", ");
                    }
                    buf.append(gids[gi]);
                }
            }
            buf.append("}");
            Log.i(TAG, buf.toString());
            if (pid == 0 || pid == this.MY_PID) {
                app.pid = this.MY_PID;
                app.removed = false;
                this.mStartingProcesses.add(app);
            } else {
                if (pid > 0) {
                    app.pid = pid;
                    app.removed = false;
                    synchronized (this.mPidsSelfLocked) {
                        this.mPidsSelfLocked.put(pid, app);
                        Message msg = this.mHandler.obtainMessage(20);
                        msg.obj = app;
                        this.mHandler.sendMessageDelayed(msg, 10000L);
                    }
                    return;
                }
                app.pid = 0;
                RuntimeException e2 = new RuntimeException("Failure starting process " + app.processName + ": returned pid=" + pid);
                Log.e(TAG, e2.getMessage(), e2);
            }
        } catch (RuntimeException e3) {
            app.pid = 0;
            Log.e(TAG, "Failure starting process " + app.processName, e3);
        }
    }

    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Type inference failed for: r2v0, types: [android.os.IBinder, com.android.server.am.HistoryRecord, java.lang.Object] */
    private final void startPausingLocked(boolean userLeaving, boolean uiSleeping) {
        if (this.mPausingActivity != null) {
            RuntimeException e = new RuntimeException();
            Log.e(TAG, "Trying to pause when pause is already pending for " + this.mPausingActivity, e);
        }
        ?? r2 = this.mResumedActivity;
        if (r2 == 0) {
            RuntimeException e2 = new RuntimeException();
            Log.e(TAG, "Trying to pause when nothing is resumed", e2);
            resumeTopActivityLocked(null);
            return;
        }
        this.mResumedActivity = null;
        this.mPausingActivity = r2;
        this.mLastPausedActivity = r2;
        r2.state = ActivityState.PAUSING;
        r2.task.touchActiveTime();
        updateCpuStats();
        if (r2.app != null && r2.app.thread != null) {
            try {
                EventLog.writeEvent(LOG_AM_PAUSE_ACTIVITY, Integer.valueOf(System.identityHashCode(r2)), r2.shortComponentName);
                r2.app.thread.schedulePauseActivity((IBinder) r2, r2.finishing, userLeaving, r2.configChangeFlags);
                updateUsageStats(r2, false);
            } catch (Exception e3) {
                Log.w(TAG, "Exception thrown during pause", e3);
                this.mPausingActivity = null;
                this.mLastPausedActivity = null;
            }
        } else {
            this.mPausingActivity = null;
            this.mLastPausedActivity = null;
        }
        if (!this.mSleeping && !this.mShuttingDown) {
            this.mLaunchingActivity.acquire();
            if (!this.mHandler.hasMessages(16)) {
                this.mHandler.sendMessageDelayed(this.mHandler.obtainMessage(16), 10000L);
            }
        }
        if (this.mPausingActivity != null) {
            if (!uiSleeping) {
                r2.pauseKeyDispatchingLocked();
            }
            Message msg = this.mHandler.obtainMessage(PAUSE_TIMEOUT_MSG);
            msg.obj = r2;
            this.mHandler.sendMessageDelayed(msg, 500L);
            return;
        }
        resumeTopActivityLocked(null);
    }

    private final void completePauseLocked() {
        long diff;
        HistoryRecord prev = this.mPausingActivity;
        if (prev != null) {
            if (prev.finishing) {
                prev = finishCurrentActivityLocked(prev, 2);
            } else if (prev.app != null) {
                if (prev.waitingVisible) {
                    prev.waitingVisible = false;
                    this.mWaitingVisibleActivities.remove(prev);
                }
                if (prev.configDestroy) {
                    destroyActivityLocked(prev, true);
                } else {
                    this.mStoppingActivities.add(prev);
                    if (this.mStoppingActivities.size() > 3) {
                        Message msg = Message.obtain();
                        msg.what = 11;
                        this.mHandler.sendMessage(msg);
                    }
                }
            } else {
                prev = null;
            }
            this.mPausingActivity = null;
        }
        if (!this.mSleeping && !this.mShuttingDown) {
            resumeTopActivityLocked(prev);
        } else {
            if (this.mGoingToSleep.isHeld()) {
                this.mGoingToSleep.release();
            }
            if (this.mShuttingDown) {
                notifyAll();
            }
        }
        if (prev != null) {
            prev.resumeKeyDispatchingLocked();
        }
        if (prev.app != null && prev.cpuTimeAtResume > 0 && this.mBatteryStatsService.isOnBattery()) {
            synchronized (this.mProcessStatsThread) {
                diff = this.mProcessStats.getCpuTimeForPid(prev.app.pid) - prev.cpuTimeAtResume;
            }
            if (diff > 0) {
                BatteryStatsImpl bsi = this.mBatteryStatsService.getActiveStatistics();
                synchronized (bsi) {
                    BatteryStatsImpl.Uid.Proc ps = bsi.getProcessStatsLocked(prev.info.applicationInfo.uid, prev.info.packageName);
                    if (ps != null) {
                        ps.addForegroundTimeLocked(diff);
                    }
                }
            }
        }
        prev.cpuTimeAtResume = 0L;
    }

    private final void completeResumeLocked(HistoryRecord next) {
        next.idle = false;
        next.results = null;
        next.newIntents = null;
        Message msg = this.mHandler.obtainMessage(IDLE_TIMEOUT_MSG);
        msg.obj = next;
        this.mHandler.sendMessageDelayed(msg, 10000L);
        reportResumedActivity(next);
        next.thumbnail = null;
        setFocusedActivityLocked(next);
        next.resumeKeyDispatchingLocked();
        ensureActivitiesVisibleLocked(null, 0);
        this.mWindowManager.executeAppTransition();
        if (next.app != null) {
            synchronized (this.mProcessStatsThread) {
                next.cpuTimeAtResume = this.mProcessStats.getCpuTimeForPid(next.app.pid);
            }
            return;
        }
        next.cpuTimeAtResume = 0L;
    }

    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Type inference failed for: r5v1, types: [android.os.IBinder, com.android.server.am.HistoryRecord] */
    /* JADX WARN: Type inference failed for: r5v3, types: [android.os.IBinder, com.android.server.am.HistoryRecord] */
    private final void ensureActivitiesVisibleLocked(HistoryRecord top, HistoryRecord starting, String onlyThisProcess, int configChanges) {
        int count = this.mHistory.size();
        int i = count - 1;
        while (this.mHistory.get(i) != top) {
            i--;
        }
        boolean behindFullscreen = false;
        while (true) {
            if (i < 0) {
                break;
            }
            ?? r5 = (HistoryRecord) this.mHistory.get(i);
            if (!r5.finishing) {
                boolean doThisProcess = onlyThisProcess == null || onlyThisProcess.equals(r5.processName);
                if (r5 != starting && doThisProcess) {
                    ensureActivityConfigurationLocked(r5, 0);
                }
                if (r5.app == null || r5.app.thread == null) {
                    if (onlyThisProcess == null || onlyThisProcess.equals(r5.processName)) {
                        if (r5 != starting) {
                            r5.startFreezingScreenLocked(r5.app, configChanges);
                        }
                        if (!r5.visible) {
                            this.mWindowManager.setAppVisibility(r5, true);
                        }
                        if (r5 != starting) {
                            startSpecificActivityLocked(r5, false, false);
                        }
                    }
                } else if (r5.visible) {
                    r5.stopFreezingScreenLocked(false);
                } else if (onlyThisProcess == null) {
                    r5.visible = true;
                    if (r5.state != ActivityState.RESUMED && r5 != starting) {
                        try {
                            this.mWindowManager.setAppVisibility(r5, true);
                            r5.app.thread.scheduleWindowVisibility((IBinder) r5, true);
                            r5.stopFreezingScreenLocked(false);
                        } catch (Exception e) {
                            Log.w(TAG, "Exception thrown making visibile: " + r5.intent.getComponent(), e);
                        }
                    }
                }
                configChanges |= r5.configChangeFlags;
                if (r5.fullscreen) {
                    behindFullscreen = true;
                    i--;
                    break;
                }
            }
            i--;
        }
        while (i >= 0) {
            ?? r52 = (HistoryRecord) this.mHistory.get(i);
            if (!r52.finishing) {
                if (behindFullscreen) {
                    if (r52.visible) {
                        r52.visible = false;
                        try {
                            this.mWindowManager.setAppVisibility(r52, false);
                            if ((r52.state == ActivityState.STOPPING || r52.state == ActivityState.STOPPED) && r52.app != null && r52.app.thread != null) {
                                r52.app.thread.scheduleWindowVisibility((IBinder) r52, false);
                            }
                        } catch (Exception e2) {
                            Log.w(TAG, "Exception thrown making hidden: " + r52.intent.getComponent(), e2);
                        }
                    }
                } else if (r52.fullscreen) {
                    behindFullscreen = true;
                }
            }
            i--;
        }
    }

    private final void ensureActivitiesVisibleLocked(HistoryRecord starting, int configChanges) {
        HistoryRecord r = topRunningActivityLocked(null);
        if (r != null) {
            ensureActivitiesVisibleLocked(r, starting, null, configChanges);
        }
    }

    private void updateUsageStats(HistoryRecord resumedComponent, boolean resumed) {
        if (resumed) {
            this.mUsageStatsService.noteResumeComponent(resumedComponent.realActivity);
        } else {
            this.mUsageStatsService.notePauseComponent(resumedComponent.realActivity);
        }
    }

    private boolean startHomeActivityLocked() {
        if (this.mFactoryTest == 1 && this.mTopAction == null) {
            return false;
        }
        Intent intent = new Intent(this.mTopAction, this.mTopData != null ? Uri.parse(this.mTopData) : null);
        intent.setComponent(this.mTopComponent);
        if (this.mFactoryTest != 1) {
            intent.addCategory("android.intent.category.HOME");
        }
        ActivityInfo aInfo = intent.resolveActivityInfo(this.mContext.getPackageManager(), STOCK_PM_FLAGS);
        if (aInfo != null) {
            intent.setComponent(new ComponentName(aInfo.applicationInfo.packageName, aInfo.name));
            ProcessRecord app = getProcessRecordLocked(aInfo.processName, aInfo.applicationInfo.uid);
            if (app == null || app.instrumentationClass == null) {
                intent.setFlags(intent.getFlags() | 268435456);
                startActivityLocked(null, intent, null, null, 0, aInfo, null, null, 0, 0, 0, false, false);
            }
        }
        return true;
    }

    private void startSetupActivityLocked() {
        if (!this.mCheckedForSetup) {
            ContentResolver resolver = this.mContext.getContentResolver();
            if (this.mFactoryTest != 1 && Settings.Secure.getInt(resolver, "device_provisioned", 0) != 0) {
                this.mCheckedForSetup = true;
                Intent intent = new Intent("android.intent.action.UPGRADE_SETUP");
                List<ResolveInfo> ris = mSelf.mContext.getPackageManager().queryIntentActivities(intent, 128);
                ResolveInfo ri = null;
                int i = 0;
                while (true) {
                    if (ris == null || i >= ris.size()) {
                        break;
                    }
                    if ((ris.get(i).activityInfo.applicationInfo.flags & 1) == 0) {
                        i++;
                    } else {
                        ri = ris.get(i);
                        break;
                    }
                }
                if (ri != null) {
                    String vers = ri.activityInfo.metaData != null ? ri.activityInfo.metaData.getString("android.SETUP_VERSION") : null;
                    if (vers == null && ri.activityInfo.applicationInfo.metaData != null) {
                        vers = ri.activityInfo.applicationInfo.metaData.getString("android.SETUP_VERSION");
                    }
                    String lastVers = Settings.Secure.getString(resolver, "last_setup_shown");
                    if (vers != null && !vers.equals(lastVers)) {
                        intent.setFlags(268435456);
                        intent.setComponent(new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name));
                        startActivityLocked(null, intent, null, null, 0, ri.activityInfo, null, null, 0, 0, 0, false, false);
                    }
                }
            }
        }
    }

    private void reportResumedActivity(HistoryRecord r) {
        int identHash = System.identityHashCode(r);
        updateUsageStats(r, true);
        int i = this.mWatchers.beginBroadcast();
        while (i > 0) {
            i--;
            IActivityWatcher w = this.mWatchers.getBroadcastItem(i);
            if (w != null) {
                try {
                    w.activityResuming(identHash);
                } catch (RemoteException e) {
                }
            }
        }
        this.mWatchers.finishBroadcast();
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Type inference failed for: r6v0, types: [android.os.IBinder, com.android.server.am.HistoryRecord, java.lang.Object] */
    public final boolean resumeTopActivityLocked(HistoryRecord historyRecord) {
        ?? r6 = topRunningActivityLocked(null);
        boolean userLeaving = this.mUserLeaving;
        this.mUserLeaving = false;
        if (r6 == 0) {
            return startHomeActivityLocked();
        }
        r6.delayedResume = false;
        if (this.mResumedActivity == r6 && r6.state == ActivityState.RESUMED) {
            this.mWindowManager.executeAppTransition();
            return false;
        }
        if ((this.mSleeping || this.mShuttingDown) && this.mLastPausedActivity == r6 && r6.state == ActivityState.PAUSED) {
            this.mWindowManager.executeAppTransition();
            return false;
        }
        this.mStoppingActivities.remove((Object) r6);
        this.mWaitingVisibleActivities.remove((Object) r6);
        if (this.mPausingActivity != null) {
            return false;
        }
        if (this.mResumedActivity != null) {
            startPausingLocked(userLeaving, false);
            return true;
        }
        if (historyRecord != 0 && historyRecord != r6) {
            if (!historyRecord.waitingVisible && r6 != 0 && !r6.nowVisible) {
                historyRecord.waitingVisible = true;
                this.mWaitingVisibleActivities.add(historyRecord);
            } else if (historyRecord.finishing) {
                this.mWindowManager.setAppVisibility(historyRecord, false);
            }
        }
        if (historyRecord != 0) {
            if (historyRecord.finishing) {
                this.mWindowManager.prepareAppTransition(historyRecord.task == r6.task ? 7 : PAUSE_TIMEOUT_MSG);
                this.mWindowManager.setAppWillBeHidden(historyRecord);
                this.mWindowManager.setAppVisibility(historyRecord, false);
            } else {
                this.mWindowManager.prepareAppTransition(historyRecord.task == r6.task ? 6 : 8);
            }
        } else if (this.mHistory.size() > 1) {
            this.mWindowManager.prepareAppTransition(6);
        }
        if (r6.app != null && r6.app.thread != null) {
            this.mWindowManager.setAppVisibility(r6, true);
            HistoryRecord lastResumedActivity = this.mResumedActivity;
            ActivityState lastState = r6.state;
            updateCpuStats();
            r6.state = ActivityState.RESUMED;
            this.mResumedActivity = r6;
            r6.task.touchActiveTime();
            updateLRUListLocked(r6.app, true);
            updateLRUListLocked(r6);
            Configuration config = this.mWindowManager.updateOrientationFromAppTokens(this.mConfiguration, r6.mayFreezeScreenLocked(r6.app) ? r6 : null);
            if (config != null) {
                r6.frozenBeforeDestroy = true;
            }
            if (!updateConfigurationLocked(config, r6)) {
                HistoryRecord nextNext = topRunningActivityLocked(null);
                if (nextNext != r6) {
                    this.mHandler.sendEmptyMessage(RESUME_TOP_ACTIVITY_MSG);
                }
                this.mWindowManager.executeAppTransition();
                return true;
            }
            try {
                ArrayList a = r6.results;
                if (a != null) {
                    int N = a.size();
                    if (!r6.finishing && N > 0) {
                        r6.app.thread.scheduleSendResult((IBinder) r6, a);
                    }
                }
                if (r6.newIntents != null) {
                    r6.app.thread.scheduleNewIntent(r6.newIntents, (IBinder) r6);
                }
                EventLog.writeEvent(LOG_AM_RESUME_ACTIVITY, Integer.valueOf(System.identityHashCode(r6)), Integer.valueOf(r6.task.taskId), r6.shortComponentName);
                r6.app.thread.scheduleResumeActivity((IBinder) r6, isNextTransitionForward());
                pauseIfSleepingLocked();
                try {
                    r6.visible = true;
                    completeResumeLocked(r6);
                    r6.icicle = null;
                    r6.haveState = false;
                    r6.stopped = false;
                } catch (Exception e) {
                    Log.w(TAG, "Exception thrown during resume of " + ((Object) r6), e);
                    requestFinishActivityLocked(r6, 0, null, "resume-exception");
                    return true;
                }
            } catch (Exception e2) {
                r6.state = lastState;
                this.mResumedActivity = lastResumedActivity;
                Log.d(TAG, "Restarting because process died: " + ((Object) r6));
                if (!r6.hasBeenLaunched) {
                    r6.hasBeenLaunched = true;
                } else {
                    this.mWindowManager.setAppStartingWindow(r6, r6.packageName, r6.theme, r6.nonLocalizedLabel, r6.labelRes, r6.icon, null, true);
                }
                startSpecificActivityLocked(r6, true, false);
                return true;
            }
        } else {
            if (!r6.hasBeenLaunched) {
                r6.hasBeenLaunched = true;
            } else {
                this.mWindowManager.setAppStartingWindow(r6, r6.packageName, r6.theme, r6.nonLocalizedLabel, r6.labelRes, r6.icon, null, true);
            }
            startSpecificActivityLocked(r6, true, true);
        }
        return true;
    }

    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Type inference failed for: r0v33, types: [com.android.server.WindowManagerService] */
    /* JADX WARN: Type inference failed for: r12v1, types: [android.os.IBinder] */
    /* JADX WARN: Type inference failed for: r12v2 */
    /* JADX WARN: Type inference failed for: r12v3 */
    /* JADX WARN: Type inference failed for: r12v4 */
    /* JADX WARN: Type inference failed for: r12v5 */
    /* JADX WARN: Type inference failed for: r22v0, types: [android.os.IBinder, android.view.IApplicationToken, com.android.server.am.HistoryRecord, java.lang.Object] */
    private final void startActivityLocked(HistoryRecord historyRecord, boolean z, boolean z2) {
        int size = this.mHistory.size();
        int i = -1;
        if (!z) {
            boolean z3 = true;
            int i2 = size - 1;
            while (true) {
                if (i2 < 0) {
                    break;
                }
                HistoryRecord historyRecord2 = (HistoryRecord) this.mHistory.get(i2);
                if (!historyRecord2.finishing) {
                    if (historyRecord2.task == historyRecord.task) {
                        i = i2 + 1;
                        if (!z3) {
                            this.mHistory.add(i, historyRecord);
                            historyRecord.inHistory = true;
                            historyRecord.task.numActivities++;
                            this.mWindowManager.addAppToken(i, historyRecord, historyRecord.task.taskId, historyRecord.info.screenOrientation, historyRecord.fullscreen);
                            return;
                        }
                    } else if (historyRecord2.fullscreen) {
                        z3 = false;
                    }
                }
                i2--;
            }
        }
        if (i < 0) {
            i = this.mHistory.size();
        }
        if (i < size) {
            this.mUserLeaving = false;
        }
        this.mHistory.add(i, historyRecord);
        historyRecord.inHistory = true;
        historyRecord.frontOfTask = z;
        historyRecord.task.numActivities++;
        if (size > 0) {
            boolean z4 = z;
            ProcessRecord processRecord = historyRecord.app;
            if (processRecord == null) {
                processRecord = this.mProcessNames.get(historyRecord.processName, historyRecord.info.applicationInfo.uid);
            }
            if (processRecord == null || processRecord.thread == null) {
                z4 = true;
            }
            this.mWindowManager.prepareAppTransition(z ? 8 : 6);
            this.mWindowManager.addAppToken(i, historyRecord, historyRecord.task.taskId, historyRecord.info.screenOrientation, historyRecord.fullscreen);
            boolean z5 = true;
            if (z && (historyRecord.intent.getFlags() & 2097152) != 0) {
                resetTaskIfNeededLocked(historyRecord, historyRecord);
                z5 = topRunningNonDelayedActivityLocked(null) == historyRecord;
            }
            if (z5) {
                HistoryRecord historyRecord3 = this.mResumedActivity;
                ?? r12 = historyRecord3;
                if (historyRecord3 != null) {
                    if (historyRecord3.task != historyRecord.task) {
                        r12 = 0;
                    } else {
                        boolean z6 = historyRecord3.nowVisible;
                        r12 = historyRecord3;
                        if (z6) {
                            r12 = 0;
                        }
                    }
                }
                this.mWindowManager.setAppStartingWindow(historyRecord, historyRecord.packageName, historyRecord.theme, historyRecord.nonLocalizedLabel, historyRecord.labelRes, historyRecord.icon, r12, z4);
            }
        } else {
            this.mWindowManager.addAppToken(i, historyRecord, historyRecord.task.taskId, historyRecord.info.screenOrientation, historyRecord.fullscreen);
        }
        if (z2) {
            resumeTopActivityLocked(null);
        }
    }

    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Type inference failed for: r1v1, types: [android.os.IBinder, com.android.server.am.HistoryRecord] */
    private final HistoryRecord performClearTaskLocked(int taskId, HistoryRecord newR, boolean doClear) {
        int i = this.mHistory.size();
        while (true) {
            if (i <= 0) {
                break;
            }
            i--;
            if (((HistoryRecord) this.mHistory.get(i)).task.taskId == taskId) {
                i++;
                break;
            }
        }
        while (i > 0) {
            i--;
            ?? r1 = (HistoryRecord) this.mHistory.get(i);
            if (!r1.finishing) {
                if (r1.task.taskId != taskId) {
                    return null;
                }
                if (r1.realActivity.equals(newR.realActivity)) {
                    if (doClear) {
                        while (i < this.mHistory.size() - 1) {
                            i++;
                            HistoryRecord r = (HistoryRecord) this.mHistory.get(i);
                            if (!r.finishing && finishActivityLocked(r, i, 0, null, "clear")) {
                                i--;
                            }
                        }
                    }
                    if (r1.launchMode != 0 || r1.finishing) {
                        return r1;
                    }
                    int index = indexOfTokenLocked(r1);
                    if (index >= 0) {
                        finishActivityLocked(r1, 0, 0, null, "clear");
                    }
                    return null;
                }
            }
        }
        return null;
    }

    private final int findActivityInHistoryLocked(HistoryRecord r, int task) {
        int i = this.mHistory.size();
        while (i > 0) {
            i--;
            HistoryRecord candidate = (HistoryRecord) this.mHistory.get(i);
            if (candidate.task.taskId != task) {
                break;
            }
            if (candidate.realActivity.equals(r.realActivity)) {
                return i;
            }
        }
        return -1;
    }

    private final HistoryRecord moveActivityToFrontLocked(int where) {
        HistoryRecord newTop = (HistoryRecord) this.mHistory.remove(where);
        int top = this.mHistory.size();
        HistoryRecord oldTop = (HistoryRecord) this.mHistory.get(top - 1);
        this.mHistory.add(top, newTop);
        oldTop.frontOfTask = false;
        newTop.frontOfTask = true;
        return newTop;
    }

    /* JADX WARN: Multi-variable type inference failed */
    private final void deliverNewIntentLocked(HistoryRecord historyRecord, Intent intent) {
        boolean sent = false;
        if (historyRecord.state == ActivityState.RESUMED && historyRecord.app != null && historyRecord.app.thread != null) {
            try {
                ArrayList<Intent> ar = new ArrayList<>();
                ar.add(new Intent(intent));
                historyRecord.app.thread.scheduleNewIntent(ar, historyRecord);
                sent = true;
            } catch (Exception e) {
                Log.w(TAG, "Exception thrown sending new intent to " + historyRecord, e);
            }
        }
        if (!sent) {
            historyRecord.addNewIntentLocked(new Intent(intent));
        }
    }

    private final void logStartActivity(int tag, HistoryRecord r, TaskRecord task) {
        EventLog.writeEvent(tag, Integer.valueOf(System.identityHashCode(r)), Integer.valueOf(task.taskId), r.shortComponentName, r.intent.getAction(), r.intent.getType(), r.intent.getDataString(), Integer.valueOf(r.intent.getFlags()));
    }

    private final int startActivityLocked(IApplicationThread caller, Intent intent, String resolvedType, Uri[] grantedUriPermissions, int grantedMode, ActivityInfo aInfo, IBinder resultTo, String resultWho, int requestCode, int callingPid, int callingUid, boolean onlyIfNeeded, boolean componentSpecified) {
        int index;
        Log.i(TAG, "Starting activity: " + intent);
        HistoryRecord sourceRecord = null;
        HistoryRecord resultRecord = null;
        if (resultTo != null && (index = indexOfTokenLocked(resultTo)) >= 0) {
            sourceRecord = (HistoryRecord) this.mHistory.get(index);
            if (requestCode >= 0 && !sourceRecord.finishing) {
                resultRecord = sourceRecord;
            }
        }
        int launchFlags = intent.getFlags();
        if ((33554432 & launchFlags) != 0 && sourceRecord != null) {
            if (requestCode >= 0) {
                return -3;
            }
            resultRecord = sourceRecord.resultTo;
            resultWho = sourceRecord.resultWho;
            requestCode = sourceRecord.requestCode;
            sourceRecord.resultTo = null;
            if (resultRecord != null) {
                resultRecord.removeResultsLocked(sourceRecord, resultWho, requestCode);
            }
        }
        int err = 0;
        if (intent.getComponent() == null) {
            err = -1;
        }
        if (err == 0 && aInfo == null) {
            err = -2;
        }
        ProcessRecord callerApp = null;
        if (err == 0 && caller != null) {
            callerApp = getRecordForAppLocked(caller);
            if (callerApp != null) {
                callingPid = callerApp.pid;
                callingUid = callerApp.info.uid;
            } else {
                Log.w(TAG, "Unable to find app for caller " + caller + " (pid=" + callingPid + ") when starting: " + intent.toString());
                err = -4;
            }
        }
        if (err != 0) {
            if (resultRecord != null) {
                sendActivityResultLocked(-1, resultRecord, resultWho, requestCode, 0, null);
            }
            return err;
        }
        int perm = checkComponentPermission(aInfo.permission, callingPid, callingUid, aInfo.exported ? -1 : aInfo.applicationInfo.uid);
        if (perm != 0) {
            if (resultRecord != null) {
                sendActivityResultLocked(-1, resultRecord, resultWho, requestCode, 0, null);
            }
            String msg = "Permission Denial: starting " + intent.toString() + " from " + callerApp + " (pid=" + callingPid + ", uid=" + callingUid + ") requires " + aInfo.permission;
            Log.w(TAG, msg);
            throw new SecurityException(msg);
        }
        if (this.mController != null) {
            boolean abort = false;
            try {
                Intent watchIntent = intent.cloneFilter();
                abort = !this.mController.activityStarting(watchIntent, aInfo.applicationInfo.packageName);
            } catch (RemoteException e) {
                this.mController = null;
            }
            if (abort) {
                if (resultRecord != null) {
                    sendActivityResultLocked(-1, resultRecord, resultWho, requestCode, 0, null);
                }
                return 0;
            }
        }
        HistoryRecord r = new HistoryRecord(this, callerApp, callingUid, intent, resolvedType, aInfo, this.mConfiguration, resultRecord, resultWho, requestCode, componentSpecified);
        if ((this.mResumedActivity == null || this.mResumedActivity.info.applicationInfo.uid != callingUid) && !checkAppSwitchAllowedLocked(callingPid, callingUid, "Activity start")) {
            PendingActivityLaunch pal = new PendingActivityLaunch();
            pal.r = r;
            pal.sourceRecord = sourceRecord;
            pal.grantedUriPermissions = grantedUriPermissions;
            pal.grantedMode = grantedMode;
            pal.onlyIfNeeded = onlyIfNeeded;
            this.mPendingActivityLaunches.add(pal);
            return 4;
        }
        if (this.mDidAppSwitch) {
            this.mAppSwitchesAllowedTime = 0L;
        } else {
            this.mDidAppSwitch = true;
        }
        doPendingActivityLaunchesLocked(false);
        return startActivityUncheckedLocked(r, sourceRecord, grantedUriPermissions, grantedMode, onlyIfNeeded, true);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void doPendingActivityLaunchesLocked(boolean doResume) {
        int N = this.mPendingActivityLaunches.size();
        if (N > 0) {
            int i = 0;
            while (i < N) {
                PendingActivityLaunch pal = this.mPendingActivityLaunches.get(i);
                startActivityUncheckedLocked(pal.r, pal.sourceRecord, pal.grantedUriPermissions, pal.grantedMode, pal.onlyIfNeeded, doResume && i == N - 1);
                i++;
            }
            this.mPendingActivityLaunches.clear();
        }
    }

    private final int startActivityUncheckedLocked(HistoryRecord r, HistoryRecord sourceRecord, Uri[] grantedUriPermissions, int grantedMode, boolean onlyIfNeeded, boolean doResume) {
        TaskRecord taskRecord;
        int where;
        Intent intent = r.intent;
        int callingUid = r.launchedFromUid;
        int launchFlags = intent.getFlags();
        this.mUserLeaving = (262144 & launchFlags) == 0;
        if (!doResume) {
            r.delayedResume = true;
        }
        HistoryRecord notTop = (16777216 & launchFlags) != 0 ? r : null;
        if (onlyIfNeeded) {
            HistoryRecord checkedCaller = sourceRecord;
            if (checkedCaller == null) {
                checkedCaller = topRunningNonDelayedActivityLocked(notTop);
            }
            if (!checkedCaller.realActivity.equals(r.realActivity)) {
                onlyIfNeeded = false;
            }
        }
        if (grantedUriPermissions != null && callingUid > 0) {
            for (Uri uri : grantedUriPermissions) {
                grantUriPermissionLocked(callingUid, r.packageName, uri, grantedMode, r);
            }
        }
        grantUriPermissionFromIntentLocked(callingUid, r.packageName, intent, r);
        if (sourceRecord == null) {
            if ((268435456 & launchFlags) == 0) {
                Log.w(TAG, "startActivity called from non-Activity context; forcing Intent.FLAG_ACTIVITY_NEW_TASK for: " + intent);
                launchFlags |= 268435456;
            }
        } else if (sourceRecord.launchMode == 3) {
            launchFlags |= 268435456;
        } else if (r.launchMode == 3 || r.launchMode == 2) {
            launchFlags |= 268435456;
        }
        if (r.resultTo != null && (268435456 & launchFlags) != 0) {
            Log.w(TAG, "Activity is launching as a new task, so cancelling activity result.");
            sendActivityResultLocked(-1, r.resultTo, r.resultWho, r.requestCode, 0, null);
            r.resultTo = null;
        }
        boolean addingToTask = false;
        if ((((268435456 & launchFlags) != 0 && (134217728 & launchFlags) == 0) || r.launchMode == 2 || r.launchMode == 3) && r.resultTo == null) {
            HistoryRecord taskTop = r.launchMode != 3 ? findTaskLocked(intent, r.info) : findActivityLocked(intent, r.info);
            if (taskTop != null) {
                if (taskTop.task.intent == null) {
                    taskTop.task.setIntent(intent, r.info);
                }
                HistoryRecord curTop = topRunningNonDelayedActivityLocked(notTop);
                if (curTop.task != taskTop.task) {
                    r.intent.addFlags(4194304);
                    boolean callerAtFront = sourceRecord == null || curTop.task == sourceRecord.task;
                    if (callerAtFront) {
                        moveTaskToFrontLocked(taskTop.task);
                    }
                }
                if ((2097152 & launchFlags) != 0) {
                    taskTop = resetTaskIfNeededLocked(taskTop, r);
                }
                if (onlyIfNeeded) {
                    if (doResume) {
                        resumeTopActivityLocked(null);
                    }
                    return 1;
                }
                if ((67108864 & launchFlags) != 0 || r.launchMode == 2 || r.launchMode == 3) {
                    HistoryRecord top = performClearTaskLocked(taskTop.task.taskId, r, true);
                    if (top != null) {
                        if (top.frontOfTask) {
                            top.task.setIntent(r.intent, r.info);
                        }
                        logStartActivity(LOG_AM_NEW_INTENT, r, top.task);
                        deliverNewIntentLocked(top, r.intent);
                    } else {
                        addingToTask = true;
                        sourceRecord = taskTop;
                    }
                } else if (r.realActivity.equals(taskTop.task.realActivity)) {
                    if ((536870912 & launchFlags) != 0 && taskTop.realActivity.equals(r.realActivity)) {
                        logStartActivity(LOG_AM_NEW_INTENT, r, taskTop.task);
                        if (taskTop.frontOfTask) {
                            taskTop.task.setIntent(r.intent, r.info);
                        }
                        deliverNewIntentLocked(taskTop, r.intent);
                    } else if (!r.intent.filterEquals(taskTop.task.intent)) {
                        addingToTask = true;
                        sourceRecord = taskTop;
                    }
                } else if ((2097152 & launchFlags) == 0) {
                    addingToTask = true;
                    sourceRecord = taskTop;
                } else if (!taskTop.task.rootWasReset) {
                    taskTop.task.setIntent(r.intent, r.info);
                }
                if (!addingToTask) {
                    if (doResume) {
                        resumeTopActivityLocked(null);
                    }
                    return 2;
                }
            }
        }
        if (r.packageName != null) {
            HistoryRecord top2 = topRunningNonDelayedActivityLocked(notTop);
            if (top2 != null && r.resultTo == null && top2.realActivity.equals(r.realActivity) && top2.app != null && top2.app.thread != null && ((536870912 & launchFlags) != 0 || r.launchMode == 1 || r.launchMode == 2)) {
                logStartActivity(LOG_AM_NEW_INTENT, top2, top2.task);
                if (doResume) {
                    resumeTopActivityLocked(null);
                }
                if (onlyIfNeeded) {
                    return 1;
                }
                deliverNewIntentLocked(top2, r.intent);
                return 3;
            }
            boolean newTask = false;
            if (r.resultTo == null && !addingToTask && (268435456 & launchFlags) != 0) {
                this.mCurTask++;
                if (this.mCurTask <= 0) {
                    this.mCurTask = 1;
                }
                r.task = new TaskRecord(this.mCurTask, r.info, intent, (r.info.flags & 4) != 0);
                newTask = true;
                addRecentTask(r.task);
            } else if (sourceRecord != null) {
                if (!addingToTask && (67108864 & launchFlags) != 0) {
                    HistoryRecord top3 = performClearTaskLocked(sourceRecord.task.taskId, r, true);
                    if (top3 != null) {
                        logStartActivity(LOG_AM_NEW_INTENT, r, top3.task);
                        deliverNewIntentLocked(top3, r.intent);
                        if (doResume) {
                            resumeTopActivityLocked(null);
                        }
                        return 3;
                    }
                } else if (!addingToTask && (131072 & launchFlags) != 0 && (where = findActivityInHistoryLocked(r, sourceRecord.task.taskId)) >= 0) {
                    HistoryRecord top4 = moveActivityToFrontLocked(where);
                    logStartActivity(LOG_AM_NEW_INTENT, r, top4.task);
                    deliverNewIntentLocked(top4, r.intent);
                    if (doResume) {
                        resumeTopActivityLocked(null);
                    }
                    return 3;
                }
                r.task = sourceRecord.task;
            } else {
                int N = this.mHistory.size();
                HistoryRecord prev = N > 0 ? (HistoryRecord) this.mHistory.get(N - 1) : null;
                if (prev != null) {
                    taskRecord = prev.task;
                } else {
                    taskRecord = new TaskRecord(this.mCurTask, r.info, intent, (r.info.flags & 4) != 0);
                }
                r.task = taskRecord;
            }
            if (newTask) {
                EventLog.writeEvent(LOG_AM_CREATE_TASK, r.task.taskId);
            }
            logStartActivity(LOG_AM_CREATE_ACTIVITY, r, r.task);
            startActivityLocked(r, newTask, doResume);
            return 0;
        }
        if (r.resultTo != null) {
            sendActivityResultLocked(-1, r.resultTo, r.resultWho, r.requestCode, 0, null);
        }
        return -2;
    }

    public final int startActivity(IApplicationThread caller, Intent intent, String resolvedType, Uri[] grantedUriPermissions, int grantedMode, IBinder resultTo, String resultWho, int requestCode, boolean onlyIfNeeded, boolean debug) {
        ActivityInfo aInfo;
        int res;
        if (intent != null && intent.hasFileDescriptors()) {
            throw new IllegalArgumentException("File descriptors passed in Intent");
        }
        boolean componentSpecified = intent.getComponent() != null;
        Intent intent2 = new Intent(intent);
        try {
            ResolveInfo rInfo = ActivityThread.getPackageManager().resolveIntent(intent2, resolvedType, 66560);
            aInfo = rInfo != null ? rInfo.activityInfo : null;
        } catch (RemoteException e) {
            aInfo = null;
        }
        if (aInfo != null) {
            intent2.setComponent(new ComponentName(aInfo.applicationInfo.packageName, aInfo.name));
            if (debug && !aInfo.processName.equals("system")) {
                setDebugApp(aInfo.processName, true, false);
            }
        }
        synchronized (this) {
            long origId = Binder.clearCallingIdentity();
            res = startActivityLocked(caller, intent2, resolvedType, grantedUriPermissions, grantedMode, aInfo, resultTo, resultWho, requestCode, -1, -1, onlyIfNeeded, componentSpecified);
            Binder.restoreCallingIdentity(origId);
        }
        return res;
    }

    /* JADX WARN: Code restructure failed: missing block: B:34:0x00b1, code lost:
    
        r19 = r19 + 1;
     */
    /* JADX WARN: Code restructure failed: missing block: B:35:0x00b7, code lost:
    
        if (r19 >= r18) goto L39;
     */
    /* JADX WARN: Code restructure failed: missing block: B:36:0x00b9, code lost:
    
        r10 = r26.get(r19).activityInfo;
     */
    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Type inference failed for: r0v16, types: [android.os.IBinder, com.android.server.am.HistoryRecord] */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public boolean startNextMatchingActivity(android.os.IBinder r29, android.content.Intent r30) {
        /*
            Method dump skipped, instructions count: 348
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: com.android.server.am.ActivityManagerService.startNextMatchingActivity(android.os.IBinder, android.content.Intent):boolean");
    }

    public final int startActivityInPackage(int uid, Intent intent, String resolvedType, IBinder resultTo, String resultWho, int requestCode, boolean onlyIfNeeded) {
        ActivityInfo aInfo;
        int startActivityLocked;
        int callingUid = Binder.getCallingUid();
        if (callingUid != 0 && callingUid != Process.myUid()) {
            throw new SecurityException("startActivityInPackage only available to the system");
        }
        boolean componentSpecified = intent.getComponent() != null;
        Intent intent2 = new Intent(intent);
        try {
            ResolveInfo rInfo = ActivityThread.getPackageManager().resolveIntent(intent2, resolvedType, 66560);
            aInfo = rInfo != null ? rInfo.activityInfo : null;
        } catch (RemoteException e) {
            aInfo = null;
        }
        if (aInfo != null) {
            intent2.setComponent(new ComponentName(aInfo.applicationInfo.packageName, aInfo.name));
        }
        synchronized (this) {
            startActivityLocked = startActivityLocked(null, intent2, resolvedType, null, 0, aInfo, resultTo, resultWho, requestCode, -1, uid, onlyIfNeeded, componentSpecified);
        }
        return startActivityLocked;
    }

    private final void addRecentTask(TaskRecord task) {
        int N = this.mRecentTasks.size();
        int i = 0;
        while (i < N) {
            TaskRecord tr = this.mRecentTasks.get(i);
            if ((task.affinity != null && task.affinity.equals(tr.affinity)) || (task.intent != null && task.intent.filterEquals(tr.intent))) {
                this.mRecentTasks.remove(i);
                i--;
                N--;
                if (task.intent == null) {
                    task = tr;
                }
            }
            i++;
        }
        if (N >= 20) {
            this.mRecentTasks.remove(N - 1);
        }
        this.mRecentTasks.add(0, task);
    }

    public void setRequestedOrientation(IBinder token, int requestedOrientation) {
        synchronized (this) {
            int index = indexOfTokenLocked(token);
            if (index >= 0) {
                IApplicationToken iApplicationToken = (HistoryRecord) this.mHistory.get(index);
                long origId = Binder.clearCallingIdentity();
                this.mWindowManager.setAppOrientation(iApplicationToken, requestedOrientation);
                Configuration config = this.mWindowManager.updateOrientationFromAppTokens(this.mConfiguration, iApplicationToken.mayFreezeScreenLocked(iApplicationToken.app) ? iApplicationToken : null);
                if (config != null) {
                    iApplicationToken.frozenBeforeDestroy = true;
                    if (!updateConfigurationLocked(config, iApplicationToken)) {
                        resumeTopActivityLocked(null);
                    }
                }
                Binder.restoreCallingIdentity(origId);
            }
        }
    }

    public int getRequestedOrientation(IBinder token) {
        int appOrientation;
        synchronized (this) {
            int index = indexOfTokenLocked(token);
            if (index < 0) {
                appOrientation = -1;
            } else {
                appOrientation = this.mWindowManager.getAppOrientation((HistoryRecord) this.mHistory.get(index));
            }
        }
        return appOrientation;
    }

    /* JADX WARN: Multi-variable type inference failed */
    private final void stopActivityLocked(HistoryRecord historyRecord) {
        if ((historyRecord.intent.getFlags() & 1073741824) != 0 || (historyRecord.info.flags & 128) != 0) {
            if (!historyRecord.finishing) {
                requestFinishActivityLocked(historyRecord, 0, null, "no-history");
                return;
            }
            return;
        }
        if (historyRecord.app != null && historyRecord.app.thread != null) {
            if (this.mFocusedActivity == historyRecord) {
                setFocusedActivityLocked(topRunningActivityLocked(null));
            }
            historyRecord.resumeKeyDispatchingLocked();
            try {
                historyRecord.stopped = false;
                historyRecord.state = ActivityState.STOPPING;
                if (!historyRecord.visible) {
                    this.mWindowManager.setAppVisibility(historyRecord, false);
                }
                historyRecord.app.thread.scheduleStopActivity(historyRecord, historyRecord.visible, historyRecord.configChangeFlags);
            } catch (Exception e) {
                Log.w(TAG, "Exception thrown during pause", e);
                historyRecord.stopped = true;
                historyRecord.state = ActivityState.STOPPED;
                if (historyRecord.configDestroy) {
                    destroyActivityLocked(historyRecord, true);
                }
            }
        }
    }

    private final boolean requestFinishActivityLocked(IBinder token, int resultCode, Intent resultData, String reason) {
        int index = indexOfTokenLocked(token);
        if (index < 0) {
            return false;
        }
        HistoryRecord r = (HistoryRecord) this.mHistory.get(index);
        boolean lastActivity = true;
        int i = this.mHistory.size() - 1;
        while (true) {
            if (i < 0) {
                break;
            }
            HistoryRecord p = (HistoryRecord) this.mHistory.get(i);
            if (p.finishing || p == r) {
                i--;
            } else {
                lastActivity = false;
                break;
            }
        }
        if (lastActivity && r.intent.hasCategory("android.intent.category.HOME")) {
            return false;
        }
        finishActivityLocked(r, index, resultCode, resultData, reason);
        return true;
    }

    /* JADX WARN: Multi-variable type inference failed */
    private final boolean finishActivityLocked(HistoryRecord historyRecord, int index, int resultCode, Intent resultData, String reason) {
        if (historyRecord.finishing) {
            Log.w(TAG, "Duplicate finish request for " + historyRecord);
            return false;
        }
        historyRecord.finishing = true;
        EventLog.writeEvent(LOG_AM_FINISH_ACTIVITY, Integer.valueOf(System.identityHashCode(historyRecord)), Integer.valueOf(historyRecord.task.taskId), historyRecord.shortComponentName, reason);
        historyRecord.task.numActivities--;
        if (historyRecord.frontOfTask && index < this.mHistory.size() - 1) {
            HistoryRecord next = (HistoryRecord) this.mHistory.get(index + 1);
            if (next.task == historyRecord.task) {
                next.frontOfTask = true;
            }
        }
        historyRecord.pauseKeyDispatchingLocked();
        if (this.mFocusedActivity == historyRecord) {
            setFocusedActivityLocked(topRunningActivityLocked(null));
        }
        HistoryRecord resultTo = historyRecord.resultTo;
        if (resultTo != null) {
            if (historyRecord.info.applicationInfo.uid > 0) {
                grantUriPermissionFromIntentLocked(historyRecord.info.applicationInfo.uid, historyRecord.packageName, resultData, historyRecord);
            }
            resultTo.addResultLocked(historyRecord, historyRecord.resultWho, historyRecord.requestCode, resultCode, resultData);
            historyRecord.resultTo = null;
        }
        historyRecord.results = null;
        historyRecord.pendingResults = null;
        historyRecord.newIntents = null;
        historyRecord.icicle = null;
        if (this.mPendingThumbnails.size() > 0) {
            this.mCancelledThumbnails.add(historyRecord);
        }
        if (this.mResumedActivity != historyRecord) {
            return historyRecord.state != ActivityState.PAUSING && finishCurrentActivityLocked(historyRecord, index, 1) == null;
        }
        boolean endTask = index <= 0 || ((HistoryRecord) this.mHistory.get(index - 1)).task != historyRecord.task;
        this.mWindowManager.prepareAppTransition(endTask ? PAUSE_TIMEOUT_MSG : 7);
        this.mWindowManager.setAppVisibility(historyRecord, false);
        if (this.mPausingActivity == null) {
            startPausingLocked(false, false);
        }
        return false;
    }

    /* JADX WARN: Multi-variable type inference failed */
    private final HistoryRecord finishCurrentActivityLocked(HistoryRecord historyRecord, int mode) {
        int index = indexOfTokenLocked(historyRecord);
        if (index < 0) {
            return null;
        }
        return finishCurrentActivityLocked(historyRecord, index, mode);
    }

    private final HistoryRecord finishCurrentActivityLocked(HistoryRecord r, int index, int mode) {
        if (mode == 2 && r.nowVisible) {
            if (!this.mStoppingActivities.contains(r)) {
                this.mStoppingActivities.add(r);
                if (this.mStoppingActivities.size() > 3) {
                    Message msg = Message.obtain();
                    msg.what = 11;
                    this.mHandler.sendMessage(msg);
                }
            }
            r.state = ActivityState.STOPPING;
            updateOomAdjLocked();
            return r;
        }
        this.mStoppingActivities.remove(r);
        this.mWaitingVisibleActivities.remove(r);
        if (this.mResumedActivity == r) {
            this.mResumedActivity = null;
        }
        ActivityState prevState = r.state;
        r.state = ActivityState.FINISHING;
        if (mode == 0 || prevState == ActivityState.STOPPED || prevState == ActivityState.INITIALIZING) {
            if (destroyActivityLocked(r, true)) {
                return null;
            }
            return r;
        }
        this.mFinishingActivities.add(r);
        resumeTopActivityLocked(null);
        return r;
    }

    public final boolean finishActivity(IBinder token, int resultCode, Intent resultData) {
        HistoryRecord next;
        if (resultData != null && resultData.hasFileDescriptors()) {
            throw new IllegalArgumentException("File descriptors passed in Intent");
        }
        synchronized (this) {
            if (this.mController != null && (next = topRunningActivityLocked(token, 0)) != null) {
                boolean resumeOK = true;
                try {
                    resumeOK = this.mController.activityResuming(next.packageName);
                } catch (RemoteException e) {
                    this.mController = null;
                }
                if (!resumeOK) {
                    return false;
                }
            }
            long origId = Binder.clearCallingIdentity();
            boolean res = requestFinishActivityLocked(token, resultCode, resultData, "app-request");
            Binder.restoreCallingIdentity(origId);
            return res;
        }
    }

    /* JADX WARN: Multi-variable type inference failed */
    void sendActivityResultLocked(int callingUid, HistoryRecord historyRecord, String resultWho, int requestCode, int resultCode, Intent data) {
        if (callingUid > 0) {
            grantUriPermissionFromIntentLocked(callingUid, historyRecord.packageName, data, historyRecord);
        }
        if (this.mResumedActivity == historyRecord && historyRecord.app != null && historyRecord.app.thread != null) {
            try {
                ArrayList<ResultInfo> list = new ArrayList<>();
                list.add(new ResultInfo(resultWho, requestCode, resultCode, data));
                historyRecord.app.thread.scheduleSendResult(historyRecord, list);
                return;
            } catch (Exception e) {
                Log.w(TAG, "Exception thrown sending result to " + historyRecord, e);
            }
        }
        historyRecord.addResultLocked(null, resultWho, requestCode, resultCode, data);
    }

    public final void finishSubActivity(IBinder token, String resultWho, int requestCode) {
        synchronized (this) {
            int index = indexOfTokenLocked(token);
            if (index >= 0) {
                HistoryRecord self = (HistoryRecord) this.mHistory.get(index);
                long origId = Binder.clearCallingIdentity();
                for (int i = this.mHistory.size() - 1; i >= 0; i--) {
                    HistoryRecord r = (HistoryRecord) this.mHistory.get(i);
                    if (r.resultTo == self && r.requestCode == requestCode && ((r.resultWho == null && resultWho == null) || (r.resultWho != null && r.resultWho.equals(resultWho)))) {
                        finishActivityLocked(r, i, 0, null, "request-sub");
                    }
                }
                Binder.restoreCallingIdentity(origId);
            }
        }
    }

    private final void cleanUpActivityServicesLocked(HistoryRecord r) {
        if (r.connections != null) {
            Iterator<ConnectionRecord> it = r.connections.iterator();
            while (it.hasNext()) {
                ConnectionRecord c = it.next();
                removeConnectionLocked(c, null, r);
            }
            r.connections = null;
        }
    }

    private final void cleanUpActivityLocked(HistoryRecord r, boolean cleanServices) {
        if (this.mResumedActivity == r) {
            this.mResumedActivity = null;
        }
        if (this.mFocusedActivity == r) {
            this.mFocusedActivity = null;
        }
        r.configDestroy = false;
        r.frozenBeforeDestroy = false;
        this.mFinishingActivities.remove(r);
        this.mWaitingVisibleActivities.remove(r);
        if (r.finishing && r.pendingResults != null) {
            Iterator i$ = r.pendingResults.iterator();
            while (i$.hasNext()) {
                WeakReference<PendingIntentRecord> apr = i$.next();
                PendingIntentRecord rec = apr.get();
                if (rec != null) {
                    cancelIntentSenderLocked(rec, false);
                }
            }
            r.pendingResults = null;
        }
        if (cleanServices) {
            cleanUpActivityServicesLocked(r);
        }
        if (this.mPendingThumbnails.size() > 0) {
            this.mCancelledThumbnails.add(r);
        }
        this.mHandler.removeMessages(PAUSE_TIMEOUT_MSG, r);
        this.mHandler.removeMessages(IDLE_TIMEOUT_MSG, r);
    }

    /* JADX WARN: Multi-variable type inference failed */
    private final void removeActivityFromHistoryLocked(HistoryRecord historyRecord) {
        if (historyRecord.state != ActivityState.DESTROYED) {
            this.mHistory.remove(historyRecord);
            historyRecord.inHistory = false;
            historyRecord.state = ActivityState.DESTROYED;
            this.mWindowManager.removeAppToken(historyRecord);
            cleanUpActivityServicesLocked(historyRecord);
            removeActivityUriPermissionsLocked(historyRecord);
        }
    }

    /* JADX WARN: Multi-variable type inference failed */
    private final boolean destroyActivityLocked(HistoryRecord historyRecord, boolean removeFromApp) {
        EventLog.writeEvent(LOG_AM_DESTROY_ACTIVITY, Integer.valueOf(System.identityHashCode(historyRecord)), Integer.valueOf(historyRecord.task.taskId), historyRecord.shortComponentName);
        boolean removedFromHistory = false;
        cleanUpActivityLocked(historyRecord, false);
        if (historyRecord.app != null) {
            if (removeFromApp) {
                int idx = historyRecord.app.activities.indexOf(historyRecord);
                if (idx >= 0) {
                    historyRecord.app.activities.remove(idx);
                }
                if (historyRecord.persistent) {
                    decPersistentCountLocked(historyRecord.app);
                }
            }
            boolean skipDestroy = false;
            try {
                historyRecord.app.thread.scheduleDestroyActivity(historyRecord, historyRecord.finishing, historyRecord.configChangeFlags);
            } catch (Exception e) {
                if (historyRecord.finishing) {
                    removeActivityFromHistoryLocked(historyRecord);
                    removedFromHistory = true;
                    skipDestroy = true;
                }
            }
            historyRecord.app = null;
            historyRecord.nowVisible = false;
            if (historyRecord.finishing && !skipDestroy) {
                historyRecord.state = ActivityState.DESTROYING;
                Message msg = this.mHandler.obtainMessage(17);
                msg.obj = historyRecord;
                this.mHandler.sendMessageDelayed(msg, 10000L);
            } else {
                historyRecord.state = ActivityState.DESTROYED;
            }
        } else if (historyRecord.finishing) {
            removeActivityFromHistoryLocked(historyRecord);
            removedFromHistory = true;
        } else {
            historyRecord.state = ActivityState.DESTROYED;
        }
        historyRecord.configChangeFlags = 0;
        if (!this.mLRUActivities.remove(historyRecord)) {
            Log.w(TAG, "Activity " + historyRecord + " being finished, but not in LRU list");
        }
        return removedFromHistory;
    }

    private static void removeHistoryRecordsForAppLocked(ArrayList list, ProcessRecord app) {
        int i = list.size();
        while (i > 0) {
            i--;
            HistoryRecord r = (HistoryRecord) list.get(i);
            if (r.app == app) {
                list.remove(i);
            }
        }
    }

    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Type inference failed for: r4v1, types: [android.os.IBinder, com.android.server.am.HistoryRecord] */
    private final void handleAppDiedLocked(ProcessRecord app, boolean restarting) {
        cleanUpApplicationRecordLocked(app, restarting, -1);
        if (!restarting) {
            this.mLRUProcesses.remove(app);
        }
        if (this.mPausingActivity != null && this.mPausingActivity.app == app) {
            this.mPausingActivity = null;
        }
        if (this.mLastPausedActivity != null && this.mLastPausedActivity.app == app) {
            this.mLastPausedActivity = null;
        }
        removeHistoryRecordsForAppLocked(this.mLRUActivities, app);
        removeHistoryRecordsForAppLocked(this.mStoppingActivities, app);
        removeHistoryRecordsForAppLocked(this.mWaitingVisibleActivities, app);
        removeHistoryRecordsForAppLocked(this.mFinishingActivities, app);
        boolean hasVisibleActivities = false;
        int i = this.mHistory.size();
        while (i > 0) {
            i--;
            ?? r4 = (HistoryRecord) this.mHistory.get(i);
            if (r4.app == app) {
                if ((!r4.haveState && !r4.stateNotNeeded) || r4.finishing) {
                    this.mHistory.remove(i);
                    r4.inHistory = false;
                    this.mWindowManager.removeAppToken(r4);
                    removeActivityUriPermissionsLocked(r4);
                } else {
                    if (r4.visible) {
                        hasVisibleActivities = true;
                    }
                    r4.app = null;
                    r4.nowVisible = false;
                    if (!r4.haveState) {
                        r4.icicle = null;
                    }
                }
                cleanUpActivityLocked(r4, true);
                r4.state = ActivityState.STOPPED;
            }
        }
        app.activities.clear();
        if (app.instrumentationClass != null) {
            Log.w(TAG, "Crash of app " + app.processName + " running instrumentation " + app.instrumentationClass);
            Bundle info = new Bundle();
            info.putString("shortMsg", "Process crashed.");
            finishInstrumentationLocked(app, 0, info);
        }
        if (!restarting && !resumeTopActivityLocked(null) && hasVisibleActivities) {
            ensureActivitiesVisibleLocked(null, 0);
        }
    }

    private final int getLRURecordIndexForAppLocked(IApplicationThread thread) {
        IBinder threadBinder = thread.asBinder();
        int count = this.mLRUProcesses.size();
        for (int i = 0; i < count; i++) {
            ProcessRecord rec = this.mLRUProcesses.get(i);
            if (rec.thread != null && rec.thread.asBinder() == threadBinder) {
                return i;
            }
        }
        return -1;
    }

    private final ProcessRecord getRecordForAppLocked(IApplicationThread thread) {
        int appIndex;
        if (thread != null && (appIndex = getLRURecordIndexForAppLocked(thread)) >= 0) {
            return this.mLRUProcesses.get(appIndex);
        }
        return null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void appDiedLocked(ProcessRecord app, int pid, IApplicationThread thread) {
        int[] iArr = this.mProcDeaths;
        iArr[0] = iArr[0] + 1;
        if (app.thread != null && app.thread.asBinder() == thread.asBinder()) {
            Log.i(TAG, "Process " + app.processName + " (pid " + pid + ") has died.");
            EventLog.writeEvent(LOG_AM_PROCESS_DIED, Integer.valueOf(app.pid), app.processName);
            boolean doLowMem = app.instrumentationClass == null;
            handleAppDiedLocked(app, false);
            if (doLowMem) {
                boolean haveBg = false;
                int count = this.mLRUProcesses.size();
                int i = 0;
                while (true) {
                    if (i >= count) {
                        break;
                    }
                    ProcessRecord rec = this.mLRUProcesses.get(i);
                    if (rec.thread == null || rec.setAdj < HIDDEN_APP_MIN_ADJ) {
                        i++;
                    } else {
                        haveBg = true;
                        break;
                    }
                }
                if (!haveBg) {
                    Log.i(TAG, "Low Memory: No more background processes.");
                    EventLog.writeEvent(LOG_AM_LOW_MEMORY, this.mLRUProcesses.size());
                    long now = SystemClock.uptimeMillis();
                    for (int i2 = 0; i2 < count; i2++) {
                        ProcessRecord rec2 = this.mLRUProcesses.get(i2);
                        if (rec2.thread != null && rec2.lastLowMemory + 60000 <= now) {
                            if (rec2.setAdj <= this.VISIBLE_APP_ADJ) {
                                rec2.lastRequestedGc = 0L;
                            } else {
                                rec2.lastRequestedGc = rec2.lastLowMemory;
                            }
                            rec2.reportLowMemory = true;
                            rec2.lastLowMemory = now;
                            this.mProcessesToGc.remove(rec2);
                            addProcessToGcListLocked(rec2);
                        }
                    }
                    scheduleAppGcsLocked();
                    return;
                }
                return;
            }
            return;
        }
        Log.d(TAG, "Received spurious death notification for thread " + thread.asBinder());
    }

    final String readFile(String filename) {
        try {
            FileInputStream fs = new FileInputStream(filename);
            byte[] inp = new byte[8192];
            int size = fs.read(inp);
            fs.close();
            return new String(inp, 0, 0, size);
        } catch (IOException e) {
            return "";
        }
    }

    final void appNotRespondingLocked(ProcessRecord app, HistoryRecord activity, HistoryRecord reportedActivity, String annotation) {
        String processInfo;
        int i;
        int i2;
        if (!app.notResponding && !app.crashing) {
            EventLog.writeEvent(LOG_ANR, Integer.valueOf(app.pid), app.processName, annotation);
            boolean isSecure = "1".equals(SystemProperties.get(SYSTEM_SECURE, "0"));
            if (isSecure && !app.isInterestingToUserLocked() && Process.myPid() != app.pid) {
                Process.killProcess(app.pid);
                return;
            }
            updateCpuStatsNow();
            synchronized (this.mProcessStatsThread) {
                processInfo = this.mProcessStats.printCurrentState();
            }
            StringBuilder info = this.mStringBuilder;
            info.setLength(0);
            info.append("ANR in process: ");
            info.append(app.processName);
            if (reportedActivity != null && reportedActivity.app != null) {
                info.append(" (last in ");
                info.append(reportedActivity.app.processName);
                info.append(")");
            }
            if (annotation != null) {
                info.append("\nAnnotation: ");
                info.append(annotation);
            }
            info.append("\nCPU usage:\n");
            info.append(processInfo);
            Log.i(TAG, info.toString());
            boolean fileDump = prepareTraceFile(true);
            if (!fileDump) {
                Process.sendSignal(app.pid, 3);
            } else {
                synchronized (this) {
                    int[] imppids = new int[3];
                    imppids[0] = app.pid;
                    int i3 = 0 + 1;
                    if (reportedActivity != null && reportedActivity.app != null && reportedActivity.app.thread != null && reportedActivity.app.pid != app.pid) {
                        imppids[i3] = reportedActivity.app.pid;
                        i3++;
                    }
                    imppids[i3] = Process.myPid();
                    i = 0;
                    while (i < imppids.length && imppids[i] != 0) {
                        Process.sendSignal(imppids[i], 3);
                        synchronized (this) {
                            try {
                                wait(200L);
                            } catch (InterruptedException e) {
                            }
                        }
                    }
                    for (i2 = this.mLRUProcesses.size() - 1; i2 >= 0; i2--) {
                        ProcessRecord r = this.mLRUProcesses.get(i2);
                        boolean done = false;
                        int j = 0;
                        while (true) {
                            if (j >= imppids.length || imppids[j] == 0) {
                                break;
                            }
                            if (imppids[j] != r.pid) {
                                j++;
                            } else {
                                done = true;
                                break;
                            }
                        }
                        if (!done && r.thread != null) {
                            Process.sendSignal(r.pid, 3);
                            synchronized (this) {
                                try {
                                    wait(200L);
                                } catch (InterruptedException e2) {
                                }
                            }
                        }
                    }
                }
            }
            if (this.mController != null) {
                try {
                    int res = this.mController.appNotResponding(app.processName, app.pid, info.toString());
                    if (res != 0 && res < 0) {
                        try {
                            wait(2000L);
                        } catch (InterruptedException e3) {
                        }
                        Process.killProcess(app.pid);
                        return;
                    }
                } catch (RemoteException e4) {
                    this.mController = null;
                }
            }
            makeAppNotRespondingLocked(app, activity != null ? activity.shortComponentName : null, annotation != null ? "ANR " + annotation : "ANR", info.toString(), null);
            Message msg = Message.obtain();
            HashMap map = new HashMap();
            msg.what = 2;
            msg.obj = map;
            map.put("app", app);
            if (activity != null) {
                map.put("activity", activity);
            }
            this.mHandler.sendMessage(msg);
            return;
        }
        return;
        i++;
    }

    public static boolean prepareTraceFile(boolean removeExisting) {
        String tracesPath = SystemProperties.get("dalvik.vm.stack-trace-file", (String) null);
        boolean fileReady = false;
        if (TextUtils.isEmpty(tracesPath)) {
            return false;
        }
        File f = new File(tracesPath);
        if (!f.exists()) {
            File dir = f.getParentFile();
            if (!dir.exists()) {
                fileReady = dir.mkdirs();
                FileUtils.setPermissions(dir.getAbsolutePath(), 505, -1, -1);
            } else if (dir.isDirectory()) {
                fileReady = true;
            }
        } else if (removeExisting) {
            Log.i(TAG, "Removing old ANR trace file from " + tracesPath);
            fileReady = f.delete();
        }
        if (removeExisting) {
            try {
                f.createNewFile();
                FileUtils.setPermissions(f.getAbsolutePath(), 510, -1, -1);
                return true;
            } catch (IOException e) {
                Log.w(TAG, "Unable to make ANR traces file", e);
                return fileReady;
            }
        }
        return fileReady;
    }

    private final void decPersistentCountLocked(ProcessRecord app) {
        app.persistentActivities--;
        if (app.persistentActivities <= 0 && !app.persistent) {
            updateOomAdjLocked();
        }
    }

    public void setPersistent(IBinder token, boolean isPersistent) {
        if (checkCallingPermission("android.permission.PERSISTENT_ACTIVITY") != 0) {
            String msg = "Permission Denial: setPersistent() from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid() + " requires android.permission.PERSISTENT_ACTIVITY";
            Log.w(TAG, msg);
            throw new SecurityException(msg);
        }
        synchronized (this) {
            int index = indexOfTokenLocked(token);
            if (index >= 0) {
                HistoryRecord r = (HistoryRecord) this.mHistory.get(index);
                ProcessRecord app = r.app;
                if (isPersistent) {
                    if (!r.persistent) {
                        r.persistent = true;
                        app.persistentActivities++;
                        if (app.persistentActivities <= 1) {
                            if (!app.persistent) {
                                long origId = Binder.clearCallingIdentity();
                                updateOomAdjLocked();
                                Binder.restoreCallingIdentity(origId);
                            }
                        }
                    }
                } else if (r.persistent) {
                    r.persistent = false;
                    long origId2 = Binder.clearCallingIdentity();
                    decPersistentCountLocked(app);
                    Binder.restoreCallingIdentity(origId2);
                }
            }
        }
    }

    public boolean clearApplicationUserData(String packageName, IPackageDataObserver observer) {
        int uid = Binder.getCallingUid();
        int pid = Binder.getCallingPid();
        long callingId = Binder.clearCallingIdentity();
        try {
            IPackageManager pm = ActivityThread.getPackageManager();
            int pkgUid = -1;
            synchronized (this) {
                try {
                    pkgUid = pm.getPackageUid(packageName);
                } catch (RemoteException e) {
                }
                if (pkgUid == -1) {
                    Log.w(TAG, "Invalid packageName:" + packageName);
                    return false;
                }
                if (uid == pkgUid || checkComponentPermission("android.permission.CLEAR_APP_USER_DATA", pid, uid, -1) == 0) {
                    restartPackageLocked(packageName, pkgUid);
                    try {
                        pm.clearApplicationUserData(packageName, observer);
                        Intent intent = new Intent("android.intent.action.PACKAGE_DATA_CLEARED", Uri.fromParts("package", packageName, null));
                        intent.putExtra("android.intent.extra.UID", pkgUid);
                        broadcastIntentLocked(null, null, intent, null, null, 0, null, null, null, false, false, this.MY_PID, 1000);
                    } catch (RemoteException e2) {
                    }
                    Binder.restoreCallingIdentity(callingId);
                    return true;
                }
                throw new SecurityException(pid + " does not have permission:android.permission.CLEAR_APP_USER_DATA to clear datafor process:" + packageName);
            }
        } finally {
            Binder.restoreCallingIdentity(callingId);
        }
    }

    public void restartPackage(String packageName) {
        if (checkCallingPermission("android.permission.RESTART_PACKAGES") != 0) {
            String msg = "Permission Denial: restartPackage() from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid() + " requires android.permission.RESTART_PACKAGES";
            Log.w(TAG, msg);
            throw new SecurityException(msg);
        }
        long callingId = Binder.clearCallingIdentity();
        try {
            IPackageManager pm = ActivityThread.getPackageManager();
            int pkgUid = -1;
            synchronized (this) {
                try {
                    pkgUid = pm.getPackageUid(packageName);
                } catch (RemoteException e) {
                }
                if (pkgUid == -1) {
                    Log.w(TAG, "Invalid packageName: " + packageName);
                } else {
                    restartPackageLocked(packageName, pkgUid);
                }
            }
        } finally {
            Binder.restoreCallingIdentity(callingId);
        }
    }

    public void killApplicationWithUid(String pkg, int uid) {
        if (pkg != null) {
            if (uid < 0) {
                Log.w(TAG, "Invalid uid specified for pkg : " + pkg);
                return;
            }
            int callerUid = Binder.getCallingUid();
            if (callerUid == 1000) {
                Message msg = this.mHandler.obtainMessage(KILL_APPLICATION_MSG);
                msg.arg1 = uid;
                msg.arg2 = 0;
                msg.obj = pkg;
                this.mHandler.sendMessage(msg);
                return;
            }
            throw new SecurityException(callerUid + " cannot kill pkg: " + pkg);
        }
    }

    public void closeSystemDialogs(String reason) {
        Intent intent = new Intent("android.intent.action.CLOSE_SYSTEM_DIALOGS");
        if (reason != null) {
            intent.putExtra("reason", reason);
        }
        int uid = Binder.getCallingUid();
        long origId = Binder.clearCallingIdentity();
        synchronized (this) {
            int i = this.mWatchers.beginBroadcast();
            while (i > 0) {
                i--;
                IActivityWatcher w = this.mWatchers.getBroadcastItem(i);
                if (w != null) {
                    try {
                        w.closingSystemDialogs(reason);
                    } catch (RemoteException e) {
                    }
                }
            }
            this.mWatchers.finishBroadcast();
            broadcastIntentLocked(null, null, intent, null, null, 0, null, null, null, false, false, -1, uid);
        }
        Binder.restoreCallingIdentity(origId);
    }

    private void restartPackageLocked(String packageName, int uid) {
        uninstallPackageLocked(packageName, uid, false);
        Intent intent = new Intent("android.intent.action.PACKAGE_RESTARTED", Uri.fromParts("package", packageName, null));
        intent.putExtra("android.intent.extra.UID", uid);
        broadcastIntentLocked(null, null, intent, null, null, 0, null, null, null, false, false, this.MY_PID, 1000);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void uninstallPackageLocked(String name, int uid, boolean callerWillRestart) {
        Log.d(TAG, "Uninstalling process " + name);
        String procNamePrefix = name + ":";
        if (uid < 0) {
            try {
                uid = ActivityThread.getPackageManager().getPackageUid(name);
            } catch (RemoteException e) {
            }
        }
        Iterator<SparseArray<Long>> badApps = this.mProcessCrashTimes.getMap().values().iterator();
        while (badApps.hasNext()) {
            SparseArray<Long> ba = badApps.next();
            if (ba.get(uid) != null) {
                badApps.remove();
            }
        }
        ArrayList<ProcessRecord> procs = new ArrayList<>();
        for (SparseArray<ProcessRecord> apps : this.mProcessNames.getMap().values()) {
            int NA = apps.size();
            for (int ia = 0; ia < NA; ia++) {
                ProcessRecord app = apps.valueAt(ia);
                if (app.removed) {
                    procs.add(app);
                } else if ((uid > 0 && uid != 1000 && app.info.uid == uid) || app.processName.equals(name) || app.processName.startsWith(procNamePrefix)) {
                    app.removed = true;
                    procs.add(app);
                }
            }
        }
        int N = procs.size();
        for (int i = 0; i < N; i++) {
            removeProcessLocked(procs.get(i), callerWillRestart);
        }
        for (int i2 = this.mHistory.size() - 1; i2 >= 0; i2--) {
            HistoryRecord r = (HistoryRecord) this.mHistory.get(i2);
            if (r.packageName.equals(name)) {
                Log.d(TAG, "  Force finishing activity " + r.intent.getComponent().flattenToShortString());
                if (r.app != null) {
                    r.app.removed = true;
                }
                r.app = null;
                finishActivityLocked(r, i2, 0, null, "uninstall");
            }
        }
        ArrayList<ServiceRecord> services = new ArrayList<>();
        for (ServiceRecord service : this.mServices.values()) {
            if (service.packageName.equals(name)) {
                if (service.app != null) {
                    service.app.removed = true;
                }
                service.app = null;
                services.add(service);
            }
        }
        int N2 = services.size();
        for (int i3 = 0; i3 < N2; i3++) {
            bringDownServiceLocked(services.get(i3), true);
        }
        resumeTopActivityLocked(null);
    }

    private final boolean removeProcessLocked(ProcessRecord app, boolean callerWillRestart) {
        String name = app.processName;
        int uid = app.info.uid;
        Log.d(TAG, "Force removing process " + app + " (" + name + "/" + uid + ")");
        this.mProcessNames.remove(name, uid);
        if (app.pid > 0 && app.pid != this.MY_PID) {
            int pid = app.pid;
            synchronized (this.mPidsSelfLocked) {
                this.mPidsSelfLocked.remove(pid);
                this.mHandler.removeMessages(20, app);
            }
            handleAppDiedLocked(app, true);
            this.mLRUProcesses.remove(app);
            Process.killProcess(pid);
            if (!app.persistent) {
                return false;
            }
            if (!callerWillRestart) {
                addAppLocked(app.info);
                return false;
            }
            return true;
        }
        this.mRemovedProcesses.add(app);
        return false;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void processStartTimedOutLocked(ProcessRecord app) {
        int pid = app.pid;
        boolean gone = false;
        synchronized (this.mPidsSelfLocked) {
            ProcessRecord knownApp = this.mPidsSelfLocked.get(pid);
            if (knownApp != null && knownApp.thread == null) {
                this.mPidsSelfLocked.remove(pid);
                gone = true;
            }
        }
        if (gone) {
            Log.w(TAG, "Process " + app + " failed to attach");
            this.mProcessNames.remove(app.processName, app.info.uid);
            Process.killProcess(pid);
            if (this.mPendingBroadcast != null && this.mPendingBroadcast.curApp.pid == pid) {
                Log.w(TAG, "Unattached app died before broadcast acknowledged, skipping");
                this.mPendingBroadcast = null;
                scheduleBroadcastsLocked();
            }
            if (this.mBackupTarget != null && this.mBackupTarget.app.pid == pid) {
                Log.w(TAG, "Unattached app died before backup, skipping");
                try {
                    IBackupManager bm = IBackupManager.Stub.asInterface(ServiceManager.getService("backup"));
                    bm.agentDisconnected(app.info.packageName);
                    return;
                } catch (RemoteException e) {
                    return;
                }
            }
            return;
        }
        Log.w(TAG, "Spurious process start timeout - pid not known for " + app);
    }

    private final boolean attachApplicationLocked(IApplicationThread thread, int pid) {
        ProcessRecord app;
        if (pid != this.MY_PID && pid >= 0) {
            synchronized (this.mPidsSelfLocked) {
                app = this.mPidsSelfLocked.get(pid);
            }
        } else if (this.mStartingProcesses.size() > 0) {
            app = this.mStartingProcesses.remove(0);
            app.setPid(pid);
        } else {
            app = null;
        }
        if (app == null) {
            Log.w(TAG, "No pending application record for pid " + pid + " (IApplicationThread " + thread + "); dropping process");
            EventLog.writeEvent(LOG_AM_DROP_PROCESS, pid);
            if (pid > 0 && pid != this.MY_PID) {
                Process.killProcess(pid);
            } else {
                try {
                    thread.scheduleExit();
                } catch (Exception e) {
                }
            }
            return false;
        }
        if (app.thread != null) {
            handleAppDiedLocked(app, true);
        }
        String processName = app.processName;
        try {
            thread.asBinder().linkToDeath(new AppDeathRecipient(app, pid, thread), 0);
            EventLog.writeEvent(LOG_AM_PROCESS_BOUND, Integer.valueOf(app.pid), app.processName);
            app.thread = thread;
            app.setAdj = -100;
            app.curAdj = -100;
            app.setSchedGroup = 0;
            app.curSchedGroup = 0;
            app.forcingToForeground = null;
            app.foregroundServices = false;
            app.debugging = false;
            this.mHandler.removeMessages(20, app);
            List providers = generateApplicationProvidersLocked(app);
            int testMode = 0;
            try {
                if (this.mDebugApp != null && this.mDebugApp.equals(processName)) {
                    testMode = this.mWaitForDebugger ? 2 : 1;
                    app.debugging = true;
                    if (this.mDebugTransient) {
                        this.mDebugApp = this.mOrigDebugApp;
                        this.mWaitForDebugger = this.mOrigWaitForDebugger;
                    }
                }
                boolean isRestrictedBackupMode = false;
                if (this.mBackupTarget != null && this.mBackupAppName.equals(processName)) {
                    isRestrictedBackupMode = this.mBackupTarget.backupMode == 2 || this.mBackupTarget.backupMode == 1;
                }
                ensurePackageDexOpt(app.instrumentationInfo != null ? app.instrumentationInfo.packageName : app.info.packageName);
                if (app.instrumentationClass != null) {
                    ensurePackageDexOpt(app.instrumentationClass.getPackageName());
                }
                thread.bindApplication(processName, app.instrumentationInfo != null ? app.instrumentationInfo : app.info, providers, app.instrumentationClass, app.instrumentationProfileFile, app.instrumentationArguments, app.instrumentationWatcher, testMode, isRestrictedBackupMode, this.mConfiguration, getCommonServicesLocked());
                updateLRUListLocked(app, false);
                long uptimeMillis = SystemClock.uptimeMillis();
                app.lastLowMemory = uptimeMillis;
                app.lastRequestedGc = uptimeMillis;
                this.mPersistentStartingProcesses.remove(app);
                this.mProcessesOnHold.remove(app);
                boolean badApp = false;
                boolean didSomething = false;
                HistoryRecord hr = topRunningActivityLocked(null);
                if (hr != null) {
                    if (hr.app == null && app.info.uid == hr.info.applicationInfo.uid && processName.equals(hr.processName)) {
                        try {
                            if (realStartActivityLocked(hr, app, true, true)) {
                                didSomething = true;
                            }
                        } catch (Exception e2) {
                            Log.w(TAG, "Exception in new application when starting activity " + hr.intent.getComponent().flattenToShortString(), e2);
                            badApp = true;
                        }
                    } else {
                        ensureActivitiesVisibleLocked(hr, null, processName, 0);
                    }
                }
                if (!badApp && this.mPendingServices.size() > 0) {
                    ServiceRecord sr = null;
                    int i = 0;
                    while (i < this.mPendingServices.size()) {
                        try {
                            sr = this.mPendingServices.get(i);
                            if (app.info.uid == sr.appInfo.uid && processName.equals(sr.processName)) {
                                this.mPendingServices.remove(i);
                                i--;
                                realStartServiceLocked(sr, app);
                                didSomething = true;
                            }
                            i++;
                        } catch (Exception e3) {
                            Log.w(TAG, "Exception in new application when starting service " + sr.shortName, e3);
                            badApp = true;
                        }
                    }
                }
                BroadcastRecord br = this.mPendingBroadcast;
                if (!badApp && br != null && br.curApp == app) {
                    try {
                        this.mPendingBroadcast = null;
                        processCurBroadcastLocked(br, app);
                        didSomething = true;
                    } catch (Exception e4) {
                        Log.w(TAG, "Exception in new application when starting receiver " + br.curComponent.flattenToShortString(), e4);
                        badApp = true;
                        logBroadcastReceiverDiscard(br);
                        finishReceiverLocked(br.receiver, br.resultCode, br.resultData, br.resultExtras, br.resultAbort, true);
                        scheduleBroadcastsLocked();
                    }
                }
                if (!badApp && this.mBackupTarget != null && this.mBackupTarget.appInfo.uid == app.info.uid) {
                    Log.v(TAG, "New app is backup target, launching agent for " + app);
                    ensurePackageDexOpt(this.mBackupTarget.appInfo.packageName);
                    try {
                        thread.scheduleCreateBackupAgent(this.mBackupTarget.appInfo, this.mBackupTarget.backupMode);
                    } catch (Exception e5) {
                        Log.w(TAG, "Exception scheduling backup agent creation: ");
                        e5.printStackTrace();
                    }
                }
                if (badApp) {
                    handleAppDiedLocked(app, false);
                    return false;
                }
                if (!didSomething) {
                    updateOomAdjLocked();
                }
                return true;
            } catch (Exception e6) {
                Log.w(TAG, "Exception thrown during bind!", e6);
                app.resetPackageList();
                startProcessLocked(app, "bind fail", processName);
                return false;
            }
        } catch (RemoteException e7) {
            app.resetPackageList();
            startProcessLocked(app, "link fail", processName);
            return false;
        }
    }

    public final void attachApplication(IApplicationThread thread) {
        synchronized (this) {
            int callingPid = Binder.getCallingPid();
            long origId = Binder.clearCallingIdentity();
            attachApplicationLocked(thread, callingPid);
            Binder.restoreCallingIdentity(origId);
        }
    }

    public final void activityIdle(IBinder token) {
        long origId = Binder.clearCallingIdentity();
        activityIdleInternal(token, false);
        Binder.restoreCallingIdentity(origId);
    }

    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Type inference failed for: r3v1, types: [android.os.IBinder, com.android.server.am.HistoryRecord, java.lang.Object] */
    final ArrayList<HistoryRecord> processStoppingActivitiesLocked(boolean remove) {
        int N = this.mStoppingActivities.size();
        if (N <= 0) {
            return null;
        }
        ArrayList arrayList = null;
        boolean nowVisible = (this.mResumedActivity == null || !this.mResumedActivity.nowVisible || this.mResumedActivity.waitingVisible) ? false : true;
        int i = 0;
        while (i < N) {
            HistoryRecord historyRecord = this.mStoppingActivities.get(i);
            if (historyRecord.waitingVisible && nowVisible) {
                this.mWaitingVisibleActivities.remove(historyRecord);
                historyRecord.waitingVisible = false;
                if (historyRecord.finishing) {
                    this.mWindowManager.setAppVisibility(historyRecord, false);
                }
            }
            if (!historyRecord.waitingVisible && remove) {
                if (arrayList == null) {
                    arrayList = new ArrayList();
                }
                arrayList.add(historyRecord);
                this.mStoppingActivities.remove(i);
                N--;
                i--;
            }
            i++;
        }
        return arrayList;
    }

    void enableScreenAfterBoot() {
        this.mWindowManager.enableScreenAfterBoot();
    }

    final void activityIdleInternal(IBinder token, boolean fromTimeout) {
        ArrayList<HistoryRecord> finishes = null;
        ArrayList<HistoryRecord> thumbnails = null;
        IApplicationThread sendThumbnail = null;
        boolean enableScreen = false;
        synchronized (this) {
            try {
                if (token != null) {
                    this.mHandler.removeMessages(IDLE_TIMEOUT_MSG, token);
                }
                int index = indexOfTokenLocked(token);
                if (index >= 0) {
                    HistoryRecord r = (HistoryRecord) this.mHistory.get(index);
                    if (this.mResumedActivity == r && this.mLaunchingActivity.isHeld()) {
                        this.mHandler.removeMessages(16);
                        this.mLaunchingActivity.release();
                    }
                    r.idle = true;
                    scheduleAppGcsLocked();
                    if (r.thumbnailNeeded && r.app != null && r.app.thread != null) {
                        sendThumbnail = r.app.thread;
                        r.thumbnailNeeded = false;
                    }
                    ensureActivitiesVisibleLocked(null, 0);
                    if (!this.mBooted && !fromTimeout) {
                        this.mBooted = true;
                        enableScreen = true;
                    }
                }
                ArrayList<HistoryRecord> stops = processStoppingActivitiesLocked(true);
                int NS = stops != null ? stops.size() : 0;
                int NF = this.mFinishingActivities.size();
                if (NF > 0) {
                    ArrayList<HistoryRecord> finishes2 = new ArrayList<>(this.mFinishingActivities);
                    try {
                        this.mFinishingActivities.clear();
                        finishes = finishes2;
                    } catch (Throwable th) {
                        th = th;
                        throw th;
                    }
                }
                int NT = this.mCancelledThumbnails.size();
                if (NT > 0) {
                    ArrayList<HistoryRecord> thumbnails2 = new ArrayList<>(this.mCancelledThumbnails);
                    try {
                        this.mCancelledThumbnails.clear();
                        thumbnails = thumbnails2;
                    } catch (Throwable th2) {
                        th = th2;
                        throw th;
                    }
                }
                boolean booting = this.mBooting;
                this.mBooting = false;
                if (sendThumbnail != null) {
                    try {
                        sendThumbnail.requestThumbnail(token);
                    } catch (Exception e) {
                        Log.w(TAG, "Exception thrown when requesting thumbnail", e);
                        sendPendingThumbnail(null, token, null, null, true);
                    }
                }
                for (int i = 0; i < NS; i++) {
                    HistoryRecord r2 = stops.get(i);
                    synchronized (this) {
                        if (r2.finishing) {
                            finishCurrentActivityLocked(r2, 0);
                        } else {
                            stopActivityLocked(r2);
                        }
                    }
                }
                for (int i2 = 0; i2 < NF; i2++) {
                    HistoryRecord r3 = finishes.get(i2);
                    synchronized (this) {
                        destroyActivityLocked(r3, true);
                    }
                }
                for (int i3 = 0; i3 < NT; i3++) {
                    HistoryRecord r4 = thumbnails.get(i3);
                    sendPendingThumbnail(r4, null, null, null, true);
                }
                if (booting) {
                    int NP = this.mProcessesOnHold.size();
                    if (NP > 0) {
                        ArrayList<ProcessRecord> procs = new ArrayList<>(this.mProcessesOnHold);
                        for (int ip = 0; ip < NP; ip++) {
                            startProcessLocked(procs.get(ip), "on-hold", null);
                        }
                    }
                    if (this.mFactoryTest != 1) {
                        synchronized (this) {
                            broadcastIntentLocked(null, null, new Intent("android.intent.action.BOOT_COMPLETED", (Uri) null), null, null, 0, null, null, "android.permission.RECEIVE_BOOT_COMPLETED", false, false, this.MY_PID, 1000);
                        }
                    }
                }
                trimApplications();
                if (enableScreen) {
                    EventLog.writeEvent(LOG_BOOT_PROGRESS_ENABLE_SCREEN, SystemClock.uptimeMillis());
                    enableScreenAfterBoot();
                }
            } catch (Throwable th3) {
                th = th3;
            }
        }
    }

    final void ensureScreenEnabled() {
        boolean enableScreen;
        synchronized (this) {
            enableScreen = !this.mBooted;
            this.mBooted = true;
        }
        if (enableScreen) {
            EventLog.writeEvent(LOG_BOOT_PROGRESS_ENABLE_SCREEN, SystemClock.uptimeMillis());
            enableScreenAfterBoot();
        }
    }

    public final void activityPaused(IBinder token, Bundle icicle) {
        if (icicle != null && icicle.hasFileDescriptors()) {
            throw new IllegalArgumentException("File descriptors passed in Bundle");
        }
        long origId = Binder.clearCallingIdentity();
        activityPaused(token, icicle, false);
        Binder.restoreCallingIdentity(origId);
    }

    final void activityPaused(IBinder token, Bundle icicle, boolean timeout) {
        synchronized (this) {
            int index = indexOfTokenLocked(token);
            if (index >= 0) {
                HistoryRecord r = (HistoryRecord) this.mHistory.get(index);
                if (!timeout) {
                    r.icicle = icicle;
                    r.haveState = true;
                }
                this.mHandler.removeMessages(PAUSE_TIMEOUT_MSG, r);
                if (this.mPausingActivity == r) {
                    r.state = ActivityState.PAUSED;
                    completePauseLocked();
                } else {
                    Object[] objArr = new Object[3];
                    objArr[0] = Integer.valueOf(System.identityHashCode(r));
                    objArr[1] = r.shortComponentName;
                    objArr[2] = this.mPausingActivity != null ? this.mPausingActivity.shortComponentName : "(none)";
                    EventLog.writeEvent(LOG_AM_FAILED_TO_PAUSE_ACTIVITY, objArr);
                }
            }
        }
    }

    public final void activityStopped(IBinder token, Bitmap thumbnail, CharSequence description) {
        HistoryRecord r = null;
        long origId = Binder.clearCallingIdentity();
        synchronized (this) {
            int index = indexOfTokenLocked(token);
            if (index >= 0) {
                r = (HistoryRecord) this.mHistory.get(index);
                r.thumbnail = thumbnail;
                r.description = description;
                r.stopped = true;
                r.state = ActivityState.STOPPED;
                if (!r.finishing && r.configDestroy) {
                    destroyActivityLocked(r, true);
                    resumeTopActivityLocked(null);
                }
            }
        }
        if (r != null) {
            sendPendingThumbnail(r, null, null, null, false);
        }
        trimApplications();
        Binder.restoreCallingIdentity(origId);
    }

    public final void activityDestroyed(IBinder token) {
        synchronized (this) {
            this.mHandler.removeMessages(17, token);
            int index = indexOfTokenLocked(token);
            if (index >= 0) {
                HistoryRecord r = (HistoryRecord) this.mHistory.get(index);
                if (r.state == ActivityState.DESTROYING) {
                    long origId = Binder.clearCallingIdentity();
                    removeActivityFromHistoryLocked(r);
                    Binder.restoreCallingIdentity(origId);
                }
            }
        }
    }

    public String getCallingPackage(IBinder token) {
        String str;
        synchronized (this) {
            HistoryRecord r = getCallingRecordLocked(token);
            str = (r == null || r.app == null) ? null : r.app.processName;
        }
        return str;
    }

    public ComponentName getCallingActivity(IBinder token) {
        ComponentName component;
        synchronized (this) {
            HistoryRecord r = getCallingRecordLocked(token);
            component = r != null ? r.intent.getComponent() : null;
        }
        return component;
    }

    private HistoryRecord getCallingRecordLocked(IBinder token) {
        HistoryRecord r;
        int index = indexOfTokenLocked(token);
        if (index < 0 || (r = (HistoryRecord) this.mHistory.get(index)) == null) {
            return null;
        }
        return r.resultTo;
    }

    public ComponentName getActivityClassForToken(IBinder token) {
        ComponentName componentName;
        synchronized (this) {
            int index = indexOfTokenLocked(token);
            if (index >= 0) {
                HistoryRecord r = (HistoryRecord) this.mHistory.get(index);
                componentName = r.intent.getComponent();
            } else {
                componentName = null;
            }
        }
        return componentName;
    }

    public String getPackageForToken(IBinder token) {
        String str;
        synchronized (this) {
            int index = indexOfTokenLocked(token);
            if (index >= 0) {
                HistoryRecord r = (HistoryRecord) this.mHistory.get(index);
                str = r.packageName;
            } else {
                str = null;
            }
        }
        return str;
    }

    public IIntentSender getIntentSender(int type, String packageName, IBinder token, String resultWho, int requestCode, Intent intent, String resolvedType, int flags) {
        int uid;
        if (intent != null && intent.hasFileDescriptors()) {
            throw new IllegalArgumentException("File descriptors passed in Intent");
        }
        synchronized (this) {
            int callingUid = Binder.getCallingUid();
            if (callingUid != 0 && callingUid != 1000) {
                try {
                    if (Process.supportsProcesses() && (uid = ActivityThread.getPackageManager().getPackageUid(packageName)) != Binder.getCallingUid()) {
                        String msg = "Permission Denial: getIntentSender() from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid() + ", (need uid=" + uid + ") is not allowed to send as package " + packageName;
                        Log.w(TAG, msg);
                        throw new SecurityException(msg);
                    }
                } catch (RemoteException e) {
                    throw new SecurityException(e);
                }
            }
            HistoryRecord activity = null;
            if (type == 3) {
                int index = indexOfTokenLocked(token);
                if (index < 0) {
                    return null;
                }
                activity = (HistoryRecord) this.mHistory.get(index);
                if (activity.finishing) {
                    return null;
                }
            }
            boolean noCreate = (536870912 & flags) != 0;
            boolean cancelCurrent = (268435456 & flags) != 0;
            boolean updateCurrent = (134217728 & flags) != 0;
            PendingIntentRecord.Key key = new PendingIntentRecord.Key(type, packageName, activity, resultWho, requestCode, intent, resolvedType, flags & (-939524097));
            WeakReference<PendingIntentRecord> ref = this.mIntentSenderRecords.get(key);
            PendingIntentRecord rec = ref != null ? ref.get() : null;
            if (rec != null) {
                if (!cancelCurrent) {
                    if (updateCurrent) {
                        rec.key.requestIntent.replaceExtras(intent);
                    }
                    return rec;
                }
                rec.canceled = true;
                this.mIntentSenderRecords.remove(key);
            }
            if (noCreate) {
                return rec;
            }
            PendingIntentRecord rec2 = new PendingIntentRecord(this, key, callingUid);
            this.mIntentSenderRecords.put(key, rec2.ref);
            if (type == 3) {
                if (activity.pendingResults == null) {
                    activity.pendingResults = new HashSet<>();
                }
                activity.pendingResults.add(rec2.ref);
            }
            return rec2;
        }
    }

    public void cancelIntentSender(IIntentSender sender) {
        if (sender instanceof PendingIntentRecord) {
            synchronized (this) {
                PendingIntentRecord rec = (PendingIntentRecord) sender;
                try {
                    int uid = ActivityThread.getPackageManager().getPackageUid(rec.key.packageName);
                    if (uid != Binder.getCallingUid()) {
                        String msg = "Permission Denial: cancelIntentSender() from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid() + " is not allowed to cancel packges " + rec.key.packageName;
                        Log.w(TAG, msg);
                        throw new SecurityException(msg);
                    }
                    cancelIntentSenderLocked(rec, true);
                } catch (RemoteException e) {
                    throw new SecurityException(e);
                }
            }
        }
    }

    void cancelIntentSenderLocked(PendingIntentRecord rec, boolean cleanActivity) {
        rec.canceled = true;
        this.mIntentSenderRecords.remove(rec.key);
        if (cleanActivity && rec.key.activity != null) {
            rec.key.activity.pendingResults.remove(rec.ref);
        }
    }

    public String getPackageForIntentSender(IIntentSender pendingResult) {
        String str;
        if (!(pendingResult instanceof PendingIntentRecord)) {
            return null;
        }
        synchronized (this) {
            try {
                PendingIntentRecord res = (PendingIntentRecord) pendingResult;
                str = res.key.packageName;
            } catch (ClassCastException e) {
                str = null;
            }
        }
        return str;
    }

    public void setProcessLimit(int max) {
        enforceCallingPermission("android.permission.SET_PROCESS_LIMIT", "setProcessLimit()");
        this.mProcessLimit = max;
    }

    public int getProcessLimit() {
        return this.mProcessLimit;
    }

    void foregroundTokenDied(ForegroundToken token) {
        synchronized (this) {
            synchronized (this.mPidsSelfLocked) {
                ForegroundToken cur = this.mForegroundProcesses.get(token.pid);
                if (cur == token) {
                    this.mForegroundProcesses.remove(token.pid);
                    ProcessRecord pr = this.mPidsSelfLocked.get(token.pid);
                    if (pr != null) {
                        pr.forcingToForeground = null;
                        pr.foregroundServices = false;
                        updateOomAdjLocked();
                    }
                }
            }
        }
    }

    public void setProcessForeground(IBinder token, int pid, boolean isForeground) {
        enforceCallingPermission("android.permission.SET_PROCESS_LIMIT", "setProcessForeground()");
        synchronized (this) {
            boolean changed = false;
            synchronized (this.mPidsSelfLocked) {
                ProcessRecord pr = this.mPidsSelfLocked.get(pid);
                if (pr == null) {
                    Log.w(TAG, "setProcessForeground called on unknown pid: " + pid);
                    return;
                }
                ForegroundToken oldToken = this.mForegroundProcesses.get(pid);
                if (oldToken != null) {
                    oldToken.token.unlinkToDeath(oldToken, 0);
                    this.mForegroundProcesses.remove(pid);
                    pr.forcingToForeground = null;
                    changed = true;
                }
                if (isForeground && token != null) {
                    ForegroundToken newToken = new ForegroundToken() { // from class: com.android.server.am.ActivityManagerService.4
                        @Override // android.os.IBinder.DeathRecipient
                        public void binderDied() {
                            ActivityManagerService.this.foregroundTokenDied(this);
                        }
                    };
                    newToken.pid = pid;
                    newToken.token = token;
                    try {
                        token.linkToDeath(newToken, 0);
                        this.mForegroundProcesses.put(pid, newToken);
                        pr.forcingToForeground = token;
                        changed = true;
                    } catch (RemoteException e) {
                    }
                }
                if (changed) {
                    updateOomAdjLocked();
                }
            }
        }
    }

    static class PermissionController extends IPermissionController.Stub {
        ActivityManagerService mActivityManagerService;

        PermissionController(ActivityManagerService activityManagerService) {
            this.mActivityManagerService = activityManagerService;
        }

        public boolean checkPermission(String permission, int pid, int uid) {
            return this.mActivityManagerService.checkPermission(permission, pid, uid) == 0;
        }
    }

    int checkComponentPermission(String permission, int pid, int uid, int reqUid) {
        Identity tlsIdentity = sCallerIdentity.get();
        if (tlsIdentity != null) {
            Log.d(TAG, "checkComponentPermission() adjusting {pid,uid} to {" + tlsIdentity.pid + "," + tlsIdentity.uid + "}");
            uid = tlsIdentity.uid;
            pid = tlsIdentity.pid;
        }
        if (uid == 0 || uid == 1000 || pid == this.MY_PID || !Process.supportsProcesses()) {
            return 0;
        }
        if (reqUid >= 0 && uid != reqUid) {
            return -1;
        }
        if (permission == null) {
            return 0;
        }
        try {
            return ActivityThread.getPackageManager().checkUidPermission(permission, uid);
        } catch (RemoteException e) {
            Log.e(TAG, "PackageManager is dead?!?", e);
            return -1;
        }
    }

    public int checkPermission(String permission, int pid, int uid) {
        if (permission == null) {
            return -1;
        }
        return checkComponentPermission(permission, pid, uid, -1);
    }

    int checkCallingPermission(String permission) {
        return checkPermission(permission, Binder.getCallingPid(), Binder.getCallingUid());
    }

    void enforceCallingPermission(String permission, String func) {
        if (checkCallingPermission(permission) == 0) {
            return;
        }
        String msg = "Permission Denial: " + func + " from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid() + " requires " + permission;
        Log.w(TAG, msg);
        throw new SecurityException(msg);
    }

    private final boolean checkHoldingPermissionsLocked(IPackageManager pm, ProviderInfo pi, int uid, int modeFlags) {
        if ((modeFlags & 1) != 0) {
            try {
                if (pi.readPermission != null && pm.checkUidPermission(pi.readPermission, uid) != 0) {
                    return false;
                }
            } catch (RemoteException e) {
                return false;
            }
        }
        if ((modeFlags & 2) != 0 && pi.writePermission != null) {
            if (pm.checkUidPermission(pi.writePermission, uid) != 0) {
                return false;
            }
        }
        return true;
    }

    private final boolean checkUriPermissionLocked(Uri uri, int uid, int modeFlags) {
        UriPermission perm;
        if (uid == 0 || !Process.supportsProcesses()) {
            return true;
        }
        HashMap<Uri, UriPermission> perms = this.mGrantedUriPermissions.get(uid);
        if (perms != null && (perm = perms.get(uri)) != null && (perm.modeFlags & modeFlags) == modeFlags) {
            return true;
        }
        return false;
    }

    public int checkUriPermission(Uri uri, int pid, int uid, int modeFlags) {
        int i;
        Identity tlsIdentity = sCallerIdentity.get();
        if (tlsIdentity != null) {
            uid = tlsIdentity.uid;
            pid = tlsIdentity.pid;
        }
        if (pid == this.MY_PID) {
            return 0;
        }
        synchronized (this) {
            i = checkUriPermissionLocked(uri, uid, modeFlags) ? 0 : -1;
        }
        return i;
    }

    private void grantUriPermissionLocked(int callingUid, String targetPkg, Uri uri, int modeFlags, HistoryRecord activity) {
        int modeFlags2 = modeFlags & 3;
        if (modeFlags2 != 0) {
            IPackageManager pm = ActivityThread.getPackageManager();
            if ("content".equals(uri.getScheme())) {
                String name = uri.getAuthority();
                ProviderInfo pi = null;
                ContentProviderRecord cpr = (ContentProviderRecord) this.mProvidersByName.get(name);
                if (cpr != null) {
                    pi = cpr.info;
                } else {
                    try {
                        pi = pm.resolveContentProvider(name, 2048);
                    } catch (RemoteException e) {
                    }
                }
                if (pi == null) {
                    Log.w(TAG, "No content provider found for: " + name);
                    return;
                }
                try {
                    int targetUid = pm.getPackageUid(targetPkg);
                    if (targetUid >= 0 && !checkHoldingPermissionsLocked(pm, pi, targetUid, modeFlags2) && !checkUriPermissionLocked(uri, targetUid, modeFlags2)) {
                        if (!pi.grantUriPermissions) {
                            throw new SecurityException("Provider " + pi.packageName + "/" + pi.name + " does not allow granting of Uri permissions (uri " + uri + ")");
                        }
                        if (pi.uriPermissionPatterns != null) {
                            int N = pi.uriPermissionPatterns.length;
                            boolean allowed = false;
                            int i = 0;
                            while (true) {
                                if (i < N) {
                                    if (pi.uriPermissionPatterns[i] == null || !pi.uriPermissionPatterns[i].match(uri.getPath())) {
                                        i++;
                                    } else {
                                        allowed = true;
                                        break;
                                    }
                                } else {
                                    break;
                                }
                            }
                            if (!allowed) {
                                throw new SecurityException("Provider " + pi.packageName + "/" + pi.name + " does not allow granting of permission to path of Uri " + uri);
                            }
                        }
                        if (!checkHoldingPermissionsLocked(pm, pi, callingUid, modeFlags2) && !checkUriPermissionLocked(uri, callingUid, modeFlags2)) {
                            throw new SecurityException("Uid " + callingUid + " does not have permission to uri " + uri);
                        }
                        HashMap<Uri, UriPermission> targetUris = this.mGrantedUriPermissions.get(targetUid);
                        if (targetUris == null) {
                            targetUris = new HashMap<>();
                            this.mGrantedUriPermissions.put(targetUid, targetUris);
                        }
                        UriPermission perm = targetUris.get(uri);
                        if (perm == null) {
                            perm = new UriPermission(targetUid, uri);
                            targetUris.put(uri, perm);
                        }
                        perm.modeFlags |= modeFlags2;
                        if (activity == null) {
                            perm.globalModeFlags |= modeFlags2;
                            return;
                        }
                        if ((modeFlags2 & 1) != 0) {
                            perm.readActivities.add(activity);
                            if (activity.readUriPermissions == null) {
                                activity.readUriPermissions = new HashSet<>();
                            }
                            activity.readUriPermissions.add(perm);
                            return;
                        }
                        if ((modeFlags2 & 2) != 0) {
                            perm.writeActivities.add(activity);
                            if (activity.writeUriPermissions == null) {
                                activity.writeUriPermissions = new HashSet<>();
                            }
                            activity.writeUriPermissions.add(perm);
                        }
                    }
                } catch (RemoteException e2) {
                }
            }
        }
    }

    private void grantUriPermissionFromIntentLocked(int callingUid, String targetPkg, Intent intent, HistoryRecord activity) {
        Uri data;
        if (intent != null && (data = intent.getData()) != null) {
            grantUriPermissionLocked(callingUid, targetPkg, data, intent.getFlags(), activity);
        }
    }

    public void grantUriPermission(IApplicationThread caller, String targetPkg, Uri uri, int modeFlags) {
        synchronized (this) {
            ProcessRecord r = getRecordForAppLocked(caller);
            if (r == null) {
                throw new SecurityException("Unable to find app for caller " + caller + " when granting permission to uri " + uri);
            }
            if (targetPkg == null) {
                Log.w(TAG, "grantUriPermission: null target");
            } else if (uri == null) {
                Log.w(TAG, "grantUriPermission: null uri");
            } else {
                grantUriPermissionLocked(r.info.uid, targetPkg, uri, modeFlags, null);
            }
        }
    }

    private void removeUriPermissionIfNeededLocked(UriPermission perm) {
        HashMap<Uri, UriPermission> perms;
        if ((perm.modeFlags & 3) == 0 && (perms = this.mGrantedUriPermissions.get(perm.uid)) != null) {
            perms.remove(perm.uri);
            if (perms.size() == 0) {
                this.mGrantedUriPermissions.remove(perm.uid);
            }
        }
    }

    private void removeActivityUriPermissionsLocked(HistoryRecord activity) {
        if (activity.readUriPermissions != null) {
            Iterator i$ = activity.readUriPermissions.iterator();
            while (i$.hasNext()) {
                UriPermission perm = i$.next();
                perm.readActivities.remove(activity);
                if (perm.readActivities.size() == 0 && (perm.globalModeFlags & 1) == 0) {
                    perm.modeFlags &= -2;
                    removeUriPermissionIfNeededLocked(perm);
                }
            }
        }
        if (activity.writeUriPermissions != null) {
            Iterator i$2 = activity.writeUriPermissions.iterator();
            while (i$2.hasNext()) {
                UriPermission perm2 = i$2.next();
                perm2.writeActivities.remove(activity);
                if (perm2.writeActivities.size() == 0 && (perm2.globalModeFlags & 2) == 0) {
                    perm2.modeFlags &= -3;
                    removeUriPermissionIfNeededLocked(perm2);
                }
            }
        }
    }

    private void revokeUriPermissionLocked(int callingUid, Uri uri, int modeFlags) {
        List<String> targetSegments;
        int j;
        int modeFlags2 = modeFlags & 3;
        if (modeFlags2 != 0) {
            IPackageManager pm = ActivityThread.getPackageManager();
            String authority = uri.getAuthority();
            ProviderInfo pi = null;
            ContentProviderRecord cpr = (ContentProviderRecord) this.mProvidersByName.get(authority);
            if (cpr != null) {
                pi = cpr.info;
            } else {
                try {
                    pi = pm.resolveContentProvider(authority, 2048);
                } catch (RemoteException e) {
                }
            }
            if (pi == null) {
                Log.w(TAG, "No content provider found for: " + authority);
                return;
            }
            if (!checkHoldingPermissionsLocked(pm, pi, callingUid, modeFlags2)) {
                throw new SecurityException("Uid " + callingUid + " does not have permission to uri " + uri);
            }
            List<String> SEGMENTS = uri.getPathSegments();
            if (SEGMENTS != null) {
                int NS = SEGMENTS.size();
                int N = this.mGrantedUriPermissions.size();
                int i = 0;
                while (i < N) {
                    HashMap<Uri, UriPermission> perms = this.mGrantedUriPermissions.valueAt(i);
                    Iterator<UriPermission> it = perms.values().iterator();
                    while (it.hasNext()) {
                        UriPermission perm = it.next();
                        Uri targetUri = perm.uri;
                        if (authority.equals(targetUri.getAuthority()) && (targetSegments = targetUri.getPathSegments()) != null && targetSegments.size() >= NS) {
                            while (true) {
                                if (j < NS) {
                                    j = SEGMENTS.get(j).equals(targetSegments.get(j)) ? j + 1 : 0;
                                } else {
                                    perm.clearModes(modeFlags2);
                                    if (perm.modeFlags == 0) {
                                        it.remove();
                                    }
                                }
                            }
                        }
                    }
                    if (perms.size() == 0) {
                        this.mGrantedUriPermissions.remove(this.mGrantedUriPermissions.keyAt(i));
                        N--;
                        i--;
                    }
                    i++;
                }
            }
        }
    }

    public void revokeUriPermission(IApplicationThread caller, Uri uri, int modeFlags) {
        synchronized (this) {
            ProcessRecord r = getRecordForAppLocked(caller);
            if (r == null) {
                throw new SecurityException("Unable to find app for caller " + caller + " when revoking permission to uri " + uri);
            }
            if (uri == null) {
                Log.w(TAG, "revokeUriPermission: null uri");
                return;
            }
            int modeFlags2 = modeFlags & 3;
            if (modeFlags2 != 0) {
                IPackageManager pm = ActivityThread.getPackageManager();
                String authority = uri.getAuthority();
                ProviderInfo pi = null;
                ContentProviderRecord cpr = (ContentProviderRecord) this.mProvidersByName.get(authority);
                if (cpr != null) {
                    pi = cpr.info;
                } else {
                    try {
                        pi = pm.resolveContentProvider(authority, 2048);
                    } catch (RemoteException e) {
                    }
                }
                if (pi == null) {
                    Log.w(TAG, "No content provider found for: " + authority);
                } else {
                    revokeUriPermissionLocked(r.info.uid, uri, modeFlags2);
                }
            }
        }
    }

    public void showWaitingForDebugger(IApplicationThread who, boolean waiting) {
        synchronized (this) {
            ProcessRecord app = who != null ? getRecordForAppLocked(who) : null;
            if (app != null) {
                Message msg = Message.obtain();
                msg.what = 6;
                msg.obj = app;
                msg.arg1 = waiting ? 1 : 0;
                this.mHandler.sendMessage(msg);
            }
        }
    }

    public void getMemoryInfo(ActivityManager.MemoryInfo outInfo) {
        outInfo.availMem = Process.getFreeMemory();
        outInfo.threshold = this.HOME_APP_MEM;
        outInfo.lowMemory = outInfo.availMem < ((long) (this.HOME_APP_MEM + ((this.HIDDEN_APP_MEM - this.HOME_APP_MEM) / 2)));
    }

    /* JADX WARN: Multi-variable type inference failed */
    public List getTasks(int maxNum, int flags, IThumbnailReceiver receiver) {
        PendingThumbnailsRecord pending;
        ArrayList list = new ArrayList();
        IApplicationThread topThumbnail = null;
        IBinder iBinder = null;
        synchronized (this) {
            try {
                if (checkCallingPermission("android.permission.GET_TASKS") != 0) {
                    if (receiver != null) {
                        try {
                            receiver.finished();
                        } catch (RemoteException e) {
                        }
                    }
                    String msg = "Permission Denial: getTasks() from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid() + " requires android.permission.GET_TASKS";
                    Log.w(TAG, msg);
                    throw new SecurityException(msg);
                }
                int pos = this.mHistory.size() - 1;
                HistoryRecord next = pos >= 0 ? (HistoryRecord) this.mHistory.get(pos) : null;
                IBinder iBinder2 = null;
                CharSequence topDescription = null;
                TaskRecord curTask = null;
                int numActivities = 0;
                int numRunning = 0;
                PendingThumbnailsRecord pending2 = null;
                while (pos >= 0 && maxNum > 0) {
                    HistoryRecord historyRecord = next;
                    pos--;
                    if (pos < 0) {
                        next = null;
                    } else {
                        try {
                            next = (HistoryRecord) this.mHistory.get(pos);
                        } catch (Throwable th) {
                            th = th;
                            throw th;
                        }
                    }
                    if (iBinder2 == null || (iBinder2.state == ActivityState.INITIALIZING && iBinder2.task == historyRecord.task)) {
                        iBinder2 = historyRecord;
                        topDescription = historyRecord.description;
                        curTask = historyRecord.task;
                        numRunning = 0;
                        numActivities = 0;
                    }
                    numActivities++;
                    if (historyRecord.app != null && historyRecord.app.thread != null) {
                        numRunning++;
                    }
                    if (topDescription == null) {
                        topDescription = historyRecord.description;
                    }
                    if (next == null || next.task != curTask) {
                        ActivityManager.RunningTaskInfo ci = new ActivityManager.RunningTaskInfo();
                        ci.id = curTask.taskId;
                        ci.baseActivity = historyRecord.intent.getComponent();
                        ci.topActivity = iBinder2.intent.getComponent();
                        ci.thumbnail = iBinder2.thumbnail;
                        ci.description = topDescription;
                        ci.numActivities = numActivities;
                        ci.numRunning = numRunning;
                        if (ci.thumbnail != null || receiver == null) {
                            pending = pending2;
                        } else {
                            if (iBinder2.state == ActivityState.RESUMED || iBinder2.state == ActivityState.PAUSING) {
                                if (iBinder2.idle && iBinder2.app != null && iBinder2.app.thread != null) {
                                    iBinder = iBinder2;
                                    topThumbnail = iBinder2.app.thread;
                                } else {
                                    iBinder2.thumbnailNeeded = true;
                                }
                            }
                            pending = pending2 == null ? new PendingThumbnailsRecord(receiver) : pending2;
                            pending.pendingRecords.add(iBinder2);
                        }
                        list.add(ci);
                        maxNum--;
                        iBinder2 = null;
                    } else {
                        pending = pending2;
                    }
                    pending2 = pending;
                }
                if (pending2 != null) {
                    this.mPendingThumbnails.add(pending2);
                }
                if (topThumbnail != null) {
                    try {
                        topThumbnail.requestThumbnail(iBinder);
                    } catch (Exception e2) {
                        Log.w(TAG, "Exception thrown when requesting thumbnail", e2);
                        sendPendingThumbnail(null, iBinder, null, null, true);
                    }
                }
                if (pending2 == null && receiver != null) {
                    try {
                        receiver.finished();
                    } catch (RemoteException e3) {
                    }
                }
                return list;
            } catch (Throwable th2) {
                th = th2;
            }
        }
    }

    public List<ActivityManager.RecentTaskInfo> getRecentTasks(int maxNum, int flags) {
        ArrayList<ActivityManager.RecentTaskInfo> res;
        synchronized (this) {
            enforceCallingPermission("android.permission.GET_TASKS", "getRecentTasks()");
            int N = this.mRecentTasks.size();
            res = new ArrayList<>(maxNum < N ? maxNum : N);
            for (int i = 0; i < N && maxNum > 0; i++) {
                TaskRecord tr = this.mRecentTasks.get(i);
                if ((flags & 1) != 0 || tr.intent == null || (tr.intent.getFlags() & 8388608) == 0) {
                    ActivityManager.RecentTaskInfo rti = new ActivityManager.RecentTaskInfo();
                    rti.id = tr.numActivities > 0 ? tr.taskId : -1;
                    rti.baseIntent = new Intent(tr.intent != null ? tr.intent : tr.affinityIntent);
                    rti.origActivity = tr.origActivity;
                    res.add(rti);
                    maxNum--;
                }
            }
        }
        return res;
    }

    private final int findAffinityTaskTopLocked(int startIndex, String affinity) {
        TaskRecord startTask = ((HistoryRecord) this.mHistory.get(startIndex)).task;
        TaskRecord jt = startTask;
        for (int j = startIndex - 1; j >= 0; j--) {
            HistoryRecord r = (HistoryRecord) this.mHistory.get(j);
            if (r.task != jt) {
                jt = r.task;
                if (affinity.equals(jt.affinity)) {
                    return j;
                }
            }
        }
        int N = this.mHistory.size();
        TaskRecord jt2 = startTask;
        for (int j2 = startIndex + 1; j2 < N; j2++) {
            HistoryRecord r2 = (HistoryRecord) this.mHistory.get(j2);
            if (r2.task != jt2) {
                if (affinity.equals(jt2.affinity)) {
                    return j2;
                }
                jt2 = r2.task;
            }
        }
        if (affinity.equals(((HistoryRecord) this.mHistory.get(N - 1)).task.affinity)) {
            return N - 1;
        }
        return -1;
    }

    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Type inference failed for: r0v119, types: [com.android.server.WindowManagerService] */
    /* JADX WARN: Type inference failed for: r0v121, types: [com.android.server.WindowManagerService] */
    /* JADX WARN: Type inference failed for: r0v46, types: [com.android.server.WindowManagerService] */
    /* JADX WARN: Type inference failed for: r0v49, types: [com.android.server.WindowManagerService] */
    /* JADX WARN: Type inference failed for: r0v95, types: [com.android.server.WindowManagerService] */
    /* JADX WARN: Type inference failed for: r1v18, types: [android.os.IBinder] */
    /* JADX WARN: Type inference failed for: r4v21, types: [android.os.IBinder, com.android.server.am.HistoryRecord, java.lang.Object] */
    /* JADX WARN: Type inference failed for: r4v9, types: [android.os.IBinder, com.android.server.am.HistoryRecord, java.lang.Object] */
    private final HistoryRecord resetTaskIfNeededLocked(HistoryRecord historyRecord, HistoryRecord historyRecord2) {
        boolean z = (historyRecord2.info.flags & 4) != 0;
        if (historyRecord.task.getInactiveDuration() > 1800000 && (historyRecord2.info.flags & 8) == 0) {
            z = true;
        }
        TaskRecord taskRecord = historyRecord.task;
        HistoryRecord historyRecord3 = null;
        int i = 0;
        int i2 = -1;
        int i3 = -1;
        int i4 = -1;
        int size = this.mHistory.size() - 1;
        while (size >= -1) {
            HistoryRecord historyRecord4 = size >= 0 ? (HistoryRecord) this.mHistory.get(size) : null;
            if (historyRecord4 == null || !historyRecord4.finishing) {
                if (historyRecord3 == null) {
                    historyRecord3 = historyRecord4;
                    i = size;
                    i3 = -1;
                } else {
                    int i5 = historyRecord3.info.flags;
                    boolean z2 = (i5 & 2) != 0;
                    boolean z3 = (i5 & 64) != 0;
                    if (historyRecord3.task == taskRecord) {
                        if (i2 < 0) {
                            i2 = i;
                        }
                        if (historyRecord4 != null && historyRecord4.task == taskRecord) {
                            boolean z4 = (historyRecord3.intent.getFlags() & 524288) != 0;
                            if (!z2 && !z4 && historyRecord3.resultTo != null) {
                                if (i3 < 0) {
                                    i3 = i;
                                }
                            } else if (!z2 && !z4 && z3 && historyRecord3.taskAffinity != null && !historyRecord3.taskAffinity.equals(taskRecord.affinity)) {
                                HistoryRecord historyRecord5 = (HistoryRecord) this.mHistory.get(0);
                                if (historyRecord3.taskAffinity != null && historyRecord3.taskAffinity.equals(historyRecord5.task.affinity)) {
                                    historyRecord3.task = historyRecord5.task;
                                } else {
                                    this.mCurTask++;
                                    if (this.mCurTask <= 0) {
                                        this.mCurTask = 1;
                                    }
                                    historyRecord3.task = new TaskRecord(this.mCurTask, historyRecord3.info, null, (historyRecord3.info.flags & 4) != 0);
                                    historyRecord3.task.affinityIntent = historyRecord3.intent;
                                }
                                this.mWindowManager.setAppGroupId(historyRecord3, taskRecord.taskId);
                                if (i3 < 0) {
                                    i3 = i;
                                }
                                int i6 = 0;
                                int i7 = i;
                                HistoryRecord historyRecord6 = historyRecord5;
                                while (i7 <= i3) {
                                    ?? r4 = (HistoryRecord) this.mHistory.get(i7);
                                    if (!r4.finishing) {
                                        taskRecord.numActivities--;
                                        r4.task = historyRecord3.task;
                                        historyRecord3.task.numActivities++;
                                        this.mHistory.remove(i7);
                                        this.mHistory.add(i6, r4);
                                        this.mWindowManager.moveAppToken(i6, r4);
                                        this.mWindowManager.setAppGroupId(r4, r4.task.taskId);
                                        i6++;
                                        size++;
                                    }
                                    i7++;
                                    historyRecord6 = r4;
                                }
                                if (historyRecord == historyRecord6) {
                                    historyRecord = historyRecord4;
                                }
                                if (i2 == i3) {
                                    i2 = -1;
                                }
                                i3 = -1;
                                addRecentTask(historyRecord3.task);
                            } else if (z || z2 || z4) {
                                if (z4) {
                                    int i8 = i + 1;
                                    while (i8 < this.mHistory.size() && ((HistoryRecord) this.mHistory.get(i8)).task == taskRecord) {
                                        i8++;
                                    }
                                    i3 = i8 - 1;
                                } else if (i3 < 0) {
                                    i3 = i;
                                }
                                HistoryRecord historyRecord7 = null;
                                int i9 = i;
                                while (i9 <= i3) {
                                    historyRecord7 = (HistoryRecord) this.mHistory.get(i9);
                                    if (!historyRecord7.finishing && finishActivityLocked(historyRecord7, i9, 0, null, "reset")) {
                                        i3--;
                                        i9--;
                                    }
                                    i9++;
                                }
                                if (historyRecord == historyRecord7) {
                                    historyRecord = historyRecord4;
                                }
                                if (i2 == i3) {
                                    i2 = -1;
                                }
                                i3 = -1;
                            } else {
                                i3 = -1;
                            }
                        } else {
                            i3 = -1;
                        }
                    } else if (historyRecord3.resultTo != null) {
                        if (i3 < 0) {
                            i3 = i;
                        }
                    } else if (i2 >= 0 && z3 && taskRecord.affinity != null && taskRecord.affinity.equals(historyRecord3.taskAffinity)) {
                        if (z || z2) {
                            if (i3 < 0) {
                                i3 = i;
                            }
                            int i10 = i;
                            while (i10 <= i3) {
                                HistoryRecord historyRecord8 = (HistoryRecord) this.mHistory.get(i10);
                                if (!historyRecord8.finishing && finishActivityLocked(historyRecord8, i10, 0, null, "reset")) {
                                    i2--;
                                    i4--;
                                    i3--;
                                    i10--;
                                }
                                i10++;
                            }
                            i3 = -1;
                        } else {
                            if (i3 < 0) {
                                i3 = i;
                            }
                            for (int i11 = i3; i11 >= i; i11--) {
                                ?? r42 = (HistoryRecord) this.mHistory.get(i11);
                                if (!r42.finishing) {
                                    if (i4 < 0) {
                                        i4 = i2;
                                        historyRecord = r42;
                                    } else {
                                        i4--;
                                    }
                                    this.mHistory.remove(i11);
                                    r42.task.numActivities--;
                                    r42.task = taskRecord;
                                    this.mHistory.add(i4, r42);
                                    taskRecord.numActivities++;
                                    this.mWindowManager.moveAppToken(i4, r42);
                                    this.mWindowManager.setAppGroupId(r42, r42.task.taskId);
                                }
                            }
                            i3 = -1;
                            if (historyRecord3.info.launchMode == 1) {
                                for (int i12 = i4 - 1; i12 >= 0; i12--) {
                                    HistoryRecord historyRecord9 = (HistoryRecord) this.mHistory.get(i12);
                                    if (!historyRecord9.finishing && historyRecord9.intent.getComponent().equals(historyRecord3.intent.getComponent()) && finishActivityLocked(historyRecord9, i12, 0, null, "replace")) {
                                        i2--;
                                        i4--;
                                    }
                                }
                            }
                        }
                    }
                    historyRecord3 = historyRecord4;
                    i = size;
                }
            }
            size--;
        }
        return historyRecord;
    }

    public void moveTaskToFront(int task) {
        enforceCallingPermission("android.permission.REORDER_TASKS", "moveTaskToFront()");
        synchronized (this) {
            if (checkAppSwitchAllowedLocked(Binder.getCallingPid(), Binder.getCallingUid(), "Task to front")) {
                long origId = Binder.clearCallingIdentity();
                try {
                    int N = this.mRecentTasks.size();
                    int i = 0;
                    while (true) {
                        if (i >= N) {
                            int i2 = this.mHistory.size() - 1;
                            while (true) {
                                if (i2 < 0) {
                                    Binder.restoreCallingIdentity(origId);
                                    break;
                                }
                                HistoryRecord hr = (HistoryRecord) this.mHistory.get(i2);
                                if (hr.task.taskId == task) {
                                    moveTaskToFrontLocked(hr.task);
                                    break;
                                }
                                i2--;
                            }
                        } else {
                            TaskRecord tr = this.mRecentTasks.get(i);
                            if (tr.taskId == task) {
                                moveTaskToFrontLocked(tr);
                                break;
                            }
                            i++;
                        }
                    }
                } finally {
                    Binder.restoreCallingIdentity(origId);
                }
            }
        }
    }

    private final void moveTaskToFrontLocked(TaskRecord tr) {
        int task = tr.taskId;
        int top = this.mHistory.size() - 1;
        if (top >= 0 && ((HistoryRecord) this.mHistory.get(top)).task.taskId != task) {
            this.mWindowManager.prepareAppTransition(IDLE_TIMEOUT_MSG);
            ArrayList moved = new ArrayList();
            int top2 = this.mHistory.size() - 1;
            for (int pos = top2; pos >= 0; pos--) {
                HistoryRecord r = (HistoryRecord) this.mHistory.get(pos);
                if (r.task.taskId == task) {
                    this.mHistory.remove(pos);
                    this.mHistory.add(top2, r);
                    moved.add(0, r);
                    top2--;
                    if (1 != 0) {
                        addRecentTask(r.task);
                    }
                }
            }
            this.mWindowManager.moveAppTokensToTop(moved);
            finishTaskMove(task);
            EventLog.writeEvent(LOG_TASK_TO_FRONT, task);
        }
    }

    private final void finishTaskMove(int task) {
        resumeTopActivityLocked(null);
    }

    public void moveTaskToBack(int task) {
        enforceCallingPermission("android.permission.REORDER_TASKS", "moveTaskToBack()");
        synchronized (this) {
            if (this.mResumedActivity == null || this.mResumedActivity.task.taskId != task || checkAppSwitchAllowedLocked(Binder.getCallingPid(), Binder.getCallingUid(), "Task to back")) {
                long origId = Binder.clearCallingIdentity();
                moveTaskToBackLocked(task);
                Binder.restoreCallingIdentity(origId);
            }
        }
    }

    public boolean moveActivityTaskToBack(IBinder token, boolean nonRoot) {
        synchronized (this) {
            long origId = Binder.clearCallingIdentity();
            int taskId = getTaskForActivityLocked(token, !nonRoot);
            if (taskId >= 0) {
                return moveTaskToBackLocked(taskId);
            }
            Binder.restoreCallingIdentity(origId);
            return false;
        }
    }

    private final boolean moveTaskToBackLocked(int task) {
        Log.i(TAG, "moveTaskToBack: " + task);
        if (this.mController != null) {
            HistoryRecord next = topRunningActivityLocked(null, task);
            if (next == null) {
                next = topRunningActivityLocked(null, 0);
            }
            if (next != null) {
                boolean moveOK = true;
                try {
                    moveOK = this.mController.activityResuming(next.packageName);
                } catch (RemoteException e) {
                    this.mController = null;
                }
                if (!moveOK) {
                    return false;
                }
            }
        }
        ArrayList moved = new ArrayList();
        this.mWindowManager.prepareAppTransition(11);
        int N = this.mHistory.size();
        int bottom = 0;
        for (int pos = 0; pos < N; pos++) {
            HistoryRecord r = (HistoryRecord) this.mHistory.get(pos);
            if (r.task.taskId == task) {
                this.mHistory.remove(pos);
                this.mHistory.add(bottom, r);
                moved.add(r);
                bottom++;
            }
        }
        this.mWindowManager.moveAppTokensToBottom(moved);
        finishTaskMove(task);
        return true;
    }

    public void moveTaskBackwards(int task) {
        enforceCallingPermission("android.permission.REORDER_TASKS", "moveTaskBackwards()");
        synchronized (this) {
            if (checkAppSwitchAllowedLocked(Binder.getCallingPid(), Binder.getCallingUid(), "Task backwards")) {
                long origId = Binder.clearCallingIdentity();
                moveTaskBackwardsLocked(task);
                Binder.restoreCallingIdentity(origId);
            }
        }
    }

    private final void moveTaskBackwardsLocked(int task) {
        Log.e(TAG, "moveTaskBackwards not yet implemented!");
    }

    public int getTaskForActivity(IBinder token, boolean onlyRoot) {
        int taskForActivityLocked;
        synchronized (this) {
            taskForActivityLocked = getTaskForActivityLocked(token, onlyRoot);
        }
        return taskForActivityLocked;
    }

    int getTaskForActivityLocked(IBinder token, boolean onlyRoot) {
        int N = this.mHistory.size();
        TaskRecord lastTask = null;
        for (int i = 0; i < N; i++) {
            HistoryRecord r = (HistoryRecord) this.mHistory.get(i);
            if (r == token) {
                if (onlyRoot && lastTask == r.task) {
                    return -1;
                }
                return r.task.taskId;
            }
            lastTask = r.task;
        }
        return -1;
    }

    private HistoryRecord findTaskLocked(Intent intent, ActivityInfo info) {
        ComponentName cls = intent.getComponent();
        if (info.targetActivity != null) {
            cls = new ComponentName(info.packageName, info.targetActivity);
        }
        TaskRecord cp = null;
        int N = this.mHistory.size();
        for (int i = N - 1; i >= 0; i--) {
            HistoryRecord r = (HistoryRecord) this.mHistory.get(i);
            if (!r.finishing && r.task != cp && r.launchMode != 3) {
                cp = r.task;
                if (r.task.affinity != null) {
                    if (r.task.affinity.equals(info.taskAffinity)) {
                        return r;
                    }
                } else {
                    if (r.task.intent != null && r.task.intent.getComponent().equals(cls)) {
                        return r;
                    }
                    if (r.task.affinityIntent != null && r.task.affinityIntent.getComponent().equals(cls)) {
                        return r;
                    }
                }
            }
        }
        return null;
    }

    private HistoryRecord findActivityLocked(Intent intent, ActivityInfo info) {
        ComponentName cls = intent.getComponent();
        if (info.targetActivity != null) {
            cls = new ComponentName(info.packageName, info.targetActivity);
        }
        int N = this.mHistory.size();
        for (int i = N - 1; i >= 0; i--) {
            HistoryRecord r = (HistoryRecord) this.mHistory.get(i);
            if (!r.finishing && r.intent.getComponent().equals(cls)) {
                return r;
            }
        }
        return null;
    }

    public void finishOtherInstances(IBinder token, ComponentName className) {
        synchronized (this) {
            long origId = Binder.clearCallingIdentity();
            int N = this.mHistory.size();
            TaskRecord lastTask = null;
            int i = 0;
            while (i < N) {
                HistoryRecord r = (HistoryRecord) this.mHistory.get(i);
                if (r.realActivity.equals(className) && r != token && lastTask != r.task && finishActivityLocked(r, i, 0, null, "others")) {
                    i--;
                    N--;
                }
                lastTask = r.task;
                i++;
            }
            Binder.restoreCallingIdentity(origId);
        }
    }

    public void reportThumbnail(IBinder token, Bitmap thumbnail, CharSequence description) {
        long origId = Binder.clearCallingIdentity();
        sendPendingThumbnail(null, token, thumbnail, description, true);
        Binder.restoreCallingIdentity(origId);
    }

    final void sendPendingThumbnail(HistoryRecord r, IBinder token, Bitmap thumbnail, CharSequence description, boolean always) {
        ArrayList receivers;
        synchronized (this) {
            try {
                if (r == null) {
                    int index = indexOfTokenLocked(token);
                    if (index >= 0) {
                        r = (HistoryRecord) this.mHistory.get(index);
                    } else {
                        return;
                    }
                }
                if (thumbnail == null) {
                    thumbnail = r.thumbnail;
                    description = r.description;
                }
                if (thumbnail != null || always) {
                    TaskRecord task = r.task;
                    int N = this.mPendingThumbnails.size();
                    int i = 0;
                    ArrayList receivers2 = null;
                    while (i < N) {
                        try {
                            PendingThumbnailsRecord pr = (PendingThumbnailsRecord) this.mPendingThumbnails.get(i);
                            if (pr.pendingRecords.remove(r)) {
                                receivers = receivers2 == null ? new ArrayList() : receivers2;
                                receivers.add(pr);
                                if (pr.pendingRecords.size() == 0) {
                                    pr.finished = true;
                                    this.mPendingThumbnails.remove(i);
                                    N--;
                                    receivers2 = receivers;
                                }
                            } else {
                                receivers = receivers2;
                            }
                            i++;
                            receivers2 = receivers;
                        } catch (Throwable th) {
                            th = th;
                            throw th;
                        }
                    }
                    if (receivers2 != null) {
                        int N2 = receivers2.size();
                        for (int i2 = 0; i2 < N2; i2++) {
                            try {
                                PendingThumbnailsRecord pr2 = (PendingThumbnailsRecord) receivers2.get(i2);
                                pr2.receiver.newThumbnail(task != null ? task.taskId : -1, thumbnail, description);
                                if (pr2.finished) {
                                    pr2.receiver.finished();
                                }
                            } catch (Exception e) {
                                Log.w(TAG, "Exception thrown when sending thumbnail", e);
                            }
                        }
                    }
                }
            } catch (Throwable th2) {
                th = th2;
            }
        }
    }

    private final List generateApplicationProvidersLocked(ProcessRecord app) {
        List providers = null;
        try {
            providers = ActivityThread.getPackageManager().queryContentProviders(app.processName, app.info.uid, 3072);
        } catch (RemoteException e) {
        }
        if (providers != null) {
            int N = providers.size();
            for (int i = 0; i < N; i++) {
                ProviderInfo cpi = (ProviderInfo) providers.get(i);
                ContentProviderRecord cpr = (ContentProviderRecord) this.mProvidersByClass.get(cpi.name);
                if (cpr == null) {
                    cpr = new ContentProviderRecord(cpi, app.info);
                    this.mProvidersByClass.put(cpi.name, cpr);
                }
                app.pubProviders.put(cpi.name, cpr);
                app.addPackage(cpi.applicationInfo.packageName);
                ensurePackageDexOpt(cpi.applicationInfo.packageName);
            }
        }
        return providers;
    }

    private final String checkContentProviderPermissionLocked(ProviderInfo cpi, ProcessRecord r, int mode) {
        int callingPid = r != null ? r.pid : Binder.getCallingPid();
        int callingUid = r != null ? r.info.uid : Binder.getCallingUid();
        if ((checkComponentPermission(cpi.readPermission, callingPid, callingUid, cpi.exported ? -1 : cpi.applicationInfo.uid) == 0 && mode == 268435456) || mode == -1) {
            return null;
        }
        if (checkComponentPermission(cpi.writePermission, callingPid, callingUid, cpi.exported ? -1 : cpi.applicationInfo.uid) == 0) {
            return null;
        }
        PathPermission[] pps = cpi.pathPermissions;
        if (pps != null) {
            int i = pps.length;
            while (i > 0) {
                i--;
                PathPermission pp = pps[i];
                if ((checkComponentPermission(pp.getReadPermission(), callingPid, callingUid, cpi.exported ? -1 : cpi.applicationInfo.uid) == 0 && mode == 268435456) || mode == -1) {
                    return null;
                }
                if (checkComponentPermission(pp.getWritePermission(), callingPid, callingUid, cpi.exported ? -1 : cpi.applicationInfo.uid) == 0) {
                    return null;
                }
            }
        }
        String msg = "Permission Denial: opening provider " + cpi.name + " from " + (r != null ? r : "(null)") + " (pid=" + callingPid + ", uid=" + callingUid + ") requires " + cpi.readPermission + " or " + cpi.writePermission;
        Log.w(TAG, msg);
        return msg;
    }

    private final IActivityManager.ContentProviderHolder getContentProviderImpl(IApplicationThread caller, String name) {
        ProviderInfo cpi = null;
        synchronized (this) {
            ProcessRecord r = null;
            if (caller != null) {
                r = getRecordForAppLocked(caller);
                if (r == null) {
                    throw new SecurityException("Unable to find app for caller " + caller + " (pid=" + Binder.getCallingPid() + ") when getting content provider " + name);
                }
            }
            ContentProviderRecord cpr = (ContentProviderRecord) this.mProvidersByName.get(name);
            if (cpr != null) {
                cpi = cpr.info;
                if (checkContentProviderPermissionLocked(cpi, r, -1) != null) {
                    return new IActivityManager.ContentProviderHolder(cpi, cpi.readPermission != null ? cpi.readPermission : cpi.writePermission);
                }
                if (r != null && cpr.canRunHere(r)) {
                    if (cpr.provider != null) {
                        cpr = new ContentProviderRecord(cpr);
                    }
                    return cpr;
                }
                long origId = Binder.clearCallingIdentity();
                if (r != null) {
                    r.conProviders.add(cpr);
                    cpr.clients.add(r);
                } else {
                    cpr.externals++;
                }
                if (cpr.app != null) {
                    updateOomAdjLocked(cpr.app);
                }
                Binder.restoreCallingIdentity(origId);
            } else {
                try {
                    cpi = ActivityThread.getPackageManager().resolveContentProvider(name, 3072);
                } catch (RemoteException e) {
                }
                if (cpi == null) {
                    return null;
                }
                if (checkContentProviderPermissionLocked(cpi, r, -1) != null) {
                    return new IActivityManager.ContentProviderHolder(cpi, cpi.readPermission != null ? cpi.readPermission : cpi.writePermission);
                }
                cpr = (ContentProviderRecord) this.mProvidersByClass.get(cpi.name);
                boolean firstClass = cpr == null;
                if (firstClass) {
                    try {
                        ApplicationInfo ai = ActivityThread.getPackageManager().getApplicationInfo(cpi.applicationInfo.packageName, STOCK_PM_FLAGS);
                        if (ai == null) {
                            Log.w(TAG, "No package info for content provider " + cpi.name);
                            return null;
                        }
                        cpr = new ContentProviderRecord(cpi, ai);
                    } catch (RemoteException e2) {
                    }
                }
                if (r != null && cpr.canRunHere(r)) {
                    return cpr;
                }
                int N = this.mLaunchingProviders.size();
                int i = 0;
                while (i < N && this.mLaunchingProviders.get(i) != cpr) {
                    i++;
                }
                if (i >= N) {
                    long origId2 = Binder.clearCallingIdentity();
                    ProcessRecord proc = startProcessLocked(cpi.processName, cpr.appInfo, false, 0, "content provider", new ComponentName(cpi.applicationInfo.packageName, cpi.name));
                    if (proc == null) {
                        Log.w(TAG, "Unable to launch app " + cpi.applicationInfo.packageName + "/" + cpi.applicationInfo.uid + " for provider " + name + ": process is bad");
                        return null;
                    }
                    cpr.launchingApp = proc;
                    this.mLaunchingProviders.add(cpr);
                    Binder.restoreCallingIdentity(origId2);
                }
                if (firstClass) {
                    this.mProvidersByClass.put(cpi.name, cpr);
                }
                this.mProvidersByName.put(name, cpr);
                if (r != null) {
                    r.conProviders.add(cpr);
                    cpr.clients.add(r);
                } else {
                    cpr.externals++;
                }
            }
            synchronized (cpr) {
                while (cpr.provider == null) {
                    if (cpr.launchingApp == null) {
                        Log.w(TAG, "Unable to launch app " + cpi.applicationInfo.packageName + "/" + cpi.applicationInfo.uid + " for provider " + name + ": launching app became null");
                        EventLog.writeEvent(LOG_AM_PROVIDER_LOST_PROCESS, cpi.applicationInfo.packageName, Integer.valueOf(cpi.applicationInfo.uid), name);
                        return null;
                    }
                    try {
                        cpr.wait();
                    } catch (InterruptedException e3) {
                    }
                }
                return cpr;
            }
        }
    }

    public final IActivityManager.ContentProviderHolder getContentProvider(IApplicationThread caller, String name) {
        if (caller == null) {
            String msg = "null IApplicationThread when getting content provider " + name;
            Log.w(TAG, msg);
            throw new SecurityException(msg);
        }
        return getContentProviderImpl(caller, name);
    }

    private IActivityManager.ContentProviderHolder getContentProviderExternal(String name) {
        return getContentProviderImpl(null, name);
    }

    public void removeContentProvider(IApplicationThread caller, String name) {
        synchronized (this) {
            ContentProviderRecord cpr = (ContentProviderRecord) this.mProvidersByName.get(name);
            if (cpr != null) {
                ProcessRecord r = getRecordForAppLocked(caller);
                if (r == null) {
                    throw new SecurityException("Unable to find app for caller " + caller + " when removing content provider " + name);
                }
                ContentProviderRecord localCpr = (ContentProviderRecord) this.mProvidersByClass.get(cpr.info.name);
                if (localCpr.appInfo.processName != r.info.processName) {
                    localCpr.clients.remove(r);
                    r.conProviders.remove(localCpr);
                    updateOomAdjLocked();
                }
            }
        }
    }

    private void removeContentProviderExternal(String name) {
        synchronized (this) {
            ContentProviderRecord cpr = (ContentProviderRecord) this.mProvidersByName.get(name);
            if (cpr != null) {
                ContentProviderRecord localCpr = (ContentProviderRecord) this.mProvidersByClass.get(cpr.info.name);
                localCpr.externals--;
                if (localCpr.externals < 0) {
                    Log.e(TAG, "Externals < 0 for content provider " + localCpr);
                }
                updateOomAdjLocked();
            }
        }
    }

    public final void publishContentProviders(IApplicationThread caller, List<IActivityManager.ContentProviderHolder> providers) {
        ContentProviderRecord dst;
        if (providers != null) {
            synchronized (this) {
                ProcessRecord r = getRecordForAppLocked(caller);
                if (r == null) {
                    throw new SecurityException("Unable to find app for caller " + caller + " (pid=" + Binder.getCallingPid() + ") when publishing content providers");
                }
                long origId = Binder.clearCallingIdentity();
                int N = providers.size();
                for (int i = 0; i < N; i++) {
                    IActivityManager.ContentProviderHolder src = providers.get(i);
                    if (src != null && src.info != null && src.provider != null && (dst = (ContentProviderRecord) r.pubProviders.get(src.info.name)) != null) {
                        this.mProvidersByClass.put(dst.info.name, dst);
                        String[] names = dst.info.authority.split(";");
                        for (String str : names) {
                            this.mProvidersByName.put(str, dst);
                        }
                        int NL = this.mLaunchingProviders.size();
                        int j = 0;
                        while (j < NL) {
                            if (this.mLaunchingProviders.get(j) == dst) {
                                this.mLaunchingProviders.remove(j);
                                j--;
                                NL--;
                            }
                            j++;
                        }
                        synchronized (dst) {
                            dst.provider = src.provider;
                            dst.app = r;
                            dst.notifyAll();
                        }
                        updateOomAdjLocked(r);
                    }
                }
                Binder.restoreCallingIdentity(origId);
            }
        }
    }

    public static final void installSystemProviders() {
        ProcessRecord app = mSelf.mProcessNames.get("system", 1000);
        List providers = mSelf.generateApplicationProvidersLocked(app);
        mSystemThread.installSystemProviders(providers);
    }

    final ProcessRecord newProcessRecordLocked(IApplicationThread thread, ApplicationInfo info, String customProcess) {
        BatteryStatsImpl.Uid.Proc ps;
        String proc = customProcess != null ? customProcess : info.processName;
        BatteryStatsImpl stats = this.mBatteryStatsService.getActiveStatistics();
        synchronized (stats) {
            ps = stats.getProcessStatsLocked(info.uid, proc);
        }
        return new ProcessRecord(ps, thread, info, proc);
    }

    final ProcessRecord addAppLocked(ApplicationInfo info) {
        ProcessRecord app = getProcessRecordLocked(info.processName, info.uid);
        if (app == null) {
            app = newProcessRecordLocked(null, info, null);
            this.mProcessNames.put(info.processName, info.uid, app);
            updateLRUListLocked(app, true);
        }
        if ((info.flags & PAUSE_TIMEOUT_MSG) == PAUSE_TIMEOUT_MSG) {
            app.persistent = true;
            app.maxAdj = CORE_SERVER_ADJ;
        }
        if (app.thread == null && this.mPersistentStartingProcesses.indexOf(app) < 0) {
            this.mPersistentStartingProcesses.add(app);
            startProcessLocked(app, "added application", app.processName);
        }
        return app;
    }

    public void unhandledBack() {
        enforceCallingPermission("android.permission.FORCE_BACK", "unhandledBack()");
        synchronized (this) {
            int count = this.mHistory.size();
            Log.d(TAG, "Performing unhandledBack(): stack size = " + count);
            if (count > 1) {
                long origId = Binder.clearCallingIdentity();
                finishActivityLocked((HistoryRecord) this.mHistory.get(count - 1), count - 1, 0, null, "unhandled-back");
                Binder.restoreCallingIdentity(origId);
            }
        }
    }

    public ParcelFileDescriptor openContentUri(Uri uri) throws RemoteException {
        String name = uri.getAuthority();
        IActivityManager.ContentProviderHolder cph = getContentProviderExternal(name);
        ParcelFileDescriptor pfd = null;
        if (cph != null) {
            sCallerIdentity.set(new Identity(Binder.getCallingPid(), Binder.getCallingUid()));
            try {
                pfd = cph.provider.openFile(uri, "r");
            } catch (FileNotFoundException e) {
            } finally {
                sCallerIdentity.remove();
            }
            removeContentProviderExternal(name);
        } else {
            Log.d(TAG, "Failed to get provider for authority '" + name + "'");
        }
        return pfd;
    }

    public void goingToSleep() {
        synchronized (this) {
            this.mSleeping = true;
            this.mWindowManager.setEventDispatching(false);
            if (this.mResumedActivity != null) {
                pauseIfSleepingLocked();
            } else {
                Log.w(TAG, "goingToSleep with no resumed activity!");
            }
        }
    }

    public boolean shutdown(int timeout) {
        if (checkCallingPermission("android.permission.SHUTDOWN") != 0) {
            throw new SecurityException("Requires permission android.permission.SHUTDOWN");
        }
        boolean timedout = false;
        synchronized (this) {
            this.mShuttingDown = true;
            this.mWindowManager.setEventDispatching(false);
            if (this.mResumedActivity != null) {
                pauseIfSleepingLocked();
                long endTime = System.currentTimeMillis() + timeout;
                while (true) {
                    if (this.mResumedActivity == null && this.mPausingActivity == null) {
                        break;
                    }
                    long delay = endTime - System.currentTimeMillis();
                    if (delay <= 0) {
                        Log.w(TAG, "Activity manager shutdown timed out");
                        timedout = true;
                        break;
                    }
                    try {
                        wait();
                    } catch (InterruptedException e) {
                    }
                }
            }
        }
        this.mUsageStatsService.shutdown();
        this.mBatteryStatsService.shutdown();
        return timedout;
    }

    void pauseIfSleepingLocked() {
        if (this.mSleeping || this.mShuttingDown) {
            if (!this.mGoingToSleep.isHeld()) {
                this.mGoingToSleep.acquire();
                if (this.mLaunchingActivity.isHeld()) {
                    this.mLaunchingActivity.release();
                    this.mHandler.removeMessages(16);
                }
            }
            if (this.mPausingActivity == null) {
                startPausingLocked(false, true);
            }
        }
    }

    public void wakingUp() {
        synchronized (this) {
            if (this.mGoingToSleep.isHeld()) {
                this.mGoingToSleep.release();
            }
            this.mWindowManager.setEventDispatching(true);
            this.mSleeping = false;
            resumeTopActivityLocked(null);
        }
    }

    public void stopAppSwitches() {
        if (checkCallingPermission("android.permission.STOP_APP_SWITCHES") != 0) {
            throw new SecurityException("Requires permission android.permission.STOP_APP_SWITCHES");
        }
        synchronized (this) {
            this.mAppSwitchesAllowedTime = SystemClock.uptimeMillis() + 5000;
            this.mDidAppSwitch = false;
            this.mHandler.removeMessages(DO_PENDING_ACTIVITY_LAUNCHES_MSG);
            Message msg = this.mHandler.obtainMessage(DO_PENDING_ACTIVITY_LAUNCHES_MSG);
            this.mHandler.sendMessageDelayed(msg, 5000L);
        }
    }

    public void resumeAppSwitches() {
        if (checkCallingPermission("android.permission.STOP_APP_SWITCHES") != 0) {
            throw new SecurityException("Requires permission android.permission.STOP_APP_SWITCHES");
        }
        synchronized (this) {
            this.mAppSwitchesAllowedTime = 0L;
        }
    }

    boolean checkAppSwitchAllowedLocked(int callingPid, int callingUid, String name) {
        if (this.mAppSwitchesAllowedTime < SystemClock.uptimeMillis()) {
            return true;
        }
        int perm = checkComponentPermission("android.permission.STOP_APP_SWITCHES", callingPid, callingUid, -1);
        if (perm == 0) {
            return true;
        }
        Log.w(TAG, name + " request from " + callingUid + " stopped");
        return false;
    }

    public void setDebugApp(String packageName, boolean waitForDebugger, boolean persistent) {
        enforceCallingPermission("android.permission.SET_DEBUG_APP", "setDebugApp()");
        if (persistent) {
            ContentResolver resolver = this.mContext.getContentResolver();
            Settings.System.putString(resolver, "debug_app", packageName);
            Settings.System.putInt(resolver, "wait_for_debugger", waitForDebugger ? 1 : 0);
        }
        synchronized (this) {
            if (!persistent) {
                this.mOrigDebugApp = this.mDebugApp;
                this.mOrigWaitForDebugger = this.mWaitForDebugger;
            }
            this.mDebugApp = packageName;
            this.mWaitForDebugger = waitForDebugger;
            this.mDebugTransient = !persistent;
            if (packageName != null) {
                long origId = Binder.clearCallingIdentity();
                uninstallPackageLocked(packageName, -1, false);
                Binder.restoreCallingIdentity(origId);
            }
        }
    }

    public void setAlwaysFinish(boolean enabled) {
        enforceCallingPermission("android.permission.SET_ALWAYS_FINISH", "setAlwaysFinish()");
        Settings.System.putInt(this.mContext.getContentResolver(), "always_finish_activities", enabled ? 1 : 0);
        synchronized (this) {
            this.mAlwaysFinishActivities = enabled;
        }
    }

    public void setActivityController(IActivityController controller) {
        enforceCallingPermission("android.permission.SET_ACTIVITY_WATCHER", "setActivityController()");
        synchronized (this) {
            this.mController = controller;
        }
    }

    public void registerActivityWatcher(IActivityWatcher watcher) {
        this.mWatchers.register(watcher);
    }

    public void unregisterActivityWatcher(IActivityWatcher watcher) {
        this.mWatchers.unregister(watcher);
    }

    public final void enterSafeMode() {
        synchronized (this) {
            if (!this.mSystemReady) {
                try {
                    ActivityThread.getPackageManager().enterSafeMode();
                } catch (RemoteException e) {
                }
                View v = LayoutInflater.from(this.mContext).inflate(R.layout.car_alert_dialog, (ViewGroup) null);
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams();
                lp.type = 2006;
                lp.width = -2;
                lp.height = -2;
                lp.gravity = 83;
                lp.format = v.getBackground().getOpacity();
                lp.flags = 24;
                ((WindowManager) this.mContext.getSystemService("window")).addView(v, lp);
            }
        }
    }

    public void noteWakeupAlarm(IIntentSender sender) {
        if (sender instanceof PendingIntentRecord) {
            BatteryStatsImpl stats = this.mBatteryStatsService.getActiveStatistics();
            synchronized (stats) {
                if (this.mBatteryStatsService.isOnBattery()) {
                    this.mBatteryStatsService.enforceCallingPermission();
                    PendingIntentRecord rec = (PendingIntentRecord) sender;
                    int MY_UID = Binder.getCallingUid();
                    int uid = rec.uid == MY_UID ? 1000 : rec.uid;
                    BatteryStatsImpl.Uid.Pkg pkg = stats.getPackageStatsLocked(uid, rec.key.packageName);
                    pkg.incWakeupsLocked();
                }
            }
        }
    }

    public boolean killPidsForMemory(int[] pids) {
        int adj;
        if (Binder.getCallingUid() != 1000) {
            throw new SecurityException("killPidsForMemory only available to the system");
        }
        boolean killed = false;
        synchronized (this.mPidsSelfLocked) {
            int[] types = new int[pids.length];
            int worstType = 0;
            for (int i = 0; i < pids.length; i++) {
                ProcessRecord proc = this.mPidsSelfLocked.get(pids[i]);
                if (proc != null) {
                    int type = proc.setAdj;
                    types[i] = type;
                    if (type > worstType) {
                        worstType = type;
                    }
                }
            }
            if (worstType < EMPTY_APP_ADJ && worstType > HIDDEN_APP_MIN_ADJ) {
                worstType = HIDDEN_APP_MIN_ADJ;
            }
            Log.w(TAG, "Killing processes for memory at adjustment " + worstType);
            for (int i2 = 0; i2 < pids.length; i2++) {
                ProcessRecord proc2 = this.mPidsSelfLocked.get(pids[i2]);
                if (proc2 != null && (adj = proc2.setAdj) >= worstType) {
                    Log.w(TAG, "Killing for memory: " + proc2 + " (adj " + adj + ")");
                    EventLog.writeEvent(LOG_AM_KILL_FOR_MEMORY, Integer.valueOf(proc2.pid), proc2.processName, Integer.valueOf(adj));
                    killed = true;
                    Process.killProcess(pids[i2]);
                }
            }
        }
        return killed;
    }

    public void reportPss(IApplicationThread caller, int pss) {
        synchronized (this) {
            if (caller != null) {
                ProcessRecord callerApp = getRecordForAppLocked(caller);
                if (callerApp != null) {
                    callerApp.lastPss = pss;
                    String name = callerApp.processName;
                    Watchdog.getInstance().reportPss(callerApp, name, pss);
                    if (!callerApp.persistent) {
                        removeRequestedPss(callerApp);
                    }
                }
            }
        }
    }

    public void requestPss(Runnable completeCallback) {
        ArrayList<ProcessRecord> procs;
        synchronized (this) {
            this.mRequestPssCallback = completeCallback;
            this.mRequestPssList.clear();
            for (int i = this.mLRUProcesses.size() - 1; i >= 0; i--) {
                ProcessRecord proc = this.mLRUProcesses.get(i);
                if (!proc.persistent) {
                    this.mRequestPssList.add(proc);
                }
            }
            procs = new ArrayList<>(this.mRequestPssList);
        }
        int oldPri = Process.getThreadPriority(Process.myTid());
        Process.setThreadPriority(IDLE_TIMEOUT_MSG);
        for (int i2 = procs.size() - 1; i2 >= 0; i2--) {
            ProcessRecord proc2 = procs.get(i2);
            proc2.lastPss = 0;
            proc2.requestPss();
        }
        Process.setThreadPriority(oldPri);
    }

    void removeRequestedPss(ProcessRecord proc) {
        Runnable callback = null;
        synchronized (this) {
            if (this.mRequestPssList.remove(proc) && this.mRequestPssList.size() == 0) {
                callback = this.mRequestPssCallback;
                this.mRequestPssCallback = null;
            }
        }
        if (callback != null) {
            callback.run();
        }
    }

    public void collectPss(Watchdog.PssStats stats) {
        stats.mEmptyPss = 0;
        stats.mEmptyCount = 0;
        stats.mBackgroundPss = 0;
        stats.mBackgroundCount = 0;
        stats.mServicePss = 0;
        stats.mServiceCount = 0;
        stats.mVisiblePss = 0;
        stats.mVisibleCount = 0;
        stats.mForegroundPss = 0;
        stats.mForegroundCount = 0;
        stats.mNoPssCount = 0;
        synchronized (this) {
            int NPD = this.mProcDeaths.length < stats.mProcDeaths.length ? this.mProcDeaths.length : stats.mProcDeaths.length;
            int aggr = 0;
            int i = 0;
            while (i < NPD) {
                aggr += this.mProcDeaths[i];
                stats.mProcDeaths[i] = aggr;
                i++;
            }
            while (i < stats.mProcDeaths.length) {
                stats.mProcDeaths[i] = 0;
                i++;
            }
            for (int i2 = this.mLRUProcesses.size() - 1; i2 >= 0; i2--) {
                ProcessRecord proc = this.mLRUProcesses.get(i2);
                if (!proc.persistent) {
                    if (proc.lastPss == 0) {
                        stats.mNoPssCount++;
                    } else if (proc.setAdj == EMPTY_APP_ADJ) {
                        stats.mEmptyPss += proc.lastPss;
                        stats.mEmptyCount++;
                    } else if (proc.setAdj == CONTENT_PROVIDER_ADJ) {
                        stats.mEmptyPss += proc.lastPss;
                        stats.mEmptyCount++;
                    } else if (proc.setAdj >= HIDDEN_APP_MIN_ADJ) {
                        stats.mBackgroundPss += proc.lastPss;
                        stats.mBackgroundCount++;
                    } else if (proc.setAdj >= this.VISIBLE_APP_ADJ) {
                        stats.mVisiblePss += proc.lastPss;
                        stats.mVisibleCount++;
                    } else {
                        stats.mForegroundPss += proc.lastPss;
                        stats.mForegroundCount++;
                    }
                }
            }
        }
    }

    public final void startRunning(String pkg, String cls, String action, String data) {
        synchronized (this) {
            if (!this.mStartRunning) {
                this.mStartRunning = true;
                this.mTopComponent = (pkg == null || cls == null) ? null : new ComponentName(pkg, cls);
                this.mTopAction = action != null ? action : "android.intent.action.MAIN";
                this.mTopData = data;
                if (this.mSystemReady) {
                    systemReady();
                }
            }
        }
    }

    private void retrieveSettings() {
        ContentResolver resolver = this.mContext.getContentResolver();
        String debugApp = Settings.System.getString(resolver, "debug_app");
        boolean waitForDebugger = Settings.System.getInt(resolver, "wait_for_debugger", 0) != 0;
        boolean alwaysFinishActivities = Settings.System.getInt(resolver, "always_finish_activities", 0) != 0;
        Configuration configuration = new Configuration();
        Settings.System.getConfiguration(resolver, configuration);
        synchronized (this) {
            this.mOrigDebugApp = debugApp;
            this.mDebugApp = debugApp;
            this.mOrigWaitForDebugger = waitForDebugger;
            this.mWaitForDebugger = waitForDebugger;
            this.mAlwaysFinishActivities = alwaysFinishActivities;
            this.mConfiguration.updateFrom(configuration);
        }
    }

    public boolean testIsSystemReady() {
        return this.mSystemReady;
    }

    public void systemReady() {
        if (!Process.supportsProcesses()) {
            this.mStartRunning = true;
            this.mTopAction = "android.intent.action.MAIN";
        }
        synchronized (this) {
            if (!this.mSystemReady) {
                this.mSystemReady = true;
                if (this.mStartRunning) {
                    Log.d(TAG, "Start running!");
                    EventLog.writeEvent(LOG_BOOT_PROGRESS_AMS_READY, SystemClock.uptimeMillis());
                    synchronized (this) {
                        if (this.mFactoryTest == 1) {
                            ResolveInfo ri = this.mContext.getPackageManager().resolveActivity(new Intent("android.intent.action.FACTORY_TEST"), STOCK_PM_FLAGS);
                            CharSequence errorMsg = null;
                            if (ri != null) {
                                ActivityInfo ai = ri.activityInfo;
                                ApplicationInfo app = ai.applicationInfo;
                                if ((app.flags & 1) != 0) {
                                    this.mTopAction = "android.intent.action.FACTORY_TEST";
                                    this.mTopData = null;
                                    this.mTopComponent = new ComponentName(app.packageName, ai.name);
                                } else {
                                    errorMsg = this.mContext.getResources().getText(R.string.config_defaultNearbySharingSliceUri);
                                }
                            } else {
                                errorMsg = this.mContext.getResources().getText(R.string.config_defaultNetworkRecommendationProviderPackage);
                            }
                            if (errorMsg != null) {
                                this.mTopAction = null;
                                this.mTopData = null;
                                this.mTopComponent = null;
                                Message msg = Message.obtain();
                                msg.what = 3;
                                msg.getData().putCharSequence("msg", errorMsg);
                                this.mHandler.sendMessage(msg);
                            }
                        }
                    }
                    retrieveSettings();
                    synchronized (this) {
                        if (this.mFactoryTest != 1) {
                            try {
                                List apps = ActivityThread.getPackageManager().getPersistentApplications(STOCK_PM_FLAGS);
                                if (apps != null) {
                                    int N = apps.size();
                                    for (int i = 0; i < N; i++) {
                                        ApplicationInfo info = (ApplicationInfo) apps.get(i);
                                        if (info != null && !info.packageName.equals("android")) {
                                            addAppLocked(info);
                                        }
                                    }
                                }
                            } catch (RemoteException e) {
                            }
                        }
                        try {
                            if (ActivityThread.getPackageManager().hasSystemUidErrors()) {
                                Message msg2 = Message.obtain();
                                msg2.what = 14;
                                this.mHandler.sendMessage(msg2);
                            }
                        } catch (RemoteException e2) {
                        }
                        this.mBooting = true;
                        resumeTopActivityLocked(null);
                    }
                }
            }
        }
    }

    boolean makeAppCrashingLocked(ProcessRecord app, String tag, String shortMsg, String longMsg, byte[] crashData) {
        app.crashing = true;
        app.crashingReport = generateProcessError(app, 1, tag, shortMsg, longMsg, crashData);
        startAppProblemLocked(app);
        app.stopFreezingAllLocked();
        return handleAppCrashLocked(app);
    }

    private ComponentName getErrorReportReceiver(ProcessRecord app) {
        IPackageManager pm = ActivityThread.getPackageManager();
        try {
            String installerPackageName = pm.getInstallerPackageName(app.info.packageName);
            if (installerPackageName == null) {
                return null;
            }
            Intent intent = new Intent("android.intent.action.APP_ERROR");
            intent.setPackage(installerPackageName);
            ResolveInfo info = pm.resolveIntent(intent, (String) null, 0);
            if (info == null || info.activityInfo == null) {
                return null;
            }
            return new ComponentName(installerPackageName, info.activityInfo.name);
        } catch (RemoteException e) {
            return null;
        }
    }

    void makeAppNotRespondingLocked(ProcessRecord app, String tag, String shortMsg, String longMsg, byte[] crashData) {
        app.notResponding = true;
        app.notRespondingReport = generateProcessError(app, 2, tag, shortMsg, longMsg, crashData);
        startAppProblemLocked(app);
        app.stopFreezingAllLocked();
    }

    private ActivityManager.ProcessErrorStateInfo generateProcessError(ProcessRecord app, int condition, String tag, String shortMsg, String longMsg, byte[] crashData) {
        ActivityManager.ProcessErrorStateInfo report = new ActivityManager.ProcessErrorStateInfo();
        report.condition = condition;
        report.processName = app.processName;
        report.pid = app.pid;
        report.uid = app.info.uid;
        report.tag = tag;
        report.shortMsg = shortMsg;
        report.longMsg = longMsg;
        report.crashData = crashData;
        return report;
    }

    void killAppAtUsersRequest(ProcessRecord app, Dialog fromDialog, boolean crashed) {
        synchronized (this) {
            app.crashing = false;
            app.crashingReport = null;
            app.notResponding = false;
            app.notRespondingReport = null;
            if (app.anrDialog == fromDialog) {
                app.anrDialog = null;
            }
            if (app.waitDialog == fromDialog) {
                app.waitDialog = null;
            }
            if (app.pid > 0 && app.pid != this.MY_PID) {
                if (crashed) {
                    handleAppCrashLocked(app);
                }
                Log.i(TAG, "Killing process " + app.processName + " (pid=" + app.pid + ") at user's request");
                Process.killProcess(app.pid);
            }
        }
    }

    boolean handleAppCrashLocked(ProcessRecord app) {
        long now = SystemClock.uptimeMillis();
        Long crashTime = this.mProcessCrashTimes.get(app.info.processName, app.info.uid);
        if (crashTime != null && now < crashTime.longValue() + 60000) {
            Log.w(TAG, "Process " + app.info.processName + " has crashed too many times: killing!");
            EventLog.writeEvent(LOG_AM_PROCESS_CRASHED_TOO_MUCH, app.info.processName, Integer.valueOf(app.info.uid));
            killServicesLocked(app, false);
            for (int i = this.mHistory.size() - 1; i >= 0; i--) {
                HistoryRecord r = (HistoryRecord) this.mHistory.get(i);
                if (r.app == app) {
                    Log.d(TAG, "  Force finishing activity " + r.intent.getComponent().flattenToShortString());
                    finishActivityLocked(r, i, 0, null, "crashed");
                }
            }
            if (!app.persistent) {
                EventLog.writeEvent(LOG_AM_PROCESS_BAD, Integer.valueOf(app.info.uid), app.info.processName);
                this.mBadProcesses.put(app.info.processName, app.info.uid, Long.valueOf(now));
                app.bad = true;
                this.mProcessCrashTimes.remove(app.info.processName, app.info.uid);
                app.removed = true;
                removeProcessLocked(app, false);
                return false;
            }
        }
        if (app.services.size() != 0) {
            Iterator it = app.services.iterator();
            while (it.hasNext()) {
                ServiceRecord sr = (ServiceRecord) it.next();
                sr.crashCount++;
            }
        }
        this.mProcessCrashTimes.put(app.info.processName, app.info.uid, Long.valueOf(now));
        return true;
    }

    void startAppProblemLocked(ProcessRecord app) {
        app.errorReportReceiver = getErrorReportReceiver(app);
        skipCurrentReceiverLocked(app);
    }

    void skipCurrentReceiverLocked(ProcessRecord app) {
        boolean reschedule = false;
        BroadcastRecord r = app.curReceiver;
        if (r != null) {
            logBroadcastReceiverDiscard(r);
            finishReceiverLocked(r.receiver, r.resultCode, r.resultData, r.resultExtras, r.resultAbort, true);
            reschedule = true;
        }
        BroadcastRecord r2 = this.mPendingBroadcast;
        if (r2 != null && r2.curApp == app) {
            logBroadcastReceiverDiscard(r2);
            finishReceiverLocked(r2.receiver, r2.resultCode, r2.resultData, r2.resultExtras, r2.resultAbort, true);
            reschedule = true;
        }
        if (reschedule) {
            scheduleBroadcastsLocked();
        }
    }

    public int handleApplicationError(IBinder app, int flags, String tag, String shortMsg, String longMsg, byte[] crashData) {
        String name;
        AppErrorResult result = new AppErrorResult();
        ProcessRecord r = null;
        synchronized (this) {
            if (app != null) {
                for (SparseArray<ProcessRecord> apps : this.mProcessNames.getMap().values()) {
                    int NA = apps.size();
                    int ia = 0;
                    while (true) {
                        if (ia < NA) {
                            ProcessRecord p = apps.valueAt(ia);
                            if (p.thread == null || p.thread.asBinder() != app) {
                                ia++;
                            } else {
                                r = p;
                                break;
                            }
                        }
                    }
                }
            }
            if (r != null) {
                Process.sendSignal(r.pid, 3);
            }
            if (this.mController != null) {
                if (r == null) {
                    name = null;
                } else {
                    try {
                        name = r.processName;
                    } catch (RemoteException e) {
                        this.mController = null;
                    }
                }
                int pid = r != null ? r.pid : Binder.getCallingPid();
                if (!this.mController.appCrashed(name, pid, shortMsg, longMsg, crashData)) {
                    Log.w(TAG, "Force-killing crashed app " + name + " at watcher's request");
                    Process.killProcess(pid);
                    return 0;
                }
            }
            long origId = Binder.clearCallingIdentity();
            if (r != null && r.instrumentationClass != null) {
                Log.w(TAG, "Error in app " + r.processName + " running instrumentation " + r.instrumentationClass + ":");
                if (shortMsg != null) {
                    Log.w(TAG, "  " + shortMsg);
                }
                if (longMsg != null) {
                    Log.w(TAG, "  " + longMsg);
                }
                Bundle info = new Bundle();
                info.putString("shortMsg", shortMsg);
                info.putString("longMsg", longMsg);
                finishInstrumentationLocked(r, 0, info);
                Binder.restoreCallingIdentity(origId);
                return 0;
            }
            if (r != null) {
                if (!makeAppCrashingLocked(r, tag, shortMsg, longMsg, crashData)) {
                    return 0;
                }
                Message msg = Message.obtain();
                msg.what = 1;
                HashMap data = new HashMap();
                data.put("result", result);
                data.put("app", r);
                data.put("flags", Integer.valueOf(flags));
                data.put("shortMsg", shortMsg);
                data.put("longMsg", longMsg);
                if (r != null && (r.info.flags & 1) != 0) {
                    data.put("crashData", crashData);
                }
                msg.obj = data;
                this.mHandler.sendMessage(msg);
                Binder.restoreCallingIdentity(origId);
                int res = result.get();
                Intent appErrorIntent = null;
                synchronized (this) {
                    if (r != null) {
                        this.mProcessCrashTimes.put(r.info.processName, r.info.uid, Long.valueOf(SystemClock.uptimeMillis()));
                    }
                    if (res == 2) {
                        appErrorIntent = createAppErrorIntentLocked(r);
                        res = 0;
                    }
                }
                if (appErrorIntent != null) {
                    try {
                        this.mContext.startActivity(appErrorIntent);
                    } catch (ActivityNotFoundException e2) {
                        Log.w(TAG, "bug report receiver dissappeared", e2);
                    }
                }
                return res;
            }
            Log.w(TAG, "Some application object " + app + " tag " + tag + " has crashed, but I don't know who it is.");
            Log.w(TAG, "ShortMsg:" + shortMsg);
            Log.w(TAG, "LongMsg:" + longMsg);
            Binder.restoreCallingIdentity(origId);
            return 0;
        }
    }

    Intent createAppErrorIntentLocked(ProcessRecord r) {
        ApplicationErrorReport report = createAppErrorReportLocked(r);
        if (report == null) {
            return null;
        }
        Intent result = new Intent("android.intent.action.APP_ERROR");
        result.setComponent(r.errorReportReceiver);
        result.putExtra("android.intent.extra.BUG_REPORT", report);
        result.addFlags(268435456);
        return result;
    }

    ApplicationErrorReport createAppErrorReportLocked(ProcessRecord r) {
        if (r.errorReportReceiver == null) {
            return null;
        }
        if (!r.crashing && !r.notResponding) {
            return null;
        }
        try {
            ApplicationErrorReport report = new ApplicationErrorReport();
            report.packageName = r.info.packageName;
            report.installerPackageName = r.errorReportReceiver.getPackageName();
            report.processName = r.processName;
            if (r.crashing) {
                report.type = 1;
                report.crashInfo = new ApplicationErrorReport.CrashInfo();
                ByteArrayInputStream byteStream = new ByteArrayInputStream(r.crashingReport.crashData);
                DataInputStream dataStream = new DataInputStream(byteStream);
                CrashData crashData = new CrashData(dataStream);
                ThrowableData throwData = crashData.getThrowableData();
                report.time = crashData.getTime();
                report.crashInfo.stackTrace = throwData.toString();
                String exceptionMessage = throwData.getMessage();
                while (throwData.getCause() != null) {
                    throwData = throwData.getCause();
                    String msg = throwData.getMessage();
                    if (msg != null && msg.length() > 0) {
                        exceptionMessage = msg;
                    }
                }
                StackTraceElementData trace = throwData.getStackTrace()[0];
                report.crashInfo.exceptionMessage = exceptionMessage;
                report.crashInfo.exceptionClassName = throwData.getType();
                report.crashInfo.throwFileName = trace.getFileName();
                report.crashInfo.throwClassName = trace.getClassName();
                report.crashInfo.throwMethodName = trace.getMethodName();
            } else if (r.notResponding) {
                report.type = 2;
                report.anrInfo = new ApplicationErrorReport.AnrInfo();
                report.anrInfo.activity = r.notRespondingReport.tag;
                report.anrInfo.cause = r.notRespondingReport.shortMsg;
                report.anrInfo.info = r.notRespondingReport.longMsg;
            }
            return report;
        } catch (IOException e) {
            return null;
        }
    }

    public List<ActivityManager.ProcessErrorStateInfo> getProcessesInErrorState() {
        List<ActivityManager.ProcessErrorStateInfo> errList;
        synchronized (this) {
            try {
                int N = this.mLRUProcesses.size();
                int i = 0;
                List<ActivityManager.ProcessErrorStateInfo> errList2 = null;
                while (i < N) {
                    try {
                        ProcessRecord app = this.mLRUProcesses.get(i);
                        if (app.thread != null && (app.crashing || app.notResponding)) {
                            ActivityManager.ProcessErrorStateInfo report = null;
                            if (app.crashing) {
                                report = app.crashingReport;
                            } else if (app.notResponding) {
                                report = app.notRespondingReport;
                            }
                            if (report != null) {
                                errList = errList2 == null ? new ArrayList<>(1) : errList2;
                                errList.add(report);
                                i++;
                                errList2 = errList;
                            } else {
                                Log.w(TAG, "Missing app error report, app = " + app.processName + " crashing = " + app.crashing + " notResponding = " + app.notResponding);
                            }
                        }
                        errList = errList2;
                        i++;
                        errList2 = errList;
                    } catch (Throwable th) {
                        th = th;
                        throw th;
                    }
                }
                return errList2;
            } catch (Throwable th2) {
                th = th2;
            }
        }
    }

    /*  JADX ERROR: JadxRuntimeException in pass: RegionMakerVisitor
        jadx.core.utils.exceptions.JadxRuntimeException: Can't find top splitter block for handler:B:43:0x007f
        	at jadx.core.utils.BlockUtils.getTopSplitterForHandler(BlockUtils.java:1179)
        	at jadx.core.dex.visitors.regions.maker.ExcHandlersRegionMaker.collectHandlerRegions(ExcHandlersRegionMaker.java:53)
        	at jadx.core.dex.visitors.regions.maker.ExcHandlersRegionMaker.process(ExcHandlersRegionMaker.java:38)
        	at jadx.core.dex.visitors.regions.RegionMakerVisitor.visit(RegionMakerVisitor.java:27)
        */
    public java.util.List<android.app.ActivityManager.RunningAppProcessInfo> getRunningAppProcesses() {
        /*
            r10 = this;
            r5 = 0
            monitor-enter(r10)
            java.util.ArrayList<com.android.server.am.ProcessRecord> r7 = r10.mLRUProcesses     // Catch: java.lang.Throwable -> L7f
            int r0 = r7.size()     // Catch: java.lang.Throwable -> L7f
            r4 = 0
            r6 = r5
        La:
            if (r4 >= r0) goto L7d
            java.util.ArrayList<com.android.server.am.ProcessRecord> r7 = r10.mLRUProcesses     // Catch: java.lang.Throwable -> L56
            java.lang.Object r2 = r7.get(r4)     // Catch: java.lang.Throwable -> L56
            com.android.server.am.ProcessRecord r2 = (com.android.server.am.ProcessRecord) r2     // Catch: java.lang.Throwable -> L56
            android.app.IApplicationThread r7 = r2.thread     // Catch: java.lang.Throwable -> L56
            if (r7 == 0) goto L83
            boolean r7 = r2.crashing     // Catch: java.lang.Throwable -> L56
            if (r7 != 0) goto L83
            boolean r7 = r2.notResponding     // Catch: java.lang.Throwable -> L56
            if (r7 != 0) goto L83
            android.app.ActivityManager$RunningAppProcessInfo r3 = new android.app.ActivityManager$RunningAppProcessInfo     // Catch: java.lang.Throwable -> L56
            java.lang.String r7 = r2.processName     // Catch: java.lang.Throwable -> L56
            int r8 = r2.pid     // Catch: java.lang.Throwable -> L56
            java.lang.String[] r9 = r2.getPackageList()     // Catch: java.lang.Throwable -> L56
            r3.<init>(r7, r8, r9)     // Catch: java.lang.Throwable -> L56
            int r1 = r2.curAdj     // Catch: java.lang.Throwable -> L56
            int r7 = com.android.server.am.ActivityManagerService.CONTENT_PROVIDER_ADJ     // Catch: java.lang.Throwable -> L56
            if (r1 < r7) goto L45
            r7 = 500(0x1f4, float:7.0E-43)
            r3.importance = r7     // Catch: java.lang.Throwable -> L56
        L37:
            if (r6 != 0) goto L81
            java.util.ArrayList r5 = new java.util.ArrayList     // Catch: java.lang.Throwable -> L56
            r5.<init>()     // Catch: java.lang.Throwable -> L56
        L3e:
            r5.add(r3)     // Catch: java.lang.Throwable -> L7f
        L41:
            int r4 = r4 + 1
            r6 = r5
            goto La
        L45:
            int r7 = com.android.server.am.ActivityManagerService.HIDDEN_APP_MIN_ADJ     // Catch: java.lang.Throwable -> L56
            if (r1 < r7) goto L5a
            r7 = 400(0x190, float:5.6E-43)
            r3.importance = r7     // Catch: java.lang.Throwable -> L56
            int r7 = com.android.server.am.ActivityManagerService.HIDDEN_APP_MIN_ADJ     // Catch: java.lang.Throwable -> L56
            int r7 = r1 - r7
            int r7 = r7 + 1
            r3.lru = r7     // Catch: java.lang.Throwable -> L56
            goto L37
        L56:
            r7 = move-exception
            r5 = r6
        L58:
            monitor-exit(r10)     // Catch: java.lang.Throwable -> L7f
            throw r7
        L5a:
            int r7 = r10.HOME_APP_ADJ     // Catch: java.lang.Throwable -> L56
            if (r1 < r7) goto L66
            r7 = 400(0x190, float:5.6E-43)
            r3.importance = r7     // Catch: java.lang.Throwable -> L56
            r7 = 0
            r3.lru = r7     // Catch: java.lang.Throwable -> L56
            goto L37
        L66:
            int r7 = r10.SECONDARY_SERVER_ADJ     // Catch: java.lang.Throwable -> L56
            if (r1 < r7) goto L6f
            r7 = 300(0x12c, float:4.2E-43)
            r3.importance = r7     // Catch: java.lang.Throwable -> L56
            goto L37
        L6f:
            int r7 = r10.VISIBLE_APP_ADJ     // Catch: java.lang.Throwable -> L56
            if (r1 < r7) goto L78
            r7 = 200(0xc8, float:2.8E-43)
            r3.importance = r7     // Catch: java.lang.Throwable -> L56
            goto L37
        L78:
            r7 = 100
            r3.importance = r7     // Catch: java.lang.Throwable -> L56
            goto L37
        L7d:
            monitor-exit(r10)     // Catch: java.lang.Throwable -> L56
            return r6
        L7f:
            r7 = move-exception
            goto L58
        L81:
            r5 = r6
            goto L3e
        L83:
            r5 = r6
            goto L41
        */
        throw new UnsupportedOperationException("Method not decompiled: com.android.server.am.ActivityManagerService.getRunningAppProcesses():java.util.List");
    }

    protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        synchronized (this) {
            if (checkCallingPermission("android.permission.DUMP") != 0) {
                pw.println("Permission Denial: can't dump ActivityManager from from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid() + " without permission android.permission.DUMP");
                return;
            }
            if (args.length != 0 && "service".equals(args[0])) {
                dumpService(fd, pw, args);
                return;
            }
            pw.println("Activities in Current Activity Manager State:");
            dumpHistoryList(pw, this.mHistory, "  ", "Hist", true);
            pw.println(" ");
            pw.println("  Running activities (most recent first):");
            dumpHistoryList(pw, this.mLRUActivities, "  ", "Run", false);
            if (this.mWaitingVisibleActivities.size() > 0) {
                pw.println(" ");
                pw.println("  Activities waiting for another to become visible:");
                dumpHistoryList(pw, this.mWaitingVisibleActivities, "  ", "Wait", false);
            }
            if (this.mStoppingActivities.size() > 0) {
                pw.println(" ");
                pw.println("  Activities waiting to stop:");
                dumpHistoryList(pw, this.mStoppingActivities, "  ", "Stop", false);
            }
            if (this.mFinishingActivities.size() > 0) {
                pw.println(" ");
                pw.println("  Activities waiting to finish:");
                dumpHistoryList(pw, this.mFinishingActivities, "  ", "Fin", false);
            }
            pw.println(" ");
            pw.println("  mPausingActivity: " + this.mPausingActivity);
            pw.println("  mResumedActivity: " + this.mResumedActivity);
            pw.println("  mFocusedActivity: " + this.mFocusedActivity);
            pw.println("  mLastPausedActivity: " + this.mLastPausedActivity);
            if (this.mRecentTasks.size() > 0) {
                pw.println(" ");
                pw.println("Recent tasks in Current Activity Manager State:");
                int N = this.mRecentTasks.size();
                for (int i = 0; i < N; i++) {
                    TaskRecord tr = this.mRecentTasks.get(i);
                    pw.print("  * Recent #");
                    pw.print(i);
                    pw.print(": ");
                    pw.println(tr);
                    this.mRecentTasks.get(i).dump(pw, "    ");
                }
            }
            pw.println(" ");
            pw.println("  mCurTask: " + this.mCurTask);
            pw.println(" ");
            pw.println("Processes in Current Activity Manager State:");
            boolean needSep = false;
            int numPers = 0;
            for (SparseArray<ProcessRecord> procs : this.mProcessNames.getMap().values()) {
                int NA = procs.size();
                for (int ia = 0; ia < NA; ia++) {
                    if (!needSep) {
                        pw.println("  All known processes:");
                        needSep = true;
                    }
                    ProcessRecord r = procs.valueAt(ia);
                    pw.print(r.persistent ? "  *PERS*" : "  *APP*");
                    pw.print(" UID ");
                    pw.print(procs.keyAt(ia));
                    pw.print(" ");
                    pw.println(r);
                    r.dump(pw, "    ");
                    if (r.persistent) {
                        numPers++;
                    }
                }
            }
            if (this.mLRUProcesses.size() > 0) {
                if (needSep) {
                    pw.println(" ");
                }
                pw.println("  Running processes (most recent first):");
                dumpProcessList(pw, this.mLRUProcesses, "    ", "App ", "PERS", true);
                needSep = true;
            }
            synchronized (this.mPidsSelfLocked) {
                if (this.mPidsSelfLocked.size() > 0) {
                    if (needSep) {
                        pw.println(" ");
                    }
                    needSep = true;
                    pw.println("  PID mappings:");
                    for (int i2 = 0; i2 < this.mPidsSelfLocked.size(); i2++) {
                        pw.print("    PID #");
                        pw.print(this.mPidsSelfLocked.keyAt(i2));
                        pw.print(": ");
                        pw.println(this.mPidsSelfLocked.valueAt(i2));
                    }
                }
            }
            if (this.mForegroundProcesses.size() > 0) {
                if (needSep) {
                    pw.println(" ");
                }
                needSep = true;
                pw.println("  Foreground Processes:");
                for (int i3 = 0; i3 < this.mForegroundProcesses.size(); i3++) {
                    pw.print("    PID #");
                    pw.print(this.mForegroundProcesses.keyAt(i3));
                    pw.print(": ");
                    pw.println(this.mForegroundProcesses.valueAt(i3));
                }
            }
            if (this.mPersistentStartingProcesses.size() > 0) {
                if (needSep) {
                    pw.println(" ");
                }
                needSep = true;
                pw.println("  Persisent processes that are starting:");
                dumpProcessList(pw, this.mPersistentStartingProcesses, "    ", "Starting Norm", "Restarting PERS", false);
            }
            if (this.mStartingProcesses.size() > 0) {
                if (needSep) {
                    pw.println(" ");
                }
                needSep = true;
                pw.println("  Processes that are starting:");
                dumpProcessList(pw, this.mStartingProcesses, "    ", "Starting Norm", "Starting PERS", false);
            }
            if (this.mRemovedProcesses.size() > 0) {
                if (needSep) {
                    pw.println(" ");
                }
                needSep = true;
                pw.println("  Processes that are being removed:");
                dumpProcessList(pw, this.mRemovedProcesses, "    ", "Removed Norm", "Removed PERS", false);
            }
            if (this.mProcessesOnHold.size() > 0) {
                if (needSep) {
                    pw.println(" ");
                }
                needSep = true;
                pw.println("  Processes that are on old until the system is ready:");
                dumpProcessList(pw, this.mProcessesOnHold, "    ", "OnHold Norm", "OnHold PERS", false);
            }
            if (this.mProcessesToGc.size() > 0) {
                if (needSep) {
                    pw.println(" ");
                }
                needSep = true;
                pw.println("  Processes that are waiting to GC:");
                long now = SystemClock.uptimeMillis();
                for (int i4 = 0; i4 < this.mProcessesToGc.size(); i4++) {
                    ProcessRecord proc = this.mProcessesToGc.get(i4);
                    pw.print("    Process ");
                    pw.println(proc);
                    pw.print("      lowMem=");
                    pw.print(proc.reportLowMemory);
                    pw.print(", last gced=");
                    pw.print(now - proc.lastRequestedGc);
                    pw.print(" ms ago, last lowMwm=");
                    pw.print(now - proc.lastLowMemory);
                    pw.println(" ms ago");
                }
            }
            if (this.mProcessCrashTimes.getMap().size() > 0) {
                if (needSep) {
                    pw.println(" ");
                }
                needSep = true;
                pw.println("  Time since processes crashed:");
                long now2 = SystemClock.uptimeMillis();
                for (Map.Entry<String, SparseArray<Long>> procs2 : this.mProcessCrashTimes.getMap().entrySet()) {
                    SparseArray<Long> uids = procs2.getValue();
                    int N2 = uids.size();
                    for (int i5 = 0; i5 < N2; i5++) {
                        pw.print("    Process ");
                        pw.print(procs2.getKey());
                        pw.print(" uid ");
                        pw.print(uids.keyAt(i5));
                        pw.print(": last crashed ");
                        pw.print(now2 - uids.valueAt(i5).longValue());
                        pw.println(" ms ago");
                    }
                }
            }
            if (this.mBadProcesses.getMap().size() > 0) {
                if (needSep) {
                    pw.println(" ");
                }
                pw.println("  Bad processes:");
                for (Map.Entry<String, SparseArray<Long>> procs3 : this.mBadProcesses.getMap().entrySet()) {
                    SparseArray<Long> uids2 = procs3.getValue();
                    int N3 = uids2.size();
                    for (int i6 = 0; i6 < N3; i6++) {
                        pw.print("    Bad process ");
                        pw.print(procs3.getKey());
                        pw.print(" uid ");
                        pw.print(uids2.keyAt(i6));
                        pw.print(": crashed at time ");
                        pw.println(uids2.valueAt(i6));
                    }
                }
            }
            pw.println(" ");
            pw.println("  Total persistent processes: " + numPers);
            pw.println("  mHomeProcess: " + this.mHomeProcess);
            pw.println("  mConfiguration: " + this.mConfiguration);
            pw.println("  mStartRunning=" + this.mStartRunning + " mSystemReady=" + this.mSystemReady + " mBooting=" + this.mBooting + " mBooted=" + this.mBooted + " mFactoryTest=" + this.mFactoryTest);
            pw.println("  mSleeping=" + this.mSleeping + " mShuttingDown=" + this.mShuttingDown);
            pw.println("  mGoingToSleep=" + this.mGoingToSleep);
            pw.println("  mLaunchingActivity=" + this.mLaunchingActivity);
            pw.println("  mDebugApp=" + this.mDebugApp + "/orig=" + this.mOrigDebugApp + " mDebugTransient=" + this.mDebugTransient + " mOrigWaitForDebugger=" + this.mOrigWaitForDebugger);
            pw.println("  mAlwaysFinishActivities=" + this.mAlwaysFinishActivities + " mController=" + this.mController);
        }
    }

    protected void dumpService(FileDescriptor fd, PrintWriter pw, String[] args) {
        String componentNameString;
        ServiceRecord r;
        String[] newArgs;
        if (args.length == 1) {
            componentNameString = null;
            newArgs = EMPTY_STRING_ARRAY;
            r = null;
        } else {
            componentNameString = args[1];
            ComponentName componentName = ComponentName.unflattenFromString(componentNameString);
            r = componentName != null ? this.mServices.get(componentName) : null;
            newArgs = new String[args.length - 2];
            if (args.length > 2) {
                System.arraycopy(args, 2, newArgs, 0, args.length - 2);
            }
        }
        if (r != null) {
            dumpService(fd, pw, r, newArgs);
            return;
        }
        for (ServiceRecord r1 : this.mServices.values()) {
            if (componentNameString == null || r1.name.flattenToString().contains(componentNameString)) {
                dumpService(fd, pw, r1, newArgs);
            }
        }
    }

    private void dumpService(FileDescriptor fd, PrintWriter pw, ServiceRecord r, String[] args) {
        pw.println("  Service " + r.name.flattenToString());
        if (r.app != null && r.app.thread != null) {
            try {
                pw.flush();
                r.app.thread.dumpService(fd, r, args);
                pw.print("\n");
            } catch (RemoteException e) {
                pw.println("got a RemoteException while dumping the service");
            }
        }
    }

    void dumpBroadcasts(PrintWriter pw) {
        synchronized (this) {
            if (checkCallingPermission("android.permission.DUMP") != 0) {
                pw.println("Permission Denial: can't dump ActivityManager from from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid() + " without permission android.permission.DUMP");
                return;
            }
            pw.println("Broadcasts in Current Activity Manager State:");
            if (this.mRegisteredReceivers.size() > 0) {
                pw.println(" ");
                pw.println("  Registered Receivers:");
                for (ReceiverList r : this.mRegisteredReceivers.values()) {
                    pw.print("  * ");
                    pw.println(r);
                    r.dump(pw, "    ");
                }
            }
            pw.println(" ");
            pw.println("Receiver Resolver Table:");
            this.mReceiverResolver.dump(pw, "  ");
            if (this.mParallelBroadcasts.size() > 0 || this.mOrderedBroadcasts.size() > 0 || this.mPendingBroadcast != null) {
                if (this.mParallelBroadcasts.size() > 0) {
                    pw.println(" ");
                    pw.println("  Active broadcasts:");
                }
                for (int i = this.mParallelBroadcasts.size() - 1; i >= 0; i--) {
                    pw.println("  Broadcast #" + i + ":");
                    this.mParallelBroadcasts.get(i).dump(pw, "    ");
                }
                if (this.mOrderedBroadcasts.size() > 0) {
                    pw.println(" ");
                    pw.println("  Active serialized broadcasts:");
                }
                for (int i2 = this.mOrderedBroadcasts.size() - 1; i2 >= 0; i2--) {
                    pw.println("  Serialized Broadcast #" + i2 + ":");
                    this.mOrderedBroadcasts.get(i2).dump(pw, "    ");
                }
                pw.println(" ");
                pw.println("  Pending broadcast:");
                if (this.mPendingBroadcast != null) {
                    this.mPendingBroadcast.dump(pw, "    ");
                } else {
                    pw.println("    (null)");
                }
            }
            pw.println(" ");
            pw.println("  mBroadcastsScheduled=" + this.mBroadcastsScheduled);
            if (this.mStickyBroadcasts != null) {
                pw.println(" ");
                pw.println("  Sticky broadcasts:");
                StringBuilder sb = new StringBuilder(128);
                for (Map.Entry<String, ArrayList<Intent>> ent : this.mStickyBroadcasts.entrySet()) {
                    pw.print("  * Sticky action ");
                    pw.print(ent.getKey());
                    pw.println(":");
                    ArrayList<Intent> intents = ent.getValue();
                    int N = intents.size();
                    for (int i3 = 0; i3 < N; i3++) {
                        sb.setLength(0);
                        sb.append("    Intent: ");
                        intents.get(i3).toShortString(sb, true, false);
                        pw.println(sb.toString());
                        Bundle bundle = intents.get(i3).getExtras();
                        if (bundle != null) {
                            pw.print("      ");
                            pw.println(bundle.toString());
                        }
                    }
                }
            }
            pw.println(" ");
            pw.println("  mHandler:");
            this.mHandler.dump(new PrintWriterPrinter(pw), "    ");
        }
    }

    void dumpServices(PrintWriter pw) {
        synchronized (this) {
            if (checkCallingPermission("android.permission.DUMP") != 0) {
                pw.println("Permission Denial: can't dump ActivityManager from from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid() + " without permission android.permission.DUMP");
                return;
            }
            pw.println("Services in Current Activity Manager State:");
            boolean needSep = false;
            if (this.mServices.size() > 0) {
                pw.println("  Active services:");
                for (ServiceRecord r : this.mServices.values()) {
                    pw.print("  * ");
                    pw.println(r);
                    r.dump(pw, "    ");
                }
                needSep = true;
            }
            if (this.mPendingServices.size() > 0) {
                if (needSep) {
                    pw.println(" ");
                }
                pw.println("  Pending services:");
                for (int i = 0; i < this.mPendingServices.size(); i++) {
                    ServiceRecord r2 = this.mPendingServices.get(i);
                    pw.print("  * Pending ");
                    pw.println(r2);
                    r2.dump(pw, "    ");
                }
                needSep = true;
            }
            if (this.mRestartingServices.size() > 0) {
                if (needSep) {
                    pw.println(" ");
                }
                pw.println("  Restarting services:");
                for (int i2 = 0; i2 < this.mRestartingServices.size(); i2++) {
                    ServiceRecord r3 = this.mRestartingServices.get(i2);
                    pw.print("  * Restarting ");
                    pw.println(r3);
                    r3.dump(pw, "    ");
                }
                needSep = true;
            }
            if (this.mStoppingServices.size() > 0) {
                if (needSep) {
                    pw.println(" ");
                }
                pw.println("  Stopping services:");
                for (int i3 = 0; i3 < this.mStoppingServices.size(); i3++) {
                    ServiceRecord r4 = this.mStoppingServices.get(i3);
                    pw.print("  * Stopping ");
                    pw.println(r4);
                    r4.dump(pw, "    ");
                }
                needSep = true;
            }
            if (this.mServiceConnections.size() > 0) {
                if (needSep) {
                    pw.println(" ");
                }
                pw.println("  Connection bindings to services:");
                for (ConnectionRecord r5 : this.mServiceConnections.values()) {
                    pw.print("  * ");
                    pw.println(r5);
                    r5.dump(pw, "    ");
                }
            }
        }
    }

    void dumpProviders(PrintWriter pw) {
        synchronized (this) {
            if (checkCallingPermission("android.permission.DUMP") != 0) {
                pw.println("Permission Denial: can't dump ActivityManager from from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid() + " without permission android.permission.DUMP");
                return;
            }
            pw.println("Content Providers in Current Activity Manager State:");
            boolean needSep = false;
            if (this.mProvidersByClass.size() > 0) {
                if (0 != 0) {
                    pw.println(" ");
                }
                pw.println("  Published content providers (by class):");
                Iterator it = this.mProvidersByClass.entrySet().iterator();
                while (it.hasNext()) {
                    ContentProviderRecord r = (ContentProviderRecord) ((Map.Entry) it.next()).getValue();
                    pw.print("  * ");
                    pw.println(r);
                    r.dump(pw, "    ");
                }
                needSep = true;
            }
            if (this.mProvidersByName.size() > 0) {
                pw.println(" ");
                pw.println("  Authority to provider mappings:");
                for (Map.Entry e : this.mProvidersByName.entrySet()) {
                    ContentProviderRecord r2 = (ContentProviderRecord) e.getValue();
                    pw.print("  ");
                    pw.print(e.getKey());
                    pw.print(": ");
                    pw.println(r2);
                }
                needSep = true;
            }
            if (this.mLaunchingProviders.size() > 0) {
                if (needSep) {
                    pw.println(" ");
                }
                pw.println("  Launching content providers:");
                for (int i = this.mLaunchingProviders.size() - 1; i >= 0; i--) {
                    pw.print("  Launching #");
                    pw.print(i);
                    pw.print(": ");
                    pw.println(this.mLaunchingProviders.get(i));
                }
            }
            if (this.mGrantedUriPermissions.size() > 0) {
                pw.println();
                pw.println("Granted Uri Permissions:");
                for (int i2 = 0; i2 < this.mGrantedUriPermissions.size(); i2++) {
                    int uid = this.mGrantedUriPermissions.keyAt(i2);
                    HashMap<Uri, UriPermission> perms = this.mGrantedUriPermissions.valueAt(i2);
                    pw.print("  * UID ");
                    pw.print(uid);
                    pw.println(" holds:");
                    for (UriPermission perm : perms.values()) {
                        pw.print("    ");
                        pw.println(perm);
                        perm.dump(pw, "      ");
                    }
                }
            }
        }
    }

    void dumpSenders(PrintWriter pw) {
        synchronized (this) {
            if (checkCallingPermission("android.permission.DUMP") != 0) {
                pw.println("Permission Denial: can't dump ActivityManager from from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid() + " without permission android.permission.DUMP");
                return;
            }
            pw.println("Pending Intents in Current Activity Manager State:");
            if (this.mIntentSenderRecords.size() > 0) {
                Iterator<WeakReference<PendingIntentRecord>> it = this.mIntentSenderRecords.values().iterator();
                while (it.hasNext()) {
                    WeakReference<PendingIntentRecord> ref = it.next();
                    PendingIntentRecord rec = ref != null ? ref.get() : null;
                    if (rec != null) {
                        pw.print("  * ");
                        pw.println(rec);
                        rec.dump(pw, "    ");
                    } else {
                        pw.print("  * ");
                        pw.print(ref);
                    }
                }
            }
        }
    }

    private static final void dumpHistoryList(PrintWriter pw, List list, String prefix, String label, boolean complete) {
        TaskRecord lastTask = null;
        for (int i = list.size() - 1; i >= 0; i--) {
            HistoryRecord r = (HistoryRecord) list.get(i);
            boolean full = complete || !r.inHistory;
            if (lastTask != r.task) {
                lastTask = r.task;
                pw.print(prefix);
                pw.print(full ? "* " : "  ");
                pw.println(lastTask);
                if (full) {
                    lastTask.dump(pw, prefix + "  ");
                }
            }
            pw.print(prefix);
            pw.print(full ? "  * " : "    ");
            pw.print(label);
            pw.print(" #");
            pw.print(i);
            pw.print(": ");
            pw.println(r);
            if (full) {
                r.dump(pw, prefix + "      ");
            }
        }
    }

    private static final int dumpProcessList(PrintWriter pw, List list, String prefix, String normalLabel, String persistentLabel, boolean inclOomAdj) {
        int numPers = 0;
        for (int i = list.size() - 1; i >= 0; i--) {
            ProcessRecord r = (ProcessRecord) list.get(i);
            if (inclOomAdj) {
                Object[] objArr = new Object[7];
                objArr[0] = prefix;
                objArr[1] = r.persistent ? persistentLabel : normalLabel;
                objArr[2] = Integer.valueOf(i);
                objArr[3] = Integer.valueOf(r.setAdj);
                objArr[4] = Integer.valueOf(r.setSchedGroup);
                objArr[5] = r.toString();
                objArr[6] = r.adjType;
                pw.println(String.format("%s%s #%2d: adj=%4d/%d %s (%s)", objArr));
                if (r.adjSource != null || r.adjTarget != null) {
                    pw.println(prefix + "          " + r.adjTarget + " used by " + r.adjSource);
                }
            } else {
                Object[] objArr2 = new Object[4];
                objArr2[0] = prefix;
                objArr2[1] = r.persistent ? persistentLabel : normalLabel;
                objArr2[2] = Integer.valueOf(i);
                objArr2[3] = r.toString();
                pw.println(String.format("%s%s #%2d: %s", objArr2));
            }
            if (r.persistent) {
                numPers++;
            }
        }
        return numPers;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final void dumpApplicationMemoryUsage(FileDescriptor fd, PrintWriter pw, List list, String prefix, String[] args) {
        boolean isCheckinRequest = scanArgs(args, "--checkin");
        long uptime = SystemClock.uptimeMillis();
        long realtime = SystemClock.elapsedRealtime();
        if (isCheckinRequest) {
            pw.println(uptime + "," + realtime);
            pw.flush();
        } else {
            pw.println("Applications Memory Usage (kB):");
            pw.println("Uptime: " + uptime + " Realtime: " + realtime);
        }
        for (int i = list.size() - 1; i >= 0; i--) {
            ProcessRecord r = (ProcessRecord) list.get(i);
            if (r.thread != null) {
                if (!isCheckinRequest) {
                    pw.println("\n** MEMINFO in pid " + r.pid + " [" + r.processName + "] **");
                    pw.flush();
                }
                try {
                    r.thread.asBinder().dump(fd, args);
                } catch (RemoteException e) {
                    if (!isCheckinRequest) {
                        pw.println("Got RemoteException!");
                        pw.flush();
                    }
                }
            }
        }
    }

    private static boolean scanArgs(String[] args, String value) {
        if (args != null) {
            for (String arg : args) {
                if (value.equals(arg)) {
                    return true;
                }
            }
        }
        return false;
    }

    private final int indexOfTokenLocked(IBinder token) {
        int count = this.mHistory.size();
        for (int i = count - 1; i >= 0; i--) {
            Object o = this.mHistory.get(i);
            if (o == token) {
                int index = i;
                return index;
            }
        }
        return -1;
    }

    private final void killServicesLocked(ProcessRecord app, boolean allowRestart) {
        if (app.connections.size() > 0) {
            Iterator<ConnectionRecord> it = app.connections.iterator();
            while (it.hasNext()) {
                ConnectionRecord r = it.next();
                removeConnectionLocked(r, app, null);
            }
        }
        app.connections.clear();
        if (app.services.size() != 0) {
            Iterator it2 = app.services.iterator();
            while (it2.hasNext()) {
                ServiceRecord sr = (ServiceRecord) it2.next();
                synchronized (sr.stats.getBatteryStats()) {
                    sr.stats.stopLaunchedLocked();
                }
                sr.app = null;
                sr.executeNesting = 0;
                this.mStoppingServices.remove(sr);
                if (sr.bindings.size() > 0) {
                    for (IntentBindRecord b : sr.bindings.values()) {
                        b.binder = null;
                        b.hasBound = false;
                        b.received = false;
                        b.requested = false;
                    }
                }
                if (sr.crashCount >= 2) {
                    Log.w(TAG, "Service crashed " + sr.crashCount + " times, stopping: " + sr);
                    EventLog.writeEvent(LOG_AM_SERVICE_CRASHED_TOO_MUCH, Integer.valueOf(sr.crashCount), sr.shortName, Integer.valueOf(app.pid));
                    bringDownServiceLocked(sr, true);
                } else if (!allowRestart) {
                    bringDownServiceLocked(sr, true);
                } else {
                    scheduleServiceRestartLocked(sr);
                }
            }
            if (!allowRestart) {
                app.services.clear();
            }
        }
        int i = this.mStoppingServices.size();
        while (i > 0) {
            i--;
            if (this.mStoppingServices.get(i).app == app) {
                this.mStoppingServices.remove(i);
            }
        }
        app.executingServices.clear();
    }

    private final void removeDyingProviderLocked(ProcessRecord proc, ContentProviderRecord cpr) {
        synchronized (cpr) {
            cpr.launchingApp = null;
            cpr.notifyAll();
        }
        this.mProvidersByClass.remove(cpr.info.name);
        String[] names = cpr.info.authority.split(";");
        for (String str : names) {
            this.mProvidersByName.remove(str);
        }
        Iterator<ProcessRecord> cit = cpr.clients.iterator();
        while (cit.hasNext()) {
            ProcessRecord capp = cit.next();
            if (!capp.persistent && capp.thread != null && capp.pid != 0 && capp.pid != this.MY_PID) {
                Log.i(TAG, "Killing app " + capp.processName + " (pid " + capp.pid + ") because provider " + cpr.info.name + " is in dying process " + proc.processName);
                Process.killProcess(capp.pid);
            }
        }
        this.mLaunchingProviders.remove(cpr);
    }

    private final void cleanUpApplicationRecordLocked(ProcessRecord app, boolean restarting, int index) {
        if (index >= 0) {
            this.mLRUProcesses.remove(index);
        }
        if (app.crashDialog != null) {
            app.crashDialog.dismiss();
            app.crashDialog = null;
        }
        if (app.anrDialog != null) {
            app.anrDialog.dismiss();
            app.anrDialog = null;
        }
        if (app.waitDialog != null) {
            app.waitDialog.dismiss();
            app.waitDialog = null;
        }
        app.crashing = false;
        app.notResponding = false;
        app.resetPackageList();
        app.thread = null;
        app.forcingToForeground = null;
        app.foregroundServices = false;
        killServicesLocked(app, true);
        boolean restart = false;
        int NL = this.mLaunchingProviders.size();
        if (!app.pubProviders.isEmpty()) {
            for (ContentProviderRecord cpr : app.pubProviders.values()) {
                cpr.provider = null;
                cpr.app = null;
                int i = 0;
                if (!app.bad) {
                    while (true) {
                        if (i >= NL) {
                            break;
                        }
                        if (this.mLaunchingProviders.get(i) != cpr) {
                            i++;
                        } else {
                            restart = true;
                            break;
                        }
                    }
                } else {
                    i = NL;
                }
                if (i >= NL) {
                    removeDyingProviderLocked(app, cpr);
                    NL = this.mLaunchingProviders.size();
                }
            }
            app.pubProviders.clear();
        }
        for (int i2 = 0; i2 < NL; i2++) {
            ContentProviderRecord cpr2 = (ContentProviderRecord) this.mLaunchingProviders.get(i2);
            if (cpr2.launchingApp == app) {
                if (!app.bad) {
                    restart = true;
                } else {
                    removeDyingProviderLocked(app, cpr2);
                    NL = this.mLaunchingProviders.size();
                }
            }
        }
        if (!app.conProviders.isEmpty()) {
            Iterator it = app.conProviders.iterator();
            while (it.hasNext()) {
                ((ContentProviderRecord) it.next()).clients.remove(app);
            }
            app.conProviders.clear();
        }
        skipCurrentReceiverLocked(app);
        if (app.receivers.size() > 0) {
            Iterator<ReceiverList> it2 = app.receivers.iterator();
            while (it2.hasNext()) {
                removeReceiverLocked(it2.next());
            }
            app.receivers.clear();
        }
        if (this.mBackupTarget != null && app.pid == this.mBackupTarget.app.pid) {
            Log.d(TAG, "App " + this.mBackupTarget.appInfo + " died during backup");
            try {
                IBackupManager bm = IBackupManager.Stub.asInterface(ServiceManager.getService("backup"));
                bm.agentDisconnected(app.info.packageName);
            } catch (RemoteException e) {
            }
        }
        if (!restarting) {
            if (!app.persistent) {
                this.mProcessNames.remove(app.processName, app.info.uid);
            } else if (!app.removed) {
                app.thread = null;
                app.forcingToForeground = null;
                app.foregroundServices = false;
                if (this.mPersistentStartingProcesses.indexOf(app) < 0) {
                    this.mPersistentStartingProcesses.add(app);
                    restart = true;
                }
            }
            this.mProcessesOnHold.remove(app);
            if (app == this.mHomeProcess) {
                this.mHomeProcess = null;
            }
            if (restart) {
                this.mProcessNames.put(app.processName, app.info.uid, app);
                startProcessLocked(app, "restart", app.processName);
            } else if (app.pid > 0 && app.pid != this.MY_PID) {
                synchronized (this.mPidsSelfLocked) {
                    this.mPidsSelfLocked.remove(app.pid);
                    this.mHandler.removeMessages(20, app);
                }
                app.setPid(0);
            }
        }
    }

    ActivityManager.RunningServiceInfo makeRunningServiceInfoLocked(ServiceRecord r) {
        ActivityManager.RunningServiceInfo info = new ActivityManager.RunningServiceInfo();
        info.service = r.name;
        if (r.app != null) {
            info.pid = r.app.pid;
        }
        info.process = r.processName;
        info.foreground = r.isForeground;
        info.activeSince = r.createTime;
        info.started = r.startRequested;
        info.clientCount = r.connections.size();
        info.crashCount = r.crashCount;
        info.lastActivityTime = r.lastActivity;
        return info;
    }

    public List<ActivityManager.RunningServiceInfo> getServices(int maxNum, int flags) {
        ArrayList<ActivityManager.RunningServiceInfo> res;
        synchronized (this) {
            res = new ArrayList<>();
            if (this.mServices.size() > 0) {
                Iterator<ServiceRecord> it = this.mServices.values().iterator();
                while (it.hasNext() && res.size() < maxNum) {
                    res.add(makeRunningServiceInfoLocked(it.next()));
                }
            }
            for (int i = 0; i < this.mRestartingServices.size() && res.size() < maxNum; i++) {
                ServiceRecord r = this.mRestartingServices.get(i);
                ActivityManager.RunningServiceInfo info = makeRunningServiceInfoLocked(r);
                info.restarting = r.nextRestartTime;
                res.add(info);
            }
        }
        return res;
    }

    private final ServiceRecord findServiceLocked(ComponentName name, IBinder token) {
        ServiceRecord r = this.mServices.get(name);
        if (r == token) {
            return r;
        }
        return null;
    }

    private final class ServiceLookupResult {
        final String permission;
        final ServiceRecord record;

        ServiceLookupResult(ServiceRecord _record, String _permission) {
            this.record = _record;
            this.permission = _permission;
        }
    }

    private ServiceLookupResult findServiceLocked(Intent service, String resolvedType) {
        ServiceRecord r = null;
        if (service.getComponent() != null) {
            ServiceRecord r2 = this.mServices.get(service.getComponent());
            r = r2;
        }
        if (r == null) {
            Intent.FilterComparison filter = new Intent.FilterComparison(service);
            ServiceRecord r3 = this.mServicesByIntent.get(filter);
            r = r3;
        }
        if (r == null) {
            try {
                ResolveInfo rInfo = ActivityThread.getPackageManager().resolveService(service, resolvedType, 0);
                ServiceInfo sInfo = rInfo != null ? rInfo.serviceInfo : null;
                if (sInfo == null) {
                    return null;
                }
                ComponentName name = new ComponentName(sInfo.applicationInfo.packageName, sInfo.name);
                r = this.mServices.get(name);
            } catch (RemoteException e) {
            }
        }
        if (r == null) {
            return null;
        }
        int callingPid = Binder.getCallingPid();
        int callingUid = Binder.getCallingUid();
        if (checkComponentPermission(r.permission, callingPid, callingUid, r.exported ? -1 : r.appInfo.uid) != 0) {
            Log.w(TAG, "Permission Denial: Accessing service " + r.name + " from pid=" + callingPid + ", uid=" + callingUid + " requires " + r.permission);
            return new ServiceLookupResult(null, r.permission);
        }
        return new ServiceLookupResult(r, null);
    }

    private class ServiceRestarter implements Runnable {
        private ServiceRecord mService;

        private ServiceRestarter() {
        }

        void setService(ServiceRecord service) {
            this.mService = service;
        }

        @Override // java.lang.Runnable
        public void run() {
            synchronized (ActivityManagerService.this) {
                ActivityManagerService.this.performServiceRestartLocked(this.mService);
            }
        }
    }

    private ServiceLookupResult retrieveServiceLocked(Intent service, String resolvedType, int callingPid, int callingUid) {
        BatteryStatsImpl.Uid.Pkg.Serv ss;
        if (service.getComponent() != null) {
            this.mServices.get(service.getComponent());
        }
        ServiceRecord r = this.mServicesByIntent.get(new Intent.FilterComparison(service));
        if (r == null) {
            try {
                ResolveInfo rInfo = ActivityThread.getPackageManager().resolveService(service, resolvedType, STOCK_PM_FLAGS);
                ServiceInfo sInfo = rInfo != null ? rInfo.serviceInfo : null;
                if (sInfo == null) {
                    Log.w(TAG, "Unable to start service " + service + ": not found");
                    return null;
                }
                ComponentName name = new ComponentName(sInfo.applicationInfo.packageName, sInfo.name);
                ServiceRecord r2 = this.mServices.get(name);
                if (r2 == null) {
                    try {
                        Intent.FilterComparison filter = new Intent.FilterComparison(service.cloneFilter());
                        try {
                            ServiceRestarter res = new ServiceRestarter();
                            BatteryStatsImpl stats = this.mBatteryStatsService.getActiveStatistics();
                            synchronized (stats) {
                                ss = stats.getServiceStatsLocked(sInfo.applicationInfo.uid, sInfo.packageName, sInfo.name);
                            }
                            r = new ServiceRecord(ss, name, filter, sInfo, res);
                            try {
                                res.setService(r);
                                this.mServices.put(name, r);
                                this.mServicesByIntent.put(filter, r);
                                int N = this.mPendingServices.size();
                                int i = 0;
                                while (i < N) {
                                    ServiceRecord pr = this.mPendingServices.get(i);
                                    if (pr.name.equals(name)) {
                                        this.mPendingServices.remove(i);
                                        i--;
                                        N--;
                                    }
                                    i++;
                                }
                            } catch (RemoteException e) {
                            }
                        } catch (RemoteException e2) {
                            r = r2;
                        }
                    } catch (RemoteException e3) {
                        r = r2;
                    }
                } else {
                    r = r2;
                }
            } catch (RemoteException e4) {
            }
        }
        if (r == null) {
            return null;
        }
        if (checkComponentPermission(r.permission, callingPid, callingUid, r.exported ? -1 : r.appInfo.uid) != 0) {
            Log.w(TAG, "Permission Denial: Accessing service " + r.name + " from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid() + " requires " + r.permission);
            return new ServiceLookupResult(null, r.permission);
        }
        return new ServiceLookupResult(r, null);
    }

    private final void bumpServiceExecutingLocked(ServiceRecord r) {
        long now = SystemClock.uptimeMillis();
        if (r.executeNesting == 0 && r.app != null) {
            if (r.app.executingServices.size() == 0) {
                Message msg = this.mHandler.obtainMessage(12);
                msg.obj = r.app;
                this.mHandler.sendMessageAtTime(msg, 20000 + now);
            }
            r.app.executingServices.add(r);
        }
        r.executeNesting++;
        r.executingStart = now;
    }

    private final void sendServiceArgsLocked(ServiceRecord r, boolean oomAdjusted) {
        int N = r.startArgs.size();
        if (N != 0) {
            int BASEID = (r.lastStartId - N) + 1;
            int i = 0;
            while (i < N) {
                try {
                    Intent args = r.startArgs.get(i);
                    bumpServiceExecutingLocked(r);
                    if (!oomAdjusted) {
                        oomAdjusted = true;
                        updateOomAdjLocked(r.app);
                    }
                    r.app.thread.scheduleServiceArgs(r, BASEID + i, args);
                    i++;
                } catch (Exception e) {
                }
            }
            if (i == N) {
                r.startArgs.clear();
                return;
            }
            while (i > 0) {
                r.startArgs.remove(0);
                i--;
            }
        }
    }

    private final boolean requestServiceBindingLocked(ServiceRecord r, IntentBindRecord i, boolean rebind) {
        if (r.app == null || r.app.thread == null) {
            return false;
        }
        if ((!i.requested || rebind) && i.apps.size() > 0) {
            try {
                bumpServiceExecutingLocked(r);
                r.app.thread.scheduleBindService(r, i.intent.getIntent(), rebind);
                if (!rebind) {
                    i.requested = true;
                }
                i.hasBound = true;
                i.doRebind = false;
            } catch (RemoteException e) {
                return false;
            }
        }
        return true;
    }

    private final void requestServiceBindingsLocked(ServiceRecord r) {
        for (IntentBindRecord i : r.bindings.values()) {
            if (!requestServiceBindingLocked(r, i, false)) {
                return;
            }
        }
    }

    private final void realStartServiceLocked(ServiceRecord r, ProcessRecord app) throws RemoteException {
        if (app.thread == null) {
            throw new RemoteException();
        }
        r.app = app;
        long uptimeMillis = SystemClock.uptimeMillis();
        r.lastActivity = uptimeMillis;
        r.restartTime = uptimeMillis;
        app.services.add(r);
        bumpServiceExecutingLocked(r);
        updateLRUListLocked(app, true);
        boolean created = false;
        try {
            EventLog.writeEvent(LOG_AM_CREATE_SERVICE, Integer.valueOf(System.identityHashCode(r)), r.shortName, r.intent.getIntent().toString(), Integer.valueOf(r.app.pid));
            synchronized (r.stats.getBatteryStats()) {
                r.stats.startLaunchedLocked();
            }
            ensurePackageDexOpt(r.serviceInfo.packageName);
            app.thread.scheduleCreateService(r, r.serviceInfo);
            created = true;
            requestServiceBindingsLocked(r);
            sendServiceArgsLocked(r, true);
        } finally {
            if (!created) {
                app.services.remove(r);
                scheduleServiceRestartLocked(r);
            }
        }
    }

    private final void scheduleServiceRestartLocked(ServiceRecord r) {
        boolean repeat;
        long now = SystemClock.uptimeMillis();
        r.totalRestartCount++;
        if (r.restartDelay == 0) {
            r.restartCount++;
            r.restartDelay = 5000L;
        } else if (now > r.restartTime + 60000) {
            r.restartCount = 1;
            r.restartDelay = 5000L;
        } else {
            r.restartDelay *= 4;
        }
        r.nextRestartTime = r.restartDelay + now;
        do {
            repeat = false;
            int i = this.mRestartingServices.size() - 1;
            while (true) {
                if (i >= 0) {
                    ServiceRecord r2 = this.mRestartingServices.get(i);
                    if (r2 == r || r.nextRestartTime < r2.nextRestartTime - 10000 || r.nextRestartTime >= r2.nextRestartTime + 10000) {
                        i--;
                    } else {
                        r.nextRestartTime = r2.nextRestartTime + 10000;
                        r.restartDelay = r.nextRestartTime - now;
                        repeat = true;
                        break;
                    }
                } else {
                    break;
                }
            }
        } while (repeat);
        if (!this.mRestartingServices.contains(r)) {
            this.mRestartingServices.add(r);
        }
        this.mHandler.removeCallbacks(r.restarter);
        this.mHandler.postAtTime(r.restarter, r.nextRestartTime);
        r.nextRestartTime = SystemClock.uptimeMillis() + r.restartDelay;
        Log.w(TAG, "Scheduling restart of crashed service " + r.shortName + " in " + r.restartDelay + "ms");
        EventLog.writeEvent(LOG_AM_SCHEDULE_SERVICE_RESTART, r.shortName, Long.valueOf(r.restartDelay));
        Message msg = Message.obtain();
        msg.what = 18;
        msg.obj = r;
        this.mHandler.sendMessage(msg);
    }

    final void performServiceRestartLocked(ServiceRecord r) {
        if (this.mRestartingServices.contains(r)) {
            bringUpServiceLocked(r, r.intent.getIntent().getFlags(), true);
        }
    }

    private final boolean unscheduleServiceRestartLocked(ServiceRecord r) {
        if (r.restartDelay == 0) {
            return false;
        }
        r.resetRestartCounter();
        this.mRestartingServices.remove(r);
        this.mHandler.removeCallbacks(r.restarter);
        return true;
    }

    private final boolean bringUpServiceLocked(ServiceRecord r, int intentFlags, boolean whileRestarting) {
        if (r.app != null) {
            sendServiceArgsLocked(r, false);
            return true;
        }
        if (!whileRestarting && r.restartDelay > 0) {
            return true;
        }
        this.mRestartingServices.remove(r);
        String appName = r.processName;
        ProcessRecord app = getProcessRecordLocked(appName, r.appInfo.uid);
        if (app != null && app.thread != null) {
            try {
                realStartServiceLocked(r, app);
                return true;
            } catch (RemoteException e) {
                Log.w(TAG, "Exception when starting service " + r.shortName, e);
            }
        }
        if (!this.mPendingServices.contains(r)) {
            if (startProcessLocked(appName, r.appInfo, true, intentFlags, "service", r.name) == null) {
                Log.w(TAG, "Unable to launch app " + r.appInfo.packageName + "/" + r.appInfo.uid + " for service " + r.intent.getIntent() + ": process is bad");
                bringDownServiceLocked(r, true);
                return false;
            }
            this.mPendingServices.add(r);
        }
        return true;
    }

    private final void bringDownServiceLocked(ServiceRecord r, boolean force) {
        if (force || !r.startRequested) {
            if (r.connections.size() > 0) {
                if (!force) {
                    for (ConnectionRecord cr : r.connections.values()) {
                        if ((cr.flags & 1) != 0) {
                            return;
                        }
                    }
                }
                for (ConnectionRecord c : r.connections.values()) {
                    try {
                        c.conn.connected(r.name, (IBinder) null);
                    } catch (Exception e) {
                        Log.w(TAG, "Failure disconnecting service " + r.name + " to connection " + c.conn.asBinder() + " (in " + c.binding.client.processName + ")", e);
                    }
                }
            }
            if (r.bindings.size() > 0 && r.app != null && r.app.thread != null) {
                for (IntentBindRecord ibr : r.bindings.values()) {
                    if (r.app != null && r.app.thread != null && ibr.hasBound) {
                        try {
                            bumpServiceExecutingLocked(r);
                            updateOomAdjLocked(r.app);
                            ibr.hasBound = false;
                            r.app.thread.scheduleUnbindService(r, ibr.intent.getIntent());
                        } catch (Exception e2) {
                            Log.w(TAG, "Exception when unbinding service " + r.shortName, e2);
                            serviceDoneExecutingLocked(r, true);
                        }
                    }
                }
            }
            Object[] objArr = new Object[3];
            objArr[0] = Integer.valueOf(System.identityHashCode(r));
            objArr[1] = r.shortName;
            objArr[2] = Integer.valueOf(r.app != null ? r.app.pid : -1);
            EventLog.writeEvent(LOG_AM_DESTROY_SERVICE, objArr);
            this.mServices.remove(r.name);
            this.mServicesByIntent.remove(r.intent);
            r.totalRestartCount = 0;
            unscheduleServiceRestartLocked(r);
            int N = this.mPendingServices.size();
            int i = 0;
            while (i < N) {
                if (this.mPendingServices.get(i) == r) {
                    this.mPendingServices.remove(i);
                    i--;
                    N--;
                }
                i++;
            }
            if (r.app != null) {
                synchronized (r.stats.getBatteryStats()) {
                    r.stats.stopLaunchedLocked();
                }
                r.app.services.remove(r);
                if (r.app.thread != null) {
                    updateServiceForegroundLocked(r.app, false);
                    try {
                        Log.i(TAG, "Stopping service: " + r.shortName);
                        bumpServiceExecutingLocked(r);
                        this.mStoppingServices.add(r);
                        updateOomAdjLocked(r.app);
                        r.app.thread.scheduleStopService(r);
                    } catch (Exception e3) {
                        Log.w(TAG, "Exception when stopping service " + r.shortName, e3);
                        serviceDoneExecutingLocked(r, true);
                    }
                }
            }
        }
    }

    ComponentName startServiceLocked(IApplicationThread caller, Intent service, String resolvedType, int callingPid, int callingUid) {
        ComponentName componentName;
        synchronized (this) {
            if (caller != null) {
                ProcessRecord callerApp = getRecordForAppLocked(caller);
                if (callerApp == null) {
                    throw new SecurityException("Unable to find app for caller " + caller + " (pid=" + Binder.getCallingPid() + ") when starting service " + service);
                }
            }
            ServiceLookupResult res = retrieveServiceLocked(service, resolvedType, callingPid, callingUid);
            if (res == null) {
                componentName = null;
            } else if (res.record == null) {
                componentName = new ComponentName("!", res.permission != null ? res.permission : "private to package");
            } else {
                ServiceRecord r = res.record;
                if (unscheduleServiceRestartLocked(r)) {
                }
                r.startRequested = true;
                r.startArgs.add(service);
                r.lastStartId++;
                if (r.lastStartId < 1) {
                    r.lastStartId = 1;
                }
                r.lastActivity = SystemClock.uptimeMillis();
                synchronized (r.stats.getBatteryStats()) {
                    r.stats.startRunningLocked();
                }
                if (!bringUpServiceLocked(r, service.getFlags(), false)) {
                    componentName = new ComponentName("!", "Service process is bad");
                } else {
                    componentName = r.name;
                }
            }
        }
        return componentName;
    }

    public ComponentName startService(IApplicationThread caller, Intent service, String resolvedType) {
        ComponentName res;
        if (service != null && service.hasFileDescriptors()) {
            throw new IllegalArgumentException("File descriptors passed in Intent");
        }
        synchronized (this) {
            int callingPid = Binder.getCallingPid();
            int callingUid = Binder.getCallingUid();
            long origId = Binder.clearCallingIdentity();
            res = startServiceLocked(caller, service, resolvedType, callingPid, callingUid);
            Binder.restoreCallingIdentity(origId);
        }
        return res;
    }

    ComponentName startServiceInPackage(int uid, Intent service, String resolvedType) {
        ComponentName res;
        synchronized (this) {
            long origId = Binder.clearCallingIdentity();
            res = startServiceLocked(null, service, resolvedType, -1, uid);
            Binder.restoreCallingIdentity(origId);
        }
        return res;
    }

    public int stopService(IApplicationThread caller, Intent service, String resolvedType) {
        if (service != null && service.hasFileDescriptors()) {
            throw new IllegalArgumentException("File descriptors passed in Intent");
        }
        synchronized (this) {
            ProcessRecord callerApp = getRecordForAppLocked(caller);
            if (caller != null && callerApp == null) {
                throw new SecurityException("Unable to find app for caller " + caller + " (pid=" + Binder.getCallingPid() + ") when stopping service " + service);
            }
            ServiceLookupResult r = findServiceLocked(service, resolvedType);
            if (r == null) {
                return 0;
            }
            if (r.record != null) {
                synchronized (r.record.stats.getBatteryStats()) {
                    r.record.stats.stopRunningLocked();
                }
                r.record.startRequested = false;
                long origId = Binder.clearCallingIdentity();
                bringDownServiceLocked(r.record, false);
                Binder.restoreCallingIdentity(origId);
                return 1;
            }
            return -1;
        }
    }

    public IBinder peekService(Intent service, String resolvedType) {
        if (service != null && service.hasFileDescriptors()) {
            throw new IllegalArgumentException("File descriptors passed in Intent");
        }
        IBinder ret = null;
        synchronized (this) {
            ServiceLookupResult r = findServiceLocked(service, resolvedType);
            if (r != null) {
                if (r.record == null) {
                    throw new SecurityException("Permission Denial: Accessing service " + r.record.name + " from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid() + " requires " + r.permission);
                }
                IntentBindRecord ib = r.record.bindings.get(r.record.intent);
                if (ib != null) {
                    ret = ib.binder;
                }
            }
        }
        return ret;
    }

    public boolean stopServiceToken(ComponentName className, IBinder token, int startId) {
        synchronized (this) {
            ServiceRecord r = findServiceLocked(className, token);
            if (r == null || (startId >= 0 && r.lastStartId != startId)) {
                return false;
            }
            synchronized (r.stats.getBatteryStats()) {
                r.stats.stopRunningLocked();
                r.startRequested = false;
            }
            long origId = Binder.clearCallingIdentity();
            bringDownServiceLocked(r, false);
            Binder.restoreCallingIdentity(origId);
            return true;
        }
    }

    public void setServiceForeground(ComponentName className, IBinder token, boolean isForeground) {
        synchronized (this) {
            ServiceRecord r = findServiceLocked(className, token);
            if (r != null && r.isForeground != isForeground) {
                long origId = Binder.clearCallingIdentity();
                r.isForeground = isForeground;
                if (r.app != null) {
                    updateServiceForegroundLocked(r.app, true);
                }
                Binder.restoreCallingIdentity(origId);
            }
        }
    }

    public void updateServiceForegroundLocked(ProcessRecord proc, boolean oomAdj) {
        boolean anyForeground = false;
        Iterator i$ = proc.services.iterator();
        while (true) {
            if (!i$.hasNext()) {
                break;
            }
            ServiceRecord sr = (ServiceRecord) i$.next();
            if (sr.isForeground) {
                anyForeground = true;
                break;
            }
        }
        if (anyForeground != proc.foregroundServices) {
            proc.foregroundServices = anyForeground;
            if (oomAdj) {
                updateOomAdjLocked();
            }
        }
    }

    public int bindService(IApplicationThread caller, IBinder token, Intent service, String resolvedType, IServiceConnection connection, int flags) {
        if (service != null && service.hasFileDescriptors()) {
            throw new IllegalArgumentException("File descriptors passed in Intent");
        }
        synchronized (this) {
            ProcessRecord callerApp = getRecordForAppLocked(caller);
            if (callerApp == null) {
                throw new SecurityException("Unable to find app for caller " + caller + " (pid=" + Binder.getCallingPid() + ") when binding service " + service);
            }
            HistoryRecord activity = null;
            if (token != null) {
                int aindex = indexOfTokenLocked(token);
                if (aindex < 0) {
                    Log.w(TAG, "Binding with unknown activity: " + token);
                    return 0;
                }
                activity = (HistoryRecord) this.mHistory.get(aindex);
            }
            ServiceLookupResult res = retrieveServiceLocked(service, resolvedType, Binder.getCallingPid(), Binder.getCallingUid());
            if (res == null) {
                return 0;
            }
            if (res.record == null) {
                return -1;
            }
            ServiceRecord s = res.record;
            long origId = Binder.clearCallingIdentity();
            if (unscheduleServiceRestartLocked(s)) {
            }
            AppBindRecord b = s.retrieveAppBindingLocked(service, callerApp);
            ConnectionRecord c = new ConnectionRecord(b, activity, connection, flags);
            IBinder binder = connection.asBinder();
            s.connections.put(binder, c);
            b.connections.add(c);
            if (activity != null) {
                if (activity.connections == null) {
                    activity.connections = new HashSet<>();
                }
                activity.connections.add(c);
            }
            b.client.connections.add(c);
            this.mServiceConnections.put(binder, c);
            if ((flags & 1) != 0) {
                s.lastActivity = SystemClock.uptimeMillis();
                if (!bringUpServiceLocked(s, service.getFlags(), false)) {
                    return 0;
                }
            }
            if (s.app != null) {
                updateOomAdjLocked(s.app);
            }
            if (s.app != null && b.intent.received) {
                try {
                    c.conn.connected(s.name, b.intent.binder);
                } catch (Exception e) {
                    Log.w(TAG, "Failure sending service " + s.shortName + " to connection " + c.conn.asBinder() + " (in " + c.binding.client.processName + ")", e);
                }
                if (b.intent.apps.size() == 1 && b.intent.doRebind) {
                    requestServiceBindingLocked(s, b.intent, true);
                }
            } else if (!b.intent.requested) {
                requestServiceBindingLocked(s, b.intent, false);
            }
            Binder.restoreCallingIdentity(origId);
            return 1;
        }
    }

    private void removeConnectionLocked(ConnectionRecord c, ProcessRecord skipApp, HistoryRecord skipAct) {
        IBinder binder = c.conn.asBinder();
        AppBindRecord b = c.binding;
        ServiceRecord s = b.service;
        s.connections.remove(binder);
        b.connections.remove(c);
        if (c.activity != null && c.activity != skipAct && c.activity.connections != null) {
            c.activity.connections.remove(c);
        }
        if (b.client != skipApp) {
            b.client.connections.remove(c);
        }
        this.mServiceConnections.remove(binder);
        if (b.connections.size() == 0) {
            b.intent.apps.remove(b.client);
        }
        if (s.app != null && s.app.thread != null && b.intent.apps.size() == 0 && b.intent.hasBound) {
            try {
                bumpServiceExecutingLocked(s);
                updateOomAdjLocked(s.app);
                b.intent.hasBound = false;
                b.intent.doRebind = false;
                s.app.thread.scheduleUnbindService(s, b.intent.intent.getIntent());
            } catch (Exception e) {
                Log.w(TAG, "Exception when unbinding service " + s.shortName, e);
                serviceDoneExecutingLocked(s, true);
            }
        }
        if ((c.flags & 1) != 0) {
            bringDownServiceLocked(s, false);
        }
    }

    public boolean unbindService(IServiceConnection connection) {
        synchronized (this) {
            IBinder binder = connection.asBinder();
            ConnectionRecord r = this.mServiceConnections.get(binder);
            if (r == null) {
                Log.w(TAG, "Unbind failed: could not find connection for " + connection.asBinder());
                return false;
            }
            long origId = Binder.clearCallingIdentity();
            removeConnectionLocked(r, null, null);
            if (r.binding.service.app != null) {
                updateOomAdjLocked(r.binding.service.app);
            }
            Binder.restoreCallingIdentity(origId);
            return true;
        }
    }

    public void publishService(IBinder token, Intent intent, IBinder service) {
        if (intent != null && intent.hasFileDescriptors()) {
            throw new IllegalArgumentException("File descriptors passed in Intent");
        }
        synchronized (this) {
            if (!(token instanceof ServiceRecord)) {
                throw new IllegalArgumentException("Invalid service token");
            }
            ServiceRecord r = (ServiceRecord) token;
            long origId = Binder.clearCallingIdentity();
            if (r != null) {
                Intent.FilterComparison filter = new Intent.FilterComparison(intent);
                IntentBindRecord b = r.bindings.get(filter);
                if (b != null && !b.received) {
                    b.binder = service;
                    b.requested = true;
                    b.received = true;
                    if (r.connections.size() > 0) {
                        for (ConnectionRecord c : r.connections.values()) {
                            if (filter.equals(c.binding.intent.intent)) {
                                try {
                                    c.conn.connected(r.name, service);
                                } catch (Exception e) {
                                    Log.w(TAG, "Failure sending service " + r.name + " to connection " + c.conn.asBinder() + " (in " + c.binding.client.processName + ")", e);
                                }
                            }
                        }
                    }
                }
                serviceDoneExecutingLocked(r, this.mStoppingServices.contains(r));
                Binder.restoreCallingIdentity(origId);
            }
        }
    }

    public void unbindFinished(IBinder token, Intent intent, boolean doRebind) {
        if (intent != null && intent.hasFileDescriptors()) {
            throw new IllegalArgumentException("File descriptors passed in Intent");
        }
        synchronized (this) {
            if (!(token instanceof ServiceRecord)) {
                throw new IllegalArgumentException("Invalid service token");
            }
            ServiceRecord r = (ServiceRecord) token;
            long origId = Binder.clearCallingIdentity();
            if (r != null) {
                Intent.FilterComparison filter = new Intent.FilterComparison(intent);
                IntentBindRecord b = r.bindings.get(filter);
                if (b != null) {
                    if (b.apps.size() > 0) {
                        requestServiceBindingLocked(r, b, true);
                    } else {
                        b.doRebind = true;
                    }
                }
                serviceDoneExecutingLocked(r, this.mStoppingServices.contains(r));
                Binder.restoreCallingIdentity(origId);
            }
        }
    }

    public void serviceDoneExecuting(IBinder token) {
        synchronized (this) {
            if (!(token instanceof ServiceRecord)) {
                throw new IllegalArgumentException("Invalid service token");
            }
            ServiceRecord r = (ServiceRecord) token;
            boolean inStopping = this.mStoppingServices.contains(token);
            if (r != null) {
                if (r != token) {
                    Log.w(TAG, "Done executing service " + r.name + " with incorrect token: given " + token + ", expected " + r);
                } else {
                    long origId = Binder.clearCallingIdentity();
                    serviceDoneExecutingLocked(r, inStopping);
                    Binder.restoreCallingIdentity(origId);
                }
            } else {
                Log.w(TAG, "Done executing unknown service " + r.name + " with token " + token);
            }
        }
    }

    public void serviceDoneExecutingLocked(ServiceRecord r, boolean inStopping) {
        r.executeNesting--;
        if (r.executeNesting <= 0 && r.app != null) {
            r.app.executingServices.remove(r);
            if (r.app.executingServices.size() == 0) {
                this.mHandler.removeMessages(12, r.app);
            }
            if (inStopping) {
                this.mStoppingServices.remove(r);
            }
            updateOomAdjLocked(r.app);
        }
    }

    void serviceTimeout(ProcessRecord proc) {
        synchronized (this) {
            if (proc.executingServices.size() != 0 && proc.thread != null) {
                long maxTime = SystemClock.uptimeMillis() - 20000;
                Iterator<ServiceRecord> it = proc.executingServices.iterator();
                ServiceRecord timeout = null;
                long nextTime = 0;
                while (true) {
                    if (!it.hasNext()) {
                        break;
                    }
                    ServiceRecord sr = it.next();
                    if (sr.executingStart < maxTime) {
                        timeout = sr;
                        break;
                    } else if (sr.executingStart > nextTime) {
                        nextTime = sr.executingStart;
                    }
                }
                if (timeout != null && this.mLRUProcesses.contains(proc)) {
                    Log.w(TAG, "Timeout executing service: " + timeout);
                    appNotRespondingLocked(proc, null, null, "Executing service " + timeout.name);
                } else {
                    Message msg = this.mHandler.obtainMessage(12);
                    msg.obj = proc;
                    this.mHandler.sendMessageAtTime(msg, nextTime + 20000);
                }
            }
        }
    }

    public boolean bindBackupAgent(ApplicationInfo app, int backupMode) {
        BatteryStatsImpl.Uid.Pkg.Serv ss;
        Log.v(TAG, "startBackupAgent: app=" + app + " mode=" + backupMode);
        enforceCallingPermission("android.permission.BACKUP", "startBackupAgent");
        synchronized (this) {
            BatteryStatsImpl stats = this.mBatteryStatsService.getActiveStatistics();
            synchronized (stats) {
                ss = stats.getServiceStatsLocked(app.uid, app.packageName, app.name);
            }
            BackupRecord r = new BackupRecord(ss, app, backupMode);
            ComponentName hostingName = new ComponentName(app.packageName, app.backupAgentName);
            ProcessRecord proc = startProcessLocked(app.processName, app, false, 0, "backup", hostingName);
            if (proc == null) {
                Log.e(TAG, "Unable to start backup agent process " + r);
                return false;
            }
            r.app = proc;
            this.mBackupTarget = r;
            this.mBackupAppName = app.packageName;
            updateOomAdjLocked(proc);
            if (proc.thread != null) {
                Log.v(TAG, "Agent proc already running: " + proc);
                try {
                    proc.thread.scheduleCreateBackupAgent(app, backupMode);
                } catch (RemoteException e) {
                }
            } else {
                Log.v(TAG, "Agent proc not running, waiting for attach");
            }
            return true;
        }
    }

    public void backupAgentCreated(String agentPackageName, IBinder agent) {
        Log.v(TAG, "backupAgentCreated: " + agentPackageName + " = " + agent);
        synchronized (this) {
            if (!agentPackageName.equals(this.mBackupAppName)) {
                Log.e(TAG, "Backup agent created for " + agentPackageName + " but not requested!");
                return;
            }
            long oldIdent = Binder.clearCallingIdentity();
            try {
                try {
                    try {
                        IBackupManager bm = IBackupManager.Stub.asInterface(ServiceManager.getService("backup"));
                        bm.agentConnected(agentPackageName, agent);
                    } catch (Exception e) {
                        Log.w(TAG, "Exception trying to deliver BackupAgent binding: ");
                        e.printStackTrace();
                        Binder.restoreCallingIdentity(oldIdent);
                    }
                } finally {
                    Binder.restoreCallingIdentity(oldIdent);
                }
            } catch (RemoteException e2) {
                Binder.restoreCallingIdentity(oldIdent);
            }
        }
    }

    public void unbindBackupAgent(ApplicationInfo appInfo) {
        Log.v(TAG, "unbindBackupAgent: " + appInfo);
        if (appInfo != null) {
            synchronized (this) {
                if (this.mBackupAppName == null) {
                    Log.w(TAG, "Unbinding backup agent with no active backup");
                    return;
                }
                if (!this.mBackupAppName.equals(appInfo.packageName)) {
                    Log.e(TAG, "Unbind of " + appInfo + " but is not the current backup target");
                    return;
                }
                ProcessRecord proc = this.mBackupTarget.app;
                this.mBackupTarget = null;
                this.mBackupAppName = null;
                updateOomAdjLocked(proc);
                if (proc.thread != null) {
                    try {
                        proc.thread.scheduleDestroyBackupAgent(appInfo);
                    } catch (Exception e) {
                        Log.e(TAG, "Exception when unbinding backup agent:");
                        e.printStackTrace();
                    }
                }
                return;
            }
        }
        Log.w(TAG, "unbind backup agent for null app");
    }

    private final List getStickies(String action, IntentFilter filter, List cur) {
        ContentResolver resolver = this.mContext.getContentResolver();
        ArrayList<Intent> list = this.mStickyBroadcasts.get(action);
        if (list == null) {
            return cur;
        }
        int N = list.size();
        for (int i = 0; i < N; i++) {
            Intent intent = list.get(i);
            if (filter.match(resolver, intent, true, TAG) >= 0) {
                if (cur == null) {
                    cur = new ArrayList();
                }
                cur.add(intent);
            }
        }
        return cur;
    }

    private final void scheduleBroadcastsLocked() {
        if (!this.mBroadcastsScheduled) {
            this.mHandler.sendEmptyMessage(7);
            this.mBroadcastsScheduled = true;
        }
    }

    public Intent registerReceiver(IApplicationThread caller, IIntentReceiver receiver, IntentFilter filter, String permission) {
        Intent sticky;
        synchronized (this) {
            ProcessRecord callerApp = null;
            if (caller != null) {
                callerApp = getRecordForAppLocked(caller);
                if (callerApp == null) {
                    throw new SecurityException("Unable to find app for caller " + caller + " (pid=" + Binder.getCallingPid() + ") when registering receiver " + receiver);
                }
            }
            List allSticky = null;
            Iterator actions = filter.actionsIterator();
            if (actions == null) {
                allSticky = getStickies(null, filter, null);
            } else {
                while (actions.hasNext()) {
                    String action = actions.next();
                    allSticky = getStickies(action, filter, allSticky);
                }
            }
            sticky = allSticky != null ? (Intent) allSticky.get(0) : null;
            if (receiver != null) {
                ReceiverList rl = (ReceiverList) this.mRegisteredReceivers.get(receiver.asBinder());
                if (rl == null) {
                    rl = new ReceiverList(this, callerApp, Binder.getCallingPid(), Binder.getCallingUid(), receiver);
                    if (rl.app != null) {
                        rl.app.receivers.add(rl);
                    } else {
                        try {
                            receiver.asBinder().linkToDeath(rl, 0);
                            rl.linkedToDeath = true;
                        } catch (RemoteException e) {
                        }
                    }
                    this.mRegisteredReceivers.put(receiver.asBinder(), rl);
                }
                BroadcastFilter bf = new BroadcastFilter(filter, rl, permission);
                rl.add(bf);
                if (!bf.debugCheck()) {
                    Log.w(TAG, "==> For Dynamic broadast");
                }
                this.mReceiverResolver.addFilter(bf);
                if (allSticky != null) {
                    ArrayList receivers = new ArrayList();
                    receivers.add(bf);
                    int N = allSticky.size();
                    for (int i = 0; i < N; i++) {
                        Intent intent = (Intent) allSticky.get(i);
                        BroadcastRecord r = new BroadcastRecord(intent, null, null, -1, -1, null, receivers, null, 0, null, null, false);
                        if (this.mParallelBroadcasts.size() == 0) {
                            scheduleBroadcastsLocked();
                        }
                        this.mParallelBroadcasts.add(r);
                    }
                }
            }
        }
        return sticky;
    }

    public void unregisterReceiver(IIntentReceiver receiver) {
        boolean doNext = false;
        synchronized (this) {
            ReceiverList rl = (ReceiverList) this.mRegisteredReceivers.get(receiver.asBinder());
            if (rl != null) {
                if (rl.curBroadcast != null) {
                    BroadcastRecord r = rl.curBroadcast;
                    doNext = finishReceiverLocked(receiver.asBinder(), r.resultCode, r.resultData, r.resultExtras, r.resultAbort, true);
                }
                if (rl.app != null) {
                    rl.app.receivers.remove(rl);
                }
                removeReceiverLocked(rl);
                if (rl.linkedToDeath) {
                    rl.linkedToDeath = false;
                    rl.receiver.asBinder().unlinkToDeath(rl, 0);
                }
            }
        }
        if (doNext) {
            long origId = Binder.clearCallingIdentity();
            processNextBroadcast(false);
            trimApplications();
            Binder.restoreCallingIdentity(origId);
        }
    }

    void removeReceiverLocked(ReceiverList rl) {
        this.mRegisteredReceivers.remove(rl.receiver.asBinder());
        int N = rl.size();
        for (int i = 0; i < N; i++) {
            this.mReceiverResolver.removeFilter(rl.get(i));
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final int broadcastIntentLocked(ProcessRecord callerApp, String callerPackage, Intent intent, String resolvedType, IIntentReceiver resultTo, int resultCode, String resultData, Bundle map, String requiredPermission, boolean ordered, boolean sticky, int callingPid, int callingUid) {
        String ssp;
        Intent intent2 = new Intent(intent);
        if (resultTo != null && !ordered) {
            Log.w(TAG, "Broadcast " + intent2 + " not ordered but result callback requested!");
        }
        boolean uidRemoved = "android.intent.action.UID_REMOVED".equals(intent2.getAction());
        if ("android.intent.action.PACKAGE_REMOVED".equals(intent2.getAction()) || "android.intent.action.PACKAGE_CHANGED".equals(intent2.getAction()) || uidRemoved) {
            if (checkComponentPermission("android.permission.BROADCAST_PACKAGE_REMOVED", callingPid, callingUid, -1) == 0) {
                if (uidRemoved) {
                    Bundle intentExtras = intent2.getExtras();
                    int uid = intentExtras != null ? intentExtras.getInt("android.intent.extra.UID") : -1;
                    if (uid >= 0) {
                        BatteryStatsImpl bs = this.mBatteryStatsService.getActiveStatistics();
                        synchronized (bs) {
                            bs.removeUidStatsLocked(uid);
                        }
                    }
                } else {
                    Uri data = intent2.getData();
                    if (data != null && (ssp = data.getSchemeSpecificPart()) != null && !intent2.getBooleanExtra("android.intent.extra.DONT_KILL_APP", false)) {
                        uninstallPackageLocked(ssp, intent2.getIntExtra("android.intent.extra.UID", -1), false);
                        AttributeCache ac = AttributeCache.instance();
                        if (ac != null) {
                            ac.removePackage(ssp);
                        }
                    }
                }
            } else {
                String msg = "Permission Denial: " + intent2.getAction() + " broadcast from " + callerPackage + " (pid=" + callingPid + ", uid=" + callingUid + ") requires android.permission.BROADCAST_PACKAGE_REMOVED";
                Log.w(TAG, msg);
                throw new SecurityException(msg);
            }
        }
        if ("android.intent.action.TIMEZONE_CHANGED".equals(intent2.getAction())) {
            this.mHandler.sendEmptyMessage(13);
        }
        if (callingUid != 1000 && callingUid != 1001 && callingUid != 2000 && callingUid != 0 && (callerApp == null || !callerApp.persistent)) {
            try {
                if (ActivityThread.getPackageManager().isProtectedBroadcast(intent2.getAction())) {
                    String msg2 = "Permission Denial: not allowed to send broadcast " + intent2.getAction() + " from pid=" + callingPid + ", uid=" + callingUid;
                    Log.w(TAG, msg2);
                    throw new SecurityException(msg2);
                }
            } catch (RemoteException e) {
                Log.w(TAG, "Remote exception", e);
                return 0;
            }
        }
        if (sticky) {
            if (checkPermission("android.permission.BROADCAST_STICKY", callingPid, callingUid) != 0) {
                String msg3 = "Permission Denial: broadcastIntent() requesting a sticky broadcast from pid=" + callingPid + ", uid=" + callingUid + " requires android.permission.BROADCAST_STICKY";
                Log.w(TAG, msg3);
                throw new SecurityException(msg3);
            }
            if (requiredPermission != null) {
                Log.w(TAG, "Can't broadcast sticky intent " + intent2 + " and enforce permission " + requiredPermission);
                return -1;
            }
            if (intent2.getComponent() != null) {
                throw new SecurityException("Sticky broadcasts can't target a specific component");
            }
            ArrayList<Intent> list = this.mStickyBroadcasts.get(intent2.getAction());
            if (list == null) {
                list = new ArrayList<>();
                this.mStickyBroadcasts.put(intent2.getAction(), list);
            }
            int N = list.size();
            int i = 0;
            while (true) {
                if (i >= N) {
                    break;
                }
                if (!intent2.filterEquals(list.get(i))) {
                    i++;
                } else {
                    list.set(i, new Intent(intent2));
                    break;
                }
            }
            if (i >= N) {
                list.add(new Intent(intent2));
            }
        }
        List receivers = null;
        List<BroadcastFilter> registeredReceivers = null;
        try {
            if (intent2.getComponent() != null) {
                ActivityInfo ai = ActivityThread.getPackageManager().getReceiverInfo(intent2.getComponent(), STOCK_PM_FLAGS);
                if (ai != null) {
                    List receivers2 = new ArrayList();
                    try {
                        ResolveInfo ri = new ResolveInfo();
                        ri.activityInfo = ai;
                        receivers2.add(ri);
                        receivers = receivers2;
                    } catch (RemoteException e2) {
                        receivers = receivers2;
                    }
                }
            } else {
                if ((intent2.getFlags() & 1073741824) == 0) {
                    receivers = ActivityThread.getPackageManager().queryIntentReceivers(intent2, resolvedType, STOCK_PM_FLAGS);
                }
                registeredReceivers = this.mReceiverResolver.queryIntent(intent2, resolvedType, false);
            }
        } catch (RemoteException e3) {
        }
        int NR = registeredReceivers != null ? registeredReceivers.size() : 0;
        if (!ordered && NR > 0) {
            BroadcastRecord r = new BroadcastRecord(intent2, callerApp, callerPackage, callingPid, callingUid, requiredPermission, registeredReceivers, resultTo, resultCode, resultData, map, ordered);
            this.mParallelBroadcasts.add(r);
            scheduleBroadcastsLocked();
            registeredReceivers = null;
            NR = 0;
        }
        int ir = 0;
        if (receivers != null) {
            boolean skip = false;
            if ("android.intent.action.PACKAGE_ADDED".equals(intent2.getAction())) {
                skip = true;
            } else if ("android.intent.action.PACKAGE_RESTARTED".equals(intent2.getAction())) {
                skip = true;
            } else if ("android.intent.action.PACKAGE_DATA_CLEARED".equals(intent2.getAction())) {
                skip = true;
            }
            String skipPackage = (!skip || intent2.getData() == null) ? null : intent2.getData().getSchemeSpecificPart();
            if (skipPackage != null && receivers != null) {
                int NT = receivers.size();
                int it = 0;
                while (it < NT) {
                    ResolveInfo curt = (ResolveInfo) receivers.get(it);
                    if (curt.activityInfo.packageName.equals(skipPackage)) {
                        receivers.remove(it);
                        it--;
                        NT--;
                    }
                    it++;
                }
            }
            int NT2 = receivers != null ? receivers.size() : 0;
            int it2 = 0;
            ResolveInfo curt2 = null;
            BroadcastFilter curr = null;
            while (it2 < NT2 && ir < NR) {
                if (curt2 == null) {
                    curt2 = (ResolveInfo) receivers.get(it2);
                }
                if (curr == null) {
                    BroadcastFilter curr2 = registeredReceivers.get(ir);
                    curr = curr2;
                }
                if (curr.getPriority() >= curt2.priority) {
                    receivers.add(it2, curr);
                    ir++;
                    curr = null;
                    it2++;
                    NT2++;
                } else {
                    it2++;
                    curt2 = null;
                }
            }
        }
        while (ir < NR) {
            if (receivers == null) {
                receivers = new ArrayList();
            }
            receivers.add(registeredReceivers.get(ir));
            ir++;
        }
        if ((receivers != null && receivers.size() > 0) || resultTo != null) {
            BroadcastRecord r2 = new BroadcastRecord(intent2, callerApp, callerPackage, callingPid, callingUid, requiredPermission, receivers, resultTo, resultCode, resultData, map, ordered);
            this.mOrderedBroadcasts.add(r2);
            scheduleBroadcastsLocked();
        }
        return 0;
    }

    public final int broadcastIntent(IApplicationThread caller, Intent intent, String resolvedType, IIntentReceiver resultTo, int resultCode, String resultData, Bundle map, String requiredPermission, boolean serialized, boolean sticky) {
        if (intent != null && intent.hasFileDescriptors()) {
            throw new IllegalArgumentException("File descriptors passed in Intent");
        }
        synchronized (this) {
            try {
                if (!this.mSystemReady) {
                    int flags = intent.getFlags();
                    if ((536870912 & flags) != 0) {
                        Intent intent2 = new Intent(intent);
                        try {
                            intent2.addFlags(1073741824);
                            intent = intent2;
                        } catch (Throwable th) {
                            th = th;
                            throw th;
                        }
                    } else if ((1073741824 & flags) == 0) {
                        Log.e(TAG, "Attempt to launch receivers of broadcast intent " + intent + " before boot completion");
                        throw new IllegalStateException("Cannot broadcast before boot completed");
                    }
                }
                ProcessRecord callerApp = getRecordForAppLocked(caller);
                int callingPid = Binder.getCallingPid();
                int callingUid = Binder.getCallingUid();
                long origId = Binder.clearCallingIdentity();
                int res = broadcastIntentLocked(callerApp, callerApp != null ? callerApp.info.packageName : null, intent, resolvedType, resultTo, resultCode, resultData, map, requiredPermission, serialized, sticky, callingPid, callingUid);
                Binder.restoreCallingIdentity(origId);
                return res;
            } catch (Throwable th2) {
                th = th2;
            }
        }
    }

    int broadcastIntentInPackage(String packageName, int uid, Intent intent, String resolvedType, IIntentReceiver resultTo, int resultCode, String resultData, Bundle map, String requiredPermission, boolean serialized, boolean sticky) {
        int res;
        synchronized (this) {
            long origId = Binder.clearCallingIdentity();
            res = broadcastIntentLocked(null, packageName, intent, resolvedType, resultTo, resultCode, resultData, map, requiredPermission, serialized, sticky, -1, uid);
            Binder.restoreCallingIdentity(origId);
        }
        return res;
    }

    public final void unbroadcastIntent(IApplicationThread caller, Intent intent) {
        if (intent != null && intent.hasFileDescriptors()) {
            throw new IllegalArgumentException("File descriptors passed in Intent");
        }
        synchronized (this) {
            if (checkCallingPermission("android.permission.BROADCAST_STICKY") != 0) {
                String msg = "Permission Denial: unbroadcastIntent() from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid() + " requires android.permission.BROADCAST_STICKY";
                Log.w(TAG, msg);
                throw new SecurityException(msg);
            }
            ArrayList<Intent> list = this.mStickyBroadcasts.get(intent.getAction());
            if (list != null) {
                int N = list.size();
                int i = 0;
                while (true) {
                    if (i >= N) {
                        break;
                    }
                    if (!intent.filterEquals(list.get(i))) {
                        i++;
                    } else {
                        list.remove(i);
                        break;
                    }
                }
            }
        }
    }

    private final boolean finishReceiverLocked(IBinder receiver, int resultCode, String resultData, Bundle resultExtras, boolean resultAbort, boolean explicit) {
        if (this.mOrderedBroadcasts.size() == 0) {
            if (explicit) {
                Log.w(TAG, "finishReceiver called but no pending broadcasts");
            }
            return false;
        }
        BroadcastRecord r = this.mOrderedBroadcasts.get(0);
        if (r.receiver == null) {
            if (explicit) {
                Log.w(TAG, "finishReceiver called but none active");
            }
            return false;
        }
        if (r.receiver != receiver) {
            Log.w(TAG, "finishReceiver called but active receiver is different");
            return false;
        }
        int state = r.state;
        r.state = 0;
        if (state == 0 && explicit) {
            Log.w(TAG, "finishReceiver called but state is IDLE");
        }
        r.receiver = null;
        r.intent.setComponent(null);
        if (r.curApp != null) {
            r.curApp.curReceiver = null;
        }
        if (r.curFilter != null) {
            r.curFilter.receiverList.curBroadcast = null;
        }
        r.curFilter = null;
        r.curApp = null;
        r.curComponent = null;
        r.curReceiver = null;
        this.mPendingBroadcast = null;
        r.resultCode = resultCode;
        r.resultData = resultData;
        r.resultExtras = resultExtras;
        r.resultAbort = resultAbort;
        return state == 1 || state == 3;
    }

    public void finishReceiver(IBinder who, int resultCode, String resultData, Bundle resultExtras, boolean resultAbort) {
        boolean doNext;
        if (resultExtras != null && resultExtras.hasFileDescriptors()) {
            throw new IllegalArgumentException("File descriptors passed in Bundle");
        }
        long origId = Binder.clearCallingIdentity();
        synchronized (this) {
            doNext = finishReceiverLocked(who, resultCode, resultData, resultExtras, resultAbort, true);
        }
        if (doNext) {
            processNextBroadcast(false);
        }
        trimApplications();
        Binder.restoreCallingIdentity(origId);
    }

    private final void logBroadcastReceiverDiscard(BroadcastRecord r) {
        if (r.nextReceiver > 0) {
            Object curReceiver = r.receivers.get(r.nextReceiver - 1);
            if (curReceiver instanceof BroadcastFilter) {
                BroadcastFilter bf = (BroadcastFilter) curReceiver;
                EventLog.writeEvent(LOG_AM_BROADCAST_DISCARD_FILTER, Integer.valueOf(System.identityHashCode(r)), r.intent.getAction(), Integer.valueOf(r.nextReceiver - 1), Integer.valueOf(System.identityHashCode(bf)));
                return;
            } else {
                EventLog.writeEvent(LOG_AM_BROADCAST_DISCARD_APP, Integer.valueOf(System.identityHashCode(r)), r.intent.getAction(), Integer.valueOf(r.nextReceiver - 1), ((ResolveInfo) curReceiver).toString());
                return;
            }
        }
        Log.w(TAG, "Discarding broadcast before first receiver is invoked: " + r);
        EventLog.writeEvent(LOG_AM_BROADCAST_DISCARD_APP, Integer.valueOf(System.identityHashCode(r)), r.intent.getAction(), Integer.valueOf(r.nextReceiver), "NONE");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void broadcastTimeout() {
        synchronized (this) {
            if (this.mOrderedBroadcasts.size() != 0) {
                long now = SystemClock.uptimeMillis();
                BroadcastRecord r = this.mOrderedBroadcasts.get(0);
                if (r.startTime + 10000 > now) {
                    Message msg = this.mHandler.obtainMessage(8);
                    this.mHandler.sendMessageAtTime(msg, r.startTime + 10000);
                    return;
                }
                Log.w(TAG, "Timeout of broadcast " + r + " - receiver=" + r.receiver);
                r.startTime = now;
                r.anrCount++;
                if (r.nextReceiver <= 0) {
                    Log.w(TAG, "Timeout on receiver with nextReceiver <= 0");
                    return;
                }
                ProcessRecord app = null;
                Object curReceiver = r.receivers.get(r.nextReceiver - 1);
                Log.w(TAG, "Receiver during timeout: " + curReceiver);
                logBroadcastReceiverDiscard(r);
                if (curReceiver instanceof BroadcastFilter) {
                    BroadcastFilter bf = (BroadcastFilter) curReceiver;
                    if (bf.receiverList.pid != 0 && bf.receiverList.pid != this.MY_PID) {
                        synchronized (this.mPidsSelfLocked) {
                            app = this.mPidsSelfLocked.get(bf.receiverList.pid);
                        }
                    }
                } else {
                    app = r.curApp;
                }
                if (app != null) {
                    appNotRespondingLocked(app, null, null, "Broadcast of " + r.intent.toString());
                }
                if (this.mPendingBroadcast == r) {
                    this.mPendingBroadcast = null;
                }
                finishReceiverLocked(r.receiver, r.resultCode, r.resultData, r.resultExtras, r.resultAbort, true);
                scheduleBroadcastsLocked();
            }
        }
    }

    /* JADX WARN: Multi-variable type inference failed */
    private final void processCurBroadcastLocked(BroadcastRecord broadcastRecord, ProcessRecord processRecord) throws RemoteException {
        if (processRecord.thread == null) {
            throw new RemoteException();
        }
        broadcastRecord.receiver = processRecord.thread.asBinder();
        broadcastRecord.curApp = processRecord;
        processRecord.curReceiver = broadcastRecord;
        updateLRUListLocked(processRecord, true);
        broadcastRecord.intent.setComponent(broadcastRecord.curComponent);
        boolean z = false;
        try {
            ensurePackageDexOpt(broadcastRecord.intent.getComponent().getPackageName());
            processRecord.thread.scheduleReceiver(new Intent(broadcastRecord.intent), broadcastRecord.curReceiver, broadcastRecord.resultCode, broadcastRecord.resultData, broadcastRecord.resultExtras, broadcastRecord.ordered);
            boolean z2 = true;
        } finally {
            if (!z) {
                broadcastRecord.receiver = null;
                broadcastRecord.curApp = null;
                processRecord.curReceiver = null;
            }
        }
    }

    static void performReceive(ProcessRecord app, IIntentReceiver receiver, Intent intent, int resultCode, String data, Bundle extras, boolean ordered) throws RemoteException {
        if (app != null && app.thread != null) {
            app.thread.scheduleRegisteredReceiver(receiver, intent, resultCode, data, extras, ordered);
        } else {
            receiver.performReceive(intent, resultCode, data, extras, ordered);
        }
    }

    private final void deliverToRegisteredReceiver(BroadcastRecord r, BroadcastFilter filter, boolean ordered) {
        boolean skip = false;
        if (filter.requiredPermission != null) {
            int perm = checkComponentPermission(filter.requiredPermission, r.callingPid, r.callingUid, -1);
            if (perm != 0) {
                Log.w(TAG, "Permission Denial: broadcasting " + r.intent.toString() + " from " + r.callerPackage + " (pid=" + r.callingPid + ", uid=" + r.callingUid + ") requires " + filter.requiredPermission + " due to registered receiver " + filter);
                skip = true;
            }
        }
        if (r.requiredPermission != null) {
            int perm2 = checkComponentPermission(r.requiredPermission, filter.receiverList.pid, filter.receiverList.uid, -1);
            if (perm2 != 0) {
                Log.w(TAG, "Permission Denial: receiving " + r.intent.toString() + " to " + filter.receiverList.app + " (pid=" + filter.receiverList.pid + ", uid=" + filter.receiverList.uid + ") requires " + r.requiredPermission + " due to sender " + r.callerPackage + " (uid " + r.callingUid + ")");
                skip = true;
            }
        }
        if (!skip) {
            if (ordered) {
                r.receiver = filter.receiverList.receiver.asBinder();
                r.curFilter = filter;
                filter.receiverList.curBroadcast = r;
                r.state = 2;
                if (filter.receiverList.app != null) {
                    r.curApp = filter.receiverList.app;
                    filter.receiverList.app.curReceiver = r;
                    updateOomAdjLocked();
                }
            }
            try {
                performReceive(filter.receiverList.app, filter.receiverList.receiver, new Intent(r.intent), r.resultCode, r.resultData, r.resultExtras, r.ordered);
                if (ordered) {
                    r.state = 3;
                }
            } catch (RemoteException e) {
                Log.w(TAG, "Failure sending broadcast " + r.intent, e);
                if (ordered) {
                    r.receiver = null;
                    r.curFilter = null;
                    filter.receiverList.curBroadcast = null;
                    if (filter.receiverList.app != null) {
                        filter.receiverList.app.curReceiver = null;
                    }
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public final void processNextBroadcast(boolean fromMsg) {
        int perm;
        boolean isDead;
        synchronized (this) {
            updateCpuStats();
            if (fromMsg) {
                this.mBroadcastsScheduled = false;
            }
            while (this.mParallelBroadcasts.size() > 0) {
                BroadcastRecord r = this.mParallelBroadcasts.remove(0);
                int N = r.receivers.size();
                for (int i = 0; i < N; i++) {
                    Object target = r.receivers.get(i);
                    deliverToRegisteredReceiver(r, (BroadcastFilter) target, false);
                }
            }
            if (this.mPendingBroadcast != null) {
                Log.i(TAG, "processNextBroadcast: waiting for " + this.mPendingBroadcast.curApp);
                synchronized (this.mPidsSelfLocked) {
                    isDead = this.mPidsSelfLocked.get(this.mPendingBroadcast.curApp.pid) == null;
                }
                if (isDead) {
                    Log.w(TAG, "pending app " + this.mPendingBroadcast.curApp + " died before responding to broadcast");
                    this.mPendingBroadcast = null;
                } else {
                    return;
                }
            }
            boolean looped = false;
            while (this.mOrderedBroadcasts.size() != 0) {
                BroadcastRecord r2 = this.mOrderedBroadcasts.get(0);
                boolean forceReceive = false;
                int numReceivers = r2.receivers != null ? r2.receivers.size() : 0;
                long now = SystemClock.uptimeMillis();
                if (r2.dispatchTime > 0 && numReceivers > 0 && now > r2.dispatchTime + (numReceivers * SERVICE_TIMEOUT)) {
                    Log.w(TAG, "Hung broadcast discarded after timeout failure: now=" + now + " dispatchTime=" + r2.dispatchTime + " startTime=" + r2.startTime + " intent=" + r2.intent + " numReceivers=" + numReceivers + " nextReceiver=" + r2.nextReceiver + " state=" + r2.state);
                    broadcastTimeout();
                    forceReceive = true;
                    r2.state = 0;
                }
                if (r2.state == 0) {
                    if (r2.receivers == null || r2.nextReceiver >= numReceivers || r2.resultAbort || forceReceive) {
                        if (r2.resultTo != null) {
                            try {
                                performReceive(r2.callerApp, r2.resultTo, new Intent(r2.intent), r2.resultCode, r2.resultData, r2.resultExtras, false);
                            } catch (RemoteException e) {
                                Log.w(TAG, "Failure sending broadcast result of " + r2.intent, e);
                            }
                        }
                        this.mHandler.removeMessages(8);
                        this.mOrderedBroadcasts.remove(0);
                        r2 = null;
                        looped = true;
                    }
                    if (r2 != null) {
                        int recIdx = r2.nextReceiver;
                        r2.nextReceiver = recIdx + 1;
                        r2.startTime = SystemClock.uptimeMillis();
                        if (recIdx == 0) {
                            r2.dispatchTime = r2.startTime;
                            Message msg = this.mHandler.obtainMessage(8);
                            this.mHandler.sendMessageAtTime(msg, r2.startTime + 10000);
                        }
                        Object nextReceiver = r2.receivers.get(recIdx);
                        if (nextReceiver instanceof BroadcastFilter) {
                            BroadcastFilter filter = (BroadcastFilter) nextReceiver;
                            deliverToRegisteredReceiver(r2, filter, r2.ordered);
                            if (r2.receiver == null || !r2.ordered) {
                                r2.state = 0;
                                scheduleBroadcastsLocked();
                            }
                            return;
                        }
                        ResolveInfo info = (ResolveInfo) nextReceiver;
                        boolean skip = false;
                        int perm2 = checkComponentPermission(info.activityInfo.permission, r2.callingPid, r2.callingUid, info.activityInfo.exported ? -1 : info.activityInfo.applicationInfo.uid);
                        if (perm2 != 0) {
                            Log.w(TAG, "Permission Denial: broadcasting " + r2.intent.toString() + " from " + r2.callerPackage + " (pid=" + r2.callingPid + ", uid=" + r2.callingUid + ") requires " + info.activityInfo.permission + " due to receiver " + info.activityInfo.packageName + "/" + info.activityInfo.name);
                            skip = true;
                        }
                        if (r2.callingUid != 1000 && r2.requiredPermission != null) {
                            try {
                                perm = ActivityThread.getPackageManager().checkPermission(r2.requiredPermission, info.activityInfo.applicationInfo.packageName);
                            } catch (RemoteException e2) {
                                perm = -1;
                            }
                            if (perm != 0) {
                                Log.w(TAG, "Permission Denial: receiving " + r2.intent + " to " + info.activityInfo.applicationInfo.packageName + " requires " + r2.requiredPermission + " due to sender " + r2.callerPackage + " (uid " + r2.callingUid + ")");
                                skip = true;
                            }
                        }
                        if (r2.curApp != null && r2.curApp.crashing) {
                            skip = true;
                        }
                        if (skip) {
                            r2.receiver = null;
                            r2.curFilter = null;
                            r2.state = 0;
                            scheduleBroadcastsLocked();
                            return;
                        }
                        r2.state = 1;
                        String targetProcess = info.activityInfo.processName;
                        r2.curComponent = new ComponentName(info.activityInfo.applicationInfo.packageName, info.activityInfo.name);
                        r2.curReceiver = info.activityInfo;
                        ProcessRecord app = getProcessRecordLocked(targetProcess, info.activityInfo.applicationInfo.uid);
                        if (app != null && app.thread != null) {
                            try {
                                processCurBroadcastLocked(r2, app);
                                return;
                            } catch (RemoteException e3) {
                                Log.w(TAG, "Exception when sending broadcast to " + r2.curComponent, e3);
                            }
                        }
                        ProcessRecord startProcessLocked = startProcessLocked(targetProcess, info.activityInfo.applicationInfo, true, r2.intent.getFlags() | 4, "broadcast", r2.curComponent);
                        r2.curApp = startProcessLocked;
                        if (startProcessLocked == null) {
                            Log.w(TAG, "Unable to launch app " + info.activityInfo.applicationInfo.packageName + "/" + info.activityInfo.applicationInfo.uid + " for broadcast " + r2.intent + ": process is bad");
                            logBroadcastReceiverDiscard(r2);
                            finishReceiverLocked(r2.receiver, r2.resultCode, r2.resultData, r2.resultExtras, r2.resultAbort, true);
                            scheduleBroadcastsLocked();
                            r2.state = 0;
                            return;
                        }
                        this.mPendingBroadcast = r2;
                        return;
                    }
                } else {
                    return;
                }
            }
            scheduleAppGcsLocked();
            if (looped) {
                updateOomAdjLocked();
            }
        }
    }

    public boolean startInstrumentation(ComponentName className, String profileFile, int flags, Bundle arguments, IInstrumentationWatcher watcher) {
        if (arguments != null && arguments.hasFileDescriptors()) {
            throw new IllegalArgumentException("File descriptors passed in Bundle");
        }
        synchronized (this) {
            InstrumentationInfo ii = null;
            ApplicationInfo ai = null;
            try {
                ii = this.mContext.getPackageManager().getInstrumentationInfo(className, STOCK_PM_FLAGS);
                ai = this.mContext.getPackageManager().getApplicationInfo(ii.targetPackage, STOCK_PM_FLAGS);
            } catch (PackageManager.NameNotFoundException e) {
            }
            if (ii == null) {
                reportStartInstrumentationFailure(watcher, className, "Unable to find instrumentation info for: " + className);
                return false;
            }
            if (ai == null) {
                reportStartInstrumentationFailure(watcher, className, "Unable to find instrumentation target package: " + ii.targetPackage);
                return false;
            }
            int match = this.mContext.getPackageManager().checkSignatures(ii.targetPackage, ii.packageName);
            if (match < 0 && match != -1) {
                String msg = "Permission Denial: starting instrumentation " + className + " from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingPid() + " not allowed because package " + ii.packageName + " does not have a signature matching the target " + ii.targetPackage;
                reportStartInstrumentationFailure(watcher, className, msg);
                throw new SecurityException(msg);
            }
            long origId = Binder.clearCallingIdentity();
            uninstallPackageLocked(ii.targetPackage, -1, true);
            ProcessRecord app = addAppLocked(ai);
            app.instrumentationClass = className;
            app.instrumentationInfo = ai;
            app.instrumentationProfileFile = profileFile;
            app.instrumentationArguments = arguments;
            app.instrumentationWatcher = watcher;
            app.instrumentationResultClass = className;
            Binder.restoreCallingIdentity(origId);
            return true;
        }
    }

    private void reportStartInstrumentationFailure(IInstrumentationWatcher watcher, ComponentName cn, String report) {
        Log.w(TAG, report);
        if (watcher != null) {
            try {
                Bundle results = new Bundle();
                results.putString("id", "ActivityManagerService");
                results.putString("Error", report);
                watcher.instrumentationStatus(cn, -1, results);
            } catch (RemoteException e) {
                Log.w(TAG, e);
            }
        }
    }

    void finishInstrumentationLocked(ProcessRecord app, int resultCode, Bundle results) {
        if (app.instrumentationWatcher != null) {
            try {
                app.instrumentationWatcher.instrumentationFinished(app.instrumentationClass, resultCode, results);
            } catch (RemoteException e) {
            }
        }
        app.instrumentationWatcher = null;
        app.instrumentationClass = null;
        app.instrumentationInfo = null;
        app.instrumentationProfileFile = null;
        app.instrumentationArguments = null;
        uninstallPackageLocked(app.processName, -1, false);
    }

    public void finishInstrumentation(IApplicationThread target, int resultCode, Bundle results) {
        if (results != null && results.hasFileDescriptors()) {
            throw new IllegalArgumentException("File descriptors passed in Intent");
        }
        synchronized (this) {
            ProcessRecord app = getRecordForAppLocked(target);
            if (app == null) {
                Log.w(TAG, "finishInstrumentation: no app for " + target);
                return;
            }
            long origId = Binder.clearCallingIdentity();
            finishInstrumentationLocked(app, resultCode, results);
            Binder.restoreCallingIdentity(origId);
        }
    }

    public ConfigurationInfo getDeviceConfigurationInfo() {
        ConfigurationInfo config = new ConfigurationInfo();
        synchronized (this) {
            config.reqTouchScreen = this.mConfiguration.touchscreen;
            config.reqKeyboardType = this.mConfiguration.keyboard;
            config.reqNavigation = this.mConfiguration.navigation;
            if (this.mConfiguration.navigation == 2 || this.mConfiguration.navigation == 3) {
                config.reqInputFeatures |= 2;
            }
            if (this.mConfiguration.keyboard != 0 && this.mConfiguration.keyboard != 1) {
                config.reqInputFeatures |= 1;
            }
            config.reqGlEsVersion = this.GL_ES_VERSION;
        }
        return config;
    }

    public Configuration getConfiguration() {
        Configuration ci;
        synchronized (this) {
            ci = new Configuration(this.mConfiguration);
        }
        return ci;
    }

    public void updateConfiguration(Configuration values) {
        enforceCallingPermission("android.permission.CHANGE_CONFIGURATION", "updateConfiguration()");
        synchronized (this) {
            if (values == null) {
                if (this.mWindowManager != null) {
                    values = this.mWindowManager.computeNewConfiguration();
                }
            }
            long origId = Binder.clearCallingIdentity();
            updateConfigurationLocked(values, null);
            Binder.restoreCallingIdentity(origId);
        }
    }

    public boolean updateConfigurationLocked(Configuration values, HistoryRecord starting) {
        Configuration newConfig;
        int changes = 0;
        boolean kept = true;
        if (values != null && (changes = (newConfig = new Configuration(this.mConfiguration)).updateFrom(values)) != 0) {
            EventLog.writeEvent(LOG_CONFIGURATION_CHANGED, changes);
            if (values.locale != null) {
                saveLocaleLocked(values.locale, !values.locale.equals(this.mConfiguration.locale), values.userSetLocale);
            }
            this.mConfiguration = newConfig;
            Message msg = this.mHandler.obtainMessage(4);
            msg.obj = new Configuration(this.mConfiguration);
            this.mHandler.sendMessage(msg);
            int N = this.mLRUProcesses.size();
            for (int i = 0; i < N; i++) {
                ProcessRecord app = this.mLRUProcesses.get(i);
                try {
                    if (app.thread != null) {
                        app.thread.scheduleConfigurationChanged(this.mConfiguration);
                    }
                } catch (Exception e) {
                }
            }
            Intent intent = new Intent("android.intent.action.CONFIGURATION_CHANGED");
            broadcastIntentLocked(null, null, intent, null, null, 0, null, null, null, false, false, this.MY_PID, 1000);
            AttributeCache ac = AttributeCache.instance();
            if (ac != null) {
                ac.updateConfiguration(this.mConfiguration);
            }
        }
        if (changes != 0 && starting == null) {
            starting = topRunningActivityLocked(null);
        }
        if (starting != null && (kept = ensureActivityConfigurationLocked(starting, changes))) {
            ensureActivitiesVisibleLocked(starting, changes);
        }
        return kept;
    }

    /* JADX WARN: Multi-variable type inference failed */
    private final boolean relaunchActivityLocked(HistoryRecord historyRecord, int changes, boolean andResume) {
        List<ResultInfo> results = null;
        List<Intent> newIntents = null;
        if (andResume) {
            results = historyRecord.results;
            newIntents = historyRecord.newIntents;
        }
        EventLog.writeEvent(andResume ? LOG_AM_RELAUNCH_RESUME_ACTIVITY : LOG_AM_RELAUNCH_ACTIVITY, Integer.valueOf(System.identityHashCode(historyRecord)), Integer.valueOf(historyRecord.task.taskId), historyRecord.shortComponentName);
        historyRecord.startFreezingScreenLocked(historyRecord.app, 0);
        try {
            historyRecord.app.thread.scheduleRelaunchActivity(historyRecord, results, newIntents, changes, !andResume);
            if (andResume) {
                historyRecord.results = null;
                historyRecord.newIntents = null;
            }
            return true;
        } catch (RemoteException e) {
            return false;
        }
    }

    /* JADX WARN: Multi-variable type inference failed */
    private final boolean ensureActivityConfigurationLocked(HistoryRecord historyRecord, int globalChanges) {
        Configuration newConfig = this.mConfiguration;
        if (historyRecord.configuration == newConfig) {
            return true;
        }
        if (historyRecord.finishing) {
            historyRecord.stopFreezingScreenLocked(false);
            return true;
        }
        Configuration oldConfig = historyRecord.configuration;
        historyRecord.configuration = newConfig;
        if (historyRecord.app == null || historyRecord.app.thread == null) {
            historyRecord.stopFreezingScreenLocked(false);
            return true;
        }
        if (!historyRecord.persistent) {
            int changes = oldConfig.diff(newConfig);
            if (((historyRecord.info.configChanges ^ (-1)) & changes) != 0) {
                historyRecord.configChangeFlags |= changes;
                historyRecord.startFreezingScreenLocked(historyRecord.app, globalChanges);
                if (historyRecord.app == null || historyRecord.app.thread == null) {
                    destroyActivityLocked(historyRecord, true);
                } else {
                    if (historyRecord.state == ActivityState.PAUSING) {
                        historyRecord.configDestroy = true;
                        return true;
                    }
                    if (historyRecord.state == ActivityState.RESUMED) {
                        relaunchActivityLocked(historyRecord, historyRecord.configChangeFlags, true);
                        historyRecord.configChangeFlags = 0;
                    } else {
                        relaunchActivityLocked(historyRecord, historyRecord.configChangeFlags, false);
                        historyRecord.configChangeFlags = 0;
                    }
                }
                return false;
            }
        }
        if (historyRecord.app != null && historyRecord.app.thread != null) {
            try {
                historyRecord.app.thread.scheduleActivityConfigurationChanged(historyRecord);
            } catch (RemoteException e) {
            }
        }
        historyRecord.stopFreezingScreenLocked(false);
        return true;
    }

    private void saveLocaleLocked(Locale l, boolean isDiff, boolean isPersist) {
        if (isDiff) {
            SystemProperties.set("user.language", l.getLanguage());
            SystemProperties.set("user.region", l.getCountry());
        }
        if (isPersist) {
            SystemProperties.set("persist.sys.language", l.getLanguage());
            SystemProperties.set("persist.sys.country", l.getCountry());
            SystemProperties.set("persist.sys.localevar", l.getVariant());
        }
    }

    private final int computeOomAdjLocked(ProcessRecord app, int hiddenAdj, ProcessRecord TOP_APP) {
        int adj;
        if (this.mAdjSeq == app.adjSeq) {
            return app.curAdj;
        }
        if (app.thread == null) {
            app.adjSeq = this.mAdjSeq;
            int i = EMPTY_APP_ADJ;
            app.curAdj = i;
            return i;
        }
        if (app.maxAdj <= this.FOREGROUND_APP_ADJ) {
            app.adjType = "fixed";
            app.adjSeq = this.mAdjSeq;
            app.curRawAdj = app.maxAdj;
            app.curSchedGroup = 0;
            int i2 = app.maxAdj;
            app.curAdj = i2;
            return i2;
        }
        app.adjSource = null;
        app.adjTarget = null;
        if (app == TOP_APP) {
            adj = this.FOREGROUND_APP_ADJ;
            app.adjType = "top-activity";
        } else if (app.instrumentationClass != null) {
            adj = this.FOREGROUND_APP_ADJ;
            app.adjType = "instrumentation";
        } else if (app.persistentActivities > 0) {
            adj = this.FOREGROUND_APP_ADJ;
            app.adjType = "persistent";
        } else if (app.curReceiver != null || (this.mPendingBroadcast != null && this.mPendingBroadcast.curApp == app)) {
            adj = this.FOREGROUND_APP_ADJ;
            app.adjType = "broadcast";
        } else if (app.executingServices.size() > 0) {
            adj = this.FOREGROUND_APP_ADJ;
            app.adjType = "exec-service";
        } else if (app.foregroundServices) {
            adj = this.VISIBLE_APP_ADJ;
            app.adjType = "foreground-service";
        } else if (app.forcingToForeground != null) {
            adj = this.VISIBLE_APP_ADJ;
            app.adjType = "force-foreground";
            app.adjSource = app.forcingToForeground;
        } else if (app == this.mHomeProcess) {
            adj = this.HOME_APP_ADJ;
            app.adjType = "home";
        } else {
            int N = app.activities.size();
            if (N != 0) {
                adj = hiddenAdj;
                app.adjType = "bg-activities";
                int j = 0;
                while (true) {
                    if (j >= N) {
                        break;
                    }
                    if (!((HistoryRecord) app.activities.get(j)).visible) {
                        j++;
                    } else {
                        adj = this.VISIBLE_APP_ADJ;
                        app.adjType = "visible";
                        break;
                    }
                }
            } else {
                adj = EMPTY_APP_ADJ;
                app.adjType = "empty";
            }
        }
        app.adjSeq = this.mAdjSeq;
        app.curRawAdj = adj;
        app.curAdj = adj <= app.maxAdj ? adj : app.maxAdj;
        if (this.mBackupTarget != null && app == this.mBackupTarget.app && adj > this.BACKUP_APP_ADJ) {
            Log.v(TAG, "oom BACKUP_APP_ADJ for " + app);
            adj = this.BACKUP_APP_ADJ;
            app.adjType = "backup";
        }
        if (app.services.size() != 0 && adj > this.FOREGROUND_APP_ADJ) {
            if (adj > hiddenAdj) {
                adj = hiddenAdj;
                app.adjType = "bg-services";
            }
            long now = SystemClock.uptimeMillis();
            Iterator jt = app.services.iterator();
            while (jt.hasNext() && adj > this.FOREGROUND_APP_ADJ) {
                ServiceRecord s = (ServiceRecord) jt.next();
                if (s.startRequested && now < s.lastActivity + 1800000 && adj > this.SECONDARY_SERVER_ADJ) {
                    adj = this.SECONDARY_SERVER_ADJ;
                    app.adjType = "started-services";
                }
                if (s.connections.size() > 0 && adj > this.FOREGROUND_APP_ADJ) {
                    Iterator<ConnectionRecord> kt = s.connections.values().iterator();
                    while (kt.hasNext() && adj > this.FOREGROUND_APP_ADJ) {
                        ConnectionRecord cr = kt.next();
                        if (cr.binding.client != app) {
                            if ((cr.flags & 1) != 0) {
                                ProcessRecord client = cr.binding.client;
                                int myHiddenAdj = hiddenAdj;
                                if (myHiddenAdj > client.hiddenAdj) {
                                    if (client.hiddenAdj > this.VISIBLE_APP_ADJ) {
                                        myHiddenAdj = client.hiddenAdj;
                                    } else {
                                        myHiddenAdj = this.VISIBLE_APP_ADJ;
                                    }
                                }
                                int clientAdj = computeOomAdjLocked(client, myHiddenAdj, TOP_APP);
                                if (adj > clientAdj) {
                                    adj = clientAdj > this.VISIBLE_APP_ADJ ? clientAdj : this.VISIBLE_APP_ADJ;
                                    app.adjType = "service";
                                    app.adjSource = cr.binding.client;
                                    app.adjTarget = s.serviceInfo.name;
                                }
                            }
                            HistoryRecord a = cr.activity;
                            if (a != null && adj > this.FOREGROUND_APP_ADJ && (a.state == ActivityState.RESUMED || a.state == ActivityState.PAUSING)) {
                                adj = this.FOREGROUND_APP_ADJ;
                                app.adjType = "service";
                                app.adjSource = a;
                                app.adjTarget = s.serviceInfo.name;
                            }
                        }
                    }
                }
            }
        }
        if (app.pubProviders.size() != 0 && adj > this.FOREGROUND_APP_ADJ) {
            if (adj > CONTENT_PROVIDER_ADJ) {
                adj = CONTENT_PROVIDER_ADJ;
                app.adjType = "pub-providers";
            }
            Iterator jt2 = app.pubProviders.values().iterator();
            while (jt2.hasNext() && adj > this.FOREGROUND_APP_ADJ) {
                ContentProviderRecord cpr = (ContentProviderRecord) jt2.next();
                if (cpr.clients.size() != 0) {
                    Iterator<ProcessRecord> kt2 = cpr.clients.iterator();
                    while (kt2.hasNext() && adj > this.FOREGROUND_APP_ADJ) {
                        ProcessRecord client2 = kt2.next();
                        if (client2 != app) {
                            int myHiddenAdj2 = hiddenAdj;
                            if (myHiddenAdj2 > client2.hiddenAdj) {
                                if (client2.hiddenAdj > this.FOREGROUND_APP_ADJ) {
                                    myHiddenAdj2 = client2.hiddenAdj;
                                } else {
                                    myHiddenAdj2 = this.FOREGROUND_APP_ADJ;
                                }
                            }
                            int clientAdj2 = computeOomAdjLocked(client2, myHiddenAdj2, TOP_APP);
                            if (adj > clientAdj2) {
                                adj = clientAdj2 > this.FOREGROUND_APP_ADJ ? clientAdj2 : this.FOREGROUND_APP_ADJ;
                                app.adjType = "provider";
                                app.adjSource = client2;
                                app.adjTarget = cpr.info.name;
                            }
                        }
                    }
                }
                if (cpr.externals != 0 && adj > this.FOREGROUND_APP_ADJ) {
                    adj = this.FOREGROUND_APP_ADJ;
                    app.adjType = "provider";
                    app.adjTarget = cpr.info.name;
                }
            }
        }
        app.curRawAdj = adj;
        if (adj > app.maxAdj) {
            adj = app.maxAdj;
        }
        app.curAdj = adj;
        app.curSchedGroup = adj > this.VISIBLE_APP_ADJ ? 1 : 0;
        return adj;
    }

    final void performAppGcLocked(ProcessRecord app) {
        try {
            app.lastRequestedGc = SystemClock.uptimeMillis();
            if (app.thread != null) {
                if (app.reportLowMemory) {
                    app.reportLowMemory = false;
                    app.thread.scheduleLowMemory();
                } else {
                    app.thread.processInBackground();
                }
            }
        } catch (Exception e) {
        }
    }

    private final boolean canGcNow() {
        return this.mParallelBroadcasts.size() == 0 && this.mOrderedBroadcasts.size() == 0 && (this.mSleeping || (this.mResumedActivity != null && this.mResumedActivity.idle));
    }

    final void performAppGcsLocked() {
        int N = this.mProcessesToGc.size();
        if (N > 0 && canGcNow()) {
            while (this.mProcessesToGc.size() > 0) {
                ProcessRecord proc = this.mProcessesToGc.remove(0);
                if (proc.curRawAdj > this.VISIBLE_APP_ADJ || proc.reportLowMemory) {
                    if (proc.lastRequestedGc + 60000 <= SystemClock.uptimeMillis()) {
                        performAppGcLocked(proc);
                        scheduleAppGcsLocked();
                        return;
                    } else {
                        addProcessToGcListLocked(proc);
                        scheduleAppGcsLocked();
                    }
                }
            }
            scheduleAppGcsLocked();
        }
    }

    final void performAppGcsIfAppropriateLocked() {
        if (canGcNow()) {
            performAppGcsLocked();
        } else {
            scheduleAppGcsLocked();
        }
    }

    final void scheduleAppGcsLocked() {
        this.mHandler.removeMessages(5);
        if (this.mProcessesToGc.size() > 0) {
            this.mProcessesToGc.get(0);
            Message msg = this.mHandler.obtainMessage(5);
            long when = this.mProcessesToGc.get(0).lastRequestedGc + 60000;
            long now = SystemClock.uptimeMillis();
            if (when < now + 5000) {
                when = now + 5000;
            }
            this.mHandler.sendMessageAtTime(msg, when);
        }
    }

    final void addProcessToGcListLocked(ProcessRecord proc) {
        boolean added = false;
        int i = this.mProcessesToGc.size() - 1;
        while (true) {
            if (i < 0) {
                break;
            }
            if (this.mProcessesToGc.get(i).lastRequestedGc >= proc.lastRequestedGc) {
                i--;
            } else {
                added = true;
                this.mProcessesToGc.add(i + 1, proc);
                break;
            }
        }
        if (!added) {
            this.mProcessesToGc.add(0, proc);
        }
    }

    final void scheduleAppGcLocked(ProcessRecord app) {
        long now = SystemClock.uptimeMillis();
        if (app.lastRequestedGc + 60000 <= now && !this.mProcessesToGc.contains(app)) {
            addProcessToGcListLocked(app);
            scheduleAppGcsLocked();
        }
    }

    private final boolean updateOomAdjLocked(ProcessRecord app, int hiddenAdj, ProcessRecord TOP_APP) {
        app.hiddenAdj = hiddenAdj;
        if (app.thread == null) {
            return true;
        }
        int adj = computeOomAdjLocked(app, hiddenAdj, TOP_APP);
        if (app.pid != 0 && app.pid != this.MY_PID) {
            if (app.curRawAdj != app.setRawAdj) {
                if (app.curRawAdj > this.FOREGROUND_APP_ADJ && app.setRawAdj <= this.FOREGROUND_APP_ADJ) {
                    scheduleAppGcLocked(app);
                } else if (app.curRawAdj >= HIDDEN_APP_MIN_ADJ && app.setRawAdj < HIDDEN_APP_MIN_ADJ) {
                    scheduleAppGcLocked(app);
                }
                app.setRawAdj = app.curRawAdj;
            }
            if (adj != app.setAdj) {
                if (Process.setOomAdj(app.pid, adj)) {
                    app.setAdj = adj;
                } else {
                    return false;
                }
            }
            if (app.setSchedGroup != app.curSchedGroup) {
                app.setSchedGroup = app.curSchedGroup;
                long oldId = Binder.clearCallingIdentity();
                try {
                    Process.setProcessGroup(app.pid, app.curSchedGroup);
                } catch (Exception e) {
                    Log.w(TAG, "Failed setting process group of " + app.pid + " to " + app.curSchedGroup);
                    e.printStackTrace();
                } finally {
                    Binder.restoreCallingIdentity(oldId);
                }
            }
        }
        return true;
    }

    private final HistoryRecord resumedAppLocked() {
        HistoryRecord resumedActivity = this.mResumedActivity;
        if (resumedActivity == null || resumedActivity.app == null) {
            HistoryRecord resumedActivity2 = this.mPausingActivity;
            if (resumedActivity2 == null || resumedActivity2.app == null) {
                return topRunningActivityLocked(null);
            }
            return resumedActivity2;
        }
        return resumedActivity;
    }

    private final boolean updateOomAdjLocked(ProcessRecord app) {
        HistoryRecord TOP_ACT = resumedAppLocked();
        ProcessRecord TOP_APP = TOP_ACT != null ? TOP_ACT.app : null;
        int i = app.curAdj;
        boolean wasHidden = app.curAdj >= HIDDEN_APP_MIN_ADJ && app.curAdj <= this.HIDDEN_APP_MAX_ADJ;
        this.mAdjSeq++;
        boolean res = updateOomAdjLocked(app, app.hiddenAdj, TOP_APP);
        if (res) {
            boolean nowHidden = app.curAdj >= HIDDEN_APP_MIN_ADJ && app.curAdj <= this.HIDDEN_APP_MAX_ADJ;
            if (nowHidden != wasHidden) {
                updateOomAdjLocked();
            }
        }
        return res;
    }

    private final boolean updateOomAdjLocked() {
        boolean didOomAdj = true;
        HistoryRecord TOP_ACT = resumedAppLocked();
        ProcessRecord TOP_APP = TOP_ACT != null ? TOP_ACT.app : null;
        this.mAdjSeq++;
        int i = this.mLRUProcesses.size();
        int curHiddenAdj = HIDDEN_APP_MIN_ADJ;
        while (i > 0) {
            i--;
            ProcessRecord app = this.mLRUProcesses.get(i);
            if (updateOomAdjLocked(app, curHiddenAdj, TOP_APP)) {
                if (curHiddenAdj < this.HIDDEN_APP_MAX_ADJ && app.curAdj == curHiddenAdj) {
                    curHiddenAdj++;
                }
            } else {
                didOomAdj = false;
            }
        }
        if (this.mProcessLimit > 0) {
            return false;
        }
        return didOomAdj;
    }

    private final void trimApplications() {
        synchronized (this) {
            for (int i = this.mRemovedProcesses.size() - 1; i >= 0; i--) {
                ProcessRecord app = this.mRemovedProcesses.get(i);
                if (app.activities.size() == 0 && app.curReceiver == null && app.services.size() == 0) {
                    Log.i(TAG, "Exiting empty application process " + app.processName + " (" + (app.thread != null ? app.thread.asBinder() : null) + ")\n");
                    if (app.pid > 0 && app.pid != this.MY_PID) {
                        Process.killProcess(app.pid);
                    } else {
                        try {
                            app.thread.scheduleExit();
                        } catch (Exception e) {
                        }
                    }
                    cleanUpApplicationRecordLocked(app, false, -1);
                    this.mRemovedProcesses.remove(i);
                    if (app.persistent && app.persistent) {
                        addAppLocked(app.info);
                    }
                }
            }
            if (!updateOomAdjLocked()) {
                int numServiceProcs = 0;
                for (int i2 = this.mLRUProcesses.size() - 1; i2 >= 0; i2--) {
                    ProcessRecord app2 = this.mLRUProcesses.get(i2);
                    if (app2.persistent || app2.services.size() != 0 || app2.curReceiver != null || app2.persistentActivities > 0) {
                        numServiceProcs++;
                    }
                }
                int curMaxProcs = this.mProcessLimit;
                if (curMaxProcs <= 0) {
                    curMaxProcs = 2;
                }
                if (this.mAlwaysFinishActivities) {
                    curMaxProcs = 1;
                }
                int curMaxProcs2 = curMaxProcs + numServiceProcs;
                int i3 = 0;
                while (i3 < this.mLRUProcesses.size() && this.mLRUProcesses.size() > curMaxProcs2) {
                    ProcessRecord app3 = this.mLRUProcesses.get(i3);
                    if (!app3.persistent && app3.activities.size() == 0 && app3.curReceiver == null && app3.services.size() == 0) {
                        Log.i(TAG, "Exiting empty application process " + app3.processName + " (" + (app3.thread != null ? app3.thread.asBinder() : null) + ")\n");
                        if (app3.pid > 0 && app3.pid != this.MY_PID) {
                            Process.killProcess(app3.pid);
                        } else {
                            try {
                                app3.thread.scheduleExit();
                            } catch (Exception e2) {
                            }
                        }
                        cleanUpApplicationRecordLocked(app3, false, i3);
                        i3--;
                    }
                    i3++;
                }
                int i4 = 0;
                while (i4 < this.mLRUProcesses.size() && this.mLRUProcesses.size() > curMaxProcs2) {
                    ProcessRecord app4 = this.mLRUProcesses.get(i4);
                    boolean canQuit = !app4.persistent && app4.curReceiver == null && app4.services.size() == 0 && app4.persistentActivities == 0;
                    int NUMA = app4.activities.size();
                    for (int j = 0; j < NUMA && canQuit; j++) {
                        HistoryRecord r = (HistoryRecord) app4.activities.get(j);
                        canQuit = (r.haveState || !r.stateNotNeeded) && !r.visible && r.stopped;
                    }
                    if (canQuit) {
                        for (int j2 = 0; j2 < NUMA; j2++) {
                            HistoryRecord r2 = (HistoryRecord) app4.activities.get(j2);
                            if (!r2.finishing) {
                                destroyActivityLocked(r2, false);
                            }
                            r2.resultTo = null;
                        }
                        Log.i(TAG, "Exiting application process " + app4.processName + " (" + (app4.thread != null ? app4.thread.asBinder() : null) + ")\n");
                        if (app4.pid > 0 && app4.pid != this.MY_PID) {
                            Process.killProcess(app4.pid);
                        } else {
                            try {
                                app4.thread.scheduleExit();
                            } catch (Exception e3) {
                            }
                        }
                        cleanUpApplicationRecordLocked(app4, false, i4);
                        i4--;
                    }
                    i4++;
                }
            }
            int curMaxActivities = 20;
            if (this.mAlwaysFinishActivities) {
                curMaxActivities = 1;
            }
            int i5 = 0;
            while (i5 < this.mLRUActivities.size() && this.mLRUActivities.size() > curMaxActivities) {
                HistoryRecord r3 = (HistoryRecord) this.mLRUActivities.get(i5);
                if ((r3.haveState || !r3.stateNotNeeded) && !r3.visible && r3.stopped && !r3.persistent && !r3.finishing) {
                    int origSize = this.mLRUActivities.size();
                    destroyActivityLocked(r3, true);
                    if (origSize > this.mLRUActivities.size()) {
                        i5--;
                    }
                }
                i5++;
            }
        }
    }

    public void signalPersistentProcesses(int sig) throws RemoteException {
        if (sig != IDLE_TIMEOUT_MSG) {
            throw new SecurityException("Only SIGNAL_USR1 is allowed");
        }
        synchronized (this) {
            if (checkCallingPermission("android.permission.SIGNAL_PERSISTENT_PROCESSES") != 0) {
                throw new SecurityException("Requires permission android.permission.SIGNAL_PERSISTENT_PROCESSES");
            }
            for (int i = this.mLRUProcesses.size() - 1; i >= 0; i--) {
                ProcessRecord r = this.mLRUProcesses.get(i);
                if (r.thread != null && r.persistent) {
                    Process.sendSignal(r.pid, sig);
                }
            }
        }
    }

    public boolean profileControl(String process, boolean start, String path, ParcelFileDescriptor fd) throws RemoteException {
        try {
            try {
                synchronized (this) {
                    if (checkCallingPermission("android.permission.SET_ACTIVITY_WATCHER") != 0) {
                        throw new SecurityException("Requires permission android.permission.SET_ACTIVITY_WATCHER");
                    }
                    if (start && fd == null) {
                        throw new IllegalArgumentException("null fd");
                    }
                    ProcessRecord proc = null;
                    try {
                        int pid = Integer.parseInt(process);
                        synchronized (this.mPidsSelfLocked) {
                            proc = this.mPidsSelfLocked.get(pid);
                        }
                    } catch (NumberFormatException e) {
                    }
                    if (proc == null) {
                        HashMap<String, SparseArray<ProcessRecord>> all = this.mProcessNames.getMap();
                        SparseArray<ProcessRecord> procs = all.get(process);
                        if (procs != null && procs.size() > 0) {
                            proc = procs.valueAt(0);
                        }
                    }
                    if (proc == null || proc.thread == null) {
                        throw new IllegalArgumentException("Unknown process: " + process);
                    }
                    boolean isSecure = "1".equals(SystemProperties.get(SYSTEM_SECURE, "0"));
                    if (isSecure && (proc.info.flags & 2) == 0) {
                        throw new SecurityException("Process not debuggable: " + proc);
                    }
                    proc.thread.profilerControl(start, path, fd);
                    fd = null;
                }
                return true;
            } catch (RemoteException e2) {
                throw new IllegalStateException("Process disappeared");
            }
        } finally {
            if (fd != null) {
                try {
                    fd.close();
                } catch (IOException e3) {
                }
            }
        }
    }

    @Override // com.android.server.Watchdog.Monitor
    public void monitor() {
        synchronized (this) {
        }
    }
}
