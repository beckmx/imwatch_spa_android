package it.imwatch.launcher.bertha.utils;

import android.content.Context;
import android.util.Log;
import it.imwatch.common.util.DebugHelper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/* loaded from: classes.dex */
public class WatchesListLoader extends AppsListLoader {
    public static final String IMWATCH_WATCH_CATEGORY = "it.imwatch.category.WATCH";
    private static final String TAG = WatchesListLoader.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();

    public WatchesListLoader(Context context) {
        super(context);
    }

    @Override // it.imwatch.launcher.bertha.utils.AppsListLoader, android.support.v4.content.AsyncTaskLoader
    public List<AppInfo> loadInBackground() {
        if (DEBUG) {
            Log.d(TAG, "Loading watches data");
        }
        ArrayList<AppInfo> drawerAppsList = AppsListUtil.getDrawerAppsList(getContext(), IMWATCH_WATCH_CATEGORY);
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
}
