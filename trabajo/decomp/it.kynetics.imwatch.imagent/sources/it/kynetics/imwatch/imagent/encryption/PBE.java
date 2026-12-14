package it.kynetics.imwatch.imagent.encryption;

/* loaded from: classes.dex */
public class PBE {
    public static String separator = " *** ";
    private byte[] ciphertext;
    private byte[] iv;

    public PBE(String str) {
        this(str, separator);
    }

    public PBE(String str, String str2) {
        int indexOf = str.indexOf(str2);
        this.iv = Base64.decodeBase64(str.substring(0, indexOf).getBytes());
        this.ciphertext = Base64.decodeBase64(str.substring(str2.length() + indexOf).getBytes());
    }

    public PBE(byte[] bArr, byte[] bArr2) {
        this.iv = bArr;
        this.ciphertext = bArr2;
    }

    public byte[] getCiphertext() {
        return this.ciphertext;
    }

    public byte[] getIv() {
        return this.iv;
    }

    public String toString() {
        return new String(Base64.encodeBase64(this.iv)) + separator + new String(Base64.encodeBase64(this.ciphertext));
    }
}
