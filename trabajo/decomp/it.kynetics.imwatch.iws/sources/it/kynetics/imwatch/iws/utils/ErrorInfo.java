package it.kynetics.imwatch.iws.utils;

import android.content.Context;

/* loaded from: classes.dex */
public class ErrorInfo {
    private final Context context;
    private final Exception exception;

    public ErrorInfo(Context context, Exception exc) {
        this.context = context;
        this.exception = exc;
    }

    public Context getContext() {
        return this.context;
    }

    public Exception getException() {
        return this.exception;
    }
}
