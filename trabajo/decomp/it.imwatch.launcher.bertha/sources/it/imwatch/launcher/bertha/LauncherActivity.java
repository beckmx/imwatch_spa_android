package it.imwatch.launcher.bertha;

import android.app.Dialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.support.v4.app.Fragment;
import android.support.v4.app.FragmentActivity;
import android.support.v4.view.ViewPager;
import android.support.v4.view.accessibility.AccessibilityEventCompat;
import android.util.Log;
import android.view.KeyEvent;
import android.widget.Toast;
import com.viewpagerindicator.UnderlinePageIndicator;
import it.imwatch.common.TurnOnBluetoothDialog;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.common.util.PhoneNumberHelpers;
import it.imwatch.launcher.bertha.adapters.FragmentPagerAdapter;
import it.imwatch.launcher.bertha.fragments.CallLogFragment;
import it.imwatch.launcher.bertha.fragments.ClockHomeFragment;
import it.imwatch.launcher.bertha.fragments.DrawerFragment;
import it.imwatch.rtlhelper.RTLHelper;
import it.kynetics.imwatch.iws.IwsInterface;
import it.kynetics.imwatch.iws.utils.BindServiceManager;
import it.kynetics.imwatch.iws.utils.ImWatchServiceConnection;
import java.util.ArrayList;

/* loaded from: classes.dex */
public class LauncherActivity extends FragmentActivity {
    private static final String AUTOSTART_DISCOVERY_KEY = "autostart_bt_discovery";
    private static final String BLUETOOTH_SETTINGS_CLASS = "it.kynetics.imwatch.iws.activities.BluetoothActivity";
    private static final int DIALOG_BLUETOOTH_POWER_FOR_CALL = 5;
    public static final String EXTRA_STARTUP_FRAGMENT = "startup_fragment";
    public static final int FRAGMENT_CALL_LOG = 0;
    public static final int FRAGMENT_INDEX_CLOCK = 1;
    public static final int FRAGMENT_INDEX_DRAWER = 2;
    private static final String IMWATCHSERVICE_PACKAGE = "it.kynetics.imwatch.iws";
    private FragmentPagerAdapter mFragmentAdapter;
    private ArrayList<Fragment> mFragments;
    private IwsInterface mImWatchSvc;
    private ViewPager mPager;
    private String mPendingCallNumber;
    private static final String TAG = LauncherActivity.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();
    private final BindServiceManager<ImWatchServiceConnection> mBindMgr = new BindServiceManager<>(new ImWatchServiceConnection() { // from class: it.imwatch.launcher.bertha.LauncherActivity.1
        @Override // it.kynetics.imwatch.iws.utils.ImWatchServiceConnection, android.content.ServiceConnection
        public void onServiceConnected(ComponentName componentName, IBinder iBinder) {
            super.onServiceConnected(componentName, iBinder);
            LauncherActivity.this.mImWatchSvc = super.getImWatchService();
        }

        @Override // it.kynetics.imwatch.iws.utils.ImWatchServiceConnection, android.content.ServiceConnection
        public void onServiceDisconnected(ComponentName componentName) {
            super.onServiceDisconnected(componentName);
            Toast.makeText(LauncherActivity.this, RTLHelper.convert(LauncherActivity.this.getString(R.string.error_service_disconnected)), 1).show();
            new Thread(new RestartServiceRunnable()).run();
        }
    });
    private ViewPager.OnPageChangeListener mPageChangeListener = new ViewPager.OnPageChangeListener() { // from class: it.imwatch.launcher.bertha.LauncherActivity.2
        @Override // android.support.v4.view.ViewPager.OnPageChangeListener
        public void onPageScrollStateChanged(int i) {
        }

        @Override // android.support.v4.view.ViewPager.OnPageChangeListener
        public void onPageScrolled(int i, float f, int i2) {
        }

        @Override // android.support.v4.view.ViewPager.OnPageChangeListener
        public void onPageSelected(int i) {
            if (LauncherActivity.DEBUG) {
                Log.d(LauncherActivity.TAG, "ViewPager page " + LauncherActivity.this.mPager.getCurrentItem() + " selected.");
            }
            if (LauncherActivity.this.mPager.getCurrentItem() == 0) {
                ((CallLogFragment) LauncherActivity.this.mFragmentAdapter.getItem(0)).setAllAcknowledged();
            }
        }
    };

