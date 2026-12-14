package it.kynetics.imwatch.imagent;

/* loaded from: classes.dex */
public enum ImAgentServiceState {
    IDLE,
    CONTACT_CLOUD,
    UNINSTALL_APK,
    UPDATE,
    NOTIFY_OTHER_APPS,
    NTP_UPDATE;

    public ImAgentServiceState next() {
        return ordinal() < values().length + (-1) ? values()[ordinal() + 1] : values()[0];
    }
}
