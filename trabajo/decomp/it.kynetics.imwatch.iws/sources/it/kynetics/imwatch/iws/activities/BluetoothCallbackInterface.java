package it.kynetics.imwatch.iws.activities;

import it.kynetics.imwatch.iws.utils.BluetoothAdapterPowerStatus;

/* loaded from: classes.dex */
public interface BluetoothCallbackInterface {
    void powerStatusChanged(BluetoothAdapterPowerStatus bluetoothAdapterPowerStatus);

    void refreshDevicesList();

    void refreshFinished();
}
