package com.android.server.am;

import android.content.IIntentSender;
import android.content.Intent;
import com.android.server.WindowManagerService;
import java.io.PrintWriter;
import java.lang.ref.WeakReference;

/* loaded from: classes.dex */
class PendingIntentRecord extends IIntentSender.Stub {
    final Key key;
    final ActivityManagerService owner;
    String stringName;
    final int uid;
    boolean sent = false;
    boolean canceled = false;
    final WeakReference<PendingIntentRecord> ref = new WeakReference<>(this);

    static final class Key {
        private static final int ODD_PRIME_NUMBER = 37;
        final HistoryRecord activity;
        final int flags;
        final int hashCode;
        final String packageName;
        final int requestCode;
        final Intent requestIntent;
        final String requestResolvedType;
        final int type;
        final String who;

        Key(int _t, String _p, HistoryRecord _a, String _w, int _r, Intent _i, String _it, int _f) {
            this.type = _t;
            this.packageName = _p;
            this.activity = _a;
            this.who = _w;
            this.requestCode = _r;
            this.requestIntent = _i;
            this.requestResolvedType = _it;
            this.flags = _f;
            int i = 23 * ODD_PRIME_NUMBER;
            int hash = ((_f + 851) * ODD_PRIME_NUMBER) + _r;
            hash = _w != null ? (hash * ODD_PRIME_NUMBER) + _w.hashCode() : hash;
            hash = _a != null ? (hash * ODD_PRIME_NUMBER) + _a.hashCode() : hash;
            hash = _i != null ? (hash * ODD_PRIME_NUMBER) + _i.filterHashCode() : hash;
            this.hashCode = ((((_it != null ? (hash * ODD_PRIME_NUMBER) + _it.hashCode() : hash) * ODD_PRIME_NUMBER) + _p.hashCode()) * ODD_PRIME_NUMBER) + _t;
        }

        public boolean equals(Object otherObj) {
            if (otherObj == null) {
                return false;
            }
            try {
                Key other = (Key) otherObj;
                if (this.type == other.type && this.packageName.equals(other.packageName) && this.activity == other.activity) {
                    if (this.who != other.who) {
                        if (this.who != null) {
                            if (!this.who.equals(other.who)) {
                                return false;
                            }
                        } else if (other.who != null) {
                            return false;
                        }
                    }
                    if (this.requestCode != other.requestCode) {
                        return false;
                    }
                    if (this.requestIntent != other.requestIntent) {
                        if (this.requestIntent != null) {
                            if (!this.requestIntent.filterEquals(other.requestIntent)) {
                                return false;
                            }
                        } else if (other.requestIntent != null) {
                            return false;
                        }
                    }
                    if (this.requestResolvedType != other.requestResolvedType) {
                        if (this.requestResolvedType != null) {
                            if (!this.requestResolvedType.equals(other.requestResolvedType)) {
                                return false;
                            }
                        } else if (other.requestResolvedType != null) {
                            return false;
                        }
                    }
                    return this.flags == other.flags;
                }
                return false;
            } catch (ClassCastException e) {
                return false;
            }
        }

        public int hashCode() {
            return this.hashCode;
        }

        public String toString() {
            return "Key{" + typeName() + " pkg=" + this.packageName + " intent=" + this.requestIntent.toShortString(true, false) + " flags=0x" + Integer.toHexString(this.flags) + "}";
        }

        String typeName() {
            switch (this.type) {
                case 1:
                    return "broadcastIntent";
                case 2:
                    return "startActivity";
                case 3:
                    return "activityResult";
                case WindowManagerService.H.ANIMATE /* 4 */:
                    return "startService";
                default:
                    return Integer.toString(this.type);
            }
        }
    }

    PendingIntentRecord(ActivityManagerService _owner, Key _k, int _u) {
        this.owner = _owner;
        this.key = _k;
        this.uid = _u;
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    /* JADX WARN: Removed duplicated region for block: B:26:0x007d A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public int send(int r26, android.content.Intent r27, java.lang.String r28, android.content.IIntentReceiver r29) {
        /*
            Method dump skipped, instructions count: 356
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: com.android.server.am.PendingIntentRecord.send(int, android.content.Intent, java.lang.String, android.content.IIntentReceiver):int");
    }

    protected void finalize() throws Throwable {
        if (!this.canceled) {
            synchronized (this.owner) {
                WeakReference<PendingIntentRecord> current = this.owner.mIntentSenderRecords.get(this.key);
                if (current == this.ref) {
                    this.owner.mIntentSenderRecords.remove(this.key);
                }
            }
        }
    }

    void dump(PrintWriter pw, String prefix) {
        pw.print(prefix);
        pw.print("uid=");
        pw.print(this.uid);
        pw.print(" packageName=");
        pw.print(this.key.packageName);
        pw.print(" type=");
        pw.print(this.key.typeName());
        pw.print(" flags=0x");
        pw.println(Integer.toHexString(this.key.flags));
        if (this.key.activity != null || this.key.who != null) {
            pw.print(prefix);
            pw.print("activity=");
            pw.print(this.key.activity);
            pw.print(" who=");
            pw.println(this.key.who);
        }
        if (this.key.requestCode != 0 || this.key.requestResolvedType != null) {
            pw.print(prefix);
            pw.print("requestCode=");
            pw.print(this.key.requestCode);
            pw.print(" requestResolvedType=");
            pw.println(this.key.requestResolvedType);
        }
        pw.print(prefix);
        pw.print("requestIntent=");
        pw.println(this.key.requestIntent.toShortString(true, true));
        if (this.sent || this.canceled) {
            pw.print(prefix);
            pw.print("sent=");
            pw.print(this.sent);
            pw.print(" canceled=");
            pw.println(this.canceled);
        }
    }

    public String toString() {
        if (this.stringName != null) {
            return this.stringName;
        }
        StringBuilder sb = new StringBuilder(128);
        sb.append("PendingIntentRecord{");
        sb.append(Integer.toHexString(System.identityHashCode(this)));
        sb.append(' ');
        sb.append(this.key.packageName);
        sb.append(' ');
        sb.append(this.key.typeName());
        sb.append('}');
        String sb2 = sb.toString();
        this.stringName = sb2;
        return sb2;
    }
}
