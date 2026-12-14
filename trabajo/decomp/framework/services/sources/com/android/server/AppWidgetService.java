package com.android.server;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetProviderInfo;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.TypedArray;
import android.content.res.XmlResourceParser;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Process;
import android.os.RemoteException;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.Log;
import android.util.TypedValue;
import android.util.Xml;
import android.widget.RemoteViews;
import com.android.internal.R;
import com.android.internal.appwidget.IAppWidgetHost;
import com.android.internal.appwidget.IAppWidgetService;
import com.android.internal.util.FastXmlSerializer;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/* loaded from: classes.dex */
class AppWidgetService extends IAppWidgetService.Stub {
    private static final int MIN_UPDATE_PERIOD = 1800000;
    private static final String SETTINGS_FILENAME = "appwidgets.xml";
    private static final String SETTINGS_TMP_FILENAME = "appwidgets.xml.tmp";
    private static final String TAG = "AppWidgetService";
    AlarmManager mAlarmManager;
    Context mContext;
    PackageManager mPackageManager;
    boolean mSafeMode;
    ArrayList<Provider> mInstalledProviders = new ArrayList<>();
    int mNextAppWidgetId = 1;
    final ArrayList<AppWidgetId> mAppWidgetIds = new ArrayList<>();
    ArrayList<Host> mHosts = new ArrayList<>();
    BroadcastReceiver mBroadcastReceiver = new BroadcastReceiver() { // from class: com.android.server.AppWidgetService.1
        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            String pkgName;
            String action = intent.getAction();
            if ("android.intent.action.BOOT_COMPLETED".equals(action)) {
                AppWidgetService.this.sendInitialBroadcasts();
                return;
            }
            Uri uri = intent.getData();
            if (uri != null && (pkgName = uri.getSchemeSpecificPart()) != null) {
                if ("android.intent.action.PACKAGE_ADDED".equals(action)) {
                    synchronized (AppWidgetService.this.mAppWidgetIds) {
                        Bundle extras = intent.getExtras();
                        if (extras != null && extras.getBoolean("android.intent.extra.REPLACING", false)) {
                            AppWidgetService.this.updateProvidersForPackageLocked(pkgName);
                        } else {
                            AppWidgetService.this.addProvidersForPackageLocked(pkgName);
                        }
                        AppWidgetService.this.saveStateLocked();
                    }
                    return;
                }
                if ("android.intent.action.PACKAGE_REMOVED".equals(action)) {
                    Bundle extras2 = intent.getExtras();
                    if (extras2 == null || !extras2.getBoolean("android.intent.extra.REPLACING", false)) {
                        synchronized (AppWidgetService.this.mAppWidgetIds) {
                            AppWidgetService.this.removeProvidersForPackageLocked(pkgName);
                            AppWidgetService.this.saveStateLocked();
                        }
                    }
                }
            }
        }
    };

    static class Provider {
        PendingIntent broadcast;
        AppWidgetProviderInfo info;
        ArrayList<AppWidgetId> instances = new ArrayList<>();
        int tag;
        int uid;
        boolean zombie;

        Provider() {
        }
    }

    static class Host {
        IAppWidgetHost callbacks;
        int hostId;
        ArrayList<AppWidgetId> instances = new ArrayList<>();
        String packageName;
        int tag;
        int uid;
        boolean zombie;

        Host() {
        }
    }

    static class AppWidgetId {
        int appWidgetId;
        Host host;
        Provider provider;
        RemoteViews views;

        AppWidgetId() {
        }
    }

    AppWidgetService(Context context) {
        this.mContext = context;
        this.mPackageManager = context.getPackageManager();
        this.mAlarmManager = (AlarmManager) this.mContext.getSystemService("alarm");
    }

    public void systemReady(boolean safeMode) {
        this.mSafeMode = safeMode;
        loadAppWidgetList();
        loadStateLocked();
        this.mContext.registerReceiver(this.mBroadcastReceiver, new IntentFilter("android.intent.action.BOOT_COMPLETED"), null, null);
        IntentFilter filter = new IntentFilter();
        filter.addAction("android.intent.action.PACKAGE_ADDED");
        filter.addAction("android.intent.action.PACKAGE_REMOVED");
        filter.addDataScheme("package");
        this.mContext.registerReceiver(this.mBroadcastReceiver, filter);
    }

    public void dump(FileDescriptor fd, PrintWriter pw, String[] args) {
        if (this.mContext.checkCallingOrSelfPermission("android.permission.DUMP") != 0) {
            pw.println("Permission Denial: can't dump from from pid=" + Binder.getCallingPid() + ", uid=" + Binder.getCallingUid());
            return;
        }
        synchronized (this.mAppWidgetIds) {
            int N = this.mInstalledProviders.size();
            pw.println("Providers:");
            for (int i = 0; i < N; i++) {
                Provider p = this.mInstalledProviders.get(i);
                AppWidgetProviderInfo info = p.info;
                pw.print("  [");
                pw.print(i);
                pw.print("] provider ");
                pw.print(info.provider.flattenToShortString());
                pw.println(':');
                pw.print("    min=(");
                pw.print(info.minWidth);
                pw.print("x");
                pw.print(info.minHeight);
                pw.print(") updatePeriodMillis=");
                pw.print(info.updatePeriodMillis);
                pw.print(" initialLayout=#");
                pw.print(Integer.toHexString(info.initialLayout));
                pw.print(" zombie=");
                pw.println(p.zombie);
            }
            int N2 = this.mAppWidgetIds.size();
            pw.println(" ");
            pw.println("AppWidgetIds:");
            for (int i2 = 0; i2 < N2; i2++) {
                AppWidgetId id = this.mAppWidgetIds.get(i2);
                pw.print("  [");
                pw.print(i2);
                pw.print("] id=");
                pw.println(id.appWidgetId);
                pw.print("    hostId=");
                pw.print(id.host.hostId);
                pw.print(' ');
                pw.print(id.host.packageName);
                pw.print('/');
                pw.println(id.host.uid);
                if (id.provider != null) {
                    pw.print("    provider=");
                    pw.println(id.provider.info.provider.flattenToShortString());
                }
                if (id.host != null) {
                    pw.print("    host.callbacks=");
                    pw.println(id.host.callbacks);
                }
                if (id.views != null) {
                    pw.print("    views=");
                    pw.println(id.views);
                }
            }
            int N3 = this.mHosts.size();
            pw.println(" ");
            pw.println("Hosts:");
            for (int i3 = 0; i3 < N3; i3++) {
                Host host = this.mHosts.get(i3);
                pw.print("  [");
                pw.print(i3);
                pw.print("] hostId=");
                pw.print(host.hostId);
                pw.print(' ');
                pw.print(host.packageName);
                pw.print('/');
                pw.print(host.uid);
                pw.println(':');
                pw.print("    callbacks=");
                pw.println(host.callbacks);
                pw.print("    instances.size=");
                pw.print(host.instances.size());
                pw.print(" zombie=");
                pw.println(host.zombie);
            }
        }
    }

    public int allocateAppWidgetId(String packageName, int hostId) {
        int appWidgetId;
        int callingUid = enforceCallingUid(packageName);
        synchronized (this.mAppWidgetIds) {
            appWidgetId = this.mNextAppWidgetId;
            this.mNextAppWidgetId = appWidgetId + 1;
            Host host = lookupOrAddHostLocked(callingUid, packageName, hostId);
            AppWidgetId id = new AppWidgetId();
            id.appWidgetId = appWidgetId;
            id.host = host;
            host.instances.add(id);
            this.mAppWidgetIds.add(id);
            saveStateLocked();
        }
        return appWidgetId;
    }

    public void deleteAppWidgetId(int appWidgetId) {
        synchronized (this.mAppWidgetIds) {
            AppWidgetId id = lookupAppWidgetIdLocked(appWidgetId);
            if (id != null) {
                deleteAppWidgetLocked(id);
                saveStateLocked();
            }
        }
    }

    public void deleteHost(int hostId) {
        synchronized (this.mAppWidgetIds) {
            int callingUid = getCallingUid();
            Host host = lookupHostLocked(callingUid, hostId);
            if (host != null) {
                deleteHostLocked(host);
                saveStateLocked();
            }
        }
    }

    public void deleteAllHosts() {
        synchronized (this.mAppWidgetIds) {
            int callingUid = getCallingUid();
            int N = this.mHosts.size();
            boolean changed = false;
            for (int i = N - 1; i >= 0; i--) {
                Host host = this.mHosts.get(i);
                if (host.uid == callingUid) {
                    deleteHostLocked(host);
                    changed = true;
                }
            }
            if (changed) {
                saveStateLocked();
            }
        }
    }

    void deleteHostLocked(Host host) {
        int N = host.instances.size();
        for (int i = N - 1; i >= 0; i--) {
            AppWidgetId id = host.instances.get(i);
            deleteAppWidgetLocked(id);
        }
        host.instances.clear();
        this.mHosts.remove(host);
        host.callbacks = null;
    }

    void deleteAppWidgetLocked(AppWidgetId id) {
        Host host = id.host;
        host.instances.remove(id);
        pruneHostLocked(host);
        this.mAppWidgetIds.remove(id);
        Provider p = id.provider;
        if (p != null) {
            p.instances.remove(id);
            if (!p.zombie) {
                Intent intent = new Intent("android.appwidget.action.APPWIDGET_DELETED");
                intent.setComponent(p.info.provider);
                intent.putExtra("appWidgetId", id.appWidgetId);
                this.mContext.sendBroadcast(intent);
                if (p.instances.size() == 0) {
                    cancelBroadcasts(p);
                    Intent intent2 = new Intent("android.appwidget.action.APPWIDGET_DISABLED");
                    intent2.setComponent(p.info.provider);
                    this.mContext.sendBroadcast(intent2);
                }
            }
        }
    }

    void cancelBroadcasts(Provider p) {
        if (p.broadcast != null) {
            this.mAlarmManager.cancel(p.broadcast);
            long token = Binder.clearCallingIdentity();
            try {
                p.broadcast.cancel();
                Binder.restoreCallingIdentity(token);
                p.broadcast = null;
            } catch (Throwable th) {
                Binder.restoreCallingIdentity(token);
                throw th;
            }
        }
    }

    public void bindAppWidgetId(int appWidgetId, ComponentName provider) {
        this.mContext.enforceCallingPermission("android.permission.BIND_APPWIDGET", "bindGagetId appWidgetId=" + appWidgetId + " provider=" + provider);
        synchronized (this.mAppWidgetIds) {
            AppWidgetId id = lookupAppWidgetIdLocked(appWidgetId);
            if (id == null) {
                throw new IllegalArgumentException("bad appWidgetId");
            }
            if (id.provider != null) {
                throw new IllegalArgumentException("appWidgetId " + appWidgetId + " already bound to " + id.provider.info.provider);
            }
            Provider p = lookupProviderLocked(provider);
            if (p == null) {
                throw new IllegalArgumentException("not a appwidget provider: " + provider);
            }
            if (p.zombie) {
                throw new IllegalArgumentException("can't bind to a 3rd party provider in safe mode: " + provider);
            }
            id.provider = p;
            p.instances.add(id);
            int instancesSize = p.instances.size();
            if (instancesSize == 1) {
                sendEnableIntentLocked(p);
            }
            sendUpdateIntentLocked(p, new int[]{appWidgetId});
            registerForBroadcastsLocked(p, getAppWidgetIds(p));
            saveStateLocked();
        }
    }

    public AppWidgetProviderInfo getAppWidgetInfo(int appWidgetId) {
        synchronized (this.mAppWidgetIds) {
            AppWidgetId id = lookupAppWidgetIdLocked(appWidgetId);
            if (id == null || id.provider == null || id.provider.zombie) {
                return null;
            }
            return id.provider.info;
        }
    }

    public RemoteViews getAppWidgetViews(int appWidgetId) {
        synchronized (this.mAppWidgetIds) {
            AppWidgetId id = lookupAppWidgetIdLocked(appWidgetId);
            if (id == null) {
                return null;
            }
            return id.views;
        }
    }

    public List<AppWidgetProviderInfo> getInstalledProviders() {
        ArrayList<AppWidgetProviderInfo> result;
        synchronized (this.mAppWidgetIds) {
            int N = this.mInstalledProviders.size();
            result = new ArrayList<>(N);
            for (int i = 0; i < N; i++) {
                Provider p = this.mInstalledProviders.get(i);
                if (!p.zombie) {
                    result.add(p.info);
                }
            }
        }
        return result;
    }

    public void updateAppWidgetIds(int[] appWidgetIds, RemoteViews views) {
        if (appWidgetIds != null && appWidgetIds.length != 0) {
            synchronized (this.mAppWidgetIds) {
                for (int i : appWidgetIds) {
                    AppWidgetId id = lookupAppWidgetIdLocked(i);
                    updateAppWidgetInstanceLocked(id, views);
                }
            }
        }
    }

    public void updateAppWidgetProvider(ComponentName provider, RemoteViews views) {
        synchronized (this.mAppWidgetIds) {
            Provider p = lookupProviderLocked(provider);
            if (p == null) {
                Log.w(TAG, "updateAppWidgetProvider: provider doesn't exist: " + provider);
                return;
            }
            ArrayList<AppWidgetId> instances = p.instances;
            int N = instances.size();
            for (int i = 0; i < N; i++) {
                AppWidgetId id = instances.get(i);
                updateAppWidgetInstanceLocked(id, views);
            }
        }
    }

    void updateAppWidgetInstanceLocked(AppWidgetId id, RemoteViews views) {
        if (id != null && id.provider != null && !id.provider.zombie && !id.host.zombie) {
            id.views = views;
            if (id.host.callbacks != null) {
                try {
                    id.host.callbacks.updateAppWidget(id.appWidgetId, views);
                } catch (RemoteException e) {
                    id.host.callbacks = null;
                }
            }
        }
    }

    public int[] startListening(IAppWidgetHost callbacks, String packageName, int hostId, List<RemoteViews> updatedViews) {
        int[] updatedIds;
        int callingUid = enforceCallingUid(packageName);
        synchronized (this.mAppWidgetIds) {
            Host host = lookupOrAddHostLocked(callingUid, packageName, hostId);
            host.callbacks = callbacks;
            updatedViews.clear();
            ArrayList<AppWidgetId> instances = host.instances;
            int N = instances.size();
            updatedIds = new int[N];
            for (int i = 0; i < N; i++) {
                AppWidgetId id = instances.get(i);
                updatedIds[i] = id.appWidgetId;
                updatedViews.add(id.views);
            }
        }
        return updatedIds;
    }

    public void stopListening(int hostId) {
        synchronized (this.mAppWidgetIds) {
            Host host = lookupHostLocked(getCallingUid(), hostId);
            host.callbacks = null;
            pruneHostLocked(host);
        }
    }

    boolean canAccessAppWidgetId(AppWidgetId id, int callingUid) {
        if (id.host.uid == callingUid) {
            return true;
        }
        return (id.provider != null && id.provider.uid == callingUid) || this.mContext.checkCallingOrSelfPermission("android.permission.BIND_APPWIDGET") == 0;
    }

    AppWidgetId lookupAppWidgetIdLocked(int appWidgetId) {
        int callingUid = getCallingUid();
        int N = this.mAppWidgetIds.size();
        for (int i = 0; i < N; i++) {
            AppWidgetId id = this.mAppWidgetIds.get(i);
            if (id.appWidgetId == appWidgetId && canAccessAppWidgetId(id, callingUid)) {
                return id;
            }
        }
        return null;
    }

    Provider lookupProviderLocked(ComponentName provider) {
        int N = this.mInstalledProviders.size();
        for (int i = 0; i < N; i++) {
            Provider p = this.mInstalledProviders.get(i);
            if (p.info.provider.equals(provider)) {
                return p;
            }
        }
        return null;
    }

    Host lookupHostLocked(int uid, int hostId) {
        int N = this.mHosts.size();
        for (int i = 0; i < N; i++) {
            Host h = this.mHosts.get(i);
            if (h.uid == uid && h.hostId == hostId) {
                return h;
            }
        }
        return null;
    }

    Host lookupOrAddHostLocked(int uid, String packageName, int hostId) {
        int N = this.mHosts.size();
        for (int i = 0; i < N; i++) {
            Host h = this.mHosts.get(i);
            if (h.hostId == hostId && h.packageName.equals(packageName)) {
                return h;
            }
        }
        Host host = new Host();
        host.packageName = packageName;
        host.uid = uid;
        host.hostId = hostId;
        this.mHosts.add(host);
        return host;
    }

    void pruneHostLocked(Host host) {
        if (host.instances.size() == 0 && host.callbacks == null) {
            this.mHosts.remove(host);
        }
    }

    void loadAppWidgetList() {
        PackageManager pm = this.mPackageManager;
        Intent intent = new Intent("android.appwidget.action.APPWIDGET_UPDATE");
        List<ResolveInfo> broadcastReceivers = pm.queryBroadcastReceivers(intent, 128);
        int N = broadcastReceivers.size();
        for (int i = 0; i < N; i++) {
            ResolveInfo ri = broadcastReceivers.get(i);
            addProviderLocked(ri);
        }
    }

    boolean addProviderLocked(ResolveInfo ri) {
        Provider p = parseProviderInfoXml(new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name), ri);
        if (p == null) {
            return false;
        }
        this.mInstalledProviders.add(p);
        return true;
    }

    void removeProviderLocked(int index, Provider p) {
        int N = p.instances.size();
        for (int i = 0; i < N; i++) {
            AppWidgetId id = p.instances.get(i);
            updateAppWidgetInstanceLocked(id, null);
            cancelBroadcasts(p);
            id.host.instances.remove(id);
            this.mAppWidgetIds.remove(id);
            id.provider = null;
            pruneHostLocked(id.host);
            id.host = null;
        }
        p.instances.clear();
        this.mInstalledProviders.remove(index);
        cancelBroadcasts(p);
    }

    void sendEnableIntentLocked(Provider p) {
        Intent intent = new Intent("android.appwidget.action.APPWIDGET_ENABLED");
        intent.setComponent(p.info.provider);
        this.mContext.sendBroadcast(intent);
    }

    void sendUpdateIntentLocked(Provider p, int[] appWidgetIds) {
        if (appWidgetIds != null && appWidgetIds.length > 0) {
            Intent intent = new Intent("android.appwidget.action.APPWIDGET_UPDATE");
            intent.putExtra("appWidgetIds", appWidgetIds);
            intent.setComponent(p.info.provider);
            this.mContext.sendBroadcast(intent);
        }
    }

    void registerForBroadcastsLocked(Provider p, int[] appWidgetIds) {
        if (p.info.updatePeriodMillis > 0) {
            boolean alreadyRegistered = p.broadcast != null;
            Intent intent = new Intent("android.appwidget.action.APPWIDGET_UPDATE");
            intent.putExtra("appWidgetIds", appWidgetIds);
            intent.setComponent(p.info.provider);
            long token = Binder.clearCallingIdentity();
            try {
                p.broadcast = PendingIntent.getBroadcast(this.mContext, 1, intent, 134217728);
                if (!alreadyRegistered) {
                    long period = p.info.updatePeriodMillis;
                    if (period < 1800000) {
                        period = 1800000;
                    }
                    this.mAlarmManager.setInexactRepeating(2, SystemClock.elapsedRealtime() + period, period, p.broadcast);
                }
            } finally {
                Binder.restoreCallingIdentity(token);
            }
        }
    }

    static int[] getAppWidgetIds(Provider p) {
        int instancesSize = p.instances.size();
        int[] appWidgetIds = new int[instancesSize];
        for (int i = 0; i < instancesSize; i++) {
            appWidgetIds[i] = p.instances.get(i).appWidgetId;
        }
        return appWidgetIds;
    }

    public int[] getAppWidgetIds(ComponentName provider) {
        synchronized (this.mAppWidgetIds) {
            Provider p = lookupProviderLocked(provider);
            if (p == null || getCallingUid() != p.uid) {
                return new int[0];
            }
            return getAppWidgetIds(p);
        }
    }

    /* JADX WARN: Unsupported multi-entry loop pattern (BACK_EDGE: B:48:0x0125 -> B:9:0x003b). Please report as a decompilation issue!!! */
    /* JADX WARN: Unsupported multi-entry loop pattern (BACK_EDGE: B:49:0x0127 -> B:9:0x003b). Please report as a decompilation issue!!! */
    private Provider parseProviderInfoXml(ComponentName component, ResolveInfo ri) {
        Exception e;
        Provider provider;
        int type;
        ActivityInfo activityInfo = ri.activityInfo;
        XmlResourceParser parser = null;
        try {
            try {
                parser = activityInfo.loadXmlMetaData(this.mPackageManager, "android.appwidget.provider");
                if (parser == null) {
                    Log.w(TAG, "No android.appwidget.provider meta-data for AppWidget provider '" + component + '\'');
                    provider = null;
                    if (parser != null) {
                        parser.close();
                    }
                } else {
                    AttributeSet attrs = Xml.asAttributeSet(parser);
                    do {
                        type = parser.next();
                        if (type == 1) {
                            break;
                        }
                    } while (type != 2);
                    String nodeName = parser.getName();
                    if ("appwidget-provider".equals(nodeName)) {
                        Provider p = new Provider();
                        try {
                            AppWidgetProviderInfo info = new AppWidgetProviderInfo();
                            p.info = info;
                            info.provider = component;
                            p.uid = activityInfo.applicationInfo.uid;
                            TypedArray sa = this.mContext.getResources().obtainAttributes(attrs, R.styleable.AppWidgetProviderInfo);
                            TypedValue value = sa.peekValue(0);
                            info.minWidth = value != null ? value.data : 0;
                            TypedValue value2 = sa.peekValue(1);
                            info.minHeight = value2 != null ? value2.data : 0;
                            info.updatePeriodMillis = sa.getInt(2, 0);
                            info.initialLayout = sa.getResourceId(3, 0);
                            String className = sa.getString(4);
                            if (className != null) {
                                info.configure = new ComponentName(component.getPackageName(), className);
                            }
                            info.label = activityInfo.loadLabel(this.mPackageManager).toString();
                            info.icon = ri.getIconResource();
                            sa.recycle();
                            if (parser != null) {
                                parser.close();
                            }
                            provider = p;
                        } catch (Exception e2) {
                            e = e2;
                            Log.w(TAG, "XML parsing failed for AppWidget provider '" + component + '\'', e);
                            provider = null;
                            if (parser != null) {
                                parser.close();
                            }
                            return provider;
                        } catch (Throwable th) {
                            th = th;
                            if (parser != null) {
                                parser.close();
                            }
                            throw th;
                        }
                    } else {
                        Log.w(TAG, "Meta-data does not start with appwidget-provider tag for AppWidget provider '" + component + '\'');
                        provider = null;
                        if (parser != null) {
                            parser.close();
                        }
                    }
                }
            } catch (Throwable th2) {
                th = th2;
            }
        } catch (Exception e3) {
            e = e3;
        }
        return provider;
    }

    int getUidForPackage(String packageName) throws PackageManager.NameNotFoundException {
        PackageInfo pkgInfo = this.mPackageManager.getPackageInfo(packageName, 0);
        if (pkgInfo == null || pkgInfo.applicationInfo == null) {
            throw new PackageManager.NameNotFoundException();
        }
        return pkgInfo.applicationInfo.uid;
    }

    int enforceCallingUid(String packageName) throws IllegalArgumentException {
        int callingUid = getCallingUid();
        try {
            int packageUid = getUidForPackage(packageName);
            if (callingUid != packageUid && Process.supportsProcesses()) {
                throw new IllegalArgumentException("packageName and uid don't match packageName=" + packageName);
            }
            return callingUid;
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalArgumentException("packageName and uid don't match packageName=" + packageName);
        }
    }

    void sendInitialBroadcasts() {
        synchronized (this.mAppWidgetIds) {
            int N = this.mInstalledProviders.size();
            for (int i = 0; i < N; i++) {
                Provider p = this.mInstalledProviders.get(i);
                if (p.instances.size() > 0) {
                    sendEnableIntentLocked(p);
                    int[] appWidgetIds = getAppWidgetIds(p);
                    sendUpdateIntentLocked(p, appWidgetIds);
                    registerForBroadcastsLocked(p, appWidgetIds);
                }
            }
        }
    }

    void loadStateLocked() {
        File temp = savedStateTempFile();
        File real = savedStateRealFile();
        if (real.exists()) {
            readStateFromFileLocked(real);
            if (temp.exists()) {
                temp.delete();
                return;
            }
            return;
        }
        if (temp.exists()) {
            readStateFromFileLocked(temp);
            temp.renameTo(real);
        }
    }

    void saveStateLocked() {
        File temp = savedStateTempFile();
        File real = savedStateRealFile();
        if (!real.exists()) {
            try {
                real.createNewFile();
            } catch (IOException e) {
            }
        }
        if (temp.exists()) {
            temp.delete();
        }
        writeStateToFileLocked(temp);
        real.delete();
        temp.renameTo(real);
    }

    void writeStateToFileLocked(File file) {
        FileOutputStream stream = null;
        try {
            FileOutputStream stream2 = new FileOutputStream(file, false);
            try {
                FastXmlSerializer fastXmlSerializer = new FastXmlSerializer();
                fastXmlSerializer.setOutput(stream2, "utf-8");
                fastXmlSerializer.startDocument(null, true);
                fastXmlSerializer.startTag(null, "gs");
                int providerIndex = 0;
                int N = this.mInstalledProviders.size();
                for (int i = 0; i < N; i++) {
                    Provider p = this.mInstalledProviders.get(i);
                    if (p.instances.size() > 0) {
                        fastXmlSerializer.startTag(null, "p");
                        fastXmlSerializer.attribute(null, "pkg", p.info.provider.getPackageName());
                        fastXmlSerializer.attribute(null, "cl", p.info.provider.getClassName());
                        fastXmlSerializer.endTag(null, "h");
                        p.tag = providerIndex;
                        providerIndex++;
                    }
                }
                int N2 = this.mHosts.size();
                for (int i2 = 0; i2 < N2; i2++) {
                    Host host = this.mHosts.get(i2);
                    fastXmlSerializer.startTag(null, "h");
                    fastXmlSerializer.attribute(null, "pkg", host.packageName);
                    fastXmlSerializer.attribute(null, "id", Integer.toHexString(host.hostId));
                    fastXmlSerializer.endTag(null, "h");
                    host.tag = i2;
                }
                int N3 = this.mAppWidgetIds.size();
                for (int i3 = 0; i3 < N3; i3++) {
                    AppWidgetId id = this.mAppWidgetIds.get(i3);
                    fastXmlSerializer.startTag(null, "g");
                    fastXmlSerializer.attribute(null, "id", Integer.toHexString(id.appWidgetId));
                    fastXmlSerializer.attribute(null, "h", Integer.toHexString(id.host.tag));
                    if (id.provider != null) {
                        fastXmlSerializer.attribute(null, "p", Integer.toHexString(id.provider.tag));
                    }
                    fastXmlSerializer.endTag(null, "g");
                }
                fastXmlSerializer.endTag(null, "gs");
                fastXmlSerializer.endDocument();
                stream2.close();
            } catch (IOException e) {
                stream = stream2;
                if (stream != null) {
                    try {
                        stream.close();
                    } catch (IOException e2) {
                    }
                }
                if (file.exists()) {
                    file.delete();
                }
            }
        } catch (IOException e3) {
        }
    }

    /* JADX WARN: Code restructure failed: missing block: B:41:0x0229, code lost:
    
        if (r10.provider != null) goto L55;
     */
    /* JADX WARN: Removed duplicated region for block: B:54:0x00cb  */
    /* JADX WARN: Removed duplicated region for block: B:60:0x0301  */
    /* JADX WARN: Removed duplicated region for block: B:65:0x00c6 A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    void readStateFromFileLocked(java.io.File r27) {
        /*
            Method dump skipped, instructions count: 859
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: com.android.server.AppWidgetService.readStateFromFileLocked(java.io.File):void");
    }

    File savedStateTempFile() {
        return new File("/data/system/appwidgets.xml.tmp");
    }

    File savedStateRealFile() {
        return new File("/data/system/appwidgets.xml");
    }

    void addProvidersForPackageLocked(String pkgName) {
        Intent intent = new Intent("android.appwidget.action.APPWIDGET_UPDATE");
        List<ResolveInfo> broadcastReceivers = this.mPackageManager.queryBroadcastReceivers(intent, 128);
        int N = broadcastReceivers.size();
        for (int i = 0; i < N; i++) {
            ResolveInfo ri = broadcastReceivers.get(i);
            ActivityInfo ai = ri.activityInfo;
            if (pkgName.equals(ai.packageName)) {
                addProviderLocked(ri);
            }
        }
    }

    void updateProvidersForPackageLocked(String pkgName) {
        HashSet<String> keep = new HashSet<>();
        Intent intent = new Intent("android.appwidget.action.APPWIDGET_UPDATE");
        List<ResolveInfo> broadcastReceivers = this.mPackageManager.queryBroadcastReceivers(intent, 128);
        int N = broadcastReceivers.size();
        for (int i = 0; i < N; i++) {
            ResolveInfo ri = broadcastReceivers.get(i);
            ActivityInfo ai = ri.activityInfo;
            if (pkgName.equals(ai.packageName)) {
                ComponentName component = new ComponentName(ai.packageName, ai.name);
                Provider p = lookupProviderLocked(component);
                if (p == null) {
                    if (addProviderLocked(ri)) {
                        keep.add(ai.name);
                    }
                } else {
                    Provider parsed = parseProviderInfoXml(component, ri);
                    if (parsed != null) {
                        keep.add(ai.name);
                        p.info = parsed.info;
                        int M = p.instances.size();
                        if (M > 0) {
                            int[] appWidgetIds = getAppWidgetIds(p);
                            cancelBroadcasts(p);
                            registerForBroadcastsLocked(p, appWidgetIds);
                            for (int j = 0; j < M; j++) {
                                AppWidgetId id = p.instances.get(j);
                                if (id.host != null && id.host.callbacks != null) {
                                    try {
                                        id.host.callbacks.providerChanged(id.appWidgetId, p.info);
                                    } catch (RemoteException e) {
                                        id.host.callbacks = null;
                                    }
                                }
                            }
                            sendUpdateIntentLocked(p, appWidgetIds);
                        }
                    }
                }
            }
        }
        int N2 = this.mInstalledProviders.size();
        for (int i2 = N2 - 1; i2 >= 0; i2--) {
            Provider p2 = this.mInstalledProviders.get(i2);
            if (pkgName.equals(p2.info.provider.getPackageName()) && !keep.contains(p2.info.provider.getClassName())) {
                removeProviderLocked(i2, p2);
            }
        }
    }

    void removeProvidersForPackageLocked(String pkgName) {
        int N = this.mInstalledProviders.size();
        for (int i = N - 1; i >= 0; i--) {
            Provider p = this.mInstalledProviders.get(i);
            if (pkgName.equals(p.info.provider.getPackageName())) {
                removeProviderLocked(i, p);
            }
        }
        int N2 = this.mHosts.size();
        for (int i2 = N2 - 1; i2 >= 0; i2--) {
            Host host = this.mHosts.get(i2);
            if (pkgName.equals(host.packageName)) {
                deleteHostLocked(host);
            }
        }
    }
}
