package it.imwatch.rtlhelper;

import android.content.Context;
import android.graphics.Typeface;
import android.util.Log;

/* loaded from: classes.dex */
public final class RTLHelper {
    private static final int ARABIC_CHAR_TYPE = 2;
    private static final char EMBEDDING_MARKER_CHAR = 8623;
    private static final int LTR_CHAR_TYPE = 0;
    private static final char LTR_EMBEDDING_CHAR = 8234;
    private static final char LTR_MARK_CHAR = 8206;
    private static final char NO_BREAK_SPACE = 160;
    private static final int N_DISTINCT_CHARACTERS = 43;
    private static final char POP_FORMATTING_CHAR = 8236;
    private static final int RTL_CHAR_TYPE = 1;
    private static final char RTL_MARK_CHAR = 8207;
    private static final String TAG = "RTLHelper";
    private static final boolean VERBOSE = false;
    private static Typeface typeface;
    private static final String szLamAndAlef = Character.toString(65247) + Character.toString(65166);
    private static final String szLamStickAndAlef = Character.toString(65248) + Character.toString(65166);
    private static final String szLa = Character.toString(65275);
    private static final String szLaStick = Character.toString(65276);
    private static final String szLamAndAlefWoosim = Character.toString(225) + Character.toString(187);
    private static final String szLamStickAndAlefWoosim = Character.toString(144) + Character.toString(187);
    private static final String szLaWoosim = Character.toString(217);
    private static final String szLaStickWoosim = Character.toString(217);
    private static final boolean DEBUG = DebugHelper.isDebug();
    static struc[] arrStruc = {new struc(1584, 65196, 65195, 65196, 65195), new struc(1583, 65194, 65193, 65194, 65193), new struc(1580, 65182, 65183, 65184, 65181), new struc(1581, 65186, 65187, 65188, 65185), new struc(1582, 65190, 65191, 65192, 65189), new struc(1607, 65258, 65259, 65260, 65257), new struc(1593, 65226, 65227, 65228, 65225), new struc(1594, 65230, 65231, 65232, 65229), new struc(1601, 65234, 65235, 65236, 65233), new struc(1602, 65238, 65239, 65240, 65237), new struc(1579, 65178, 65179, 65180, 65177), new struc(1589, 65210, 65211, 65212, 65209), new struc(1590, 65214, 65215, 65216, 65213), new struc(1591, 65218, 65219, 65220, 65217), new struc(1603, 65242, 65243, 65244, 65241), new struc(1605, 65250, 65251, 65252, 65249), new struc(1606, 65254, 65255, 65256, 65253), new struc(1578, 65174, 65175, 65176, 65173), new struc(1575, 65166, 65165, 65166, 65165), new struc(1604, 65246, 65247, 65248, 65245), new struc(1576, 65168, 65169, 65170, 65167), new struc(1610, 65266, 65267, 65268, 65265), new struc(1587, 65202, 65203, 65204, 65201), new struc(1588, 65206, 65207, 65208, 65205), new struc(1592, 65222, 65223, 65224, 65221), new struc(1586, 65200, 65199, 65200, 65199), new struc(1608, 65262, 65261, 65262, 65261), new struc(1577, 65172, 65171, 65171, 65171), new struc(1609, 65264, 65263, 65264, 65263), new struc(1585, 65198, 65197, 65198, 65197), new struc(1572, 65158, 65157, 65158, 65157), new struc(1569, 65152, 65152, 65152, 65152), new struc(1574, 65162, 65163, 65164, 65161), new struc(1571, 65156, 65155, 65156, 65155), new struc(1570, 65154, 65153, 65154, 65153), new struc(1573, 65160, 65159, 65160, 65159), new struc(1662, 64343, 64344, 64345, 64342), new struc(1670, 64379, 64380, 64381, 64378), new struc(1688, 64395, 64394, 64395, 64394), new struc(1705, 64399, 64400, 64401, 64398), new struc(1711, 64403, 64404, 64405, 64402), new struc(1740, 64509, 65267, 65268, 64508), new struc(1728, 64421, 64420, 64421, 64420)};
    private static final char[] theSet1 = {1580, 1581, 1582, 1607, 1593, 1594, 1601, 1602, 1579, 1589, 1590, 1591, 1603, 1605, 1606, 1578, 1604, 1576, 1610, 1587, 1588, 1592, 1662, 1670, 1705, 1711, 1740, 1574};
    private static final char[] theSet2 = {1575, 1571, 1573, 1570, 1583, 1584, 1585, 1586, 1608, 1572, 1577, 1609, 1688, 1728};
    private static boolean isLTRonStartOfStringAlreadyChecked = false;

