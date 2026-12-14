package net.sourceforge.cardme.vcard.types;

import net.sourceforge.cardme.util.Util;
import net.sourceforge.cardme.vcard.EncodingType;
import net.sourceforge.cardme.vcard.VCardType;
import net.sourceforge.cardme.vcard.features.ProfileFeature;

/* loaded from: classes.dex */
public class ProfileType extends Type implements ProfileFeature {
    private static final long serialVersionUID = 8574166157122806348L;
    private String profile;

    public ProfileType() {
        super(EncodingType.EIGHT_BIT);
        this.profile = null;
    }

    public ProfileType(String str) {
        super(EncodingType.EIGHT_BIT);
        this.profile = null;
        setProfile(str);
    }

    @Override // net.sourceforge.cardme.vcard.features.ProfileFeature
    public void clearProfile() {
        this.profile = null;
    }

    @Override // net.sourceforge.cardme.vcard.features.ProfileFeature
    public ProfileFeature clone() {
        ProfileType profileType = new ProfileType();
        if (this.profile != null) {
            profileType.setProfile(this.profile);
        }
        profileType.setEncodingType(getEncodingType());
        profileType.setID(getID());
        return profileType;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public boolean equals(Object obj) {
        if (obj == null || !(obj instanceof ProfileType)) {
            return false;
        }
        return this == obj || ((ProfileType) obj).hashCode() == hashCode();
    }

    @Override // net.sourceforge.cardme.vcard.features.ProfileFeature
    public String getProfile() {
        return this.profile;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public String getTypeString() {
        return VCardType.PROFILE.getType();
    }

    @Override // net.sourceforge.cardme.vcard.features.ProfileFeature
    public boolean hasProfile() {
        return this.profile != null;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public int hashCode() {
        return Util.generateHashCode(toString());
    }

    @Override // net.sourceforge.cardme.vcard.features.ProfileFeature
    public void setProfile(String str) throws IllegalArgumentException {
        if (str.compareToIgnoreCase("VCARD") != 0) {
            throw new IllegalArgumentException("profile must be \"VCard\"");
        }
        this.profile = str;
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
        if (this.profile != null) {
            sb.append(this.profile);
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
