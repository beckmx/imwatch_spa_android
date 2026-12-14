package net.sourceforge.cardme.vcard.types;

import net.sourceforge.cardme.util.Util;
import net.sourceforge.cardme.vcard.EncodingType;
import net.sourceforge.cardme.vcard.VCardType;
import net.sourceforge.cardme.vcard.features.UIDFeature;
import net.sourceforge.cardme.vcard.types.parameters.ParameterTypeStyle;

/* loaded from: classes.dex */
public class UIDType extends Type implements UIDFeature {
    private static final long serialVersionUID = 4569937555209069573L;
    private String uid;

    public UIDType() {
        this(null);
    }

    public UIDType(String str) {
        super(EncodingType.EIGHT_BIT, ParameterTypeStyle.PARAMETER_VALUE_LIST);
        this.uid = null;
        setUID(str);
    }

    @Override // net.sourceforge.cardme.vcard.features.UIDFeature
    public void clearUID() {
        this.uid = null;
    }

    @Override // net.sourceforge.cardme.vcard.features.UIDFeature
    public UIDFeature clone() {
        UIDType uIDType = new UIDType();
        if (this.uid != null) {
            uIDType.setUID(new String(this.uid));
        }
        uIDType.setParameterTypeStyle(getParameterTypeStyle());
        uIDType.setEncodingType(getEncodingType());
        uIDType.setID(getID());
        return uIDType;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public boolean equals(Object obj) {
        if (obj == null || !(obj instanceof UIDType)) {
            return false;
        }
        return this == obj || ((UIDType) obj).hashCode() == hashCode();
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public String getTypeString() {
        return VCardType.UID.getType();
    }

    @Override // net.sourceforge.cardme.vcard.features.UIDFeature
    public String getUID() {
        return this.uid;
    }

    @Override // net.sourceforge.cardme.vcard.features.UIDFeature
    public boolean hasUID() {
        return this.uid != null;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public int hashCode() {
        return Util.generateHashCode(toString());
    }

    @Override // net.sourceforge.cardme.vcard.features.UIDFeature
    public void setUID(String str) {
        this.uid = str;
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
        if (this.uid != null) {
            sb.append(this.uid);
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
