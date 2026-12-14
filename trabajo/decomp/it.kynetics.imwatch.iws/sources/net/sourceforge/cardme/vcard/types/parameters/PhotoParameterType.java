package net.sourceforge.cardme.vcard.types.parameters;

import net.sourceforge.cardme.vcard.VCardType;

/* loaded from: classes.dex */
public enum PhotoParameterType {
    ENCODING("ENCODING"),
    VALUE("VALUE"),
    TYPE("TYPE");

    private String typeName;

    PhotoParameterType(String str) {
        this.typeName = str;
    }

    public VCardType getParentType() {
        return VCardType.PHOTO;
    }

    public String getTypeName() {
        return this.typeName;
    }
}
