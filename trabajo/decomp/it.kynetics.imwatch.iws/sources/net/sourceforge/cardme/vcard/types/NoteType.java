package net.sourceforge.cardme.vcard.types;

import net.sourceforge.cardme.util.Util;
import net.sourceforge.cardme.vcard.EncodingType;
import net.sourceforge.cardme.vcard.VCardType;
import net.sourceforge.cardme.vcard.features.NoteFeature;
import net.sourceforge.cardme.vcard.types.parameters.ParameterTypeStyle;

/* loaded from: classes.dex */
public class NoteType extends Type implements NoteFeature {
    private static final long serialVersionUID = 2669864787867253808L;
    private String note;

    public NoteType() {
        this(null);
    }

    public NoteType(String str) {
        super(EncodingType.EIGHT_BIT, ParameterTypeStyle.PARAMETER_VALUE_LIST);
        this.note = null;
        setNote(str);
    }

    @Override // net.sourceforge.cardme.vcard.features.NoteFeature
    public NoteFeature clone() {
        NoteType noteType = new NoteType();
        if (this.note != null) {
            noteType.setNote(new String(this.note));
        }
        noteType.setParameterTypeStyle(getParameterTypeStyle());
        noteType.setEncodingType(getEncodingType());
        noteType.setID(getID());
        return noteType;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public boolean equals(Object obj) {
        if (obj == null || !(obj instanceof NoteType)) {
            return false;
        }
        return this == obj || ((NoteType) obj).hashCode() == hashCode();
    }

    @Override // net.sourceforge.cardme.vcard.features.NoteFeature
    public String getNote() {
        return this.note;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public String getTypeString() {
        return VCardType.NOTE.getType();
    }

    @Override // net.sourceforge.cardme.vcard.features.NoteFeature
    public boolean hasNote() {
        return this.note != null;
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public int hashCode() {
        return Util.generateHashCode(toString());
    }

    @Override // net.sourceforge.cardme.vcard.features.NoteFeature
    public void setNote(String str) {
        this.note = str;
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
        if (this.note != null) {
            sb.append(this.note);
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
