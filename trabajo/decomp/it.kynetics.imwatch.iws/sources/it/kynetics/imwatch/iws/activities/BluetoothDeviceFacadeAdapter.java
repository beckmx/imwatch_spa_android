package it.kynetics.imwatch.iws.activities;

import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import it.kynetics.imwatch.iws.exc.IwsException;
import it.kynetics.imwatch.iws.utils.BluetoothDeviceInfo;
import it.kynetics.imwatch.iws.utils.BluetoothProfileType;
import it.kynetics.imwatch.iws.utils.ProfileConnectionUserChoice;

/* loaded from: classes.dex */
public abstract class BluetoothDeviceFacadeAdapter implements BluetoothDeviceFacadeInterface {
    private static final String TAG = BluetoothDeviceFacadeAdapter.class.getSimpleName();

    @Override // it.kynetics.imwatch.iws.activities.BluetoothDeviceFacadeInterface
    public void addCallbackHandler(BluetoothDeviceCallbackInterface bluetoothDeviceCallbackInterface) {
    }

    @Override // it.kynetics.imwatch.iws.activities.BluetoothDeviceFacadeInterface
    public BluetoothDeviceInfo queryDeviceProperties(BluetoothAddress bluetoothAddress) throws IwsException {
        Log.d(TAG, "queryDeviceProperties. btAddress = " + bluetoothAddress.toString());
        return null;
    }

    @Override // it.kynetics.imwatch.iws.activities.BluetoothDeviceFacadeInterface
    public void removeCallbackHandler(BluetoothDeviceCallbackInterface bluetoothDeviceCallbackInterface) {
    }

    @Override // it.kynetics.imwatch.iws.activities.BluetoothDeviceFacadeInterface
    public void setProfileConnectionFlag(BluetoothProfileType bluetoothProfileType, ProfileConnectionUserChoice profileConnectionUserChoice) {
        Log.d(TAG, "setProfileConnectionFlag. profileType = " + bluetoothProfileType + ", userChoice = " + profileConnectionUserChoice);
    }
}
