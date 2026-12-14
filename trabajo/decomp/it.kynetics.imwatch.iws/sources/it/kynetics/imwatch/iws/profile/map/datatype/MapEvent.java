package it.kynetics.imwatch.iws.profile.map.datatype;

import it.kynetics.imwatch.iws.map.MapEventAttribute;
import java.util.EnumMap;
import java.util.Map;

/* loaded from: classes.dex */
public class MapEvent {
    private final EnumMap<MapEventAttribute, String> attributesMap = new EnumMap<>(MapEventAttribute.class);

    public String getAttribute(MapEventAttribute mapEventAttribute) {
        return this.attributesMap.get(mapEventAttribute);
    }

    public void setAttribute(MapEventAttribute mapEventAttribute, String str) {
        this.attributesMap.put((EnumMap<MapEventAttribute, String>) mapEventAttribute, (MapEventAttribute) str);
    }

    public String toString() {
        StringBuilder sb = new StringBuilder();
        boolean z = true;
        for (Map.Entry<MapEventAttribute, String> entry : this.attributesMap.entrySet()) {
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
