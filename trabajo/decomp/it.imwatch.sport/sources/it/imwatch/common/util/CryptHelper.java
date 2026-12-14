package it.imwatch.common.util;

import android.util.Log;
import it.imwatch.common.util.DevicePropertiesHelper;
import java.io.UnsupportedEncodingException;
import java.security.InvalidAlgorithmParameterException;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import javax.crypto.BadPaddingException;
import javax.crypto.Cipher;
import javax.crypto.IllegalBlockSizeException;
import javax.crypto.NoSuchPaddingException;
import javax.crypto.SecretKey;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/* loaded from: classes.dex */
public class CryptHelper {
    private static final int KEY_LENGTH = 32;
    public static final String TAG = CryptHelper.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();
    private static final byte[] IV = {-41, -56, 120, 43, 117, -81, -12, -56, 75, 109, -10, -82, 36, -108, -51, 62};

    public static byte[] encrypt(String cleartext) throws SecurityException {
        if (DEBUG) {
            Log.d(TAG, "Encrypting value...");
        }
        String password = getDeviceSpecificPassword();
        if (password == null) {
            return null;
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = md.digest(password.getBytes());
            if (keyBytes.length > 32) {
                byte[] tmp = new byte[32];
                System.arraycopy(keyBytes, 0, tmp, 0, 32);
                keyBytes = tmp;
                Log.w(TAG, "Key: " + new String(keyBytes));
            }
            SecretKey key = new SecretKeySpec(keyBytes, "AES");
            try {
                Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
                IvParameterSpec ivParams = new IvParameterSpec(IV);
                try {
                    cipher.init(1, key, ivParams);
                    try {
                        byte[] encryptedData = cipher.doFinal(cleartext.getBytes("UTF-8"));
                        if (VERBOSE) {
                            Log.d(TAG, "Encrypted data: " + toHex(encryptedData));
                            return encryptedData;
                        }
                        return encryptedData;
                    } catch (UnsupportedEncodingException e) {
                        Log.e(TAG, "Unable to encrypt data (final). Unsupported encoding.", e);
                        throw new SecurityException(" to encrypt data (final). Unsupported encoding.");
                    } catch (BadPaddingException e2) {
                        Log.e(TAG, "Unable to encrypt data (final). Bad padding.", e2);
                        throw new SecurityException("Unable to encrypt data (final). Bad padding.");
                    } catch (IllegalBlockSizeException e3) {
                        Log.e(TAG, "Unable to encrypt data (final). Invalid block size.", e3);
                        throw new SecurityException("Unable to encrypt data (final). Invalid block size.");
                    }
                } catch (InvalidAlgorithmParameterException e4) {
                    Log.e(TAG, "Unable to encrypt data (init). Invalid algorithm parameters.", e4);
                    throw new SecurityException("Unable to encrypt data (init). Invalid algorithm parameters.");
                } catch (InvalidKeyException e5) {
                    Log.e(TAG, "Unable to encrypt data (init). Invalid key.", e5);
                    throw new SecurityException("Unable to encrypt data (init). Invalid key.");
                }
            } catch (NoSuchAlgorithmException e6) {
                Log.e(TAG, "Unable to initialize the Cipher. Algorithm not found.", e6);
                throw new SecurityException("Unable to initialize the Cypher. Algorithm not found.");
            } catch (NoSuchPaddingException e7) {
                Log.e(TAG, "Unable to initialize the Cipher. Padding not found.", e7);
                throw new SecurityException("Unable to initialize the Cipher. Padding not found.");
            }
        } catch (NoSuchAlgorithmException e8) {
            Log.e(TAG, "No SHA-256.", e8);
            throw new SecurityException("No SHA-256.");
        }
    }

    public static byte[] decrypt(byte[] encrypted) throws SecurityException {
        if (DEBUG) {
            Log.d(TAG, "Decrypting value...");
        }
        if (VERBOSE) {
            Log.d(TAG, "Encrypted data: " + new String(encrypted));
        }
        String password = getDeviceSpecificPassword();
        if (password == null) {
            return null;
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = md.digest(password.getBytes());
            if (keyBytes.length > 32) {
                byte[] tmp = new byte[32];
                System.arraycopy(keyBytes, 0, tmp, 0, 32);
                keyBytes = tmp;
                Log.w(TAG, "Key: " + new String(keyBytes));
            }
            SecretKey key = new SecretKeySpec(keyBytes, "AES");
            try {
                Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
                IvParameterSpec ivParams = new IvParameterSpec(IV);
                try {
                    cipher.init(2, key, ivParams);
                    try {
                        return cipher.doFinal(encrypted);
                    } catch (BadPaddingException e) {
                        Log.e(TAG, "Unable to decrypt data (final). Bad padding.", e);
                        throw new SecurityException("Unable to decrypt data (final). Bad padding.");
                    } catch (IllegalBlockSizeException e2) {
                        Log.e(TAG, "Unable to decrypt data (final). Invalid block size.", e2);
                        throw new SecurityException("Unable to decrypt data (final). Invalid block size.");
                    }
                } catch (InvalidAlgorithmParameterException e3) {
                    Log.e(TAG, "Unable to decrypt data (init). Invalid algorithm parameters.", e3);
                    throw new SecurityException("Unable to decrypt data (init). Invalid algorithm parameters.");
                } catch (InvalidKeyException e4) {
                    Log.e(TAG, "Unable to encrypt data (init). Invalid key.", e4);
                    throw new SecurityException("Unable to decrypt data (init). Invalid key.");
                }
            } catch (NoSuchAlgorithmException e5) {
                Log.e(TAG, "Unable to initialize the Cipher. Algorithm not found.", e5);
                throw new SecurityException("Unable to initialize the Cypher. Algorithm not found.");
            } catch (NoSuchPaddingException e6) {
                Log.e(TAG, "Unable to initialize the Cipher. Padding not found.", e6);
                throw new SecurityException("Unable to initialize the Cipher. Padding not found.");
            }
        } catch (NoSuchAlgorithmException e7) {
            Log.e(TAG, "No SHA-256.", e7);
            throw new SecurityException("No SHA-256.");
        }
    }

    public static String toHex(byte[] array) {
        if (array == null || array.length == 0) {
            return "";
        }
        StringBuilder result = new StringBuilder(array.length * 2);
        for (byte b : array) {
            result.append(Integer.toHexString(b).toUpperCase()).append(" ");
        }
        return result.toString();
    }

    private static String getDeviceSpecificPassword() {
        StringBuilder pwd = new StringBuilder();
        try {
            pwd.append(DevicePropertiesHelper.getProperty(DevicePropertiesHelper.PropertyName.DEVICE_PRODUCT_CODE));
            pwd.append(DevicePropertiesHelper.getProperty(DevicePropertiesHelper.PropertyName.MAC_ADDRESS));
            pwd.append(DevicePropertiesHelper.getProperty(DevicePropertiesHelper.PropertyName.DEVICE_SERIAL_CODE));
            return pwd.toString();
        } catch (UnableToLoadPropertiesException e) {
            Log.e(TAG, "Unable to generate the device-specific password.", e);
            return null;
        }
    }
}
