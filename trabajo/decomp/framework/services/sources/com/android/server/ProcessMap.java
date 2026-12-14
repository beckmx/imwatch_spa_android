package com.android.server;

import android.util.SparseArray;
import java.util.HashMap;

/* loaded from: classes.dex */
public class ProcessMap<E> {
    final HashMap<String, SparseArray<E>> mMap = new HashMap<>();

    public E get(String name, int uid) {
        SparseArray<E> uids = this.mMap.get(name);
        if (uids == null) {
            return null;
        }
        return uids.get(uid);
    }

    public E put(String name, int uid, E value) {
        SparseArray<E> uids = this.mMap.get(name);
        if (uids == null) {
            uids = new SparseArray<>(2);
            this.mMap.put(name, uids);
        }
        uids.put(uid, value);
        return value;
    }

    public void remove(String name, int uid) {
        SparseArray<E> uids = this.mMap.get(name);
        if (uids != null) {
            uids.remove(uid);
            if (uids.size() == 0) {
                this.mMap.remove(name);
            }
        }
    }

    public HashMap<String, SparseArray<E>> getMap() {
        return this.mMap;
    }
}
