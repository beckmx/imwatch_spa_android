package it.kynetics.imwatch.iws.profile.map;

import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import com.stonestreetone.bluetopiapm.MAPM;
import java.util.Calendar;

/* loaded from: classes.dex */
public class MapEventCallbackAdaper implements MAPM.MessageAccessClientManager.ClientEventCallback {
    private static final String TAG = MapEventCallbackAdaper.class.getSimpleName();

    public void connectionStatusEvent(MAPM.ConnectionType connectionType, BluetoothAddress bluetoothAddress, int i, MAPM.ConnectionStatus connectionStatus) {
        Log.d(TAG, "connectionStatusEvent. status = " + connectionStatus);
    }

    public void disconnectedEvent(MAPM.ConnectionType connectionType, BluetoothAddress bluetoothAddress, int i) {
        Log.d(TAG, "disconnectedEvent");
    }

    public void enableNotificationsResponseEvent(BluetoothAddress bluetoothAddress, int i, MAPM.ResponseStatusCode responseStatusCode) {
        Log.d(TAG, "enableNotificationsResponseEvent. resposeStatusCode = " + responseStatusCode);
    }

    public void getFolderListingResponseEvent(BluetoothAddress bluetoothAddress, int i, MAPM.ResponseStatusCode responseStatusCode, boolean z, byte[] bArr) {
        Log.d(TAG, "getFolderListingResponseEvent. resposeStatusCode = " + responseStatusCode + ", isFinal = " + z);
    }

    public void getFolderListingSizeResponseEvent(BluetoothAddress bluetoothAddress, int i, MAPM.ResponseStatusCode responseStatusCode, int i2) {
        Log.d(TAG, "getFolderListingSizeResponseEvent. responseStatusCode = " + responseStatusCode + ", numberOfFolders = " + i2);
    }

    public void getMessageListingResponseEvent(BluetoothAddress bluetoothAddress, int i, MAPM.ResponseStatusCode responseStatusCode, boolean z, Calendar calendar, boolean z2, int i2, boolean z3, int i3, byte[] bArr) {
        Log.d(TAG, "getMessageListingResponseEvent. responseStatusCode = " + responseStatusCode);
    }

    public void getMessageListingSizeResponseEvent(BluetoothAddress bluetoothAddress, int i, MAPM.ResponseStatusCode responseStatusCode, boolean z, Calendar calendar, boolean z2, int i2, int i3) {
        Log.d(TAG, "getMessageListingSizeResponseEvent. responseStatusCode = " + responseStatusCode + ", numberMessages = " + i3);
    }

    public void getMessageResponseEvent(BluetoothAddress bluetoothAddress, int i, MAPM.ResponseStatusCode responseStatusCode, MAPM.FractionDeliver fractionDeliver, boolean z, byte[] bArr) {
        Log.d(TAG, "getMessageResponseEvent. responseStatusCode = " + responseStatusCode);
    }

    public void notificationIndicationEvent(BluetoothAddress bluetoothAddress, int i, boolean z, byte[] bArr) {
        Log.d(TAG, "notificationIndicationEvent");
    }

    public void pushMessageResponseEvent(BluetoothAddress bluetoothAddress, int i, MAPM.ResponseStatusCode responseStatusCode, String str) {
        Log.d(TAG, "pushMessageResponseEvent. responseStatusCode = " + responseStatusCode);
    }

    public void setFolderResponseEvent(BluetoothAddress bluetoothAddress, int i, MAPM.ResponseStatusCode responseStatusCode, String str) {
        Log.d(TAG, "setFolderResponseEvent. responseStatusCode = " + responseStatusCode);
    }

    public void setMessageStatusResponseEvent(BluetoothAddress bluetoothAddress, int i, MAPM.ResponseStatusCode responseStatusCode) {
        Log.d(TAG, "setMessageStatusResponseEvent. responseStatusCode = " + responseStatusCode);
    }

    public void updateInboxResponseEvent(BluetoothAddress bluetoothAddress, int i, MAPM.ResponseStatusCode responseStatusCode) {
        Log.d(TAG, "updateInboxResponseEvent. responseStatusCode = " + responseStatusCode);
    }
}
