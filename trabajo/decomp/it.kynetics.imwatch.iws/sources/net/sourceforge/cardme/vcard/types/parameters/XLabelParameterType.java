package net.sourceforge.cardme.vcard.types.parameters;

import net.sourceforge.cardme.vcard.VCardType;

/* loaded from: classes.dex */
public class XLabelParameterType extends XTendedParameterType {
    public XLabelParameterType(String str) {
        super(str);
    }

    public XLabelParameterType(String str, String str2) {
        super(str, str2);
    }

    @Override // net.sourceforge.cardme.vcard.types.parameters.XTendedParameterType
    public String getDescription() {
        return LabelParameterType.NON_STANDARD.getDescription();
    }

    @Override // net.sourceforge.cardme.vcard.types.parameters.XTendedParameterType
    public VCardType getParentType() {
        return VCardType.LABEL;
    }

    @Override // net.sourceforge.cardme.vcard.types.parameters.XTendedParameterType
    public String getType() {
        return LabelParameterType.NON_STANDARD.getType();
    }
}
