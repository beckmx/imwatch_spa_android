package net.sourceforge.cardme.vcard.types.parameters;

import net.sourceforge.cardme.vcard.VCardType;

/* loaded from: classes.dex */
public enum AddressParameterType {
    DOM("DOM", "Domestic"),
    INTL("INTL", "International"),
    POSTAL("POSTAL", "Postal"),
    PARCEL("PARCEL", "Parcel"),
    HOME("HOME", "Home"),
    WORK("WORK", "Work"),
    OTHER("OTHER", "Other"),
    PREF("PREF", "Preferred"),
    NON_STANDARD("NON_STANDARD", "Non-Standard");

    private String desc;
    private String type;

    AddressParameterType(String str, String str2) {
        this.type = str;
        this.desc = str2;
    }

    public String getDescription() {
        return this.desc;
    }

    public VCardType getParentType() {
        return VCardType.ADR;
    }

    public String getType() {
        return this.type;
    }
}
