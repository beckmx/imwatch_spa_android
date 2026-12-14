package it.imwatch.sport.bluetooth;

import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import com.stonestreetone.bluetopiapm.DEVM;
import com.stonestreetone.bluetopiapm.ServerNotReachableException;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.sport.bluetooth.BluetoothClass;
import it.imwatch.sport.bluetooth.SdpInspector;
import it.imwatch.sport.util.Wrapper;

/* loaded from: classes.dex */
public class DeviceManager {
    private static final int MASK_COD_EVERYTHING = 0;
    private static DEVM devm;
    private static Wrapper mWrapper;
    private static final String TAG = DeviceManager.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    public static boolean isUpdatingServices = false;

    public DeviceManager(Wrapper wrapper) {
        mWrapper = wrapper;
        try {
            devm = new DEVM(new DevmEventCallbackAdapter(wrapper));
        } catch (ServerNotReachableException e) {
            e.printStackTrace();
        }
    }

    public boolean isBluetoothOn() {
        acquireLock();
        int returnCode = devm.queryDevicePowerState();
        releaseLock();
        switch (returnCode) {
            case 0:
                break;
            case 1:
                break;
            default:
                Log.e(TAG, "Can not determine BT power state");
                break;
        }
        return false;
    }

    public void dispose() {
        acquireLock();
        devm.dispose();
        releaseLock();
    }

    public BluetoothRemoteDevice[] getAllDevices() {
        BluetoothAddress[] bluetoothAddressArr = new BluetoothAddress[0];
        acquireLock();
        BluetoothAddress[] address = devm.queryRemoteDeviceList(DEVM.RemoteDeviceFilter.ALL_DEVICES, 0);
        releaseLock();
        BluetoothRemoteDevice[] devices = new BluetoothRemoteDevice[address.length];
        for (int i = 0; i < address.length; i++) {
            acquireLock();
            DEVM.RemoteDeviceProperties properties = devm.queryRemoteDeviceProperties(address[i], false);
            releaseLock();
            int deviceClass = BluetoothClass.Device.Major.getDeviceMajor(properties.classOfDevice);
            if (properties.deviceName == null) {
                if (DEBUG) {
                    Log.i(TAG, "Device [" + properties.deviceAddress + "] has no name");
                }
            } else if (deviceClass != 7936) {
                if (DEBUG) {
                    Log.i(TAG, "Device [" + properties.deviceAddress + "] is not a wearable link");
                }
            } else {
                Log.d(TAG, "Device found: " + properties.deviceAddress);
                devices[i] = new BluetoothRemoteDevice(properties.deviceAddress, properties.deviceName);
            }
        }
        return devices;
    }

    public BluetoothRemoteDevice[] getPairedDevices() {
        BluetoothAddress[] bluetoothAddressArr = new BluetoothAddress[0];
        acquireLock();
        BluetoothAddress[] address = devm.queryRemoteDeviceList(DEVM.RemoteDeviceFilter.CURRENTLY_PAIRED, 0);
        releaseLock();
        BluetoothRemoteDevice[] devices = new BluetoothRemoteDevice[address.length];
        for (int i = 0; i < address.length; i++) {
            acquireLock();
            DEVM.RemoteDeviceProperties properties = devm.queryRemoteDeviceProperties(address[i], false);
            releaseLock();
            Log.d(TAG, "Device paired found: " + properties.deviceAddress);
            devices[i] = new BluetoothRemoteDevice(address[i], properties.deviceName);
        }
        return devices;
    }

    public BluetoothRemoteDevice[] getUnPairedDevices() {
        BluetoothAddress[] bluetoothAddressArr = new BluetoothAddress[0];
        acquireLock();
        BluetoothAddress[] address = devm.queryRemoteDeviceList(DEVM.RemoteDeviceFilter.CURRENTLY_UNPAIRED, 0);
        releaseLock();
        BluetoothRemoteDevice[] devices = new BluetoothRemoteDevice[address.length];
        for (int i = 0; i < address.length; i++) {
            acquireLock();
            DEVM.RemoteDeviceProperties properties = devm.queryRemoteDeviceProperties(address[i], false);
            releaseLock();
            Log.d(TAG, "Device unpaired found: " + properties.deviceAddress);
            devices[i] = new BluetoothRemoteDevice(address[i], properties.deviceName);
        }
        return devices;
    }

    public BluetoothRemoteDevice[] getCurrentConnectedDevices() {
        BluetoothAddress[] bluetoothAddressArr = new BluetoothAddress[0];
        acquireLock();
        BluetoothAddress[] address = devm.queryRemoteDeviceList(DEVM.RemoteDeviceFilter.CURRENTLY_CONNECTED, 0);
        releaseLock();
        BluetoothRemoteDevice[] devices = new BluetoothRemoteDevice[address.length];
        for (int i = 0; i < address.length; i++) {
            acquireLock();
            DEVM.RemoteDeviceProperties properties = devm.queryRemoteDeviceProperties(address[i], false);
            releaseLock();
            Log.d(TAG, "Device connected found: " + properties.deviceAddress);
            devices[i] = new BluetoothRemoteDevice(address[i], properties.deviceName);
        }
        return devices;
    }

    public boolean pairWithRemoteDevice(BluetoothAddress address) {
        int returnCode = devm.pairWithRemoteDevice(address, true);
        switch (returnCode) {
            case 0:
                Log.i(TAG, "Succesfully pairing request sent");
                return true;
            default:
                Log.w(TAG, "Error sending the pairing request: " + returnCode);
                return false;
        }
    }

    public int searchNewDevices(int duration) {
        acquireLock();
        int result = devm.startDeviceDiscovery(duration);
        releaseLock();
        if (result != 0) {
            Log.e(TAG, "Discovery process cannot start: " + result);
        } else if (DEBUG) {
            Log.i(TAG, "Discovery process has succesfully started");
        }
        return result;
    }

    public int stopSearching() {
        acquireLock();
        int returnCode = devm.stopDeviceDiscovery();
        releaseLock();
        return returnCode;
    }

    public SdpInspector.BtSupport queryRemoteDeviceServices(BluetoothAddress btaddr) {
        acquireLock();
        byte[] rawData = devm.queryRemoteDeviceServicesRaw(btaddr);
        releaseLock();
        if (DEBUG) {
            Log.i(TAG, "Requesting info for device: " + btaddr.toString());
        }
        if (rawData == null) {
            acquireLock();
            int errorCode = devm.updateRemoteDeviceServices(btaddr);
            releaseLock();
            if (errorCode != 0) {
                Log.e(TAG, "There was an error updating remote device services: " + errorCode);
            }
            if (DEBUG) {
                Log.d(TAG, "Waiting for the updating remote services to receive a callback");
            }
            isUpdatingServices = true;
            for (int timeout = 3; isUpdatingServices && timeout > 0; timeout--) {
                try {
                    Thread.sleep(1000L);
                } catch (InterruptedException e) {
                }
            }
            acquireLock();
            rawData = devm.queryRemoteDeviceServicesRaw(btaddr);
            releaseLock();
        }
        try {
            SdpInspector.BtSupport bts = SdpInspector.findBtSupport(rawData);
            return bts;
        } catch (Exception e2) {
            return null;
        }
    }

    private void acquireLock() {
        while (!devm.acquireLock()) {
            try {
                Thread.sleep(200L);
            } catch (InterruptedException e) {
                throw new AssertionError();
            }
        }
    }

    private void releaseLock() {
        devm.releaseLock();
    }
}
