package it.kynetics.imwatch.imagent.encryption;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/* loaded from: classes.dex */
public class EncryptionUtil {
    private static final String MESSAGE_ID = "dgslkgnfklg#456fg786453jg%h1kghiongew&gdhngirlnhl4846312315786##";
    private static Logger logger = Logger.getLogger(EncryptionUtil.class.getName());

    public static String decrypt(PBE pbe) {
        try {
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            IvParameterSpec ivParameterSpec = new IvParameterSpec(pbe.getIv());
            MessageDigest messageDigest = MessageDigest.getInstance("SHA-256");
            messageDigest.update(MESSAGE_ID.getBytes());
            byte[] bArr = new byte[16];
            System.arraycopy(messageDigest.digest(), 0, bArr, 0, bArr.length);
            cipher.init(2, new SecretKeySpec(bArr, "AES"), ivParameterSpec);
            return new String(cipher.doFinal(pbe.getCiphertext()));
        } catch (Exception e) {
            logger.log(Level.WARNING, "decrypt, Error", (Throwable) e);
            return null;
        }
    }

    public static PBE encrypt(String str) {
        try {
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            byte[] bArr = new byte[cipher.getBlockSize()];
            new SecureRandom().nextBytes(bArr);
            IvParameterSpec ivParameterSpec = new IvParameterSpec(bArr);
            MessageDigest messageDigest = MessageDigest.getInstance("SHA-256");
            messageDigest.update(MESSAGE_ID.getBytes());
            byte[] bArr2 = new byte[16];
            System.arraycopy(messageDigest.digest(), 0, bArr2, 0, bArr2.length);
            cipher.init(1, new SecretKeySpec(bArr2, "AES"), ivParameterSpec);
            return new PBE(bArr, cipher.doFinal(str.getBytes("UTF-8")));
        } catch (Exception e) {
            logger.log(Level.WARNING, "encrypt, Error", (Throwable) e);
            return null;
        }
    }
}
