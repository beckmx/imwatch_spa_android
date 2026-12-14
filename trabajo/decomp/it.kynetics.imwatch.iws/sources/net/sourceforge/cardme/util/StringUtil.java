package net.sourceforge.cardme.util;

/* loaded from: classes.dex */
public final class StringUtil {
    private static final char[] HEX_CHARS = {'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'};

    private StringUtil() {
    }

    public static int countInstanceOf(String str, char c) {
        return countInstanceOf(str, String.valueOf(c));
    }

    public static int countInstanceOf(String str, String str2) {
        int i = 0;
        int i2 = 0;
        boolean z = false;
        while (!z) {
            int indexOf = str.indexOf(str2, i2);
            if (indexOf != -1) {
                i++;
                i2 = indexOf + 1;
            } else {
                z = true;
            }
        }
        return i;
    }

    public static String formatException(Throwable th) {
        StringBuilder sb = new StringBuilder();
        sb.append(th.getMessage());
        sb.append(VCardUtils.LF);
        for (StackTraceElement stackTraceElement : th.getStackTrace()) {
            sb.append(VCardUtils.HT);
            sb.append(stackTraceElement);
            sb.append(VCardUtils.LF);
        }
        return sb.toString();
    }

    public static String padStringWith(String str, int i, char c) {
        if (str.length() == i) {
            return str;
        }
        StringBuilder sb = new StringBuilder();
        sb.append(str);
        for (int length = sb.length(); length < i; length++) {
            sb.insert(0, c);
        }
        return sb.toString();
    }

    public static String toHexString(byte[] bArr) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bArr) {
            sb.append(new char[]{HEX_CHARS[(b >> 4) & 15], HEX_CHARS[b & 15]});
        }
        return sb.toString();
    }
}
