package it.imwatch.launcher.bertha.utils;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.util.Log;
import it.imwatch.common.util.DebugHelper;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/* loaded from: classes.dex */
public class AppsListUtil {
    private static final String PACKAGE_IMWATCH = "it.imwatch";
    private static final String PACKAGE_KYNETICS_IMWATCH = "it.kynetics.imwatch";
    private static final String TAG = AppsListUtil.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();
    private static final String[] PACKAGE_BLACKLIST = {"com.android", "it.kynetics.imwatch.iws"};
    private static final String[] PACKAGE_LAUNCHERS_WHITELIST = {"it.kynetics.imwatch.watch"};

    public static ResolveInfo generateShortcutResolveInfo(PackageManager packageManager, String str, String str2) {
        Intent intent = new Intent("android.intent.action.MAIN", (Uri) null);
        intent.setClassName(str, str2);
        ArrayList arrayList = new ArrayList(packageManager.queryIntentActivities(intent, 0));
        if (arrayList.isEmpty()) {
            return null;
        }
        return (ResolveInfo) arrayList.get(0);
    }

    public static ArrayList<AppInfo> getDrawerAppsList(Context context, String... strArr) {
        Log.i(TAG, "Retrieving drawer apps list");
        PackageManager packageManager = context.getPackageManager();
        Intent intent = new Intent("android.intent.action.MAIN", (Uri) null);
        intent.addCategory("android.intent.category.LAUNCHER");
        if (strArr != null) {
            for (String str : strArr) {
                intent.addCategory(str);
            }
        }
        ArrayList arrayList = new ArrayList(packageManager.queryIntentActivities(intent, 0));
        removeLaunchers(packageManager, arrayList);
        ArrayList arrayList2 = new ArrayList(arrayList.size());
        Iterator it2 = arrayList.iterator();
        while (it2.hasNext()) {
            ResolveInfo resolveInfo = (ResolveInfo) it2.next();
            if (shouldShowInDrawer(resolveInfo)) {
                if (VERBOSE) {
                    Log.v(TAG, "ADDING the app entry: " + resolveInfo.activityInfo.packageName);
                }
                arrayList2.add(resolveInfo);
            }
        }
        return wrapResolveInfoList(context, arrayList2);
    }

    public static AppInfo getEmergencyRandomAppInfo(Context context) {
        return getDrawerAppsList(context, new String[0]).get((int) (Math.random() * r0.size()));
    }

    public static boolean isActivityAvailable(AppInfo appInfo) {
        if (appInfo == null) {
            return false;
        }
        PackageManager packageManager = appInfo.getPackageManager();
        ActivityInfo activityInfo = appInfo.getResolveInfo().activityInfo;
        ComponentName componentName = new ComponentName(activityInfo.packageName, activityInfo.name);
        Intent intent = new Intent("android.intent.action.MAIN", (Uri) null);
        intent.addCategory("android.intent.category.LAUNCHER");
        intent.setComponent(componentName);
        intent.setFlags(335544320);
        return packageManager.resolveActivity(intent, 0) != null;
    }

    private static boolean isBlacklistedPackage(String str) {
        for (String str2 : PACKAGE_BLACKLIST) {
            if (str.startsWith(str2)) {
                return true;
            }
        }
        return false;
    }

    private static void removeLaunchers(PackageManager packageManager, ArrayList<ResolveInfo> arrayList) {
        Intent intent = new Intent("android.intent.action.MAIN", (Uri) null);
        intent.addCategory("android.intent.category.HOME");
        List<ResolveInfo> queryIntentActivities = packageManager.queryIntentActivities(intent, 0);
        for (String str : PACKAGE_LAUNCHERS_WHITELIST) {
            for (int size = queryIntentActivities.size() - 1; size >= 0; size--) {
                if (queryIntentActivities.get(size).activityInfo.packageName.equals(str)) {
                    if (VERBOSE) {
                        Log.v(TAG, "Whitelisted launcher found: " + str);
                    }
                    queryIntentActivities.remove(size);
                }
            }
        }
        Iterator<ResolveInfo> it2 = queryIntentActivities.iterator();
        while (it2.hasNext()) {
            String str2 = it2.next().activityInfo.packageName;
            for (int size2 = arrayList.size() - 1; size2 >= 0; size2--) {
                String str3 = arrayList.get(size2).activityInfo.packageName;
                if (str3.startsWith(str2)) {
                    if (VERBOSE) {
                        Log.v(TAG, "Ignoring the app entry: " + str3 + " (launcher)");
                    }
                    arrayList.remove(size2);
                }
            }
        }
    }

    private static boolean shouldShowInDrawer(ResolveInfo resolveInfo) {
        String str = resolveInfo.activityInfo.packageName;
        if (isBlacklistedPackage(str)) {
            if (!VERBOSE) {
                return false;
            }
            Log.v(TAG, "Ignoring the app entry: " + str + " (blacklisted)");
            return false;
        }
        boolean z = (resolveInfo.activityInfo.flags & 1) != 0;
        boolean startsWith = str.startsWith(PACKAGE_KYNETICS_IMWATCH);
        boolean startsWith2 = str.startsWith(PACKAGE_IMWATCH);
        boolean z2 = !z || startsWith || startsWith2;
        if (VERBOSE) {
            Log.v(TAG, String.format("Checking package %s:\n\t> isSystemApp: %s, isKyneticsApp: %s, isImWatchApp: %s\n\t> Should show in drawer: %s", str, Boolean.valueOf(z), Boolean.valueOf(startsWith), Boolean.valueOf(startsWith2), Boolean.valueOf(z2)));
        }
        return z2;
    }

    private static ArrayList<AppInfo> wrapResolveInfoList(Context context, List<ResolveInfo> list) {
        if (DEBUG) {
            Log.i(TAG, "Resolving the apps list");
        }
        ArrayList<AppInfo> arrayList = new ArrayList<>(list.size());
        PackageManager packageManager = context.getPackageManager();
        Iterator<ResolveInfo> it2 = list.iterator();
        while (it2.hasNext()) {
            arrayList.add(new AppInfo(it2.next(), packageManager));
        }
        return arrayList;
    }
}
