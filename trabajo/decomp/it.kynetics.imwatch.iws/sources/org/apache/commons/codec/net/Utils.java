package org.apache.commons.codec.net;

import org.apache.commons.codec.DecoderException;

/* loaded from: classes.dex */
class Utils {
    Utils() {
    }

    static int digit16(byte b) throws DecoderException {
        int digit = Character.digit((char) b, 16);
        if (digit == -1) {
            throw new DecoderException(new StringBuffer().append("Invalid URL encoding: not a valid digit (radix 16): ").append((int) b).toString());
        }
        return digit;
    }
}
