package it.imwatch.sport.bluetooth;

import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import com.stonestreetone.bluetopiapm.DEVM;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.sport.bluetooth.BluetoothClass;
import it.imwatch.sport.util.Wrapper;
import java.util.EnumSet;

/* loaded from: classes.dex */
public class DevmEventCallbackAdapter implements DEVM.EventCallback {
    private static Wrapper mWrapper;
    private static final String TAG = DevmEventCallbackAdapter.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();

    public DevmEventCallbackAdapter(Wrapper wrapper) {
        mWrapper = wrapper;
    }

    public void devicePoweredOffEvent() {
        Log.d(TAG, "devicePoweredOffEvent");
    }

    public void devicePoweredOnEvent() {
        Log.d(TAG, "devicePoweredOnEvent");
    }

    public void devicePoweringOffEvent(int poweringOffTimeout) {
        Log.d(TAG, "devicePoweringOffEvent. poweringOffTimeout = " + poweringOffTimeout);
    }

    public void discoveryStartedEvent() {
        Log.d(TAG, "Discovery process has started");
    }

    public void discoveryStoppedEvent() {
        Log.d(TAG, "Discovery process has finished");
        mWrapper.searchNewDevicesEnded();
    }

    public void localDevicePropertiesChangedEvent(DEVM.LocalDeviceProperties localProperties, EnumSet<DEVM.LocalPropertyField> changedFields) {
    }

    public void remoteDeviceAuthenticationStatusEvent(BluetoothAddress remoteDevice, int status) {
        Log.d(TAG, "remoteDeviceAuthenticationStatusEvent");
    }

    public void remoteDeviceConnectionStatusEvent(BluetoothAddress remoteDevice, int status) {
        Log.d(TAG, "remoteDeviceConnectionStatusEvent");
    }

    public void remoteDeviceDeletedEvent(BluetoothAddress remoteDevice) {
        Log.d(TAG, "remoteDeviceDeletedEvent");
    }

    public void remoteDeviceEncryptionStatusEvent(BluetoothAddress remoteDevice, int status) {
        Log.d(TAG, "remoteDeviceEncryptionStatusEvent");
    }

    public void remoteDeviceFoundEvent(DEVM.RemoteDeviceProperties properties) {
        int deviceClass = BluetoothClass.Device.Major.getDeviceMajor(properties.classOfDevice);
        if (deviceClass != 7936) {
            if (DEBUG) {
                Log.i(TAG, "Device: " + properties.deviceAddress + " is not a wearable link");
            }
        } else if (properties.deviceName.length() > 0) {
            Log.w(TAG, "Found new device: " + properties.deviceName);
            BluetoothRemoteDevice device = new BluetoothRemoteDevice(properties.deviceAddress, properties.deviceName);
            mWrapper.addNewDevice(device);
        } else if (DEBUG) {
            Log.i(TAG, "Device: " + properties.deviceAddress + " has no name");
        }
    }

    public void remoteDevicePairingStatusEvent(BluetoothAddress remoteDevice, boolean success, int authenticationStatus) {
        mWrapper.pairingEnded(remoteDevice, success, authenticationStatus, false);
    }

    public void remoteDevicePropertiesChangedEvent(DEVM.RemoteDeviceProperties remoteProperties, EnumSet<DEVM.RemotePropertyField> changedFields) {
    }

    public void remoteDevicePropertiesStatusEvent(boolean success, DEVM.RemoteDeviceProperties deviceProperties) {
        Log.d(TAG, "remoteDevicePropertiesStatusEvent");
    }

    public void remoteDeviceServicesStatusEvent(BluetoothAddress remoteDevice, boolean success) {
        Log.d(TAG, "remoteDeviceServicesStatusEvent");
        DeviceManager.isUpdatingServices = false;
    }

    public void deviceScanStartedEvent() {
    }

    public void deviceScanStoppedEvent() {
    }

    public void remoteLowEnergyDeviceAddressChangedEvent(BluetoothAddress PriorResolvableDeviceAddress, BluetoothAddress CurrentResolvableDeviceAddress) {
    }

    public void remoteLowEnergyDeviceServicesStatusEvent(BluetoothAddress remoteDevice, boolean success) {
    }
}
