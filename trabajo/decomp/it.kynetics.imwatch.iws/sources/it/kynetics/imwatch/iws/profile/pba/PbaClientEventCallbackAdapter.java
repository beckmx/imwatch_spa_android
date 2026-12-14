package it.kynetics.imwatch.iws.profile.pba;

import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import com.stonestreetone.bluetopiapm.PBAM;

/* loaded from: classes.dex */
public class PbaClientEventCallbackAdapter implements PBAM.PhonebookAccessClientManager.ClientEventCallback {
    private static final String TAG = PbaClientEventCallbackAdapter.class.getSimpleName().substring(0, 22);

    public void connectionStatusEvent(BluetoothAddress bluetoothAddress, PBAM.ConnectionStatus connectionStatus) {
        Log.d(TAG, "connectionStatusEvent: " + connectionStatus);
    }

    public void disconnectedEvent(BluetoothAddress bluetoothAddress, int i) {
        Log.d(TAG, "disconnectedEvent, reason: " + i);
    }

    public void phoneBookSetEvent(BluetoothAddress bluetoothAddress, int i, String str) {
        Log.d(TAG, "phoneBookSetEvent, status: " + i);
    }

    public void phoneBookSizeEvent(BluetoothAddress bluetoothAddress, int i, int i2) {
        Log.d(TAG, "phoneBookSizeEvent: size=" + i2);
    }

    public void vCardDataEvent(BluetoothAddress bluetoothAddress, int i, boolean z, int i2, byte[] bArr) {
        if (Log.isLoggable(TAG, 3)) {
            Log.d(TAG, String.format("vCardDataEvent:\n\t> Status: %1$d, isFinal: %2$b, newMissedCalls: %3$d, data (size): %4$d", Integer.valueOf(i), Boolean.valueOf(z), Integer.valueOf(i2), Integer.valueOf(bArr.length)));
        }
    }

    public void vCardListingEvent(BluetoothAddress bluetoothAddress, int i, boolean z, int i2, byte[] bArr) {
        Log.d(TAG, String.format("vCardListingEvent:\n\t> Status: %1$d, isFinal: %2$b, newMissedCalls: %3$d, data (size): %4$d", Integer.valueOf(i), Boolean.valueOf(z), Integer.valueOf(i2), Integer.valueOf(bArr.length)));
    }
}
