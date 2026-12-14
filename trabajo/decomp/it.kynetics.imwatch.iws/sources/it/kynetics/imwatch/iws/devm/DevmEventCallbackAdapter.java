package it.kynetics.imwatch.iws.devm;

import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import com.stonestreetone.bluetopiapm.DEVM;
import java.util.EnumSet;

/* loaded from: classes.dex */
public class DevmEventCallbackAdapter implements DEVM.EventCallback {
    private static final String TAG = DevmEventCallbackAdapter.class.getSimpleName();

    public void devicePoweredOffEvent() {
        Log.d(TAG, "devicePoweredOffEvent");
    }

    public void devicePoweredOnEvent() {
        Log.d(TAG, "devicePoweredOnEvent");
    }

    public void devicePoweringOffEvent(int i) {
        Log.d(TAG, "devicePoweringOffEvent. poweringOffTimeout = " + i);
    }

    public void deviceScanStartedEvent() {
        Log.d(TAG, "deviceScanStartedEvent");
    }

    public void deviceScanStoppedEvent() {
        Log.d(TAG, "deviceScanStoppedEvent");
    }

    public void discoveryStartedEvent() {
        Log.d(TAG, "discoveryStartedEvent");
    }

    public void discoveryStoppedEvent() {
        Log.d(TAG, "discoveryStoppedEvent");
    }

    public void localDevicePropertiesChangedEvent(DEVM.LocalDeviceProperties localDeviceProperties, EnumSet<DEVM.LocalPropertyField> enumSet) {
        Log.d(TAG, "localDevicePropertiesChangedEvent");
    }

    public void remoteDeviceAuthenticationStatusEvent(BluetoothAddress bluetoothAddress, int i) {
        Log.d(TAG, "remoteDeviceAuthenticationStatusEvent");
    }

    public void remoteDeviceConnectionStatusEvent(BluetoothAddress bluetoothAddress, int i) {
        Log.d(TAG, "remoteDeviceConnectionStatusEvent");
    }

    public void remoteDeviceDeletedEvent(BluetoothAddress bluetoothAddress) {
        Log.d(TAG, "remoteDeviceDeletedEvent");
    }

    public void remoteDeviceEncryptionStatusEvent(BluetoothAddress bluetoothAddress, int i) {
        Log.d(TAG, "remoteDeviceEncryptionStatusEvent");
    }

    public void remoteDeviceFoundEvent(DEVM.RemoteDeviceProperties remoteDeviceProperties) {
        Log.d(TAG, "remoteDeviceFoundEvent");
    }

    public void remoteDevicePairingStatusEvent(BluetoothAddress bluetoothAddress, boolean z, int i) {
        Log.d(TAG, "remoteDevicePairingStatusEvent. success = " + z + ", auth status = " + i);
    }

    public void remoteDevicePropertiesChangedEvent(DEVM.RemoteDeviceProperties remoteDeviceProperties, EnumSet<DEVM.RemotePropertyField> enumSet) {
        Log.d(TAG, "remotedevice" + enumSet);
    }

    public void remoteDevicePropertiesStatusEvent(boolean z, DEVM.RemoteDeviceProperties remoteDeviceProperties) {
        Log.d(TAG, "remoteDevicePropertiesStatusEvent");
    }

    public void remoteDeviceServicesStatusEvent(BluetoothAddress bluetoothAddress, boolean z) {
        Log.d(TAG, "remoteDeviceServicesStatusEvent");
    }

    public void remoteLowEnergyDeviceAddressChangedEvent(BluetoothAddress bluetoothAddress, BluetoothAddress bluetoothAddress2) {
        Log.d(TAG, "remoteLowEnergyDeviceAddressChangedEvent");
    }

    public void remoteLowEnergyDeviceServicesStatusEvent(BluetoothAddress bluetoothAddress, boolean z) {
        Log.d(TAG, "remoteLowEnergyDeviceServicesStatusEvent");
    }
}
