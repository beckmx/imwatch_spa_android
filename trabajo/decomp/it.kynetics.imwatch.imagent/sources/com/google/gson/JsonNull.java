package com.google.gson;

import java.io.IOException;

/* loaded from: classes.dex */
public final class JsonNull extends JsonElement {
    private static final JsonNull INSTANCE = new JsonNull();

    static JsonNull createJsonNull() {
        return INSTANCE;
    }

    public boolean equals(Object obj) {
        return this == obj || (obj instanceof JsonNull);
    }

    public int hashCode() {
        return JsonNull.class.hashCode();
    }

    @Override // com.google.gson.JsonElement
    protected void toString(Appendable appendable, Escaper escaper) throws IOException {
        appendable.append("null");
    }
}