    private static final class struc {
        public char character;
        public char endGlyph;
        public char iniGlyph;
        public char isoGlyph;
        public char midGlyph;

        public struc(char c, char c2, char c3, char c4, char c5) {
            this.character = c;
            this.endGlyph = c2;
            this.iniGlyph = c3;
            this.midGlyph = c4;
            this.isoGlyph = c5;
        }
    }

    public static String convert(String str) {
        if (1 == 0) {
            return str;
        }
        boolean z = false;
        boolean z2 = false;
        boolean z3 = false;
        boolean z4 = false;
        int i = 0;
        int i2 = 0;
        int i3 = 0;
        int i4 = -1;
        int i5 = 0;
        try {
            StringBuilder sb = new StringBuilder();
            char[] charArray = str.toCharArray();
            int i6 = 0;
            while (i6 < str.length()) {
                char c = charArray[i6];
                if ((c == '\n' || i6 == str.length() - 1) && str.length() != 1) {
                    if (i2 != 0 || i != 0) {
                        if (i2 > i) {
                            sb.insert((i3 == 0 ? 0 : 2) + i3, RTL_MARK_CHAR);
                            int i7 = i3 == 0 ? 0 : 2;
                            try {
                                if (Character.isDigit(sb.charAt(i3 + i7 + 2))) {
                                    sb.insert(i3 + i7 + 2, RTL_MARK_CHAR);
                                    sb.insert(i3 + i7 + 3, LTR_MARK_CHAR);
                                }
                            } catch (Exception e) {
                            }
                        } else {
                            sb.insert(i3, LTR_MARK_CHAR);
                        }
                    }
                    i3 = sb.length() - 1;
                }
                if (Character.isDigit(c)) {
                    if (!z2) {
                        sb.append(LTR_EMBEDDING_CHAR);
                    }
                    z2 = true;
                } else if (c != '.' && c != ',') {
                    if (z2) {
                        sb.append(POP_FORMATTING_CHAR);
                    }
                    z2 = false;
                }
                int isRTLCharacter = isRTLCharacter(c);
                if (isRTLCharacter >= 1) {
                    i2++;
                    z3 = true;
                    if (!z) {
                        if (z4) {
                            if (!onStartOfLine(charArray, i6) && i5 > 2) {
                                sb.append('\n');
                            }
                            z4 = false;
                        }
                        sb.append(RTL_MARK_CHAR);
                    }
                    if (isRTLCharacter == 2) {
                        int i8 = 0;
                        while (i8 < N_DISTINCT_CHARACTERS && arrStruc[i8].character != charArray[i6]) {
                            i8++;
                        }
                        boolean z5 = i6 == str.length() + (-1) ? false : isFromTheSet1(charArray[i6 + 1]) || isFromTheSet2(charArray[i6 + 1]);
                        boolean isFromTheSet1 = i6 == 0 ? false : isFromTheSet1(charArray[i6 - 1]);
                        if (i8 < N_DISTINCT_CHARACTERS) {
                            if (isFromTheSet1 && z5) {
                                sb.append(arrStruc[i8].midGlyph);
                            }
                            if (isFromTheSet1 && !z5) {
                                sb.append(arrStruc[i8].endGlyph);
                            }
                            if (!isFromTheSet1 && z5) {
                                sb.append(arrStruc[i8].iniGlyph);
                            }
                            if (!isFromTheSet1 && !z5) {
                                sb.append(arrStruc[i8].isoGlyph);
                            }
                        } else {
                            sb.append(charArray[i6]);
                        }
                    } else {
                        sb.append(charArray[i6]);
                    }
                    z = true;
                } else {
                    if (Character.isLetter(c)) {
                        i++;
                        if (z) {
                            i4 = !onStartOfLine(charArray, i6) ? sb.length() - 1 : -1;
                            if (!onStartOfLine(charArray, i6)) {
                            }
                            z4 = true;
                            i5 = 0;
                            sb.append(LTR_EMBEDDING_CHAR);
                            z = false;
                        } else if (!isLTRonStartOfStringAlreadyChecked && isLTRonStartOfString(charArray, i6)) {
                            sb.insert(i3, LTR_MARK_CHAR);
                            i3++;
                            z4 = true;
                            i5 = 0;
                        }
                    }
                    if (z4 && c == ' ') {
                        i5++;
                        if (i5 == 3 && i4 != -1) {
                            sb.insert(i4, '\n');
                        }
                    }
                    sb.append(charArray[i6]);
                }
                i6++;
            }
            if (z3) {
                sb.append(NO_BREAK_SPACE);
            }
            return sb.toString().replace(szLamAndAlef, szLa).replace(szLamStickAndAlef, szLaStick);
        } catch (Exception e2) {
            Log.w(TAG, "Error while converting string!\n\t> Input string: " + str, e2);
            return str;
        }
    }

