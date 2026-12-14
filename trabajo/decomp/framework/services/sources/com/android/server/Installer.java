package com.android.server;

import android.content.pm.PackageStats;
import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.util.Log;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/* loaded from: classes.dex */
class Installer {
    private static final String TAG = "Installer";
    byte[] buf = new byte[1024];
    int buflen = 0;
    InputStream mIn;
    OutputStream mOut;
    LocalSocket mSocket;

    Installer() {
    }

    private boolean connect() {
        if (this.mSocket != null) {
            return true;
        }
        Log.i(TAG, "connecting...");
        try {
            this.mSocket = new LocalSocket();
            LocalSocketAddress address = new LocalSocketAddress("installd", LocalSocketAddress.Namespace.RESERVED);
            this.mSocket.connect(address);
            this.mIn = this.mSocket.getInputStream();
            this.mOut = this.mSocket.getOutputStream();
            return true;
        } catch (IOException e) {
            disconnect();
            return false;
        }
    }

    private void disconnect() {
        Log.i(TAG, "disconnecting...");
        try {
            if (this.mSocket != null) {
                this.mSocket.close();
            }
        } catch (IOException e) {
        }
        try {
            if (this.mIn != null) {
                this.mIn.close();
            }
        } catch (IOException e2) {
        }
        try {
            if (this.mOut != null) {
                this.mOut.close();
            }
        } catch (IOException e3) {
        }
        this.mSocket = null;
        this.mIn = null;
        this.mOut = null;
    }

    /* JADX WARN: Code restructure failed: missing block: B:12:0x0015, code lost:
    
        android.util.Log.e(com.android.server.Installer.TAG, "read error " + r0);
     */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    private boolean readBytes(byte[] r9, int r10) {
        /*
            r8 = this;
            r6 = 0
            java.lang.String r7 = "Installer"
            r2 = 0
            if (r10 >= 0) goto L9
            r3 = r6
        L7:
            return r3
        L8:
            int r2 = r2 + r0
        L9:
            if (r2 == r10) goto L2d
            java.io.InputStream r3 = r8.mIn     // Catch: java.io.IOException -> L31
            int r4 = r10 - r2
            int r0 = r3.read(r9, r2, r4)     // Catch: java.io.IOException -> L31
            if (r0 > 0) goto L8
            java.lang.String r3 = "Installer"
            java.lang.StringBuilder r4 = new java.lang.StringBuilder     // Catch: java.io.IOException -> L31
            r4.<init>()     // Catch: java.io.IOException -> L31
            java.lang.String r5 = "read error "
            java.lang.StringBuilder r4 = r4.append(r5)     // Catch: java.io.IOException -> L31
            java.lang.StringBuilder r4 = r4.append(r0)     // Catch: java.io.IOException -> L31
            java.lang.String r4 = r4.toString()     // Catch: java.io.IOException -> L31
            android.util.Log.e(r3, r4)     // Catch: java.io.IOException -> L31
        L2d:
            if (r2 != r10) goto L3b
            r3 = 1
            goto L7
        L31:
            r3 = move-exception
            r1 = r3
            java.lang.String r3 = "Installer"
            java.lang.String r3 = "read exception"
            android.util.Log.e(r7, r3)
            goto L2d
        L3b:
            r8.disconnect()
            r3 = r6
            goto L7
        */
        throw new UnsupportedOperationException("Method not decompiled: com.android.server.Installer.readBytes(byte[], int):boolean");
    }

    private boolean readReply() {
        this.buflen = 0;
        if (!readBytes(this.buf, 2)) {
            return false;
        }
        int len = (this.buf[0] & 255) | ((this.buf[1] & 255) << 8);
        if (len < 1 || len > 1024) {
            Log.e(TAG, "invalid reply length (" + len + ")");
            disconnect();
            return false;
        }
        if (!readBytes(this.buf, len)) {
            return false;
        }
        this.buflen = len;
        return true;
    }

    private boolean writeCommand(String _cmd) {
        byte[] cmd = _cmd.getBytes();
        int len = cmd.length;
        if (len < 1 || len > 1024) {
            return false;
        }
        this.buf[0] = (byte) (len & 255);
        this.buf[1] = (byte) ((len >> 8) & 255);
        try {
            this.mOut.write(this.buf, 0, 2);
            this.mOut.write(cmd, 0, len);
            return true;
        } catch (IOException e) {
            Log.e(TAG, "write error");
            disconnect();
            return false;
        }
    }

    private synchronized String transaction(String cmd) {
        String str;
        if (!connect()) {
            Log.e(TAG, "connection failed");
            str = "-1";
        } else {
            if (!writeCommand(cmd)) {
                Log.e(TAG, "write command failed? reconnect!");
                if (!connect() || !writeCommand(cmd)) {
                    str = "-1";
                }
            }
            if (readReply()) {
                String s = new String(this.buf, 0, this.buflen);
                str = s;
            } else {
                str = "-1";
            }
        }
        return str;
    }

    private int execute(String cmd) {
        String res = transaction(cmd);
        try {
            return Integer.parseInt(res);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public int install(String name, int uid, int gid) {
        return execute("install " + name + ' ' + uid + ' ' + gid);
    }

    public int dexopt(String apkPath, int uid, boolean isPublic) {
        StringBuilder builder = new StringBuilder("dexopt");
        builder.append(' ');
        builder.append(apkPath);
        builder.append(' ');
        builder.append(uid);
        builder.append(isPublic ? " 1" : " 0");
        return execute(builder.toString());
    }

    public int movedex(String srcPath, String dstPath) {
        return execute("movedex " + srcPath + ' ' + dstPath);
    }

    public int rmdex(String codePath) {
        return execute("rmdex " + codePath);
    }

    public int remove(String name) {
        return execute("remove " + name);
    }

    public int deleteCacheFiles(String name) {
        return execute("rmcache " + name);
    }

    public int clearUserData(String name) {
        return execute("rmuserdata " + name);
    }

    public boolean ping() {
        return execute("ping") >= 0;
    }

    public int freeCache(long freeStorageSize) {
        return execute("freecache " + String.valueOf(freeStorageSize));
    }

    public int setForwardLockPerm(String packageName, int gid) {
        return execute("protect " + packageName + ' ' + gid);
    }

    public int getSizeInfo(String pkgName, String apkPath, String fwdLockApkPath, PackageStats pStats) {
        StringBuilder builder = new StringBuilder("getsize");
        builder.append(' ');
        builder.append(pkgName);
        builder.append(' ');
        builder.append(apkPath);
        builder.append(' ');
        builder.append(fwdLockApkPath != null ? fwdLockApkPath : "!");
        String s = transaction(builder.toString());
        String[] res = s.split(" ");
        if (res == null || res.length != 4) {
            return -1;
        }
        try {
            pStats.codeSize = Long.parseLong(res[1]);
            pStats.dataSize = Long.parseLong(res[2]);
            pStats.cacheSize = Long.parseLong(res[3]);
            return Integer.parseInt(res[0]);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
