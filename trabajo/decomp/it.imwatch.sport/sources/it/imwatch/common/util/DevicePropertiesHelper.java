package it.imwatch.common.util;

import android.os.Environment;
import android.util.Log;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Properties;

/* loaded from: classes.dex */
public class DevicePropertiesHelper {
    private static final short FLASHED_WITH_ADB_FUSE = 3;
    private static final String SYS_ID_PATH = "/sys/uid/device/id";
    private static final String TAG = DevicePropertiesHelper.class.getSimpleName();
    public static final String CALL_DISABLED_FILE_PATH = Environment.getExternalStorageDirectory().getAbsolutePath() + "/.call/.call_disabled";
    private static Properties mSysIdProp = null;

    public enum PropertyName {
        MAC_ADDRESS,
        SI14_PRODUCT_CODE,
        SI14_PRODUCTION_YEAR,
        SI14_PRODUCTION_WEEK,
        SI14_PRODUCTION_SERIAL,
        SI14_PRODUCTION_FLAGS,
        DEVICE_PRODUCT_CODE,
        DEVICE_SERIAL_CODE
    }

    public static String getProperty(PropertyName propertyName) throws UnableToLoadPropertiesException {
        if (mSysIdProp == null) {
            loadSysIdProperties();
        }
        return mSysIdProp.getProperty(propertyName.name()).replace("\"", "");
    }

    public static boolean hasBeenADBdded() throws UnableToLoadPropertiesException {
        if (mSysIdProp == null) {
            loadSysIdProperties();
        }
        String productionFlags = getProperty(PropertyName.SI14_PRODUCTION_FLAGS);
        if (DebugHelper.isVerboseDebug()) {
            Log.d(TAG, PropertyName.SI14_PRODUCTION_FLAGS.name() + "=" + productionFlags);
        }
        return productionFlags.charAt(3) == '1';
    }

    public static boolean isCallVoiceAvailable() {
        File callDisabledFile = new File(CALL_DISABLED_FILE_PATH);
        return !callDisabledFile.exists();
    }

    private static void loadSysIdProperties() throws UnableToLoadPropertiesException {
        File sysIdFile = new File(SYS_ID_PATH);
        if (sysIdFile.exists() && sysIdFile.canRead() && sysIdFile.isFile()) {
            Properties tempProperties = new Properties();
            try {
                FileInputStream sysIdInputStream = new FileInputStream(sysIdFile);
                tempProperties.load(sysIdInputStream);
                if (DebugHelper.isDebug()) {
                    Log.d(TAG, "Loaded Device properties: " + tempProperties.toString());
                }
                mSysIdProp = tempProperties;
                return;
            } catch (IOException e) {
                throw new UnableToLoadPropertiesException(e);
            }
        }
        throw new UnableToLoadPropertiesException();
    }
}