    public static Typeface getBestFontForString(String str, Context context) {
        return hasArabicChars(str) ? getRTLFont(context) : Typeface.DEFAULT;
    }

    public static Typeface getRTLFont(Context context) {
        if (typeface == null) {
            typeface = Typeface.createFromAsset(context.getAssets(), "DroidNaskh-Regular.ttf");
        }
        return typeface;
    }

    public static boolean hasArabicChars(String str) {
        for (char c : str.toCharArray()) {
            if (isRTLCharacter(c) == 2) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasRTLChars(String str) {
        for (char c : str.toCharArray()) {
            if (isRTLCharacter(c) != 0) {
                return true;
            }
        }
        return false;
    }

    private static boolean isFromTheSet1(char c) {
        for (int i = 0; i < 28; i++) {
            if (c == theSet1[i]) {
                return true;
            }
        }
        return false;
    }

    private static boolean isFromTheSet2(char c) {
        for (int i = 0; i < 14; i++) {
            if (c == theSet2[i]) {
                return true;
            }
        }
        return false;
    }

    private static boolean isLTRonStartOfString(char[] cArr, int i) {
        for (int i2 = i - 1; i2 >= 0; i2--) {
            if (Character.isLetter(cArr[i2])) {
                isLTRonStartOfStringAlreadyChecked = true;
                return false;
            }
        }
        isLTRonStartOfStringAlreadyChecked = true;
        return true;
    }

    private static int isRTLCharacter(char c) {
        if ((c < 1536 || c > 1791) && ((c < 1872 || c > 1919) && ((c < 64336 || c > 65021) && (c < 65136 || c > 65279)))) {
            return (c == 1470 || c == 1472 || c == 1475 || c == 1478 || (c >= 1488 && c <= 1524) || c == 1544 || c == 1547 || c == 1549 || ((c >= 1563 && c <= 1610) || ((c >= 1645 && c <= 1647) || ((c >= 1649 && c <= 1749) || ((c >= 1765 && c <= 1766) || ((c >= 1774 && c <= 1775) || ((c >= 1786 && c <= 1808) || ((c >= 1810 && c <= 1839) || ((c >= 1869 && c <= 1957) || c == 1969 || ((c >= 1984 && c <= 2026) || ((c >= 2036 && c <= 2037) || ((c >= 2042 && c <= 2069) || c == 2074 || c == 2084 || c == 2088 || ((c >= 2096 && c <= 2136) || c == 2142 || ((c >= 2208 && c <= 2220) || c == 8207 || c == 64285 || ((c >= 64287 && c <= 64296) || ((c >= 64298 && c <= 64335) || ((c >= 64336 && c <= 64829) || ((c >= 64848 && c <= 65020) || ((c >= 65136 && c <= 65276) || ((c >= 2048 && c <= 2331) || ((c >= 2336 && c <= 2560) || ((c >= 2576 && c <= 2611) || ((c >= 2624 && c <= 2869) || ((c >= 2880 && c <= 3144) || (c >= 60928 && c <= 61115))))))))))))))))))))))))) ? 1 : 0;
        }
        return 2;
    }

    private static boolean onStartOfLine(char[] cArr, int i) {
        for (int i2 = i - 1; i2 >= 0 && cArr[i2] != '\n'; i2--) {
            if (Character.isLetter(cArr[i2])) {
                return false;
            }
        }
        return true;
    }
}
