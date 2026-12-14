package com.google.gson;

import com.google.gson.internal.C$Gson$Preconditions;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/* loaded from: classes.dex */
public final class JsonObject extends JsonElement {
    private final Map<String, JsonElement> members = new LinkedHashMap();

    private JsonElement createJsonElement(Object obj) {
        return obj == null ? JsonNull.createJsonNull() : new JsonPrimitive(obj);
    }

    /* JADX WARN: Multi-variable type inference failed */
    public void add(String str, JsonElement jsonElement) {
        if (jsonElement == null) {
            jsonElement = JsonNull.createJsonNull();
        }
        this.members.put(C$Gson$Preconditions.checkNotNull(str), jsonElement);
    }

    public void addProperty(String str, Boolean bool) {
        add(str, createJsonElement(bool));
    }

    public void addProperty(String str, Character ch) {
        add(str, createJsonElement(ch));
    }

    public void addProperty(String str, Number number) {
        add(str, createJsonElement(number));
    }

    public void addProperty(String str, String str2) {
        add(str, createJsonElement(str2));
    }

    public Set<Map.Entry<String, JsonElement>> entrySet() {
        return this.members.entrySet();
    }

    public boolean equals(Object obj) {
        return obj == this || ((obj instanceof JsonObject) && ((JsonObject) obj).members.equals(this.members));
    }

    public JsonElement get(String str) {
        if (!this.members.containsKey(str)) {
            return null;
        }
        JsonElement jsonElement = this.members.get(str);
        return jsonElement == null ? JsonNull.createJsonNull() : jsonElement;
    }

    public JsonArray getAsJsonArray(String str) {
        return (JsonArray) this.members.get(str);
    }

    public JsonObject getAsJsonObject(String str) {
        return (JsonObject) this.members.get(str);
    }

    public JsonPrimitive getAsJsonPrimitive(String str) {
        return (JsonPrimitive) this.members.get(str);
    }

    public boolean has(String str) {
        return this.members.containsKey(str);
    }

    public int hashCode() {
        return this.members.hashCode();
    }

    public JsonElement remove(String str) {
        return this.members.remove(str);
    }

    @Override // com.google.gson.JsonElement
    protected void toString(Appendable appendable, Escaper escaper) throws IOException {
        appendable.append('{');
        boolean z = true;
        for (Map.Entry<String, JsonElement> entry : this.members.entrySet()) {
            if (z) {
                z = false;
            } else {
                appendable.append(',');
            }
            appendable.append('\"');
            appendable.append(escaper.escapeJsonString(entry.getKey()));
            appendable.append("\":");
            entry.getValue().toString(appendable, escaper);
        }
        appendable.append('}');
    }
}
