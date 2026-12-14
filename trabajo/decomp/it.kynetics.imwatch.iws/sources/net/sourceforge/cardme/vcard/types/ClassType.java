package net.sourceforge.cardme.vcard.types;

import net.sourceforge.cardme.util.Util;
import net.sourceforge.cardme.vcard.EncodingType;
import net.sourceforge.cardme.vcard.VCardType;
import net.sourceforge.cardme.vcard.features.ClassFeature;
import net.sourceforge.cardme.vcard.types.parameters.ParameterTypeStyle;

/* loaded from: classes.dex */
public class ClassType extends Type implements ClassFeature {
    private static final long serialVersionUID = -8695053679461899356L;
    private String securityClass;

    public ClassType() {
        this(null);
    }

    public ClassType(String str) {
        super(EncodingType.EIGHT_BIT, ParameterTypeStyle.PARAMETER_VALUE_LIST);
        this.securityClass = null;
        setSecurityClass(str);
    }

    @Override // net.sourceforge.cardme.vcard.features.ClassFeature
    public void clearSecurityClass() {
        this.securityClass = null;
    }

    @Override // net.sourceforge.cardme.vcard.features.ClassFeature
    public ClassFeature clone() {
        ClassType classType = new ClassType();
        if (this.securityClass != null) {
            classType.setSecurityClass(new String(this.securityClass));
        }
        classType.setParameterTypeStyle(getParameterTypeStyle());
        classType.setEncodingType(getEncodingType());
        classType.setID(getID());
        return classType;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public boolean equals(Object obj) {
        if (obj == null || !(obj instanceof ClassType)) {
            return false;
        }
        return this == obj || ((ClassType) obj).hashCode() == hashCode();
    }

    @Override // net.sourceforge.cardme.vcard.features.ClassFeature
    public String getSecurityClass() {
        return this.securityClass;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public String getTypeString() {
        return VCardType.CLASS.getType();
    }

    @Override // net.sourceforge.cardme.vcard.features.ClassFeature
    public boolean hasSecurityClass() {
        return this.securityClass != null;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public int hashCode() {
        return Util.generateHashCode(toString());
    }

    @Override // net.sourceforge.cardme.vcard.features.ClassFeature
    public void setSecurityClass(String str) {
        this.securityClass = str;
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
        if (this.securityClass != null) {
            sb.append(this.securityClass);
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
