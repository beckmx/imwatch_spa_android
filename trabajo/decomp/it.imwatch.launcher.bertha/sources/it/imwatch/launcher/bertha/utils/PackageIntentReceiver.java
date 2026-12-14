package it.imwatch.launcher.bertha.utils;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.util.Log;
import it.imwatch.common.util.DebugHelper;

/* loaded from: classes.dex */
public class PackageIntentReceiver extends BroadcastReceiver {
    final AppsListLoader mLoader;
    private static final String TAG = PackageIntentReceiver.class.getSimpleName();
    private static final boolean DEBUG = DebugHelper.isDebug();
    private static final boolean VERBOSE = DebugHelper.isVerboseDebug();

    public PackageIntentReceiver(AppsListLoader appsListLoader) {
        if (DEBUG) {
            Log.d(TAG, "Initializing the Package Intent receiver");
        }
        this.mLoader = appsListLoader;
        IntentFilter intentFilter = new IntentFilter("android.intent.action.PACKAGE_ADDED");
        intentFilter.addAction("android.intent.action.PACKAGE_REMOVED");
        intentFilter.addAction("android.intent.action.PACKAGE_CHANGED");
        intentFilter.addAction("android.intent.action.PACKAGE_REPLACED");
        intentFilter.addDataScheme("package");
        this.mLoader.getContext().registerReceiver(this, intentFilter);
        this.mLoader.getContext().registerReceiver(this, new IntentFilter());
    }

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        Log.d(TAG, "Package Intent received.");
        if (DEBUG) {
            Log.v(TAG, "Intent\n\t> " + intent.toString());
        }
        this.mLoader.onContentChanged();
    }
}
