package com.android.server;

import android.content.Context;
import android.database.Cursor;
import android.provider.Contacts;
import android.util.Log;

/* compiled from: SystemServer.java */
/* loaded from: classes.dex */
class DemoThread extends Thread {
    Context mContext;

    DemoThread(Context context) {
        this.mContext = context;
    }

    @Override // java.lang.Thread, java.lang.Runnable
    public void run() {
        try {
            Cursor c = this.mContext.getContentResolver().query(Contacts.People.CONTENT_URI, null, null, null, null);
            boolean hasData = c != null && c.moveToFirst();
            if (c != null) {
                c.deactivate();
            }
            if (!hasData) {
                DemoDataSet dataset = new DemoDataSet();
                dataset.add(this.mContext);
            }
        } catch (Throwable e) {
            Log.e("SystemServer", "Failure installing demo data", e);
        }
    }
}
