package net.sourceforge.cardme.vcard.types.parameters;

import net.sourceforge.cardme.vcard.VCardType;

/* loaded from: classes.dex */
public enum IMPPParameterType {
    HOME("HOME", "Home"),
    WORK("WORK", "Work"),
    MOBILE("MOBILE", "Mobile"),
    PREF("PREF", "Preferred"),
    NON_STANDARD("NON_STANDARD", "Non-Standard");

    private String desc;
    private String type;

    IMPPParameterType(String str, String str2) {
        this.type = str;
        this.desc = str2;
    }

    public String getDescription() {
        return this.desc;
    }

    public VCardType getParentType() {
        return VCardType.IMPP;
    }

    public String getType() {
        return this.type;
    }
}
