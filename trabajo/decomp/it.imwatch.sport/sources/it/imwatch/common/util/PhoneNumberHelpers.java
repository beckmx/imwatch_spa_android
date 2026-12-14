package it.imwatch.common.util;

/* loaded from: classes.dex */
public class PhoneNumberHelpers {
    public static String getPhoneNumberSafe(CharSequence telNumber, boolean debug) {
        if (telNumber == null) {
            return "[none]";
        }
        if (telNumber.length() == 0) {
            return "[empty]";
        }
        if (!debug) {
            StringBuilder number = new StringBuilder(telNumber.length());
            int clearLen = telNumber.length() / 2;
            int pos = 0;
            while (pos < telNumber.length()) {
                number.append(pos < clearLen ? Character.valueOf(telNumber.charAt(pos)) : "*");
                pos++;
            }
            return number.toString();
        }
        return telNumber.toString();
    }

    public static String getPhoneNumberSafe(String telNumber) {
        return getPhoneNumberSafe(telNumber, DebugHelper.isDebug());
    }
}
