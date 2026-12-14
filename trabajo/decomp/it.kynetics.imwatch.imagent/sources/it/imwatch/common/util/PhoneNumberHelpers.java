package it.imwatch.common.util;

/* loaded from: classes.dex */
public class PhoneNumberHelpers {
    public static String getPhoneNumberSafe(CharSequence charSequence, boolean z) {
        if (charSequence == null) {
            return "[none]";
        }
        if (charSequence.length() == 0) {
            return "[empty]";
        }
        if (z) {
            return charSequence.toString();
        }
        StringBuilder sb = new StringBuilder(charSequence.length());
        int length = charSequence.length() / 2;
        int i = 0;
        while (i < charSequence.length()) {
            sb.append(i < length ? Character.valueOf(charSequence.charAt(i)) : "*");
            i++;
        }
        return sb.toString();
    }

    public static String getPhoneNumberSafe(String str) {
        return getPhoneNumberSafe(str, DebugHelper.isDebug());
    }
}
