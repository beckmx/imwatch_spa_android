package it.kynetics.imwatch.iws.utils;

import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;

/* loaded from: classes.dex */
public class BindServiceManager<T extends ServiceConnection> {
    private static final ComponentName SERVICE_COMPONENT = new ComponentName("it.kynetics.imwatch.iws", "it.kynetics.imwatch.iws.ImWatchService");
    private final T serviceConn;
    private final Intent serviceIntent = new Intent("android.intent.action.MAIN");

    public BindServiceManager(T t) {
        this.serviceConn = t;
        this.serviceIntent.setComponent(SERVICE_COMPONENT);
    }

    public T getServiceConn() {
        return this.serviceConn;
    }

    public Intent getServiceIntent() {
        return this.serviceIntent;
    }
}
