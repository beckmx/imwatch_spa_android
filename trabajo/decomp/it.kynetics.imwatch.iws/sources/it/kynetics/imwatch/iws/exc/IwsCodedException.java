package it.kynetics.imwatch.iws.exc;

/* loaded from: classes.dex */
public class IwsCodedException extends IwsException {
    private static final long serialVersionUID = 1;
    private final int errorCode;

    public IwsCodedException(int i) {
        this.errorCode = i;
    }

    public IwsCodedException(int i, String str) {
        super(str);
        this.errorCode = i;
    }

    public IwsCodedException(int i, String str, Throwable th) {
        super(str, th);
        this.errorCode = i;
    }

    public IwsCodedException(int i, Throwable th) {
        super(th);
        this.errorCode = i;
    }

    public int getErrorCode() {
        return this.errorCode;
    }
}
