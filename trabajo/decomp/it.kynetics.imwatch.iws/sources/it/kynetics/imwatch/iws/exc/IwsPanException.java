package it.kynetics.imwatch.iws.exc;

import com.stonestreetone.bluetopiapm.PANM;

/* loaded from: classes.dex */
public class IwsPanException extends IwsException {
    private static final long serialVersionUID = 1;
    private String address;
    private PANM.ConnectionStatus pan_status;

    public IwsPanException() {
    }

    public IwsPanException(String str) {
        super(str);
    }

    public IwsPanException(String str, PANM.ConnectionStatus connectionStatus, String str2) {
        super(str);
        this.pan_status = connectionStatus;
        this.address = str2;
    }

    public IwsPanException(String str, Throwable th) {
        super(str, th);
    }

    public IwsPanException(Throwable th) {
        super(th);
    }

    @Override // it.kynetics.imwatch.iws.exc.IwsException
    public String getAddress() {
        return this.address;
    }

    @Override // it.kynetics.imwatch.iws.exc.IwsException
    public PANM.ConnectionStatus getStatus() {
        return this.pan_status;
    }
}
