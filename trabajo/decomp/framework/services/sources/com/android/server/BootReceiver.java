package com.android.server;

import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

/* loaded from: classes.dex */
public class BootReceiver extends BroadcastReceiver {
    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        Intent service = new Intent(context, (Class<?>) LoadAverageService.class);
        ContentResolver res = context.getContentResolver();
        boolean shown = Settings.System.getInt(res, "show_processes", 0) != 0;
        if (shown) {
            context.startService(service);
        }
    }
}
