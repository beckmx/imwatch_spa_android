package it.imwatch.launcher.bertha.fragments;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.support.v4.app.Fragment;
import android.support.v4.app.FragmentActivity;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.launcher.bertha.R;
import it.imwatch.launcher.bertha.utils.AppInfo;
import it.imwatch.launcher.bertha.utils.AppsListUtil;
import it.imwatch.launcher.bertha.views.DashboardLayout;
import it.imwatch.launcher.bertha.views.IconView;

/* loaded from: classes.dex */
public class FixedAppsFragment extends Fragment {
    private FragmentActivity mActivity;
    private final BroadcastReceiver mApplicationsReceiver = new ApplicationsIntentReceiver();
    IconView[] mIcons = new IconView[4];
    DashboardLayout mRootLayout;
    private static final String TAG = FixedAppsFragment.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();
    private static final String[] SHORTCUT_PACKAGES = {"it.kynetics.imwatch.settings", "it.kynetics.imwatch.iws", "it.kynetics.imwatch.watch", "it.imwatch.contacts"};
    private static final String[] SHORTCUT_CLASSES = {"it.kynetics.imwatch.settings.SettingsActivity", "it.kynetics.imwatch.iws.activities.BluetoothActivity", "it.kynetics.imwatch.watch.WatchActivity", "it.imwatch.contacts.CallLogLauncherActivity"};

    private class ApplicationsIntentReceiver extends BroadcastReceiver {
        private ApplicationsIntentReceiver() {
        }

        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            FixedAppsFragment.this.checkFixedApps();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void checkFixedApps() {
        int i = 0;
        for (IconView iconView : this.mIcons) {
            if (!AppsListUtil.isActivityAvailable(iconView.getAppInfo())) {
                Log.d(TAG, "The app has become unavailable! Icon index: " + i);
                iconView.unbindFromApp();
            }
            i++;
        }
    }

    private void registerIntentReceiver() {
        IntentFilter intentFilter = new IntentFilter("android.intent.action.PACKAGE_REMOVED");
        intentFilter.addAction("android.intent.action.PACKAGE_CHANGED");
        intentFilter.addDataScheme("package");
        getActivity().registerReceiver(this.mApplicationsReceiver, intentFilter);
    }

    private void setIconsData() {
        PackageManager packageManager = this.mActivity.getPackageManager();
        AppInfo appInfo = null;
        int[] iArr = {R.id.icon_settings, R.id.icon_bluetooth, R.id.icon_watch, R.id.icon_call_log};
        for (int i = 0; i < SHORTCUT_PACKAGES.length; i++) {
            if (VERBOSE) {
                Log.v(TAG, "Setting icon " + i + " to " + SHORTCUT_CLASSES[i]);
            }
            try {
                appInfo = new AppInfo(AppsListUtil.generateShortcutResolveInfo(packageManager, SHORTCUT_PACKAGES[i], SHORTCUT_CLASSES[i]), packageManager);
            } catch (Exception e) {
                Log.e(TAG, "Unable to find a fixed app! If you uninstalled it and are reading this, you should feel very bad about it. Also, the launcher could crash anytime: it's your fault.\n\t> Package: " + SHORTCUT_PACKAGES[i] + "\n\t> Activity name: " + SHORTCUT_CLASSES[i]);
            }
            if (this.mIcons[i] == null) {
                this.mIcons[i] = (IconView) this.mRootLayout.findViewById(iArr[i]);
            }
            if (appInfo != null) {
                this.mIcons[i].setAppInfo(appInfo);
                appInfo = null;
            } else {
                this.mIcons[i].unbindFromApp();
            }
        }
    }

    @Override // android.support.v4.app.Fragment
    public void onAttach(Activity activity) {
        super.onAttach(activity);
        this.mActivity = (FragmentActivity) activity;
    }

    @Override // android.support.v4.app.Fragment
    public View onCreateView(LayoutInflater layoutInflater, ViewGroup viewGroup, Bundle bundle) {
        this.mRootLayout = (DashboardLayout) layoutInflater.inflate(R.layout.frag_fixedicons, (ViewGroup) null, false);
        setIconsData();
        return this.mRootLayout;
    }

    @Override // android.support.v4.app.Fragment
    public void onPause() {
        super.onPause();
        getActivity().unregisterReceiver(this.mApplicationsReceiver);
    }

    @Override // android.support.v4.app.Fragment
    public void onResume() {
        super.onResume();
        registerIntentReceiver();
        checkFixedApps();
    }
}
