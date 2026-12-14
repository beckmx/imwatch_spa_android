package it.kynetics.imwatch.iws.map;

import android.annotation.SuppressLint;

/* loaded from: classes.dex */
public enum MapMsgAttribute {
    HANDLE,
    SUBJECT,
    DATETIME,
    SENDER_NAME,
    SENDER_ADDRESSING,
    TYPE,
    SIZE,
    RECEPTION_STATUS,
    ATTACHMENT_SIZE;

    @Override // java.lang.Enum
    @SuppressLint({"DefaultLocale"})
    public String toString() {
        return name().toLowerCase();
    }
}
