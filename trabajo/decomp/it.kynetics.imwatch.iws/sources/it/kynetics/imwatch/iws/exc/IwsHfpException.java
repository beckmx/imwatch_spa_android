package it.kynetics.imwatch.iws.exc;

import com.stonestreetone.bluetopiapm.HFRM;

/* loaded from: classes.dex */
public class IwsHfpException extends IwsException {
    private static final long serialVersionUID = 1;
    private String address;
    private HFRM.ConnectionStatus hfp_status;

    public IwsHfpException() {
    }

    public IwsHfpException(String str) {
        super(str);
    }

    public IwsHfpException(String str, HFRM.ConnectionStatus connectionStatus, String str2) {
        super(str);
        this.hfp_status = connectionStatus;
        this.address = str2;
    }

    public IwsHfpException(String str, Throwable th) {
        super(str, th);
    }

    public IwsHfpException(Throwable th) {
        super(th);
    }

    @Override // it.kynetics.imwatch.iws.exc.IwsException
    public String getAddress() {
        return this.address;
    }

    @Override // it.kynetics.imwatch.iws.exc.IwsException
    public HFRM.ConnectionStatus getStatus() {
        return this.hfp_status;
    }
}
