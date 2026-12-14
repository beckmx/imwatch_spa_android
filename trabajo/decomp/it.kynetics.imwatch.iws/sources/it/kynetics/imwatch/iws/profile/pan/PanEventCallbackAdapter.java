package it.kynetics.imwatch.iws.profile.pan;

import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import com.stonestreetone.bluetopiapm.PANM;

/* loaded from: classes.dex */
public class PanEventCallbackAdapter implements PANM.EventCallback {
    private static final String TAG = PanEventCallbackAdapter.class.getSimpleName();

    public void connectedEvent(BluetoothAddress bluetoothAddress, PANM.ServiceType serviceType) {
        Log.d(TAG, "connectedEvent");
    }

    public void connectionStatusEvent(BluetoothAddress bluetoothAddress, PANM.ServiceType serviceType, PANM.ConnectionStatus connectionStatus) {
        Log.d(TAG, "connectionStatusEvent. status = " + connectionStatus);
    }

    public void disconnectedEvent(BluetoothAddress bluetoothAddress, PANM.ServiceType serviceType) {
        Log.d(TAG, "disconnectedEvent");
    }

    public void incomingConnectionRequestEvent(BluetoothAddress bluetoothAddress) {
        Log.d(TAG, "incomingConnectionRequestEvent");
    }
}
