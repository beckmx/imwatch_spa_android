package net.sourceforge.cardme.vcard.types;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.sourceforge.cardme.util.Util;
import net.sourceforge.cardme.vcard.EncodingType;
import net.sourceforge.cardme.vcard.VCardType;
import net.sourceforge.cardme.vcard.features.OrganizationFeature;
import net.sourceforge.cardme.vcard.types.parameters.ParameterTypeStyle;

/* loaded from: classes.dex */
public class OrganizationType extends Type implements OrganizationFeature {
    private static final long serialVersionUID = -2102777767684961308L;
    private List<String> organizations;

    public OrganizationType() {
        super(EncodingType.EIGHT_BIT, ParameterTypeStyle.PARAMETER_VALUE_LIST);
        this.organizations = null;
        this.organizations = new ArrayList();
    }

    public OrganizationType(String str) {
        this();
        addOrganization(str);
    }

    @Override // net.sourceforge.cardme.vcard.features.OrganizationFeature
    public void addOrganization(String str) {
        this.organizations.add(str);
    }

    @Override // net.sourceforge.cardme.vcard.features.OrganizationFeature
    public void clearOrganizations() {
        this.organizations.clear();
    }

    @Override // net.sourceforge.cardme.vcard.features.OrganizationFeature
    public OrganizationFeature clone() {
        OrganizationType organizationType = new OrganizationType();
        if (!this.organizations.isEmpty()) {
            for (int i = 0; i < this.organizations.size(); i++) {
                organizationType.addOrganization(new String(this.organizations.get(i)));
            }
        }
        organizationType.setParameterTypeStyle(getParameterTypeStyle());
        organizationType.setEncodingType(getEncodingType());
        organizationType.setID(getID());
        return organizationType;
    }

    @Override // net.sourceforge.cardme.vcard.features.OrganizationFeature
    public boolean containsOrganization(String str) {
        return this.organizations.contains(str);
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public boolean equals(Object obj) {
        if (obj == null || !(obj instanceof OrganizationType)) {
            return false;
        }
        return this == obj || ((OrganizationType) obj).hashCode() == hashCode();
    }

    @Override // net.sourceforge.cardme.vcard.features.OrganizationFeature
    public Iterator<String> getOrganizations() {
        return this.organizations.listIterator();
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public String getTypeString() {
        return VCardType.ORG.getType();
    }

    @Override // net.sourceforge.cardme.vcard.features.OrganizationFeature
    public boolean hasOrganizations() {
        return !this.organizations.isEmpty();
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public int hashCode() {
        return Util.generateHashCode(toString());
    }

    @Override // net.sourceforge.cardme.vcard.features.OrganizationFeature
    public void removeOrganization(String str) {
        this.organizations.remove(str);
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
        if (!this.organizations.isEmpty()) {
            for (int i = 0; i < this.organizations.size(); i++) {
                sb.append(this.organizations.get(i));
                sb.append(",");
            }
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
