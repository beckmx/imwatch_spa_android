package net.sourceforge.cardme.vcard.types;

import net.sourceforge.cardme.util.Util;
import net.sourceforge.cardme.vcard.EncodingType;
import net.sourceforge.cardme.vcard.VCardType;
import net.sourceforge.cardme.vcard.features.RoleFeature;
import net.sourceforge.cardme.vcard.types.parameters.ParameterTypeStyle;

/* loaded from: classes.dex */
public class RoleType extends Type implements RoleFeature {
    private static final long serialVersionUID = 614607702382971884L;
    private String role;

    public RoleType() {
        this(null);
    }

    public RoleType(String str) {
        super(EncodingType.EIGHT_BIT, ParameterTypeStyle.PARAMETER_VALUE_LIST);
        this.role = null;
        setRole(str);
    }

    @Override // net.sourceforge.cardme.vcard.features.RoleFeature
    public void clearRole() {
        this.role = null;
    }

    @Override // net.sourceforge.cardme.vcard.features.RoleFeature
    public RoleFeature clone() {
        RoleType roleType = new RoleType();
        if (this.role != null) {
            roleType.setRole(new String(this.role));
        }
        roleType.setParameterTypeStyle(getParameterTypeStyle());
        roleType.setEncodingType(getEncodingType());
        roleType.setID(getID());
        return roleType;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public boolean equals(Object obj) {
        if (obj == null || !(obj instanceof RoleType)) {
            return false;
        }
        return this == obj || ((RoleType) obj).hashCode() == hashCode();
    }

    @Override // net.sourceforge.cardme.vcard.features.RoleFeature
    public String getRole() {
        return this.role;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public String getTypeString() {
        return VCardType.ROLE.getType();
    }

    @Override // net.sourceforge.cardme.vcard.features.RoleFeature
    public boolean hasRole() {
        return this.role != null;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public int hashCode() {
        return Util.generateHashCode(toString());
    }

    @Override // net.sourceforge.cardme.vcard.features.RoleFeature
    public void setRole(String str) {
        this.role = str;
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
        if (this.role != null) {
            sb.append(this.role);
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
