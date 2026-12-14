package it.kynetics.imwatch.iws.activities;

import it.kynetics.imwatch.iws.exc.IwsCodedException;
import it.kynetics.imwatch.iws.exc.IwsException;
import it.kynetics.imwatch.iws.utils.BluetoothAdapterPowerStatus;
import it.kynetics.imwatch.iws.utils.BluetoothDeviceInfo;

/* loaded from: classes.dex */
public interface BluetoothFacadeInteface {
    void addCallbackHandler(BluetoothCallbackInterface bluetoothCallbackInterface);

    BluetoothAdapterPowerStatus getAdapterPowerStatus() throws IwsCodedException;

    String getImWatchAdapterName();

    BluetoothDeviceInfo queryRemoteDeviceList() throws IwsException;

    void refreshRemoteDeviceList() throws IwsCodedException;

    void removeCallbackHandler(BluetoothCallbackInterface bluetoothCallbackInterface);

    void setAdapterPowerStatus(BluetoothAdapterPowerStatus bluetoothAdapterPowerStatus) throws IwsException;
}
