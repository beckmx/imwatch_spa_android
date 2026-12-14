package net.sourceforge.cardme.vcard.types.parameters;

import net.sourceforge.cardme.vcard.VCardType;

/* loaded from: classes.dex */
public enum BirthdayParameterType {
    DATE("DATE"),
    DATE_TIME("DATE-TIME");

    private String typeName;

    BirthdayParameterType(String str) {
        this.typeName = str;
    }

    public VCardType getParentType() {
        return VCardType.BDAY;
    }

    public String getTypeName() {
        return this.typeName;
    }
}
