package net.sourceforge.cardme.util;

/* loaded from: classes.dex */
public final class Base64Wrapper {

    public enum OPTIONS {
        GZIP_COMPRESSION,
        NO_COMPRESSION
    }

    private Base64Wrapper() {
    }

    public static byte[] decode(String str) {
        return Base64.decode(str, 0);
    }

    public static String encode(byte[] bArr) {
        return encode(bArr, OPTIONS.NO_COMPRESSION);
    }

    public static String encode(byte[] bArr, OPTIONS options) {
        switch (options) {
            case GZIP_COMPRESSION:
                return Base64.encodeBytes(bArr, 2);
            case NO_COMPRESSION:
                return Base64.encodeBytes(bArr, 0);
            default:
                return Base64.encodeBytes(bArr, 0);
        }
    }
}
