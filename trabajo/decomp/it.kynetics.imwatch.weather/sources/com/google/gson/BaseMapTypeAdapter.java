package com.google.gson;

import java.lang.reflect.Type;
import java.util.Map;

/* loaded from: classes.dex */
abstract class BaseMapTypeAdapter implements JsonSerializer<Map<?, ?>>, JsonDeserializer<Map<?, ?>> {
    BaseMapTypeAdapter() {
    }

    protected static final Map<Object, Object> constructMapType(Type type, JsonDeserializationContext jsonDeserializationContext) {
        return (Map) ((JsonDeserializationContextDefault) jsonDeserializationContext).getObjectConstructor().construct(type);
    }

    protected static final JsonElement serialize(JsonSerializationContext jsonSerializationContext, Object obj, Type type) {
        return ((JsonSerializationContextDefault) jsonSerializationContext).serialize(obj, type, false);
    }
}
