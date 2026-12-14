package com.google.gson;

import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;

/* loaded from: classes.dex */
final class ModifierBasedExclusionStrategy implements ExclusionStrategy {
    private final Collection<Integer> modifiers = new HashSet();

    public ModifierBasedExclusionStrategy(int... iArr) {
        if (iArr != null) {
            for (int i : iArr) {
                this.modifiers.add(Integer.valueOf(i));
            }
        }
    }

    @Override // com.google.gson.ExclusionStrategy
    public boolean shouldSkipClass(Class<?> cls) {
        return false;
    }

    @Override // com.google.gson.ExclusionStrategy
    public boolean shouldSkipField(FieldAttributes fieldAttributes) {
        Iterator<Integer> it2 = this.modifiers.iterator();
        while (it2.hasNext()) {
            if (fieldAttributes.hasModifier(it2.next().intValue())) {
                return true;
            }
        }
        return false;
    }
}
