package com.google.gson;

import com.google.gson.internal.C$Gson$Preconditions;
import com.google.gson.internal.C$Gson$Types;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;

/* loaded from: classes.dex */
public final class FieldAttributes {
    private static final Cache<Pair<Class<?>, String>, Collection<Annotation>> ANNOTATION_CACHE = new LruCache(getMaxCacheSize());
    private static final String MAX_CACHE_PROPERTY_NAME = "com.google.gson.annotation_cache_size_hint";
    private Collection<Annotation> annotations;
    private final Class<?> declaredType;
    private final Class<?> declaringClazz;
    private final Field field;
    private Type genericType;
    private final boolean isSynthetic;
    private final int modifiers;
    private final String name;
    private final Type resolvedType;

    FieldAttributes(Class<?> cls, Field field, Type type) {
        this.declaringClazz = (Class) C$Gson$Preconditions.checkNotNull(cls);
        this.name = field.getName();
        this.declaredType = field.getType();
        this.isSynthetic = field.isSynthetic();
        this.modifiers = field.getModifiers();
        this.field = field;
        this.resolvedType = getTypeInfoForField(field, type);
    }

    private static <T extends Annotation> T getAnnotationFromArray(Collection<Annotation> collection, Class<T> cls) {
        Iterator<Annotation> it2 = collection.iterator();
        while (it2.hasNext()) {
            T t = (T) it2.next();
            if (t.annotationType() == cls) {
                return t;
            }
        }
        return null;
    }

    private static int getMaxCacheSize() {
        try {
            return Integer.parseInt(System.getProperty(MAX_CACHE_PROPERTY_NAME, String.valueOf(2000)));
        } catch (NumberFormatException e) {
            return 2000;
        }
    }

    static Type getTypeInfoForField(Field field, Type type) {
        Class<?> rawType = C$Gson$Types.getRawType(type);
        return !field.getDeclaringClass().isAssignableFrom(rawType) ? field.getGenericType() : C$Gson$Types.resolve(type, rawType, field.getGenericType());
    }

    Object get(Object obj) throws IllegalAccessException {
        return this.field.get(obj);
    }

    public <T extends Annotation> T getAnnotation(Class<T> cls) {
        return (T) getAnnotationFromArray(getAnnotations(), cls);
    }

    public Collection<Annotation> getAnnotations() {
        if (this.annotations == null) {
            Pair<Class<?>, String> pair = new Pair<>(this.declaringClazz, this.name);
            this.annotations = ANNOTATION_CACHE.getElement(pair);
            if (this.annotations == null) {
                this.annotations = Collections.unmodifiableCollection(Arrays.asList(this.field.getAnnotations()));
                ANNOTATION_CACHE.addElement(pair, this.annotations);
            }
        }
        return this.annotations;
    }

    public Class<?> getDeclaredClass() {
        return this.declaredType;
    }

    public Type getDeclaredType() {
        if (this.genericType == null) {
            this.genericType = this.field.getGenericType();
        }
        return this.genericType;
    }

    public Class<?> getDeclaringClass() {
        return this.declaringClazz;
    }

    @Deprecated
    Field getFieldObject() {
        return this.field;
    }

    public String getName() {
        return this.name;
    }

    Type getResolvedType() {
        return this.resolvedType;
    }

    public boolean hasModifier(int i) {
        return (this.modifiers & i) != 0;
    }

    boolean isSynthetic() {
        return this.isSynthetic;
    }

    void set(Object obj, Object obj2) throws IllegalAccessException {
        this.field.set(obj, obj2);
    }
}
