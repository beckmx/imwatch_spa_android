package it.kynetics.imwatch.iws.exc;

import com.stonestreetone.bluetopiapm.PANM;

/* loaded from: classes.dex */
public class IwsException extends Exception {
    private static final long serialVersionUID = 1;
    private PANM.ConnectionStatus pan_status;

    public IwsException() {
    }

    public IwsException(String str) {
        super(str);
    }

    public IwsException(String str, PANM.ConnectionStatus connectionStatus) {
        super(str);
        this.pan_status = connectionStatus;
    }

    public IwsException(String str, Throwable th) {
        super(str, th);
    }

    public IwsException(Throwable th) {
        super(th);
    }

    public String getAddress() {
        return "";
    }

    public Object getStatus() {
        return null;
    }
}
