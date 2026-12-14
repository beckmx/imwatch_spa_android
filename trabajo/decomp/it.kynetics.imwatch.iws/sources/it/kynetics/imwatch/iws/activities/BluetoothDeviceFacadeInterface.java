package it.kynetics.imwatch.iws.activities;

import com.stonestreetone.bluetopiapm.BluetoothAddress;
import it.kynetics.imwatch.iws.exc.IwsException;
import it.kynetics.imwatch.iws.utils.BluetoothDeviceInfo;
import it.kynetics.imwatch.iws.utils.BluetoothProfileType;
import it.kynetics.imwatch.iws.utils.ProfileConnectionUserChoice;

/* loaded from: classes.dex */
public interface BluetoothDeviceFacadeInterface {
    void addCallbackHandler(BluetoothDeviceCallbackInterface bluetoothDeviceCallbackInterface);

    BluetoothDeviceInfo queryDeviceProperties(BluetoothAddress bluetoothAddress) throws IwsException;

    void removeCallbackHandler(BluetoothDeviceCallbackInterface bluetoothDeviceCallbackInterface);

    void setProfileConnectionFlag(BluetoothProfileType bluetoothProfileType, ProfileConnectionUserChoice profileConnectionUserChoice);
}
