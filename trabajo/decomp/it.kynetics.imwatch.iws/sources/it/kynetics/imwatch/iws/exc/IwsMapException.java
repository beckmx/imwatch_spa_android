package it.kynetics.imwatch.iws.exc;

import com.stonestreetone.bluetopiapm.MAPM;

/* loaded from: classes.dex */
public class IwsMapException extends IwsException {
    private static final long serialVersionUID = 1;
    private String address;
    private MAPM.ConnectionStatus hfp_status;

    public IwsMapException() {
    }

    public IwsMapException(String str) {
        super(str);
    }

    public IwsMapException(String str, MAPM.ConnectionStatus connectionStatus, String str2) {
        super(str);
        this.hfp_status = connectionStatus;
        this.address = str2;
    }

    public IwsMapException(String str, Throwable th) {
        super(str, th);
    }

    public IwsMapException(Throwable th) {
        super(th);
    }

    @Override // it.kynetics.imwatch.iws.exc.IwsException
    public String getAddress() {
        return this.address;
    }

    @Override // it.kynetics.imwatch.iws.exc.IwsException
    public MAPM.ConnectionStatus getStatus() {
        return this.hfp_status;
    }
}
