package net.sourceforge.cardme.vcard.types;

import net.sourceforge.cardme.util.Util;
import net.sourceforge.cardme.vcard.EncodingType;
import net.sourceforge.cardme.vcard.VCardType;
import net.sourceforge.cardme.vcard.VCardVersion;
import net.sourceforge.cardme.vcard.features.VersionFeature;
import net.sourceforge.cardme.vcard.types.parameters.ParameterTypeStyle;

/* loaded from: classes.dex */
public class VersionType extends Type implements VersionFeature {
    private static final long serialVersionUID = -8083962158834088113L;
    private VCardVersion version;

    public VersionType() {
        this(VCardVersion.V3_0);
    }

    public VersionType(VCardVersion vCardVersion) {
        super(EncodingType.EIGHT_BIT, ParameterTypeStyle.PARAMETER_VALUE_LIST);
        this.version = null;
        setVersion(vCardVersion);
    }

    @Override // net.sourceforge.cardme.vcard.features.VersionFeature
    public VersionFeature clone() {
        VersionType versionType = new VersionType();
        if (this.version != null) {
            versionType.setVersion(this.version);
        }
        versionType.setParameterTypeStyle(getParameterTypeStyle());
        versionType.setEncodingType(getEncodingType());
        versionType.setID(getID());
        return versionType;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public boolean equals(Object obj) {
        if (obj == null || !(obj instanceof VersionType)) {
            return false;
        }
        return this == obj || ((VersionType) obj).hashCode() == hashCode();
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public String getTypeString() {
        return VCardType.VERSION.getType();
    }

    @Override // net.sourceforge.cardme.vcard.features.VersionFeature
    public VCardVersion getVersion() {
        return this.version;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public int hashCode() {
        return Util.generateHashCode(toString());
    }

    @Override // net.sourceforge.cardme.vcard.features.VersionFeature
    public void setVersion(VCardVersion vCardVersion) throws NullPointerException {
        if (vCardVersion == null) {
            throw new NullPointerException("version cannot be null.");
        }
        this.version = vCardVersion;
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
        if (this.version != null) {
            sb.append(this.version.getVersion());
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
