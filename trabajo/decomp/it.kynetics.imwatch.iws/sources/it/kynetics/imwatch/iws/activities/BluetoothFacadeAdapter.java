package it.kynetics.imwatch.iws.activities;

import android.util.Log;
import it.kynetics.imwatch.iws.exc.IwsCodedException;
import it.kynetics.imwatch.iws.exc.IwsException;
import it.kynetics.imwatch.iws.utils.BluetoothAdapterPowerStatus;
import it.kynetics.imwatch.iws.utils.BluetoothDeviceInfo;

/* loaded from: classes.dex */
public abstract class BluetoothFacadeAdapter implements BluetoothFacadeInteface {
    private static final String TAG = BluetoothFacadeAdapter.class.getSimpleName();

    @Override // it.kynetics.imwatch.iws.activities.BluetoothFacadeInteface
    public void addCallbackHandler(BluetoothCallbackInterface bluetoothCallbackInterface) {
    }

    @Override // it.kynetics.imwatch.iws.activities.BluetoothFacadeInteface
    public BluetoothAdapterPowerStatus getAdapterPowerStatus() throws IwsCodedException {
        return null;
    }

    @Override // it.kynetics.imwatch.iws.activities.BluetoothFacadeInteface
    public String getImWatchAdapterName() {
        return null;
    }

    @Override // it.kynetics.imwatch.iws.activities.BluetoothFacadeInteface
    public BluetoothDeviceInfo queryRemoteDeviceList() throws IwsException {
        return null;
    }

    @Override // it.kynetics.imwatch.iws.activities.BluetoothFacadeInteface
    public void refreshRemoteDeviceList() throws IwsCodedException {
    }

    @Override // it.kynetics.imwatch.iws.activities.BluetoothFacadeInteface
    public void removeCallbackHandler(BluetoothCallbackInterface bluetoothCallbackInterface) {
    }

    @Override // it.kynetics.imwatch.iws.activities.BluetoothFacadeInteface
    public void setAdapterPowerStatus(BluetoothAdapterPowerStatus bluetoothAdapterPowerStatus) throws IwsException {
        Log.d(TAG, "setAdapterPowerStatus. status = " + bluetoothAdapterPowerStatus);
    }
}
