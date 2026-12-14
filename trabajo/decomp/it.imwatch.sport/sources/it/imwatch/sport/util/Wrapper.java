package it.imwatch.sport.util;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.IBinder;
import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.sport.activities.MainActivity;
import it.imwatch.sport.bluetooth.BluetoothRemoteDevice;
import it.imwatch.sport.bluetooth.DeviceManager;
import it.imwatch.sport.bluetooth.SdpInspector;
import it.imwatch.sport.bluetooth.spp.SppManager;
import it.imwatch.sport.util.SppService;
import it.kynetics.imwatch.iws.IwsConstants;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;

/* loaded from: classes.dex */
public class Wrapper {
    private static final String PREFERRED_DEVICE_KEY = "last_preferred_device";
    public static final int RESEARCH_ALREADY_IN_PROGRESS = -10047;
    private static final int SEARCH_DISCOVERY_DURATION = 8;
    private static final String SHARED_PREFS = "it.imwatch.sport";
    private static DeviceManager deviceManager;
    private static Context mContext;
    private static MainActivity mMainActivity;
    private static SppManager sppManager;
    private BluetoothAddress lastConnectedAddress;
    private int lastConnectedPort;
    private BluetoothAddress lastDevice;
    private SppService.LocalBinder spp_service;
    public static boolean isConnected = false;
    private static final String TAG = Wrapper.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static BluetoothRemoteDevice[] allDevices = new BluetoothRemoteDevice[0];
    private boolean stoppedRequest = false;
    private boolean isSearching = false;
    private ServiceConnection mConnection = new ServiceConnection() { // from class: it.imwatch.sport.util.Wrapper.1
        @Override // android.content.ServiceConnection
        public void onServiceConnected(ComponentName className, IBinder service) {
            if (Wrapper.DEBUG) {
                Log.i(Wrapper.TAG, "Service connected");
            }
            Wrapper.this.spp_service = (SppService.LocalBinder) service;
            Wrapper.this.spp_service.init(Wrapper.sppManager, Wrapper.this);
            Wrapper.this.spp_service.initReaderRunner(Wrapper.sppManager, Wrapper.this);
            Wrapper.mMainActivity.startFragmentActivity();
            Wrapper.this.spp_service.startReadingThread();
        }

        @Override // android.content.ServiceConnection
        public void onServiceDisconnected(ComponentName arg0) {
        }
    };

    public Wrapper(Context context, MainActivity activity) {
        mMainActivity = activity;
        mContext = activity.getApplicationContext();
        init();
    }

    public void disposeDeviceManager() {
        deviceManager.dispose();
    }

    public void init() {
        sppManager = new SppManager(this);
        deviceManager = new DeviceManager(this);
        SharedPreferences prefs = mContext.getSharedPreferences(SHARED_PREFS, 0);
        String address = prefs.getString(PREFERRED_DEVICE_KEY, null);
        this.lastDevice = address != null ? new BluetoothAddress(address) : null;
        mandatoryChecks();
    }

    public boolean isThePreferredDevice(BluetoothAddress address) {
        return address.equals(this.lastDevice);
    }

    public void mandatoryChecks() {
        boolean btOn = deviceManager.isBluetoothOn();
        if (!btOn) {
            Log.i(TAG, "BT is off. Nothig to do here");
            mMainActivity.showBluetoothOff();
        }
    }

    public void pairWithDevice(BluetoothAddress address) {
        if (this.lastDevice == null || !isThePreferredDevice(address)) {
            changePin(new byte[]{49, 50, 51, 52});
            if (deviceManager.pairWithRemoteDevice(address)) {
                showLoadingDialog();
                return;
            } else {
                showConnectionError();
                return;
            }
        }
        if (DEBUG) {
            Log.i(TAG, "Already paired with device " + address + "; Only connecting...");
        }
        pairingEnded(address, true, 0, true);
    }

    private void showLoadingDialog() {
        mMainActivity.showLoadingDialog();
    }

    public void dismissLoadingDialog() {
        mMainActivity.dismissLoadingDialog();
    }

    private BluetoothRemoteDevice[] cleanArrayFromDuplicates(BluetoothRemoteDevice[] devices) {
        Set<BluetoothRemoteDevice> tmp = new LinkedHashSet<>();
        for (BluetoothRemoteDevice each : devices) {
            if (each != null && each.getName() != null && each.getName().length() > 0) {
                tmp.add(each);
            }
        }
        BluetoothRemoteDevice[] output = new BluetoothRemoteDevice[tmp.size()];
        int i = 0;
        Iterator i$ = tmp.iterator();
        while (i$.hasNext()) {
            output[i] = i$.next();
            i++;
        }
        return output;
    }

    private void updateLoadingDialog() {
        mMainActivity.showConnectingDialog();
    }

    public void dismissConnectingDialog() {
        mMainActivity.dismissConnectingDialog();
    }

