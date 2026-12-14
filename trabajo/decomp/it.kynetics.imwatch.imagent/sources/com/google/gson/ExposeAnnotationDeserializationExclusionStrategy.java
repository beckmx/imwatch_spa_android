package com.google.gson;

import com.google.gson.annotations.Expose;

/* loaded from: classes.dex */
final class ExposeAnnotationDeserializationExclusionStrategy implements ExclusionStrategy {
    ExposeAnnotationDeserializationExclusionStrategy() {
    }

    @Override // com.google.gson.ExclusionStrategy
    public boolean shouldSkipClass(Class<?> cls) {
        return false;
    }

    @Override // com.google.gson.ExclusionStrategy
    public boolean shouldSkipField(FieldAttributes fieldAttributes) {
        Expose expose = (Expose) fieldAttributes.getAnnotation(Expose.class);
        return expose == null || !expose.deserialize();
    }
}
