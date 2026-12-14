package it.kynetics.imwatch.iws.shutdown.sensor;

import java.util.LinkedList;

/* loaded from: classes.dex */
public class LimitedLinkedList<E> extends LinkedList<E> {
    private static final long serialVersionUID = 5556409026092335262L;
    private int limit;

    public LimitedLinkedList(int i) {
        this.limit = i;
    }

    @Override // java.util.LinkedList, java.util.AbstractList, java.util.AbstractCollection, java.util.Collection, java.util.List, java.util.Deque, java.util.Queue
    public boolean add(E e) {
        super.add(e);
        while (size() > this.limit) {
            super.remove();
        }
        return true;
    }

    public boolean isFull() {
        return size() == this.limit;
    }
}
