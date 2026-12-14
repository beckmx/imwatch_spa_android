package net.sourceforge.cardme.vcard.types;

import java.util.Calendar;
import java.util.Date;
import net.sourceforge.cardme.util.ISOFormat;
import net.sourceforge.cardme.util.Util;
import net.sourceforge.cardme.vcard.EncodingType;
import net.sourceforge.cardme.vcard.VCardType;
import net.sourceforge.cardme.vcard.features.BirthdayFeature;
import net.sourceforge.cardme.vcard.types.parameters.BirthdayParameterType;
import net.sourceforge.cardme.vcard.types.parameters.ParameterTypeStyle;

/* loaded from: classes.dex */
public class BirthdayType extends Type implements BirthdayFeature {
    private static final long serialVersionUID = 1849014633349749198L;
    private Calendar birthday;
    private BirthdayParameterType birthdayParamType;
    private ISOFormat dateTimeFormat;

    public BirthdayType() {
        this((Calendar) null);
    }

    public BirthdayType(Calendar calendar) {
        super(EncodingType.EIGHT_BIT, ParameterTypeStyle.PARAMETER_VALUE_LIST);
        this.birthday = null;
        this.birthdayParamType = null;
        this.dateTimeFormat = ISOFormat.ISO8601_DATE_EXTENDED;
        setBirthday(calendar);
    }

    public BirthdayType(Date date) {
        super(EncodingType.EIGHT_BIT);
        this.birthday = null;
        this.birthdayParamType = null;
        this.dateTimeFormat = ISOFormat.ISO8601_DATE_EXTENDED;
        setBirthday(date);
    }

    @Override // net.sourceforge.cardme.vcard.features.BirthdayFeature
    public void clearBirthdayParameterType() {
        this.birthdayParamType = null;
    }

    @Override // net.sourceforge.cardme.vcard.features.BirthdayFeature
    public BirthdayFeature clone() {
        BirthdayType birthdayType = new BirthdayType();
        if (this.birthday != null) {
            Calendar calendar = Calendar.getInstance();
            calendar.setTimeInMillis(this.birthday.getTimeInMillis());
            birthdayType.setBirthday(calendar);
        }
        birthdayType.setParameterTypeStyle(getParameterTypeStyle());
        birthdayType.setEncodingType(getEncodingType());
        birthdayType.setID(getID());
        return birthdayType;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public boolean equals(Object obj) {
        if (obj == null || !(obj instanceof BirthdayType)) {
            return false;
        }
        return this == obj || ((BirthdayType) obj).hashCode() == hashCode();
    }

    @Override // net.sourceforge.cardme.vcard.features.BirthdayFeature
    public Calendar getBirthday() {
        return this.birthday;
    }

    @Override // net.sourceforge.cardme.vcard.features.BirthdayFeature
    public BirthdayParameterType getBirthdayParameterType() {
        return this.birthdayParamType;
    }

    @Override // net.sourceforge.cardme.vcard.features.BirthdayFeature
    public ISOFormat getISO8601Format() {
        if (this.birthdayParamType == null) {
            return ISOFormat.ISO8601_UTC_TIME_EXTENDED;
        }
        switch (this.birthdayParamType) {
            case DATE:
                switch (this.dateTimeFormat) {
                    case ISO8601_DATE_BASIC:
                    case ISO8601_DATE_EXTENDED:
                        return this.dateTimeFormat;
                    default:
                        return ISOFormat.ISO8601_DATE_EXTENDED;
                }
            case DATE_TIME:
                switch (this.dateTimeFormat) {
                    case ISO8601_TIME_EXTENDED:
                    case ISO8601_UTC_TIME_BASIC:
                    case ISO8601_UTC_TIME_EXTENDED:
                        return this.dateTimeFormat;
                    default:
                        return ISOFormat.ISO8601_UTC_TIME_EXTENDED;
                }
            default:
                return ISOFormat.ISO8601_UTC_TIME_EXTENDED;
        }
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public String getTypeString() {
        return VCardType.BDAY.getType();
    }

    @Override // net.sourceforge.cardme.vcard.features.BirthdayFeature
    public boolean hasBirthdayParameterType() {
        return this.birthdayParamType != null;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public int hashCode() {
        return Util.generateHashCode(toString());
    }

    @Override // net.sourceforge.cardme.vcard.features.BirthdayFeature
    public void setBirthday(Calendar calendar) {
        this.birthday = calendar;
    }

    @Override // net.sourceforge.cardme.vcard.features.BirthdayFeature
    public void setBirthday(Date date) {
        this.birthday.setTime(date);
    }

    @Override // net.sourceforge.cardme.vcard.features.BirthdayFeature
    public void setBirthdayParameterType(BirthdayParameterType birthdayParameterType) {
        this.birthdayParamType = birthdayParameterType;
    }

    @Override // net.sourceforge.cardme.vcard.features.BirthdayFeature
    public void setISO8601Format(ISOFormat iSOFormat) {
        this.dateTimeFormat = iSOFormat;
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
        if (this.birthday != null) {
            sb.append(this.birthday.getTime().toString());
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
