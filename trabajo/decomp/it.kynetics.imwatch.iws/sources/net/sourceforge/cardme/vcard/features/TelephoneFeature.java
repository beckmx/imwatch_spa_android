package net.sourceforge.cardme.vcard.features;

import java.util.Iterator;
import java.util.List;
import net.sourceforge.cardme.vcard.types.parameters.TelephoneParameterType;
import net.sourceforge.cardme.vcard.types.parameters.XTelephoneParameterType;

/* loaded from: classes.dex */
public interface TelephoneFeature extends TypeTools {
    void addExtendedTelephoneParameterType(XTelephoneParameterType xTelephoneParameterType);

    void addTelephoneParameterType(TelephoneParameterType telephoneParameterType);

    void clearExtendedTelephoneParameterTypes();

    void clearTelephoneParameterTypes();

    /* renamed from: clone */
    TelephoneFeature mo31clone();

    boolean containsAllExtendedTelephoneParameterTypes(List<XTelephoneParameterType> list);

    boolean containsAllTelephoneParameterTypes(List<TelephoneParameterType> list);

    boolean containsExtendedTelephoneParameterType(XTelephoneParameterType xTelephoneParameterType);

    boolean containsTelephoneParameterType(TelephoneParameterType telephoneParameterType);

    int getExtendedTelephoneParameterSize();

    Iterator<XTelephoneParameterType> getExtendedTelephoneParameterTypes();

    List<XTelephoneParameterType> getExtendedTelephoneParameterTypesList();

    String getTelephone();

    int getTelephoneParameterSize();

    Iterator<TelephoneParameterType> getTelephoneParameterTypes();

    List<TelephoneParameterType> getTelephoneParameterTypesList();

    boolean hasExtendedTelephoneParameterTypes();

    boolean hasTelephone();

    boolean hasTelephoneParameterTypes();

    void removeExtendedTelephoneParameterType(XTelephoneParameterType xTelephoneParameterType);

    void removeTelephoneParameterType(TelephoneParameterType telephoneParameterType);

    void setTelephone(String str);
}
