package net.sourceforge.cardme.vcard.types;

import net.sourceforge.cardme.util.Util;
import net.sourceforge.cardme.vcard.EncodingType;
import net.sourceforge.cardme.vcard.VCardType;
import net.sourceforge.cardme.vcard.features.MailerFeature;
import net.sourceforge.cardme.vcard.types.parameters.ParameterTypeStyle;

/* loaded from: classes.dex */
public class MailerType extends Type implements MailerFeature {
    private static final long serialVersionUID = 6929011701487135112L;
    private String mailer;

    public MailerType() {
        this(null);
    }

    public MailerType(String str) {
        super(EncodingType.EIGHT_BIT, ParameterTypeStyle.PARAMETER_VALUE_LIST);
        this.mailer = null;
        setMailer(str);
    }

    @Override // net.sourceforge.cardme.vcard.features.MailerFeature
    public void clearMailer() {
        this.mailer = null;
    }

    @Override // net.sourceforge.cardme.vcard.features.MailerFeature
    public MailerFeature clone() {
        MailerType mailerType = new MailerType();
        if (this.mailer != null) {
            mailerType.setMailer(new String(this.mailer));
        }
        mailerType.setParameterTypeStyle(getParameterTypeStyle());
        mailerType.setEncodingType(getEncodingType());
        mailerType.setID(getID());
        return mailerType;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public boolean equals(Object obj) {
        if (obj == null || !(obj instanceof MailerType)) {
            return false;
        }
        return this == obj || ((MailerType) obj).hashCode() == hashCode();
    }

    @Override // net.sourceforge.cardme.vcard.features.MailerFeature
    public String getMailer() {
        return this.mailer;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public String getTypeString() {
        return VCardType.MAILER.getType();
    }

    @Override // net.sourceforge.cardme.vcard.features.MailerFeature
    public boolean hasMailer() {
        return this.mailer != null;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public int hashCode() {
        return Util.generateHashCode(toString());
    }

    @Override // net.sourceforge.cardme.vcard.features.MailerFeature
    public void setMailer(String str) {
        this.mailer = str;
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
        if (this.mailer != null) {
            sb.append(this.mailer);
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
