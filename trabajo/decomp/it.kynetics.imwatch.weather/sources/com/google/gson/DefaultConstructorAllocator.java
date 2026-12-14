package com.google.gson;

import java.lang.reflect.Constructor;

/* loaded from: classes.dex */
final class DefaultConstructorAllocator {
    private static final Constructor<Null> NULL_CONSTRUCTOR = createNullConstructor();
    private final Cache<Class<?>, Constructor<?>> constructorCache;

    private static final class Null {
        private Null() {
        }
    }

    public DefaultConstructorAllocator() {
        this(200);
    }

    public DefaultConstructorAllocator(int i) {
        this.constructorCache = new LruCache(i);
    }

    private static final Constructor<Null> createNullConstructor() {
        try {
            return getNoArgsConstructor(Null.class);
        } catch (Exception e) {
            return null;
        }
    }

    private <T> Constructor<T> findConstructor(Class<T> cls) {
        Constructor<T> constructor = (Constructor) this.constructorCache.getElement(cls);
        if (constructor != null) {
            if (constructor == NULL_CONSTRUCTOR) {
                return null;
            }
            return constructor;
        }
        Constructor<T> noArgsConstructor = getNoArgsConstructor(cls);
        if (noArgsConstructor != null) {
            this.constructorCache.addElement(cls, noArgsConstructor);
        } else {
            this.constructorCache.addElement(cls, NULL_CONSTRUCTOR);
        }
        return noArgsConstructor;
    }

    private static <T> Constructor<T> getNoArgsConstructor(Class<T> cls) {
        try {
            Constructor<T> declaredConstructor = cls.getDeclaredConstructor(new Class[0]);
            declaredConstructor.setAccessible(true);
            return declaredConstructor;
        } catch (Exception e) {
            return null;
        }
    }

    final boolean isInCache(Class<?> cls) {
        return this.constructorCache.getElement(cls) != null;
    }

    public <T> T newInstance(Class<T> cls) throws Exception {
        Constructor<T> findConstructor = findConstructor(cls);
        if (findConstructor != null) {
            return findConstructor.newInstance(new Object[0]);
        }
        return null;
    }
}
