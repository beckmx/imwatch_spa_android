package it.imwatch.iws.error;

import android.util.Log;
import com.stonestreetone.bluetopiapm.BluetoothAddress;
import it.kynetics.imwatch.iws.devm.DevmHelper;
import it.kynetics.imwatch.iws.exc.IwsException;
import it.kynetics.imwatch.iws.utils.BluetoothAdapterPowerStatus;
import it.kynetics.imwatch.iws.utils.BluetoothDeviceInfo;
import it.kynetics.imwatch.iws.utils.BluetoothProfileConnectionStatus;
import it.kynetics.imwatch.iws.utils.BluetoothProfileSupport;
import it.kynetics.imwatch.iws.utils.BluetoothProfileType;

/* loaded from: classes.dex */
public class Connections {
    private static DevmHelper dev_helper;
    private static BluetoothProfileConnectionStatus hfp = BluetoothProfileConnectionStatus.NOT_CONNECTED;
    private static BluetoothProfileConnectionStatus pan = BluetoothProfileConnectionStatus.NOT_CONNECTED;
    private static BluetoothProfileSupport hfp_supported = BluetoothProfileSupport.NOT_SUPPORTED;
    private static BluetoothProfileSupport pan_supported = BluetoothProfileSupport.NOT_SUPPORTED;
    private static int actual_retries = 0;
    private static int max_retries = 3;
    private static int hfp_retries = 0;
    private static int pan_retries = 0;
    private static String TAG = "Connections";

    private static void checkRetries(BluetoothProfileType bluetoothProfileType, BluetoothProfileType bluetoothProfileType2) {
        if (bluetoothProfileType != null && bluetoothProfileType2 != null) {
            if (hfp == BluetoothProfileConnectionStatus.CONNECTED || pan == BluetoothProfileConnectionStatus.CONNECTED) {
                actual_retries = 0;
            } else {
                actual_retries = (hfp_retries + pan_retries) / 2;
                if (actual_retries < 3) {
                    Log.e(TAG, "Profiles disconnected! Retry=" + (actual_retries + 1));
                    actual_retries++;
                } else {
                    Log.e(TAG, "Reboot");
                    reboot();
                    init();
                }
            }
        }
        if (bluetoothProfileType == null && bluetoothProfileType2 != null) {
            if (pan == BluetoothProfileConnectionStatus.CONNECTED) {
                actual_retries = 0;
            } else if (actual_retries < 3) {
                Log.e(TAG, "Profiles Tethering! Retry=" + (actual_retries + 1));
                actual_retries++;
            } else {
                Log.e(TAG, "Reboot");
                reboot();
                init();
            }
        }
        if (bluetoothProfileType == null || bluetoothProfileType2 != null) {
            return;
        }
        if (hfp == BluetoothProfileConnectionStatus.CONNECTED) {
            actual_retries = 0;
            return;
        }
        if (actual_retries < 3) {
            Log.e(TAG, "Profiles Calls! Retry=" + (actual_retries + 1));
            actual_retries++;
        } else {
            Log.e(TAG, "Reboot");
            reboot();
            init();
        }
    }

    private static void init() {
        actual_retries = 0;
        max_retries = 3;
        hfp_retries = 0;
        pan_retries = 0;
    }

    private static void reboot() {
        try {
            dev_helper.setDevicePowerStatus(BluetoothAdapterPowerStatus.OFF);
        } catch (IwsException e) {
            e.printStackTrace();
        }
        try {
            Thread.sleep(2000L);
        } catch (InterruptedException e2) {
            e2.printStackTrace();
        }
        try {
            dev_helper.setDevicePowerStatus(BluetoothAdapterPowerStatus.ON);
        } catch (IwsException e3) {
            e3.printStackTrace();
        }
    }

    public static void setConnection(BluetoothProfileType bluetoothProfileType, BluetoothProfileConnectionStatus bluetoothProfileConnectionStatus, DevmHelper devmHelper, BluetoothAddress bluetoothAddress) {
        dev_helper = devmHelper;
        BluetoothDeviceInfo bluetoothDeviceInfo = null;
        try {
            bluetoothDeviceInfo = devmHelper.getBluetoothDeviceInfo(devmHelper.queryRemoteProperties(bluetoothAddress));
        } catch (IwsException e) {
            e.printStackTrace();
        }
        if (bluetoothDeviceInfo.getProfilesInfo().get(BluetoothProfileType.TETHERING).getSupport() == BluetoothProfileSupport.SUPPORTED) {
            pan_supported = BluetoothProfileSupport.SUPPORTED;
        } else {
            pan_supported = BluetoothProfileSupport.NOT_SUPPORTED;
        }
        if (bluetoothDeviceInfo.getProfilesInfo().get(BluetoothProfileType.CALLS).getSupport() == BluetoothProfileSupport.SUPPORTED) {
            hfp_supported = BluetoothProfileSupport.SUPPORTED;
        } else {
            hfp_supported = BluetoothProfileSupport.NOT_SUPPORTED;
        }
        switch (bluetoothProfileType) {
            case CALLS:
                hfp = bluetoothProfileConnectionStatus;
                if (bluetoothProfileConnectionStatus != BluetoothProfileConnectionStatus.CONNECTED) {
                    hfp_retries++;
                    break;
                } else {
                    hfp_retries = 0;
                    break;
                }
            case TETHERING:
                pan = bluetoothProfileConnectionStatus;
                if (bluetoothProfileConnectionStatus != BluetoothProfileConnectionStatus.CONNECTED) {
                    pan_retries++;
                    break;
                } else {
                    pan_retries = 0;
                    break;
                }
        }
        switch (bluetoothProfileConnectionStatus) {
            case CONNECTED:
                Log.e(TAG, "Profile [" + bluetoothProfileType + "] has connected!");
                init();
                break;
            case NOT_CONNECTED:
            default:
                if (hfp_supported != BluetoothProfileSupport.SUPPORTED || pan_supported != BluetoothProfileSupport.SUPPORTED) {
                    if (hfp_supported == BluetoothProfileSupport.SUPPORTED && pan_supported != BluetoothProfileSupport.SUPPORTED) {
                        checkRetries(BluetoothProfileType.CALLS, null);
                        break;
                    } else if (hfp_supported != BluetoothProfileSupport.SUPPORTED && pan_supported == BluetoothProfileSupport.SUPPORTED) {
                        checkRetries(null, BluetoothProfileType.TETHERING);
                        break;
                    }
                } else {
                    checkRetries(BluetoothProfileType.CALLS, BluetoothProfileType.TETHERING);
                    break;
                }
                break;
        }
    }
}
