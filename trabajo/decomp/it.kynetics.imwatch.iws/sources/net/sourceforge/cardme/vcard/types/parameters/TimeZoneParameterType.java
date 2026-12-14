package net.sourceforge.cardme.vcard.types.parameters;

import net.sourceforge.cardme.vcard.VCardType;

/* loaded from: classes.dex */
public enum TimeZoneParameterType {
    VALUE("VALUE"),
    UTC_OFFSET("UTC-OFFSET");

    private String type;

    TimeZoneParameterType(String str) {
        this.type = str;
    }

    public VCardType getParentType() {
        return VCardType.TZ;
    }

    public String getType() {
        return this.type;
    }
}
