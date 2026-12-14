package com.android.server;

import android.R;
import android.app.ActivityManagerNative;
import android.app.IActivityManager;
import android.app.IApplicationThread;
import android.content.ComponentName;
import android.content.Context;
import android.content.IIntentReceiver;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.IntentSender;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.ComponentInfo;
import android.content.pm.IPackageDataObserver;
import android.content.pm.IPackageDeleteObserver;
import android.content.pm.IPackageInstallObserver;
import android.content.pm.IPackageManager;
import android.content.pm.IPackageStatsObserver;
import android.content.pm.InstrumentationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageParser;
import android.content.pm.PackageStats;
import android.content.pm.PermissionGroupInfo;
import android.content.pm.PermissionInfo;
import android.content.pm.ProviderInfo;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.FileObserver;
import android.os.FileUtils;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Parcel;
import android.os.ParcelFileDescriptor;
import android.os.Process;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.SystemClock;
import android.os.SystemProperties;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.EventLog;
import android.util.Log;
import android.util.LogPrinter;
import android.util.SparseArray;
import android.util.Xml;
import android.view.Display;
import android.view.WindowManager;
import com.android.internal.app.ResolverActivity;
import com.android.internal.util.FastXmlSerializer;
import com.android.internal.util.XmlUtils;
import dalvik.system.DexFile;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FilenameFilter;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;
import org.xmlpull.v1.XmlSerializer;

/* loaded from: classes.dex */
class PackageManagerService extends IPackageManager.Stub {
    private static final int ADD_EVENTS = 136;
    private static final boolean DEBUG_PREFERRED = false;
    private static final boolean DEBUG_SETTINGS = false;
    static final int DEX_OPT_FAILED = -1;
    static final int DEX_OPT_PERFORMED = 1;
    static final int DEX_OPT_SKIPPED = 0;
    private static final int FIRST_APPLICATION_UID = 10000;
    private static final boolean GET_CERTIFICATES = true;
    static final int LOG_BOOT_PROGRESS_PMS_DATA_SCAN_START = 3080;
    static final int LOG_BOOT_PROGRESS_PMS_READY = 3100;
    static final int LOG_BOOT_PROGRESS_PMS_SCAN_END = 3090;
    static final int LOG_BOOT_PROGRESS_PMS_START = 3060;
    static final int LOG_BOOT_PROGRESS_PMS_SYSTEM_SCAN_START = 3070;
    private static final int MAX_APPLICATION_UIDS = 1000;
    private static final boolean MULTIPLE_APPLICATION_UIDS = true;
    private static final int OBSERVER_EVENTS = 712;
    private static final int RADIO_UID = 1001;
    private static final int REMOVE_EVENTS = 584;
    static final int SCAN_FORCE_DEX = 4;
    static final int SCAN_FORWARD_LOCKED = 16;
    static final int SCAN_MONITOR = 1;
    static final int SCAN_NEW_INSTALL = 32;
    static final int SCAN_NO_DEX = 2;
    static final int SCAN_UPDATE_SIGNATURE = 8;
    private static final boolean SHOW_INFO = false;
    private static final String TAG = "PackageManager";
    final ActivityIntentResolver mActivities;
    ApplicationInfo mAndroidApplication;
    final File mAppDataDir;
    final HashMap<String, PackageParser.Package> mAppDirs;
    final File mAppInstallDir;
    final FileObserver mAppInstallObserver;
    final Context mContext;
    final int mDefParseFlags;
    final FileObserver mDrmAppInstallObserver;
    final File mDrmAppPrivateInstallDir;
    final boolean mFactoryTest;
    final File mFrameworkDir;
    final FileObserver mFrameworkInstallObserver;
    int[] mGlobalGids;
    final Handler mHandler;
    boolean mHasSystemUidErrors;
    final Object mInstallLock;
    final Installer mInstaller;
    final HashMap<ComponentName, PackageParser.Instrumentation> mInstrumentation;
    int mLastScanError;
    final DisplayMetrics mMetrics;
    final boolean mNoDexOpt;
    final int[] mOutPermissions;
    final HashMap<String, PackageParser.Package> mPackages;
    final HashMap<String, PackageParser.PermissionGroup> mPermissionGroups;
    PackageParser.Package mPlatformPackage;
    final HashSet<String> mProtectedBroadcasts;
    final HashMap<String, PackageParser.Provider> mProviders;
    final HashMap<ComponentName, PackageParser.Provider> mProvidersByComponent;
    final ActivityIntentResolver mReceivers;
    boolean mReportedUidError;
    final ActivityInfo mResolveActivity;
    ComponentName mResolveComponentName;
    final ResolveInfo mResolveInfo;
    boolean mRestoredSettings;
    boolean mSafeMode;
    File mScanningPath;
    final String mSdkCodename;
    final String[] mSeparateProcesses;
    final ServiceIntentResolver mServices;
    final Settings mSettings;
    final HashMap<String, String> mSharedLibraries;
    final File mSystemAppDir;
    final FileObserver mSystemInstallObserver;
    final SparseArray<HashSet<String>> mSystemPermissions;
    boolean mSystemReady;
    private static final Comparator<ResolveInfo> mResolvePrioritySorter = new Comparator<ResolveInfo>() { // from class: com.android.server.PackageManagerService.3
        @Override // java.util.Comparator
        public int compare(ResolveInfo r1, ResolveInfo r2) {
            int v1 = r1.priority;
            int v2 = r2.priority;
            if (v1 != v2) {
                return v1 > v2 ? -1 : 1;
            }
            int v12 = r1.preferredOrder;
            int v22 = r2.preferredOrder;
            if (v12 != v22) {
                return v12 > v22 ? -1 : 1;
            }
            if (r1.isDefault != r2.isDefault) {
                return r1.isDefault ? -1 : 1;
            }
            int v13 = r1.match;
            int v23 = r2.match;
            if (v13 > v23) {
                return -1;
            }
            return v13 < v23 ? 1 : 0;
        }
    };
    private static final Comparator<ProviderInfo> mProviderInitOrderSorter = new Comparator<ProviderInfo>() { // from class: com.android.server.PackageManagerService.4
        @Override // java.util.Comparator
        public int compare(ProviderInfo p1, ProviderInfo p2) {
            int v1 = p1.initOrder;
            int v2 = p2.initOrder;
            if (v1 > v2) {
                return -1;
            }
            return v1 < v2 ? 1 : 0;
        }
    };
    final HandlerThread mHandlerThread = new HandlerThread(TAG, 10);
    final int mSdkVersion = Build.VERSION.SDK_INT;

    public static final IPackageManager main(Context context, boolean factoryTest) {
        IPackageManager.Stub packageManagerService = new PackageManagerService(context, factoryTest);
        ServiceManager.addService("package", packageManagerService);
        return packageManagerService;
    }

    static String[] splitString(String str, char sep) {
        int count = 1;
        int i = 0;
        while (true) {
            int i2 = str.indexOf(sep, i);
            if (i2 < 0) {
                break;
            }
            count++;
            i = i2 + 1;
        }
        String[] res = new String[count];
        int i3 = 0;
        int count2 = 0;
        int lastI = 0;
        while (true) {
            int i4 = str.indexOf(sep, i3);
            if (i4 >= 0) {
                res[count2] = str.substring(lastI, i4);
                count2++;
                i3 = i4 + 1;
                lastI = i3;
            } else {
                res[count2] = str.substring(lastI, str.length());
                return res;
            }
        }
    }

    public PackageManagerService(Context context, boolean factoryTest) {
        this.mSdkCodename = "REL".equals(Build.VERSION.CODENAME) ? null : Build.VERSION.CODENAME;
        this.mInstallLock = new Object();
        this.mAppDirs = new HashMap<>();
        this.mOutPermissions = new int[3];
        this.mPackages = new HashMap<>();
        this.mSystemPermissions = new SparseArray<>();
        this.mSharedLibraries = new HashMap<>();
        this.mActivities = new ActivityIntentResolver();
        this.mReceivers = new ActivityIntentResolver();
        this.mServices = new ServiceIntentResolver();
        this.mProvidersByComponent = new HashMap<>();
        this.mProviders = new HashMap<>();
        this.mInstrumentation = new HashMap<>();
        this.mPermissionGroups = new HashMap<>();
        this.mProtectedBroadcasts = new HashSet<>();
        this.mResolveActivity = new ActivityInfo();
        this.mResolveInfo = new ResolveInfo();
        EventLog.writeEvent(LOG_BOOT_PROGRESS_PMS_START, SystemClock.uptimeMillis());
        if (this.mSdkVersion <= 0) {
            Log.w(TAG, "**** ro.build.version.sdk not set!");
        }
        this.mContext = context;
        this.mFactoryTest = factoryTest;
        this.mNoDexOpt = "eng".equals(SystemProperties.get("ro.build.type"));
        this.mMetrics = new DisplayMetrics();
        this.mSettings = new Settings();
        this.mSettings.addSharedUserLP("android.uid.system", MAX_APPLICATION_UIDS, 1);
        this.mSettings.addSharedUserLP("android.uid.phone", RADIO_UID, 1);
        String separateProcesses = SystemProperties.get("debug.separate_processes");
        if (separateProcesses != null && separateProcesses.length() > 0) {
            if ("*".equals(separateProcesses)) {
                this.mDefParseFlags = 8;
                this.mSeparateProcesses = null;
                Log.w(TAG, "Running with debug.separate_processes: * (ALL)");
            } else {
                this.mDefParseFlags = 0;
                this.mSeparateProcesses = separateProcesses.split(",");
                Log.w(TAG, "Running with debug.separate_processes: " + separateProcesses);
            }
        } else {
            this.mDefParseFlags = 0;
            this.mSeparateProcesses = null;
        }
        Installer installer = new Installer();
        if (installer.ping() && Process.supportsProcesses()) {
            this.mInstaller = installer;
        } else {
            this.mInstaller = null;
        }
        WindowManager wm = (WindowManager) context.getSystemService("window");
        Display d = wm.getDefaultDisplay();
        d.getMetrics(this.mMetrics);
        synchronized (this.mInstallLock) {
            synchronized (this.mPackages) {
                this.mHandlerThread.start();
                this.mHandler = new Handler(this.mHandlerThread.getLooper());
                File dataDir = Environment.getDataDirectory();
                this.mAppDataDir = new File(dataDir, "data");
                this.mDrmAppPrivateInstallDir = new File(dataDir, "app-private");
                if (this.mInstaller == null) {
                    File miscDir = new File(dataDir, "misc");
                    miscDir.mkdirs();
                    this.mAppDataDir.mkdirs();
                    this.mDrmAppPrivateInstallDir.mkdirs();
                }
                readPermissions();
                this.mRestoredSettings = this.mSettings.readLP();
                long startTime = SystemClock.uptimeMillis();
                EventLog.writeEvent(LOG_BOOT_PROGRESS_PMS_SYSTEM_SCAN_START, startTime);
                int scanMode = 1;
                if (this.mNoDexOpt) {
                    Log.w(TAG, "Running ENG build: no pre-dexopt!");
                    scanMode = 1 | 2;
                }
                HashSet<String> libFiles = new HashSet<>();
                this.mFrameworkDir = new File(Environment.getRootDirectory(), "framework");
                if (this.mInstaller != null) {
                    String bootClassPath = System.getProperty("java.boot.class.path");
                    if (bootClassPath != null) {
                        String[] paths = splitString(bootClassPath, ':');
                        for (int i = 0; i < paths.length; i++) {
                            try {
                                if (DexFile.isDexOptNeeded(paths[i])) {
                                    libFiles.add(paths[i]);
                                    this.mInstaller.dexopt(paths[i], MAX_APPLICATION_UIDS, true);
                                }
                            } catch (FileNotFoundException e) {
                                Log.w(TAG, "Boot class path not found: " + paths[i]);
                            } catch (IOException e2) {
                                Log.w(TAG, "Exception reading boot class path: " + paths[i], e2);
                            }
                        }
                    } else {
                        Log.w(TAG, "No BOOTCLASSPATH found!");
                    }
                    if (this.mSharedLibraries.size() > 0) {
                        for (String lib : this.mSharedLibraries.values()) {
                            try {
                                if (DexFile.isDexOptNeeded(lib)) {
                                    libFiles.add(lib);
                                    this.mInstaller.dexopt(lib, MAX_APPLICATION_UIDS, true);
                                }
                            } catch (FileNotFoundException e3) {
                                Log.w(TAG, "Library not found: " + lib);
                            } catch (IOException e4) {
                                Log.w(TAG, "Exception reading library: " + lib, e4);
                            }
                        }
                    }
                    libFiles.add(this.mFrameworkDir.getPath() + "/framework-res.apk");
                    String[] frameworkFiles = this.mFrameworkDir.list();
                    if (frameworkFiles != null && this.mInstaller != null) {
                        for (String str : frameworkFiles) {
                            File libPath = new File(this.mFrameworkDir, str);
                            String path = libPath.getPath();
                            if (!libFiles.contains(path) && (path.endsWith(".apk") || path.endsWith(".jar"))) {
                                try {
                                    try {
                                        if (DexFile.isDexOptNeeded(path)) {
                                            this.mInstaller.dexopt(path, MAX_APPLICATION_UIDS, true);
                                        }
                                    } catch (IOException e5) {
                                        Log.w(TAG, "Exception reading jar: " + path, e5);
                                    }
                                } catch (FileNotFoundException e6) {
                                    Log.w(TAG, "Jar not found: " + path);
                                }
                            }
                        }
                    }
                }
                this.mFrameworkInstallObserver = new AppDirObserver(this.mFrameworkDir.getPath(), OBSERVER_EVENTS, true);
                this.mFrameworkInstallObserver.startWatching();
                scanDirLI(this.mFrameworkDir, 1, scanMode | 2);
                this.mSystemAppDir = new File(Environment.getRootDirectory(), "app");
                this.mSystemInstallObserver = new AppDirObserver(this.mSystemAppDir.getPath(), OBSERVER_EVENTS, true);
                this.mSystemInstallObserver.startWatching();
                scanDirLI(this.mSystemAppDir, 1, scanMode);
                this.mAppInstallDir = new File(dataDir, "app");
                if (this.mInstaller == null) {
                    this.mAppInstallDir.mkdirs();
                }
                ArrayList<String> deletePkgsList = this.mSettings.getListOfIncompleteInstallPackages();
                for (int i2 = 0; i2 < deletePkgsList.size(); i2++) {
                    cleanupInstallFailedPackage(deletePkgsList.get(i2));
                }
                deleteTempPackageFiles();
                EventLog.writeEvent(LOG_BOOT_PROGRESS_PMS_DATA_SCAN_START, SystemClock.uptimeMillis());
                this.mAppInstallObserver = new AppDirObserver(this.mAppInstallDir.getPath(), OBSERVER_EVENTS, false);
                this.mAppInstallObserver.startWatching();
                scanDirLI(this.mAppInstallDir, 0, scanMode);
                this.mDrmAppInstallObserver = new AppDirObserver(this.mDrmAppPrivateInstallDir.getPath(), OBSERVER_EVENTS, false);
                this.mDrmAppInstallObserver.startWatching();
                scanDirLI(this.mDrmAppPrivateInstallDir, 0, scanMode | 16);
                EventLog.writeEvent(LOG_BOOT_PROGRESS_PMS_SCAN_END, SystemClock.uptimeMillis());
                Log.i(TAG, "Time to scan packages: " + ((SystemClock.uptimeMillis() - startTime) / 1000.0f) + " seconds");
                updatePermissionsLP();
                this.mSettings.writeLP();
                EventLog.writeEvent(LOG_BOOT_PROGRESS_PMS_READY, SystemClock.uptimeMillis());
                Runtime.getRuntime().gc();
            }
        }
    }

