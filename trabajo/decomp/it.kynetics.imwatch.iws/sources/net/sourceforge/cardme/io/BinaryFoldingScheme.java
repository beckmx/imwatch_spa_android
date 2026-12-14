package net.sourceforge.cardme.io;

import net.sourceforge.cardme.util.VCardUtils;

/* loaded from: classes.dex */
public enum BinaryFoldingScheme {
    MIME_DIR(75, VCardUtils.SP),
    MS_OUTLOOK(72, VCardUtils.SP),
    MAC_ADDRESS_BOOK(76, "  "),
    NONE(-1, "");

    private String indent;
    private int maxChars;

    BinaryFoldingScheme(int i, String str) {
        this.maxChars = -1;
        this.indent = "";
        this.maxChars = i;
        this.indent = str;
    }

    public String getIndent() {
        return this.indent;
    }

    public int getMaxChars() {
        return this.maxChars;
    }
}
