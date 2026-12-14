package it.imwatch.launcher.bertha.utils;

import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

/* loaded from: classes.dex */
public class AppInfo implements Comparable<AppInfo> {
    private final ResolveInfo.DisplayNameComparator mComparator;
    private Drawable mIcon;
    private CharSequence mLabel;
    private final PackageManager mPm;
    private final ResolveInfo mResolveInfo;
    private final Object mIconLock = new Object();
    private final Object mLabelLock = new Object();

    public AppInfo(ResolveInfo resolveInfo, PackageManager packageManager) {
        if (packageManager == null) {
            throw new NullPointerException("The PackageManager cannot be null.");
        }
        if (resolveInfo == null) {
            throw new NullPointerException("The ResolveInfo cannot be null.");
        }
        this.mResolveInfo = resolveInfo;
        this.mComparator = new ResolveInfo.DisplayNameComparator(packageManager);
        this.mPm = packageManager;
    }

    @Override // java.lang.Comparable
    public int compareTo(AppInfo appInfo) {
        return this.mComparator.compare(this.mResolveInfo, appInfo.mResolveInfo);
    }

    public Drawable getIcon() {
        Drawable drawable;
        synchronized (this.mIconLock) {
            if (this.mIcon == null) {
                this.mIcon = this.mResolveInfo.loadIcon(this.mPm);
            }
            drawable = this.mIcon;
        }
        return drawable;
    }

    public CharSequence getLabel() {
        CharSequence charSequence;
        synchronized (this.mLabelLock) {
            if (this.mLabel == null) {
                this.mLabel = this.mResolveInfo.loadLabel(this.mPm);
            }
            charSequence = this.mLabel;
        }
        return charSequence;
    }

    public PackageManager getPackageManager() {
        return this.mPm;
    }

    public String getPackageName() {
        return this.mResolveInfo.activityInfo.packageName;
    }

    public ResolveInfo getResolveInfo() {
        return this.mResolveInfo;
    }

    public String toString() {
        return (String) getLabel();
    }
}
