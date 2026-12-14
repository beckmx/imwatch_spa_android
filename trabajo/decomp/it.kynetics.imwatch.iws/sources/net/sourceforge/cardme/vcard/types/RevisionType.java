package net.sourceforge.cardme.vcard.types;

import java.util.Calendar;
import java.util.Date;
import net.sourceforge.cardme.util.Util;
import net.sourceforge.cardme.vcard.EncodingType;
import net.sourceforge.cardme.vcard.VCardType;
import net.sourceforge.cardme.vcard.features.RevisionFeature;
import net.sourceforge.cardme.vcard.types.parameters.ParameterTypeStyle;

/* loaded from: classes.dex */
public class RevisionType extends Type implements RevisionFeature {
    private static final long serialVersionUID = -8483959222221373402L;
    private Calendar revision;

    public RevisionType() {
        this((Calendar) null);
    }

    public RevisionType(Calendar calendar) {
        super(EncodingType.EIGHT_BIT, ParameterTypeStyle.PARAMETER_VALUE_LIST);
        this.revision = null;
        setRevision(calendar);
    }

    public RevisionType(Date date) {
        super(EncodingType.EIGHT_BIT, ParameterTypeStyle.PARAMETER_VALUE_LIST);
        this.revision = null;
        setRevision(date);
    }

    @Override // net.sourceforge.cardme.vcard.features.RevisionFeature
    public void clearRevision() {
        this.revision = null;
    }

    @Override // net.sourceforge.cardme.vcard.features.RevisionFeature
    public RevisionFeature clone() {
        RevisionType revisionType = new RevisionType();
        if (this.revision != null) {
            Calendar calendar = Calendar.getInstance();
            calendar.setTimeInMillis(this.revision.getTimeInMillis());
            revisionType.setRevision(calendar);
        }
        revisionType.setParameterTypeStyle(getParameterTypeStyle());
        revisionType.setEncodingType(getEncodingType());
        revisionType.setID(getID());
        return revisionType;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public boolean equals(Object obj) {
        if (obj == null || !(obj instanceof RevisionType)) {
            return false;
        }
        return this == obj || ((RevisionType) obj).hashCode() == hashCode();
    }

    @Override // net.sourceforge.cardme.vcard.features.RevisionFeature
    public Calendar getRevision() {
        return this.revision;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public String getTypeString() {
        return VCardType.REV.getType();
    }

    @Override // net.sourceforge.cardme.vcard.features.RevisionFeature
    public boolean hasRevision() {
        return this.revision != null;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public int hashCode() {
        return Util.generateHashCode(toString());
    }

    @Override // net.sourceforge.cardme.vcard.features.RevisionFeature
    public void setRevision(Calendar calendar) {
        this.revision = calendar;
    }

    @Override // net.sourceforge.cardme.vcard.features.RevisionFeature
    public void setRevision(Date date) {
        this.revision.setTime(date);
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
        if (this.revision != null) {
            sb.append(this.revision.getTime().toString());
            sb.append(",");
        }
        if (this.id != null) {
            sb.append(this.id);
            sb.append(",");
        }
        sb.deleteCharAt(sb.length() - 1);
        sb.append("]");
        return sb.toString();
    }
}
