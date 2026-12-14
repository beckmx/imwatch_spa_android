package net.sourceforge.cardme.vcard;

/* loaded from: classes.dex */
public enum VCardVersion {
    V2_1("2.1"),
    V3_0("3.0"),
    V4_0("4.0");

    private String ver;

    VCardVersion(String str) {
        this.ver = str;
    }

    public String getVersion() {
        return this.ver;
    }
}
