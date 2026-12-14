package net.sourceforge.cardme.vcard.types;

import net.sourceforge.cardme.util.Util;
import net.sourceforge.cardme.vcard.EncodingType;
import net.sourceforge.cardme.vcard.VCardType;
import net.sourceforge.cardme.vcard.features.DisplayableNameFeature;

/* loaded from: classes.dex */
public class DisplayableNameType extends Type implements DisplayableNameFeature {
    private static final long serialVersionUID = 3559747222624145905L;
    private String name;

    public DisplayableNameType() {
        super(EncodingType.EIGHT_BIT);
        this.name = null;
    }

    public DisplayableNameType(String str) {
        super(EncodingType.EIGHT_BIT);
        this.name = null;
        setName(str);
    }

    @Override // net.sourceforge.cardme.vcard.features.DisplayableNameFeature
    public DisplayableNameFeature clone() {
        DisplayableNameType displayableNameType = new DisplayableNameType();
        if (this.name != null) {
            displayableNameType.setName(this.name);
        }
        displayableNameType.setEncodingType(getEncodingType());
        displayableNameType.setID(getID());
        return displayableNameType;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public boolean equals(Object obj) {
        if (obj == null || !(obj instanceof DisplayableNameType)) {
            return false;
        }
        return this == obj || ((DisplayableNameType) obj).hashCode() == hashCode();
    }

    @Override // net.sourceforge.cardme.vcard.features.DisplayableNameFeature
    public String getName() {
        return this.name;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public String getTypeString() {
        return VCardType.NAME.getType();
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public int hashCode() {
        return Util.generateHashCode(toString());
    }

    @Override // net.sourceforge.cardme.vcard.features.DisplayableNameFeature
    public void setName(String str) {
        this.name = str;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(getClass().getName());
        sb.append("[ ");
        if (this.encodingType != null) {
            sb.append(this.encodingType.getType());
            sb.append(",");
        }
        if (this.name != null) {
            sb.append(this.name);
            sb.append(",");
        }
        if (this.id != null) {
            sb.append(this.id);
            sb.append(",");
        }
        sb.deleteCharAt(sb.length() - 1);
        sb.append(" ]");
        return sb.toString();
    }
}
