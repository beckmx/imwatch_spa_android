package com.google.gson;

import com.google.gson.internal.C$Gson$Types;
import java.lang.reflect.Type;

/* loaded from: classes.dex */
final class ObjectNavigator {
    private final ExclusionStrategy exclusionStrategy;
    private final ReflectingFieldNavigator reflectingFieldNavigator;

    public interface Visitor {
        void end(ObjectTypePair objectTypePair);

        Object getTarget();

        void start(ObjectTypePair objectTypePair);

        void startVisitingObject(Object obj);

        void visitArray(Object obj, Type type);

        void visitArrayField(FieldAttributes fieldAttributes, Type type, Object obj);

        boolean visitFieldUsingCustomHandler(FieldAttributes fieldAttributes, Type type, Object obj);

        void visitObjectField(FieldAttributes fieldAttributes, Type type, Object obj);

        void visitPrimitive(Object obj);

        boolean visitUsingCustomHandler(ObjectTypePair objectTypePair);
    }

    ObjectNavigator(ExclusionStrategy exclusionStrategy) {
        this.exclusionStrategy = exclusionStrategy == null ? new NullExclusionStrategy() : exclusionStrategy;
        this.reflectingFieldNavigator = new ReflectingFieldNavigator(this.exclusionStrategy);
    }

    private static boolean isPrimitiveOrString(Object obj) {
        Class<?> cls = obj.getClass();
        return cls == Object.class || cls == String.class || Primitives.unwrap(cls).isPrimitive();
    }

    public void accept(ObjectTypePair objectTypePair, Visitor visitor) {
        if (this.exclusionStrategy.shouldSkipClass(C$Gson$Types.getRawType(objectTypePair.type)) || visitor.visitUsingCustomHandler(objectTypePair)) {
            return;
        }
        Object object = objectTypePair.getObject();
        Object target = object == null ? visitor.getTarget() : object;
        if (target != null) {
            objectTypePair.setObject(target);
            visitor.start(objectTypePair);
            try {
                if (C$Gson$Types.isArray(objectTypePair.type)) {
                    visitor.visitArray(target, objectTypePair.type);
                } else if (objectTypePair.type == Object.class && isPrimitiveOrString(target)) {
                    visitor.visitPrimitive(target);
                    visitor.getTarget();
                } else {
                    visitor.startVisitingObject(target);
                    this.reflectingFieldNavigator.visitFieldsReflectively(objectTypePair, visitor);
                }
            } finally {
                visitor.end(objectTypePair);
            }
        }
    }
}
