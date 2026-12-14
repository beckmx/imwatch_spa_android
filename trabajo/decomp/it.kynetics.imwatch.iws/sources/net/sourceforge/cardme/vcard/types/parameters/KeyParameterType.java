package net.sourceforge.cardme.vcard.types.parameters;

import net.sourceforge.cardme.vcard.VCardType;

/* loaded from: classes.dex */
public enum KeyParameterType {
    ENCODING("ENCODING"),
    TYPE("TYPE"),
    VALUE("VALUE");

    private String typeName;

    KeyParameterType(String str) {
        this.typeName = str;
    }

    public VCardType getParentType() {
        return VCardType.KEY;
    }

    public String getTypeName() {
        return this.typeName;
    }
}
