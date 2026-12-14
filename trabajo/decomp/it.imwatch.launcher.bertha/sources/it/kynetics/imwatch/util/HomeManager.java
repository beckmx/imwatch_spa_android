package it.kynetics.imwatch.util;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.support.v4.view.accessibility.AccessibilityEventCompat;
import android.util.Log;
import java.util.ArrayList;

/* loaded from: classes.dex */
public class HomeManager {
    private static final String TAG = HomeManager.class.getSimpleName();

    public static void setPreferredHome(Context context, ComponentName componentName) {
        if (context == null) {
            Log.e(TAG, "Couldn't set " + componentName + " as the preferred launcher: null Context");
            return;
        }
        PackageManager packageManager = context.getPackageManager();
        ArrayList arrayList = new ArrayList();
        Intent intent = new Intent("android.intent.action.MAIN", (Uri) null);
        intent.addCategory("android.intent.category.HOME");
        for (ResolveInfo resolveInfo : packageManager.queryIntentActivities(intent, 0)) {
            ComponentName componentName2 = new ComponentName(resolveInfo.activityInfo.packageName, resolveInfo.activityInfo.name);
            packageManager.clearPackagePreferredActivities(resolveInfo.activityInfo.packageName);
            arrayList.add(componentName2);
        }
        IntentFilter intentFilter = new IntentFilter();
        intentFilter.addAction("android.intent.action.MAIN");
        intentFilter.addCategory("android.intent.category.HOME");
        intentFilter.addCategory("android.intent.category.DEFAULT");
        ComponentName[] componentNameArr = new ComponentName[arrayList.size()];
        arrayList.toArray(componentNameArr);
        try {
            packageManager.addPreferredActivity(intentFilter, AccessibilityEventCompat.TYPE_TOUCH_INTERACTION_START, componentNameArr, componentName);
        } catch (Exception e) {
            Log.e(TAG, "Couldn't set " + componentName + " as the preferred launcher", e);
        }
    }
}
