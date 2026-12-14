package it.kynetics.imwatch.imagent.otherapps;

import android.content.Intent;
import it.imwatch.common.Configuration;
import it.kynetics.imwatch.imagent.ImAgentConstants;

/* loaded from: classes.dex */
public class TimeoutThread extends Thread {
    private String package_name;
    private int wait_time;

    public TimeoutThread(String str, int i) {
        this.wait_time = i;
        this.package_name = str;
    }

    public String getPackageName() {
        return this.package_name;
    }

    @Override // java.lang.Thread, java.lang.Runnable
    public void run() {
        Intent intent = new Intent(OtherAppsService.context, (Class<?>) OtherAppsService.class);
        intent.putExtra(OtherAppsService.BUNDLE_PROCESS, this.package_name);
        intent.putExtra(OtherAppsService.BUNDLE_FILTER, 2);
        intent.setAction(ImAgentConstants.ACTION_FILTER_OTHERAPPS);
        try {
            Thread.sleep(this.wait_time);
        } catch (InterruptedException e) {
            if (Configuration.LOG_ENABLED) {
                return;
            }
        }
        OtherAppsService.context.startService(intent);
    }
}
