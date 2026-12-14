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
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import net.sourceforge.cardme.util.VCardUtils;

/* loaded from: classes.dex */
public class CryptHelper {
    private static final int KEY_LENGTH = 32;
    public static final String TAG = CryptHelper.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();
    private static final byte[] IV = {-41, -56, 120, 43, 117, -81, -12, -56, 75, 109, -10, -82, 36, -108, -51, 62};

    public static byte[] decrypt(byte[] bArr) throws SecurityException {
        if (DEBUG) {
            Log.d(TAG, "Decrypting value...");
        }
        if (VERBOSE) {
            Log.d(TAG, "Encrypted data: " + new String(bArr));
        }
        String deviceSpecificPassword = getDeviceSpecificPassword();
        if (deviceSpecificPassword == null) {
            return null;
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(deviceSpecificPassword.getBytes());
            if (digest.length > 32) {
                byte[] bArr2 = new byte[32];
                System.arraycopy(digest, 0, bArr2, 0, 32);
                digest = bArr2;
                Log.w(TAG, "Key: " + new String(digest));
            }
            SecretKeySpec secretKeySpec = new SecretKeySpec(digest, "AES");
            try {
                Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
                try {
                    cipher.init(2, secretKeySpec, new IvParameterSpec(IV));
                    try {
                        return cipher.doFinal(bArr);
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

    public static byte[] encrypt(String str) throws SecurityException {
        if (DEBUG) {
            Log.d(TAG, "Encrypting value...");
        }
        String deviceSpecificPassword = getDeviceSpecificPassword();
        if (deviceSpecificPassword == null) {
            return null;
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(deviceSpecificPassword.getBytes());
            if (digest.length > 32) {
                byte[] bArr = new byte[32];
                System.arraycopy(digest, 0, bArr, 0, 32);
                digest = bArr;
                Log.w(TAG, "Key: " + new String(digest));
            }
            SecretKeySpec secretKeySpec = new SecretKeySpec(digest, "AES");
            try {
                Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
                try {
                    cipher.init(1, secretKeySpec, new IvParameterSpec(IV));
                    try {
                        byte[] doFinal = cipher.doFinal(str.getBytes("UTF-8"));
                        if (!VERBOSE) {
                            return doFinal;
                        }
                        Log.d(TAG, "Encrypted data: " + toHex(doFinal));
                        return doFinal;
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

    private static String getDeviceSpecificPassword() {
        StringBuilder sb = new StringBuilder();
        try {
            sb.append(DevicePropertiesHelper.getProperty(DevicePropertiesHelper.PropertyName.DEVICE_PRODUCT_CODE));
            sb.append(DevicePropertiesHelper.getProperty(DevicePropertiesHelper.PropertyName.MAC_ADDRESS));
            sb.append(DevicePropertiesHelper.getProperty(DevicePropertiesHelper.PropertyName.DEVICE_SERIAL_CODE));
            return sb.toString();
        } catch (UnableToLoadPropertiesException e) {
            Log.e(TAG, "Unable to generate the device-specific password.", e);
            return null;
        }
    }

    public static String toHex(byte[] bArr) {
        if (bArr == null || bArr.length == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder(bArr.length * 2);
        for (byte b : bArr) {
            sb.append(Integer.toHexString(b).toUpperCase()).append(VCardUtils.SP);
        }
        return sb.toString();
    }
}
