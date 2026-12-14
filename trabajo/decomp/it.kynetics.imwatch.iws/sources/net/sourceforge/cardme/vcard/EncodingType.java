package net.sourceforge.cardme.vcard;

/* loaded from: classes.dex */
public enum EncodingType {
    QUOTED_PRINTABLE("QUOTED-PRINTABLE"),
    BASE64("BASE64"),
    EIGHT_BIT("8BIT"),
    SEVEN_BIT("7BIT"),
    BINARY("B"),
    PHONETIC("");

    private String type;

    EncodingType(String str) {
        this.type = str;
    }

    public String getType() {
        return this.type;
    }

    @Override // java.lang.Enum
    public String toString() {
        return this.type;
    }
}
