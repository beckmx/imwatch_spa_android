package it.kynetics.imwatch.iws.map;

import android.annotation.SuppressLint;

/* loaded from: classes.dex */
public enum MapMessageBodyComponent {
    SENDER,
    TEXT;

    @Override // java.lang.Enum
    @SuppressLint({"DefaultLocale"})
    public String toString() {
        return name().toLowerCase();
    }
}
