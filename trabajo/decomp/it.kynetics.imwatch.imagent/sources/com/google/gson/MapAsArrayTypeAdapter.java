package com.google.gson;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Map;

/* loaded from: classes.dex */
final class MapAsArrayTypeAdapter extends BaseMapTypeAdapter implements JsonSerializer<Map<?, ?>>, JsonDeserializer<Map<?, ?>> {
    MapAsArrayTypeAdapter() {
    }

    private void checkSize(Object obj, int i, Object obj2, int i2) {
        if (i != i2) {
            throw new JsonSyntaxException("Input size " + i + " != output size " + i2 + " for input " + obj + " and output " + obj2);
        }
    }

    private Type[] typeToTypeArguments(Type type) {
        if (!(type instanceof ParameterizedType)) {
            return new Type[]{Object.class, Object.class};
        }
        Type[] actualTypeArguments = ((ParameterizedType) type).getActualTypeArguments();
        if (actualTypeArguments.length != 2) {
            throw new IllegalArgumentException("MapAsArrayTypeAdapter cannot handle " + type);
        }
        return actualTypeArguments;
    }

    @Override // com.google.gson.JsonDeserializer
    public Map<?, ?> deserialize(JsonElement jsonElement, Type type, JsonDeserializationContext jsonDeserializationContext) throws JsonParseException {
        Map<?, ?> constructMapType = constructMapType(type, jsonDeserializationContext);
        Type[] typeToTypeArguments = typeToTypeArguments(type);
        if (jsonElement.isJsonArray()) {
            JsonArray asJsonArray = jsonElement.getAsJsonArray();
            for (int i = 0; i < asJsonArray.size(); i++) {
                JsonArray asJsonArray2 = asJsonArray.get(i).getAsJsonArray();
                constructMapType.put(jsonDeserializationContext.deserialize(asJsonArray2.get(0), typeToTypeArguments[0]), jsonDeserializationContext.deserialize(asJsonArray2.get(1), typeToTypeArguments[1]));
            }
            checkSize(asJsonArray, asJsonArray.size(), constructMapType, constructMapType.size());
        } else {
            JsonObject asJsonObject = jsonElement.getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : asJsonObject.entrySet()) {
                constructMapType.put(jsonDeserializationContext.deserialize(new JsonPrimitive(entry.getKey()), typeToTypeArguments[0]), jsonDeserializationContext.deserialize(entry.getValue(), typeToTypeArguments[1]));
            }
            checkSize(asJsonObject, asJsonObject.entrySet().size(), constructMapType, constructMapType.size());
        }
        return constructMapType;
    }

    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Type inference failed for: r11v0, types: [com.google.gson.MapAsArrayTypeAdapter] */
    /* JADX WARN: Type inference failed for: r7v0, types: [com.google.gson.JsonObject, java.lang.Object] */
    /* JADX WARN: Type inference failed for: r7v1, types: [com.google.gson.JsonElement] */
    /* JADX WARN: Type inference failed for: r7v2, types: [com.google.gson.JsonArray] */
    @Override // com.google.gson.JsonSerializer
    public JsonElement serialize(Map<?, ?> map, Type type, JsonSerializationContext jsonSerializationContext) {
        ?? jsonObject;
        Type[] typeToTypeArguments = typeToTypeArguments(type);
        boolean z = false;
        ArrayList arrayList = new ArrayList();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            JsonElement serialize = serialize(jsonSerializationContext, entry.getKey(), typeToTypeArguments[0]);
            z |= serialize.isJsonObject() || serialize.isJsonArray();
            arrayList.add(serialize);
            arrayList.add(serialize(jsonSerializationContext, entry.getValue(), typeToTypeArguments[1]));
        }
        if (z) {
            jsonObject = new JsonArray();
            for (int i = 0; i < arrayList.size(); i += 2) {
                JsonArray jsonArray = new JsonArray();
                jsonArray.add((JsonElement) arrayList.get(i));
                jsonArray.add((JsonElement) arrayList.get(i + 1));
                jsonObject.add(jsonArray);
            }
        } else {
            jsonObject = new JsonObject();
            for (int i2 = 0; i2 < arrayList.size(); i2 += 2) {
                jsonObject.add(((JsonElement) arrayList.get(i2)).getAsString(), (JsonElement) arrayList.get(i2 + 1));
            }
            checkSize(map, map.size(), jsonObject, jsonObject.entrySet().size());
        }
        return jsonObject;
    }
}
