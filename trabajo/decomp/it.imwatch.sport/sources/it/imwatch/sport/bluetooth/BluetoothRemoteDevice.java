package it.imwatch.sport.bluetooth;

import com.stonestreetone.bluetopiapm.BluetoothAddress;

/* loaded from: classes.dex */
public class BluetoothRemoteDevice {
    private BluetoothAddress address;
    private String name;

    public BluetoothRemoteDevice(BluetoothAddress addr, String nm) {
        this.address = addr;
        this.name = nm;
    }

    public BluetoothAddress getAddress() {
        return this.address;
    }

    public String getName() {
        return this.name;
    }

    public int hashCode() {
        return this.address.hashCode();
    }

    public boolean equals(Object other) {
        if (other == null) {
            return false;
        }
        if (other == this) {
            return true;
        }
        if (!(other instanceof BluetoothRemoteDevice)) {
            return false;
        }
        BluetoothRemoteDevice otherMyClass = (BluetoothRemoteDevice) other;
        return otherMyClass.getAddress().equals(getAddress());
    }
}
