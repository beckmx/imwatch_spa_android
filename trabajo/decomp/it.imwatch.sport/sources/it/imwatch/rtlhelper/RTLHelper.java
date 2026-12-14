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

        public struc(char Character, char EndGlyph, char IniGlyph, char MidGlyph, char IsoGlyph) {
            this.character = Character;
            this.endGlyph = EndGlyph;
            this.iniGlyph = IniGlyph;
            this.midGlyph = MidGlyph;
            this.isoGlyph = IsoGlyph;
        }
    }

    private static boolean isFromTheSet1(char ch) {
        for (int i = 0; i < 28; i++) {
            if (ch == theSet1[i]) {
                return true;
            }
        }
        return false;
    }

    private static boolean isFromTheSet2(char ch) {
        for (int i = 0; i < 14; i++) {
            if (ch == theSet2[i]) {
                return true;
            }
        }
        return false;
    }

    public static String convert(String in) {
        boolean linkAfter;
        boolean linkBefore;
        if (1 != 0) {
            boolean wasLastCharacterRTL = false;
            boolean wasLastCharacterDigit = false;
            boolean hasRTL = false;
            boolean embedding = false;
            int lastParagraphLTRChars = 0;
            int lastParagraphRTLChars = 0;
            int lastParagraphIndexStart = 0;
            int newLineTrickForMultiLineLTRWordsBlankProblemIndex = -1;
            int spacesInEmbedded = 0;
            try {
                StringBuilder sbOut = new StringBuilder();
                char[] chIn = in.toCharArray();
                for (int i = 0; i < in.length(); i++) {
                    char ch = chIn[i];
                    if ((ch == '\n' || i == in.length() - 1) && in.length() != 1) {
                        if (lastParagraphRTLChars != 0 || lastParagraphLTRChars != 0) {
                            if (lastParagraphRTLChars > lastParagraphLTRChars) {
                                sbOut.insert((lastParagraphIndexStart == 0 ? 0 : 2) + lastParagraphIndexStart, RTL_MARK_CHAR);
                                int offset = lastParagraphIndexStart == 0 ? 0 : 2;
                                try {
                                    if (Character.isDigit(sbOut.charAt(lastParagraphIndexStart + offset + 2))) {
                                        sbOut.insert(lastParagraphIndexStart + offset + 2, RTL_MARK_CHAR);
                                        sbOut.insert(lastParagraphIndexStart + offset + 3, LTR_MARK_CHAR);
                                    }
                                } catch (Exception e) {
                                }
                            } else {
                                sbOut.insert(lastParagraphIndexStart, LTR_MARK_CHAR);
                            }
                        }
                        lastParagraphIndexStart = sbOut.length() - 1;
                    }
                    if (Character.isDigit(ch)) {
                        if (!wasLastCharacterDigit) {
                            sbOut.append(LTR_EMBEDDING_CHAR);
                        }
                        wasLastCharacterDigit = true;
                    } else if (ch != '.' && ch != ',') {
                        if (wasLastCharacterDigit) {
                            sbOut.append(POP_FORMATTING_CHAR);
                        }
                        wasLastCharacterDigit = false;
                    }
                    int tempCharType = isRTLCharacter(ch);
                    if (tempCharType >= 1) {
                        lastParagraphRTLChars++;
                        hasRTL = true;
                        if (!wasLastCharacterRTL) {
                            if (embedding) {
                                if (!onStartOfLine(chIn, i) && spacesInEmbedded > 2) {
                                    sbOut.append('\n');
                                }
                                embedding = false;
                            }
                            sbOut.append(RTL_MARK_CHAR);
                        }
                        if (tempCharType == 2) {
                            int idx = 0;
                            while (idx < N_DISTINCT_CHARACTERS && arrStruc[idx].character != chIn[i]) {
                                idx++;
                            }
                            if (i == in.length() - 1) {
                                linkAfter = false;
                            } else {
                                linkAfter = isFromTheSet1(chIn[i + 1]) || isFromTheSet2(chIn[i + 1]);
                            }
                            if (i == 0) {
                                linkBefore = false;
                            } else {
                                linkBefore = isFromTheSet1(chIn[i - 1]);
                            }
                            if (idx < N_DISTINCT_CHARACTERS) {
                                if (linkBefore && linkAfter) {
                                    sbOut.append(arrStruc[idx].midGlyph);
                                }
                                if (linkBefore && !linkAfter) {
                                    sbOut.append(arrStruc[idx].endGlyph);
                                }
                                if (!linkBefore && linkAfter) {
                                    sbOut.append(arrStruc[idx].iniGlyph);
                                }
                                if (!linkBefore && !linkAfter) {
                                    sbOut.append(arrStruc[idx].isoGlyph);
                                }
                            } else {
                                sbOut.append(chIn[i]);
                            }
                        } else {
                            sbOut.append(chIn[i]);
                        }
                        wasLastCharacterRTL = true;
                    } else {
                        if (Character.isLetter(ch)) {
                            lastParagraphLTRChars++;
                            if (wasLastCharacterRTL) {
                                newLineTrickForMultiLineLTRWordsBlankProblemIndex = !onStartOfLine(chIn, i) ? sbOut.length() - 1 : -1;
                                if (!onStartOfLine(chIn, i)) {
                                }
                                embedding = true;
                                spacesInEmbedded = 0;
                                sbOut.append(LTR_EMBEDDING_CHAR);
                                wasLastCharacterRTL = false;
                            } else if (!isLTRonStartOfStringAlreadyChecked && isLTRonStartOfString(chIn, i)) {
                                sbOut.insert(lastParagraphIndexStart, LTR_MARK_CHAR);
                                lastParagraphIndexStart++;
                                embedding = true;
                                spacesInEmbedded = 0;
                            }
                        }
                        if (embedding && ch == ' ') {
                            spacesInEmbedded++;
                            if (spacesInEmbedded == 3 && newLineTrickForMultiLineLTRWordsBlankProblemIndex != -1) {
                                sbOut.insert(newLineTrickForMultiLineLTRWordsBlankProblemIndex, '\n');
                            }
                        }
                        sbOut.append(chIn[i]);
                    }
                }
                if (hasRTL) {
                    sbOut.append(NO_BREAK_SPACE);
                }
                String out = sbOut.toString();
                return out.replace(szLamAndAlef, szLa).replace(szLamStickAndAlef, szLaStick);
            } catch (Exception ex) {
                Log.w(TAG, "Error while converting string!\n\t> Input string: " + in, ex);
                return in;
            }
        }
        return in;
    }

    private static boolean onStartOfLine(char[] chIn, int i) {
        for (int i2 = i - 1; i2 >= 0 && chIn[i2] != '\n'; i2--) {
            if (Character.isLetter(chIn[i2])) {
                return false;
            }
        }
        return true;
    }

    private static boolean isLTRonStartOfString(char[] chIn, int i) {
        for (int i2 = i - 1; i2 >= 0; i2--) {
            if (Character.isLetter(chIn[i2])) {
                isLTRonStartOfStringAlreadyChecked = true;
                return false;
            }
        }
        isLTRonStartOfStringAlreadyChecked = true;
        return true;
    }

    private static int isRTLCharacter(char ch) {
        if ((ch >= 1536 && ch <= 1791) || ((ch >= 1872 && ch <= 1919) || ((ch >= 64336 && ch <= 65021) || (ch >= 65136 && ch <= 65279)))) {
            return 2;
        }
        if (ch == 1470 || ch == 1472 || ch == 1475 || ch == 1478 || ((ch >= 1488 && ch <= 1524) || ch == 1544 || ch == 1547 || ch == 1549 || ((ch >= 1563 && ch <= 1610) || ((ch >= 1645 && ch <= 1647) || ((ch >= 1649 && ch <= 1749) || ((ch >= 1765 && ch <= 1766) || ((ch >= 1774 && ch <= 1775) || ((ch >= 1786 && ch <= 1808) || ((ch >= 1810 && ch <= 1839) || ((ch >= 1869 && ch <= 1957) || ch == 1969 || ((ch >= 1984 && ch <= 2026) || ((ch >= 2036 && ch <= 2037) || ((ch >= 2042 && ch <= 2069) || ch == 2074 || ch == 2084 || ch == 2088 || ((ch >= 2096 && ch <= 2136) || ch == 2142 || ((ch >= 2208 && ch <= 2220) || ch == 8207 || ch == 64285 || ((ch >= 64287 && ch <= 64296) || ((ch >= 64298 && ch <= 64335) || ((ch >= 64336 && ch <= 64829) || ((ch >= 64848 && ch <= 65020) || ((ch >= 65136 && ch <= 65276) || ((ch >= 2048 && ch <= 2331) || ((ch >= 2336 && ch <= 2560) || ((ch >= 2576 && ch <= 2611) || ((ch >= 2624 && ch <= 2869) || ((ch >= 2880 && ch <= 3144) || (ch >= 60928 && ch <= 61115)))))))))))))))))))))))))) {
            return 1;
        }
        return 0;
    }

    public static boolean hasRTLChars(String string) {
        char[] arr$ = string.toCharArray();
        for (char c : arr$) {
            if (isRTLCharacter(c) != 0) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasArabicChars(String string) {
        char[] arr$ = string.toCharArray();
        for (char c : arr$) {
            if (isRTLCharacter(c) == 2) {
                return true;
            }
        }
        return false;
    }

    public static Typeface getRTLFont(Context context) {
        if (typeface == null) {
            typeface = Typeface.createFromAsset(context.getAssets(), "DroidNaskh-Regular.ttf");
        }
        return typeface;
    }

    public static Typeface getBestFontForString(String string, Context context) {
        return hasArabicChars(string) ? getRTLFont(context) : Typeface.DEFAULT;
    }
}
