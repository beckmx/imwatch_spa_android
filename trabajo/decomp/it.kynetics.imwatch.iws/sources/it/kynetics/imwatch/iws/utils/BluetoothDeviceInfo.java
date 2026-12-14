package it.kynetics.imwatch.iws.utils;

import com.stonestreetone.bluetopiapm.BluetoothAddress;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/* loaded from: classes.dex */
public class BluetoothDeviceInfo {
    private final BluetoothAddress address;
    private final String name;
    private final Map<BluetoothProfileType, BluetoothProfileInfo> profilesInfo;

    public BluetoothDeviceInfo(BluetoothAddress bluetoothAddress, String str, Map<BluetoothProfileType, BluetoothProfileInfo> map) {
        this.name = str;
        this.address = bluetoothAddress;
        this.profilesInfo = new HashMap(map);
    }

    public BluetoothAddress getAddress() {
        return this.address;
    }

    public String getName() {
        return this.name;
    }

    public Map<BluetoothProfileType, BluetoothProfileInfo> getProfilesInfo() {
        return Collections.unmodifiableMap(this.profilesInfo);
    }
}
