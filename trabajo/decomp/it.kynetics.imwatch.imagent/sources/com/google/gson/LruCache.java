package com.google.gson;

import java.util.LinkedHashMap;
import java.util.Map;

/* loaded from: classes.dex */
final class LruCache<K, V> extends LinkedHashMap<K, V> implements Cache<K, V> {
    private static final long serialVersionUID = 1;
    private final int maxCapacity;

    public LruCache(int i) {
        super(i, 0.7f, true);
        this.maxCapacity = i;
    }

    @Override // com.google.gson.Cache
    public synchronized void addElement(K k, V v) {
        put(k, v);
    }

    @Override // com.google.gson.Cache
    public synchronized V getElement(K k) {
        return get(k);
    }

    @Override // java.util.LinkedHashMap
    protected boolean removeEldestEntry(Map.Entry<K, V> entry) {
        return size() > this.maxCapacity;
    }

    @Override // com.google.gson.Cache
    public synchronized V removeElement(K k) {
        return (V) remove(k);
    }
}
