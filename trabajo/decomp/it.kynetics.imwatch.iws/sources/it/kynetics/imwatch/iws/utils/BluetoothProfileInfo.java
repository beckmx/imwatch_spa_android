package it.kynetics.imwatch.iws.utils;

/* loaded from: classes.dex */
public final class BluetoothProfileInfo {
    private final BluetoothProfileConnectionStatus connectionStatus;
    private final int instanceID;
    private final int port;
    private final BluetoothProfileSupport support;

    public BluetoothProfileInfo() {
        this(BluetoothProfileSupport.NOT_SUPPORTED, (BluetoothProfileConnectionStatus) null, -1);
    }

    public BluetoothProfileInfo(BluetoothProfileConnectionStatus bluetoothProfileConnectionStatus) {
        this(BluetoothProfileSupport.SUPPORTED, bluetoothProfileConnectionStatus, -1);
    }

    public BluetoothProfileInfo(BluetoothProfileConnectionStatus bluetoothProfileConnectionStatus, int i) {
        this(BluetoothProfileSupport.SUPPORTED, bluetoothProfileConnectionStatus, i);
    }

    public BluetoothProfileInfo(BluetoothProfileConnectionStatus bluetoothProfileConnectionStatus, int i, int i2) {
        this(BluetoothProfileSupport.SUPPORTED, bluetoothProfileConnectionStatus, i, i2);
    }

    public BluetoothProfileInfo(BluetoothProfileSupport bluetoothProfileSupport, BluetoothProfileConnectionStatus bluetoothProfileConnectionStatus, int i) {
        this(bluetoothProfileSupport, bluetoothProfileConnectionStatus, i, -1);
    }

    public BluetoothProfileInfo(BluetoothProfileSupport bluetoothProfileSupport, BluetoothProfileConnectionStatus bluetoothProfileConnectionStatus, int i, int i2) {
        this.support = bluetoothProfileSupport == null ? BluetoothProfileSupport.NOT_SUPPORTED : bluetoothProfileSupport;
        this.connectionStatus = bluetoothProfileConnectionStatus;
        this.port = i;
        this.instanceID = i2;
    }

    public BluetoothProfileConnectionStatus getConnectionStatus() {
        return this.connectionStatus;
    }

    public int getInstanceID() {
        return this.instanceID;
    }

    public int getPort() {
        return this.port;
    }

    public BluetoothProfileSupport getSupport() {
        return this.support;
    }
}
