package net.sourceforge.cardme.vcard.features;

/* loaded from: classes.dex */
public interface ProfileFeature extends TypeTools {
    void clearProfile();

    /* renamed from: clone */
    ProfileFeature mo25clone();

    String getProfile();

    boolean hasProfile();

    void setProfile(String str) throws IllegalArgumentException;
}
