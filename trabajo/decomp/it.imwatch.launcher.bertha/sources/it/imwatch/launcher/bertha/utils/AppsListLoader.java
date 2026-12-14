package it.imwatch.launcher.bertha.utils;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.support.v4.content.AsyncTaskLoader;
import android.util.Log;
import it.imwatch.common.util.DebugHelper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/* loaded from: classes.dex */
public class AppsListLoader extends AsyncTaskLoader<List<AppInfo>> {
    private final ResolveInfo.DisplayNameComparator ALPHA_COMPARATOR;
    List<AppInfo> mAppInfos;
    final InterestingConfigChanges mLastConfig;
    PackageIntentReceiver mPackageObserver;
    final PackageManager mPm;
    private static final String TAG = AppsListLoader.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();

    public static class InterestingConfigChanges {
        final Configuration mLastConfiguration = new Configuration();
        int mLastDensity;

        boolean applyNewConfig(Resources resources) {
            if (AppsListLoader.DEBUG) {
                Log.d(AppsListLoader.TAG, "applyNewConfig() started");
            }
            int updateFrom = this.mLastConfiguration.updateFrom(resources.getConfiguration());
            if (!(this.mLastDensity != resources.getDisplayMetrics().densityDpi) && (updateFrom & 260) == 0) {
                Log.v(AppsListLoader.TAG, "The configuration change is NOT interesting.");
                return false;
            }
            this.mLastDensity = resources.getDisplayMetrics().densityDpi;
            Log.v(AppsListLoader.TAG, "The configuration change is interesting.");
            return true;
        }
    }

    public AppsListLoader(Context context) {
        super(context);
        this.mLastConfig = new InterestingConfigChanges();
        this.mPm = getContext().getPackageManager();
        this.ALPHA_COMPARATOR = new ResolveInfo.DisplayNameComparator(this.mPm);
    }

    @Override // android.support.v4.content.Loader
    public void deliverResult(List<AppInfo> list) {
        if (DEBUG) {
            Log.d(TAG, "Delivering results to the client");
        }
        if (isReset() && list != null) {
            if (DEBUG) {
                Log.d(TAG, "The Loader has been reset. Releasing resources");
            }
            onReleaseResources(list);
        }
        this.mAppInfos = list;
        if (isStarted()) {
            super.deliverResult((AppsListLoader) list);
        }
        if (list != null) {
            onReleaseResources(list);
        }
    }

    @Override // android.support.v4.content.AsyncTaskLoader
    public List<AppInfo> loadInBackground() {
        if (DEBUG) {
            Log.d(TAG, "Loading apps data");
        }
        ArrayList<AppInfo> drawerAppsList = AppsListUtil.getDrawerAppsList(getContext(), new String[0]);
        if (drawerAppsList == null) {
            return new ArrayList();
        }
        Collections.sort(drawerAppsList);
        if (!DEBUG) {
            return drawerAppsList;
        }
        Log.i(TAG, "Done loading the apps list. Count: " + drawerAppsList.size());
        return drawerAppsList;
    }

    @Override // android.support.v4.content.AsyncTaskLoader
    public void onCanceled(List<AppInfo> list) {
        if (DEBUG) {
            Log.d(TAG, "Canceling the load operation");
        }
        super.onCanceled((AppsListLoader) list);
        onReleaseResources(list);
    }

    protected void onReleaseResources(List<AppInfo> list) {
    }

    @Override // android.support.v4.content.Loader
    protected void onReset() {
        Log.i(TAG, "Resetting the Loader");
        super.onReset();
        onStopLoading();
        if (this.mAppInfos != null) {
            onReleaseResources(this.mAppInfos);
            this.mAppInfos = null;
        }
        if (this.mPackageObserver != null) {
            if (DEBUG) {
                Log.d(TAG, "Unregistering the Package Intent receiver");
            }
            getContext().unregisterReceiver(this.mPackageObserver);
            this.mPackageObserver = null;
        }
    }

    @Override // android.support.v4.content.Loader
    protected void onStartLoading() {
        Log.i(TAG, "Starting to load the apps list");
        if (this.mAppInfos != null) {
            if (DEBUG) {
                Log.d(TAG, "We've got some data ready, delivering it immediately");
            }
            deliverResult(this.mAppInfos);
        }
        if (this.mPackageObserver == null) {
            if (DEBUG) {
                Log.d(TAG, "Registering the Package Intent receiver");
            }
            this.mPackageObserver = new PackageIntentReceiver(this);
        }
        boolean applyNewConfig = this.mLastConfig.applyNewConfig(getContext().getResources());
        if (takeContentChanged() || this.mAppInfos == null || applyNewConfig) {
            if (DEBUG) {
                Log.d(TAG, "Forcing a load after a relevant configuration change");
            }
            forceLoad();
        }
    }

    @Override // android.support.v4.content.Loader
    protected void onStopLoading() {
        Log.i(TAG, "Trying to stop the loading operation");
        cancelLoad();
    }
}
