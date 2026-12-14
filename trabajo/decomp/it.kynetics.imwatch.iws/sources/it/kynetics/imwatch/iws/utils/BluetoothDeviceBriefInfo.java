package it.kynetics.imwatch.iws.utils;

import android.R;
import android.content.res.Resources;

/* loaded from: classes.dex */
public class BluetoothDeviceBriefInfo {
    private final String name;
    private final String toString;

    public BluetoothDeviceBriefInfo(String str) {
        this.name = str == null ? Resources.getSystem().getString(R.string.unknownName) : str;
        this.toString = "name = " + this.name + ", status = ";
    }

    public final String getName() {
        return this.name;
    }
}
