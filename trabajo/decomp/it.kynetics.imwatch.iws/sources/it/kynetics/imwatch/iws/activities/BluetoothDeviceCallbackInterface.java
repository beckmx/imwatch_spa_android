package it.kynetics.imwatch.iws.activities;

import it.kynetics.imwatch.iws.utils.BluetoothProfileConnectionStatus;
import it.kynetics.imwatch.iws.utils.BluetoothProfileType;

/* loaded from: classes.dex */
public interface BluetoothDeviceCallbackInterface {
    void connectionStatusChanged(BluetoothProfileType bluetoothProfileType, BluetoothProfileConnectionStatus bluetoothProfileConnectionStatus);
}
