package com.android.server;

import android.app.ActivityManagerNative;
import android.app.AlarmManager;
import android.app.IActivityManager;
import android.app.IBackupAgent;
import android.app.PendingIntent;
import android.backup.IBackupManager;
import android.backup.IRestoreObserver;
import android.backup.IRestoreSession;
import android.backup.RestoreSet;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.pm.ApplicationInfo;
import android.content.pm.IPackageDataObserver;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.os.ParcelFileDescriptor;
import android.os.PowerManager;
import android.os.Process;
import android.os.RemoteException;
import android.provider.Settings;
import android.util.Log;
import android.util.SparseArray;
import com.android.internal.backup.IBackupTransport;
import com.android.internal.backup.LocalTransport;
import com.android.server.PackageManagerBackupAgent;
import java.io.EOFException;
import java.io.File;
import java.io.FileDescriptor;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/* loaded from: classes.dex */
class BackupManagerService extends IBackupManager.Stub {
    private static final long BACKUP_INTERVAL = 3600000;
    private static final boolean DEBUG = true;
    private static final long FIRST_BACKUP_INTERVAL = 43200000;
    private static final int MSG_RUN_BACKUP = 1;
    private static final int MSG_RUN_CLEAR = 4;
    private static final int MSG_RUN_FULL_BACKUP = 2;
    private static final int MSG_RUN_RESTORE = 3;
    private static final String PACKAGE_MANAGER_SENTINEL = "@pm@";
    private static final String RUN_BACKUP_ACTION = "_backup_run_";
    private static final String TAG = "BackupManagerService";
    static final long TIMEOUT_INTERVAL = 10000;
    private RestoreSession mActiveRestoreSession;
    private AlarmManager mAlarmManager;
    private final BackupHandler mBackupHandler;
    private File mBaseStateDir;
    private volatile boolean mClearingData;
    private IBackupAgent mConnectedAgent;
    private volatile boolean mConnecting;
    private Context mContext;
    private String mCurrentTransport;
    private File mDataDir;
    private boolean mEnabled;
    private IBackupTransport mGoogleTransport;
    private File mJournal;
    private File mJournalDir;
    private RandomAccessFile mJournalStream;
    private IBackupTransport mLocalTransport;
    private PackageManager mPackageManager;
    private PowerManager mPowerManager;
    private boolean mProvisioned;
    private IntentFilter mRunBackupFilter;
    private PendingIntent mRunBackupIntent;
    private BroadcastReceiver mRunBackupReceiver;
    private PowerManager.WakeLock mWakelock;
    private final SparseArray<HashSet<ApplicationInfo>> mBackupParticipants = new SparseArray<>();
    private HashMap<ApplicationInfo, BackupRequest> mPendingBackups = new HashMap<>();
    private final Object mQueueLock = new Object();
    private final Object mAgentConnectLock = new Object();
    private final Object mClearDataLock = new Object();
    private final HashMap<String, IBackupTransport> mTransports = new HashMap<>();
    BroadcastReceiver mBroadcastReceiver = new BroadcastReceiver() { // from class: com.android.server.BackupManagerService.1
        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            String pkgName;
            Log.d(BackupManagerService.TAG, "Received broadcast " + intent);
            Uri uri = intent.getData();
            if (uri != null && (pkgName = uri.getSchemeSpecificPart()) != null) {
                String action = intent.getAction();
                if ("android.intent.action.PACKAGE_ADDED".equals(action)) {
                    synchronized (BackupManagerService.this.mBackupParticipants) {
                        Bundle extras = intent.getExtras();
                        if (extras != null && extras.getBoolean("android.intent.extra.REPLACING", false)) {
                            BackupManagerService.this.updatePackageParticipantsLocked(pkgName);
                        } else {
                            BackupManagerService.this.addPackageParticipantsLocked(pkgName);
                        }
                    }
                    return;
                }
                if ("android.intent.action.PACKAGE_REMOVED".equals(action)) {
                    Bundle extras2 = intent.getExtras();
                    if (extras2 == null || !extras2.getBoolean("android.intent.extra.REPLACING", false)) {
                        synchronized (BackupManagerService.this.mBackupParticipants) {
                            BackupManagerService.this.removePackageParticipantsLocked(pkgName);
                        }
                    }
                }
            }
        }
    };
    ServiceConnection mGoogleConnection = new ServiceConnection() { // from class: com.android.server.BackupManagerService.2
        @Override // android.content.ServiceConnection
        public void onServiceConnected(ComponentName name, IBinder service) {
            Log.v(BackupManagerService.TAG, "Connected to Google transport");
            BackupManagerService.this.mGoogleTransport = IBackupTransport.Stub.asInterface(service);
            BackupManagerService.this.registerTransport(name.flattenToShortString(), BackupManagerService.this.mGoogleTransport);
        }

        @Override // android.content.ServiceConnection
        public void onServiceDisconnected(ComponentName name) {
            Log.v(BackupManagerService.TAG, "Disconnected from Google transport");
            BackupManagerService.this.mGoogleTransport = null;
            BackupManagerService.this.registerTransport(name.flattenToShortString(), null);
        }
    };
    private IActivityManager mActivityManager = ActivityManagerNative.getDefault();

    private class BackupRequest {
        public ApplicationInfo appInfo;
        public boolean fullBackup;

        BackupRequest(ApplicationInfo app, boolean isFull) {
            this.appInfo = app;
            this.fullBackup = isFull;
        }

        public String toString() {
            return "BackupRequest{app=" + this.appInfo + " full=" + this.fullBackup + "}";
        }
    }

    private class RestoreParams {
        public IRestoreObserver observer;
        public long token;
        public IBackupTransport transport;

        RestoreParams(IBackupTransport _transport, IRestoreObserver _obs, long _token) {
            this.transport = _transport;
            this.observer = _obs;
            this.token = _token;
        }
    }

    private class ClearParams {
        public PackageInfo packageInfo;
        public IBackupTransport transport;

        ClearParams(IBackupTransport _transport, PackageInfo _info) {
            this.transport = _transport;
            this.packageInfo = _info;
        }
    }

    public BackupManagerService(Context context) {
        this.mBackupHandler = new BackupHandler();
        this.mContext = context;
        this.mPackageManager = context.getPackageManager();
        this.mAlarmManager = (AlarmManager) context.getSystemService("alarm");
        this.mPowerManager = (PowerManager) context.getSystemService("power");
        boolean areEnabled = Settings.Secure.getInt(context.getContentResolver(), "backup_enabled", 0) != 0;
        this.mProvisioned = Settings.Secure.getInt(context.getContentResolver(), "backup_provisioned", 1) != 0;
        this.mBaseStateDir = new File(Environment.getDataDirectory(), "backup");
        this.mDataDir = Environment.getDownloadCacheDirectory();
        this.mRunBackupReceiver = new RunBackupReceiver();
        this.mRunBackupFilter = new IntentFilter();
        this.mRunBackupFilter.addAction(RUN_BACKUP_ACTION);
        context.registerReceiver(this.mRunBackupReceiver, this.mRunBackupFilter);
        Intent backupIntent = new Intent(RUN_BACKUP_ACTION);
        backupIntent.addFlags(1073741824);
        this.mRunBackupIntent = PendingIntent.getBroadcast(context, 1, backupIntent, 0);
        this.mJournalDir = new File(this.mBaseStateDir, "pending");
        this.mJournalDir.mkdirs();
        makeJournalLocked();
        synchronized (this.mBackupParticipants) {
            addPackageParticipantsLocked(null);
        }
        this.mLocalTransport = new LocalTransport(context);
        ComponentName localName = new ComponentName(context, (Class<?>) LocalTransport.class);
        registerTransport(localName.flattenToShortString(), this.mLocalTransport);
        this.mGoogleTransport = null;
        this.mCurrentTransport = Settings.Secure.getString(context.getContentResolver(), "backup_transport");
        if ("".equals(this.mCurrentTransport)) {
            this.mCurrentTransport = null;
        }
        Log.v(TAG, "Starting with transport " + this.mCurrentTransport);
        Intent intent = new Intent().setComponent(new ComponentName("com.google.android.backup", "com.google.android.backup.BackupTransportService"));
        context.bindService(intent, this.mGoogleConnection, 1);
        parseLeftoverJournals();
        IntentFilter filter = new IntentFilter();
        filter.addAction("android.intent.action.PACKAGE_ADDED");
        filter.addAction("android.intent.action.PACKAGE_REMOVED");
        filter.addDataScheme("package");
        this.mContext.registerReceiver(this.mBroadcastReceiver, filter);
        this.mWakelock = this.mPowerManager.newWakeLock(1, "backup");
        setBackupEnabled(areEnabled);
    }

    private class RunBackupReceiver extends BroadcastReceiver {
        private RunBackupReceiver() {
        }

        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            if (BackupManagerService.RUN_BACKUP_ACTION.equals(intent.getAction())) {
                Log.v(BackupManagerService.TAG, "Running a backup pass");
                synchronized (BackupManagerService.this.mQueueLock) {
                    BackupManagerService.this.mWakelock.acquire();
                    Message msg = BackupManagerService.this.mBackupHandler.obtainMessage(1);
                    BackupManagerService.this.mBackupHandler.sendMessage(msg);
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void makeJournalLocked() {
        try {
            this.mJournal = File.createTempFile("journal", null, this.mJournalDir);
            this.mJournalStream = new RandomAccessFile(this.mJournal, "rwd");
        } catch (IOException e) {
            Log.e(TAG, "Unable to write backup journals");
            this.mJournal = null;
            this.mJournalStream = null;
        }
    }

    private void parseLeftoverJournals() {
        if (this.mJournal != null) {
            File[] allJournals = this.mJournalDir.listFiles();
            for (File f : allJournals) {
                if (f.compareTo(this.mJournal) != 0) {
                    try {
                        Log.i(TAG, "Found stale backup journal, scheduling:");
                        RandomAccessFile in = new RandomAccessFile(f, "r");
                        while (true) {
                            String packageName = in.readUTF();
                            Log.i(TAG, "    + " + packageName);
                            dataChanged(packageName);
                        }
                    } catch (EOFException e) {
                        f.delete();
                    } catch (Exception e2) {
                        f.delete();
                    } catch (Throwable th) {
                        f.delete();
                        throw th;
                    }
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void registerTransport(String name, IBackupTransport transport) {
        synchronized (this.mTransports) {
            Log.v(TAG, "Registering transport " + name + " = " + transport);
            this.mTransports.put(name, transport);
        }
    }

    private class BackupHandler extends Handler {
        private BackupHandler() {
        }

        @Override // android.os.Handler
        public void handleMessage(Message msg) {
            switch (msg.what) {
                case 1:
                    IBackupTransport transport = BackupManagerService.this.getTransport(BackupManagerService.this.mCurrentTransport);
                    if (transport == null) {
                        Log.v(BackupManagerService.TAG, "Backup requested but no transport available");
                        BackupManagerService.this.mWakelock.release();
                        return;
                    }
                    ArrayList<BackupRequest> queue = new ArrayList<>();
                    File oldJournal = BackupManagerService.this.mJournal;
                    synchronized (BackupManagerService.this.mQueueLock) {
                        if (BackupManagerService.this.mPendingBackups.size() > 0) {
                            for (BackupRequest b : BackupManagerService.this.mPendingBackups.values()) {
                                queue.add(b);
                            }
                            Log.v(BackupManagerService.TAG, "clearing pending backups");
                            BackupManagerService.this.mPendingBackups.clear();
                            if (BackupManagerService.this.mJournalStream != null) {
                                try {
                                    BackupManagerService.this.mJournalStream.close();
                                } catch (IOException e) {
                                }
                                BackupManagerService.this.makeJournalLocked();
                            }
                            BackupManagerService.this.new PerformBackupThread(transport, queue, oldJournal).start();
                        } else {
                            Log.v(BackupManagerService.TAG, "Backup requested but nothing pending");
                            BackupManagerService.this.mWakelock.release();
                        }
                    }
                    return;
                case 2:
                default:
                    return;
                case 3:
                    RestoreParams params = (RestoreParams) msg.obj;
                    Log.d(BackupManagerService.TAG, "MSG_RUN_RESTORE observer=" + params.observer);
                    BackupManagerService.this.new PerformRestoreThread(params.transport, params.observer, params.token).start();
                    return;
                case 4:
                    ClearParams params2 = (ClearParams) msg.obj;
                    BackupManagerService.this.new PerformClearThread(params2.transport, params2.packageInfo).start();
                    return;
            }
        }
    }

    void addPackageParticipantsLocked(String packageName) {
        Log.v(TAG, "addPackageParticipantsLocked: " + packageName);
        List<PackageInfo> targetApps = allAgentPackages();
        addPackageParticipantsLockedInner(packageName, targetApps);
    }

    private void addPackageParticipantsLockedInner(String packageName, List<PackageInfo> targetPkgs) {
        Log.v(TAG, "Adding " + targetPkgs.size() + " backup participants:");
        for (PackageInfo p : targetPkgs) {
            Log.v(TAG, "    " + p + " agent=" + p.applicationInfo.backupAgentName + " uid=" + p.applicationInfo.uid);
        }
        for (PackageInfo pkg : targetPkgs) {
            if (packageName == null || pkg.packageName.equals(packageName)) {
                int uid = pkg.applicationInfo.uid;
                HashSet<ApplicationInfo> set = this.mBackupParticipants.get(uid);
                if (set == null) {
                    set = new HashSet<>();
                    this.mBackupParticipants.put(uid, set);
                }
                set.add(pkg.applicationInfo);
            }
        }
    }

    void removePackageParticipantsLocked(String packageName) {
        List<PackageInfo> allApps;
        Log.v(TAG, "removePackageParticipantsLocked: " + packageName);
        if (packageName != null) {
            allApps = new ArrayList<>();
            try {
                allApps.add(this.mPackageManager.getPackageInfo(packageName, 64));
            } catch (Exception e) {
            }
        } else {
            allApps = allAgentPackages();
        }
        removePackageParticipantsLockedInner(packageName, allApps);
    }

    private void removePackageParticipantsLockedInner(String packageName, List<PackageInfo> agents) {
        Log.v(TAG, "removePackageParticipantsLockedInner (" + packageName + ") removing " + agents.size() + " entries");
        for (PackageInfo p : agents) {
            Log.v(TAG, "    - " + p);
        }
        for (PackageInfo pkg : agents) {
            if (packageName == null || pkg.packageName.equals(packageName)) {
                int uid = pkg.applicationInfo.uid;
                HashSet<ApplicationInfo> set = this.mBackupParticipants.get(uid);
                if (set != null) {
                    Iterator i$ = set.iterator();
                    while (true) {
                        if (!i$.hasNext()) {
                            break;
                        }
                        ApplicationInfo entry = i$.next();
                        if (entry.packageName.equals(pkg.packageName)) {
                            set.remove(entry);
                            break;
                        }
                    }
                    if (set.size() == 0) {
                        this.mBackupParticipants.delete(uid);
                    }
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public List<PackageInfo> allAgentPackages() {
        List<PackageInfo> packages = this.mPackageManager.getInstalledPackages(64);
        int N = packages.size();
        for (int a = N - 1; a >= 0; a--) {
            ApplicationInfo app = packages.get(a).applicationInfo;
            if ((app.flags & 16384) == 0 || app.backupAgentName == null) {
                packages.remove(a);
            }
        }
        return packages;
    }

    void updatePackageParticipantsLocked(String packageName) {
        if (packageName != null) {
            Log.v(TAG, "updatePackageParticipantsLocked: " + packageName);
            List<PackageInfo> allApps = allAgentPackages();
            removePackageParticipantsLockedInner(packageName, allApps);
            addPackageParticipantsLockedInner(packageName, allApps);
            return;
        }
        Log.e(TAG, "updatePackageParticipants called with null package name");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public IBackupTransport getTransport(String transportName) {
        IBackupTransport transport;
        synchronized (this.mTransports) {
            transport = this.mTransports.get(transportName);
            if (transport == null) {
                Log.w(TAG, "Requested unavailable transport: " + transportName);
            }
        }
        return transport;
    }

    IBackupAgent bindToAgentSynchronous(ApplicationInfo app, int mode) {
        IBackupAgent agent = null;
        synchronized (this.mAgentConnectLock) {
            this.mConnecting = DEBUG;
            this.mConnectedAgent = null;
            try {
                if (this.mActivityManager.bindBackupAgent(app, mode)) {
                    Log.d(TAG, "awaiting agent for " + app);
                    long timeoutMark = System.currentTimeMillis() + TIMEOUT_INTERVAL;
                    while (this.mConnecting && this.mConnectedAgent == null && System.currentTimeMillis() < timeoutMark) {
                        try {
                            this.mAgentConnectLock.wait(5000L);
                        } catch (InterruptedException e) {
                            return null;
                        }
                    }
                    if (this.mConnecting) {
                        Log.w(TAG, "Timeout waiting for agent " + app);
                        return null;
                    }
                    agent = this.mConnectedAgent;
                }
            } catch (RemoteException e2) {
            }
            return agent;
        }
    }

    void clearApplicationDataSynchronous(String packageName) {
        try {
            PackageInfo info = this.mPackageManager.getPackageInfo(packageName, 0);
            if ((info.applicationInfo.flags & 64) == 0) {
                Log.i(TAG, "allowClearUserData=false so not wiping " + packageName);
                return;
            }
            IPackageDataObserver clearDataObserver = new ClearDataObserver();
            synchronized (this.mClearDataLock) {
                this.mClearingData = DEBUG;
                this.mPackageManager.clearApplicationUserData(packageName, clearDataObserver);
                long timeoutMark = System.currentTimeMillis() + TIMEOUT_INTERVAL;
                while (this.mClearingData && System.currentTimeMillis() < timeoutMark) {
                    try {
                        this.mClearDataLock.wait(5000L);
                    } catch (InterruptedException e) {
                        this.mClearingData = false;
                    }
                }
            }
        } catch (PackageManager.NameNotFoundException e2) {
            Log.w(TAG, "Tried to clear data for " + packageName + " but not found");
        }
    }

    class ClearDataObserver extends IPackageDataObserver.Stub {
        ClearDataObserver() {
        }

        public void onRemoveCompleted(String packageName, boolean succeeded) throws RemoteException {
            synchronized (BackupManagerService.this.mClearDataLock) {
                BackupManagerService.this.mClearingData = false;
                BackupManagerService.this.mClearDataLock.notifyAll();
            }
        }
    }

    class PerformBackupThread extends Thread {
        private static final String TAG = "PerformBackupThread";
        File mJournal;
        ArrayList<BackupRequest> mQueue;
        File mStateDir;
        IBackupTransport mTransport;

        public PerformBackupThread(IBackupTransport transport, ArrayList<BackupRequest> queue, File journal) {
            this.mTransport = transport;
            this.mQueue = queue;
            this.mJournal = journal;
            try {
                this.mStateDir = new File(BackupManagerService.this.mBaseStateDir, transport.transportDirName());
            } catch (RemoteException e) {
            }
            this.mStateDir.mkdirs();
        }

        @Override // java.lang.Thread, java.lang.Runnable
        public void run() {
            Log.v(TAG, "Beginning backup of " + this.mQueue.size() + " targets");
            Process.setThreadPriority(10);
            PackageManagerBackupAgent pmAgent = new PackageManagerBackupAgent(BackupManagerService.this.mPackageManager, BackupManagerService.this.allAgentPackages());
            BackupRequest pmRequest = BackupManagerService.this.new BackupRequest(new ApplicationInfo(), false);
            pmRequest.appInfo.packageName = BackupManagerService.PACKAGE_MANAGER_SENTINEL;
            processOneBackup(pmRequest, IBackupAgent.Stub.asInterface(pmAgent.onBind()), this.mTransport);
            doQueuedBackups(this.mTransport);
            try {
                if (!this.mTransport.finishBackup()) {
                    Log.e(TAG, "Backup failure in finishBackup()");
                }
            } catch (RemoteException e) {
                Log.e(TAG, "Error in finishBackup()", e);
            }
            if (!this.mJournal.delete()) {
                Log.e(TAG, "Unable to remove backup journal file " + this.mJournal.getAbsolutePath());
            }
            BackupManagerService.this.mWakelock.release();
        }

        private void doQueuedBackups(IBackupTransport transport) {
            Iterator i$ = this.mQueue.iterator();
            while (i$.hasNext()) {
                BackupRequest request = i$.next();
                Log.d(TAG, "starting agent for backup of " + request);
                int mode = request.fullBackup ? 1 : 0;
                try {
                    IBackupAgent agent = BackupManagerService.this.bindToAgentSynchronous(request.appInfo, mode);
                    if (agent != null) {
                        processOneBackup(request, agent, transport);
                    }
                    BackupManagerService.this.mActivityManager.unbindBackupAgent(request.appInfo);
                } catch (RemoteException e) {
                    Log.v(TAG, "bind/backup threw");
                    e.printStackTrace();
                } catch (SecurityException ex) {
                    Log.d(TAG, "error in bind/backup", ex);
                }
            }
        }

        void processOneBackup(BackupRequest request, IBackupAgent agent, IBackupTransport transport) {
            PackageInfo packInfo;
            String packageName = request.appInfo.packageName;
            Log.d(TAG, "processOneBackup doBackup() on " + packageName);
            try {
                if (!packageName.equals(BackupManagerService.PACKAGE_MANAGER_SENTINEL)) {
                    packInfo = BackupManagerService.this.mPackageManager.getPackageInfo(packageName, 64);
                } else {
                    packInfo = new PackageInfo();
                    packInfo.packageName = packageName;
                }
                File savedStateName = new File(this.mStateDir, packageName);
                File backupDataName = new File(BackupManagerService.this.mDataDir, packageName + ".data");
                File newStateName = new File(this.mStateDir, packageName + ".new");
                ParcelFileDescriptor savedState = request.fullBackup ? null : ParcelFileDescriptor.open(savedStateName, 402653184);
                backupDataName.delete();
                ParcelFileDescriptor backupData = ParcelFileDescriptor.open(backupDataName, 939524096);
                newStateName.delete();
                ParcelFileDescriptor newState = ParcelFileDescriptor.open(newStateName, 939524096);
                try {
                    agent.doBackup(savedState, backupData, newState);
                    if (1 != 0) {
                        Log.v(TAG, "doBackup() success");
                        if (backupDataName.length() > 0) {
                            if (!transport.performBackup(packInfo, ParcelFileDescriptor.open(backupDataName, 268435456))) {
                                Log.e(TAG, "Backup failure in performBackup()");
                            }
                        } else {
                            Log.i(TAG, "no backup data written; not calling transport");
                        }
                        backupDataName.delete();
                        newStateName.renameTo(savedStateName);
                    }
                } finally {
                    if (savedState != null) {
                        savedState.close();
                    }
                    backupData.close();
                    newState.close();
                }
            } catch (Exception e) {
                Log.e(TAG, "Error backing up " + packageName, e);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean signaturesMatch(Signature[] storedSigs, Signature[] deviceSigs) {
        Log.v(TAG, "signaturesMatch(): stored=" + storedSigs + " device=" + deviceSigs);
        if ((storedSigs == null || storedSigs.length == 0) && (deviceSigs == null || deviceSigs.length == 0)) {
            return DEBUG;
        }
        if (storedSigs == null || deviceSigs == null) {
            return false;
        }
        int nDevice = deviceSigs.length;
        for (Signature signature : storedSigs) {
            boolean match = false;
            int j = 0;
            while (true) {
                if (j >= nDevice) {
                    break;
                }
                if (!signature.equals(deviceSigs[j])) {
                    j++;
                } else {
                    match = DEBUG;
                    break;
                }
            }
            if (!match) {
                return false;
            }
        }
        return DEBUG;
    }

    class PerformRestoreThread extends Thread {
        private RestoreSet mImage;
        private IRestoreObserver mObserver;
        private File mStateDir;
        private long mToken;
        private IBackupTransport mTransport;

        class RestoreRequest {
            public PackageInfo app;
            public int storedAppVersion;

            RestoreRequest(PackageInfo _app, int _version) {
                this.app = _app;
                this.storedAppVersion = _version;
            }
        }

        PerformRestoreThread(IBackupTransport transport, IRestoreObserver observer, long restoreSetToken) {
            this.mTransport = transport;
            Log.d(BackupManagerService.TAG, "PerformRestoreThread mObserver=" + this.mObserver);
            this.mObserver = observer;
            this.mToken = restoreSetToken;
            try {
                this.mStateDir = new File(BackupManagerService.this.mBaseStateDir, transport.transportDirName());
            } catch (RemoteException e) {
            }
            this.mStateDir.mkdirs();
        }

        @Override // java.lang.Thread, java.lang.Runnable
        public void run() {
            Log.v(BackupManagerService.TAG, "Beginning restore process mTransport=" + this.mTransport + " mObserver=" + this.mObserver + " mToken=" + this.mToken);
            try {
                try {
                    try {
                        RestoreSet[] images = this.mTransport.getAvailableRestoreSets();
                        if (images == null) {
                            Log.e(BackupManagerService.TAG, "Error getting restore sets");
                            return;
                        }
                        if (images.length == 0) {
                            Log.i(BackupManagerService.TAG, "No restore sets available");
                            try {
                                this.mTransport.finishRestore();
                            } catch (RemoteException e) {
                                Log.e(BackupManagerService.TAG, "Error finishing restore", e);
                            }
                            Log.d(BackupManagerService.TAG, "finishing restore mObserver=" + this.mObserver);
                            if (this.mObserver != null) {
                                try {
                                    this.mObserver.restoreFinished(-1);
                                } catch (RemoteException e2) {
                                    Log.d(BackupManagerService.TAG, "Restore observer died at restoreFinished");
                                }
                            }
                            BackupManagerService.this.mWakelock.release();
                            return;
                        }
                        this.mImage = images[0];
                        ArrayList<PackageInfo> restorePackages = new ArrayList<>();
                        PackageInfo omPackage = new PackageInfo();
                        omPackage.packageName = BackupManagerService.PACKAGE_MANAGER_SENTINEL;
                        restorePackages.add(omPackage);
                        List<PackageInfo> agentPackages = BackupManagerService.this.allAgentPackages();
                        restorePackages.addAll(agentPackages);
                        if (this.mObserver != null) {
                            try {
                                this.mObserver.restoreStarting(restorePackages.size());
                            } catch (RemoteException e3) {
                                Log.d(BackupManagerService.TAG, "Restore observer died at restoreStarting");
                                this.mObserver = null;
                            }
                        }
                        if (!this.mTransport.startRestore(this.mToken, (PackageInfo[]) restorePackages.toArray(new PackageInfo[0]))) {
                            Log.e(BackupManagerService.TAG, "Error starting restore operation");
                            try {
                                this.mTransport.finishRestore();
                            } catch (RemoteException e4) {
                                Log.e(BackupManagerService.TAG, "Error finishing restore", e4);
                            }
                            Log.d(BackupManagerService.TAG, "finishing restore mObserver=" + this.mObserver);
                            if (this.mObserver != null) {
                                try {
                                    this.mObserver.restoreFinished(-1);
                                } catch (RemoteException e5) {
                                    Log.d(BackupManagerService.TAG, "Restore observer died at restoreFinished");
                                }
                            }
                            BackupManagerService.this.mWakelock.release();
                            return;
                        }
                        String packageName = this.mTransport.nextRestorePackage();
                        if (packageName == null) {
                            Log.e(BackupManagerService.TAG, "Error getting first restore package");
                            try {
                                this.mTransport.finishRestore();
                            } catch (RemoteException e6) {
                                Log.e(BackupManagerService.TAG, "Error finishing restore", e6);
                            }
                            Log.d(BackupManagerService.TAG, "finishing restore mObserver=" + this.mObserver);
                            if (this.mObserver != null) {
                                try {
                                    this.mObserver.restoreFinished(-1);
                                } catch (RemoteException e7) {
                                    Log.d(BackupManagerService.TAG, "Restore observer died at restoreFinished");
                                }
                            }
                            BackupManagerService.this.mWakelock.release();
                            return;
                        }
                        if (packageName.equals("")) {
                            Log.i(BackupManagerService.TAG, "No restore data available");
                            try {
                                this.mTransport.finishRestore();
                            } catch (RemoteException e8) {
                                Log.e(BackupManagerService.TAG, "Error finishing restore", e8);
                            }
                            Log.d(BackupManagerService.TAG, "finishing restore mObserver=" + this.mObserver);
                            if (this.mObserver != null) {
                                try {
                                    this.mObserver.restoreFinished(-1);
                                } catch (RemoteException e9) {
                                    Log.d(BackupManagerService.TAG, "Restore observer died at restoreFinished");
                                }
                            }
                            BackupManagerService.this.mWakelock.release();
                            return;
                        }
                        if (!packageName.equals(BackupManagerService.PACKAGE_MANAGER_SENTINEL)) {
                            Log.e(BackupManagerService.TAG, "Expected restore data for \"@pm@\", found only \"" + packageName + "\"");
                            try {
                                this.mTransport.finishRestore();
                            } catch (RemoteException e10) {
                                Log.e(BackupManagerService.TAG, "Error finishing restore", e10);
                            }
                            Log.d(BackupManagerService.TAG, "finishing restore mObserver=" + this.mObserver);
                            if (this.mObserver != null) {
                                try {
                                    this.mObserver.restoreFinished(-1);
                                } catch (RemoteException e11) {
                                    Log.d(BackupManagerService.TAG, "Restore observer died at restoreFinished");
                                }
                            }
                            BackupManagerService.this.mWakelock.release();
                            return;
                        }
                        PackageManagerBackupAgent pmAgent = new PackageManagerBackupAgent(BackupManagerService.this.mPackageManager, agentPackages);
                        processOneRestore(omPackage, 0, IBackupAgent.Stub.asInterface(pmAgent.onBind()));
                        if (!pmAgent.hasMetadata()) {
                            Log.i(BackupManagerService.TAG, "No restore metadata available, so not restoring settings");
                            try {
                                this.mTransport.finishRestore();
                            } catch (RemoteException e12) {
                                Log.e(BackupManagerService.TAG, "Error finishing restore", e12);
                            }
                            Log.d(BackupManagerService.TAG, "finishing restore mObserver=" + this.mObserver);
                            if (this.mObserver != null) {
                                try {
                                    this.mObserver.restoreFinished(-1);
                                } catch (RemoteException e13) {
                                    Log.d(BackupManagerService.TAG, "Restore observer died at restoreFinished");
                                }
                            }
                            BackupManagerService.this.mWakelock.release();
                            return;
                        }
                        int count = 0;
                        while (true) {
                            String packageName2 = this.mTransport.nextRestorePackage();
                            if (packageName2 == null) {
                                Log.e(BackupManagerService.TAG, "Error getting next restore package");
                                try {
                                    this.mTransport.finishRestore();
                                } catch (RemoteException e14) {
                                    Log.e(BackupManagerService.TAG, "Error finishing restore", e14);
                                }
                                Log.d(BackupManagerService.TAG, "finishing restore mObserver=" + this.mObserver);
                                if (this.mObserver != null) {
                                    try {
                                        this.mObserver.restoreFinished(-1);
                                    } catch (RemoteException e15) {
                                        Log.d(BackupManagerService.TAG, "Restore observer died at restoreFinished");
                                    }
                                }
                                BackupManagerService.this.mWakelock.release();
                                return;
                            }
                            if (packageName2.equals("")) {
                                try {
                                    this.mTransport.finishRestore();
                                } catch (RemoteException e16) {
                                    Log.e(BackupManagerService.TAG, "Error finishing restore", e16);
                                }
                                Log.d(BackupManagerService.TAG, "finishing restore mObserver=" + this.mObserver);
                                if (this.mObserver != null) {
                                    try {
                                        this.mObserver.restoreFinished(0);
                                    } catch (RemoteException e17) {
                                        Log.d(BackupManagerService.TAG, "Restore observer died at restoreFinished");
                                    }
                                }
                                BackupManagerService.this.mWakelock.release();
                                return;
                            }
                            if (this.mObserver != null) {
                                count++;
                                try {
                                    this.mObserver.onUpdate(count);
                                } catch (RemoteException e18) {
                                    Log.d(BackupManagerService.TAG, "Restore observer died in onUpdate");
                                    this.mObserver = null;
                                }
                            }
                            PackageManagerBackupAgent.Metadata metaInfo = pmAgent.getRestoredMetadata(packageName2);
                            if (metaInfo == null) {
                                Log.e(BackupManagerService.TAG, "Missing metadata for " + packageName2);
                            } else {
                                PackageInfo packageInfo = BackupManagerService.this.mPackageManager.getPackageInfo(packageName2, 64);
                                if (metaInfo.versionCode > packageInfo.versionCode) {
                                    Log.w(BackupManagerService.TAG, "Package " + packageName2 + " restore version [" + metaInfo.versionCode + "] is too new for installed version [" + packageInfo.versionCode + "]");
                                } else if (BackupManagerService.this.signaturesMatch(metaInfo.signatures, packageInfo.signatures)) {
                                    Log.v(BackupManagerService.TAG, "Package " + packageName2 + " restore version [" + metaInfo.versionCode + "] is compatible with installed version [" + packageInfo.versionCode + "]");
                                    BackupManagerService.this.clearApplicationDataSynchronous(packageName2);
                                    IBackupAgent agent = BackupManagerService.this.bindToAgentSynchronous(packageInfo.applicationInfo, 2);
                                    if (agent == null) {
                                        Log.w(BackupManagerService.TAG, "Can't find backup agent for " + packageName2);
                                    } else {
                                        try {
                                            processOneRestore(packageInfo, metaInfo.versionCode, agent);
                                            BackupManagerService.this.mActivityManager.unbindBackupAgent(packageInfo.applicationInfo);
                                        } catch (Throwable th) {
                                            BackupManagerService.this.mActivityManager.unbindBackupAgent(packageInfo.applicationInfo);
                                            throw th;
                                        }
                                    }
                                } else {
                                    Log.w(BackupManagerService.TAG, "Signature mismatch restoring " + packageName2);
                                }
                            }
                        }
                    } finally {
                        try {
                            this.mTransport.finishRestore();
                        } catch (RemoteException e19) {
                            Log.e(BackupManagerService.TAG, "Error finishing restore", e19);
                        }
                        Log.d(BackupManagerService.TAG, "finishing restore mObserver=" + this.mObserver);
                        if (this.mObserver != null) {
                            try {
                                this.mObserver.restoreFinished(-1);
                            } catch (RemoteException e20) {
                                Log.d(BackupManagerService.TAG, "Restore observer died at restoreFinished");
                            }
                        }
                        BackupManagerService.this.mWakelock.release();
                    }
                } catch (RemoteException e21) {
                    Log.e(BackupManagerService.TAG, "Error restoring data", e21);
                    try {
                        this.mTransport.finishRestore();
                    } catch (RemoteException e22) {
                        Log.e(BackupManagerService.TAG, "Error finishing restore", e22);
                    }
                    Log.d(BackupManagerService.TAG, "finishing restore mObserver=" + this.mObserver);
                    if (this.mObserver != null) {
                        try {
                            this.mObserver.restoreFinished(-1);
                        } catch (RemoteException e23) {
                            Log.d(BackupManagerService.TAG, "Restore observer died at restoreFinished");
                        }
                    }
                    BackupManagerService.this.mWakelock.release();
                }
            } catch (PackageManager.NameNotFoundException e24) {
                Log.e(BackupManagerService.TAG, "Invalid paackage restoring data", e24);
                try {
                    this.mTransport.finishRestore();
                } catch (RemoteException e25) {
                    Log.e(BackupManagerService.TAG, "Error finishing restore", e25);
                }
                Log.d(BackupManagerService.TAG, "finishing restore mObserver=" + this.mObserver);
                if (this.mObserver != null) {
                    try {
                        this.mObserver.restoreFinished(-1);
                    } catch (RemoteException e26) {
                        Log.d(BackupManagerService.TAG, "Restore observer died at restoreFinished");
                    }
                }
                BackupManagerService.this.mWakelock.release();
            }
        }

        void processOneRestore(PackageInfo app, int appVersionCode, IBackupAgent agent) {
            String packageName = app.packageName;
            Log.d(BackupManagerService.TAG, "processOneRestore packageName=" + packageName);
            File backupDataName = new File(BackupManagerService.this.mDataDir, packageName + ".restore");
            backupDataName.delete();
            try {
                ParcelFileDescriptor backupData = ParcelFileDescriptor.open(backupDataName, 939524096);
                try {
                    if (!this.mTransport.getRestoreData(backupData)) {
                        Log.e(BackupManagerService.TAG, "Error getting restore data for " + packageName);
                        return;
                    }
                    backupData.close();
                    File newStateName = new File(this.mStateDir, packageName + ".new");
                    ParcelFileDescriptor newState = ParcelFileDescriptor.open(newStateName, 939524096);
                    backupData = ParcelFileDescriptor.open(backupDataName, 268435456);
                    try {
                        agent.doRestore(backupData, appVersionCode, newState);
                        newState.close();
                        backupData.close();
                        File savedStateName = new File(this.mStateDir, packageName);
                        newStateName.renameTo(savedStateName);
                        return;
                    } catch (Throwable th) {
                        newState.close();
                        throw th;
                    }
                } finally {
                    backupData.close();
                }
            } catch (Exception e) {
                Log.e(BackupManagerService.TAG, "Error restoring data for " + packageName, e);
            }
            Log.e(BackupManagerService.TAG, "Error restoring data for " + packageName, e);
        }
    }

    class PerformClearThread extends Thread {
        PackageInfo mPackage;
        IBackupTransport mTransport;

        PerformClearThread(IBackupTransport transport, PackageInfo packageInfo) {
            this.mTransport = transport;
            this.mPackage = packageInfo;
        }

        @Override // java.lang.Thread, java.lang.Runnable
        public void run() {
            try {
                File stateDir = new File(BackupManagerService.this.mBaseStateDir, this.mTransport.transportDirName());
                File stateFile = new File(stateDir, this.mPackage.packageName);
                stateFile.delete();
                this.mTransport.clearBackupData(this.mPackage);
                try {
                    this.mTransport.finishBackup();
                } catch (RemoteException e) {
                }
                BackupManagerService.this.mWakelock.release();
            } catch (RemoteException e2) {
                try {
                    this.mTransport.finishBackup();
                } catch (RemoteException e3) {
                }
                BackupManagerService.this.mWakelock.release();
            } catch (Throwable th) {
                try {
                    this.mTransport.finishBackup();
                } catch (RemoteException e4) {
                }
                BackupManagerService.this.mWakelock.release();
                throw th;
            }
        }
    }

    public void dataChanged(String packageName) throws RemoteException {
        HashSet<ApplicationInfo> targets;
        if (this.mContext.checkPermission("android.permission.BACKUP", Binder.getCallingPid(), Binder.getCallingUid()) == -1) {
            targets = this.mBackupParticipants.get(Binder.getCallingUid());
        } else {
            targets = new HashSet<>();
            int N = this.mBackupParticipants.size();
            for (int i = 0; i < N; i++) {
                HashSet<ApplicationInfo> s = this.mBackupParticipants.valueAt(i);
                if (s != null) {
                    targets.addAll(s);
                }
            }
        }
        if (targets != null) {
            synchronized (this.mQueueLock) {
                Iterator<ApplicationInfo> it = targets.iterator();
                while (it.hasNext()) {
                    ApplicationInfo app = it.next();
                    if (app.packageName.equals(packageName)) {
                        BackupRequest req = new BackupRequest(app, false);
                        if (this.mPendingBackups.put(app, req) == null) {
                            writeToJournalLocked(packageName);
                            int numKeys = this.mPendingBackups.size();
                            Log.d(TAG, "Now awaiting backup for " + numKeys + " participants:");
                            for (BackupRequest b : this.mPendingBackups.values()) {
                                Log.d(TAG, "    + " + b + " agent=" + b.appInfo.backupAgentName);
                            }
                        }
                    }
                }
            }
            return;
        }
        Log.w(TAG, "dataChanged but no participant pkg='" + packageName + "'");
    }

    private void writeToJournalLocked(String str) {
        if (this.mJournalStream != null) {
            try {
                this.mJournalStream.writeUTF(str);
            } catch (IOException e) {
                Log.e(TAG, "Error writing to backup journal");
                this.mJournalStream = null;
                this.mJournal = null;
            }
        }
    }

    public void clearBackupData(String packageName) {
        HashSet<ApplicationInfo> apps;
        Log.v(TAG, "clearBackupData() of " + packageName);
        try {
            PackageInfo info = this.mPackageManager.getPackageInfo(packageName, 64);
            if (this.mContext.checkPermission("android.permission.BACKUP", Binder.getCallingPid(), Binder.getCallingUid()) == -1) {
                apps = this.mBackupParticipants.get(Binder.getCallingUid());
            } else {
                Log.v(TAG, "Privileged caller, allowing clear of other apps");
                apps = new HashSet<>();
                int N = this.mBackupParticipants.size();
                for (int i = 0; i < N; i++) {
                    HashSet<ApplicationInfo> s = this.mBackupParticipants.valueAt(i);
                    if (s != null) {
                        apps.addAll(s);
                    }
                }
            }
            Iterator i$ = apps.iterator();
            while (i$.hasNext()) {
                ApplicationInfo app = i$.next();
                if (app.packageName.equals(packageName)) {
                    Log.v(TAG, "Found the app - running clear process");
                    synchronized (this.mQueueLock) {
                        this.mWakelock.acquire();
                        Message msg = this.mBackupHandler.obtainMessage(4, new ClearParams(getTransport(this.mCurrentTransport), info));
                        this.mBackupHandler.sendMessage(msg);
                    }
                    return;
                }
            }
        } catch (PackageManager.NameNotFoundException e) {
            Log.d(TAG, "No such package '" + packageName + "' - not clearing backup data");
        }
    }

    public void backupNow() throws RemoteException {
        this.mContext.enforceCallingPermission("android.permission.BACKUP", "backupNow");
        Log.v(TAG, "Scheduling immediate backup pass");
        synchronized (this.mQueueLock) {
            try {
                Log.v(TAG, "sending immediate backup broadcast");
                this.mRunBackupIntent.send();
            } catch (PendingIntent.CanceledException e) {
                Log.e(TAG, "run-backup intent cancelled!");
            }
        }
    }

    public void setBackupEnabled(boolean enable) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.BACKUP", "setBackupEnabled");
        boolean wasEnabled = this.mEnabled;
        synchronized (this) {
            Settings.Secure.putInt(this.mContext.getContentResolver(), "backup_enabled", enable ? 1 : 0);
            this.mEnabled = enable;
        }
        synchronized (this.mQueueLock) {
            if (enable && !wasEnabled) {
                if (this.mProvisioned) {
                    startBackupAlarmsLocked(BACKUP_INTERVAL);
                }
            }
            if (!enable) {
                this.mAlarmManager.cancel(this.mRunBackupIntent);
            }
        }
    }

    public void setBackupProvisioned(boolean available) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.BACKUP", "setBackupProvisioned");
        boolean wasProvisioned = this.mProvisioned;
        synchronized (this) {
            Settings.Secure.putInt(this.mContext.getContentResolver(), "backup_provisioned", available ? 1 : 0);
            this.mProvisioned = available;
        }
        synchronized (this.mQueueLock) {
            if (available && !wasProvisioned) {
                if (this.mEnabled) {
                    startBackupAlarmsLocked(FIRST_BACKUP_INTERVAL);
                }
            }
            if (!available) {
                Log.w(TAG, "Backup service no longer provisioned");
                this.mAlarmManager.cancel(this.mRunBackupIntent);
            }
        }
    }

    private void startBackupAlarmsLocked(long delayBeforeFirstBackup) {
        long when = System.currentTimeMillis() + delayBeforeFirstBackup;
        this.mAlarmManager.setInexactRepeating(0, when, BACKUP_INTERVAL, this.mRunBackupIntent);
    }

    public boolean isBackupEnabled() {
        this.mContext.enforceCallingPermission("android.permission.BACKUP", "isBackupEnabled");
        return this.mEnabled;
    }

    public String getCurrentTransport() {
        this.mContext.enforceCallingPermission("android.permission.BACKUP", "getCurrentTransport");
        Log.v(TAG, "... getCurrentTransport() returning " + this.mCurrentTransport);
        return this.mCurrentTransport;
    }

    public String[] listAllTransports() {
        this.mContext.enforceCallingOrSelfPermission("android.permission.BACKUP", "listAllTransports");
        ArrayList<String> known = new ArrayList<>();
        for (Map.Entry<String, IBackupTransport> entry : this.mTransports.entrySet()) {
            if (entry.getValue() != null) {
                known.add(entry.getKey());
            }
        }
        if (known.size() <= 0) {
            return null;
        }
        String[] list = new String[known.size()];
        known.toArray(list);
        return list;
    }

    public String selectBackupTransport(String transport) {
        String prevTransport;
        this.mContext.enforceCallingPermission("android.permission.BACKUP", "selectBackupTransport");
        synchronized (this.mTransports) {
            prevTransport = null;
            if (this.mTransports.get(transport) != null) {
                prevTransport = this.mCurrentTransport;
                this.mCurrentTransport = transport;
                Settings.Secure.putString(this.mContext.getContentResolver(), "backup_transport", transport);
                Log.v(TAG, "selectBackupTransport() set " + this.mCurrentTransport + " returning " + prevTransport);
            } else {
                Log.w(TAG, "Attempt to select unavailable transport " + transport);
            }
        }
        return prevTransport;
    }

    public void agentConnected(String packageName, IBinder agentBinder) {
        synchronized (this.mAgentConnectLock) {
            if (Binder.getCallingUid() == 1000) {
                Log.d(TAG, "agentConnected pkg=" + packageName + " agent=" + agentBinder);
                IBackupAgent agent = IBackupAgent.Stub.asInterface(agentBinder);
                this.mConnectedAgent = agent;
                this.mConnecting = false;
            } else {
                Log.w(TAG, "Non-system process uid=" + Binder.getCallingUid() + " claiming agent connected");
            }
            this.mAgentConnectLock.notifyAll();
        }
    }

    public void agentDisconnected(String packageName) {
        synchronized (this.mAgentConnectLock) {
            if (Binder.getCallingUid() == 1000) {
                this.mConnectedAgent = null;
                this.mConnecting = false;
            } else {
                Log.w(TAG, "Non-system process uid=" + Binder.getCallingUid() + " claiming agent disconnected");
            }
            this.mAgentConnectLock.notifyAll();
        }
    }

    public IRestoreSession beginRestoreSession(String transport) {
        this.mContext.enforceCallingPermission("android.permission.BACKUP", "beginRestoreSession");
        synchronized (this) {
            if (this.mActiveRestoreSession != null) {
                Log.d(TAG, "Restore session requested but one already active");
                return null;
            }
            this.mActiveRestoreSession = new RestoreSession(transport);
            return this.mActiveRestoreSession;
        }
    }

    class RestoreSession extends IRestoreSession.Stub {
        private static final String TAG = "RestoreSession";
        RestoreSet[] mRestoreSets = null;
        private IBackupTransport mRestoreTransport;

        RestoreSession(String transport) {
            this.mRestoreTransport = null;
            this.mRestoreTransport = BackupManagerService.this.getTransport(transport);
        }

        public RestoreSet[] getAvailableRestoreSets() throws RemoteException {
            RestoreSet[] restoreSetArr;
            BackupManagerService.this.mContext.enforceCallingPermission("android.permission.BACKUP", "getAvailableRestoreSets");
            try {
                synchronized (this) {
                    if (this.mRestoreSets == null) {
                        this.mRestoreSets = this.mRestoreTransport.getAvailableRestoreSets();
                    }
                    restoreSetArr = this.mRestoreSets;
                }
                return restoreSetArr;
            } catch (RuntimeException e) {
                Log.d(TAG, "getAvailableRestoreSets exception");
                e.printStackTrace();
                throw e;
            }
        }

        public int performRestore(long token, IRestoreObserver observer) throws RemoteException {
            BackupManagerService.this.mContext.enforceCallingPermission("android.permission.BACKUP", "performRestore");
            Log.d(TAG, "performRestore token=" + token + " observer=" + observer);
            if (this.mRestoreSets != null) {
                for (int i = 0; i < this.mRestoreSets.length; i++) {
                    if (token == this.mRestoreSets[i].token) {
                        BackupManagerService.this.mWakelock.acquire();
                        Message msg = BackupManagerService.this.mBackupHandler.obtainMessage(3);
                        msg.obj = BackupManagerService.this.new RestoreParams(this.mRestoreTransport, observer, token);
                        BackupManagerService.this.mBackupHandler.sendMessage(msg);
                        return 0;
                    }
                }
            } else {
                Log.v(TAG, "No current restore set, not doing restore");
            }
            return -1;
        }

        public void endRestoreSession() throws RemoteException {
            BackupManagerService.this.mContext.enforceCallingPermission("android.permission.BACKUP", "endRestoreSession");
            Log.d(TAG, "endRestoreSession");
            this.mRestoreTransport.finishRestore();
            this.mRestoreTransport = null;
            synchronized (BackupManagerService.this) {
                if (BackupManagerService.this.mActiveRestoreSession == this) {
                    BackupManagerService.this.mActiveRestoreSession = null;
                } else {
                    Log.e(TAG, "ending non-current restore session");
                }
            }
        }
    }

    public void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        synchronized (this.mQueueLock) {
            long oldId = Binder.clearCallingIdentity();
            pw.println("Backup Manager is " + (this.mEnabled ? "enabled" : "disabled") + " / " + (!this.mProvisioned ? "not " : "") + "provisioned");
            pw.println("Available transports:");
            String[] arr$ = listAllTransports();
            for (String t : arr$) {
                String pad = t.equals(this.mCurrentTransport) ? "  * " : "    ";
                pw.println(pad + t);
            }
            int N = this.mBackupParticipants.size();
            pw.println("Participants: " + N);
            for (int i = 0; i < N; i++) {
                int uid = this.mBackupParticipants.keyAt(i);
                pw.print("  uid: ");
                pw.println(uid);
                HashSet<ApplicationInfo> participants = this.mBackupParticipants.valueAt(i);
                Iterator i$ = participants.iterator();
                while (i$.hasNext()) {
                    ApplicationInfo app = i$.next();
                    pw.println("    " + app.toString());
                }
            }
            pw.println("Pending: " + this.mPendingBackups.size());
            for (BackupRequest req : this.mPendingBackups.values()) {
                pw.println("    " + req);
            }
            Binder.restoreCallingIdentity(oldId);
        }
    }
}
