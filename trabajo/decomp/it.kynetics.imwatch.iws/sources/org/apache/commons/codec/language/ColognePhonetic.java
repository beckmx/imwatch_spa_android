package org.apache.commons.codec.language;

import java.util.Locale;
import org.apache.commons.codec.EncoderException;
import org.apache.commons.codec.StringEncoder;

/* loaded from: classes.dex */
public class ColognePhonetic implements StringEncoder {
    private static final char[][] PREPROCESS_MAP = {new char[]{196, 'A'}, new char[]{220, 'U'}, new char[]{214, 'O'}, new char[]{223, 'S'}};
    static Class class$java$lang$String;

    private abstract class CologneBuffer {
        protected final char[] data;
        protected int length;
        private final ColognePhonetic this$0;

        public CologneBuffer(ColognePhonetic colognePhonetic, int i) {
            this.this$0 = colognePhonetic;
            this.length = 0;
            this.data = new char[i];
            this.length = 0;
        }

        public CologneBuffer(ColognePhonetic colognePhonetic, char[] cArr) {
            this.this$0 = colognePhonetic;
            this.length = 0;
            this.data = cArr;
            this.length = cArr.length;
        }

        protected abstract char[] copyData(int i, int i2);

        public int length() {
            return this.length;
        }

        public String toString() {
            return new String(copyData(0, this.length));
        }
    }

    private class CologneInputBuffer extends CologneBuffer {
        private final ColognePhonetic this$0;

        /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
        public CologneInputBuffer(ColognePhonetic colognePhonetic, char[] cArr) {
            super(colognePhonetic, cArr);
            this.this$0 = colognePhonetic;
        }

        public void addLeft(char c) {
            this.length++;
            this.data[getNextPos()] = c;
        }

        @Override // org.apache.commons.codec.language.ColognePhonetic.CologneBuffer
        protected char[] copyData(int i, int i2) {
            char[] cArr = new char[i2];
            System.arraycopy(this.data, (this.data.length - this.length) + i, cArr, 0, i2);
            return cArr;
        }

        public char getNextChar() {
            return this.data[getNextPos()];
        }

        protected int getNextPos() {
            return this.data.length - this.length;
        }

        public char removeNext() {
            this.length--;
            return getNextChar();
        }
    }

    private class CologneOutputBuffer extends CologneBuffer {
        private final ColognePhonetic this$0;

        /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
        public CologneOutputBuffer(ColognePhonetic colognePhonetic, int i) {
            super(colognePhonetic, i);
            this.this$0 = colognePhonetic;
        }

        public void addRight(char c) {
            this.data[this.length] = c;
            this.length++;
        }

        @Override // org.apache.commons.codec.language.ColognePhonetic.CologneBuffer
        protected char[] copyData(int i, int i2) {
            char[] cArr = new char[i2];
            System.arraycopy(this.data, i, cArr, 0, i2);
            return cArr;
        }
    }

    private static boolean arrayContains(char[] cArr, char c) {
        for (char c2 : cArr) {
            if (c2 == c) {
                return true;
            }
        }
        return false;
    }

    static Class class$(String str) {
        try {
            return Class.forName(str);
        } catch (ClassNotFoundException e) {
            throw new NoClassDefFoundError().initCause(e);
        }
    }

    private String preprocess(String str) {
        char[] charArray = str.toUpperCase(Locale.GERMAN).toCharArray();
        for (int i = 0; i < charArray.length; i++) {
            if (charArray[i] > 'Z') {
                int i2 = 0;
                while (true) {
                    if (i2 >= PREPROCESS_MAP.length) {
                        break;
                    }
                    if (charArray[i] == PREPROCESS_MAP[i2][0]) {
                        charArray[i] = PREPROCESS_MAP[i2][1];
                        break;
                    }
                    i2++;
                }
            }
        }
        return new String(charArray);
    }

    public String colognePhonetic(String str) {
        char c;
        if (str == null) {
            return null;
        }
        String preprocess = preprocess(str);
        CologneOutputBuffer cologneOutputBuffer = new CologneOutputBuffer(this, preprocess.length() * 2);
        CologneInputBuffer cologneInputBuffer = new CologneInputBuffer(this, preprocess.toCharArray());
        char c2 = '-';
        char c3 = '/';
        int length = cologneInputBuffer.length();
        while (length > 0) {
            char removeNext = cologneInputBuffer.removeNext();
            length = cologneInputBuffer.length();
            char nextChar = length > 0 ? cologneInputBuffer.getNextChar() : '-';
            if (arrayContains(new char[]{'A', 'E', 'I', 'J', 'O', 'U', 'Y'}, removeNext)) {
                c = '0';
            } else if (removeNext == 'H' || removeNext < 'A' || removeNext > 'Z') {
                if (c3 != '/') {
                    c = '-';
                }
            } else if (removeNext == 'B' || (removeNext == 'P' && nextChar != 'H')) {
                c = '1';
            } else if ((removeNext == 'D' || removeNext == 'T') && !arrayContains(new char[]{'S', 'C', 'Z'}, nextChar)) {
                c = '2';
            } else if (arrayContains(new char[]{'W', 'F', 'P', 'V'}, removeNext)) {
                c = '3';
            } else if (arrayContains(new char[]{'G', 'K', 'Q'}, removeNext)) {
                c = '4';
            } else if (removeNext != 'X' || arrayContains(new char[]{'C', 'K', 'Q'}, c2)) {
                c = (removeNext == 'S' || removeNext == 'Z') ? '8' : removeNext == 'C' ? c3 == '/' ? arrayContains(new char[]{'A', 'H', 'K', 'L', 'O', 'Q', 'R', 'U', 'X'}, nextChar) ? '4' : '8' : (arrayContains(new char[]{'S', 'Z'}, c2) || !arrayContains(new char[]{'A', 'H', 'O', 'U', 'K', 'Q', 'X'}, nextChar)) ? '8' : '4' : arrayContains(new char[]{'T', 'D', 'X'}, removeNext) ? '8' : removeNext == 'R' ? '7' : removeNext == 'L' ? '5' : (removeNext == 'M' || removeNext == 'N') ? '6' : removeNext;
            } else {
                c = '4';
                cologneInputBuffer.addLeft('S');
                length++;
            }
            if (c != '-' && ((c3 != c && (c != '0' || c3 == '/')) || c < '0' || c > '8')) {
                cologneOutputBuffer.addRight(c);
            }
            c2 = removeNext;
            c3 = c;
        }
        return cologneOutputBuffer.toString();
    }

    @Override // org.apache.commons.codec.Encoder
    public Object encode(Object obj) throws EncoderException {
        Class cls;
        if (obj instanceof String) {
            return encode((String) obj);
        }
        StringBuffer append = new StringBuffer().append("This method’s parameter was expected to be of the type ");
        if (class$java$lang$String == null) {
            cls = class$("java.lang.String");
            class$java$lang$String = cls;
        } else {
            cls = class$java$lang$String;
        }
        throw new EncoderException(append.append(cls.getName()).append(". But actually it was of the type ").append(obj.getClass().getName()).append(".").toString());
    }

    @Override // org.apache.commons.codec.StringEncoder
    public String encode(String str) {
        return colognePhonetic(str);
    }

    public boolean isEncodeEqual(String str, String str2) {
        return colognePhonetic(str).equals(colognePhonetic(str2));
    }
}
