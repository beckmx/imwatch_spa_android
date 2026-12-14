package it.kynetics.imwatch.iws.utils;

import it.kynetics.imwatch.iws.exc.IwsException;
import it.kynetics.imwatch.iws.profile.hfp.HfpHelper;
import it.kynetics.imwatch.iws.profile.pan.PanHelper;

/* loaded from: classes.dex */
public class ProfilesConnectionStatus {
    private static HfpHelper hfpHelper;
    private static boolean isBluetoothEnabled;
    private static boolean isCallsConnected;
    private static boolean isCallsEnabled;
    private static boolean isMapConnected;
    private static boolean isMapEnabled;
    private static boolean isTetheringConnected;
    private static boolean isTetheringEnabled;
    private static PanHelper panHelper;

    public static boolean hasHfpToConnect() {
        return isCallsEnabled && !isCallsConnected;
    }

    public static boolean hasMapToConnect() {
        return isMapEnabled && !isMapConnected;
    }

    public static boolean hasPanToConnect() {
        return isTetheringEnabled && !isTetheringConnected;
    }

    public static void init(PanHelper panHelper2, HfpHelper hfpHelper2) {
        panHelper = panHelper2;
        hfpHelper = hfpHelper2;
    }

    public static boolean isBluetoothEnabled() {
        return isBluetoothEnabled;
    }

    public static boolean isCallsConnected() {
        boolean z = false;
        try {
            z = hfpHelper.getConnectionStatus() == BluetoothProfileConnectionStatus.CONNECTED;
        } catch (IwsException e) {
            e.printStackTrace();
        }
        return isCallsEnabled && z;
    }

    public static boolean isCallsEnabled() {
        return isCallsEnabled;
    }

    public static boolean isMapConnected() {
        return isMapEnabled && isMapConnected;
    }

    public static boolean isMapEnabled() {
        return isMapEnabled;
    }

    public static boolean isProfileConnected(BluetoothProfileType bluetoothProfileType) {
        switch (bluetoothProfileType) {
            case CALLS:
                return isCallsConnected();
            case TETHERING:
                return isTetheringConnected();
            case MESSAGES:
                return isMapConnected();
            default:
                return false;
        }
    }

    public static boolean isProfileEnabled(BluetoothProfileType bluetoothProfileType) {
        switch (bluetoothProfileType) {
            case CALLS:
                return isCallsEnabled();
            case TETHERING:
                return isTetheringEnabled();
            case MESSAGES:
                return isMapEnabled();
            default:
                return false;
        }
    }

    public static boolean isTetheringConnected() {
        boolean z = false;
        try {
            z = panHelper.getConnectionStatus() == BluetoothProfileConnectionStatus.CONNECTED;
        } catch (Exception e) {
            e.printStackTrace();
        }
        return isTetheringEnabled && z;
    }

    public static boolean isTetheringEnabled() {
        return isTetheringEnabled;
    }

    public static void setBluetoothEnabled(boolean z) {
        isBluetoothEnabled = z;
    }

    public static void setCallsConnected(boolean z) {
        isCallsConnected = z;
    }

    public static void setCallsEnabled(boolean z) {
        isCallsEnabled = z;
    }

    public static void setMapConnected(boolean z) {
        isMapConnected = z;
    }

    public static void setMapEnabled(boolean z) {
        isMapEnabled = z;
    }

    public static void setTetheringConnected(boolean z) {
        isTetheringConnected = z;
    }

    public static void setTetheringEnabled(boolean z) {
        isTetheringEnabled = z;
    }
}
