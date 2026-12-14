package com.android.server.am;

import android.content.IntentFilter;
import android.util.PrintWriterPrinter;
import android.util.Printer;
import java.io.PrintWriter;

/* loaded from: classes.dex */
class BroadcastFilter extends IntentFilter {
    final ReceiverList receiverList;
    final String requiredPermission;

    BroadcastFilter(IntentFilter _filter, ReceiverList _receiverList, String _requiredPermission) {
        super(_filter);
        this.receiverList = _receiverList;
        this.requiredPermission = _requiredPermission;
    }

    public void dump(PrintWriter pw, String prefix) {
        dumpInReceiverList(pw, new PrintWriterPrinter(pw), prefix);
        this.receiverList.dumpLocal(pw, prefix);
    }

    public void dumpInReceiverList(PrintWriter pw, Printer pr, String prefix) {
        super.dump(pr, prefix);
        if (this.requiredPermission != null) {
            pw.print(prefix);
            pw.print("requiredPermission=");
            pw.println(this.requiredPermission);
        }
    }

    public String toString() {
        return "BroadcastFilter{" + Integer.toHexString(System.identityHashCode(this)) + ' ' + this.receiverList + '}';
    }
}
