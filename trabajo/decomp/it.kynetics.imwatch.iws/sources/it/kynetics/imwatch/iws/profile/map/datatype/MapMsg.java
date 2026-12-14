package it.kynetics.imwatch.iws.profile.map.datatype;

import it.kynetics.imwatch.iws.map.MapMsgAttribute;
import java.util.EnumMap;
import java.util.Map;

/* loaded from: classes.dex */
public class MapMsg {
    private final EnumMap<MapMsgAttribute, String> attributesMap = new EnumMap<>(MapMsgAttribute.class);

    public String getAttribute(MapMsgAttribute mapMsgAttribute) {
        return this.attributesMap.get(mapMsgAttribute);
    }

    public void setAttribute(MapMsgAttribute mapMsgAttribute, String str) {
        this.attributesMap.put((EnumMap<MapMsgAttribute, String>) mapMsgAttribute, (MapMsgAttribute) str);
    }

    public String toString() {
        StringBuilder sb = new StringBuilder();
        boolean z = true;
        for (Map.Entry<MapMsgAttribute, String> entry : this.attributesMap.entrySet()) {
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
