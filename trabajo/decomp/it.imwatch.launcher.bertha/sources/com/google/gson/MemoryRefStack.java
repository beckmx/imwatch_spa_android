package com.google.gson;

import com.google.gson.internal.C$Gson$Preconditions;
import java.util.Iterator;
import java.util.Stack;

/* loaded from: classes.dex */
final class MemoryRefStack {
    private final Stack<ObjectTypePair> stack = new Stack<>();

    MemoryRefStack() {
    }

    public boolean contains(ObjectTypePair objectTypePair) {
        if (objectTypePair == null) {
            return false;
        }
        Iterator<ObjectTypePair> it2 = this.stack.iterator();
        while (it2.hasNext()) {
            ObjectTypePair next = it2.next();
            if (next.getObject() == objectTypePair.getObject() && next.type.equals(objectTypePair.type)) {
                return true;
            }
        }
        return false;
    }

    public boolean isEmpty() {
        return this.stack.isEmpty();
    }

    public ObjectTypePair peek() {
        return this.stack.peek();
    }

    public ObjectTypePair pop() {
        return this.stack.pop();
    }

    public ObjectTypePair push(ObjectTypePair objectTypePair) {
        C$Gson$Preconditions.checkNotNull(objectTypePair);
        return this.stack.push(objectTypePair);
    }
}
