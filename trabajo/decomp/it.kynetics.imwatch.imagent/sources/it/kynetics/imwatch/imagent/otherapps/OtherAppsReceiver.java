package it.kynetics.imwatch.imagent.otherapps;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import it.kynetics.imwatch.imagent.ImAgentConstants;

/* loaded from: classes.dex */
public class OtherAppsReceiver extends BroadcastReceiver {
    private static final String DONE_EXTEND_KEY = "DONE_EXTEND";
    private static final String SENDER_PROCESS_KEY = "SENDER_PROCESS";
    private boolean mRequestUpdate;
    private String mSender_pkg;

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        Bundle extras;
        Intent intent2;
        if (!ImAgentConstants.ACTION_UPDATE_DONE.equals(intent.getAction()) || (extras = intent.getExtras()) == null) {
            return;
        }
        this.mSender_pkg = extras.getString("SENDER_PROCESS");
        this.mRequestUpdate = extras.getBoolean("DONE_EXTEND", false);
        if (this.mRequestUpdate) {
            intent2 = new Intent(context, (Class<?>) OtherAppsService.class);
            intent2.putExtra(OtherAppsService.BUNDLE_PROCESS, this.mSender_pkg);
            intent2.putExtra(OtherAppsService.BUNDLE_FILTER, 3);
            intent2.putExtra(ImAgentConstants.BUNDLE_DONE_EXTEND_KEY, extras.getBundle(ImAgentConstants.BUNDLE_DONE_EXTEND_KEY));
            intent2.setAction(ImAgentConstants.ACTION_FILTER_OTHERAPPS);
        } else {
            intent2 = new Intent(context, (Class<?>) OtherAppsService.class);
            intent2.putExtra(OtherAppsService.BUNDLE_PROCESS, this.mSender_pkg);
            intent2.putExtra(OtherAppsService.BUNDLE_FILTER, 1);
            intent2.setAction(ImAgentConstants.ACTION_FILTER_OTHERAPPS);
        }
        context.startService(intent2);
    }
}
