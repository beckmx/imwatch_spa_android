package com.android.server;

import android.content.Context;
import android.os.INetStatService;
import android.os.NetStat;

/* loaded from: classes.dex */
public class NetStatService extends INetStatService.Stub {
    public NetStatService(Context context) {
    }

    public long getMobileTxPackets() {
        return NetStat.getMobileTxPkts();
    }

    public long getMobileRxPackets() {
        return NetStat.getMobileRxPkts();
    }

    public long getMobileTxBytes() {
        return NetStat.getMobileTxBytes();
    }

    public long getMobileRxBytes() {
        return NetStat.getMobileRxBytes();
    }

    public long getTotalTxPackets() {
        return NetStat.getTotalTxPkts();
    }

    public long getTotalRxPackets() {
        return NetStat.getTotalRxPkts();
    }

    public long getTotalTxBytes() {
        return NetStat.getTotalTxBytes();
    }

    public long getTotalRxBytes() {
        return NetStat.getTotalRxBytes();
    }
}
