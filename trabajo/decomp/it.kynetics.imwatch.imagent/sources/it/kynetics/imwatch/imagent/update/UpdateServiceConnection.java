package it.kynetics.imwatch.imagent.update;

import android.content.ComponentName;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.util.Log;
import it.imwatch.common.Configuration;
import it.kynetics.imwatch.imagent.ImAgentService;
import it.kynetics.imwatch.imagent.json.UpdateApp;
import it.kynetics.imwatch.imcloud.ImCloudService;

/* loaded from: classes.dex */
public class UpdateServiceConnection implements ServiceConnection {
    private UpdateApp app;
    private int currentApp;
    private Handler messageHandler;
    private ImCloudService serviceImCloud;
    private boolean timeoutExpired = false;

    public UpdateServiceConnection(UpdateApp updateApp, int i, Handler handler) {
        this.app = updateApp;
        this.currentApp = i;
        this.messageHandler = handler;
    }

    @Override // android.content.ServiceConnection
    public void onServiceConnected(ComponentName componentName, IBinder iBinder) {
        if (this.timeoutExpired) {
            Log.w(ImAgentService.TAG, "Binding to app's service to receive updates from cloud for app [" + this.app.getId() + "] occurred after timeout so it will be ignored");
            return;
        }
        String id = this.app.getId();
        if (!componentName.getPackageName().equals(id)) {
            Log.w(ImAgentService.TAG, "Binding to app's service to receive updates from cloud for app [" + this.app.getId() + "] occurred after timeout so it will be ignored");
            return;
        }
        this.serviceImCloud = ImCloudService.Stub.asInterface(iBinder);
        if (this.serviceImCloud == null) {
            Log.e(ImAgentService.TAG, "Binder for app [" + id + "] is null");
        }
        try {
            this.serviceImCloud.updateFromCloud(this.app.isNotificationActive(), this.app.getAppData());
        } catch (Exception e) {
            if (Configuration.LOG_ENABLED) {
                Log.e(ImAgentService.TAG, "Error updating app [" + id + "]", e);
            }
        }
        Message message = new Message();
        message.what = 0;
        message.arg1 = this.currentApp;
        this.messageHandler.handleMessage(message);
    }

    @Override // android.content.ServiceConnection
    public void onServiceDisconnected(ComponentName componentName) {
        this.serviceImCloud = null;
    }

    public void timeoutExpired() {
        this.timeoutExpired = true;
    }
}
