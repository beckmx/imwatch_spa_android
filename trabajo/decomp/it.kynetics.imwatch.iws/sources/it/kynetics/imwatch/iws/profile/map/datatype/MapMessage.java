package it.kynetics.imwatch.iws.profile.map.datatype;

import net.sourceforge.cardme.util.VCardUtils;

/* loaded from: classes.dex */
public class MapMessage {
    private final MapEvent event;
    private final MapMessageBody messageBody;
    private final MapMsg msg;

    public MapMessage(MapEvent mapEvent, MapMsg mapMsg, MapMessageBody mapMessageBody) {
        this.event = mapEvent;
        this.messageBody = mapMessageBody;
        this.msg = mapMsg;
    }

    public MapEvent getMapEvent() {
        return this.event;
    }

    public MapMessageBody getMessageBody() {
        return this.messageBody;
    }

    public MapMsg getMsg() {
        return this.msg;
    }

    public String toString() {
        StringBuilder sb = new StringBuilder(this.event.toString());
        sb.append(VCardUtils.LF).append(this.msg.toString());
        sb.append(VCardUtils.LF).append(this.messageBody.toString());
        return sb.toString();
    }
}
