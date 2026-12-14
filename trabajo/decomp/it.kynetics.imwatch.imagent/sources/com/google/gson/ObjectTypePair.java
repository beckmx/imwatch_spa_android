package com.google.gson;

import java.lang.reflect.Type;

/* loaded from: classes.dex */
final class ObjectTypePair {
    private Object obj;
    private final boolean preserveType;
    final Type type;

    ObjectTypePair(Object obj, Type type, boolean z) {
        this.obj = obj;
        this.type = type;
        this.preserveType = z;
    }

    static Type getActualTypeIfMoreSpecific(Type type, Class<?> cls) {
        if (!(type instanceof Class)) {
            return type;
        }
        if (((Class) type).isAssignableFrom(cls)) {
            type = cls;
        }
        return type == Object.class ? cls : type;
    }

    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        ObjectTypePair objectTypePair = (ObjectTypePair) obj;
        if (this.obj == null) {
            if (objectTypePair.obj != null) {
                return false;
            }
        } else if (this.obj != objectTypePair.obj) {
            return false;
        }
        if (this.type == null) {
            if (objectTypePair.type != null) {
                return false;
            }
        } else if (!this.type.equals(objectTypePair.type)) {
            return false;
        }
        return this.preserveType == objectTypePair.preserveType;
    }

    <HANDLER> Pair<HANDLER, ObjectTypePair> getMatchingHandler(ParameterizedTypeHandlerMap<HANDLER> parameterizedTypeHandlerMap) {
        if (!this.preserveType && this.obj != null) {
            ObjectTypePair moreSpecificType = toMoreSpecificType();
            HANDLER handlerFor = parameterizedTypeHandlerMap.getHandlerFor(moreSpecificType.type);
            if (handlerFor != null) {
                return new Pair<>(handlerFor, moreSpecificType);
            }
        }
        HANDLER handlerFor2 = parameterizedTypeHandlerMap.getHandlerFor(this.type);
        if (handlerFor2 == null) {
            return null;
        }
        return new Pair<>(handlerFor2, this);
    }

    Type getMoreSpecificType() {
        return (this.preserveType || this.obj == null) ? this.type : getActualTypeIfMoreSpecific(this.type, this.obj.getClass());
    }

    Object getObject() {
        return this.obj;
    }

    Type getType() {
        return this.type;
    }

    public int hashCode() {
        if (this.obj == null) {
            return 31;
        }
        return this.obj.hashCode();
    }

    public boolean isPreserveType() {
        return this.preserveType;
    }

    void setObject(Object obj) {
        this.obj = obj;
    }

    ObjectTypePair toMoreSpecificType() {
        Type actualTypeIfMoreSpecific;
        return (this.preserveType || this.obj == null || (actualTypeIfMoreSpecific = getActualTypeIfMoreSpecific(this.type, this.obj.getClass())) == this.type) ? this : new ObjectTypePair(this.obj, actualTypeIfMoreSpecific, this.preserveType);
    }

    public String toString() {
        return String.format("preserveType: %b, type: %s, obj: %s", Boolean.valueOf(this.preserveType), this.type, this.obj);
    }
}
