package net.sourceforge.cardme.vcard.types.parameters;

import net.sourceforge.cardme.vcard.VCardType;

/* loaded from: classes.dex */
public enum AgentParameterType {
    VALUE("VALUE");

    private String type;

    AgentParameterType(String str) {
        this.type = str;
    }

    public VCardType getParentType() {
        return VCardType.AGENT;
    }

    public String getType() {
        return this.type;
    }
}
