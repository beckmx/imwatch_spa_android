package com.google.gson;

import android.support.v4.view.MotionEventCompat;
import java.io.IOException;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/* loaded from: classes.dex */
final class Escaper {
    private static final char[] HEX_CHARS = {'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'};
    private static final Set<Character> HTML_ESCAPE_CHARS;
    private static final Set<Character> JS_ESCAPE_CHARS;
    private final boolean escapeHtmlCharacters;

    static {
        HashSet hashSet = new HashSet();
        hashSet.add('\"');
        hashSet.add('\\');
        JS_ESCAPE_CHARS = Collections.unmodifiableSet(hashSet);
        HashSet hashSet2 = new HashSet();
        hashSet2.add('<');
        hashSet2.add('>');
        hashSet2.add('&');
        hashSet2.add('=');
        hashSet2.add('\'');
        HTML_ESCAPE_CHARS = Collections.unmodifiableSet(hashSet2);
    }

    Escaper(boolean z) {
        this.escapeHtmlCharacters = z;
    }

    private static void appendHexJavaScriptRepresentation(int i, Appendable appendable) throws IOException {
        if (!Character.isSupplementaryCodePoint(i)) {
            appendable.append("\\u").append(HEX_CHARS[(i >>> 12) & 15]).append(HEX_CHARS[(i >>> 8) & 15]).append(HEX_CHARS[(i >>> 4) & 15]).append(HEX_CHARS[i & 15]);
            return;
        }
        char[] chars = Character.toChars(i);
        appendHexJavaScriptRepresentation(chars[0], appendable);
        appendHexJavaScriptRepresentation(chars[1], appendable);
    }

    private void escapeJsonString(CharSequence charSequence, StringBuilder sb) throws IOException {
        int i = 0;
        int length = charSequence.length();
        int i2 = 0;
        while (i2 < length) {
            int codePointAt = Character.codePointAt(charSequence, i2);
            int charCount = Character.charCount(codePointAt);
            if (isControlCharacter(codePointAt) || mustEscapeCharInJsString(codePointAt)) {
                sb.append(charSequence, i, i2);
                i = i2 + charCount;
                switch (codePointAt) {
                    case 8:
                        sb.append("\\b");
                        break;
                    case MotionEventCompat.ACTION_HOVER_ENTER /* 9 */:
                        sb.append("\\t");
                        break;
                    case MotionEventCompat.ACTION_HOVER_EXIT /* 10 */:
                        sb.append("\\n");
                        break;
                    case 12:
                        sb.append("\\f");
                        break;
                    case 13:
                        sb.append("\\r");
                        break;
                    case 34:
                        sb.append("\\\"");
                        break;
                    case 47:
                        sb.append("\\/");
                        break;
                    case 92:
                        sb.append("\\\\");
                        break;
                    default:
                        appendHexJavaScriptRepresentation(codePointAt, sb);
                        break;
                }
            }
            i2 += charCount;
        }
        sb.append(charSequence, i, length);
    }

    private static boolean isControlCharacter(int i) {
        return i < 32 || i == 8232 || i == 8233 || (i >= 127 && i <= 159);
    }

    private boolean mustEscapeCharInJsString(int i) {
        if (Character.isSupplementaryCodePoint(i)) {
            return false;
        }
        char c = (char) i;
        return JS_ESCAPE_CHARS.contains(Character.valueOf(c)) || (this.escapeHtmlCharacters && HTML_ESCAPE_CHARS.contains(Character.valueOf(c)));
    }

    public String escapeJsonString(CharSequence charSequence) {
        StringBuilder sb = new StringBuilder(charSequence.length() + 20);
        try {
            escapeJsonString(charSequence, sb);
            return sb.toString();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
