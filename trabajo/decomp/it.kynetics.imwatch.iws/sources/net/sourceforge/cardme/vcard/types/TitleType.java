package net.sourceforge.cardme.vcard.types;

import net.sourceforge.cardme.util.Util;
import net.sourceforge.cardme.vcard.EncodingType;
import net.sourceforge.cardme.vcard.VCardType;
import net.sourceforge.cardme.vcard.features.TitleFeature;
import net.sourceforge.cardme.vcard.types.parameters.ParameterTypeStyle;

/* loaded from: classes.dex */
public class TitleType extends Type implements TitleFeature {
    private static final long serialVersionUID = 2935273649277335950L;
    private String title;

    public TitleType() {
        this(null);
    }

    public TitleType(String str) {
        super(EncodingType.EIGHT_BIT, ParameterTypeStyle.PARAMETER_VALUE_LIST);
        this.title = null;
        setTitle(str);
    }

    @Override // net.sourceforge.cardme.vcard.features.TitleFeature
    public void clearTitle() {
        this.title = null;
    }

    @Override // net.sourceforge.cardme.vcard.features.TitleFeature
    public TitleFeature clone() {
        TitleType titleType = new TitleType();
        if (this.title != null) {
            titleType.setTitle(new String(this.title));
        }
        titleType.setParameterTypeStyle(getParameterTypeStyle());
        titleType.setEncodingType(getEncodingType());
        titleType.setID(getID());
        return titleType;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public boolean equals(Object obj) {
        if (obj == null || !(obj instanceof TitleType)) {
            return false;
        }
        return this == obj || ((TitleType) obj).hashCode() == hashCode();
    }

    @Override // net.sourceforge.cardme.vcard.features.TitleFeature
    public String getTitle() {
        return this.title;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public String getTypeString() {
        return VCardType.TITLE.getType();
    }

    @Override // net.sourceforge.cardme.vcard.features.TitleFeature
    public boolean hasTitle() {
        return this.title != null;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public int hashCode() {
        return Util.generateHashCode(toString());
    }

    @Override // net.sourceforge.cardme.vcard.features.TitleFeature
    public void setTitle(String str) {
        this.title = str;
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
        if (this.title != null) {
            sb.append(this.title);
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
