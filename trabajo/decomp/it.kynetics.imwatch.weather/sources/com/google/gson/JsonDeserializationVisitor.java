package com.google.gson;

import com.google.gson.ObjectNavigator;
import com.google.gson.internal.C$Gson$Preconditions;
import java.lang.reflect.Type;

/* loaded from: classes.dex */
abstract class JsonDeserializationVisitor<T> implements ObjectNavigator.Visitor {
    protected boolean constructed = false;
    protected final JsonDeserializationContext context;
    protected final ParameterizedTypeHandlerMap<JsonDeserializer<?>> deserializers;
    protected final FieldNamingStrategy2 fieldNamingPolicy;
    protected final JsonElement json;
    protected final ObjectConstructor objectConstructor;
    protected final ObjectNavigator objectNavigator;
    protected T target;
    protected final Type targetType;

    JsonDeserializationVisitor(JsonElement jsonElement, Type type, ObjectNavigator objectNavigator, FieldNamingStrategy2 fieldNamingStrategy2, ObjectConstructor objectConstructor, ParameterizedTypeHandlerMap<JsonDeserializer<?>> parameterizedTypeHandlerMap, JsonDeserializationContext jsonDeserializationContext) {
        this.targetType = type;
        this.objectNavigator = objectNavigator;
        this.fieldNamingPolicy = fieldNamingStrategy2;
        this.objectConstructor = objectConstructor;
        this.deserializers = parameterizedTypeHandlerMap;
        this.json = (JsonElement) C$Gson$Preconditions.checkNotNull(jsonElement);
        this.context = jsonDeserializationContext;
    }

    private Object visitChild(Type type, JsonDeserializationVisitor<?> jsonDeserializationVisitor) {
        this.objectNavigator.accept(new ObjectTypePair(null, type, false), jsonDeserializationVisitor);
        return jsonDeserializationVisitor.getTarget();
    }

    protected abstract T constructTarget();

    @Override // com.google.gson.ObjectNavigator.Visitor
    public void end(ObjectTypePair objectTypePair) {
    }

    @Override // com.google.gson.ObjectNavigator.Visitor
    public T getTarget() {
        if (!this.constructed) {
            this.target = constructTarget();
            this.constructed = true;
        }
        return this.target;
    }

    protected Object invokeCustomDeserializer(JsonElement jsonElement, Pair<JsonDeserializer<?>, ObjectTypePair> pair) {
        if (jsonElement == null || jsonElement.isJsonNull()) {
            return null;
        }
        return pair.first.deserialize(jsonElement, pair.second.type, this.context);
    }

    @Override // com.google.gson.ObjectNavigator.Visitor
    public void start(ObjectTypePair objectTypePair) {
    }

    final Object visitChildAsArray(Type type, JsonArray jsonArray) {
        return visitChild(type, new JsonArrayDeserializationVisitor(jsonArray.getAsJsonArray(), type, this.objectNavigator, this.fieldNamingPolicy, this.objectConstructor, this.deserializers, this.context));
    }

    final Object visitChildAsObject(Type type, JsonElement jsonElement) {
        return visitChild(type, new JsonObjectDeserializationVisitor(jsonElement, type, this.objectNavigator, this.fieldNamingPolicy, this.objectConstructor, this.deserializers, this.context));
    }

    @Override // com.google.gson.ObjectNavigator.Visitor
    public final boolean visitUsingCustomHandler(ObjectTypePair objectTypePair) {
        Pair<JsonDeserializer<?>, ObjectTypePair> matchingHandler = objectTypePair.getMatchingHandler(this.deserializers);
        if (matchingHandler == null) {
            return false;
        }
        this.target = (T) invokeCustomDeserializer(this.json, matchingHandler);
        this.constructed = true;
        return true;
    }
}
