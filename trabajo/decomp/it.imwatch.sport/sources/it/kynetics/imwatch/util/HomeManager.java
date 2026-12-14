package it.kynetics.imwatch.util;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;

/* loaded from: classes.dex */
public class HomeManager {
    private static final String TAG = HomeManager.class.getSimpleName();

    public static void setPreferredHome(Context context, ComponentName componentName) {
        if (context == null) {
            Log.e(TAG, "Couldn't set " + componentName + " as the preferred launcher: null Context");
            return;
        }
        PackageManager pm = context.getPackageManager();
        ArrayList<ComponentName> components = new ArrayList<>();
        Intent intentHome = new Intent("android.intent.action.MAIN", (Uri) null);
        intentHome.addCategory("android.intent.category.HOME");
        List<ResolveInfo> pkgAppsListHome = pm.queryIntentActivities(intentHome, 0);
        for (ResolveInfo info : pkgAppsListHome) {
            ComponentName component = new ComponentName(info.activityInfo.packageName, info.activityInfo.name);
            pm.clearPackagePreferredActivities(info.activityInfo.packageName);
            components.add(component);
        }
        IntentFilter filter = new IntentFilter();
        filter.addAction("android.intent.action.MAIN");
        filter.addCategory("android.intent.category.HOME");
        filter.addCategory("android.intent.category.DEFAULT");
        ComponentName[] strArray = new ComponentName[components.size()];
        components.toArray(strArray);
        try {
            pm.addPreferredActivity(filter, 1048576, strArray, componentName);
        } catch (Exception e) {
            Log.e(TAG, "Couldn't set " + componentName + " as the preferred launcher", e);
        }
    }
}