    private class RestartServiceRunnable implements Runnable {
        private RestartServiceRunnable() {
        }

        @Override // java.lang.Runnable
        public void run() {
            int i;
            int i2 = 10;
            while (i2 > 0 && !LauncherActivity.this.bindService(LauncherActivity.this.mBindMgr.getServiceIntent(), LauncherActivity.this.mBindMgr.getServiceConn(), 1)) {
                try {
                    i = i2 - 1;
                } catch (InterruptedException e) {
                    i = i2;
                }
                try {
                    Log.v(LauncherActivity.TAG, "Unable to restart i'm Watch Service. Retries left: " + i2);
                    Thread.sleep(1000L);
                    i2 = i;
                } catch (InterruptedException e2) {
                    Log.d(LauncherActivity.TAG, "Service restarter interrupted");
                    i2 = i;
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void callNumber(String str) {
        if (!isServiceBound()) {
            Toast.makeText(this, RTLHelper.convert(getString(R.string.service_disconnected)), 1).show();
            Log.w(TAG, "Unable to place a call as requested: i'm Watch Service is not connected.");
            return;
        }
        try {
            if (this.mImWatchSvc.getPreferredPhoneName() == null) {
                Log.i(TAG, "No BT preferred device");
                Toast.makeText(this, getString(R.string.no_preferred_phone), 1).show();
            } else if (this.mImWatchSvc.isHfrmConnected()) {
                this.mImWatchSvc.dialPhoneNumber(str);
            } else {
                Toast.makeText(this, RTLHelper.convert(getString(R.string.device_disconnected)), 1).show();
                Log.w(TAG, "Unable to download address book as requested: the PBA profile is not connected.");
            }
        } catch (RemoteException e) {
            Toast.makeText(this, RTLHelper.convert(getString(R.string.call_error)), 1).show();
            throw new AssertionError();
        }
    }

    private Dialog createBluetoothPowerDialogForCall() {
        return new TurnOnBluetoothDialog(this, this.mImWatchSvc, new TurnOnBluetoothDialog.OnBluetoothCallback() { // from class: it.imwatch.launcher.bertha.LauncherActivity.5
            @Override // it.imwatch.common.TurnOnBluetoothDialog.OnBluetoothCallback
            public void onBluetoothOn() {
                if (LauncherActivity.this.mPendingCallNumber != null) {
                    Log.i(LauncherActivity.TAG, "Bluetooth was turned on to call " + PhoneNumberHelpers.getPhoneNumberSafe(LauncherActivity.this.mPendingCallNumber));
                    LauncherActivity.this.callNumber(LauncherActivity.this.mPendingCallNumber);
                }
            }

            @Override // it.imwatch.common.TurnOnBluetoothDialog.OnBluetoothCallback
            public void onUserCancel(boolean z) {
                Log.d(LauncherActivity.TAG, "Bluetooth is OFF for downloading contacts");
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void setPreferredHome(ComponentName componentName) {
        PackageManager packageManager = getPackageManager();
        ArrayList arrayList = new ArrayList();
        Intent intent = new Intent("android.intent.action.MAIN", (Uri) null);
        intent.addCategory("android.intent.category.HOME");
        if (packageManager.resolveActivity(intent, 0).activityInfo.packageName.equals(getComponentName().getPackageName())) {
            if (VERBOSE) {
                Log.v(TAG, "No need to override the default Launcher");
                return;
            }
            return;
        }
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

    public void callNumberIfBluetoothIsOn(String str) {
        this.mPendingCallNumber = null;
        try {
            if (this.mImWatchSvc.isBluetoothOn()) {
                callNumber(str);
            } else {
                this.mPendingCallNumber = str;
                showDialog(5);
            }
        } catch (RemoteException e) {
            Log.e(TAG, "Error while checking Bluetooth status", e);
        }
    }

    public boolean isServiceBound() {
        return this.mBindMgr.getServiceConn() != null && this.mBindMgr.getServiceConn().isBound();
    }

    @Override // android.support.v4.app.FragmentActivity, android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        setContentView(R.layout.main_launcher);
        this.mPager = (ViewPager) findViewById(R.id.pager);
        this.mPager.setOffscreenPageLimit(2);
        this.mFragments = new ArrayList<>(2);
        this.mFragments.add(new CallLogFragment());
        this.mFragments.add(new ClockHomeFragment());
        this.mFragments.add(new DrawerFragment());
        this.mFragmentAdapter = new FragmentPagerAdapter(getSupportFragmentManager(), this.mFragments);
        this.mPager.setAdapter(this.mFragmentAdapter);
        UnderlinePageIndicator underlinePageIndicator = (UnderlinePageIndicator) findViewById(R.id.indicator);
        underlinePageIndicator.setViewPager(this.mPager);
        underlinePageIndicator.setOnPageChangeListener(this.mPageChangeListener);
        this.mPager.setCurrentItem(1);
        try {
            if (getIntent().getBooleanExtra(AUTOSTART_DISCOVERY_KEY, false)) {
                Log.d(TAG, "Starting Bluetooth settings...");
                ComponentName componentName = new ComponentName(IMWATCHSERVICE_PACKAGE, BLUETOOTH_SETTINGS_CLASS);
                Intent intent = new Intent();
                intent.setAction("android.intent.action.MAIN");
                intent.setComponent(componentName);
                intent.setFlags(268435456);
                startActivity(intent);
            }
        } catch (NullPointerException e) {
        }
        onNewIntent(getIntent());
    }

    @Override // android.app.Activity
    protected Dialog onCreateDialog(int i) {
        switch (i) {
            case 5:
                return createBluetoothPowerDialogForCall();
            default:
                return super.onCreateDialog(i);
        }
    }

    @Override // android.support.v4.app.FragmentActivity, android.app.Activity, android.view.KeyEvent.Callback
    public boolean onKeyDown(int i, KeyEvent keyEvent) {
        if (i != 4 && i != 3) {
            return super.onKeyDown(i, keyEvent);
        }
        this.mPager.setCurrentItem(1, true);
        return true;
    }

    @Override // android.support.v4.app.FragmentActivity, android.app.Activity
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent == null) {
            if (DEBUG) {
                Log.d(TAG, "NULL intent received. Starting with/going to the central Fragment.");
            }
            runOnUiThread(new Runnable() { // from class: it.imwatch.launcher.bertha.LauncherActivity.4
                @Override // java.lang.Runnable
                public void run() {
                    LauncherActivity.this.onKeyDown(4, null);
                }
            });
            return;
        }
        Log.d(TAG, "New intent received.\n" + intent.toString());
        int intExtra = intent.getIntExtra(EXTRA_STARTUP_FRAGMENT, -1);
        if (intExtra >= 0 && intExtra < this.mFragmentAdapter.getCount()) {
            if (DEBUG) {
                Log.d(TAG, "EXTRA_STARTUP_FRAGMENT received. Value: " + intExtra);
            }
            this.mPager.setCurrentItem(intExtra, hasWindowFocus());
        } else {
            if ((intent.getFlags() & 4194304) != 4194304) {
                this.mPager.setCurrentItem(1, true);
                return;
            }
            if (DEBUG) {
                Log.d(TAG, "EXTRA_STARTUP_FRAGMENT not received. Starting with the central Fragment.");
            }
            this.mPager.setCurrentItem(1);
        }
    }

    @Override // android.support.v4.app.FragmentActivity, android.app.Activity
    protected void onPause() {
        super.onPause();
        try {
            unbindService(this.mBindMgr.getServiceConn());
        } catch (Exception e) {
        }
    }

    @Override // android.support.v4.app.FragmentActivity, android.app.Activity
    protected void onResume() {
        super.onResume();
        ((DrawerFragment) this.mFragments.get(2)).loadAllData();
        Thread thread = new Thread(new Runnable() { // from class: it.imwatch.launcher.bertha.LauncherActivity.3
            @Override // java.lang.Runnable
            public void run() {
                Log.d(LauncherActivity.TAG, "Setting the new default Launcher");
                LauncherActivity.this.setPreferredHome(LauncherActivity.this.getComponentName());
            }
        });
        thread.setPriority(1);
        thread.run();
        bindService(this.mBindMgr.getServiceIntent(), this.mBindMgr.getServiceConn(), 1);
    }
}