    public boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
        try {
            return super.onTransact(code, data, reply, flags);
        } catch (RuntimeException e) {
            if (!(e instanceof SecurityException) && !(e instanceof IllegalArgumentException)) {
                Log.e(TAG, "Package Manager Crash", e);
            }
            throw e;
        }
    }

    void cleanupInstallFailedPackage(String packageName) {
        if (this.mInstaller != null) {
            int retCode = this.mInstaller.remove(packageName);
            if (retCode < 0) {
                Log.w(TAG, "Couldn't remove app data directory for package: " + packageName + ", retcode=" + retCode);
            }
        } else {
            PackageParser.Package pkg = this.mPackages.get(packageName);
            File dataDir = new File(pkg.applicationInfo.dataDir);
            dataDir.delete();
        }
        this.mSettings.removePackageLP(packageName);
    }

    void readPermissions() {
        File libraryDir = new File(Environment.getRootDirectory(), "etc/permissions");
        if (libraryDir.exists() && libraryDir.isDirectory()) {
            if (libraryDir.canRead()) {
                File[] arr$ = libraryDir.listFiles();
                for (File f : arr$) {
                    if (!f.getPath().endsWith("etc/permissions/platform.xml")) {
                        if (!f.getPath().endsWith(".xml")) {
                            Log.i(TAG, "Non-xml file " + f + " in " + libraryDir + " directory, ignoring");
                        } else if (f.canRead()) {
                            readPermissionsFromXml(f);
                        } else {
                            Log.w(TAG, "Permissions library file " + f + " cannot be read");
                        }
                    }
                }
                File permFile = new File(Environment.getRootDirectory(), "etc/permissions/platform.xml");
                readPermissionsFromXml(permFile);
                return;
            }
            Log.w(TAG, "Directory " + libraryDir + " cannot be read");
            return;
        }
        Log.w(TAG, "No directory " + libraryDir + ", skipping");
    }

    private void readPermissionsFromXml(File permFile) {
        try {
            FileReader permReader = new FileReader(permFile);
            try {
                XmlPullParser parser = Xml.newPullParser();
                parser.setInput(permReader);
                XmlUtils.beginDocument(parser, "permissions");
                while (true) {
                    XmlUtils.nextElement(parser);
                    if (parser.getEventType() == 1) {
                        break;
                    }
                    String name = parser.getName();
                    if ("group".equals(name)) {
                        String gidStr = parser.getAttributeValue(null, "gid");
                        if (gidStr != null) {
                            int gid = Integer.parseInt(gidStr);
                            this.mGlobalGids = appendInt(this.mGlobalGids, gid);
                        } else {
                            Log.w(TAG, "<group> without gid at " + parser.getPositionDescription());
                        }
                        XmlUtils.skipCurrentTag(parser);
                    } else if ("permission".equals(name)) {
                        String perm = parser.getAttributeValue(null, "name");
                        if (perm == null) {
                            Log.w(TAG, "<permission> without name at " + parser.getPositionDescription());
                            XmlUtils.skipCurrentTag(parser);
                        } else {
                            readPermission(parser, perm.intern());
                        }
                    } else if ("assign-permission".equals(name)) {
                        String perm2 = parser.getAttributeValue(null, "name");
                        if (perm2 == null) {
                            Log.w(TAG, "<assign-permission> without name at " + parser.getPositionDescription());
                            XmlUtils.skipCurrentTag(parser);
                        } else {
                            String uidStr = parser.getAttributeValue(null, "uid");
                            if (uidStr == null) {
                                Log.w(TAG, "<assign-permission> without uid at " + parser.getPositionDescription());
                                XmlUtils.skipCurrentTag(parser);
                            } else {
                                int uid = Process.getUidForName(uidStr);
                                if (uid < 0) {
                                    Log.w(TAG, "<assign-permission> with unknown uid \"" + uidStr + "\" at " + parser.getPositionDescription());
                                    XmlUtils.skipCurrentTag(parser);
                                } else {
                                    String perm3 = perm2.intern();
                                    HashSet<String> perms = this.mSystemPermissions.get(uid);
                                    if (perms == null) {
                                        perms = new HashSet<>();
                                        this.mSystemPermissions.put(uid, perms);
                                    }
                                    perms.add(perm3);
                                    XmlUtils.skipCurrentTag(parser);
                                }
                            }
                        }
                    } else if ("library".equals(name)) {
                        String lname = parser.getAttributeValue(null, "name");
                        String lfile = parser.getAttributeValue(null, "file");
                        if (lname == null) {
                            Log.w(TAG, "<library> without name at " + parser.getPositionDescription());
                        } else if (lfile == null) {
                            Log.w(TAG, "<library> without file at " + parser.getPositionDescription());
                        } else {
                            Log.i(TAG, "Got library " + lname + " in " + lfile);
                            this.mSharedLibraries.put(lname, lfile);
                        }
                        XmlUtils.skipCurrentTag(parser);
                    } else {
                        XmlUtils.skipCurrentTag(parser);
                    }
                }
            } catch (IOException e) {
                Log.w(TAG, "Got execption parsing permissions.", e);
            } catch (XmlPullParserException e2) {
                Log.w(TAG, "Got execption parsing permissions.", e2);
            }
        } catch (FileNotFoundException e3) {
            Log.w(TAG, "Couldn't find or open permissions file " + permFile);
        }
    }

    void readPermission(XmlPullParser parser, String name) throws IOException, XmlPullParserException {
        String name2 = name.intern();
        BasePermission bp = this.mSettings.mPermissions.get(name2);
        if (bp == null) {
            bp = new BasePermission(name2, null, 1);
            this.mSettings.mPermissions.put(name2, bp);
        }
        int outerDepth = parser.getDepth();
        while (true) {
            int type = parser.next();
            if (type == 1) {
                return;
            }
            if (type != 3 || parser.getDepth() > outerDepth) {
                if (type != 3 && type != 4) {
                    String tagName = parser.getName();
                    if ("group".equals(tagName)) {
                        String gidStr = parser.getAttributeValue(null, "gid");
                        if (gidStr != null) {
                            int gid = Process.getGidForName(gidStr);
                            bp.gids = appendInt(bp.gids, gid);
                        } else {
                            Log.w(TAG, "<group> without gid at " + parser.getPositionDescription());
                        }
                    }
                    XmlUtils.skipCurrentTag(parser);
                }
            } else {
                return;
            }
        }
    }

    static int[] appendInt(int[] cur, int val) {
        if (cur == null) {
            return new int[]{val};
        }
        int N = cur.length;
        for (int i : cur) {
            if (i == val) {
                return cur;
            }
        }
        int[] ret = new int[N + 1];
        System.arraycopy(cur, 0, ret, 0, N);
        ret[N] = val;
        return ret;
    }

    static int[] appendInts(int[] cur, int[] add) {
        if (add == null) {
            return cur;
        }
        if (cur == null) {
            return add;
        }
        for (int i : add) {
            cur = appendInt(cur, i);
        }
        return cur;
    }

    PackageInfo generatePackageInfo(PackageParser.Package p, int flags) {
        PackageSetting ps = (PackageSetting) p.mExtras;
        if (ps == null) {
            return null;
        }
        GrantedPermissions gp = ps.sharedUser != null ? ps.sharedUser : ps;
        return PackageParser.generatePackageInfo(p, gp.gids, flags);
    }

    public PackageInfo getPackageInfo(String packageName, int flags) {
        synchronized (this.mPackages) {
            PackageParser.Package p = this.mPackages.get(packageName);
            if (p != null) {
                return generatePackageInfo(p, flags);
            }
            if ((flags & 8192) != 0) {
                return generatePackageInfoFromSettingsLP(packageName, flags);
            }
            return null;
        }
    }

    public int getPackageUid(String packageName) {
        synchronized (this.mPackages) {
            PackageParser.Package p = this.mPackages.get(packageName);
            if (p != null) {
                return p.applicationInfo.uid;
            }
            PackageSetting ps = (PackageSetting) this.mSettings.mPackages.get(packageName);
            if (ps == null || ps.pkg == null || ps.pkg.applicationInfo == null) {
                return -1;
            }
            PackageParser.Package p2 = ps.pkg;
            return p2 != null ? p2.applicationInfo.uid : -1;
        }
    }

    public int[] getPackageGids(String packageName) {
        synchronized (this.mPackages) {
            PackageParser.Package p = this.mPackages.get(packageName);
            if (p != null) {
                PackageSetting ps = (PackageSetting) p.mExtras;
                SharedUserSetting suid = ps.sharedUser;
                return suid != null ? suid.gids : ps.gids;
            }
            return new int[0];
        }
    }

    public PermissionInfo getPermissionInfo(String name, int flags) {
        synchronized (this.mPackages) {
            BasePermission p = this.mSettings.mPermissions.get(name);
            if (p == null || p.perm == null) {
                return null;
            }
            return PackageParser.generatePermissionInfo(p.perm, flags);
        }
    }

    public List<PermissionInfo> queryPermissionsByGroup(String group, int flags) {
        synchronized (this.mPackages) {
            ArrayList<PermissionInfo> out = new ArrayList<>(10);
            for (BasePermission p : this.mSettings.mPermissions.values()) {
                if (group == null) {
                    if (p.perm.info.group == null) {
                        out.add(PackageParser.generatePermissionInfo(p.perm, flags));
                    }
                } else if (group.equals(p.perm.info.group)) {
                    out.add(PackageParser.generatePermissionInfo(p.perm, flags));
                }
            }
            if (out.size() > 0) {
                return out;
            }
            return this.mPermissionGroups.containsKey(group) ? out : null;
        }
    }

    public PermissionGroupInfo getPermissionGroupInfo(String name, int flags) {
        PermissionGroupInfo generatePermissionGroupInfo;
        synchronized (this.mPackages) {
            generatePermissionGroupInfo = PackageParser.generatePermissionGroupInfo(this.mPermissionGroups.get(name), flags);
        }
        return generatePermissionGroupInfo;
    }

    public List<PermissionGroupInfo> getAllPermissionGroups(int flags) {
        ArrayList<PermissionGroupInfo> out;
        synchronized (this.mPackages) {
            int N = this.mPermissionGroups.size();
            out = new ArrayList<>(N);
            for (PackageParser.PermissionGroup pg : this.mPermissionGroups.values()) {
                out.add(PackageParser.generatePermissionGroupInfo(pg, flags));
            }
        }
        return out;
    }

    private ApplicationInfo generateApplicationInfoFromSettingsLP(String packageName, int flags) {
        PackageSetting ps = (PackageSetting) this.mSettings.mPackages.get(packageName);
        if (ps == null) {
            return null;
        }
        if (ps.pkg == null) {
            PackageInfo pInfo = generatePackageInfoFromSettingsLP(packageName, flags);
            if (pInfo != null) {
                return pInfo.applicationInfo;
            }
            return null;
        }
        return PackageParser.generateApplicationInfo(ps.pkg, flags);
    }

    private PackageInfo generatePackageInfoFromSettingsLP(String packageName, int flags) {
        PackageSetting ps = (PackageSetting) this.mSettings.mPackages.get(packageName);
        if (ps == null) {
            return null;
        }
        if (ps.pkg == null) {
            ps.pkg = new PackageParser.Package(packageName);
            ps.pkg.applicationInfo.packageName = packageName;
        }
        return generatePackageInfo(ps.pkg, flags);
    }

    public ApplicationInfo getApplicationInfo(String packageName, int flags) {
        synchronized (this.mPackages) {
            PackageParser.Package p = this.mPackages.get(packageName);
            if (p != null) {
                return PackageParser.generateApplicationInfo(p, flags);
            }
            if ("android".equals(packageName) || "system".equals(packageName)) {
                return this.mAndroidApplication;
            }
            if ((flags & 8192) != 0) {
                return generateApplicationInfoFromSettingsLP(packageName, flags);
            }
            return null;
        }
    }

    public void freeStorageAndNotify(final long freeStorageSize, final IPackageDataObserver observer) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.CLEAR_APP_CACHE", null);
        this.mHandler.post(new Runnable() { // from class: com.android.server.PackageManagerService.1
            @Override // java.lang.Runnable
            public void run() {
                PackageManagerService.this.mHandler.removeCallbacks(this);
                int retCode = -1;
                if (PackageManagerService.this.mInstaller != null && (retCode = PackageManagerService.this.mInstaller.freeCache(freeStorageSize)) < 0) {
                    Log.w(PackageManagerService.TAG, "Couldn't clear application caches");
                }
                if (observer != null) {
                    try {
                        observer.onRemoveCompleted((String) null, retCode >= 0);
                    } catch (RemoteException e) {
                        Log.w(PackageManagerService.TAG, "RemoveException when invoking call back");
                    }
                }
            }
        });
    }

    public void freeStorage(final long freeStorageSize, final IntentSender pi) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.CLEAR_APP_CACHE", null);
        this.mHandler.post(new Runnable() { // from class: com.android.server.PackageManagerService.2
            @Override // java.lang.Runnable
            public void run() {
                PackageManagerService.this.mHandler.removeCallbacks(this);
                int retCode = -1;
                if (PackageManagerService.this.mInstaller != null && (retCode = PackageManagerService.this.mInstaller.freeCache(freeStorageSize)) < 0) {
                    Log.w(PackageManagerService.TAG, "Couldn't clear application caches");
                }
                if (pi != null) {
                    int code = retCode >= 0 ? 1 : 0;
                    try {
                        pi.sendIntent(null, code, null, null, null);
                    } catch (IntentSender.SendIntentException e) {
                        Log.i(PackageManagerService.TAG, "Failed to send pending intent");
                    }
                }
            }
        });
    }

    public ActivityInfo getActivityInfo(ComponentName component, int flags) {
        synchronized (this.mPackages) {
            PackageParser.Activity a = (PackageParser.Activity) this.mActivities.mActivities.get(component);
            if (a != null && this.mSettings.isEnabledLP(a.info, flags)) {
                return PackageParser.generateActivityInfo(a, flags);
            }
            if (this.mResolveComponentName.equals(component)) {
                return this.mResolveActivity;
            }
            return null;
        }
    }

    public ActivityInfo getReceiverInfo(ComponentName component, int flags) {
        synchronized (this.mPackages) {
            PackageParser.Activity a = (PackageParser.Activity) this.mReceivers.mActivities.get(component);
            if (a != null && this.mSettings.isEnabledLP(a.info, flags)) {
                return PackageParser.generateActivityInfo(a, flags);
            }
            return null;
        }
    }

    public ServiceInfo getServiceInfo(ComponentName component, int flags) {
        synchronized (this.mPackages) {
            PackageParser.Service s = (PackageParser.Service) this.mServices.mServices.get(component);
            if (s != null && this.mSettings.isEnabledLP(s.info, flags)) {
                return PackageParser.generateServiceInfo(s, flags);
            }
            return null;
        }
    }

    public String[] getSystemSharedLibraryNames() {
        Set<String> libSet;
        synchronized (this.mPackages) {
            libSet = this.mSharedLibraries.keySet();
        }
        int size = libSet.size();
        if (size > 0) {
            String[] libs = new String[size];
            libSet.toArray(libs);
            return libs;
        }
        return null;
    }

    public int checkPermission(String permName, String pkgName) {
        synchronized (this.mPackages) {
            PackageParser.Package p = this.mPackages.get(pkgName);
            if (p != null && p.mExtras != null) {
                PackageSetting ps = (PackageSetting) p.mExtras;
                if (ps.sharedUser != null) {
                    if (ps.sharedUser.grantedPermissions.contains(permName)) {
                        return 0;
                    }
                } else if (ps.grantedPermissions.contains(permName)) {
                    return 0;
                }
            }
            return -1;
        }
    }

    public int checkUidPermission(String permName, int uid) {
        synchronized (this.mPackages) {
            Object obj = this.mSettings.getUserIdLP(uid);
            if (obj != null) {
                if (obj instanceof SharedUserSetting) {
                    SharedUserSetting sus = (SharedUserSetting) obj;
                    if (sus.grantedPermissions.contains(permName)) {
                        return 0;
                    }
                } else if (obj instanceof PackageSetting) {
                    PackageSetting ps = (PackageSetting) obj;
                    if (ps.grantedPermissions.contains(permName)) {
                        return 0;
                    }
                }
            } else {
                HashSet<String> perms = this.mSystemPermissions.get(uid);
                if (perms != null && perms.contains(permName)) {
                    return 0;
                }
            }
            return -1;
        }
    }

    private BasePermission findPermissionTreeLP(String permName) {
        for (BasePermission bp : this.mSettings.mPermissionTrees.values()) {
            if (permName.startsWith(bp.name) && permName.length() > bp.name.length() && permName.charAt(bp.name.length()) == '.') {
                return bp;
            }
        }
        return null;
    }

    private BasePermission checkPermissionTreeLP(String permName) {
        BasePermission bp;
        if (permName != null && (bp = findPermissionTreeLP(permName)) != null) {
            if (bp.uid == Binder.getCallingUid()) {
                return bp;
            }
            throw new SecurityException("Calling uid " + Binder.getCallingUid() + " is not allowed to add to permission tree " + bp.name + " owned by uid " + bp.uid);
        }
        throw new SecurityException("No permission tree found for " + permName);
    }

    public boolean addPermission(PermissionInfo info) {
        boolean added;
        synchronized (this.mPackages) {
            if (info.labelRes == 0 && info.nonLocalizedLabel == null) {
                throw new SecurityException("Label must be specified in permission");
            }
            BasePermission tree = checkPermissionTreeLP(info.name);
            BasePermission bp = this.mSettings.mPermissions.get(info.name);
            added = bp == null;
            if (added) {
                bp = new BasePermission(info.name, tree.sourcePackage, 2);
            } else if (bp.type != 2) {
                throw new SecurityException("Not allowed to modify non-dynamic permission " + info.name);
            }
            bp.perm = new PackageParser.Permission(tree.perm.owner, new PermissionInfo(info));
            bp.perm.info.packageName = tree.perm.info.packageName;
            bp.uid = tree.uid;
            if (added) {
                this.mSettings.mPermissions.put(info.name, bp);
            }
            this.mSettings.writeLP();
        }
        return added;
    }

    public void removePermission(String name) {
        synchronized (this.mPackages) {
            checkPermissionTreeLP(name);
            BasePermission bp = this.mSettings.mPermissions.get(name);
            if (bp != null) {
                if (bp.type != 2) {
                    throw new SecurityException("Not allowed to modify non-dynamic permission " + name);
                }
                this.mSettings.mPermissions.remove(name);
                this.mSettings.writeLP();
            }
        }
    }

    public boolean isProtectedBroadcast(String actionName) {
        boolean contains;
        synchronized (this.mPackages) {
            contains = this.mProtectedBroadcasts.contains(actionName);
        }
        return contains;
    }

    public int checkSignatures(String pkg1, String pkg2) {
        synchronized (this.mPackages) {
            PackageParser.Package p1 = this.mPackages.get(pkg1);
            PackageParser.Package p2 = this.mPackages.get(pkg2);
            if (p1 == null || p1.mExtras == null || p2 == null || p2.mExtras == null) {
                return -4;
            }
            return checkSignaturesLP(p1, p2);
        }
    }

    int checkSignaturesLP(PackageParser.Package p1, PackageParser.Package p2) {
        if (p1.mSignatures == null) {
            return p2.mSignatures == null ? 1 : -1;
        }
        if (p2.mSignatures == null) {
            return -2;
        }
        int N1 = p1.mSignatures.length;
        int N2 = p2.mSignatures.length;
        for (int i = 0; i < N1; i++) {
            boolean match = false;
            int j = 0;
            while (true) {
                if (j >= N2) {
                    break;
                }
                if (!p1.mSignatures[i].equals(p2.mSignatures[j])) {
                    j++;
                } else {
                    match = true;
                    break;
                }
            }
            if (!match) {
                return -3;
            }
        }
        return 0;
    }

    public String[] getPackagesForUid(int uid) {
        synchronized (this.mPackages) {
            Object obj = this.mSettings.getUserIdLP(uid);
            if (obj instanceof SharedUserSetting) {
                SharedUserSetting sus = (SharedUserSetting) obj;
                int N = sus.packages.size();
                String[] res = new String[N];
                Iterator<PackageSetting> it = sus.packages.iterator();
                int i = 0;
                while (it.hasNext()) {
                    res[i] = it.next().name;
                    i++;
                }
                return res;
            }
            if (obj instanceof PackageSetting) {
                PackageSetting ps = (PackageSetting) obj;
                return new String[]{ps.name};
            }
            return null;
        }
    }

    public String getNameForUid(int uid) {
        synchronized (this.mPackages) {
            Object obj = this.mSettings.getUserIdLP(uid);
            if (obj instanceof SharedUserSetting) {
                SharedUserSetting sus = (SharedUserSetting) obj;
                return sus.name + ":" + sus.userId;
            }
            if (obj instanceof PackageSetting) {
                PackageSetting ps = (PackageSetting) obj;
                return ps.name;
            }
            return null;
        }
    }

    public int getUidForSharedUser(String sharedUserName) {
        int i;
        if (sharedUserName == null) {
            return -1;
        }
        synchronized (this.mPackages) {
            SharedUserSetting suid = this.mSettings.getSharedUserLP(sharedUserName, 0, false);
            if (suid == null) {
                i = -1;
            } else {
                i = suid.userId;
            }
        }
        return i;
    }

    public ResolveInfo resolveIntent(Intent intent, String resolvedType, int flags) {
        List<ResolveInfo> query = queryIntentActivities(intent, resolvedType, flags);
        return chooseBestActivity(intent, resolvedType, flags, query);
    }

    private ResolveInfo chooseBestActivity(Intent intent, String resolvedType, int flags, List<ResolveInfo> query) {
        if (query != null) {
            int N = query.size();
            if (N == 1) {
                return query.get(0);
            }
            if (N > 1) {
                ResolveInfo r0 = query.get(0);
                ResolveInfo r1 = query.get(1);
                if (r0.priority != r1.priority || r0.preferredOrder != r1.preferredOrder || r0.isDefault != r1.isDefault) {
                    return query.get(0);
                }
                ResolveInfo ri = findPreferredActivity(intent, resolvedType, flags, query, r0.priority);
                return ri != null ? ri : this.mResolveInfo;
            }
        }
        return null;
    }

    ResolveInfo findPreferredActivity(Intent intent, String resolvedType, int flags, List<ResolveInfo> query, int priority) {
        ActivityInfo ai;
        synchronized (this.mPackages) {
            List<PreferredActivity> prefs = this.mSettings.mPreferredActivities.queryIntent(intent, resolvedType, (65536 & flags) != 0);
            if (prefs != null && prefs.size() > 0) {
                int match = 0;
                int N = query.size();
                for (int j = 0; j < N; j++) {
                    ResolveInfo ri = query.get(j);
                    if (ri.match > match) {
                        match = ri.match;
                    }
                }
                int match2 = match & 268369920;
                int M = prefs.size();
                for (int i = 0; i < M; i++) {
                    PreferredActivity pa = prefs.get(i);
                    if (pa.mMatch == match2 && (ai = getActivityInfo(pa.mActivity, flags)) != null) {
                        for (int j2 = 0; j2 < N; j2++) {
                            ResolveInfo ri2 = query.get(j2);
                            if (ri2.activityInfo.applicationInfo.packageName.equals(ai.applicationInfo.packageName) && ri2.activityInfo.name.equals(ai.name)) {
                                if (pa.sameSet(query, priority)) {
                                    return ri2;
                                }
                                Log.i(TAG, "Result set changed, dropping preferred activity for " + intent + " type " + resolvedType);
                                this.mSettings.mPreferredActivities.removeFilter(pa);
                                return null;
                            }
                        }
                    }
                }
            }
            return null;
        }
    }

    public List<ResolveInfo> queryIntentActivities(Intent intent, String resolvedType, int flags) {
        List list;
        ComponentName comp = intent.getComponent();
        if (comp != null) {
            List<ResolveInfo> list2 = new ArrayList<>(1);
            ActivityInfo ai = getActivityInfo(comp, flags);
            if (ai != null) {
                ResolveInfo ri = new ResolveInfo();
                ri.activityInfo = ai;
                list2.add(ri);
            }
            return list2;
        }
        synchronized (this.mPackages) {
            String pkgName = intent.getPackage();
            if (pkgName == null) {
                list = this.mActivities.queryIntent(intent, resolvedType, flags);
            } else {
                PackageParser.Package pkg = this.mPackages.get(pkgName);
                if (pkg != null) {
                    list = this.mActivities.queryIntentForPackage(intent, resolvedType, flags, pkg.activities);
                } else {
                    list = null;
                }
            }
        }
        return list;
    }

    /* JADX WARN: Removed duplicated region for block: B:24:0x007e  */
    /* JADX WARN: Removed duplicated region for block: B:41:0x00e8  */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public java.util.List<android.content.pm.ResolveInfo> queryIntentActivityOptions(android.content.ComponentName r23, android.content.Intent[] r24, java.lang.String[] r25, android.content.Intent r26, java.lang.String r27, int r28) {
        /*
            Method dump skipped, instructions count: 460
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: com.android.server.PackageManagerService.queryIntentActivityOptions(android.content.ComponentName, android.content.Intent[], java.lang.String[], android.content.Intent, java.lang.String, int):java.util.List");
    }

    public List<ResolveInfo> queryIntentReceivers(Intent intent, String resolvedType, int flags) {
        List list;
        ComponentName comp = intent.getComponent();
        if (comp != null) {
            List<ResolveInfo> list2 = new ArrayList<>(1);
            ActivityInfo ai = getReceiverInfo(comp, flags);
            if (ai != null) {
                ResolveInfo ri = new ResolveInfo();
                ri.activityInfo = ai;
                list2.add(ri);
            }
            return list2;
        }
        synchronized (this.mPackages) {
            String pkgName = intent.getPackage();
            if (pkgName == null) {
                list = this.mReceivers.queryIntent(intent, resolvedType, flags);
            } else {
                PackageParser.Package pkg = this.mPackages.get(pkgName);
                if (pkg != null) {
                    list = this.mReceivers.queryIntentForPackage(intent, resolvedType, flags, pkg.receivers);
                } else {
                    list = null;
                }
            }
        }
        return list;
    }

    public ResolveInfo resolveService(Intent intent, String resolvedType, int flags) {
        List<ResolveInfo> query = queryIntentServices(intent, resolvedType, flags);
        if (query == null || query.size() < 1) {
            return null;
        }
        return query.get(0);
    }

    public List<ResolveInfo> queryIntentServices(Intent intent, String resolvedType, int flags) {
        List list;
        ComponentName comp = intent.getComponent();
        if (comp != null) {
            List<ResolveInfo> list2 = new ArrayList<>(1);
            ServiceInfo si = getServiceInfo(comp, flags);
            if (si != null) {
                ResolveInfo ri = new ResolveInfo();
                ri.serviceInfo = si;
                list2.add(ri);
            }
            return list2;
        }
        synchronized (this.mPackages) {
            String pkgName = intent.getPackage();
            if (pkgName == null) {
                list = this.mServices.queryIntent(intent, resolvedType, flags);
            } else {
                PackageParser.Package pkg = this.mPackages.get(pkgName);
                if (pkg != null) {
                    list = this.mServices.queryIntentForPackage(intent, resolvedType, flags, pkg.services);
                } else {
                    list = null;
                }
            }
        }
        return list;
    }

    public List<PackageInfo> getInstalledPackages(int flags) {
        PackageInfo pi;
        ArrayList<PackageInfo> finalList = new ArrayList<>();
        synchronized (this.mPackages) {
            if ((flags & 8192) == 0) {
                for (PackageParser.Package p : this.mPackages.values()) {
                    if (p.applicationInfo != null && (pi = generatePackageInfo(p, flags)) != null) {
                        finalList.add(pi);
                    }
                }
            } else {
                for (PackageSetting ps : this.mSettings.mPackages.values()) {
                    PackageInfo psPkg = generatePackageInfoFromSettingsLP(ps.name, flags);
                    if (psPkg != null) {
                        finalList.add(psPkg);
                    }
                }
            }
        }
        return finalList;
    }

    public List<ApplicationInfo> getInstalledApplications(int flags) {
        ApplicationInfo ai;
        ArrayList<ApplicationInfo> finalList = new ArrayList<>();
        synchronized (this.mPackages) {
            if ((flags & 8192) == 0) {
                for (PackageParser.Package p : this.mPackages.values()) {
                    if (p.applicationInfo != null && (ai = PackageParser.generateApplicationInfo(p, flags)) != null) {
                        finalList.add(ai);
                    }
                }
            } else {
                for (PackageSetting ps : this.mSettings.mPackages.values()) {
                    ApplicationInfo ai2 = generateApplicationInfoFromSettingsLP(ps.name, flags);
                    if (ai2 != null) {
                        finalList.add(ai2);
                    }
                }
            }
        }
        return finalList;
    }

    public List<ApplicationInfo> getPersistentApplications(int flags) {
        ArrayList<ApplicationInfo> finalList = new ArrayList<>();
        synchronized (this.mPackages) {
            for (PackageParser.Package p : this.mPackages.values()) {
                if (p.applicationInfo != null && (p.applicationInfo.flags & 8) != 0 && (!this.mSafeMode || (p.applicationInfo.flags & 1) != 0)) {
                    finalList.add(p.applicationInfo);
                }
            }
        }
        return finalList;
    }

    public ProviderInfo resolveContentProvider(String name, int flags) {
        ProviderInfo generateProviderInfo;
        synchronized (this.mPackages) {
            PackageParser.Provider provider = this.mProviders.get(name);
            generateProviderInfo = (provider == null || !this.mSettings.isEnabledLP(provider.info, flags) || (this.mSafeMode && (provider.info.applicationInfo.flags & 1) == 0)) ? null : PackageParser.generateProviderInfo(provider, flags);
        }
        return generateProviderInfo;
    }

    public void querySyncProviders(List outNames, List outInfo) {
        synchronized (this.mPackages) {
            for (Map.Entry<String, PackageParser.Provider> entry : this.mProviders.entrySet()) {
                PackageParser.Provider p = entry.getValue();
                if (p.syncable && (!this.mSafeMode || (p.info.applicationInfo.flags & 1) != 0)) {
                    outNames.add(entry.getKey());
                    outInfo.add(PackageParser.generateProviderInfo(p, 0));
                }
            }
        }
    }

    public List<ProviderInfo> queryContentProviders(String processName, int uid, int flags) {
        ArrayList<ProviderInfo> finalList;
        ArrayList<ProviderInfo> finalList2 = null;
        synchronized (this.mPackages) {
            try {
                Iterator<PackageParser.Provider> i = this.mProvidersByComponent.values().iterator();
                while (true) {
                    try {
                        finalList = finalList2;
                        if (!i.hasNext()) {
                            break;
                        }
                        PackageParser.Provider p = i.next();
                        if (p.info.authority == null || !((processName == null || (p.info.processName.equals(processName) && p.info.applicationInfo.uid == uid)) && this.mSettings.isEnabledLP(p.info, flags) && (!this.mSafeMode || (p.info.applicationInfo.flags & 1) != 0))) {
                            finalList2 = finalList;
                        } else {
                            finalList2 = finalList == null ? new ArrayList<>(3) : finalList;
                            finalList2.add(PackageParser.generateProviderInfo(p, flags));
                        }
                    } catch (Throwable th) {
                        th = th;
                        throw th;
                    }
                }
                if (finalList != null) {
                    Collections.sort(finalList, mProviderInitOrderSorter);
                }
                return finalList;
            } catch (Throwable th2) {
                th = th2;
            }
        }
    }

    public InstrumentationInfo getInstrumentationInfo(ComponentName name, int flags) {
        InstrumentationInfo generateInstrumentationInfo;
        synchronized (this.mPackages) {
            PackageParser.Instrumentation i = this.mInstrumentation.get(name);
            generateInstrumentationInfo = PackageParser.generateInstrumentationInfo(i, flags);
        }
        return generateInstrumentationInfo;
    }

    public List<InstrumentationInfo> queryInstrumentation(String targetPackage, int flags) {
        ArrayList<InstrumentationInfo> finalList = new ArrayList<>();
        synchronized (this.mPackages) {
            for (PackageParser.Instrumentation p : this.mInstrumentation.values()) {
                if (targetPackage == null || targetPackage.equals(p.info.targetPackage)) {
                    finalList.add(PackageParser.generateInstrumentationInfo(p, flags));
                }
            }
        }
        return finalList;
    }

    private void scanDirLI(File dir, int flags, int scanMode) {
        Log.d(TAG, "Scanning app dir " + dir);
        String[] files = dir.list();
        for (String str : files) {
            File file = new File(dir, str);
            File resFile = file;
            if ((scanMode & 16) != 0) {
                resFile = null;
            }
            scanPackageLI(file, file, resFile, flags | 4, scanMode);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void reportSettingsProblem(int priority, String msg) {
        try {
            File dataDir = Environment.getDataDirectory();
            File systemDir = new File(dataDir, "system");
            File fname = new File(systemDir, "uiderrors.txt");
            FileOutputStream out = new FileOutputStream(fname, true);
            PrintWriter pw = new PrintWriter(out);
            pw.println(msg);
            pw.close();
            FileUtils.setPermissions(fname.toString(), 508, -1, -1);
        } catch (IOException e) {
        }
        Log.println(priority, TAG, msg);
    }

    private boolean collectCertificatesLI(PackageParser pp, PackageSetting ps, PackageParser.Package pkg, File srcFile, int parseFlags) {
        if (ps == null || !ps.codePath.equals(srcFile) || ps.getTimeStamp() != srcFile.lastModified()) {
            Log.i(TAG, srcFile.toString() + " changed; collecting certs");
            if (!pp.collectCertificates(pkg, parseFlags)) {
                this.mLastScanError = pp.getParseError();
                return false;
            }
        }
        return true;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public PackageParser.Package scanPackageLI(File scanFile, File destCodeFile, File destResourceFile, int parseFlags, int scanMode) {
        PackageSetting ps;
        PackageSetting updatedPkg;
        this.mLastScanError = 1;
        int parseFlags2 = parseFlags | this.mDefParseFlags;
        PackageParser pp = new PackageParser(scanFile.getPath());
        pp.setSeparateProcesses(this.mSeparateProcesses);
        pp.setSdkVersion(this.mSdkVersion, this.mSdkCodename);
        PackageParser.Package pkg = pp.parsePackage(scanFile, destCodeFile.getAbsolutePath(), this.mMetrics, parseFlags2);
        if (pkg == null) {
            this.mLastScanError = pp.getParseError();
            return null;
        }
        synchronized (this.mPackages) {
            ps = this.mSettings.peekPackageLP(pkg.packageName);
            updatedPkg = this.mSettings.mDisabledSysPackages.get(pkg.packageName);
        }
        if (!collectCertificatesLI(pp, ps, pkg, scanFile, parseFlags2)) {
            Log.i(TAG, "Failed verifying certificates for package:" + pkg.packageName);
            return null;
        }
        if (updatedPkg != null) {
            parseFlags2 |= 1;
        }
        if ((parseFlags2 & 1) != 0 && updatedPkg != null && ps != null && !ps.codePath.getPath().equals(scanFile.getPath())) {
            if (pkg.mVersionCode <= ps.versionCode) {
                Log.w(TAG, "Package:" + pkg.packageName + " has been updated. Ignoring the one from path:" + scanFile);
                this.mLastScanError = -5;
                return null;
            }
            synchronized (this.mPackages) {
                this.mPackages.remove(ps.name);
            }
            deletePackageResourcesLI(ps.name, ps.codePathString, ps.resourcePathString);
            this.mSettings.enableSystemPackageLP(ps.name);
        }
        if (ps != null && !ps.codePath.equals(ps.resourcePath)) {
            scanMode |= 16;
        }
        File resFile = destResourceFile;
        if ((scanMode & 16) != 0) {
            resFile = getFwdLockedResource(ps.name);
        }
        return scanPackageLI(scanFile, destCodeFile, resFile, pkg, parseFlags2, scanMode | 8);
    }

    private static String fixProcessName(String defProcessName, String processName, int uid) {
        return processName == null ? defProcessName : processName;
    }

    private boolean verifySignaturesLP(PackageSetting pkgSetting, PackageParser.Package pkg, int parseFlags, boolean updateSignature) {
        if (pkg.mSignatures != null) {
            if (!pkgSetting.signatures.updateSignatures(pkg.mSignatures, updateSignature)) {
                Log.e(TAG, "Package " + pkg.packageName + " signatures do not match the previously installed version; ignoring!");
                this.mLastScanError = -7;
                return false;
            }
            if (pkgSetting.sharedUser != null && !pkgSetting.sharedUser.signatures.mergeSignatures(pkg.mSignatures, updateSignature)) {
                Log.e(TAG, "Package " + pkg.packageName + " has no signatures that match those in shared user " + pkgSetting.sharedUser.name + "; ignoring!");
                this.mLastScanError = -8;
                return false;
            }
        } else {
            pkg.mSignatures = pkgSetting.signatures.mSignatures;
        }
        return true;
    }

    public boolean performDexOpt(String packageName) {
        boolean z;
        boolean z2;
        if (!this.mNoDexOpt) {
            return false;
        }
        synchronized (this.mPackages) {
            PackageParser.Package p = this.mPackages.get(packageName);
            if (p == null || p.mDidDexOpt) {
                z = false;
            } else {
                synchronized (this.mInstallLock) {
                    z2 = performDexOptLI(p, false) == 1;
                }
                z = z2;
            }
        }
        return z;
    }

    /* JADX WARN: Code restructure failed: missing block: B:23:0x001a, code lost:
    
        if (dalvik.system.DexFile.isDexOptNeeded(r1) != false) goto L10;
     */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    private int performDexOptLI(android.content.pm.PackageParser.Package r11, boolean r12) {
        /*
            r10 = this;
            r8 = 0
            r7 = 1
            java.lang.String r9 = "PackageManager"
            r2 = 0
            android.content.pm.ApplicationInfo r4 = r11.applicationInfo
            int r4 = r4.flags
            r4 = r4 & 4
            if (r4 == 0) goto L6d
            com.android.server.Installer r4 = r10.mInstaller
            if (r4 == 0) goto L6d
            java.lang.String r1 = r11.mScanPath
            r3 = 0
            if (r12 != 0) goto L1c
            boolean r4 = dalvik.system.DexFile.isDexOptNeeded(r1)     // Catch: java.io.FileNotFoundException -> L35 java.io.IOException -> L51
            if (r4 == 0) goto L2f
        L1c:
            com.android.server.Installer r4 = r10.mInstaller     // Catch: java.io.FileNotFoundException -> L35 java.io.IOException -> L51
            android.content.pm.ApplicationInfo r5 = r11.applicationInfo     // Catch: java.io.FileNotFoundException -> L35 java.io.IOException -> L51
            int r5 = r5.uid     // Catch: java.io.FileNotFoundException -> L35 java.io.IOException -> L51
            boolean r6 = r11.mForwardLocked     // Catch: java.io.FileNotFoundException -> L35 java.io.IOException -> L51
            if (r6 != 0) goto L33
            r6 = r7
        L27:
            int r3 = r4.dexopt(r1, r5, r6)     // Catch: java.io.FileNotFoundException -> L35 java.io.IOException -> L51
            r4 = 1
            r11.mDidDexOpt = r4     // Catch: java.io.FileNotFoundException -> L35 java.io.IOException -> L51
            r2 = 1
        L2f:
            if (r3 >= 0) goto L6d
            r4 = -1
        L32:
            return r4
        L33:
            r6 = r8
            goto L27
        L35:
            r4 = move-exception
            r0 = r4
            java.lang.String r4 = "PackageManager"
            java.lang.StringBuilder r4 = new java.lang.StringBuilder
            r4.<init>()
            java.lang.String r5 = "Apk not found for dexopt: "
            java.lang.StringBuilder r4 = r4.append(r5)
            java.lang.StringBuilder r4 = r4.append(r1)
            java.lang.String r4 = r4.toString()
            android.util.Log.w(r9, r4)
            r3 = -1
            goto L2f
        L51:
            r4 = move-exception
            r0 = r4
            java.lang.String r4 = "PackageManager"
            java.lang.StringBuilder r4 = new java.lang.StringBuilder
            r4.<init>()
            java.lang.String r5 = "Exception reading apk: "
            java.lang.StringBuilder r4 = r4.append(r5)
            java.lang.StringBuilder r4 = r4.append(r1)
            java.lang.String r4 = r4.toString()
            android.util.Log.w(r9, r4, r0)
            r3 = -1
            goto L2f
        L6d:
            if (r2 == 0) goto L71
            r4 = r7
            goto L32
        L71:
            r4 = r8
            goto L32
        */
        throw new UnsupportedOperationException("Method not decompiled: com.android.server.PackageManagerService.performDexOptLI(android.content.pm.PackageParser$Package, boolean):int");
    }

    /* JADX WARN: Multi-variable type inference failed */
    private PackageParser.Package scanPackageLI(File scanFile, File destCodeFile, File destResourceFile, PackageParser.Package pkg, int parseFlags, int scanMode) {
        File dataPath;
        PackageParser.Provider p;
        this.mScanningPath = scanFile;
        if (pkg == null) {
            this.mLastScanError = -106;
            return null;
        }
        String pkgName = pkg.applicationInfo.packageName;
        if ((parseFlags & 1) != 0) {
            pkg.applicationInfo.flags |= 1;
        }
        if (pkgName.equals("android")) {
            synchronized (this.mPackages) {
                if (this.mAndroidApplication != null) {
                    Log.w(TAG, "*************************************************");
                    Log.w(TAG, "Core android package being redefined.  Skipping.");
                    Log.w(TAG, " file=" + this.mScanningPath);
                    Log.w(TAG, "*************************************************");
                    this.mLastScanError = -5;
                    return null;
                }
                this.mPlatformPackage = pkg;
                pkg.mVersionCode = this.mSdkVersion;
                this.mAndroidApplication = pkg.applicationInfo;
                this.mResolveActivity.applicationInfo = this.mAndroidApplication;
                this.mResolveActivity.name = ResolverActivity.class.getName();
                this.mResolveActivity.packageName = this.mAndroidApplication.packageName;
                this.mResolveActivity.processName = this.mAndroidApplication.processName;
                this.mResolveActivity.launchMode = 0;
                this.mResolveActivity.flags = SCAN_NEW_INSTALL;
                this.mResolveActivity.theme = R.style.Widget.ListPopupWindow;
                this.mResolveActivity.exported = true;
                this.mResolveActivity.enabled = true;
                this.mResolveInfo.activityInfo = this.mResolveActivity;
                this.mResolveInfo.priority = 0;
                this.mResolveInfo.preferredOrder = 0;
                this.mResolveInfo.match = 0;
                this.mResolveComponentName = new ComponentName(this.mAndroidApplication.packageName, this.mResolveActivity.name);
            }
        }
        if ((parseFlags & 2) != 0) {
            Log.d(TAG, "Scanning package " + pkgName);
        }
        if (this.mPackages.containsKey(pkgName) || this.mSharedLibraries.containsKey(pkgName)) {
            Log.w(TAG, "*************************************************");
            Log.w(TAG, "Application package " + pkgName + " already installed.  Skipping duplicate.");
            Log.w(TAG, "*************************************************");
            this.mLastScanError = -5;
            return null;
        }
        SharedUserSetting suid = null;
        boolean removeExisting = false;
        synchronized (this.mPackages) {
            if (pkg.usesLibraryFiles != null) {
                for (int i = 0; i < pkg.usesLibraryFiles.length; i++) {
                    String file = this.mSharedLibraries.get(pkg.usesLibraryFiles[i]);
                    if (file == null) {
                        Log.e(TAG, "Package " + pkg.packageName + " requires unavailable shared library " + pkg.usesLibraryFiles[i] + "; ignoring!");
                        this.mLastScanError = -9;
                        return null;
                    }
                    pkg.usesLibraryFiles[i] = file;
                }
            }
            if (pkg.mSharedUserId != null) {
                suid = this.mSettings.getSharedUserLP(pkg.mSharedUserId, pkg.applicationInfo.flags, true);
                if (suid == null) {
                    Log.w(TAG, "Creating application package " + pkgName + " for shared user failed");
                    this.mLastScanError = -4;
                    return null;
                }
                if ((parseFlags & 2) != 0) {
                    Log.d(TAG, "Shared UserID " + pkg.mSharedUserId + " (uid=" + suid.userId + "): packages=" + suid.packages);
                }
            }
            PackageSetting pkgSetting = this.mSettings.getPackageLP(pkg, suid, destCodeFile, destResourceFile, pkg.applicationInfo.flags, true, false);
            if (pkgSetting == null) {
                Log.w(TAG, "Creating application package " + pkgName + " failed");
                this.mLastScanError = -4;
                return null;
            }
            if (this.mSettings.mDisabledSysPackages.get(pkg.packageName) != null) {
                pkg.applicationInfo.flags |= 128;
            }
            pkg.applicationInfo.uid = pkgSetting.userId;
            pkg.mExtras = pkgSetting;
            if (!verifySignaturesLP(pkgSetting, pkg, parseFlags, (scanMode & 8) != 0)) {
                if ((parseFlags & 1) == 0) {
                    this.mLastScanError = -7;
                    return null;
                }
                pkgSetting.signatures.mSignatures = pkg.mSignatures;
                if (pkgSetting.sharedUser != null && !pkgSetting.sharedUser.signatures.mergeSignatures(pkg.mSignatures, false)) {
                    this.mLastScanError = -104;
                    return null;
                }
                removeExisting = true;
            }
            if ((scanMode & SCAN_NEW_INSTALL) != 0) {
                int N = pkg.providers.size();
                for (int i2 = 0; i2 < N; i2++) {
                    String[] names = ((PackageParser.Provider) pkg.providers.get(i2)).info.authority.split(";");
                    for (int j = 0; j < names.length; j++) {
                        if (this.mProviders.containsKey(names[j])) {
                            PackageParser.Provider other = this.mProviders.get(names[j]);
                            Log.w(TAG, "Can't install because provider name " + names[j] + " (in package " + pkg.applicationInfo.packageName + ") is already used by " + ((other == null || other.component == null) ? "?" : other.component.getPackageName()));
                            this.mLastScanError = -13;
                            return null;
                        }
                    }
                }
            }
            if (removeExisting) {
                if (this.mInstaller != null) {
                    int ret = this.mInstaller.remove(pkgName);
                    if (ret != 0) {
                        reportSettingsProblem(5, "System package " + pkg.packageName + " could not have data directory erased after signature change.");
                        this.mLastScanError = -10;
                        return null;
                    }
                }
                Log.w(TAG, "System package " + pkg.packageName + " signature changed: existing data removed.");
                this.mLastScanError = 1;
            }
            long scanFileTime = scanFile.lastModified();
            boolean forceDex = (scanMode & 4) != 0;
            boolean scanFileNewer = forceDex || scanFileTime != pkgSetting.getTimeStamp();
            pkg.applicationInfo.processName = fixProcessName(pkg.applicationInfo.packageName, pkg.applicationInfo.processName, pkg.applicationInfo.uid);
            pkg.applicationInfo.publicSourceDir = destResourceFile.toString();
            if (this.mPlatformPackage == pkg) {
                dataPath = new File(Environment.getDataDirectory(), "system");
                pkg.applicationInfo.dataDir = dataPath.getPath();
            } else {
                dataPath = new File(this.mAppDataDir, pkgName);
                if (dataPath.exists()) {
                    this.mOutPermissions[1] = 0;
                    FileUtils.getPermissions(dataPath.getPath(), this.mOutPermissions);
                    if (this.mOutPermissions[1] == pkg.applicationInfo.uid || !Process.supportsProcesses()) {
                        pkg.applicationInfo.dataDir = dataPath.getPath();
                    } else {
                        boolean recovered = false;
                        if ((parseFlags & 1) != 0) {
                            if (this.mInstaller != null) {
                                int ret2 = this.mInstaller.remove(pkgName);
                                if (ret2 >= 0) {
                                    reportSettingsProblem(5, "System package " + pkg.packageName + " has changed from uid: " + this.mOutPermissions[1] + " to " + pkg.applicationInfo.uid + "; old data erased");
                                    recovered = true;
                                    int ret3 = this.mInstaller.install(pkgName, pkg.applicationInfo.uid, pkg.applicationInfo.uid);
                                    if (ret3 == -1) {
                                        reportSettingsProblem(5, "System package " + pkg.packageName + " could not have data directory re-created after delete.");
                                        this.mLastScanError = -4;
                                        return null;
                                    }
                                }
                            }
                            if (!recovered) {
                                this.mHasSystemUidErrors = true;
                            }
                        }
                        if (!recovered) {
                            pkg.applicationInfo.dataDir = "/mismatched_uid/settings_" + pkg.applicationInfo.uid + "/fs_" + this.mOutPermissions[1];
                            String msg = "Package " + pkg.packageName + " has mismatched uid: " + this.mOutPermissions[1] + " on disk, " + pkg.applicationInfo.uid + " in settings";
                            synchronized (this.mPackages) {
                                if (!this.mReportedUidError) {
                                    this.mReportedUidError = true;
                                    msg = msg + "; read messages:\n" + this.mSettings.getReadMessagesLP();
                                }
                                reportSettingsProblem(6, msg);
                            }
                        }
                    }
                    pkg.applicationInfo.dataDir = dataPath.getPath();
                } else {
                    if ((parseFlags & 2) != 0) {
                    }
                    if (this.mInstaller != null) {
                        int ret4 = this.mInstaller.install(pkgName, pkg.applicationInfo.uid, pkg.applicationInfo.uid);
                        if (ret4 < 0) {
                            this.mLastScanError = -4;
                            return null;
                        }
                    } else {
                        dataPath.mkdirs();
                        if (dataPath.exists()) {
                            FileUtils.setPermissions(dataPath.toString(), 505, pkg.applicationInfo.uid, pkg.applicationInfo.uid);
                        }
                    }
                    if (dataPath.exists()) {
                        pkg.applicationInfo.dataDir = dataPath.getPath();
                    } else {
                        Log.w(TAG, "Unable to create data directory: " + dataPath);
                        pkg.applicationInfo.dataDir = null;
                    }
                }
            }
            if (this.mInstaller != null) {
                String path = scanFile.getPath();
                if (scanFileNewer) {
                    Log.i(TAG, path + " changed; unpacking");
                    int err = cachePackageSharedLibsLI(pkg, dataPath, scanFile);
                    if (err != 1) {
                        this.mLastScanError = err;
                        return null;
                    }
                }
                pkg.mForwardLocked = (scanMode & 16) != 0;
                pkg.mScanPath = path;
                if ((scanMode & 2) == 0 && performDexOptLI(pkg, forceDex) == -1) {
                    this.mLastScanError = -11;
                    return null;
                }
            }
            if (this.mFactoryTest && pkg.requestedPermissions.contains("android.permission.FACTORY_TEST")) {
                pkg.applicationInfo.flags |= 16;
            }
            if ((scanMode & 1) != 0) {
                pkg.mPath = destCodeFile.getAbsolutePath();
                this.mAppDirs.put(pkg.mPath, pkg);
            }
            IActivityManager am = ActivityManagerNative.getDefault();
            if (am != null && (parseFlags & 2) != 0) {
                try {
                    am.killApplicationWithUid(pkg.applicationInfo.packageName, pkg.applicationInfo.uid);
                } catch (RemoteException e) {
                }
            }
            synchronized (this.mPackages) {
                this.mSettings.insertPackageSettingLP(pkgSetting, pkg, destCodeFile, destResourceFile);
                this.mPackages.put(pkg.applicationInfo.packageName, pkg);
                int N2 = pkg.providers.size();
                StringBuilder r = null;
                for (int i3 = 0; i3 < N2; i3++) {
                    PackageParser.Provider p2 = (PackageParser.Provider) pkg.providers.get(i3);
                    p2.info.processName = fixProcessName(pkg.applicationInfo.processName, p2.info.processName, pkg.applicationInfo.uid);
                    this.mProvidersByComponent.put(new ComponentName(p2.info.packageName, p2.info.name), p2);
                    p2.syncable = p2.info.isSyncable;
                    String[] names2 = p2.info.authority.split(";");
                    p2.info.authority = null;
                    int j2 = 0;
                    PackageParser.Provider p3 = p2;
                    while (j2 < names2.length) {
                        if (j2 == 1 && p3.syncable) {
                            p = new PackageParser.Provider(p3);
                            p.syncable = false;
                        } else {
                            p = p3;
                        }
                        if (!this.mProviders.containsKey(names2[j2])) {
                            this.mProviders.put(names2[j2], p);
                            if (p.info.authority == null) {
                                p.info.authority = names2[j2];
                            } else {
                                p.info.authority += ";" + names2[j2];
                            }
                            if ((parseFlags & 2) != 0) {
                                Log.d(TAG, "Registered content provider: " + names2[j2] + ", className = " + p.info.name + ", isSyncable = " + p.info.isSyncable);
                            }
                        } else {
                            PackageParser.Provider other2 = this.mProviders.get(names2[j2]);
                            Log.w(TAG, "Skipping provider name " + names2[j2] + " (in package " + pkg.applicationInfo.packageName + "): name already used by " + ((other2 == null || other2.component == null) ? "?" : other2.component.getPackageName()));
                        }
                        j2++;
                        p3 = p;
                    }
                    if ((parseFlags & 2) != 0) {
                        if (r == null) {
                            r = new StringBuilder(256);
                        } else {
                            r.append(' ');
                        }
                        r.append(p3.info.name);
                    }
                }
                if (r != null) {
                    Log.d(TAG, "  Providers: " + ((Object) r));
                }
                int N3 = pkg.services.size();
                StringBuilder r2 = null;
                for (int i4 = 0; i4 < N3; i4++) {
                    PackageParser.Service s = (PackageParser.Service) pkg.services.get(i4);
                    s.info.processName = fixProcessName(pkg.applicationInfo.processName, s.info.processName, pkg.applicationInfo.uid);
                    this.mServices.addService(s);
                    if ((parseFlags & 2) != 0) {
                        if (r2 == null) {
                            r2 = new StringBuilder(256);
                        } else {
                            r2.append(' ');
                        }
                        r2.append(s.info.name);
                    }
                }
                if (r2 != null) {
                    Log.d(TAG, "  Services: " + ((Object) r2));
                }
                int N4 = pkg.receivers.size();
                StringBuilder r3 = null;
                for (int i5 = 0; i5 < N4; i5++) {
                    PackageParser.Activity a = (PackageParser.Activity) pkg.receivers.get(i5);
                    a.info.processName = fixProcessName(pkg.applicationInfo.processName, a.info.processName, pkg.applicationInfo.uid);
                    this.mReceivers.addActivity(a, "receiver");
                    if ((parseFlags & 2) != 0) {
                        if (r3 == null) {
                            r3 = new StringBuilder(256);
                        } else {
                            r3.append(' ');
                        }
                        r3.append(a.info.name);
                    }
                }
                if (r3 != null) {
                    Log.d(TAG, "  Receivers: " + ((Object) r3));
                }
                int N5 = pkg.activities.size();
                StringBuilder r4 = null;
                for (int i6 = 0; i6 < N5; i6++) {
                    PackageParser.Activity a2 = (PackageParser.Activity) pkg.activities.get(i6);
                    a2.info.processName = fixProcessName(pkg.applicationInfo.processName, a2.info.processName, pkg.applicationInfo.uid);
                    this.mActivities.addActivity(a2, "activity");
                    if ((parseFlags & 2) != 0) {
                        if (r4 == null) {
                            r4 = new StringBuilder(256);
                        } else {
                            r4.append(' ');
                        }
                        r4.append(a2.info.name);
                    }
                }
                if (r4 != null) {
                    Log.d(TAG, "  Activities: " + ((Object) r4));
                }
                int N6 = pkg.permissionGroups.size();
                StringBuilder r5 = null;
                for (int i7 = 0; i7 < N6; i7++) {
                    PackageParser.PermissionGroup pg = (PackageParser.PermissionGroup) pkg.permissionGroups.get(i7);
                    PackageParser.PermissionGroup cur = this.mPermissionGroups.get(pg.info.name);
                    if (cur == null) {
                        this.mPermissionGroups.put(pg.info.name, pg);
                        if ((parseFlags & 2) != 0) {
                            if (r5 == null) {
                                r5 = new StringBuilder(256);
                            } else {
                                r5.append(' ');
                            }
                            r5.append(pg.info.name);
                        }
                    } else {
                        Log.w(TAG, "Permission group " + pg.info.name + " from package " + pg.info.packageName + " ignored: original from " + cur.info.packageName);
                        if ((parseFlags & 2) != 0) {
                            if (r5 == null) {
                                r5 = new StringBuilder(256);
                            } else {
                                r5.append(' ');
                            }
                            r5.append("DUP:");
                            r5.append(pg.info.name);
                        }
                    }
                }
                if (r5 != null) {
                    Log.d(TAG, "  Permission Groups: " + ((Object) r5));
                }
                int N7 = pkg.permissions.size();
                StringBuilder r6 = null;
                for (int i8 = 0; i8 < N7; i8++) {
                    PackageParser.Permission p4 = (PackageParser.Permission) pkg.permissions.get(i8);
                    HashMap<String, BasePermission> permissionMap = p4.tree ? this.mSettings.mPermissionTrees : this.mSettings.mPermissions;
                    p4.group = this.mPermissionGroups.get(p4.info.group);
                    if (p4.info.group == null || p4.group != null) {
                        BasePermission bp = permissionMap.get(p4.info.name);
                        if (bp == null) {
                            bp = new BasePermission(p4.info.name, p4.info.packageName, 0);
                            permissionMap.put(p4.info.name, bp);
                        }
                        if (bp.perm == null) {
                            if (bp.sourcePackage == null || bp.sourcePackage.equals(p4.info.packageName)) {
                                BasePermission tree = findPermissionTreeLP(p4.info.name);
                                if (tree == null || tree.sourcePackage.equals(p4.info.packageName)) {
                                    bp.perm = p4;
                                    bp.uid = pkg.applicationInfo.uid;
                                    if ((parseFlags & 2) != 0) {
                                        if (r6 == null) {
                                            r6 = new StringBuilder(256);
                                        } else {
                                            r6.append(' ');
                                        }
                                        r6.append(p4.info.name);
                                    }
                                } else {
                                    Log.w(TAG, "Permission " + p4.info.name + " from package " + p4.info.packageName + " ignored: base tree " + tree.name + " is from package " + tree.sourcePackage);
                                }
                            } else {
                                Log.w(TAG, "Permission " + p4.info.name + " from package " + p4.info.packageName + " ignored: original from " + bp.sourcePackage);
                            }
                        } else if ((parseFlags & 2) != 0) {
                            if (r6 == null) {
                                r6 = new StringBuilder(256);
                            } else {
                                r6.append(' ');
                            }
                            r6.append("DUP:");
                            r6.append(p4.info.name);
                        }
                    } else {
                        Log.w(TAG, "Permission " + p4.info.name + " from package " + p4.info.packageName + " ignored: no group " + p4.group);
                    }
                }
                if (r6 != null) {
                    Log.d(TAG, "  Permissions: " + ((Object) r6));
                }
                int N8 = pkg.instrumentation.size();
                StringBuilder r7 = null;
                for (int i9 = 0; i9 < N8; i9++) {
                    PackageParser.Instrumentation a3 = (PackageParser.Instrumentation) pkg.instrumentation.get(i9);
                    a3.info.packageName = pkg.applicationInfo.packageName;
                    a3.info.sourceDir = pkg.applicationInfo.sourceDir;
                    a3.info.publicSourceDir = pkg.applicationInfo.publicSourceDir;
                    a3.info.dataDir = pkg.applicationInfo.dataDir;
                    this.mInstrumentation.put(a3.component, a3);
                    if ((parseFlags & 2) != 0) {
                        if (r7 == null) {
                            r7 = new StringBuilder(256);
                        } else {
                            r7.append(' ');
                        }
                        r7.append(a3.info.name);
                    }
                }
                if (r7 != null) {
                    Log.d(TAG, "  Instrumentation: " + ((Object) r7));
                }
                if (pkg.protectedBroadcasts != null) {
                    int N9 = pkg.protectedBroadcasts.size();
                    for (int i10 = 0; i10 < N9; i10++) {
                        this.mProtectedBroadcasts.add(pkg.protectedBroadcasts.get(i10));
                    }
                }
                pkgSetting.setTimeStamp(scanFileTime);
            }
            return pkg;
        }
    }

    private int cachePackageSharedLibsLI(PackageParser.Package pkg, File dataPath, File scanFile) {
        File sharedLibraryDir = new File(dataPath.getPath() + "/lib");
        String sharedLibraryABI = Build.CPU_ABI;
        String apkLibraryDirectory = "lib/" + sharedLibraryABI + "/";
        String apkSharedLibraryPrefix = apkLibraryDirectory + "lib";
        boolean hasNativeCode = false;
        boolean installedNativeCode = false;
        try {
            ZipFile zipFile = new ZipFile(scanFile);
            Enumeration<? extends ZipEntry> entries = zipFile.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory()) {
                    if (!hasNativeCode && entry.getName().startsWith("lib")) {
                        hasNativeCode = true;
                    }
                } else {
                    String entryName = entry.getName();
                    if (entryName.startsWith("lib/")) {
                        hasNativeCode = true;
                    }
                    if (entryName.startsWith(apkSharedLibraryPrefix) && entryName.endsWith(".so")) {
                        String libFileName = entryName.substring(apkLibraryDirectory.length());
                        if (!libFileName.contains("/") && FileUtils.isFilenameSafe(new File(libFileName))) {
                            installedNativeCode = true;
                            String sharedLibraryFilePath = sharedLibraryDir.getPath() + File.separator + libFileName;
                            File sharedLibraryFile = new File(sharedLibraryFilePath);
                            if (!sharedLibraryFile.exists() || sharedLibraryFile.length() != entry.getSize() || sharedLibraryFile.lastModified() != entry.getTime()) {
                                Log.d(TAG, "Caching shared lib " + entry.getName());
                                if (this.mInstaller == null) {
                                    sharedLibraryDir.mkdir();
                                }
                                cacheSharedLibLI(pkg, zipFile, entry, sharedLibraryDir, sharedLibraryFile);
                            }
                        }
                    }
                }
            }
            if (hasNativeCode && !installedNativeCode) {
                Log.w(TAG, "Install failed: .apk has native code but none for arch " + Build.CPU_ABI);
                return -16;
            }
            return 1;
        } catch (IOException e) {
            Log.w(TAG, "Failed to cache package shared libs", e);
            return -4;
        }
    }

    private void cacheSharedLibLI(PackageParser.Package pkg, ZipFile zipFile, ZipEntry entry, File sharedLibraryDir, File sharedLibraryFile) throws IOException {
        InputStream inputStream = zipFile.getInputStream(entry);
        try {
            File tempFile = File.createTempFile("tmp", "tmp", sharedLibraryDir);
            String tempFilePath = tempFile.getPath();
            if (!FileUtils.copyToFile(inputStream, tempFile) || !tempFile.setLastModified(entry.getTime()) || FileUtils.setPermissions(tempFilePath, 420, -1, -1) != 0 || !tempFile.renameTo(sharedLibraryFile)) {
                tempFile.delete();
                throw new IOException("Couldn't create cached shared lib " + sharedLibraryFile + " in " + sharedLibraryDir);
            }
        } finally {
            inputStream.close();
        }
    }

    void removePackageLI(PackageParser.Package pkg, boolean chatty) {
        if (chatty) {
            Log.d(TAG, "Removing package " + pkg.applicationInfo.packageName);
        }
        synchronized (this.mPackages) {
            if (pkg.mPreferredOrder > 0) {
                this.mSettings.mPreferredPackages.remove(pkg);
                pkg.mPreferredOrder = 0;
                updatePreferredIndicesLP();
            }
            clearPackagePreferredActivitiesLP(pkg.packageName);
            this.mPackages.remove(pkg.applicationInfo.packageName);
            if (pkg.mPath != null) {
                this.mAppDirs.remove(pkg.mPath);
            }
            PackageSetting ps = (PackageSetting) pkg.mExtras;
            if (ps == null || ps.sharedUser != null) {
            }
            int N = pkg.providers.size();
            StringBuilder r = null;
            for (int i = 0; i < N; i++) {
                PackageParser.Provider p = (PackageParser.Provider) pkg.providers.get(i);
                this.mProvidersByComponent.remove(new ComponentName(p.info.packageName, p.info.name));
                if (p.info.authority != null) {
                    String[] names = p.info.authority.split(";");
                    for (int j = 0; j < names.length; j++) {
                        if (this.mProviders.get(names[j]) == p) {
                            this.mProviders.remove(names[j]);
                            if (chatty) {
                                Log.d(TAG, "Unregistered content provider: " + names[j] + ", className = " + p.info.name + ", isSyncable = " + p.info.isSyncable);
                            }
                        }
                    }
                    if (chatty) {
                        if (r == null) {
                            r = new StringBuilder(256);
                        } else {
                            r.append(' ');
                        }
                        r.append(p.info.name);
                    }
                }
            }
            if (r != null) {
                Log.d(TAG, "  Providers: " + ((Object) r));
            }
            int N2 = pkg.services.size();
            StringBuilder r2 = null;
            for (int i2 = 0; i2 < N2; i2++) {
                PackageParser.Service s = (PackageParser.Service) pkg.services.get(i2);
                this.mServices.removeService(s);
                if (chatty) {
                    if (r2 == null) {
                        r2 = new StringBuilder(256);
                    } else {
                        r2.append(' ');
                    }
                    r2.append(s.info.name);
                }
            }
            if (r2 != null) {
                Log.d(TAG, "  Services: " + ((Object) r2));
            }
            int N3 = pkg.receivers.size();
            StringBuilder r3 = null;
            for (int i3 = 0; i3 < N3; i3++) {
                PackageParser.Activity a = (PackageParser.Activity) pkg.receivers.get(i3);
                this.mReceivers.removeActivity(a, "receiver");
                if (chatty) {
                    if (r3 == null) {
                        r3 = new StringBuilder(256);
                    } else {
                        r3.append(' ');
                    }
                    r3.append(a.info.name);
                }
            }
            if (r3 != null) {
                Log.d(TAG, "  Receivers: " + ((Object) r3));
            }
            int N4 = pkg.activities.size();
            StringBuilder r4 = null;
            for (int i4 = 0; i4 < N4; i4++) {
                PackageParser.Activity a2 = (PackageParser.Activity) pkg.activities.get(i4);
                this.mActivities.removeActivity(a2, "activity");
                if (chatty) {
                    if (r4 == null) {
                        r4 = new StringBuilder(256);
                    } else {
                        r4.append(' ');
                    }
                    r4.append(a2.info.name);
                }
            }
            if (r4 != null) {
                Log.d(TAG, "  Activities: " + ((Object) r4));
            }
            int N5 = pkg.permissions.size();
            StringBuilder r5 = null;
            for (int i5 = 0; i5 < N5; i5++) {
                PackageParser.Permission p2 = (PackageParser.Permission) pkg.permissions.get(i5);
                boolean tree = false;
                BasePermission bp = this.mSettings.mPermissions.get(p2.info.name);
                if (bp == null) {
                    tree = true;
                    bp = this.mSettings.mPermissionTrees.get(p2.info.name);
                }
                if (bp != null && bp.perm == p2) {
                    if (bp.type != 1) {
                        if (tree) {
                            this.mSettings.mPermissionTrees.remove(p2.info.name);
                        } else {
                            this.mSettings.mPermissions.remove(p2.info.name);
                        }
                    } else {
                        bp.perm = null;
                    }
                    if (chatty) {
                        if (r5 == null) {
                            r5 = new StringBuilder(256);
                        } else {
                            r5.append(' ');
                        }
                        r5.append(p2.info.name);
                    }
                }
            }
            if (r5 != null) {
                Log.d(TAG, "  Permissions: " + ((Object) r5));
            }
            int N6 = pkg.instrumentation.size();
            StringBuilder r6 = null;
            for (int i6 = 0; i6 < N6; i6++) {
                PackageParser.Instrumentation a3 = (PackageParser.Instrumentation) pkg.instrumentation.get(i6);
                this.mInstrumentation.remove(a3.component);
                if (chatty) {
                    if (r6 == null) {
                        r6 = new StringBuilder(256);
                    } else {
                        r6.append(' ');
                    }
                    r6.append(a3.info.name);
                }
            }
            if (r6 != null) {
                Log.d(TAG, "  Instrumentation: " + ((Object) r6));
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final boolean isPackageFilename(String name) {
        return name != null && name.endsWith(".apk");
    }

    private void updatePermissionsLP() {
        BasePermission tree;
        Iterator<BasePermission> it = this.mSettings.mPermissionTrees.values().iterator();
        while (it.hasNext()) {
            BasePermission bp = it.next();
            if (bp.perm == null) {
                Log.w(TAG, "Removing dangling permission tree: " + bp.name + " from package " + bp.sourcePackage);
                it.remove();
            }
        }
        Iterator<BasePermission> it2 = this.mSettings.mPermissions.values().iterator();
        while (it2.hasNext()) {
            BasePermission bp2 = it2.next();
            if (bp2.type == 2 && bp2.perm == null && bp2.pendingInfo != null && (tree = findPermissionTreeLP(bp2.name)) != null) {
                bp2.perm = new PackageParser.Permission(tree.perm.owner, new PermissionInfo(bp2.pendingInfo));
                bp2.perm.info.packageName = tree.perm.info.packageName;
                bp2.perm.info.name = bp2.name;
                bp2.uid = tree.uid;
            }
            if (bp2.perm == null) {
                Log.w(TAG, "Removing dangling permission: " + bp2.name + " from package " + bp2.sourcePackage);
                it2.remove();
            }
        }
        for (PackageParser.Package pkg : this.mPackages.values()) {
            grantPermissionsLP(pkg, false);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void grantPermissionsLP(PackageParser.Package pkg, boolean replace) {
        boolean allowed;
        PackageSetting ps = (PackageSetting) pkg.mExtras;
        if (ps != null) {
            GrantedPermissions gp = ps.sharedUser != null ? ps.sharedUser : ps;
            boolean addedPermission = false;
            if (replace) {
                ps.permissionsFixed = false;
                if (gp == ps) {
                    gp.grantedPermissions.clear();
                    gp.gids = this.mGlobalGids;
                }
            }
            if (gp.gids == null) {
                gp.gids = this.mGlobalGids;
            }
            int N = pkg.requestedPermissions.size();
            for (int i = 0; i < N; i++) {
                String name = (String) pkg.requestedPermissions.get(i);
                BasePermission bp = this.mSettings.mPermissions.get(name);
                PackageParser.Permission p = bp != null ? bp.perm : null;
                if (p != null) {
                    String perm = p.info.name;
                    if (p.info.protectionLevel == 0 || p.info.protectionLevel == 1) {
                        allowed = true;
                    } else if (p.info.protectionLevel == 2 || p.info.protectionLevel == 3) {
                        allowed = checkSignaturesLP(p.owner, pkg) == 0 || checkSignaturesLP(this.mPlatformPackage, pkg) == 0;
                        if (p.info.protectionLevel == 3 && (pkg.applicationInfo.flags & 1) != 0) {
                            if ((pkg.applicationInfo.flags & 128) != 0) {
                                PackageSetting sysPs = this.mSettings.getDisabledSystemPkg(pkg.packageName);
                                allowed = sysPs.grantedPermissions.contains(perm);
                            } else {
                                allowed = true;
                            }
                        }
                    } else {
                        allowed = false;
                    }
                    if (allowed) {
                        if ((ps.pkgFlags & 1) == 0 && ps.permissionsFixed && !gp.loadedPermissions.contains(perm)) {
                            allowed = false;
                            int NP = PackageParser.NEW_PERMISSIONS.length;
                            int ip = 0;
                            while (true) {
                                if (ip >= NP) {
                                    break;
                                }
                                PackageParser.NewPermissionInfo npi = PackageParser.NEW_PERMISSIONS[ip];
                                if (!npi.name.equals(perm) || pkg.applicationInfo.targetSdkVersion >= npi.sdkVersion) {
                                    ip++;
                                } else {
                                    allowed = true;
                                    Log.i(TAG, "Auto-granting WRITE_EXTERNAL_STORAGE to old pkg " + pkg.packageName);
                                    break;
                                }
                            }
                        }
                        if (allowed) {
                            if (!gp.grantedPermissions.contains(perm)) {
                                addedPermission = true;
                                gp.grantedPermissions.add(perm);
                                gp.gids = appendInts(gp.gids, bp.gids);
                            }
                        } else {
                            Log.w(TAG, "Not granting permission " + perm + " to package " + pkg.packageName + " because it was previously installed without");
                        }
                    } else {
                        Log.w(TAG, "Not granting permission " + perm + " to package " + pkg.packageName + " (protectionLevel=" + p.info.protectionLevel + " flags=0x" + Integer.toHexString(pkg.applicationInfo.flags) + ")");
                    }
                } else {
                    Log.w(TAG, "Unknown permission " + name + " in package " + pkg.packageName);
                }
            }
            if (((addedPermission || replace) && !ps.permissionsFixed && (ps.pkgFlags & 1) == 0) || (ps.pkgFlags & 128) != 0) {
                ps.permissionsFixed = true;
                gp.loadedPermissions = new HashSet<>(gp.grantedPermissions);
            }
        }
    }

    private final class ActivityIntentResolver extends IntentResolver<PackageParser.ActivityIntentInfo, ResolveInfo> {
        private final HashMap<ComponentName, PackageParser.Activity> mActivities;
        private int mFlags;

        private ActivityIntentResolver() {
            this.mActivities = new HashMap<>();
        }

        @Override // com.android.server.IntentResolver
        public List<ResolveInfo> queryIntent(Intent intent, String resolvedType, boolean defaultOnly) {
            this.mFlags = defaultOnly ? 65536 : 0;
            return super.queryIntent(intent, resolvedType, defaultOnly);
        }

        public List queryIntent(Intent intent, String resolvedType, int flags) {
            this.mFlags = flags;
            return super.queryIntent(intent, resolvedType, (65536 & flags) != 0);
        }

        public List queryIntentForPackage(Intent intent, String resolvedType, int flags, ArrayList<PackageParser.Activity> packageActivities) {
            if (packageActivities == null) {
                return null;
            }
            this.mFlags = flags;
            boolean defaultOnly = (65536 & flags) != 0;
            int N = packageActivities.size();
            ArrayList<ArrayList<PackageParser.ActivityIntentInfo>> listCut = new ArrayList<>(N);
            for (int i = 0; i < N; i++) {
                ArrayList<PackageParser.ActivityIntentInfo> intentFilters = packageActivities.get(i).intents;
                if (intentFilters != null && intentFilters.size() > 0) {
                    listCut.add(intentFilters);
                }
            }
            return super.queryIntentFromList(intent, resolvedType, defaultOnly, listCut);
        }

        public final void addActivity(PackageParser.Activity a, String type) {
            this.mActivities.put(a.component, a);
            int NI = a.intents.size();
            for (int j = 0; j < NI; j++) {
                PackageParser.ActivityIntentInfo intent = (PackageParser.ActivityIntentInfo) a.intents.get(j);
                if (!intent.debugCheck()) {
                    Log.w(PackageManagerService.TAG, "==> For Activity " + a.info.name);
                }
                addFilter(intent);
            }
        }

        public final void removeActivity(PackageParser.Activity a, String type) {
            this.mActivities.remove(a.component);
            int NI = a.intents.size();
            for (int j = 0; j < NI; j++) {
                PackageParser.ActivityIntentInfo intent = (PackageParser.ActivityIntentInfo) a.intents.get(j);
                removeFilter(intent);
            }
        }

        /* JADX INFO: Access modifiers changed from: protected */
        @Override // com.android.server.IntentResolver
        public boolean allowFilterResult(PackageParser.ActivityIntentInfo filter, List<ResolveInfo> dest) {
            ActivityInfo filterAi = filter.activity.info;
            for (int i = dest.size() - 1; i >= 0; i--) {
                ActivityInfo destAi = dest.get(i).activityInfo;
                if (destAi.name == filterAi.name && destAi.packageName == filterAi.packageName) {
                    return false;
                }
            }
            return true;
        }

        /* JADX INFO: Access modifiers changed from: protected */
        @Override // com.android.server.IntentResolver
        public ResolveInfo newResult(PackageParser.ActivityIntentInfo info, int match) {
            if (!PackageManagerService.this.mSettings.isEnabledLP(info.activity.info, this.mFlags)) {
                return null;
            }
            PackageParser.Activity activity = info.activity;
            if (PackageManagerService.this.mSafeMode && (activity.info.applicationInfo.flags & 1) == 0) {
                return null;
            }
            ResolveInfo res = new ResolveInfo();
            res.activityInfo = PackageParser.generateActivityInfo(activity, this.mFlags);
            if ((this.mFlags & 64) != 0) {
                res.filter = info;
            }
            res.priority = info.getPriority();
            res.preferredOrder = activity.owner.mPreferredOrder;
            res.match = match;
            res.isDefault = info.hasDefault;
            res.labelRes = info.labelRes;
            res.nonLocalizedLabel = info.nonLocalizedLabel;
            res.icon = info.icon;
            return res;
        }

        @Override // com.android.server.IntentResolver
        protected void sortResults(List<ResolveInfo> results) {
            Collections.sort(results, PackageManagerService.mResolvePrioritySorter);
        }

        /* JADX INFO: Access modifiers changed from: protected */
        @Override // com.android.server.IntentResolver
        public void dumpFilter(PrintWriter out, String prefix, PackageParser.ActivityIntentInfo filter) {
            out.print(prefix);
            out.print(Integer.toHexString(System.identityHashCode(filter.activity)));
            out.print(' ');
            out.println(filter.activity.componentShortName);
        }
    }

    private final class ServiceIntentResolver extends IntentResolver<PackageParser.ServiceIntentInfo, ResolveInfo> {
        private int mFlags;
        private final HashMap<ComponentName, PackageParser.Service> mServices;

        private ServiceIntentResolver() {
            this.mServices = new HashMap<>();
        }

        @Override // com.android.server.IntentResolver
        public List<ResolveInfo> queryIntent(Intent intent, String resolvedType, boolean defaultOnly) {
            this.mFlags = defaultOnly ? 65536 : 0;
            return super.queryIntent(intent, resolvedType, defaultOnly);
        }

        public List queryIntent(Intent intent, String resolvedType, int flags) {
            this.mFlags = flags;
            return super.queryIntent(intent, resolvedType, (65536 & flags) != 0);
        }

        public List queryIntentForPackage(Intent intent, String resolvedType, int flags, ArrayList<PackageParser.Service> packageServices) {
            if (packageServices == null) {
                return null;
            }
            this.mFlags = flags;
            boolean defaultOnly = (65536 & flags) != 0;
            int N = packageServices.size();
            ArrayList<ArrayList<PackageParser.ServiceIntentInfo>> listCut = new ArrayList<>(N);
            for (int i = 0; i < N; i++) {
                ArrayList<PackageParser.ServiceIntentInfo> intentFilters = packageServices.get(i).intents;
                if (intentFilters != null && intentFilters.size() > 0) {
                    listCut.add(intentFilters);
                }
            }
            return super.queryIntentFromList(intent, resolvedType, defaultOnly, listCut);
        }

        public final void addService(PackageParser.Service s) {
            this.mServices.put(s.component, s);
            int NI = s.intents.size();
            for (int j = 0; j < NI; j++) {
                PackageParser.ServiceIntentInfo intent = (PackageParser.ServiceIntentInfo) s.intents.get(j);
                if (!intent.debugCheck()) {
                    Log.w(PackageManagerService.TAG, "==> For Service " + s.info.name);
                }
                addFilter(intent);
            }
        }

        public final void removeService(PackageParser.Service s) {
            this.mServices.remove(s.component);
            int NI = s.intents.size();
            for (int j = 0; j < NI; j++) {
                PackageParser.ServiceIntentInfo intent = (PackageParser.ServiceIntentInfo) s.intents.get(j);
                removeFilter(intent);
            }
        }

        /* JADX INFO: Access modifiers changed from: protected */
        @Override // com.android.server.IntentResolver
        public boolean allowFilterResult(PackageParser.ServiceIntentInfo filter, List<ResolveInfo> dest) {
            ServiceInfo filterSi = filter.service.info;
            for (int i = dest.size() - 1; i >= 0; i--) {
                ServiceInfo destAi = dest.get(i).serviceInfo;
                if (destAi.name == filterSi.name && destAi.packageName == filterSi.packageName) {
                    return false;
                }
            }
            return true;
        }

        /* JADX INFO: Access modifiers changed from: protected */
        @Override // com.android.server.IntentResolver
        public ResolveInfo newResult(PackageParser.ServiceIntentInfo filter, int match) {
            if (!PackageManagerService.this.mSettings.isEnabledLP(filter.service.info, this.mFlags)) {
                return null;
            }
            PackageParser.Service service = filter.service;
            if (PackageManagerService.this.mSafeMode && (service.info.applicationInfo.flags & 1) == 0) {
                return null;
            }
            ResolveInfo res = new ResolveInfo();
            res.serviceInfo = PackageParser.generateServiceInfo(service, this.mFlags);
            if ((this.mFlags & 64) != 0) {
                res.filter = filter;
            }
            res.priority = filter.getPriority();
            res.preferredOrder = service.owner.mPreferredOrder;
            res.match = match;
            res.isDefault = filter.hasDefault;
            res.labelRes = filter.labelRes;
            res.nonLocalizedLabel = filter.nonLocalizedLabel;
            res.icon = filter.icon;
            return res;
        }

        @Override // com.android.server.IntentResolver
        protected void sortResults(List<ResolveInfo> results) {
            Collections.sort(results, PackageManagerService.mResolvePrioritySorter);
        }

        /* JADX INFO: Access modifiers changed from: protected */
        @Override // com.android.server.IntentResolver
        public void dumpFilter(PrintWriter out, String prefix, PackageParser.ServiceIntentInfo filter) {
            out.print(prefix);
            out.print(Integer.toHexString(System.identityHashCode(filter.service)));
            out.print(' ');
            out.println(filter.service.componentShortName);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static final void sendPackageBroadcast(String action, String pkg, Bundle extras) {
        IActivityManager am = ActivityManagerNative.getDefault();
        if (am != null) {
            try {
                Intent intent = new Intent(action, pkg != null ? Uri.fromParts("package", pkg, null) : null);
                if (extras != null) {
                    intent.putExtras(extras);
                }
                intent.addFlags(536870912);
                am.broadcastIntent((IApplicationThread) null, intent, (String) null, (IIntentReceiver) null, 0, (String) null, (Bundle) null, (String) null, false, false);
            } catch (RemoteException e) {
            }
        }
    }

    private final class AppDirObserver extends FileObserver {
        private final boolean mIsRom;
        private final String mRootDir;

        public AppDirObserver(String path, int mask, boolean isrom) {
            super(path, mask);
            this.mRootDir = path;
            this.mIsRom = isrom;
        }

        @Override // android.os.FileObserver
        public void onEvent(int event, String path) {
            String removedPackage = null;
            int removedUid = -1;
            String addedPackage = null;
            int addedUid = -1;
            synchronized (PackageManagerService.this.mInstallLock) {
                String fullPathStr = null;
                File fullPath = null;
                try {
                    if (path != null) {
                        File fullPath2 = new File(this.mRootDir, path);
                        try {
                            fullPathStr = fullPath2.getPath();
                            fullPath = fullPath2;
                        } catch (Throwable th) {
                            th = th;
                            throw th;
                        }
                    }
                    if (PackageManagerService.isPackageFilename(path)) {
                        if ((event & PackageManagerService.REMOVE_EVENTS) != 0) {
                            synchronized (PackageManagerService.this.mInstallLock) {
                                PackageParser.Package p = PackageManagerService.this.mAppDirs.get(fullPathStr);
                                if (p != null) {
                                    PackageManagerService.this.removePackageLI(p, true);
                                    removedPackage = p.applicationInfo.packageName;
                                    removedUid = p.applicationInfo.uid;
                                }
                            }
                        }
                        if ((event & PackageManagerService.ADD_EVENTS) != 0 && PackageManagerService.this.mAppDirs.get(fullPathStr) == null) {
                            PackageParser.Package p2 = PackageManagerService.this.scanPackageLI(fullPath, fullPath, fullPath, (this.mIsRom ? 1 : 0) | 2 | 4, 1);
                            if (p2 != null) {
                                synchronized (PackageManagerService.this.mPackages) {
                                    PackageManagerService.this.grantPermissionsLP(p2, false);
                                }
                                addedPackage = p2.applicationInfo.packageName;
                                addedUid = p2.applicationInfo.uid;
                            }
                        }
                        synchronized (PackageManagerService.this.mPackages) {
                            PackageManagerService.this.mSettings.writeLP();
                        }
                        if (removedPackage != null) {
                            Bundle extras = new Bundle(1);
                            extras.putInt("android.intent.extra.UID", removedUid);
                            extras.putBoolean("android.intent.extra.DATA_REMOVED", false);
                            PackageManagerService.sendPackageBroadcast("android.intent.action.PACKAGE_REMOVED", removedPackage, extras);
                        }
                        if (addedPackage != null) {
                            Bundle extras2 = new Bundle(1);
                            extras2.putInt("android.intent.extra.UID", addedUid);
                            PackageManagerService.sendPackageBroadcast("android.intent.action.PACKAGE_ADDED", addedPackage, extras2);
                        }
                    }
                } catch (Throwable th2) {
                    th = th2;
                }
            }
        }
    }

    public void installPackage(Uri packageURI, IPackageInstallObserver observer, int flags) {
        installPackage(packageURI, observer, flags, null);
    }

    public void installPackage(final Uri packageURI, final IPackageInstallObserver observer, final int flags, final String installerPackageName) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.INSTALL_PACKAGES", null);
        this.mHandler.post(new Runnable() { // from class: com.android.server.PackageManagerService.5
            @Override // java.lang.Runnable
            public void run() {
                PackageInstalledInfo res;
                PackageManagerService.this.mHandler.removeCallbacks(this);
                synchronized (PackageManagerService.this.mInstallLock) {
                    res = PackageManagerService.this.installPackageLI(packageURI, flags, true, installerPackageName);
                }
                if (observer != null) {
                    try {
                        observer.packageInstalled(res.name, res.returnCode);
                    } catch (RemoteException e) {
                        Log.i(PackageManagerService.TAG, "Observer no longer exists.");
                    }
                }
                if (res.returnCode == 1) {
                    res.removedInfo.sendBroadcast(false, true);
                    Bundle extras = new Bundle(1);
                    extras.putInt("android.intent.extra.UID", res.uid);
                    boolean update = res.removedInfo.removedPackage != null;
                    if (update) {
                        extras.putBoolean("android.intent.extra.REPLACING", true);
                    }
                    PackageManagerService.sendPackageBroadcast("android.intent.action.PACKAGE_ADDED", res.pkg.applicationInfo.packageName, extras);
                    if (update) {
                        PackageManagerService.sendPackageBroadcast("android.intent.action.PACKAGE_REPLACED", res.pkg.applicationInfo.packageName, extras);
                    }
                }
                Runtime.getRuntime().gc();
            }
        });
    }

    class PackageInstalledInfo {
        String name;
        PackageParser.Package pkg;
        PackageRemovedInfo removedInfo;
        int returnCode;
        int uid;

        PackageInstalledInfo() {
        }
    }

    private void installNewPackageLI(String pkgName, File tmpPackageFile, String destFilePath, File destPackageFile, File destResourceFile, PackageParser.Package pkg, boolean forwardLocked, boolean newInstall, String installerPackageName, PackageInstalledInfo res) {
        boolean dataDirExists = new File(this.mAppDataDir, pkgName).exists();
        res.name = pkgName;
        synchronized (this.mPackages) {
            if (this.mPackages.containsKey(pkgName) || this.mAppDirs.containsKey(destFilePath)) {
                Log.w(TAG, "Attempt to re-install " + pkgName + " without first uninstalling.");
                res.returnCode = -1;
                return;
            }
            if (destPackageFile.exists()) {
                destPackageFile.delete();
            }
            this.mLastScanError = 1;
            PackageParser.Package newPackage = scanPackageLI(tmpPackageFile, destPackageFile, destResourceFile, pkg, 0, (forwardLocked ? 16 : 0) | 13 | (newInstall ? SCAN_NEW_INSTALL : 0));
            if (newPackage == null) {
                Log.w(TAG, "Package couldn't be installed in " + destPackageFile);
                int i = this.mLastScanError;
                res.returnCode = i;
                if (i == 1) {
                    res.returnCode = -2;
                    return;
                }
                return;
            }
            updateSettingsLI(pkgName, tmpPackageFile, destFilePath, destPackageFile, destResourceFile, pkg, newPackage, true, forwardLocked, installerPackageName, res);
            if (res.returnCode != 1) {
                deletePackageLI(pkgName, true, dataDirExists ? 1 : 0, res.removedInfo);
            }
        }
    }

    private void replacePackageLI(String pkgName, File tmpPackageFile, String destFilePath, File destPackageFile, File destResourceFile, PackageParser.Package pkg, boolean forwardLocked, boolean newInstall, String installerPackageName, PackageInstalledInfo res) {
        synchronized (this.mPackages) {
            PackageParser.Package oldPackage = this.mPackages.get(pkgName);
            if (checkSignaturesLP(pkg, oldPackage) != 0) {
                res.returnCode = -104;
                return;
            }
            boolean sysPkg = (oldPackage.applicationInfo.flags & 1) != 0;
            if (sysPkg) {
                replaceSystemPackageLI(oldPackage, tmpPackageFile, destFilePath, destPackageFile, destResourceFile, pkg, forwardLocked, newInstall, installerPackageName, res);
            } else {
                replaceNonSystemPackageLI(oldPackage, tmpPackageFile, destFilePath, destPackageFile, destResourceFile, pkg, forwardLocked, newInstall, installerPackageName, res);
            }
        }
    }

    private void replaceNonSystemPackageLI(PackageParser.Package deletedPackage, File tmpPackageFile, String destFilePath, File destPackageFile, File destResourceFile, PackageParser.Package pkg, boolean forwardLocked, boolean newInstall, String installerPackageName, PackageInstalledInfo res) {
        String oldInstallerPackageName;
        PackageParser.Package newPackage = null;
        String pkgName = deletedPackage.packageName;
        boolean deletedPkg = true;
        boolean updatedSettings = false;
        synchronized (this.mPackages) {
            oldInstallerPackageName = this.mSettings.getInstallerPackageName(pkgName);
        }
        if (!deletePackageLI(pkgName, false, 1, res.removedInfo)) {
            res.returnCode = -10;
            deletedPkg = false;
        } else {
            this.mLastScanError = 1;
            newPackage = scanPackageLI(tmpPackageFile, destPackageFile, destResourceFile, pkg, 2, (forwardLocked ? 16 : 0) | 13 | (newInstall ? SCAN_NEW_INSTALL : 0));
            if (newPackage == null) {
                Log.w(TAG, "Package couldn't be installed in " + destPackageFile);
                int i = this.mLastScanError;
                res.returnCode = i;
                if (i == 1) {
                    res.returnCode = -2;
                }
            } else {
                updateSettingsLI(pkgName, tmpPackageFile, destFilePath, destPackageFile, destResourceFile, pkg, newPackage, true, forwardLocked, installerPackageName, res);
                updatedSettings = true;
            }
        }
        if (res.returnCode == 1) {
            ApplicationInfo deletedPackageAppInfo = deletedPackage.applicationInfo;
            ApplicationInfo installedPackageAppInfo = newPackage.applicationInfo;
            if (!deletedPackageAppInfo.sourceDir.equals(installedPackageAppInfo.sourceDir)) {
                new File(deletedPackageAppInfo.sourceDir).delete();
            }
            if (!deletedPackageAppInfo.publicSourceDir.equals(installedPackageAppInfo.publicSourceDir)) {
                new File(deletedPackageAppInfo.publicSourceDir).delete();
            }
            synchronized (this.mPackages) {
                verifySignaturesLP((PackageSetting) this.mSettings.mPackages.get(pkgName), pkg, 2, true);
            }
            return;
        }
        if (updatedSettings) {
            deletePackageLI(pkgName, true, 1, res.removedInfo);
        }
        if (deletedPkg) {
            installPackageLI(Uri.fromFile(new File(deletedPackage.mPath)), isForwardLocked(deletedPackage) ? 1 : 0, false, oldInstallerPackageName);
        }
    }

    private void replaceSystemPackageLI(PackageParser.Package deletedPackage, File tmpPackageFile, String destFilePath, File destPackageFile, File destResourceFile, PackageParser.Package pkg, boolean forwardLocked, boolean newInstall, String installerPackageName, PackageInstalledInfo res) {
        boolean updatedSettings = false;
        String packageName = deletedPackage.packageName;
        res.returnCode = -10;
        if (packageName == null) {
            Log.w(TAG, "Attempt to delete null packageName.");
            return;
        }
        synchronized (this.mPackages) {
            PackageParser.Package oldPkg = this.mPackages.get(packageName);
            PackageSetting oldPkgSetting = (PackageSetting) this.mSettings.mPackages.get(packageName);
            if (oldPkg == null || oldPkg.applicationInfo == null || oldPkgSetting == null) {
                Log.w(TAG, "Could'nt find package:" + packageName + " information");
            } else {
                res.removedInfo.uid = oldPkg.applicationInfo.uid;
                res.removedInfo.removedPackage = packageName;
                removePackageLI(oldPkg, true);
                synchronized (this.mPackages) {
                    res.removedInfo.removedUid = this.mSettings.disableSystemPackageLP(packageName);
                }
                this.mLastScanError = 1;
                pkg.applicationInfo.flags |= 128;
                PackageParser.Package newPackage = scanPackageLI(tmpPackageFile, destPackageFile, destResourceFile, pkg, 3, (forwardLocked ? 16 : 0) | 13 | (newInstall ? SCAN_NEW_INSTALL : 0));
                if (newPackage == null) {
                    Log.w(TAG, "Package couldn't be installed in " + destPackageFile);
                    int i = this.mLastScanError;
                    res.returnCode = i;
                    if (i == 1) {
                        res.returnCode = -2;
                    }
                } else {
                    updateSettingsLI(packageName, tmpPackageFile, destFilePath, destPackageFile, destResourceFile, pkg, newPackage, true, forwardLocked, installerPackageName, res);
                    updatedSettings = true;
                }
                if (res.returnCode == 1) {
                    synchronized (this.mPackages) {
                        verifySignaturesLP((PackageSetting) this.mSettings.mPackages.get(packageName), pkg, 3, true);
                    }
                } else {
                    if (newPackage != null) {
                        removePackageLI(newPackage, true);
                    }
                    scanPackageLI(oldPkgSetting.codePath, oldPkgSetting.codePath, oldPkgSetting.resourcePath, oldPkg, 3, 9);
                    synchronized (this.mPackages) {
                        if (updatedSettings) {
                            this.mSettings.enableSystemPackageLP(packageName);
                            this.mSettings.setInstallerPackageName(packageName, oldPkgSetting.installerPackageName);
                        }
                        this.mSettings.writeLP();
                    }
                }
            }
        }
    }

    private void updateSettingsLI(String pkgName, File tmpPackageFile, String destFilePath, File destPackageFile, File destResourceFile, PackageParser.Package pkg, PackageParser.Package newPackage, boolean replacingExistingPackage, boolean forwardLocked, String installerPackageName, PackageInstalledInfo res) {
        synchronized (this.mPackages) {
            this.mSettings.setInstallStatus(pkgName, 0);
            this.mSettings.writeLP();
        }
        if ((pkg.applicationInfo.flags & 4) != 0) {
            int retCode = this.mInstaller.movedex(tmpPackageFile.toString(), destPackageFile.toString());
            if (retCode != 0) {
                Log.e(TAG, "Couldn't rename dex file: " + destPackageFile);
                res.returnCode = -4;
                return;
            }
        }
        if (!tmpPackageFile.renameTo(destPackageFile)) {
            Log.e(TAG, "Couldn't move package file to: " + destPackageFile);
            res.returnCode = -4;
        } else {
            res.returnCode = setPermissionsLI(pkgName, newPackage, destFilePath, destResourceFile, forwardLocked);
            if (res.returnCode == 1) {
                Log.d(TAG, "New package installed in " + destPackageFile);
            } else {
                return;
            }
        }
        if (res.returnCode != 1 && this.mInstaller != null) {
            this.mInstaller.rmdex(tmpPackageFile.getPath());
        }
        synchronized (this.mPackages) {
            grantPermissionsLP(newPackage, true);
            res.name = pkgName;
            res.uid = newPackage.applicationInfo.uid;
            res.pkg = newPackage;
            this.mSettings.setInstallStatus(pkgName, 1);
            this.mSettings.setInstallerPackageName(pkgName, installerPackageName);
            res.returnCode = 1;
            this.mSettings.writeLP();
        }
    }

    private File getFwdLockedResource(String pkgName) {
        String publicZipFileName = pkgName + ".zip";
        return new File(this.mAppInstallDir, publicZipFileName);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public PackageInstalledInfo installPackageLI(Uri pPackageURI, int pFlags, boolean newInstall, String installerPackageName) {
        File destResourceFile;
        File tmpPackageFile = null;
        boolean forwardLocked = false;
        boolean replacingExistingPackage = false;
        PackageInstalledInfo res = new PackageInstalledInfo();
        res.returnCode = 1;
        res.uid = -1;
        res.pkg = null;
        res.removedInfo = new PackageRemovedInfo();
        try {
            tmpPackageFile = createTempPackageFile();
            if (tmpPackageFile == null) {
                res.returnCode = -4;
            } else {
                tmpPackageFile.deleteOnExit();
                if (pPackageURI.getScheme().equals("file")) {
                    File srcPackageFile = new File(pPackageURI.getPath());
                    if (!FileUtils.copyFile(srcPackageFile, tmpPackageFile)) {
                        Log.e(TAG, "Couldn't copy package file to temp file.");
                        res.returnCode = -4;
                        if (tmpPackageFile != null && tmpPackageFile.exists()) {
                            tmpPackageFile.delete();
                        }
                    }
                } else if (pPackageURI.getScheme().equals("content")) {
                    try {
                        ParcelFileDescriptor fd = this.mContext.getContentResolver().openFileDescriptor(pPackageURI, "r");
                        if (fd == null) {
                            Log.e(TAG, "Couldn't open file descriptor from download service (null).");
                            res.returnCode = -4;
                            if (tmpPackageFile != null && tmpPackageFile.exists()) {
                                tmpPackageFile.delete();
                            }
                        } else {
                            ParcelFileDescriptor.AutoCloseInputStream dlStream = new ParcelFileDescriptor.AutoCloseInputStream(fd);
                            if (!FileUtils.copyToFile(dlStream, tmpPackageFile)) {
                                Log.e(TAG, "Couldn't copy package stream to temp file.");
                                res.returnCode = -4;
                                if (tmpPackageFile != null && tmpPackageFile.exists()) {
                                    tmpPackageFile.delete();
                                }
                            }
                        }
                    } catch (FileNotFoundException e) {
                        Log.e(TAG, "Couldn't open file descriptor from download service.");
                        res.returnCode = -4;
                        if (tmpPackageFile != null && tmpPackageFile.exists()) {
                            tmpPackageFile.delete();
                        }
                    }
                } else {
                    Log.e(TAG, "Package URI is not 'file:' or 'content:' - " + pPackageURI);
                    res.returnCode = -3;
                    if (tmpPackageFile != null && tmpPackageFile.exists()) {
                        tmpPackageFile.delete();
                    }
                }
                String pkgName = PackageParser.parsePackageName(tmpPackageFile.getAbsolutePath(), 0);
                if (pkgName == null) {
                    Log.e(TAG, "Couldn't find a package name in : " + tmpPackageFile);
                    res.returnCode = -2;
                    if (tmpPackageFile != null && tmpPackageFile.exists()) {
                        tmpPackageFile.delete();
                    }
                } else {
                    res.name = pkgName;
                    String pkgFileName = pkgName + ".apk";
                    File destDir = (pFlags & 1) != 0 ? this.mDrmAppPrivateInstallDir : this.mAppInstallDir;
                    File destPackageFile = new File(destDir, pkgFileName);
                    String destFilePath = destPackageFile.getAbsolutePath();
                    if ((pFlags & 1) != 0) {
                        destResourceFile = getFwdLockedResource(pkgName);
                        forwardLocked = true;
                    } else {
                        destResourceFile = destPackageFile;
                    }
                    int parseFlags = 2 | this.mDefParseFlags;
                    PackageParser pp = new PackageParser(tmpPackageFile.getPath());
                    pp.setSeparateProcesses(this.mSeparateProcesses);
                    pp.setSdkVersion(this.mSdkVersion, this.mSdkCodename);
                    PackageParser.Package pkg = pp.parsePackage(tmpPackageFile, destPackageFile.getAbsolutePath(), this.mMetrics, parseFlags);
                    if (pkg == null) {
                        res.returnCode = pp.getParseError();
                        if (tmpPackageFile != null && tmpPackageFile.exists()) {
                            tmpPackageFile.delete();
                        }
                    } else if ((pkg.applicationInfo.flags & 256) != 0 && (pFlags & 4) == 0) {
                        res.returnCode = -15;
                        if (tmpPackageFile != null && tmpPackageFile.exists()) {
                            tmpPackageFile.delete();
                        }
                    } else if (pp.collectCertificates(pkg, parseFlags)) {
                        synchronized (this.mPackages) {
                            if ((pFlags & 2) != 0) {
                                if (this.mPackages.containsKey(pkgName)) {
                                    replacingExistingPackage = true;
                                }
                            }
                        }
                        if (replacingExistingPackage) {
                            replacePackageLI(pkgName, tmpPackageFile, destFilePath, destPackageFile, destResourceFile, pkg, forwardLocked, newInstall, installerPackageName, res);
                        } else {
                            installNewPackageLI(pkgName, tmpPackageFile, destFilePath, destPackageFile, destResourceFile, pkg, forwardLocked, newInstall, installerPackageName, res);
                        }
                        if (tmpPackageFile != null && tmpPackageFile.exists()) {
                            tmpPackageFile.delete();
                        }
                    } else {
                        res.returnCode = pp.getParseError();
                        if (tmpPackageFile != null && tmpPackageFile.exists()) {
                            tmpPackageFile.delete();
                        }
                    }
                }
            }
            return res;
        } finally {
            if (tmpPackageFile != null && tmpPackageFile.exists()) {
                tmpPackageFile.delete();
            }
        }
    }

    private int setPermissionsLI(String pkgName, PackageParser.Package newPackage, String destFilePath, File destResourceFile, boolean forwardLocked) {
        int retCode;
        if (forwardLocked) {
            try {
                extractPublicFiles(newPackage, destResourceFile);
                if (this.mInstaller != null) {
                    retCode = this.mInstaller.setForwardLockPerm(pkgName, newPackage.applicationInfo.uid);
                } else {
                    retCode = FileUtils.setPermissions(destFilePath, 416, -1, newPackage.applicationInfo.uid);
                }
            } catch (IOException e) {
                Log.e(TAG, "Couldn't create a new zip file for the public parts of a forward-locked app.");
                return -4;
            }
        } else {
            retCode = FileUtils.setPermissions(destFilePath, 420, -1, -1);
        }
        if (retCode != 0) {
            Log.e(TAG, "Couldn't set new package file permissions for " + destFilePath + ". The return code was: " + retCode);
        }
        return 1;
    }

    private boolean isForwardLocked(PackageParser.Package deletedPackage) {
        ApplicationInfo applicationInfo = deletedPackage.applicationInfo;
        return applicationInfo.sourceDir.startsWith(this.mDrmAppPrivateInstallDir.getAbsolutePath());
    }

    private void extractPublicFiles(PackageParser.Package newPackage, File publicZipFile) throws IOException {
        ZipOutputStream publicZipOutStream = new ZipOutputStream(new FileOutputStream(publicZipFile));
        ZipFile privateZip = new ZipFile(newPackage.mPath);
        Enumeration<? extends ZipEntry> privateZipEntries = privateZip.entries();
        while (privateZipEntries.hasMoreElements()) {
            ZipEntry zipEntry = privateZipEntries.nextElement();
            String zipEntryName = zipEntry.getName();
            if ("AndroidManifest.xml".equals(zipEntryName) || "resources.arsc".equals(zipEntryName) || zipEntryName.startsWith("res/")) {
                try {
                    copyZipEntry(zipEntry, privateZip, publicZipOutStream);
                } catch (IOException e) {
                    try {
                        publicZipOutStream.close();
                        throw e;
                    } catch (Throwable th) {
                        publicZipFile.delete();
                        throw th;
                    }
                }
            }
        }
        publicZipOutStream.close();
        FileUtils.setPermissions(publicZipFile.getAbsolutePath(), 420, -1, -1);
    }

    private static void copyZipEntry(ZipEntry zipEntry, ZipFile inZipFile, ZipOutputStream outZipStream) throws IOException {
        ZipEntry newEntry;
        byte[] buffer = new byte[4096];
        if (zipEntry.getMethod() == 0) {
            newEntry = new ZipEntry(zipEntry);
        } else {
            newEntry = new ZipEntry(zipEntry.getName());
        }
        outZipStream.putNextEntry(newEntry);
        InputStream data = inZipFile.getInputStream(zipEntry);
        while (true) {
            int num = data.read(buffer);
            if (num > 0) {
                outZipStream.write(buffer, 0, num);
            } else {
                outZipStream.flush();
                return;
            }
        }
    }

    private void deleteTempPackageFiles() {
        FilenameFilter filter = new FilenameFilter() { // from class: com.android.server.PackageManagerService.6
            @Override // java.io.FilenameFilter
            public boolean accept(File dir, String name) {
                return name.startsWith("vmdl") && name.endsWith(".tmp");
            }
        };
        String[] tmpFilesList = this.mAppInstallDir.list(filter);
        if (tmpFilesList != null) {
            for (String str : tmpFilesList) {
                File tmpFile = new File(this.mAppInstallDir, str);
                tmpFile.delete();
            }
        }
    }

    private File createTempPackageFile() {
        try {
            File tmpPackageFile = File.createTempFile("vmdl", ".tmp", this.mAppInstallDir);
            try {
                FileUtils.setPermissions(tmpPackageFile.getCanonicalPath(), 384, -1, -1);
                return tmpPackageFile;
            } catch (IOException e) {
                Log.e(TAG, "Trouble getting the canoncical path for a temp file.");
                return null;
            }
        } catch (IOException e2) {
            Log.e(TAG, "Couldn't create temp file for downloaded package file.");
            return null;
        }
    }

    public void deletePackage(final String packageName, final IPackageDeleteObserver observer, final int flags) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.DELETE_PACKAGES", null);
        this.mHandler.post(new Runnable() { // from class: com.android.server.PackageManagerService.7
            @Override // java.lang.Runnable
            public void run() {
                PackageManagerService.this.mHandler.removeCallbacks(this);
                boolean succeded = PackageManagerService.this.deletePackageX(packageName, true, true, flags);
                if (observer != null) {
                    try {
                        observer.packageDeleted(succeded);
                    } catch (RemoteException e) {
                        Log.i(PackageManagerService.TAG, "Observer no longer exists.");
                    }
                }
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean deletePackageX(String packageName, boolean sendBroadCast, boolean deleteCodeAndResources, int flags) {
        boolean res;
        PackageRemovedInfo info = new PackageRemovedInfo();
        synchronized (this.mInstallLock) {
            res = deletePackageLI(packageName, deleteCodeAndResources, flags, info);
        }
        if (res && sendBroadCast) {
            boolean systemUpdate = info.isRemovedPackageSystemUpdate;
            info.sendBroadcast(deleteCodeAndResources, systemUpdate);
            if (systemUpdate) {
                Bundle extras = new Bundle(1);
                extras.putInt("android.intent.extra.UID", info.removedUid >= 0 ? info.removedUid : info.uid);
                extras.putBoolean("android.intent.extra.REPLACING", true);
                sendPackageBroadcast("android.intent.action.PACKAGE_ADDED", packageName, extras);
                sendPackageBroadcast("android.intent.action.PACKAGE_REPLACED", packageName, extras);
            }
        }
        return res;
    }

    static class PackageRemovedInfo {
        String removedPackage;
        int uid = -1;
        int removedUid = -1;
        boolean isRemovedPackageSystemUpdate = false;

        PackageRemovedInfo() {
        }

        void sendBroadcast(boolean fullRemove, boolean replacing) {
            Bundle extras = new Bundle(1);
            extras.putInt("android.intent.extra.UID", this.removedUid >= 0 ? this.removedUid : this.uid);
            extras.putBoolean("android.intent.extra.DATA_REMOVED", fullRemove);
            if (replacing) {
                extras.putBoolean("android.intent.extra.REPLACING", true);
            }
            if (this.removedPackage != null) {
                PackageManagerService.sendPackageBroadcast("android.intent.action.PACKAGE_REMOVED", this.removedPackage, extras);
            }
            if (this.removedUid >= 0) {
                PackageManagerService.sendPackageBroadcast("android.intent.action.UID_REMOVED", null, extras);
            }
        }
    }

    private void removePackageDataLI(PackageParser.Package p, PackageRemovedInfo outInfo, int flags) {
        PackageSetting deletedPs;
        String packageName = p.packageName;
        if (outInfo != null) {
            outInfo.removedPackage = packageName;
        }
        removePackageLI(p, true);
        synchronized (this.mPackages) {
            deletedPs = (PackageSetting) this.mSettings.mPackages.get(packageName);
        }
        if ((flags & 1) == 0) {
            if (this.mInstaller != null) {
                int retCode = this.mInstaller.remove(packageName);
                if (retCode < 0) {
                    Log.w(TAG, "Couldn't remove app data or cache directory for package: " + packageName + ", retcode=" + retCode);
                }
            } else {
                PackageParser.Package pkg = this.mPackages.get(packageName);
                File dataDir = new File(pkg.applicationInfo.dataDir);
                dataDir.delete();
            }
            synchronized (this.mPackages) {
                if (outInfo != null) {
                    outInfo.removedUid = this.mSettings.removePackageLP(packageName);
                }
            }
        }
        synchronized (this.mPackages) {
            if (deletedPs != null) {
                if (deletedPs.sharedUser != null) {
                    this.mSettings.updateSharedUserPermsLP(deletedPs, this.mGlobalGids);
                }
            }
            this.mSettings.writeLP();
        }
    }

    private boolean deleteSystemPackageLI(PackageParser.Package p, int flags, PackageRemovedInfo outInfo) {
        PackageSetting ps;
        ApplicationInfo applicationInfo = p.applicationInfo;
        if (applicationInfo == null) {
            Log.w(TAG, "Package " + p.packageName + " has no applicationInfo.");
            return false;
        }
        synchronized (this.mPackages) {
            ps = this.mSettings.getDisabledSystemPkg(p.packageName);
        }
        if (ps == null) {
            Log.w(TAG, "Attempt to delete system package " + p.packageName);
            return false;
        }
        Log.i(TAG, "Deleting system pkg from data partition");
        outInfo.isRemovedPackageSystemUpdate = true;
        boolean deleteCodeAndResources = false;
        if (ps.versionCode < p.mVersionCode) {
            deleteCodeAndResources = true;
            if ((flags & 1) == 0) {
                flags &= -2;
            }
        } else if ((flags & 1) == 0) {
            flags |= 1;
        }
        boolean ret = deleteInstalledPackageLI(p, deleteCodeAndResources, flags, outInfo);
        if (!ret) {
            return false;
        }
        synchronized (this.mPackages) {
            this.mSettings.enableSystemPackageLP(p.packageName);
        }
        PackageParser.Package newPkg = scanPackageLI(ps.codePath, ps.codePath, ps.resourcePath, 5, 1);
        if (newPkg == null) {
            Log.w(TAG, "Failed to restore system package:" + p.packageName + " with error:" + this.mLastScanError);
            return false;
        }
        synchronized (this.mPackages) {
            grantPermissionsLP(newPkg, true);
            this.mSettings.writeLP();
        }
        return true;
    }

    private void deletePackageResourcesLI(String packageName, String sourceDir, String publicSourceDir) {
        int retCode;
        File sourceFile = new File(sourceDir);
        if (!sourceFile.exists()) {
            Log.w(TAG, "Package source " + sourceDir + " does not exist.");
        }
        sourceFile.delete();
        File publicSourceFile = new File(publicSourceDir);
        if (publicSourceFile.exists()) {
            publicSourceFile.delete();
        }
        if (this.mInstaller == null || (retCode = this.mInstaller.rmdex(sourceFile.toString())) >= 0) {
            return;
        }
        Log.w(TAG, "Couldn't remove dex file for package: " + packageName + " at location " + sourceFile.toString() + ", retcode=" + retCode);
    }

    private boolean deleteInstalledPackageLI(PackageParser.Package p, boolean deleteCodeAndResources, int flags, PackageRemovedInfo outInfo) {
        ApplicationInfo applicationInfo = p.applicationInfo;
        if (applicationInfo == null) {
            Log.w(TAG, "Package " + p.packageName + " has no applicationInfo.");
            return false;
        }
        if (outInfo != null) {
            outInfo.uid = applicationInfo.uid;
        }
        removePackageDataLI(p, outInfo, flags);
        if (deleteCodeAndResources) {
            deletePackageResourcesLI(applicationInfo.packageName, applicationInfo.sourceDir, applicationInfo.publicSourceDir);
        }
        return true;
    }

    private boolean deletePackageLI(String packageName, boolean deleteCodeAndResources, int flags, PackageRemovedInfo outInfo) {
        if (packageName == null) {
            Log.w(TAG, "Attempt to delete null packageName.");
            return false;
        }
        boolean dataOnly = false;
        synchronized (this.mPackages) {
            PackageParser.Package p = this.mPackages.get(packageName);
            if (p == null) {
                dataOnly = true;
                PackageSetting ps = (PackageSetting) this.mSettings.mPackages.get(packageName);
                if (ps == null) {
                    Log.w(TAG, "Package named '" + packageName + "' doesn't exist.");
                    return false;
                }
                p = ps.pkg;
            }
            if (p == null) {
                Log.w(TAG, "Package named '" + packageName + "' doesn't exist.");
                return false;
            }
            if (dataOnly) {
                removePackageDataLI(p, outInfo, flags);
                return true;
            }
            if (p.applicationInfo == null) {
                Log.w(TAG, "Package " + p.packageName + " has no applicationInfo.");
                return false;
            }
            if ((p.applicationInfo.flags & 1) != 0) {
                Log.i(TAG, "Removing system package:" + p.packageName);
                return deleteSystemPackageLI(p, flags, outInfo);
            }
            Log.i(TAG, "Removing non-system package:" + p.packageName);
            return deleteInstalledPackageLI(p, deleteCodeAndResources, flags, outInfo);
        }
    }

    public void clearApplicationUserData(final String packageName, final IPackageDataObserver observer) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.CLEAR_APP_USER_DATA", null);
        this.mHandler.post(new Runnable() { // from class: com.android.server.PackageManagerService.8
            @Override // java.lang.Runnable
            public void run() {
                boolean succeeded;
                DeviceStorageMonitorService dsm;
                PackageManagerService.this.mHandler.removeCallbacks(this);
                synchronized (PackageManagerService.this.mInstallLock) {
                    succeeded = PackageManagerService.this.clearApplicationUserDataLI(packageName);
                }
                if (succeeded && (dsm = (DeviceStorageMonitorService) ServiceManager.getService("devicestoragemonitor")) != null) {
                    dsm.updateMemory();
                }
                if (observer != null) {
                    try {
                        observer.onRemoveCompleted(packageName, succeeded);
                    } catch (RemoteException e) {
                        Log.i(PackageManagerService.TAG, "Observer no longer exists.");
                    }
                }
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean clearApplicationUserDataLI(String packageName) {
        if (packageName == null) {
            Log.w(TAG, "Attempt to delete null packageName.");
            return false;
        }
        boolean dataOnly = false;
        synchronized (this.mPackages) {
            PackageParser.Package p = this.mPackages.get(packageName);
            if (p == null) {
                dataOnly = true;
                PackageSetting ps = (PackageSetting) this.mSettings.mPackages.get(packageName);
                if (ps == null || ps.pkg == null) {
                    Log.w(TAG, "Package named '" + packageName + "' doesn't exist.");
                    return false;
                }
                p = ps.pkg;
            }
            if (!dataOnly) {
                if (p == null) {
                    Log.w(TAG, "Package named '" + packageName + "' doesn't exist.");
                    return false;
                }
                ApplicationInfo applicationInfo = p.applicationInfo;
                if (applicationInfo == null) {
                    Log.w(TAG, "Package " + packageName + " has no applicationInfo.");
                    return false;
                }
            }
            if (this.mInstaller != null) {
                int retCode = this.mInstaller.clearUserData(packageName);
                if (retCode < 0) {
                    Log.w(TAG, "Couldn't remove cache files for package: " + packageName);
                    return false;
                }
            }
            return true;
        }
    }

    public void deleteApplicationCacheFiles(final String packageName, final IPackageDataObserver observer) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.DELETE_CACHE_FILES", null);
        this.mHandler.post(new Runnable() { // from class: com.android.server.PackageManagerService.9
            @Override // java.lang.Runnable
            public void run() {
                boolean succeded;
                PackageManagerService.this.mHandler.removeCallbacks(this);
                synchronized (PackageManagerService.this.mInstallLock) {
                    succeded = PackageManagerService.this.deleteApplicationCacheFilesLI(packageName);
                }
                if (observer != null) {
                    try {
                        observer.onRemoveCompleted(packageName, succeded);
                    } catch (RemoteException e) {
                        Log.i(PackageManagerService.TAG, "Observer no longer exists.");
                    }
                }
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean deleteApplicationCacheFilesLI(String packageName) {
        PackageParser.Package p;
        if (packageName == null) {
            Log.w(TAG, "Attempt to delete null packageName.");
            return false;
        }
        synchronized (this.mPackages) {
            p = this.mPackages.get(packageName);
        }
        if (p == null) {
            Log.w(TAG, "Package named '" + packageName + "' doesn't exist.");
            return false;
        }
        ApplicationInfo applicationInfo = p.applicationInfo;
        if (applicationInfo == null) {
            Log.w(TAG, "Package " + packageName + " has no applicationInfo.");
            return false;
        }
        if (this.mInstaller != null) {
            int retCode = this.mInstaller.deleteCacheFiles(packageName);
            if (retCode < 0) {
                Log.w(TAG, "Couldn't remove cache files for package: " + packageName);
                return false;
            }
        }
        return true;
    }

    public void getPackageSizeInfo(final String packageName, final IPackageStatsObserver observer) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.GET_PACKAGE_SIZE", null);
        this.mHandler.post(new Runnable() { // from class: com.android.server.PackageManagerService.10
            @Override // java.lang.Runnable
            public void run() {
                boolean succeded;
                PackageManagerService.this.mHandler.removeCallbacks(this);
                PackageStats lStats = new PackageStats(packageName);
                synchronized (PackageManagerService.this.mInstallLock) {
                    succeded = PackageManagerService.this.getPackageSizeInfoLI(packageName, lStats);
                }
                if (observer != null) {
                    try {
                        observer.onGetStatsCompleted(lStats, succeded);
                    } catch (RemoteException e) {
                        Log.i(PackageManagerService.TAG, "Observer no longer exists.");
                    }
                }
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean getPackageSizeInfoLI(String packageName, PackageStats pStats) {
        if (packageName == null) {
            Log.w(TAG, "Attempt to get size of null packageName.");
            return false;
        }
        boolean dataOnly = false;
        synchronized (this.mPackages) {
            PackageParser.Package p = this.mPackages.get(packageName);
            if (p == null) {
                dataOnly = true;
                PackageSetting ps = (PackageSetting) this.mSettings.mPackages.get(packageName);
                if (ps == null || ps.pkg == null) {
                    Log.w(TAG, "Package named '" + packageName + "' doesn't exist.");
                    return false;
                }
                p = ps.pkg;
            }
            String publicSrcDir = null;
            if (!dataOnly) {
                ApplicationInfo applicationInfo = p.applicationInfo;
                if (applicationInfo == null) {
                    Log.w(TAG, "Package " + packageName + " has no applicationInfo.");
                    return false;
                }
                publicSrcDir = isForwardLocked(p) ? applicationInfo.publicSourceDir : null;
            }
            if (this.mInstaller == null) {
                return true;
            }
            int res = this.mInstaller.getSizeInfo(packageName, p.mPath, publicSrcDir, pStats);
            return res >= 0;
        }
    }

    public void addPackageToPreferred(String packageName) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.SET_PREFERRED_APPLICATIONS", null);
        synchronized (this.mPackages) {
            PackageParser.Package p = this.mPackages.get(packageName);
            if (p != null) {
                PackageSetting ps = (PackageSetting) p.mExtras;
                if (ps != null) {
                    this.mSettings.mPreferredPackages.remove(ps);
                    this.mSettings.mPreferredPackages.add(0, ps);
                    updatePreferredIndicesLP();
                    this.mSettings.writeLP();
                }
            }
        }
    }

    public void removePackageFromPreferred(String packageName) {
        PackageSetting ps;
        this.mContext.enforceCallingOrSelfPermission("android.permission.SET_PREFERRED_APPLICATIONS", null);
        synchronized (this.mPackages) {
            PackageParser.Package p = this.mPackages.get(packageName);
            if (p != null) {
                if (p.mPreferredOrder > 0 && (ps = (PackageSetting) p.mExtras) != null) {
                    this.mSettings.mPreferredPackages.remove(ps);
                    p.mPreferredOrder = 0;
                    updatePreferredIndicesLP();
                    this.mSettings.writeLP();
                }
            }
        }
    }

    private void updatePreferredIndicesLP() {
        ArrayList<PackageSetting> pkgs = this.mSettings.mPreferredPackages;
        int N = pkgs.size();
        for (int i = 0; i < N; i++) {
            pkgs.get(i).pkg.mPreferredOrder = N - i;
        }
    }

    public List<PackageInfo> getPreferredPackages(int flags) {
        ArrayList<PackageInfo> res;
        synchronized (this.mPackages) {
            res = new ArrayList<>();
            ArrayList<PackageSetting> pref = this.mSettings.mPreferredPackages;
            int N = pref.size();
            for (int i = 0; i < N; i++) {
                res.add(generatePackageInfo(pref.get(i).pkg, flags));
            }
        }
        return res;
    }

    public void addPreferredActivity(IntentFilter filter, int match, ComponentName[] set, ComponentName activity) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.SET_PREFERRED_APPLICATIONS", null);
        synchronized (this.mPackages) {
            Log.i(TAG, "Adding preferred activity " + activity + ":");
            filter.dump(new LogPrinter(4, TAG), "  ");
            this.mSettings.mPreferredActivities.addFilter(new PreferredActivity(filter, match, set, activity));
            this.mSettings.writeLP();
        }
    }

    public void replacePreferredActivity(IntentFilter filter, int match, ComponentName[] set, ComponentName activity) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.SET_PREFERRED_APPLICATIONS", null);
        if (filter.countActions() != 1) {
            throw new IllegalArgumentException("replacePreferredActivity expects filter to have only 1 action.");
        }
        if (filter.countCategories() != 1) {
            throw new IllegalArgumentException("replacePreferredActivity expects filter to have only 1 category.");
        }
        if (filter.countDataAuthorities() != 0 || filter.countDataPaths() != 0 || filter.countDataSchemes() != 0 || filter.countDataTypes() != 0) {
            throw new IllegalArgumentException("replacePreferredActivity expects filter to have no data authorities, paths, schemes or types.");
        }
        synchronized (this.mPackages) {
            Iterator<PreferredActivity> it = this.mSettings.mPreferredActivities.filterIterator();
            String action = filter.getAction(0);
            String category = filter.getCategory(0);
            while (it.hasNext()) {
                PreferredActivity pa = it.next();
                if (pa.getAction(0).equals(action) && pa.getCategory(0).equals(category)) {
                    it.remove();
                    Log.i(TAG, "Removed preferred activity " + pa.mActivity + ":");
                    filter.dump(new LogPrinter(4, TAG), "  ");
                }
            }
            addPreferredActivity(filter, match, set, activity);
        }
    }

    public void clearPackagePreferredActivities(String packageName) {
        this.mContext.enforceCallingOrSelfPermission("android.permission.SET_PREFERRED_APPLICATIONS", null);
        synchronized (this.mPackages) {
            if (clearPackagePreferredActivitiesLP(packageName)) {
                this.mSettings.writeLP();
            }
        }
    }

    boolean clearPackagePreferredActivitiesLP(String packageName) {
        boolean changed = false;
        Iterator<PreferredActivity> it = this.mSettings.mPreferredActivities.filterIterator();
        while (it.hasNext()) {
            PreferredActivity pa = it.next();
            if (pa.mActivity.getPackageName().equals(packageName)) {
                it.remove();
                changed = true;
            }
        }
        return changed;
    }

    public int getPreferredActivities(List<IntentFilter> outFilters, List<ComponentName> outActivities, String packageName) {
        synchronized (this.mPackages) {
            Iterator<PreferredActivity> it = this.mSettings.mPreferredActivities.filterIterator();
            while (it.hasNext()) {
                PreferredActivity pa = it.next();
                if (packageName == null || pa.mActivity.getPackageName().equals(packageName)) {
                    if (outFilters != null) {
                        outFilters.add(new IntentFilter(pa));
                    }
                    if (outActivities != null) {
                        outActivities.add(pa.mActivity);
                    }
                }
            }
        }
        return 0;
    }

    public void setApplicationEnabledSetting(String appPackageName, int newState, int flags) {
        setEnabledSetting(appPackageName, null, newState, flags);
    }

    public void setComponentEnabledSetting(ComponentName componentName, int newState, int flags) {
        setEnabledSetting(componentName.getPackageName(), componentName.getClassName(), newState, flags);
    }

    private void setEnabledSetting(String packageNameStr, String classNameStr, int newState, int flags) {
        int packageUid;
        if (newState != 0 && newState != 1 && newState != 2) {
            throw new IllegalArgumentException("Invalid new component state: " + newState);
        }
        int uid = Binder.getCallingUid();
        int permission = this.mContext.checkCallingPermission("android.permission.CHANGE_COMPONENT_ENABLED_STATE");
        boolean allowedByPermission = permission == 0;
        synchronized (this.mPackages) {
            PackageSetting pkgSetting = (PackageSetting) this.mSettings.mPackages.get(packageNameStr);
            if (pkgSetting == null) {
                if (classNameStr == null) {
                    throw new IllegalArgumentException("Unknown package: " + packageNameStr);
                }
                throw new IllegalArgumentException("Unknown component: " + packageNameStr + "/" + classNameStr);
            }
            if (!allowedByPermission && uid != pkgSetting.userId) {
                throw new SecurityException("Permission Denial: attempt to change component state from pid=" + Binder.getCallingPid() + ", uid=" + uid + ", package uid=" + pkgSetting.userId);
            }
            packageUid = pkgSetting.userId;
            if (classNameStr == null) {
                pkgSetting.enabled = newState;
            } else {
                switch (newState) {
                    case 0:
                        pkgSetting.restoreComponentLP(classNameStr);
                        break;
                    case 1:
                        pkgSetting.enableComponentLP(classNameStr);
                        break;
                    case 2:
                        pkgSetting.disableComponentLP(classNameStr);
                        break;
                    default:
                        Log.e(TAG, "Invalid new component state: " + newState);
                        break;
                }
            }
            this.mSettings.writeLP();
        }
        long callingId = Binder.clearCallingIdentity();
        try {
            Bundle extras = new Bundle(2);
            extras.putBoolean("android.intent.extra.DONT_KILL_APP", (flags & 1) != 0);
            extras.putInt("android.intent.extra.UID", packageUid);
            sendPackageBroadcast("android.intent.action.PACKAGE_CHANGED", packageNameStr, extras);
        } finally {
            Binder.restoreCallingIdentity(callingId);
        }
    }

    public String getInstallerPackageName(String packageName) {
        String str;
        synchronized (this.mPackages) {
            PackageSetting pkg = (PackageSetting) this.mSettings.mPackages.get(packageName);
            if (pkg == null) {
                throw new IllegalArgumentException("Unknown package: " + packageName);
            }
            str = pkg.installerPackageName;
        }
        return str;
    }

    public int getApplicationEnabledSetting(String appPackageName) {
        int i;
        synchronized (this.mPackages) {
            PackageSetting pkg = (PackageSetting) this.mSettings.mPackages.get(appPackageName);
            if (pkg == null) {
                throw new IllegalArgumentException("Unknown package: " + appPackageName);
            }
            i = pkg.enabled;
        }
        return i;
    }

    public int getComponentEnabledSetting(ComponentName componentName) {
        int currentEnabledStateLP;
        synchronized (this.mPackages) {
            String packageNameStr = componentName.getPackageName();
            PackageSetting pkg = (PackageSetting) this.mSettings.mPackages.get(packageNameStr);
            if (pkg == null) {
                throw new IllegalArgumentException("Unknown component: " + componentName);
            }
            String classNameStr = componentName.getClassName();
            currentEnabledStateLP = pkg.currentEnabledStateLP(classNameStr);
        }
        return currentEnabledStateLP;
    }

    public void enterSafeMode() {
        if (!this.mSystemReady) {
            this.mSafeMode = true;
        }
    }

    public void systemReady() {
        this.mSystemReady = true;
        boolean compatibilityModeEnabled = Settings.System.getInt(this.mContext.getContentResolver(), "compatibility_mode", 1) == 1;
        PackageParser.setCompatibilityModeEnabled(compatibilityModeEnabled);
    }

    public boolean isSafeMode() {
        return this.mSafeMode;
    }

    public boolean hasSystemUidErrors() {
        return this.mHasSystemUidErrors;
    }

    static String arrayToString(int[] array) {
        StringBuffer buf = new StringBuffer(128);
        buf.append('[');
        if (array != null) {
            for (int i = 0; i < array.length; i++) {
                if (i > 0) {
                    buf.append(", ");
                }
                buf.append(array[i]);
            }
        }
        buf.append(']');
        return buf.toString();
    }

    protected void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.DUMP") != 0) {
            pw.println("Permission Denial: can't dump ActivityManager from from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid() + " without permission android.permission.DUMP");
            return;
        }
        synchronized (this.mPackages) {
            pw.println("Activity Resolver Table:");
            this.mActivities.dump(pw, "  ");
            pw.println(" ");
            pw.println("Receiver Resolver Table:");
            this.mReceivers.dump(pw, "  ");
            pw.println(" ");
            pw.println("Service Resolver Table:");
            this.mServices.dump(pw, "  ");
            pw.println(" ");
            pw.println("Preferred Activities:");
            this.mSettings.mPreferredActivities.dump(pw, "  ");
            pw.println(" ");
            pw.println("Preferred Packages:");
            Iterator i$ = this.mSettings.mPreferredPackages.iterator();
            while (i$.hasNext()) {
                PackageSetting ps = (PackageSetting) i$.next();
                pw.print("  ");
                pw.println(ps.name);
            }
            pw.println(" ");
            pw.println("Permissions:");
            for (BasePermission p : this.mSettings.mPermissions.values()) {
                pw.print("  Permission [");
                pw.print(p.name);
                pw.print("] (");
                pw.print(Integer.toHexString(System.identityHashCode(p)));
                pw.println("):");
                pw.print("    sourcePackage=");
                pw.println(p.sourcePackage);
                pw.print("    uid=");
                pw.print(p.uid);
                pw.print(" gids=");
                pw.print(arrayToString(p.gids));
                pw.print(" type=");
                pw.println(p.type);
            }
            pw.println(" ");
            pw.println("Packages:");
            for (PackageSetting ps2 : this.mSettings.mPackages.values()) {
                pw.print("  Package [");
                pw.print(ps2.name);
                pw.print("] (");
                pw.print(Integer.toHexString(System.identityHashCode(ps2)));
                pw.println("):");
                pw.print("    userId=");
                pw.print(ps2.userId);
                pw.print(" gids=");
                pw.println(arrayToString(ps2.gids));
                pw.print("    sharedUser=");
                pw.println(ps2.sharedUser);
                pw.print("    pkg=");
                pw.println(ps2.pkg);
                pw.print("    codePath=");
                pw.println(ps2.codePathString);
                pw.print("    resourcePath=");
                pw.println(ps2.resourcePathString);
                if (ps2.pkg != null) {
                    pw.print("    dataDir=");
                    pw.println(ps2.pkg.applicationInfo.dataDir);
                    pw.print("    targetSdk=");
                    pw.println(ps2.pkg.applicationInfo.targetSdkVersion);
                    pw.print("    supportsScreens=[");
                    boolean first = true;
                    if ((ps2.pkg.applicationInfo.flags & 1024) != 0) {
                        if (1 == 0) {
                            pw.print(", ");
                        }
                        first = false;
                        pw.print("medium");
                    }
                    if ((ps2.pkg.applicationInfo.flags & 2048) != 0) {
                        if (!first) {
                            pw.print(", ");
                        }
                        first = false;
                        pw.print("large");
                    }
                    if ((ps2.pkg.applicationInfo.flags & 512) != 0) {
                        if (!first) {
                            pw.print(", ");
                        }
                        first = false;
                        pw.print("small");
                    }
                    if ((ps2.pkg.applicationInfo.flags & 4096) != 0) {
                        if (!first) {
                            pw.print(", ");
                        }
                        first = false;
                        pw.print("resizeable");
                    }
                    if ((ps2.pkg.applicationInfo.flags & 8192) != 0) {
                        if (!first) {
                            pw.print(", ");
                        }
                        pw.print("anyDensity");
                    }
                }
                pw.println("]");
                pw.print("    timeStamp=");
                pw.println(ps2.getTimeStampStr());
                pw.print("    signatures=");
                pw.println(ps2.signatures);
                pw.print("    permissionsFixed=");
                pw.print(ps2.permissionsFixed);
                pw.print(" pkgFlags=0x");
                pw.print(Integer.toHexString(ps2.pkgFlags));
                pw.print(" installStatus=");
                pw.print(ps2.installStatus);
                pw.print(" enabled=");
                pw.println(ps2.enabled);
                if (ps2.disabledComponents.size() > 0) {
                    pw.println("    disabledComponents:");
                    Iterator i$2 = ps2.disabledComponents.iterator();
                    while (i$2.hasNext()) {
                        String s = i$2.next();
                        pw.print("      ");
                        pw.println(s);
                    }
                }
                if (ps2.enabledComponents.size() > 0) {
                    pw.println("    enabledComponents:");
                    Iterator i$3 = ps2.enabledComponents.iterator();
                    while (i$3.hasNext()) {
                        String s2 = i$3.next();
                        pw.print("      ");
                        pw.println(s2);
                    }
                }
                if (ps2.grantedPermissions.size() > 0) {
                    pw.println("    grantedPermissions:");
                    Iterator i$4 = ps2.grantedPermissions.iterator();
                    while (i$4.hasNext()) {
                        String s3 = i$4.next();
                        pw.print("      ");
                        pw.println(s3);
                    }
                }
                if (ps2.loadedPermissions.size() > 0) {
                    pw.println("    loadedPermissions:");
                    Iterator i$5 = ps2.loadedPermissions.iterator();
                    while (i$5.hasNext()) {
                        String s4 = i$5.next();
                        pw.print("      ");
                        pw.println(s4);
                    }
                }
            }
            pw.println(" ");
            pw.println("Shared Users:");
            for (SharedUserSetting su : this.mSettings.mSharedUsers.values()) {
                pw.print("  SharedUser [");
                pw.print(su.name);
                pw.print("] (");
                pw.print(Integer.toHexString(System.identityHashCode(su)));
                pw.println("):");
                pw.print("    userId=");
                pw.print(su.userId);
                pw.print(" gids=");
                pw.println(arrayToString(su.gids));
                pw.println("    grantedPermissions:");
                Iterator i$6 = su.grantedPermissions.iterator();
                while (i$6.hasNext()) {
                    String s5 = i$6.next();
                    pw.print("      ");
                    pw.println(s5);
                }
                pw.println("    loadedPermissions:");
                Iterator i$7 = su.loadedPermissions.iterator();
                while (i$7.hasNext()) {
                    String s6 = i$7.next();
                    pw.print("      ");
                    pw.println(s6);
                }
            }
            pw.println(" ");
            pw.println("Settings parse messages:");
            pw.println(this.mSettings.mReadMessages.toString());
        }
    }

    static final class BasePermission {
        static final int TYPE_BUILTIN = 1;
        static final int TYPE_DYNAMIC = 2;
        static final int TYPE_NORMAL = 0;
        int[] gids;
        final String name;
        PermissionInfo pendingInfo;
        PackageParser.Permission perm;
        final String sourcePackage;
        final int type;
        int uid;

        BasePermission(String _name, String _sourcePackage, int _type) {
            this.name = _name;
            this.sourcePackage = _sourcePackage;
            this.type = _type;
        }
    }

    static class PackageSignatures {
        private Signature[] mSignatures;

        PackageSignatures(Signature[] sigs) {
            assignSignatures(sigs);
        }

        PackageSignatures() {
        }

        void writeXml(XmlSerializer serializer, String tagName, ArrayList<Signature> pastSignatures) throws IOException {
            if (this.mSignatures != null) {
                serializer.startTag(null, tagName);
                serializer.attribute(null, "count", Integer.toString(this.mSignatures.length));
                for (int i = 0; i < this.mSignatures.length; i++) {
                    serializer.startTag(null, "cert");
                    Signature sig = this.mSignatures[i];
                    int sigHash = sig.hashCode();
                    int numPast = pastSignatures.size();
                    int j = 0;
                    while (true) {
                        if (j >= numPast) {
                            break;
                        }
                        Signature pastSig = pastSignatures.get(j);
                        if (pastSig.hashCode() == sigHash && pastSig.equals(sig)) {
                            serializer.attribute(null, "index", Integer.toString(j));
                            break;
                        }
                        j++;
                    }
                    if (j >= numPast) {
                        pastSignatures.add(sig);
                        serializer.attribute(null, "index", Integer.toString(numPast));
                        serializer.attribute(null, "key", sig.toCharsString());
                    }
                    serializer.endTag(null, "cert");
                }
                serializer.endTag(null, tagName);
            }
        }

        void readXml(XmlPullParser parser, ArrayList<Signature> pastSignatures) throws IOException, XmlPullParserException {
            String countStr = parser.getAttributeValue(null, "count");
            if (countStr == null) {
                PackageManagerService.reportSettingsProblem(5, "Error in package manager settings: <signatures> has no count at " + parser.getPositionDescription());
                XmlUtils.skipCurrentTag(parser);
            }
            int count = Integer.parseInt(countStr);
            this.mSignatures = new Signature[count];
            int pos = 0;
            int outerDepth = parser.getDepth();
            while (true) {
                int type = parser.next();
                if (type == 1 || (type == 3 && parser.getDepth() <= outerDepth)) {
                    break;
                }
                if (type != 3 && type != 4) {
                    String tagName = parser.getName();
                    if (!tagName.equals("cert")) {
                        PackageManagerService.reportSettingsProblem(5, "Unknown element under <cert>: " + parser.getName());
                    } else if (pos >= count) {
                        PackageManagerService.reportSettingsProblem(5, "Error in package manager settings: too many <cert> tags, expected " + count + " at " + parser.getPositionDescription());
                    } else {
                        String index = parser.getAttributeValue(null, "index");
                        if (index == null) {
                            PackageManagerService.reportSettingsProblem(5, "Error in package manager settings: <cert> has no index at " + parser.getPositionDescription());
                        } else {
                            try {
                                int idx = Integer.parseInt(index);
                                String key = parser.getAttributeValue(null, "key");
                                if (key == null) {
                                    if (idx < 0 || idx >= pastSignatures.size()) {
                                        PackageManagerService.reportSettingsProblem(5, "Error in package manager settings: <cert> index " + index + " is out of bounds at " + parser.getPositionDescription());
                                    } else if (pastSignatures.get(idx) == null) {
                                        PackageManagerService.reportSettingsProblem(5, "Error in package manager settings: <cert> index " + index + " is not defined at " + parser.getPositionDescription());
                                    } else {
                                        this.mSignatures[pos] = pastSignatures.get(idx);
                                        pos++;
                                    }
                                } else {
                                    while (pastSignatures.size() <= idx) {
                                        pastSignatures.add(null);
                                    }
                                    Signature sig = new Signature(key);
                                    pastSignatures.set(idx, sig);
                                    this.mSignatures[pos] = sig;
                                    pos++;
                                }
                            } catch (NumberFormatException e) {
                                PackageManagerService.reportSettingsProblem(5, "Error in package manager settings: <cert> index " + index + " is not a number at " + parser.getPositionDescription());
                            }
                        }
                    }
                    XmlUtils.skipCurrentTag(parser);
                }
            }
            if (pos < count) {
                Signature[] newSigs = new Signature[pos];
                System.arraycopy(this.mSignatures, 0, newSigs, 0, pos);
                this.mSignatures = newSigs;
            }
        }

        boolean updateSignatures(Signature[] sigs, boolean update) {
            if (this.mSignatures == null) {
                if (update) {
                    assignSignatures(sigs);
                }
                return true;
            }
            if (sigs == null) {
                return false;
            }
            for (Signature sig : sigs) {
                for (int j = 0; j < this.mSignatures.length; j++) {
                    if (this.mSignatures[j].equals(sig)) {
                        if (update) {
                            assignSignatures(sigs);
                        }
                        return true;
                    }
                }
            }
            return false;
        }

        boolean mergeSignatures(Signature[] sigs, boolean update) {
            if (this.mSignatures == null) {
                if (update) {
                    assignSignatures(sigs);
                }
                return true;
            }
            if (sigs == null) {
                return false;
            }
            Signature[] added = null;
            int addedCount = 0;
            boolean haveMatch = false;
            for (int i = 0; i < sigs.length; i++) {
                Signature sig = sigs[i];
                boolean found = false;
                int j = 0;
                while (true) {
                    if (j >= this.mSignatures.length) {
                        break;
                    }
                    if (!this.mSignatures[j].equals(sig)) {
                        j++;
                    } else {
                        found = true;
                        haveMatch = true;
                        break;
                    }
                }
                if (!found) {
                    if (added == null) {
                        added = new Signature[sigs.length];
                    }
                    added[i] = sig;
                    addedCount++;
                }
            }
            if (!haveMatch) {
                return false;
            }
            if (added == null) {
                return true;
            }
            if (update) {
                Signature[] total = new Signature[this.mSignatures.length + addedCount];
                System.arraycopy(this.mSignatures, 0, total, 0, this.mSignatures.length);
                int j2 = this.mSignatures.length;
                for (int i2 = 0; i2 < added.length; i2++) {
                    if (added[i2] != null) {
                        total[j2] = added[i2];
                        j2++;
                    }
                }
                this.mSignatures = total;
            }
            return true;
        }

        private void assignSignatures(Signature[] sigs) {
            if (sigs == null) {
                this.mSignatures = null;
                return;
            }
            this.mSignatures = new Signature[sigs.length];
            for (int i = 0; i < sigs.length; i++) {
                this.mSignatures[i] = sigs[i];
            }
        }

        public String toString() {
            StringBuffer buf = new StringBuffer(128);
            buf.append("PackageSignatures{");
            buf.append(Integer.toHexString(System.identityHashCode(this)));
            buf.append(" [");
            if (this.mSignatures != null) {
                for (int i = 0; i < this.mSignatures.length; i++) {
                    if (i > 0) {
                        buf.append(", ");
                    }
                    buf.append(Integer.toHexString(System.identityHashCode(this.mSignatures[i])));
                }
            }
            buf.append("]}");
            return buf.toString();
        }
    }

    static class PreferredActivity extends IntentFilter {
        final ComponentName mActivity;
        final int mMatch;
        String mParseError;
        final String[] mSetClasses;
        final String[] mSetComponents;
        final String[] mSetPackages;
        final String mShortActivity;

        PreferredActivity(IntentFilter filter, int match, ComponentName[] set, ComponentName activity) {
            super(filter);
            this.mMatch = 268369920 & match;
            this.mActivity = activity;
            this.mShortActivity = activity.flattenToShortString();
            this.mParseError = null;
            if (set != null) {
                int N = set.length;
                String[] myPackages = new String[N];
                String[] myClasses = new String[N];
                String[] myComponents = new String[N];
                for (int i = 0; i < N; i++) {
                    ComponentName cn = set[i];
                    if (cn == null) {
                        this.mSetPackages = null;
                        this.mSetClasses = null;
                        this.mSetComponents = null;
                        return;
                    } else {
                        myPackages[i] = cn.getPackageName().intern();
                        myClasses[i] = cn.getClassName().intern();
                        myComponents[i] = cn.flattenToShortString().intern();
                    }
                }
                this.mSetPackages = myPackages;
                this.mSetClasses = myClasses;
                this.mSetComponents = myComponents;
                return;
            }
            this.mSetPackages = null;
            this.mSetClasses = null;
            this.mSetComponents = null;
        }

        PreferredActivity(XmlPullParser parser) throws XmlPullParserException, IOException {
            this.mShortActivity = parser.getAttributeValue(null, "name");
            this.mActivity = ComponentName.unflattenFromString(this.mShortActivity);
            if (this.mActivity == null) {
                this.mParseError = "Bad activity name " + this.mShortActivity;
            }
            String matchStr = parser.getAttributeValue(null, "match");
            this.mMatch = matchStr != null ? Integer.parseInt(matchStr, 16) : 0;
            String setCountStr = parser.getAttributeValue(null, "set");
            int setCount = setCountStr != null ? Integer.parseInt(setCountStr) : 0;
            String[] myPackages = setCount > 0 ? new String[setCount] : null;
            String[] myClasses = setCount > 0 ? new String[setCount] : null;
            String[] myComponents = setCount > 0 ? new String[setCount] : null;
            int setPos = 0;
            int outerDepth = parser.getDepth();
            while (true) {
                int type = parser.next();
                if (type == 1 || (type == 3 && parser.getDepth() <= outerDepth)) {
                    break;
                }
                if (type != 3 && type != 4) {
                    String tagName = parser.getName();
                    if (tagName.equals("set")) {
                        String name = parser.getAttributeValue(null, "name");
                        if (name == null) {
                            if (this.mParseError == null) {
                                this.mParseError = "No name in set tag in preferred activity " + this.mShortActivity;
                            }
                        } else if (setPos >= setCount) {
                            if (this.mParseError == null) {
                                this.mParseError = "Too many set tags in preferred activity " + this.mShortActivity;
                            }
                        } else {
                            ComponentName cn = ComponentName.unflattenFromString(name);
                            if (cn == null) {
                                if (this.mParseError == null) {
                                    this.mParseError = "Bad set name " + name + " in preferred activity " + this.mShortActivity;
                                }
                            } else {
                                myPackages[setPos] = cn.getPackageName();
                                myClasses[setPos] = cn.getClassName();
                                myComponents[setPos] = name;
                                setPos++;
                            }
                        }
                        XmlUtils.skipCurrentTag(parser);
                    } else if (!tagName.equals("filter")) {
                        PackageManagerService.reportSettingsProblem(5, "Unknown element under <preferred-activities>: " + parser.getName());
                        XmlUtils.skipCurrentTag(parser);
                    } else {
                        readFromXml(parser);
                    }
                }
            }
            if (setPos != setCount && this.mParseError == null) {
                this.mParseError = "Not enough set tags (expected " + setCount + " but found " + setPos + ") in " + this.mShortActivity;
            }
            this.mSetPackages = myPackages;
            this.mSetClasses = myClasses;
            this.mSetComponents = myComponents;
        }

        @Override // android.content.IntentFilter
        public void writeToXml(XmlSerializer serializer) throws IOException {
            int NS = this.mSetClasses != null ? this.mSetClasses.length : 0;
            serializer.attribute(null, "name", this.mShortActivity);
            serializer.attribute(null, "match", Integer.toHexString(this.mMatch));
            serializer.attribute(null, "set", Integer.toString(NS));
            for (int s = 0; s < NS; s++) {
                serializer.startTag(null, "set");
                serializer.attribute(null, "name", this.mSetComponents[s]);
                serializer.endTag(null, "set");
            }
            serializer.startTag(null, "filter");
            super.writeToXml(serializer);
            serializer.endTag(null, "filter");
        }

        boolean sameSet(List<ResolveInfo> query, int priority) {
            if (this.mSetPackages == null) {
                return false;
            }
            int NQ = query.size();
            int NS = this.mSetPackages.length;
            int numMatch = 0;
            for (int i = 0; i < NQ; i++) {
                ResolveInfo ri = query.get(i);
                if (ri.priority == priority) {
                    ActivityInfo ai = ri.activityInfo;
                    boolean good = false;
                    int j = 0;
                    while (true) {
                        if (j >= NS) {
                            break;
                        }
                        if (!this.mSetPackages[j].equals(ai.packageName) || !this.mSetClasses[j].equals(ai.name)) {
                            j++;
                        } else {
                            numMatch++;
                            good = true;
                            break;
                        }
                    }
                    if (!good) {
                        return false;
                    }
                }
            }
            return numMatch == NS;
        }
    }

    static class GrantedPermissions {
        int[] gids;
        HashSet<String> grantedPermissions = new HashSet<>();
        HashSet<String> loadedPermissions = new HashSet<>();
        final int pkgFlags;

        GrantedPermissions(int pkgFlags) {
            this.pkgFlags = pkgFlags & 1;
        }
    }

    static class PackageSettingBase extends GrantedPermissions {
        File codePath;
        String codePathString;
        HashSet<String> disabledComponents;
        int enabled;
        HashSet<String> enabledComponents;
        int installStatus;
        String installerPackageName;
        final String name;
        boolean permissionsFixed;
        File resourcePath;
        String resourcePathString;
        PackageSignatures signatures;
        private long timeStamp;
        private String timeStampString;
        int versionCode;

        PackageSettingBase(String name, File codePath, File resourcePath, int pVersionCode, int pkgFlags) {
            super(pkgFlags);
            this.timeStampString = "0";
            this.signatures = new PackageSignatures();
            this.disabledComponents = new HashSet<>(0);
            this.enabledComponents = new HashSet<>(0);
            this.enabled = 0;
            this.installStatus = 1;
            this.name = name;
            this.codePath = codePath;
            this.codePathString = codePath.toString();
            this.resourcePath = resourcePath;
            this.resourcePathString = resourcePath.toString();
            this.versionCode = pVersionCode;
        }

        public void setInstallerPackageName(String packageName) {
            this.installerPackageName = packageName;
        }

        String getInstallerPackageName() {
            return this.installerPackageName;
        }

        public void setInstallStatus(int newStatus) {
            this.installStatus = newStatus;
        }

        public int getInstallStatus() {
            return this.installStatus;
        }

        public void setTimeStamp(long newStamp) {
            if (newStamp != this.timeStamp) {
                this.timeStamp = newStamp;
                this.timeStampString = Long.toString(newStamp);
            }
        }

        public void setTimeStamp(long newStamp, String newStampStr) {
            this.timeStamp = newStamp;
            this.timeStampString = newStampStr;
        }

        public long getTimeStamp() {
            return this.timeStamp;
        }

        public String getTimeStampStr() {
            return this.timeStampString;
        }

        public void copyFrom(PackageSettingBase base) {
            this.grantedPermissions = base.grantedPermissions;
            this.gids = base.gids;
            this.loadedPermissions = base.loadedPermissions;
            this.timeStamp = base.timeStamp;
            this.timeStampString = base.timeStampString;
            this.signatures = base.signatures;
            this.permissionsFixed = base.permissionsFixed;
            this.disabledComponents = base.disabledComponents;
            this.enabledComponents = base.enabledComponents;
            this.enabled = base.enabled;
            this.installStatus = base.installStatus;
        }

        void enableComponentLP(String componentClassName) {
            this.disabledComponents.remove(componentClassName);
            this.enabledComponents.add(componentClassName);
        }

        void disableComponentLP(String componentClassName) {
            this.enabledComponents.remove(componentClassName);
            this.disabledComponents.add(componentClassName);
        }

        void restoreComponentLP(String componentClassName) {
            this.enabledComponents.remove(componentClassName);
            this.disabledComponents.remove(componentClassName);
        }

        int currentEnabledStateLP(String componentName) {
            if (this.enabledComponents.contains(componentName)) {
                return 1;
            }
            if (this.disabledComponents.contains(componentName)) {
                return 2;
            }
            return 0;
        }
    }

    static final class PackageSetting extends PackageSettingBase {
        PackageParser.Package pkg;
        SharedUserSetting sharedUser;
        int userId;

        PackageSetting(String name, File codePath, File resourcePath, int pVersionCode, int pkgFlags) {
            super(name, codePath, resourcePath, pVersionCode, pkgFlags);
        }

        public String toString() {
            return "PackageSetting{" + Integer.toHexString(System.identityHashCode(this)) + " " + this.name + "/" + this.userId + "}";
        }
    }

    static final class SharedUserSetting extends GrantedPermissions {
        final String name;
        final HashSet<PackageSetting> packages;
        final PackageSignatures signatures;
        int userId;

        SharedUserSetting(String _name, int _pkgFlags) {
            super(_pkgFlags);
            this.packages = new HashSet<>();
            this.signatures = new PackageSignatures();
            this.name = _name;
        }

        public String toString() {
            return "SharedUserSetting{" + Integer.toHexString(System.identityHashCode(this)) + " " + this.name + "/" + this.userId + "}";
        }
    }

    private static final class Settings {
        private final File mBackupSettingsFilename;
        private final File mSettingsFilename;
        private final HashMap<String, PackageSetting> mPackages = new HashMap<>();
        private final ArrayList<PackageSetting> mPreferredPackages = new ArrayList<>();
        final HashMap<String, PackageSetting> mDisabledSysPackages = new HashMap<>();
        private final IntentResolver<PreferredActivity, PreferredActivity> mPreferredActivities = new IntentResolver<PreferredActivity, PreferredActivity>() { // from class: com.android.server.PackageManagerService.Settings.1
            /* JADX INFO: Access modifiers changed from: protected */
            @Override // com.android.server.IntentResolver
            public void dumpFilter(PrintWriter out, String prefix, PreferredActivity filter) {
                out.print(prefix);
                out.print(Integer.toHexString(System.identityHashCode(filter)));
                out.print(' ');
                out.print(filter.mActivity.flattenToShortString());
                out.print(" match=0x");
                out.println(Integer.toHexString(filter.mMatch));
                if (filter.mSetComponents != null) {
                    out.print(prefix);
                    out.println("  Selected from:");
                    for (int i = 0; i < filter.mSetComponents.length; i++) {
                        out.print(prefix);
                        out.print("    ");
                        out.println(filter.mSetComponents[i]);
                    }
                }
            }
        };
        private final HashMap<String, SharedUserSetting> mSharedUsers = new HashMap<>();
        private final ArrayList<Object> mUserIds = new ArrayList<>();
        private final SparseArray<Object> mOtherUserIds = new SparseArray<>();
        private final ArrayList<Signature> mPastSignatures = new ArrayList<>();
        final HashMap<String, BasePermission> mPermissions = new HashMap<>();
        final HashMap<String, BasePermission> mPermissionTrees = new HashMap<>();
        private final ArrayList<String> mPendingPreferredPackages = new ArrayList<>();
        private final StringBuilder mReadMessages = new StringBuilder();
        private final ArrayList<PendingPackage> mPendingPackages = new ArrayList<>();

        private static final class PendingPackage extends PackageSettingBase {
            final int sharedId;

            PendingPackage(String name, File codePath, File resourcePath, int sharedId, int pVersionCode, int pkgFlags) {
                super(name, codePath, resourcePath, pVersionCode, pkgFlags);
                this.sharedId = sharedId;
            }
        }

        Settings() {
            File dataDir = Environment.getDataDirectory();
            File systemDir = new File(dataDir, "system");
            systemDir.mkdirs();
            FileUtils.setPermissions(systemDir.toString(), 509, -1, -1);
            this.mSettingsFilename = new File(systemDir, "packages.xml");
            this.mBackupSettingsFilename = new File(systemDir, "packages-backup.xml");
        }

        PackageSetting getPackageLP(PackageParser.Package pkg, SharedUserSetting sharedUser, File codePath, File resourcePath, int pkgFlags, boolean create, boolean add) {
            String name = pkg.packageName;
            PackageSetting p = getPackageLP(name, sharedUser, codePath, resourcePath, pkg.mVersionCode, pkgFlags, create, add);
            return p;
        }

        PackageSetting peekPackageLP(String name) {
            return this.mPackages.get(name);
        }

        void setInstallStatus(String pkgName, int status) {
            PackageSetting p = this.mPackages.get(pkgName);
            if (p != null && p.getInstallStatus() != status) {
                p.setInstallStatus(status);
            }
        }

        void setInstallerPackageName(String pkgName, String installerPkgName) {
            PackageSetting p = this.mPackages.get(pkgName);
            if (p != null) {
                p.setInstallerPackageName(installerPkgName);
            }
        }

        String getInstallerPackageName(String pkgName) {
            PackageSetting p = this.mPackages.get(pkgName);
            if (p == null) {
                return null;
            }
            return p.getInstallerPackageName();
        }

        int getInstallStatus(String pkgName) {
            PackageSetting p = this.mPackages.get(pkgName);
            if (p != null) {
                return p.getInstallStatus();
            }
            return -1;
        }

        SharedUserSetting getSharedUserLP(String name, int pkgFlags, boolean create) {
            SharedUserSetting s = this.mSharedUsers.get(name);
            if (s == null) {
                if (!create) {
                    return null;
                }
                s = new SharedUserSetting(name, pkgFlags);
                s.userId = newUserIdLP(s);
                Log.i(PackageManagerService.TAG, "New shared user " + name + ": id=" + s.userId);
                if (s.userId >= 0) {
                    this.mSharedUsers.put(name, s);
                }
            }
            return s;
        }

        int disableSystemPackageLP(String name) {
            PackageSetting p = this.mPackages.get(name);
            if (p == null) {
                Log.w(PackageManagerService.TAG, "Package:" + name + " is not an installed package");
                return -1;
            }
            PackageSetting dp = this.mDisabledSysPackages.get(name);
            if (dp == null) {
                if (p.pkg != null && p.pkg.applicationInfo != null) {
                    p.pkg.applicationInfo.flags |= 128;
                }
                this.mDisabledSysPackages.put(name, p);
            }
            return removePackageLP(name);
        }

        PackageSetting enableSystemPackageLP(String name) {
            PackageSetting p = this.mDisabledSysPackages.get(name);
            if (p == null) {
                Log.w(PackageManagerService.TAG, "Package:" + name + " is not disabled");
                return null;
            }
            if (p.pkg != null && p.pkg.applicationInfo != null) {
                p.pkg.applicationInfo.flags &= -129;
            }
            PackageSetting ret = addPackageLP(name, p.codePath, p.resourcePath, p.userId, p.versionCode, p.pkgFlags);
            this.mDisabledSysPackages.remove(name);
            return ret;
        }

        PackageSetting addPackageLP(String name, File codePath, File resourcePath, int uid, int vc, int pkgFlags) {
            PackageSetting p = this.mPackages.get(name);
            if (p != null) {
                if (p.userId == uid) {
                    return p;
                }
                PackageManagerService.reportSettingsProblem(6, "Adding duplicate package, keeping first: " + name);
                return null;
            }
            PackageSetting p2 = new PackageSetting(name, codePath, resourcePath, vc, pkgFlags);
            p2.userId = uid;
            if (!addUserIdLP(uid, p2, name)) {
                return null;
            }
            this.mPackages.put(name, p2);
            return p2;
        }

        SharedUserSetting addSharedUserLP(String name, int uid, int pkgFlags) {
            SharedUserSetting s = this.mSharedUsers.get(name);
            if (s != null) {
                if (s.userId == uid) {
                    return s;
                }
                PackageManagerService.reportSettingsProblem(6, "Adding duplicate shared user, keeping first: " + name);
                return null;
            }
            SharedUserSetting s2 = new SharedUserSetting(name, pkgFlags);
            s2.userId = uid;
            if (!addUserIdLP(uid, s2, name)) {
                return null;
            }
            this.mSharedUsers.put(name, s2);
            return s2;
        }

        private PackageSetting getPackageLP(String name, SharedUserSetting sharedUser, File codePath, File resourcePath, int vc, int pkgFlags, boolean create, boolean add) {
            PackageSetting p = this.mPackages.get(name);
            if (p != null) {
                if (!p.codePath.equals(codePath)) {
                    if (p == null || (p.pkgFlags & 1) == 0) {
                        PackageManagerService.reportSettingsProblem(5, "Package " + name + " codePath changed from " + p.codePath + " to " + codePath + "; Retaining data and using new code from " + codePath);
                    } else {
                        Log.w(PackageManagerService.TAG, "Trying to update system app code path from " + p.codePathString + " to " + codePath.toString());
                    }
                } else if (p.sharedUser != sharedUser) {
                    PackageManagerService.reportSettingsProblem(5, "Package " + name + " shared user changed from " + (p.sharedUser != null ? p.sharedUser.name : "<nothing>") + " to " + (sharedUser != null ? sharedUser.name : "<nothing>") + "; replacing with new");
                    p = null;
                }
            }
            if (p == null) {
                if (!create) {
                    return null;
                }
                p = new PackageSetting(name, codePath, resourcePath, vc, pkgFlags);
                p.setTimeStamp(codePath.lastModified());
                p.sharedUser = sharedUser;
                if (sharedUser != null) {
                    p.userId = sharedUser.userId;
                } else {
                    PackageSetting dis = this.mDisabledSysPackages.get(name);
                    if (dis != null) {
                        if (dis.signatures.mSignatures != null) {
                            p.signatures.mSignatures = (Signature[]) dis.signatures.mSignatures.clone();
                        }
                        p.userId = dis.userId;
                        p.grantedPermissions = new HashSet<>(dis.grantedPermissions);
                        p.loadedPermissions = new HashSet<>(dis.loadedPermissions);
                        p.disabledComponents = new HashSet<>(dis.disabledComponents);
                        p.enabledComponents = new HashSet<>(dis.enabledComponents);
                        addUserIdLP(p.userId, p, name);
                    } else {
                        p.userId = newUserIdLP(p);
                    }
                }
                if (p.userId < 0) {
                    PackageManagerService.reportSettingsProblem(5, "Package " + name + " could not be assigned a valid uid");
                    return null;
                }
                if (add) {
                    addPackageSettingLP(p, name, sharedUser);
                }
            }
            return p;
        }

        /* JADX INFO: Access modifiers changed from: private */
        public void insertPackageSettingLP(PackageSetting p, PackageParser.Package pkg, File codePath, File resourcePath) {
            p.pkg = pkg;
            if (!codePath.toString().equalsIgnoreCase(p.codePathString)) {
                Log.w(PackageManagerService.TAG, "Code path for pkg : " + p.pkg.packageName + " changing form " + p.codePathString + " to " + codePath);
                p.codePath = codePath;
                p.codePathString = codePath.toString();
            }
            if (!resourcePath.toString().equalsIgnoreCase(p.resourcePathString)) {
                Log.w(PackageManagerService.TAG, "Resource path for pkg : " + p.pkg.packageName + " changing form " + p.resourcePathString + " to " + resourcePath);
                p.resourcePath = resourcePath;
                p.resourcePathString = resourcePath.toString();
            }
            if (pkg.mVersionCode != p.versionCode) {
                p.versionCode = pkg.mVersionCode;
            }
            addPackageSettingLP(p, pkg.packageName, p.sharedUser);
        }

        private void addPackageSettingLP(PackageSetting p, String name, SharedUserSetting sharedUser) {
            this.mPackages.put(name, p);
            if (sharedUser != null) {
                if (p.sharedUser != null && p.sharedUser != sharedUser) {
                    PackageManagerService.reportSettingsProblem(6, "Package " + p.name + " was user " + p.sharedUser + " but is now " + sharedUser + "; I am not changing its files so it will probably fail!");
                    p.sharedUser.packages.remove(p);
                } else if (p.userId != sharedUser.userId) {
                    PackageManagerService.reportSettingsProblem(6, "Package " + p.name + " was user id " + p.userId + " but is now user " + sharedUser + " with id " + sharedUser.userId + "; I am not changing its files so it will probably fail!");
                }
                sharedUser.packages.add(p);
                p.sharedUser = sharedUser;
                p.userId = sharedUser.userId;
            }
        }

        /* JADX INFO: Access modifiers changed from: private */
        public void updateSharedUserPermsLP(PackageSetting deletedPs, int[] globalGids) {
            if (deletedPs == null || deletedPs.pkg == null) {
                Log.i(PackageManagerService.TAG, "Trying to update info for null package. Just ignoring");
                return;
            }
            if (deletedPs.sharedUser != null) {
                SharedUserSetting sus = deletedPs.sharedUser;
                Iterator it = deletedPs.pkg.requestedPermissions.iterator();
                while (it.hasNext()) {
                    String eachPerm = (String) it.next();
                    boolean used = false;
                    if (sus.grantedPermissions.contains(eachPerm)) {
                        Iterator i$ = sus.packages.iterator();
                        while (true) {
                            if (!i$.hasNext()) {
                                break;
                            }
                            PackageSetting pkg = i$.next();
                            if (pkg.pkg.requestedPermissions.contains(eachPerm)) {
                                used = true;
                                break;
                            }
                        }
                        if (!used) {
                            sus.grantedPermissions.remove(eachPerm);
                            sus.loadedPermissions.remove(eachPerm);
                        }
                    }
                }
                int[] newGids = globalGids;
                Iterator i$2 = sus.grantedPermissions.iterator();
                while (i$2.hasNext()) {
                    BasePermission bp = this.mPermissions.get(i$2.next());
                    newGids = PackageManagerService.appendInts(newGids, bp.gids);
                }
                sus.gids = newGids;
            }
        }

        /* JADX INFO: Access modifiers changed from: private */
        public int removePackageLP(String name) {
            PackageSetting p = this.mPackages.get(name);
            if (p != null) {
                this.mPackages.remove(name);
                if (p.sharedUser != null) {
                    p.sharedUser.packages.remove(p);
                    if (p.sharedUser.packages.size() == 0) {
                        this.mSharedUsers.remove(p.sharedUser.name);
                        removeUserIdLP(p.sharedUser.userId);
                        return p.sharedUser.userId;
                    }
                } else {
                    removeUserIdLP(p.userId);
                    return p.userId;
                }
            }
            return -1;
        }

        private boolean addUserIdLP(int uid, Object obj, Object name) {
            if (uid >= 11000) {
                return false;
            }
            if (uid >= PackageManagerService.FIRST_APPLICATION_UID) {
                int index = uid - PackageManagerService.FIRST_APPLICATION_UID;
                for (int N = this.mUserIds.size(); index >= N; N++) {
                    this.mUserIds.add(null);
                }
                if (this.mUserIds.get(index) != null) {
                    PackageManagerService.reportSettingsProblem(6, "Adding duplicate user id: " + uid + " name=" + name);
                    return false;
                }
                this.mUserIds.set(index, obj);
            } else {
                if (this.mOtherUserIds.get(uid) != null) {
                    PackageManagerService.reportSettingsProblem(6, "Adding duplicate shared id: " + uid + " name=" + name);
                    return false;
                }
                this.mOtherUserIds.put(uid, obj);
            }
            return true;
        }

        public Object getUserIdLP(int uid) {
            if (uid >= PackageManagerService.FIRST_APPLICATION_UID) {
                int N = this.mUserIds.size();
                int index = uid - PackageManagerService.FIRST_APPLICATION_UID;
                if (index < N) {
                    return this.mUserIds.get(index);
                }
                return null;
            }
            return this.mOtherUserIds.get(uid);
        }

        private void removeUserIdLP(int uid) {
            if (uid >= PackageManagerService.FIRST_APPLICATION_UID) {
                int N = this.mUserIds.size();
                int index = uid - PackageManagerService.FIRST_APPLICATION_UID;
                if (index < N) {
                    this.mUserIds.set(index, null);
                    return;
                }
                return;
            }
            this.mOtherUserIds.remove(uid);
        }

        void writeLP() {
            if (this.mSettingsFilename.exists()) {
                if (this.mBackupSettingsFilename.exists()) {
                    this.mBackupSettingsFilename.delete();
                }
                this.mSettingsFilename.renameTo(this.mBackupSettingsFilename);
            }
            this.mPastSignatures.clear();
            try {
                FileOutputStream str = new FileOutputStream(this.mSettingsFilename);
                XmlSerializer serializer = new FastXmlSerializer();
                serializer.setOutput(str, "utf-8");
                serializer.startDocument(null, true);
                serializer.setFeature("http://xmlpull.org/v1/doc/features.html#indent-output", true);
                serializer.startTag(null, "packages");
                serializer.startTag(null, "permission-trees");
                for (BasePermission bp : this.mPermissionTrees.values()) {
                    writePermission(serializer, bp);
                }
                serializer.endTag(null, "permission-trees");
                serializer.startTag(null, "permissions");
                for (BasePermission bp2 : this.mPermissions.values()) {
                    writePermission(serializer, bp2);
                }
                serializer.endTag(null, "permissions");
                for (PackageSetting pkg : this.mPackages.values()) {
                    writePackage(serializer, pkg);
                }
                for (PackageSetting pkg2 : this.mDisabledSysPackages.values()) {
                    writeDisabledSysPackage(serializer, pkg2);
                }
                serializer.startTag(null, "preferred-packages");
                int N = this.mPreferredPackages.size();
                for (int i = 0; i < N; i++) {
                    PackageSetting pkg3 = this.mPreferredPackages.get(i);
                    serializer.startTag(null, "item");
                    serializer.attribute(null, "name", pkg3.name);
                    serializer.endTag(null, "item");
                }
                serializer.endTag(null, "preferred-packages");
                serializer.startTag(null, "preferred-activities");
                for (PreferredActivity pa : this.mPreferredActivities.filterSet()) {
                    serializer.startTag(null, "item");
                    pa.writeToXml(serializer);
                    serializer.endTag(null, "item");
                }
                serializer.endTag(null, "preferred-activities");
                for (SharedUserSetting usr : this.mSharedUsers.values()) {
                    serializer.startTag(null, "shared-user");
                    serializer.attribute(null, "name", usr.name);
                    serializer.attribute(null, "userId", Integer.toString(usr.userId));
                    usr.signatures.writeXml(serializer, "sigs", this.mPastSignatures);
                    serializer.startTag(null, "perms");
                    Iterator i$ = usr.grantedPermissions.iterator();
                    while (i$.hasNext()) {
                        String name = i$.next();
                        serializer.startTag(null, "item");
                        serializer.attribute(null, "name", name);
                        serializer.endTag(null, "item");
                    }
                    serializer.endTag(null, "perms");
                    serializer.endTag(null, "shared-user");
                }
                serializer.endTag(null, "packages");
                serializer.endDocument();
                str.flush();
                str.close();
                this.mBackupSettingsFilename.delete();
                FileUtils.setPermissions(this.mSettingsFilename.toString(), 436, -1, -1);
            } catch (IOException e) {
                Log.w(PackageManagerService.TAG, "Unable to write package manager settings, current changes will be lost at reboot", e);
            } catch (XmlPullParserException e2) {
                Log.w(PackageManagerService.TAG, "Unable to write package manager settings, current changes will be lost at reboot", e2);
            }
        }

        void writeDisabledSysPackage(XmlSerializer serializer, PackageSetting pkg) throws IOException {
            serializer.startTag(null, "updated-package");
            serializer.attribute(null, "name", pkg.name);
            serializer.attribute(null, "codePath", pkg.codePathString);
            serializer.attribute(null, "ts", pkg.getTimeStampStr());
            serializer.attribute(null, "version", String.valueOf(pkg.versionCode));
            if (!pkg.resourcePathString.equals(pkg.codePathString)) {
                serializer.attribute(null, "resourcePath", pkg.resourcePathString);
            }
            if (pkg.sharedUser == null) {
                serializer.attribute(null, "userId", Integer.toString(pkg.userId));
            } else {
                serializer.attribute(null, "sharedUserId", Integer.toString(pkg.userId));
            }
            serializer.startTag(null, "perms");
            if (pkg.sharedUser == null) {
                Iterator i$ = pkg.grantedPermissions.iterator();
                while (i$.hasNext()) {
                    String name = i$.next();
                    BasePermission bp = this.mPermissions.get(name);
                    if (bp != null && bp.perm != null && bp.perm.info != null) {
                        serializer.startTag(null, "item");
                        serializer.attribute(null, "name", name);
                        serializer.endTag(null, "item");
                    }
                }
            }
            serializer.endTag(null, "perms");
            serializer.endTag(null, "updated-package");
        }

        void writePackage(XmlSerializer serializer, PackageSetting pkg) throws IOException {
            serializer.startTag(null, "package");
            serializer.attribute(null, "name", pkg.name);
            serializer.attribute(null, "codePath", pkg.codePathString);
            if (!pkg.resourcePathString.equals(pkg.codePathString)) {
                serializer.attribute(null, "resourcePath", pkg.resourcePathString);
            }
            serializer.attribute(null, "system", (pkg.pkgFlags & 1) != 0 ? "true" : "false");
            serializer.attribute(null, "ts", pkg.getTimeStampStr());
            serializer.attribute(null, "version", String.valueOf(pkg.versionCode));
            if (pkg.sharedUser == null) {
                serializer.attribute(null, "userId", Integer.toString(pkg.userId));
            } else {
                serializer.attribute(null, "sharedUserId", Integer.toString(pkg.userId));
            }
            if (pkg.enabled != 0) {
                serializer.attribute(null, "enabled", pkg.enabled == 1 ? "true" : "false");
            }
            if (pkg.installStatus == 0) {
                serializer.attribute(null, "installStatus", "false");
            }
            if (pkg.installerPackageName != null) {
                serializer.attribute(null, "installer", pkg.installerPackageName);
            }
            pkg.signatures.writeXml(serializer, "sigs", this.mPastSignatures);
            if ((pkg.pkgFlags & 1) == 0) {
                serializer.startTag(null, "perms");
                if (pkg.sharedUser == null) {
                    Iterator i$ = pkg.grantedPermissions.iterator();
                    while (i$.hasNext()) {
                        String name = i$.next();
                        serializer.startTag(null, "item");
                        serializer.attribute(null, "name", name);
                        serializer.endTag(null, "item");
                    }
                }
                serializer.endTag(null, "perms");
            }
            if (pkg.disabledComponents.size() > 0) {
                serializer.startTag(null, "disabled-components");
                Iterator i$2 = pkg.disabledComponents.iterator();
                while (i$2.hasNext()) {
                    String name2 = i$2.next();
                    serializer.startTag(null, "item");
                    serializer.attribute(null, "name", name2);
                    serializer.endTag(null, "item");
                }
                serializer.endTag(null, "disabled-components");
            }
            if (pkg.enabledComponents.size() > 0) {
                serializer.startTag(null, "enabled-components");
                Iterator i$3 = pkg.enabledComponents.iterator();
                while (i$3.hasNext()) {
                    String name3 = i$3.next();
                    serializer.startTag(null, "item");
                    serializer.attribute(null, "name", name3);
                    serializer.endTag(null, "item");
                }
                serializer.endTag(null, "enabled-components");
            }
            serializer.endTag(null, "package");
        }

        void writePermission(XmlSerializer serializer, BasePermission bp) throws XmlPullParserException, IOException {
            if (bp.type != 1 && bp.sourcePackage != null) {
                serializer.startTag(null, "item");
                serializer.attribute(null, "name", bp.name);
                serializer.attribute(null, "package", bp.sourcePackage);
                if (bp.type == 2) {
                    PermissionInfo pi = bp.perm != null ? bp.perm.info : bp.pendingInfo;
                    if (pi != null) {
                        serializer.attribute(null, "type", "dynamic");
                        if (pi.icon != 0) {
                            serializer.attribute(null, "icon", Integer.toString(pi.icon));
                        }
                        if (pi.nonLocalizedLabel != null) {
                            serializer.attribute(null, "label", pi.nonLocalizedLabel.toString());
                        }
                        if (pi.protectionLevel != 0) {
                            serializer.attribute(null, "protection", Integer.toString(pi.protectionLevel));
                        }
                    }
                }
                serializer.endTag(null, "item");
            }
        }

        String getReadMessagesLP() {
            return this.mReadMessages.toString();
        }

        ArrayList<String> getListOfIncompleteInstallPackages() {
            HashSet<String> kList = new HashSet<>(this.mPackages.keySet());
            Iterator<String> its = kList.iterator();
            ArrayList<String> ret = new ArrayList<>();
            while (its.hasNext()) {
                String key = its.next();
                PackageSetting ps = this.mPackages.get(key);
                if (ps.getInstallStatus() == 0) {
                    ret.add(key);
                }
            }
            return ret;
        }

        boolean readLP() {
            int type;
            FileInputStream str = null;
            if (this.mBackupSettingsFilename.exists()) {
                try {
                    FileInputStream str2 = new FileInputStream(this.mBackupSettingsFilename);
                    try {
                        this.mReadMessages.append("Reading from backup settings file\n");
                        Log.i(PackageManagerService.TAG, "Reading from backup settings file!");
                        str = str2;
                    } catch (IOException e) {
                        str = str2;
                    }
                } catch (IOException e2) {
                }
            }
            this.mPastSignatures.clear();
            if (str == null) {
                try {
                    if (!this.mSettingsFilename.exists()) {
                        this.mReadMessages.append("No settings file found\n");
                        Log.i(PackageManagerService.TAG, "No current settings file!");
                        return false;
                    }
                    str = new FileInputStream(this.mSettingsFilename);
                } catch (IOException e3) {
                    this.mReadMessages.append("Error reading: " + e3.toString());
                    Log.e(PackageManagerService.TAG, "Error reading package manager settings", e3);
                } catch (XmlPullParserException e4) {
                    this.mReadMessages.append("Error reading: " + e4.toString());
                    Log.e(PackageManagerService.TAG, "Error reading package manager settings", e4);
                }
            }
            XmlPullParser parser = Xml.newPullParser();
            parser.setInput(str, null);
            do {
                type = parser.next();
                if (type == 2) {
                    break;
                }
            } while (type != 1);
            if (type != 2) {
                this.mReadMessages.append("No start tag found in settings file\n");
                Log.e(PackageManagerService.TAG, "No start tag found in package manager settings");
                return false;
            }
            int outerDepth = parser.getDepth();
            while (true) {
                int type2 = parser.next();
                if (type2 == 1 || (type2 == 3 && parser.getDepth() <= outerDepth)) {
                    break;
                }
                if (type2 != 3 && type2 != 4) {
                    String tagName = parser.getName();
                    if (tagName.equals("package")) {
                        readPackageLP(parser);
                    } else if (tagName.equals("permissions")) {
                        readPermissionsLP(this.mPermissions, parser);
                    } else if (tagName.equals("permission-trees")) {
                        readPermissionsLP(this.mPermissionTrees, parser);
                    } else if (tagName.equals("shared-user")) {
                        readSharedUserLP(parser);
                    } else if (tagName.equals("preferred-packages")) {
                        readPreferredPackagesLP(parser);
                    } else if (tagName.equals("preferred-activities")) {
                        readPreferredActivitiesLP(parser);
                    } else if (tagName.equals("updated-package")) {
                        readDisabledSysPackageLP(parser);
                    } else {
                        Log.w(PackageManagerService.TAG, "Unknown element under <packages>: " + parser.getName());
                        XmlUtils.skipCurrentTag(parser);
                    }
                }
            }
            str.close();
            int N = this.mPendingPackages.size();
            for (int i = 0; i < N; i++) {
                PendingPackage pp = this.mPendingPackages.get(i);
                Object idObj = getUserIdLP(pp.sharedId);
                if (idObj != null && (idObj instanceof SharedUserSetting)) {
                    PackageSetting p = getPackageLP(pp.name, (SharedUserSetting) idObj, pp.codePath, pp.resourcePath, pp.versionCode, pp.pkgFlags, true, true);
                    if (p == null) {
                        Log.w(PackageManagerService.TAG, "Unable to create application package for " + pp.name);
                    } else {
                        p.copyFrom(pp);
                    }
                } else if (idObj != null) {
                    String msg = "Bad package setting: package " + pp.name + " has shared uid " + pp.sharedId + " that is not a shared uid\n";
                    this.mReadMessages.append(msg);
                    Log.e(PackageManagerService.TAG, msg);
                } else {
                    String msg2 = "Bad package setting: package " + pp.name + " has shared uid " + pp.sharedId + " that is not defined\n";
                    this.mReadMessages.append(msg2);
                    Log.e(PackageManagerService.TAG, msg2);
                }
            }
            this.mPendingPackages.clear();
            int N2 = this.mPendingPreferredPackages.size();
            this.mPreferredPackages.clear();
            for (int i2 = 0; i2 < N2; i2++) {
                String name = this.mPendingPreferredPackages.get(i2);
                PackageSetting p2 = this.mPackages.get(name);
                if (p2 != null) {
                    this.mPreferredPackages.add(p2);
                } else {
                    Log.w(PackageManagerService.TAG, "Unknown preferred package: " + name);
                }
            }
            this.mPendingPreferredPackages.clear();
            this.mReadMessages.append("Read completed successfully: " + this.mPackages.size() + " packages, " + this.mSharedUsers.size() + " shared uids\n");
            return true;
        }

        private int readInt(XmlPullParser parser, String ns, String name, int defValue) {
            String v = parser.getAttributeValue(ns, name);
            if (v == null) {
                return defValue;
            }
            try {
                return Integer.parseInt(v);
            } catch (NumberFormatException e) {
                PackageManagerService.reportSettingsProblem(5, "Error in package manager settings: attribute " + name + " has bad integer value " + v + " at " + parser.getPositionDescription());
                return defValue;
            }
        }

        private void readPermissionsLP(HashMap<String, BasePermission> out, XmlPullParser parser) throws IOException, XmlPullParserException {
            int outerDepth = parser.getDepth();
            while (true) {
                int type = parser.next();
                if (type == 1) {
                    return;
                }
                if (type != 3 || parser.getDepth() > outerDepth) {
                    if (type != 3 && type != 4) {
                        String tagName = parser.getName();
                        if (!tagName.equals("item")) {
                            PackageManagerService.reportSettingsProblem(5, "Unknown element reading permissions: " + parser.getName() + " at " + parser.getPositionDescription());
                        } else {
                            String name = parser.getAttributeValue(null, "name");
                            String sourcePackage = parser.getAttributeValue(null, "package");
                            String ptype = parser.getAttributeValue(null, "type");
                            if (name == null || sourcePackage == null) {
                                PackageManagerService.reportSettingsProblem(5, "Error in package manager settings: permissions has no name at " + parser.getPositionDescription());
                            } else {
                                boolean dynamic = "dynamic".equals(ptype);
                                BasePermission bp = new BasePermission(name, sourcePackage, dynamic ? 2 : 0);
                                if (dynamic) {
                                    PermissionInfo pi = new PermissionInfo();
                                    pi.packageName = sourcePackage.intern();
                                    pi.name = name.intern();
                                    pi.icon = readInt(parser, null, "icon", 0);
                                    pi.nonLocalizedLabel = parser.getAttributeValue(null, "label");
                                    pi.protectionLevel = readInt(parser, null, "protection", 0);
                                    bp.pendingInfo = pi;
                                }
                                out.put(bp.name, bp);
                            }
                        }
                        XmlUtils.skipCurrentTag(parser);
                    }
                } else {
                    return;
                }
            }
        }

        private void readDisabledSysPackageLP(XmlPullParser parser) throws XmlPullParserException, IOException {
            String name = parser.getAttributeValue(null, "name");
            String codePathStr = parser.getAttributeValue(null, "codePath");
            String resourcePathStr = parser.getAttributeValue(null, "resourcePath");
            if (resourcePathStr == null) {
                resourcePathStr = codePathStr;
            }
            String version = parser.getAttributeValue(null, "version");
            int versionCode = 0;
            if (version != null) {
                try {
                    versionCode = Integer.parseInt(version);
                } catch (NumberFormatException e) {
                }
            }
            int pkgFlags = 0 | 1;
            PackageSetting ps = new PackageSetting(name, new File(codePathStr), new File(resourcePathStr), versionCode, pkgFlags);
            String timeStampStr = parser.getAttributeValue(null, "ts");
            if (timeStampStr != null) {
                try {
                    long timeStamp = Long.parseLong(timeStampStr);
                    ps.setTimeStamp(timeStamp, timeStampStr);
                } catch (NumberFormatException e2) {
                }
            }
            String idStr = parser.getAttributeValue(null, "userId");
            ps.userId = idStr != null ? Integer.parseInt(idStr) : 0;
            if (ps.userId <= 0) {
                String sharedIdStr = parser.getAttributeValue(null, "sharedUserId");
                ps.userId = sharedIdStr != null ? Integer.parseInt(sharedIdStr) : 0;
            }
            int outerDepth = parser.getDepth();
            while (true) {
                int type = parser.next();
                if (type == 1 || (type == 3 && parser.getDepth() <= outerDepth)) {
                    break;
                }
                if (type != 3 && type != 4) {
                    String tagName = parser.getName();
                    if (!tagName.equals("perms")) {
                        PackageManagerService.reportSettingsProblem(5, "Unknown element under <updated-package>: " + parser.getName());
                        XmlUtils.skipCurrentTag(parser);
                    } else {
                        readGrantedPermissionsLP(parser, ps.grantedPermissions);
                    }
                }
            }
            this.mDisabledSysPackages.put(name, ps);
        }

        /* JADX WARN: Removed duplicated region for block: B:21:0x00be  */
        /* JADX WARN: Removed duplicated region for block: B:87:0x034a  */
        /*
            Code decompiled incorrectly, please refer to instructions dump.
            To view partially-correct add '--show-bad-code' argument
        */
        private void readPackageLP(org.xmlpull.v1.XmlPullParser r30) throws org.xmlpull.v1.XmlPullParserException, java.io.IOException {
            /*
                Method dump skipped, instructions count: 858
                To view this dump add '--comments-level debug' option
            */
            throw new UnsupportedOperationException("Method not decompiled: com.android.server.PackageManagerService.Settings.readPackageLP(org.xmlpull.v1.XmlPullParser):void");
        }

        private void readDisabledComponentsLP(PackageSettingBase packageSetting, XmlPullParser parser) throws IOException, XmlPullParserException {
            int outerDepth = parser.getDepth();
            while (true) {
                int type = parser.next();
                if (type == 1) {
                    return;
                }
                if (type != 3 || parser.getDepth() > outerDepth) {
                    if (type != 3 && type != 4) {
                        String tagName = parser.getName();
                        if (!tagName.equals("item")) {
                            PackageManagerService.reportSettingsProblem(5, "Unknown element under <disabled-components>: " + parser.getName());
                        } else {
                            String name = parser.getAttributeValue(null, "name");
                            if (name == null) {
                                PackageManagerService.reportSettingsProblem(5, "Error in package manager settings: <disabled-components> has no name at " + parser.getPositionDescription());
                            } else {
                                packageSetting.disabledComponents.add(name.intern());
                            }
                        }
                        XmlUtils.skipCurrentTag(parser);
                    }
                } else {
                    return;
                }
            }
        }

        private void readEnabledComponentsLP(PackageSettingBase packageSetting, XmlPullParser parser) throws IOException, XmlPullParserException {
            int outerDepth = parser.getDepth();
            while (true) {
                int type = parser.next();
                if (type == 1) {
                    return;
                }
                if (type != 3 || parser.getDepth() > outerDepth) {
                    if (type != 3 && type != 4) {
                        String tagName = parser.getName();
                        if (!tagName.equals("item")) {
                            PackageManagerService.reportSettingsProblem(5, "Unknown element under <enabled-components>: " + parser.getName());
                        } else {
                            String name = parser.getAttributeValue(null, "name");
                            if (name == null) {
                                PackageManagerService.reportSettingsProblem(5, "Error in package manager settings: <enabled-components> has no name at " + parser.getPositionDescription());
                            } else {
                                packageSetting.enabledComponents.add(name.intern());
                            }
                        }
                        XmlUtils.skipCurrentTag(parser);
                    }
                } else {
                    return;
                }
            }
        }

        private void readSharedUserLP(XmlPullParser parser) throws XmlPullParserException, IOException {
            int pkgFlags = 0;
            SharedUserSetting su = null;
            try {
                String name = parser.getAttributeValue(null, "name");
                String idStr = parser.getAttributeValue(null, "userId");
                int userId = idStr != null ? Integer.parseInt(idStr) : 0;
                if ("true".equals(parser.getAttributeValue(null, "system"))) {
                    pkgFlags = 0 | 1;
                }
                if (name == null) {
                    PackageManagerService.reportSettingsProblem(5, "Error in package manager settings: <shared-user> has no name at " + parser.getPositionDescription());
                } else if (userId == 0) {
                    PackageManagerService.reportSettingsProblem(5, "Error in package manager settings: shared-user " + name + " has bad userId " + idStr + " at " + parser.getPositionDescription());
                } else {
                    su = addSharedUserLP(name.intern(), userId, pkgFlags);
                    if (su == null) {
                        PackageManagerService.reportSettingsProblem(6, "Occurred while parsing settings at " + parser.getPositionDescription());
                    }
                }
            } catch (NumberFormatException e) {
                PackageManagerService.reportSettingsProblem(5, "Error in package manager settings: package " + ((String) null) + " has bad userId " + ((String) null) + " at " + parser.getPositionDescription());
            }
            if (su != null) {
                int outerDepth = parser.getDepth();
                while (true) {
                    int type = parser.next();
                    if (type == 1) {
                        return;
                    }
                    if (type != 3 || parser.getDepth() > outerDepth) {
                        if (type != 3 && type != 4) {
                            String tagName = parser.getName();
                            if (tagName.equals("sigs")) {
                                su.signatures.readXml(parser, this.mPastSignatures);
                            } else if (!tagName.equals("perms")) {
                                PackageManagerService.reportSettingsProblem(5, "Unknown element under <shared-user>: " + parser.getName());
                                XmlUtils.skipCurrentTag(parser);
                            } else {
                                readGrantedPermissionsLP(parser, su.loadedPermissions);
                            }
                        }
                    } else {
                        return;
                    }
                }
            } else {
                XmlUtils.skipCurrentTag(parser);
            }
        }

        private void readGrantedPermissionsLP(XmlPullParser parser, HashSet<String> outPerms) throws IOException, XmlPullParserException {
            int outerDepth = parser.getDepth();
            while (true) {
                int type = parser.next();
                if (type == 1) {
                    return;
                }
                if (type != 3 || parser.getDepth() > outerDepth) {
                    if (type != 3 && type != 4) {
                        String tagName = parser.getName();
                        if (!tagName.equals("item")) {
                            PackageManagerService.reportSettingsProblem(5, "Unknown element under <perms>: " + parser.getName());
                        } else {
                            String name = parser.getAttributeValue(null, "name");
                            if (name == null) {
                                PackageManagerService.reportSettingsProblem(5, "Error in package manager settings: <perms> has no name at " + parser.getPositionDescription());
                            } else {
                                outPerms.add(name.intern());
                            }
                        }
                        XmlUtils.skipCurrentTag(parser);
                    }
                } else {
                    return;
                }
            }
        }

        private void readPreferredPackagesLP(XmlPullParser parser) throws XmlPullParserException, IOException {
            int outerDepth = parser.getDepth();
            while (true) {
                int type = parser.next();
                if (type == 1) {
                    return;
                }
                if (type != 3 || parser.getDepth() > outerDepth) {
                    if (type != 3 && type != 4) {
                        String tagName = parser.getName();
                        if (!tagName.equals("item")) {
                            PackageManagerService.reportSettingsProblem(5, "Unknown element under <preferred-packages>: " + parser.getName());
                        } else {
                            String name = parser.getAttributeValue(null, "name");
                            if (name == null) {
                                PackageManagerService.reportSettingsProblem(5, "Error in package manager settings: <preferred-package> has no name at " + parser.getPositionDescription());
                            } else {
                                this.mPendingPreferredPackages.add(name);
                            }
                        }
                        XmlUtils.skipCurrentTag(parser);
                    }
                } else {
                    return;
                }
            }
        }

        private void readPreferredActivitiesLP(XmlPullParser parser) throws XmlPullParserException, IOException {
            int outerDepth = parser.getDepth();
            while (true) {
                int type = parser.next();
                if (type == 1) {
                    return;
                }
                if (type != 3 || parser.getDepth() > outerDepth) {
                    if (type != 3 && type != 4) {
                        String tagName = parser.getName();
                        if (!tagName.equals("item")) {
                            PackageManagerService.reportSettingsProblem(5, "Unknown element under <preferred-activities>: " + parser.getName());
                            XmlUtils.skipCurrentTag(parser);
                        } else {
                            PreferredActivity pa = new PreferredActivity(parser);
                            if (pa.mParseError != null) {
                                PackageManagerService.reportSettingsProblem(5, "Error in package manager settings: <preferred-activity> " + pa.mParseError + " at " + parser.getPositionDescription());
                            } else {
                                this.mPreferredActivities.addFilter(pa);
                            }
                        }
                    }
                } else {
                    return;
                }
            }
        }

        private int newUserIdLP(Object obj) {
            int N = this.mUserIds.size();
            for (int i = 0; i < N; i++) {
                if (this.mUserIds.get(i) == null) {
                    this.mUserIds.set(i, obj);
                    return i + PackageManagerService.FIRST_APPLICATION_UID;
                }
            }
            if (N >= PackageManagerService.MAX_APPLICATION_UIDS) {
                return -1;
            }
            this.mUserIds.add(obj);
            return N + PackageManagerService.FIRST_APPLICATION_UID;
        }

        public PackageSetting getDisabledSystemPkg(String name) {
            PackageSetting ps;
            synchronized (this.mPackages) {
                ps = this.mDisabledSysPackages.get(name);
            }
            return ps;
        }

        boolean isEnabledLP(ComponentInfo componentInfo, int flags) {
            PackageSetting packageSettings = this.mPackages.get(componentInfo.packageName);
            return (flags & 512) != 0 || (componentInfo.enabled && ((packageSettings.enabled == 1 || (componentInfo.applicationInfo.enabled && packageSettings.enabled != 2)) && !packageSettings.disabledComponents.contains(componentInfo.name))) || packageSettings.enabledComponents.contains(componentInfo.name);
        }
    }
}
