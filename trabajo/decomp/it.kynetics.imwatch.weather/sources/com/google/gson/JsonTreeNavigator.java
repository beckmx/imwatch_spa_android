package com.google.gson;

import java.io.IOException;
import java.util.Iterator;
import java.util.Map;

/* loaded from: classes.dex */
final class JsonTreeNavigator {
    private final boolean visitNulls;
    private final JsonElementVisitor visitor;

    JsonTreeNavigator(JsonElementVisitor jsonElementVisitor, boolean z) {
        this.visitor = jsonElementVisitor;
        this.visitNulls = z;
    }

    private void visitChild(JsonArray jsonArray, JsonElement jsonElement, boolean z) throws IOException {
        if (jsonElement.isJsonNull()) {
            this.visitor.visitNullArrayMember(jsonArray, z);
            navigate(jsonElement);
            return;
        }
        if (jsonElement.isJsonArray()) {
            JsonArray asJsonArray = jsonElement.getAsJsonArray();
            this.visitor.visitArrayMember(jsonArray, asJsonArray, z);
            navigate(asJsonArray);
        } else {
            if (!jsonElement.isJsonObject()) {
                this.visitor.visitArrayMember(jsonArray, jsonElement.getAsJsonPrimitive(), z);
                return;
            }
            JsonObject asJsonObject = jsonElement.getAsJsonObject();
            this.visitor.visitArrayMember(jsonArray, asJsonObject, z);
            navigate(asJsonObject);
        }
    }

    private boolean visitChild(JsonObject jsonObject, String str, JsonElement jsonElement, boolean z) throws IOException {
        if (jsonElement.isJsonNull()) {
            if (!this.visitNulls) {
                return false;
            }
            this.visitor.visitNullObjectMember(jsonObject, str, z);
            navigate(jsonElement.getAsJsonNull());
        } else if (jsonElement.isJsonArray()) {
            JsonArray asJsonArray = jsonElement.getAsJsonArray();
            this.visitor.visitObjectMember(jsonObject, str, asJsonArray, z);
            navigate(asJsonArray);
        } else if (jsonElement.isJsonObject()) {
            JsonObject asJsonObject = jsonElement.getAsJsonObject();
            this.visitor.visitObjectMember(jsonObject, str, asJsonObject, z);
            navigate(asJsonObject);
        } else {
            this.visitor.visitObjectMember(jsonObject, str, jsonElement.getAsJsonPrimitive(), z);
        }
        return true;
    }

    public void navigate(JsonElement jsonElement) throws IOException {
        if (jsonElement.isJsonNull()) {
            this.visitor.visitNull();
            return;
        }
        if (jsonElement.isJsonArray()) {
            JsonArray asJsonArray = jsonElement.getAsJsonArray();
            this.visitor.startArray(asJsonArray);
            boolean z = true;
            Iterator<JsonElement> it2 = asJsonArray.iterator();
            while (it2.hasNext()) {
                visitChild(asJsonArray, it2.next(), z);
                if (z) {
                    z = false;
                }
            }
            this.visitor.endArray(asJsonArray);
            return;
        }
        if (!jsonElement.isJsonObject()) {
            this.visitor.visitPrimitive(jsonElement.getAsJsonPrimitive());
            return;
        }
        JsonObject asJsonObject = jsonElement.getAsJsonObject();
        this.visitor.startObject(asJsonObject);
        boolean z2 = true;
        for (Map.Entry<String, JsonElement> entry : asJsonObject.entrySet()) {
            if (visitChild(asJsonObject, entry.getKey(), entry.getValue(), z2) && z2) {
                z2 = false;
            }
        }
        this.visitor.endObject(asJsonObject);
    }
}
