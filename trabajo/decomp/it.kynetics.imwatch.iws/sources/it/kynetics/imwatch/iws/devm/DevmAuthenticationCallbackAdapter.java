package it.kynetics.imwatch.iws.devm;

import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import com.stonestreetone.bluetopiapm.DEVM;

/* loaded from: classes.dex */
public class DevmAuthenticationCallbackAdapter implements DEVM.AuthenticationCallback {
    private static final String TAG = DevmAuthenticationCallbackAdapter.class.getSimpleName().substring(0, 22);

    public void authenticationStatusEvent(BluetoothAddress bluetoothAddress, int i) {
        Log.d(TAG, "authenticationStatusEvent");
    }

    public void ioCapabilitiesRequestEvent(BluetoothAddress bluetoothAddress) {
        Log.d(TAG, "ioCapabilitiesRequestEvent. remoteDevice = " + bluetoothAddress);
    }

    public void keypressIndicationEvent(BluetoothAddress bluetoothAddress, DEVM.Keypress keypress) {
        Log.d(TAG, "keypressIndicationEvent");
    }

    public void lowEnergyIOCapabilitiesRequestEvent(BluetoothAddress bluetoothAddress) {
        Log.d(TAG, "lowEnergyIOCapabilitiesRequestEvent");
    }

    public void lowEnergyOutOfBandDataRequestEvent(BluetoothAddress bluetoothAddress) {
        Log.d(TAG, "lowEnergyOutOfBandDataRequestEvent");
    }

    public void lowEnergyPasskeyIndicationEvent(BluetoothAddress bluetoothAddress, int i) {
        Log.d(TAG, "lowEnergyPasskeyIndicationEvent");
    }

    public void lowEnergyPasskeyRequestEvent(BluetoothAddress bluetoothAddress) {
        Log.d(TAG, "lowEnergyPasskeyRequestEvent");
    }

    public void lowEnergyUserConfirmationRequestEvent(BluetoothAddress bluetoothAddress, int i) {
        Log.d(TAG, "lowEnergyUserConfirmationRequestEvent");
    }

    public void outOfBandDataRequestEvent(BluetoothAddress bluetoothAddress) {
        Log.d(TAG, "outOfBandDataRequestEvent");
    }

    public void passkeyIndicationEvent(BluetoothAddress bluetoothAddress, int i) {
        Log.d(TAG, "passkeyIndicationEvent");
    }

    public void passkeyRequestEvent(BluetoothAddress bluetoothAddress) {
        Log.d(TAG, "passkeyRequestEvent");
    }

    public void pinCodeRequestEvent(BluetoothAddress bluetoothAddress) {
        Log.d(TAG, "pinCodeRequestEvent");
    }

    public void userConfirmationRequestEvent(BluetoothAddress bluetoothAddress, int i) {
        Log.d(TAG, "userConfirmationRequestEvent");
    }
}
