package net.sourceforge.cardme.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/* loaded from: classes.dex */
public final class Util {
    private Util() {
    }

    public static <E> List<E> asList(E[] eArr) {
        ArrayList arrayList = new ArrayList(eArr.length);
        for (E e : eArr) {
            arrayList.add(e);
        }
        return arrayList;
    }

    public static int generateHashCode(String... strArr) {
        char[] cArr;
        int i = 0;
        if (strArr.length == 1) {
            strArr[0].length();
            cArr = strArr[0].toCharArray();
        } else {
            for (String str : strArr) {
                i += str.length();
            }
            cArr = new char[i];
            int i2 = 0;
            for (String str2 : strArr) {
                for (int i3 = 0; i3 < str2.length(); i3++) {
                    cArr[i2] = str2.charAt(i3);
                    i2++;
                }
            }
        }
        int i4 = 0;
        for (char c : cArr) {
            i4 = (i4 * 31) + c;
        }
        return i4;
    }

    public static byte[] getFileAsBytes(File file) throws IOException {
        FileInputStream fileInputStream;
        FileInputStream fileInputStream2 = null;
        try {
            fileInputStream = new FileInputStream(file);
        } catch (Throwable th) {
            th = th;
        }
        try {
            byte[] bArr = new byte[(int) file.length()];
            fileInputStream.read(bArr);
            if (fileInputStream != null) {
                fileInputStream.close();
            }
            return bArr;
        } catch (Throwable th2) {
            th = th2;
            fileInputStream2 = fileInputStream;
            if (fileInputStream2 != null) {
                fileInputStream2.close();
            }
            throw th;
        }
    }
}
