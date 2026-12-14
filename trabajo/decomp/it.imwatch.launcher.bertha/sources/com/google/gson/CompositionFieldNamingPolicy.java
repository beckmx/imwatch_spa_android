package com.google.gson;

import java.lang.annotation.Annotation;
import java.lang.reflect.Type;
import java.util.Collection;

/* loaded from: classes.dex */
abstract class CompositionFieldNamingPolicy extends RecursiveFieldNamingPolicy {
    private final RecursiveFieldNamingPolicy[] fieldPolicies;

    public CompositionFieldNamingPolicy(RecursiveFieldNamingPolicy... recursiveFieldNamingPolicyArr) {
        if (recursiveFieldNamingPolicyArr == null) {
            throw new NullPointerException("naming policies can not be null.");
        }
        this.fieldPolicies = recursiveFieldNamingPolicyArr;
    }

    @Override // com.google.gson.RecursiveFieldNamingPolicy
    protected String translateName(String str, Type type, Collection<Annotation> collection) {
        for (RecursiveFieldNamingPolicy recursiveFieldNamingPolicy : this.fieldPolicies) {
            str = recursiveFieldNamingPolicy.translateName(str, type, collection);
        }
        return str;
    }
}
