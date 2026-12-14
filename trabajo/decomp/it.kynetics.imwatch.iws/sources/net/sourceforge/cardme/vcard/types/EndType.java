package net.sourceforge.cardme.vcard.types;

import net.sourceforge.cardme.util.Util;
import net.sourceforge.cardme.vcard.EncodingType;
import net.sourceforge.cardme.vcard.VCardType;
import net.sourceforge.cardme.vcard.features.EndFeature;

/* loaded from: classes.dex */
public class EndType extends Type implements EndFeature {
    private static final long serialVersionUID = -1385583606173367312L;

    public EndType() {
        super(EncodingType.EIGHT_BIT);
    }

    @Override // net.sourceforge.cardme.vcard.features.EndFeature
    public EndFeature clone() {
        EndType endType = new EndType();
        endType.setParameterTypeStyle(getParameterTypeStyle());
        endType.setEncodingType(getEncodingType());
        endType.setID(getID());
        return endType;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public boolean equals(Object obj) {
        if (obj == null || !(obj instanceof EndType)) {
            return false;
        }
        return this == obj || ((EndType) obj).hashCode() == hashCode();
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public String getTypeString() {
        return VCardType.END.getType();
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public int hashCode() {
        return Util.generateHashCode(toString());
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
        if (this.id != null) {
            sb.append(this.id);
            sb.append(",");
        }
        sb.deleteCharAt(sb.length() - 1);
        sb.append(" ]");
        return sb.toString();
    }
}
