package net.sourceforge.cardme.vcard.types;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import net.sourceforge.cardme.util.Util;
import net.sourceforge.cardme.vcard.EncodingType;
import net.sourceforge.cardme.vcard.VCardType;
import net.sourceforge.cardme.vcard.features.TelephoneFeature;
import net.sourceforge.cardme.vcard.types.parameters.ParameterTypeStyle;
import net.sourceforge.cardme.vcard.types.parameters.TelephoneParameterType;
import net.sourceforge.cardme.vcard.types.parameters.XTelephoneParameterType;

/* loaded from: classes.dex */
public class TelephoneType extends Type implements TelephoneFeature {
    private static final long serialVersionUID = 7932103322126989668L;
    private String telephone;
    private List<TelephoneParameterType> telephoneParameterTypes;
    private List<XTelephoneParameterType> xtendedTelephoneParameterTypes;

    public TelephoneType() {
        this(null);
    }

    public TelephoneType(String str) {
        super(EncodingType.EIGHT_BIT, ParameterTypeStyle.PARAMETER_VALUE_LIST);
        this.telephone = null;
        this.telephoneParameterTypes = null;
        this.xtendedTelephoneParameterTypes = null;
        setTelephone(str);
        this.telephoneParameterTypes = new ArrayList();
        this.xtendedTelephoneParameterTypes = new ArrayList();
    }

    public TelephoneType(String str, TelephoneParameterType telephoneParameterType) {
        this(str);
        addTelephoneParameterType(telephoneParameterType);
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public void addExtendedTelephoneParameterType(XTelephoneParameterType xTelephoneParameterType) {
        this.xtendedTelephoneParameterTypes.add(xTelephoneParameterType);
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public void addTelephoneParameterType(TelephoneParameterType telephoneParameterType) {
        this.telephoneParameterTypes.add(telephoneParameterType);
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public void clearExtendedTelephoneParameterTypes() {
        this.xtendedTelephoneParameterTypes.clear();
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public void clearTelephoneParameterTypes() {
        this.telephoneParameterTypes.clear();
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public TelephoneFeature clone() {
        TelephoneType telephoneType = new TelephoneType();
        if (this.telephone != null) {
            telephoneType.setTelephone(new String(this.telephone));
        }
        if (!this.telephoneParameterTypes.isEmpty()) {
            for (int i = 0; i < this.telephoneParameterTypes.size(); i++) {
                telephoneType.addTelephoneParameterType(this.telephoneParameterTypes.get(i));
            }
        }
        if (!this.xtendedTelephoneParameterTypes.isEmpty()) {
            for (int i2 = 0; i2 < this.xtendedTelephoneParameterTypes.size(); i2++) {
                telephoneType.addExtendedTelephoneParameterType(this.xtendedTelephoneParameterTypes.get(i2));
            }
        }
        telephoneType.setParameterTypeStyle(getParameterTypeStyle());
        telephoneType.setEncodingType(getEncodingType());
        telephoneType.setID(getID());
        return telephoneType;
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public boolean containsAllExtendedTelephoneParameterTypes(List<XTelephoneParameterType> list) {
        return this.xtendedTelephoneParameterTypes.containsAll(list);
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public boolean containsAllTelephoneParameterTypes(List<TelephoneParameterType> list) {
        return this.telephoneParameterTypes.containsAll(list);
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public boolean containsExtendedTelephoneParameterType(XTelephoneParameterType xTelephoneParameterType) {
        return this.xtendedTelephoneParameterTypes.contains(xTelephoneParameterType);
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public boolean containsTelephoneParameterType(TelephoneParameterType telephoneParameterType) {
        return this.telephoneParameterTypes.contains(telephoneParameterType);
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public boolean equals(Object obj) {
        if (obj == null || !(obj instanceof TelephoneType)) {
            return false;
        }
        return this == obj || ((TelephoneType) obj).hashCode() == hashCode();
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public int getExtendedTelephoneParameterSize() {
        return this.xtendedTelephoneParameterTypes.size();
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public Iterator<XTelephoneParameterType> getExtendedTelephoneParameterTypes() {
        return this.xtendedTelephoneParameterTypes.listIterator();
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public List<XTelephoneParameterType> getExtendedTelephoneParameterTypesList() {
        return Collections.unmodifiableList(this.xtendedTelephoneParameterTypes);
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public String getTelephone() {
        return this.telephone;
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public int getTelephoneParameterSize() {
        return this.telephoneParameterTypes.size();
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public Iterator<TelephoneParameterType> getTelephoneParameterTypes() {
        return this.telephoneParameterTypes.listIterator();
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public List<TelephoneParameterType> getTelephoneParameterTypesList() {
        return Collections.unmodifiableList(this.telephoneParameterTypes);
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public String getTypeString() {
        return VCardType.TEL.getType();
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public boolean hasExtendedTelephoneParameterTypes() {
        return !this.xtendedTelephoneParameterTypes.isEmpty();
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public boolean hasTelephone() {
        return this.telephone != null;
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public boolean hasTelephoneParameterTypes() {
        return !this.telephoneParameterTypes.isEmpty();
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public int hashCode() {
        return Util.generateHashCode(toString());
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public void removeExtendedTelephoneParameterType(XTelephoneParameterType xTelephoneParameterType) {
        this.xtendedTelephoneParameterTypes.remove(xTelephoneParameterType);
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public void removeTelephoneParameterType(TelephoneParameterType telephoneParameterType) {
        this.telephoneParameterTypes.remove(telephoneParameterType);
    }

    @Override // net.sourceforge.cardme.vcard.features.TelephoneFeature
    public void setTelephone(String str) {
        this.telephone = str;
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
        if (this.telephone != null) {
            sb.append(this.telephone);
            sb.append(",");
        }
        if (!this.telephoneParameterTypes.isEmpty()) {
            for (int i = 0; i < this.telephoneParameterTypes.size(); i++) {
                sb.append(this.telephoneParameterTypes.get(i).getType());
                sb.append(",");
            }
        }
        if (!this.xtendedTelephoneParameterTypes.isEmpty()) {
            for (int i2 = 0; i2 < this.xtendedTelephoneParameterTypes.size(); i2++) {
                sb.append(this.xtendedTelephoneParameterTypes.get(i2).getType());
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
