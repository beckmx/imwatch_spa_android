package net.sourceforge.cardme.vcard.types;

import net.sourceforge.cardme.util.Util;
import net.sourceforge.cardme.vcard.EncodingType;
import net.sourceforge.cardme.vcard.VCardType;
import net.sourceforge.cardme.vcard.features.SortStringFeature;
import net.sourceforge.cardme.vcard.types.parameters.ParameterTypeStyle;

/* loaded from: classes.dex */
public class SortStringType extends Type implements SortStringFeature {
    private static final long serialVersionUID = 4978956560890872649L;
    private String sortString;

    public SortStringType() {
        this(null);
    }

    public SortStringType(String str) {
        super(EncodingType.EIGHT_BIT, ParameterTypeStyle.PARAMETER_VALUE_LIST);
        this.sortString = null;
        setSortString(str);
    }

    @Override // net.sourceforge.cardme.vcard.features.SortStringFeature
    public void clearSortString() {
        this.sortString = null;
    }

    @Override // net.sourceforge.cardme.vcard.features.SortStringFeature
    public SortStringFeature clone() {
        SortStringType sortStringType = new SortStringType();
        if (this.sortString != null) {
            sortStringType.setSortString(new String(this.sortString));
        }
        sortStringType.setParameterTypeStyle(getParameterTypeStyle());
        sortStringType.setEncodingType(getEncodingType());
        sortStringType.setID(getID());
        return sortStringType;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public boolean equals(Object obj) {
        if (obj == null || !(obj instanceof SortStringType)) {
            return false;
        }
        return this == obj || ((SortStringType) obj).hashCode() == hashCode();
    }

    @Override // net.sourceforge.cardme.vcard.features.SortStringFeature
    public String getSortString() {
        return this.sortString;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public String getTypeString() {
        return VCardType.SORT_STRING.getType();
    }

    @Override // net.sourceforge.cardme.vcard.features.SortStringFeature
    public boolean hasSortString() {
        return this.sortString != null;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public int hashCode() {
        return Util.generateHashCode(toString());
    }

    @Override // net.sourceforge.cardme.vcard.features.SortStringFeature
    public void setSortString(String str) {
        this.sortString = str;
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
        if (this.sortString != null) {
            sb.append(this.sortString);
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
