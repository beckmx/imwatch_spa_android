package net.sourceforge.cardme.vcard.types;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import net.sourceforge.cardme.util.Util;
import net.sourceforge.cardme.vcard.EncodingType;
import net.sourceforge.cardme.vcard.VCardType;
import net.sourceforge.cardme.vcard.features.NicknameFeature;
import net.sourceforge.cardme.vcard.types.parameters.ParameterTypeStyle;

/* loaded from: classes.dex */
public class NicknameType extends Type implements NicknameFeature {
    private static final long serialVersionUID = -4213177039299977049L;
    private List<String> nicknames;

    public NicknameType() {
        super(EncodingType.EIGHT_BIT, ParameterTypeStyle.PARAMETER_VALUE_LIST);
        this.nicknames = null;
        this.nicknames = new ArrayList();
    }

    @Override // net.sourceforge.cardme.vcard.features.NicknameFeature
    public void addAllNicknames(Collection<String> collection) throws NullPointerException {
        if (collection == null) {
            throw new NullPointerException("Cannot add a null collection of nicknames.");
        }
        this.nicknames.addAll(collection);
    }

    @Override // net.sourceforge.cardme.vcard.features.NicknameFeature
    public void addNickname(String str) throws NullPointerException {
        if (str == null) {
            throw new NullPointerException("Cannot add a null nickname.");
        }
        this.nicknames.add(str);
    }

    @Override // net.sourceforge.cardme.vcard.features.NicknameFeature
    public void clearNicknames() {
        this.nicknames.clear();
    }

    @Override // net.sourceforge.cardme.vcard.features.NicknameFeature
    public NicknameFeature clone() {
        NicknameType nicknameType = new NicknameType();
        if (!this.nicknames.isEmpty()) {
            for (int i = 0; i < this.nicknames.size(); i++) {
                nicknameType.addNickname(new String(this.nicknames.get(i)));
            }
        }
        nicknameType.setParameterTypeStyle(getParameterTypeStyle());
        nicknameType.setEncodingType(getEncodingType());
        nicknameType.setID(getID());
        return nicknameType;
    }

    @Override // net.sourceforge.cardme.vcard.features.NicknameFeature
    public boolean containsNickname(String str) {
        if (str == null) {
            return false;
        }
        return this.nicknames.contains(str);
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public boolean equals(Object obj) {
        if (obj == null || !(obj instanceof NicknameType)) {
            return false;
        }
        return this == obj || ((NicknameType) obj).hashCode() == hashCode();
    }

    @Override // net.sourceforge.cardme.vcard.features.NicknameFeature
    public Iterator<String> getNicknames() {
        return this.nicknames.listIterator();
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public String getTypeString() {
        return VCardType.NICKNAME.getType();
    }

    @Override // net.sourceforge.cardme.vcard.features.NicknameFeature
    public boolean hasNicknames() {
        return !this.nicknames.isEmpty();
    }

    @Override // net.sourceforge.cardme.vcard.types.Type, net.sourceforge.cardme.vcard.features.TypeTools
    public int hashCode() {
        return Util.generateHashCode(toString());
    }

    @Override // net.sourceforge.cardme.vcard.features.NicknameFeature
    public void removeNickname(String str) throws NullPointerException {
        if (str == null) {
            throw new NullPointerException("Cannot remove a null nickname.");
        }
        this.nicknames.remove(str);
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
        if (!this.nicknames.isEmpty()) {
            for (int i = 0; i < this.nicknames.size(); i++) {
                sb.append(this.nicknames.get(i));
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
