package it.kynetics.imwatch.iws.map;

import android.annotation.SuppressLint;

/* loaded from: classes.dex */
public enum MapEventAttribute {
    TYPE,
    HANDLE,
    FOLDER,
    MSG_TYPE;

    @Override // java.lang.Enum
    @SuppressLint({"DefaultLocale"})
    public String toString() {
        return name().toLowerCase();
    }
}
