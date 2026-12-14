package it.kynetics.imwatch.iws.utils;

import android.content.ComponentName;
import android.content.ServiceConnection;
import android.os.IBinder;
import it.kynetics.imwatch.iws.IwsInterface;

/* loaded from: classes.dex */
public class ImWatchServiceConnection implements ServiceConnection {
    private IwsInterface imWatchService = null;

    public IwsInterface getImWatchService() {
        return this.imWatchService;
    }

    public boolean isBound() {
        return this.imWatchService != null;
    }

    public void notifyServiceDisconnected() {
        onServiceDisconnected(null);
    }

    @Override // android.content.ServiceConnection
    public void onServiceConnected(ComponentName componentName, IBinder iBinder) {
        this.imWatchService = IwsInterface.Stub.asInterface(iBinder);
    }

    @Override // android.content.ServiceConnection
    public void onServiceDisconnected(ComponentName componentName) {
        this.imWatchService = null;
    }
}
