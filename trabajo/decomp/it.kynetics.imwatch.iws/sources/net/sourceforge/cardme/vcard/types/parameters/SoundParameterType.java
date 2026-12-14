package net.sourceforge.cardme.vcard.types.parameters;

import net.sourceforge.cardme.vcard.VCardType;

/* loaded from: classes.dex */
public enum SoundParameterType {
    ENCODING("ENCODING"),
    TYPE("TYPE"),
    VALUE("VALUE");

    private String type;

    SoundParameterType(String str) {
        this.type = str;
    }

    public VCardType getParentType() {
        return VCardType.SOUND;
    }

    public String getType() {
        return this.type;
    }
}