    public void pairingEnded(BluetoothAddress address, boolean success, int authentication, boolean sameThread) {
        if (sameThread) {
            if (DEBUG) {
                Log.i(TAG, "Already paired. Trying to connect...");
            }
        } else if (DEBUG) {
            Log.i(TAG, "Pairing success: " + success + " Autentication Return Code: " + authentication);
        }
        if (success) {
            dismissLoadingDialog();
            updateLoadingDialog();
            if (!address.equals(this.lastDevice)) {
                saveLastDevice(address);
            }
            SdpInspector.BtSupport support = deviceManager.queryRemoteDeviceServices(address);
            if (support == null) {
                dismissConnectingDialog();
                showConnectionError();
            }
            if (support.SPP_PORT != -1) {
                boolean result = tryConnect(address, support.SPP_PORT);
                if (!result) {
                    dismissConnectingDialog();
                    showConnectionError();
                    return;
                }
                return;
            }
            if (DEBUG) {
                Log.w(TAG, "This device doesn't support serial port profile");
            }
            mMainActivity.dismissAnyDialog();
            mMainActivity.showNoSupport();
            return;
        }
        if (DEBUG) {
            Log.e(TAG, "Pairing failed: " + success + " Autentication Return Code: " + authentication);
        }
        switch (authentication) {
            case 5:
                if (DEBUG) {
                    Log.w(TAG, "Wrong pin? Trying with the default one");
                }
                pairWithDevice(address);
                break;
            default:
                dismissLoadingDialog();
                showConnectionError();
                break;
        }
    }

    private void changePin(byte[] pin) {
        Intent intent = new Intent(IwsConstants.PIN_CHANGE_ACTION);
        Bundle b = new Bundle();
        b.putByteArray(IwsConstants.PIN_CHANGE_BUNDLE_KEY, pin);
        intent.putExtras(b);
        mContext.sendBroadcast(intent);
    }

    private void saveLastDevice(BluetoothAddress address) {
        SharedPreferences prefs = mContext.getSharedPreferences(SHARED_PREFS, 0);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString(PREFERRED_DEVICE_KEY, address.toString());
        this.lastDevice = address;
        if (DEBUG) {
            Log.i(TAG, "Saved device " + address.toString() + " as the preferred device");
        }
        editor.commit();
    }

    public boolean tryConnect(BluetoothAddress address, int port) {
        if (DEBUG) {
            Log.i(TAG, "Connecting to the SPP profile of device: " + address.toString());
        }
        return sppManager.connectRemoteDevice(address, port);
    }

    public void showConnectionError() {
        mMainActivity.showConnectionError();
    }

    public void searchNewDevices() {
        this.stoppedRequest = false;
        int result = deviceManager.searchNewDevices(8);
        if (result != 0) {
            if (DEBUG) {
                Log.e(TAG, "Can not search for new devices: " + result);
            }
            if (result == -10047) {
                deviceManager.stopSearching();
                return;
            }
            return;
        }
        this.isSearching = true;
    }

    public void stopSearching(boolean force) {
        if (force) {
            this.stoppedRequest = true;
        }
        deviceManager.stopSearching();
    }

    public void addNewDevice(BluetoothRemoteDevice device) {
        BluetoothRemoteDevice[] newArray = new BluetoothRemoteDevice[allDevices.length + 1];
        if (isThePreferredDevice(device.getAddress())) {
            for (int i = 0; i < allDevices.length; i++) {
                newArray[i + 1] = allDevices[i];
            }
            newArray[0] = device;
        } else {
            for (int i2 = 0; i2 < allDevices.length; i2++) {
                newArray[i2] = allDevices[i2];
            }
            newArray[allDevices.length] = device;
        }
        allDevices = newArray;
        allDevices = cleanArrayFromDuplicates(allDevices);
        refreshList();
    }

    public Context getContext() {
        return mContext;
    }

    public void searchNewDevicesEnded() {
        this.isSearching = false;
        if (!this.stoppedRequest) {
            searchNewDevices();
        } else if (DEBUG) {
            Log.d(TAG, "Asking to force stop the searching process");
        }
    }

    public boolean isSearching() {
        return this.isSearching;
    }

    public void refreshRemoteList() {
        allDevices = deviceManager.getAllDevices();
        refreshList();
    }

    public void refreshList() {
        mMainActivity.setDevicesListAdapter(allDevices);
    }

    public void disconnectedEvent() {
        isConnected = false;
        refreshList();
    }

    public void connectedEvent(BluetoothAddress address, int port) {
        this.lastConnectedAddress = address;
        this.lastConnectedPort = port;
        isConnected = true;
        Intent intent = new Intent(mContext, (Class<?>) SppService.class);
        mContext.bindService(intent, this.mConnection, 1);
    }

    public boolean isThePreferredDeviceConnected() {
        return isConnected;
    }

    public SppManager getSppManager() {
        return sppManager;
    }

    public void setSppManager(SppManager sppManager2) {
        sppManager = sppManager2;
    }

    public void catchReaderException() {
        disconnectDevice();
        Thread t = new Thread(new Runnable() { // from class: it.imwatch.sport.util.Wrapper.2
            @Override // java.lang.Runnable
            public void run() {
                try {
                    Thread.sleep(2000L);
                    Wrapper.this.connectDevice();
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
            }
        });
        t.start();
    }

    public void stopReadingThread() {
        if (this.spp_service != null) {
            this.spp_service.stopReadingThread();
        } else if (DEBUG) {
            Log.w(TAG, "Service binder is null");
        }
    }

    public void connectDevice() {
        if (DEBUG) {
            Log.i(TAG, "Connecting to the device [" + this.lastConnectedAddress + "] at port [" + this.lastConnectedPort + "]");
        }
        sppManager.connectRemoteDevice(this.lastConnectedAddress, this.lastConnectedPort);
    }

    public void disconnectDevice() {
        if (DEBUG) {
            Log.i(TAG, "Disconnecting device...");
        }
        sppManager.disconnectDevice();
    }

    public boolean isConnected() {
        return isConnected;
    }
}
