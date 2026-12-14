package it.imwatch.launcher.bertha.utils;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;

/* loaded from: classes.dex */
public class QuickApp {
    private String mActivityName;
    private long mId;
    private String mPackageName;

    public QuickApp(long j, AppInfo appInfo) {
        this.mId = j;
        this.mPackageName = appInfo.getResolveInfo().activityInfo.applicationInfo.packageName;
        this.mActivityName = appInfo.getResolveInfo().activityInfo.name;
    }

    public QuickApp(long j, String str, String str2) {
        this.mId = j;
        this.mPackageName = str;
        this.mActivityName = str2;
    }

    public String getActivityName() {
        return this.mActivityName;
    }

    public long getId() {
        return this.mId;
    }

    public String getPackageName() {
        return this.mPackageName;
    }

    public void setActivityName(String str) {
        this.mActivityName = str;
    }

    public void setId(long j) {
        this.mId = j;
    }

    public void setPackageName(String str) {
        this.mPackageName = str;
    }

    public AppInfo toAppInfo(PackageManager packageManager) {
        Intent intent = new Intent("android.intent.action.MAIN", (Uri) null);
        intent.addCategory("android.intent.category.LAUNCHER");
        intent.setComponent(new ComponentName(this.mPackageName, this.mActivityName));
        ResolveInfo resolveActivity = packageManager.resolveActivity(intent, 0);
        if (resolveActivity == null) {
            return null;
        }
        return new AppInfo(resolveActivity, packageManager);
    }

    public String toString() {
        return this.mPackageName;
    }
}
