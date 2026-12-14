package net.sourceforge.cardme.vcard.types.parameters;

import net.sourceforge.cardme.vcard.VCardType;

/* loaded from: classes.dex */
public enum LogoParameterType {
    ENCODING("ENCODING"),
    TYPE("TYPE"),
    VALUE("VALUE");

    private String typeName;

    LogoParameterType(String str) {
        this.typeName = str;
    }

    public VCardType getParentType() {
        return VCardType.LOGO;
    }

    public String getTypeName() {
        return this.typeName;
    }
}
