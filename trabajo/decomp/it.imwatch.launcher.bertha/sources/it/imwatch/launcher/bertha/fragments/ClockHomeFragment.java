package it.imwatch.launcher.bertha.fragments;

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
import android.widget.Toast;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.launcher.bertha.R;
import it.imwatch.launcher.bertha.utils.AppInfo;
import it.imwatch.launcher.bertha.utils.AppsListUtil;
import it.imwatch.launcher.bertha.utils.QuickApp;
import it.imwatch.launcher.bertha.utils.QuickAppsDataSource;
import it.imwatch.launcher.bertha.views.DigitalClockView;
import it.imwatch.launcher.bertha.views.IconView;

/* loaded from: classes.dex */
public class ClockHomeFragment extends Fragment {
    private QuickAppChooserDialog mAppChooserDialog;
    private DigitalClockView mDigitalClockView;
    private static final String TAG = ClockHomeFragment.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();
    private final IconView[] mQuickIcons = new IconView[3];
    private final BroadcastReceiver mApplicationsReceiver = new ApplicationsIntentReceiver();

    private class ApplicationsIntentReceiver extends BroadcastReceiver {
        private ApplicationsIntentReceiver() {
        }

        @Override // android.content.BroadcastReceiver
        public void onReceive(Context context, Intent intent) {
            ClockHomeFragment.this.loadQuickApps();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean handleOnQuickIconLongClick(View view) {
        int i = 2;
        if (view.getId() == R.id.quick_icon_1) {
            i = 0;
        } else if (view.getId() == R.id.quick_icon_2) {
            i = 1;
        } else if (view.getId() == R.id.digital_clock) {
            i = 3;
        }
        if (i == 3) {
            this.mAppChooserDialog = new WatchChooserDialog(this, i);
        } else {
            this.mAppChooserDialog = new QuickAppChooserDialog(this, i);
        }
        this.mAppChooserDialog.show(getActivity().getSupportFragmentManager(), "QuickAppChooser");
        return true;
    }

    private void loadDefaultClockApp(FragmentActivity fragmentActivity, QuickAppsDataSource quickAppsDataSource, QuickApp[] quickAppArr, PackageManager packageManager) {
        AppInfo appInfo = null;
        if (quickAppArr.length == QuickAppsDataSource.getDefaultAppsCount() && quickAppArr[3] != null) {
            appInfo = quickAppArr[3].toAppInfo(packageManager);
        }
        if (appInfo == null) {
            if (DEBUG) {
                Log.v(TAG, "Couldn't resolve the clock app! Falling back to the default one...");
            }
            QuickApp defaultForPosition = quickAppsDataSource.getDefaultForPosition(3);
            appInfo = defaultForPosition.toAppInfo(packageManager);
            if (appInfo == null) {
                Log.e(TAG, "The default watch is not installed!\n\t> Package: " + defaultForPosition.getPackageName() + "\n\t> Activity: " + defaultForPosition.getActivityName());
                appInfo = AppsListUtil.getEmergencyRandomAppInfo(fragmentActivity);
                QuickApp quickApp = new QuickApp(defaultForPosition.getId(), appInfo);
                Log.i(TAG, "The emergency fallback app is: " + appInfo.getPackageName());
                defaultForPosition = quickApp;
            }
            quickAppsDataSource.updateQuickApp(defaultForPosition);
        }
        this.mDigitalClockView.setAppInfo(appInfo);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void loadQuickApps() {
        if (this.mAppChooserDialog != null) {
            this.mAppChooserDialog.dismiss();
        }
        Log.i(TAG, "Loading quickapps");
        FragmentActivity activity = getActivity();
        QuickAppsDataSource quickAppsDataSource = new QuickAppsDataSource(activity);
        quickAppsDataSource.open();
        QuickApp[] loadQuickApps = quickAppsDataSource.loadQuickApps();
        int i = 0;
        PackageManager packageManager = activity.getPackageManager();
        for (IconView iconView : this.mQuickIcons) {
            if (DEBUG) {
                Log.v(TAG, "Loading the quickapp at position " + i);
            }
            AppInfo appInfo = loadQuickApps[i].toAppInfo(packageManager);
            if (appInfo == null) {
                if (DEBUG) {
                    Log.v(TAG, "Couldn't resolve the quickapp! Falling back to the default one...");
                }
                QuickApp defaultForPosition = quickAppsDataSource.getDefaultForPosition(i);
                appInfo = defaultForPosition.toAppInfo(packageManager);
                if (appInfo == null) {
                    Log.e(TAG, "The default app " + i + " is not installed!\n\t> Package: " + defaultForPosition.getPackageName() + "\n\t> Activity: " + defaultForPosition.getActivityName());
                    appInfo = AppsListUtil.getEmergencyRandomAppInfo(activity);
                    QuickApp quickApp = new QuickApp(defaultForPosition.getId(), appInfo);
                    Log.i(TAG, "The emergency fallback app is: " + appInfo.getPackageName());
                    defaultForPosition = quickApp;
                }
                quickAppsDataSource.updateQuickApp(defaultForPosition);
            }
            iconView.setAppInfo(appInfo);
            iconView.setLabel("");
            i++;
        }
        loadDefaultClockApp(activity, quickAppsDataSource, loadQuickApps, packageManager);
        quickAppsDataSource.close();
    }

    private void registerIntentReceiver() {
        IntentFilter intentFilter = new IntentFilter("android.intent.action.PACKAGE_REMOVED");
        intentFilter.addAction("android.intent.action.PACKAGE_CHANGED");
        intentFilter.addDataScheme("package");
        getActivity().registerReceiver(this.mApplicationsReceiver, intentFilter);
    }

    @Override // android.support.v4.app.Fragment
    public void onActivityCreated(Bundle bundle) {
        super.onActivityCreated(bundle);
        loadQuickApps();
    }

    @Override // android.support.v4.app.Fragment
    public View onCreateView(LayoutInflater layoutInflater, ViewGroup viewGroup, Bundle bundle) {
        View inflate = layoutInflater.inflate(R.layout.frag_center_clock, viewGroup, false);
        this.mQuickIcons[0] = (IconView) inflate.findViewById(R.id.quick_icon_1);
        this.mQuickIcons[1] = (IconView) inflate.findViewById(R.id.quick_icon_2);
        this.mQuickIcons[2] = (IconView) inflate.findViewById(R.id.quick_icon_3);
        this.mDigitalClockView = (DigitalClockView) inflate.findViewById(R.id.digital_clock);
        View.OnLongClickListener onLongClickListener = new View.OnLongClickListener() { // from class: it.imwatch.launcher.bertha.fragments.ClockHomeFragment.1
            @Override // android.view.View.OnLongClickListener
            public boolean onLongClick(View view) {
                return ClockHomeFragment.this.handleOnQuickIconLongClick(view);
            }
        };
        this.mQuickIcons[0].setOnLongClickListener(onLongClickListener);
        this.mQuickIcons[1].setOnLongClickListener(onLongClickListener);
        this.mQuickIcons[2].setOnLongClickListener(onLongClickListener);
        this.mDigitalClockView.setOnLongClickListener(onLongClickListener);
        this.mQuickIcons[0].setLabelVisible(false);
        this.mQuickIcons[1].setLabelVisible(false);
        this.mQuickIcons[2].setLabelVisible(false);
        return inflate;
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
    }

    public void setQuickApp(int i, AppInfo appInfo) {
        QuickAppsDataSource quickAppsDataSource = new QuickAppsDataSource(getActivity());
        try {
            try {
                quickAppsDataSource.open();
                quickAppsDataSource.updateQuickApp(new QuickApp(i, appInfo));
                if (i == 3) {
                    this.mDigitalClockView.setAppInfo(appInfo);
                } else {
                    this.mQuickIcons[i].setAppInfo(appInfo);
                }
                if (quickAppsDataSource.isOpen()) {
                    quickAppsDataSource.close();
                }
            } catch (Exception e) {
                Log.e(TAG, "Error while setting a quick app.", e);
                Toast.makeText(getActivity(), R.string.activity_not_found, 0).show();
                if (quickAppsDataSource.isOpen()) {
                    quickAppsDataSource.close();
                }
            }
        } catch (Throwable th) {
            if (quickAppsDataSource.isOpen()) {
                quickAppsDataSource.close();
            }
            throw th;
        }
    }
}
