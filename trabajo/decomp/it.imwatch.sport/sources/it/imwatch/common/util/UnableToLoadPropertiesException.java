package it.imwatch.common.util;

/* loaded from: classes.dex */
public class UnableToLoadPropertiesException extends Exception {
    private static final long serialVersionUID = -9043564445696256741L;

    public UnableToLoadPropertiesException(Throwable exception) {
        super(exception);
    }

    public UnableToLoadPropertiesException(String detailMessage) {
        super(detailMessage);
    }

    public UnableToLoadPropertiesException() {
    }
}
