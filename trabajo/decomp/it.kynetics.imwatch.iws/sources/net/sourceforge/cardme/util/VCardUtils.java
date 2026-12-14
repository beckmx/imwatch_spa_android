package net.sourceforge.cardme.util;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.sourceforge.cardme.io.BinaryFoldingScheme;
import net.sourceforge.cardme.io.FoldingScheme;

/* loaded from: classes.dex */
public final class VCardUtils {
    public static final String CR = "\r";
    public static final String CRLF = "\r\n";
    public static final String HT = "\t";
    public static final String LABEL_DELIMETER = "=";
    public static final String LF = "\n";
    public static final String SP = " ";
    private static final char[] NEED_ESCAPING = {',', ';', ':', '\\', '\n', '\r'};
    private static final String[] NEED_UNESCAPING = {"\\r", "\\n", "\\N", "\\\\", "\\,", "\\;", "\\:"};
    private static NumberFormat GEO_NUM_FORMATTER = NumberFormat.getNumberInstance();

    static {
        GEO_NUM_FORMATTER.setMinimumFractionDigits(6);
        GEO_NUM_FORMATTER.setMaximumFractionDigits(6);
        GEO_NUM_FORMATTER.setMaximumIntegerDigits(6);
        GEO_NUM_FORMATTER.setMinimumIntegerDigits(1);
        GEO_NUM_FORMATTER.setGroupingUsed(false);
    }

    private VCardUtils() {
    }

    public static String escapeString(String str) {
        if (!needsEscaping(str)) {
            return str;
        }
        StringBuilder sb = new StringBuilder(str.length());
        for (int i = 0; i < str.length(); i++) {
            char charAt = str.charAt(i);
            switch (charAt) {
                case '\n':
                    sb.append('\\');
                    sb.append('n');
                    break;
                case '\r':
                    sb.append('\\');
                    sb.append('r');
                    break;
                case ',':
                    sb.append('\\');
                    sb.append(',');
                    break;
                case ':':
                    sb.append('\\');
                    sb.append(':');
                    break;
                case ';':
                    sb.append('\\');
                    sb.append(';');
                    break;
                case '\\':
                    sb.append('\\');
                    sb.append('\\');
                    break;
                default:
                    sb.append(charAt);
                    break;
            }
        }
        return sb.toString();
    }

    public static String foldLine(String str) {
        return foldLine(str, FoldingScheme.MIME_DIR);
    }

    public static String foldLine(String str, String str2, int i, String str3) {
        if (!needsFolding(str, i)) {
            return str;
        }
        boolean z = true;
        boolean z2 = true;
        int i2 = 0;
        StringBuilder sb = new StringBuilder();
        while (z) {
            int i3 = i2;
            i2 += i;
            if (i2 > str.length()) {
                if (i3 < str.length()) {
                    if (!z2) {
                        sb.append(str3);
                    }
                    sb.append(str.substring(i3).trim());
                    if (str2 != null) {
                        sb.append(str2);
                    }
                }
                z = false;
            } else {
                if (z2) {
                    z2 = false;
                } else {
                    sb.append(str3);
                }
                sb.append(str.substring(i3, i2).trim());
                if (str2 != null) {
                    sb.append(str2);
                }
            }
        }
        String sb2 = sb.toString();
        if (sb2.endsWith(str2)) {
            sb2 = sb2.substring(0, sb2.lastIndexOf(str2));
        }
        return sb2.trim();
    }

    public static String foldLine(String str, String str2, BinaryFoldingScheme binaryFoldingScheme) {
        return foldLine(str, str2, binaryFoldingScheme.getMaxChars(), binaryFoldingScheme.getIndent());
    }

    public static String foldLine(String str, String str2, FoldingScheme foldingScheme) {
        return foldLine(str, str2, foldingScheme.getMaxChars(), foldingScheme.getIndent());
    }

    public static String foldLine(String str, BinaryFoldingScheme binaryFoldingScheme) {
        return foldLine(str, CRLF, binaryFoldingScheme.getMaxChars(), binaryFoldingScheme.getIndent());
    }

    public static String foldLine(String str, FoldingScheme foldingScheme) {
        return foldLine(str, CRLF, foldingScheme);
    }

    public static NumberFormat getGeographicPositionFormatter() {
        return GEO_NUM_FORMATTER;
    }

    public static boolean needsEscaping(String str) {
        for (int i = 0; i < NEED_ESCAPING.length; i++) {
            if (str.indexOf(NEED_ESCAPING[i]) != -1) {
                return true;
            }
        }
        return false;
    }

    public static boolean needsFolding(String str) {
        return needsFolding(str, FoldingScheme.MIME_DIR);
    }

    public static boolean needsFolding(String str, int i) {
        return i >= 0 && str.length() > i;
    }

    public static boolean needsFolding(String str, FoldingScheme foldingScheme) {
        return needsFolding(str, foldingScheme.getMaxChars());
    }

    public static boolean needsUnEscaping(String str) {
        for (int i = 0; i < NEED_UNESCAPING.length; i++) {
            if (str.indexOf(NEED_UNESCAPING[i]) != -1) {
                return true;
            }
        }
        return false;
    }

    public static String[] parseStringWithEscappedDelimiter(String str, char c) {
        int i = 0;
        int i2 = 0;
        boolean z = true;
        char[] charArray = str.toCharArray();
        ArrayList arrayList = new ArrayList(5);
        int length = charArray.length;
        for (int i3 = 0; i3 < length; i3++) {
            char c2 = charArray[i3];
            if (i != 0) {
                i--;
            } else if (c2 == '\\') {
                i++;
            } else if (c2 == c) {
                if (z) {
                    arrayList.add(str.substring(i2, i3));
                } else {
                    arrayList.add(str.substring(i2 + 1, i3));
                }
                if (i2 == 0) {
                    z = false;
                }
                i2 = i3;
            }
        }
        if (z) {
            arrayList.add(str.substring(i2));
        } else {
            arrayList.add(str.substring(i2 + 1));
        }
        return (String[]) arrayList.toArray(new String[arrayList.size()]);
    }

    public static String unescapeString(String str) {
        return !needsUnEscaping(str) ? str : str.replaceAll("\\\\n", LF).replaceAll("\\\\r", CR).replaceAll("\\\\N", LF).replaceAll("\\\\\\\\", "\\\\").replaceAll("\\\\,", ",").replaceAll("\\\\;", ";").replaceAll("\\\\:", ":");
    }

    public static String unfoldVCard(String str) {
        Pattern compile = Pattern.compile("^([^:]*QUOTED-PRINTABLE.*?:.*?)=\n\\s*((.*?=\n\\s*)*)(.*?(\n|$))", 10);
        StringBuffer stringBuffer = new StringBuffer();
        Matcher matcher = compile.matcher(str);
        while (matcher.find()) {
            StringBuilder sb = new StringBuilder(matcher.group(1));
            if (matcher.group(2) != null) {
                sb.append(matcher.group(2).replaceAll("=\\n\\s*", ""));
            }
            sb.append(matcher.group(4));
            matcher.appendReplacement(stringBuffer, sb.toString());
        }
        matcher.appendTail(stringBuffer);
        return stringBuffer.toString().replaceAll("=\n(\\p{Blank}*(=))", "$1").replaceAll("=\n([^\\p{Blank}]([^:\n]*))\n", "$1").replaceAll("\n\\p{Blank}+", "").replaceAll("\\p{Blank}+=", LABEL_DELIMETER);
    }
}
