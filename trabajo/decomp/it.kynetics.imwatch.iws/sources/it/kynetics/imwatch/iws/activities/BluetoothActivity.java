package it.kynetics.imwatch.iws.activities;

import android.R;
import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.os.RemoteException;
import android.preference.CheckBoxPreference;
import android.preference.Preference;
import android.preference.PreferenceActivity;
import android.preference.PreferenceCategory;
import android.util.Log;
import it.kynetics.imwatch.iws.ImWatchService;
import it.kynetics.imwatch.iws.devm.DevmHelper;
import it.kynetics.imwatch.iws.exc.IwsCodedException;
import it.kynetics.imwatch.iws.exc.IwsException;
import it.kynetics.imwatch.iws.utils.BluetoothAdapterPowerStatus;
import it.kynetics.imwatch.iws.utils.GraphicError;
import it.kynetics.imwatch.iws.utils.ProfilesConnectionStatus;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/* loaded from: classes.dex */
public final class BluetoothActivity extends PreferenceActivity {
    static final /* synthetic */ boolean $assertionsDisabled;
    private static final ComponentName SERVICE_COMPONENT;
    private static final String TAG;
    private Preference mBtAdapterName;
    private Preference mBtChangeDevice;
    private PreferenceCategory mBtDeviceList;
    private CheckBoxPreference mBtEnabled;
    private BluetoothFacadeInteface mBtFacadeIface;
    private BluetoothAdapterPowerStatus mBtStatus;
    private DevmHelper mDevmHelper;
    private boolean mOnChangeBtStaus;
    private final ExecutorService mExecutor = Executors.newSingleThreadExecutor();
    private final Object mSyncToken = new Object();
    private final BluetoothCallbackInterface mBtCallbackIface = new BluetoothCallbackInterface() { // from class: it.kynetics.imwatch.iws.activities.BluetoothActivity.1
        /* JADX INFO: Access modifiers changed from: private */
        public void refreshList() {
            try {
                BluetoothActivity.this.refreshList();
                BluetoothActivity.this.refreshEnable();
            } catch (RemoteException e) {
                BluetoothActivity.this.showErrorToast(e);
            }
        }

        @Override // it.kynetics.imwatch.iws.activities.BluetoothCallbackInterface
        public void powerStatusChanged(BluetoothAdapterPowerStatus bluetoothAdapterPowerStatus) {
            synchronized (BluetoothActivity.this.mSyncToken) {
                BluetoothActivity.this.mOnChangeBtStaus = false;
                BluetoothActivity.this.mBtStatus = bluetoothAdapterPowerStatus;
            }
            if (bluetoothAdapterPowerStatus == BluetoothAdapterPowerStatus.ON) {
                try {
                    BluetoothActivity.this.refreshList();
                } catch (RemoteException e) {
                    BluetoothActivity.this.showErrorToast(e);
                }
            }
            BluetoothActivity.this.refreshEnable();
        }

        @Override // it.kynetics.imwatch.iws.activities.BluetoothCallbackInterface
        public void refreshDevicesList() {
            try {
                BluetoothActivity.this.refreshList();
            } catch (RemoteException e) {
                e.printStackTrace();
            }
        }

        @Override // it.kynetics.imwatch.iws.activities.BluetoothCallbackInterface
        public void refreshFinished() {
            new Thread(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.BluetoothActivity.1.1
                @Override // java.lang.Runnable
                public void run() {
                    try {
                        Thread.sleep(5000L);
                    } catch (InterruptedException e) {
                        e.printStackTrace();
                    }
                    refreshList();
                }
            }).start();
        }
    };
    private final ServiceConnection mServiceConnection = new ServiceConnection() { // from class: it.kynetics.imwatch.iws.activities.BluetoothActivity.2
        private ImWatchService.LocalBinder mBinder;

        @Override // android.content.ServiceConnection
        public void onServiceConnected(ComponentName componentName, IBinder iBinder) {
            this.mBinder = (ImWatchService.LocalBinder) iBinder;
            BluetoothActivity.this.handleOnServiceConnected(iBinder);
        }

        @Override // android.content.ServiceConnection
        public void onServiceDisconnected(ComponentName componentName) {
            this.mBinder.setBluetoothActivityHandler(null);
            BluetoothActivity.this.mBtFacadeIface = null;
        }
    };
    private Handler mHandler = new Handler() { // from class: it.kynetics.imwatch.iws.activities.BluetoothActivity.3
        @Override // android.os.Handler
        public void handleMessage(Message message) {
            switch (message.what) {
                case 3:
                    BluetoothActivity.this.repaintBtDevice();
                    break;
            }
            for (int i = 0; i < BluetoothActivity.this.mBtDeviceList.getPreferenceCount(); i++) {
                BluetootDevicePreference bluetootDevicePreference = (BluetootDevicePreference) BluetoothActivity.this.mBtDeviceList.getPreference(i);
                if (ProfilesConnectionStatus.hasHfpToConnect() || ProfilesConnectionStatus.hasPanToConnect() || ProfilesConnectionStatus.hasMapToConnect()) {
                    bluetootDevicePreference.setWarning(true);
                    BluetoothActivity.this.mBtDeviceList.removePreference(bluetootDevicePreference);
                    BluetoothActivity.this.mBtDeviceList.addPreference(bluetootDevicePreference);
                } else {
                    bluetootDevicePreference.setWarning(false);
                    BluetoothActivity.this.mBtDeviceList.removePreference(bluetootDevicePreference);
                    BluetoothActivity.this.mBtDeviceList.addPreference(bluetootDevicePreference);
                }
            }
        }
    };

    static {
        $assertionsDisabled = !BluetoothActivity.class.desiredAssertionStatus();
        TAG = BluetoothActivity.class.getSimpleName();
        SERVICE_COMPONENT = new ComponentName("it.kynetics.imwatch.iws", "it.kynetics.imwatch.iws.ImWatchService");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void _refreshEnable() {
        synchronized (this.mSyncToken) {
            if (this.mOnChangeBtStaus) {
                this.mBtEnabled.setSummary("...");
            } else {
                this.mBtEnabled.setSummary(displayBluetoothStatus(this.mBtStatus));
            }
            boolean z = !this.mOnChangeBtStaus;
            this.mBtEnabled.setEnabled(z);
            boolean z2 = z && this.mBtStatus == BluetoothAdapterPowerStatus.ON;
            this.mBtDeviceList.setEnabled(z2);
            this.mBtChangeDevice.setEnabled(z2);
            for (int i = 0; i < this.mBtDeviceList.getPreferenceCount(); i++) {
                Preference preference = this.mBtDeviceList.getPreference(i);
                if (getString(R.string.unknownName).contentEquals(preference.getTitle())) {
                    preference.setEnabled(false);
                } else {
                    preference.setEnabled(z2);
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void _repaintBtDeviceList() {
        if (getPreferredAddress().length() <= 0 || getPreferredName().length() <= 0) {
            getPreferenceScreen().removePreference(this.mBtDeviceList);
            this.mBtChangeDevice.setTitle(it.kynetics.imwatch.iws.R.string.bluetooth_now_visible);
            this.mBtChangeDevice.setSummary(it.kynetics.imwatch.iws.R.string.bluetooth_now_visible_summary);
            this.mBtChangeDevice.setEnabled(false);
            return;
        }
        getPreferenceScreen().addPreference(this.mBtDeviceList);
        this.mBtDeviceList.removeAll();
        this.mBtDeviceList.addPreference(new BluetootDevicePreference(this, getPreferredAddress(), getPreferredName()));
        getPreferenceScreen().addPreference(this.mBtChangeDevice);
        this.mBtChangeDevice.setTitle(it.kynetics.imwatch.iws.R.string.bluetooth_change_device_title);
        this.mBtChangeDevice.setSummary(it.kynetics.imwatch.iws.R.string.bluetooth_change_device_summary);
        this.mBtChangeDevice.setEnabled(true);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void changePreferredDevice() {
        this.mBtChangeDevice.setTitle(it.kynetics.imwatch.iws.R.string.bluetooth_now_visible);
        this.mBtChangeDevice.setSummary(it.kynetics.imwatch.iws.R.string.bluetooth_now_visible_summary);
        try {
            this.mDevmHelper.disconnectAll();
        } catch (IwsException e) {
            Log.e(TAG, "Cannot disconnect the preferred device");
            e.printStackTrace();
        }
        this.mDevmHelper.resetPreferredDevice();
        repaintBtDevice();
    }

    private String displayBluetoothStatus(BluetoothAdapterPowerStatus bluetoothAdapterPowerStatus) {
        switch (bluetoothAdapterPowerStatus) {
            case OFF:
                return getString(it.kynetics.imwatch.iws.R.string.bluetooth_off);
            case ON:
                return getString(it.kynetics.imwatch.iws.R.string.bluetooth_on);
            default:
                if ($assertionsDisabled) {
                    return null;
                }
                throw new AssertionError();
        }
    }

    private String getPreferredAddress() {
        String str;
        Set<String> keySet = this.mDevmHelper.getPreferredDeviceSimple().keySet();
        return (keySet == null || keySet.size() == 0 || (str = (String) keySet.toArray()[0]) == null) ? "" : str;
    }

    private String getPreferredName() {
        String str;
        Set<String> keySet = this.mDevmHelper.getPreferredDeviceSimple().keySet();
        return (keySet == null || keySet.size() == 0 || (str = this.mDevmHelper.getPreferredDeviceSimple().get(keySet.toArray()[0])) == null) ? "" : str;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void handleOnServiceConnected(IBinder iBinder) {
        this.mBtFacadeIface = ((ImWatchService.LocalBinder) iBinder).getBluetoothFacade();
        ((ImWatchService.LocalBinder) iBinder).setBluetoothActivityHandler(this.mHandler);
        this.mDevmHelper = ((ImWatchService.LocalBinder) iBinder).getDevmHelper();
        try {
            if (this.mDevmHelper.getDevicePowerStatus() == BluetoothAdapterPowerStatus.ON && !this.mDevmHelper.setDiscoverable(true)) {
                Log.e(TAG, "Cannot change discoverable mode (Has the BT just rebooted?)");
            }
        } catch (IwsCodedException e) {
            Log.e(TAG, "Error while trying to detemine BT power status to decide wether to set it discoverable");
        }
        this.mBtFacadeIface.addCallbackHandler(this.mBtCallbackIface);
        try {
            synchronized (this.mSyncToken) {
                this.mBtStatus = this.mBtFacadeIface.getAdapterPowerStatus();
                if (this.mBtStatus == BluetoothAdapterPowerStatus.ON) {
                    refreshList();
                }
            }
            refreshEnable();
        } catch (RemoteException e2) {
            showErrorToast(e2);
        } catch (IwsCodedException e3) {
            showErrorToast(e3);
        }
        this.mBtAdapterName.setSummary(this.mBtFacadeIface.getImWatchAdapterName());
        _repaintBtDeviceList();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void refreshEnable() {
        runOnUiThread(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.BluetoothActivity.8
            @Override // java.lang.Runnable
            public void run() {
                BluetoothActivity.this._refreshEnable();
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void refreshList() throws RemoteException {
        repaintBtDevice();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void repaintBtDevice() {
        runOnUiThread(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.BluetoothActivity.7
            @Override // java.lang.Runnable
            public void run() {
                BluetoothActivity.this._repaintBtDeviceList();
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showErrorToast(Exception exc) {
        GraphicError.showErrorToast(this, exc);
    }

    @Override // android.preference.PreferenceActivity, android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        super.addPreferencesFromResource(it.kynetics.imwatch.iws.R.xml.settings_bluetooth);
        getWindow().addFlags(128);
        this.mBtEnabled = (CheckBoxPreference) findPreference(getString(it.kynetics.imwatch.iws.R.string.bt_enabled));
        this.mBtAdapterName = findPreference(getString(it.kynetics.imwatch.iws.R.string.bt_name));
        this.mBtDeviceList = (PreferenceCategory) findPreference(getString(it.kynetics.imwatch.iws.R.string.bt_device_list));
        this.mBtChangeDevice = findPreference(getString(it.kynetics.imwatch.iws.R.string.bt_change_device));
        this.mBtChangeDevice.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() { // from class: it.kynetics.imwatch.iws.activities.BluetoothActivity.4
            @Override // android.preference.Preference.OnPreferenceClickListener
            public boolean onPreferenceClick(Preference preference) {
                BluetoothActivity.this.changePreferredDevice();
                return false;
            }
        });
        findPreference(getString(it.kynetics.imwatch.iws.R.string.bt_advanced_preferences)).setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() { // from class: it.kynetics.imwatch.iws.activities.BluetoothActivity.5
            @Override // android.preference.Preference.OnPreferenceClickListener
            public boolean onPreferenceClick(Preference preference) {
                BluetoothActivity.this.startActivity(new Intent(BluetoothActivity.this.getApplicationContext(), (Class<?>) BluetoothAdvancedActivity.class));
                return false;
            }
        });
        this.mBtEnabled.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() { // from class: it.kynetics.imwatch.iws.activities.BluetoothActivity.6
            @Override // android.preference.Preference.OnPreferenceClickListener
            public boolean onPreferenceClick(Preference preference) {
                synchronized (BluetoothActivity.this.mSyncToken) {
                    BluetoothActivity.this.mOnChangeBtStaus = true;
                    BluetoothActivity.this.refreshEnable();
                    final boolean z = preference.getSharedPreferences().getBoolean(preference.getKey(), false);
                    String str = BluetoothActivity.TAG;
                    Object[] objArr = new Object[1];
                    objArr[0] = z ? "on" : "off";
                    Log.d(str, String.format("Asking to turn Bluetooth %s...", objArr));
                    ProfilesConnectionStatus.setBluetoothEnabled(z);
                    BluetoothActivity.this.mExecutor.execute(new Runnable() { // from class: it.kynetics.imwatch.iws.activities.BluetoothActivity.6.1
                        @Override // java.lang.Runnable
                        public void run() {
                            try {
                                BluetoothActivity.this.mBtFacadeIface.setAdapterPowerStatus(z ? BluetoothAdapterPowerStatus.ON : BluetoothAdapterPowerStatus.OFF);
                            } catch (IwsException e) {
                                BluetoothActivity.this.mOnChangeBtStaus = false;
                                BluetoothActivity.this.showErrorToast(e);
                            }
                        }
                    });
                }
                return true;
            }
        });
    }

    @Override // android.preference.PreferenceActivity, android.app.ListActivity, android.app.Activity
    protected void onDestroy() {
        if (!this.mDevmHelper.setDiscoverable(false)) {
            Log.e(TAG, "Cannot change discoverable mode");
        }
        super.onDestroy();
    }

    @Override // android.app.Activity
    protected void onStart() {
        super.onStart();
        Intent intent = new Intent();
        intent.setComponent(SERVICE_COMPONENT);
        intent.putExtra("sourceClassName", BluetoothActivity.class.getName());
        bindService(intent, this.mServiceConnection, 1);
    }

    @Override // android.preference.PreferenceActivity, android.app.Activity
    protected void onStop() {
        this.mBtFacadeIface.removeCallbackHandler(this.mBtCallbackIface);
        super.unbindService(this.mServiceConnection);
        super.onStop();
    }
}
