package it.kynetics.imwatch.iws.profile.map.datatype;

import it.kynetics.imwatch.iws.map.MapMessageBodyComponent;
import java.util.EnumMap;
import java.util.Map;

/* loaded from: classes.dex */
public class MapMessageBody {
    private final EnumMap<MapMessageBodyComponent, String> bodyComponentsMap = new EnumMap<>(MapMessageBodyComponent.class);

    public String getComponent(MapMessageBodyComponent mapMessageBodyComponent) {
        return this.bodyComponentsMap.get(mapMessageBodyComponent);
    }

    public void setComponent(MapMessageBodyComponent mapMessageBodyComponent, String str) {
        this.bodyComponentsMap.put((EnumMap<MapMessageBodyComponent, String>) mapMessageBodyComponent, (MapMessageBodyComponent) str);
    }

    public String toString() {
        StringBuilder sb = new StringBuilder();
        boolean z = true;
        for (Map.Entry<MapMessageBodyComponent, String> entry : this.bodyComponentsMap.entrySet()) {
            if (z) {
                z = false;
            } else {
                sb.append(", ");
            }
            sb.append(entry.getKey().toString()).append(" = ").append(entry.getValue());
        }
        return sb.toString();
    }
}
