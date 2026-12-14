package it.kynetics.imwatch.imagent.otherapps;

/* loaded from: classes.dex */
public enum State {
    UPDATING_CONF,
    UPDATING_EXTENDED,
    FOREGROUND_CHECK;

    public State next() {
        return ordinal() < values().length + (-1) ? values()[ordinal() + 1] : values()[0];
    }

    @Override // java.lang.Enum
    public String toString() {
        switch (this) {
            case UPDATING_CONF:
                return "UPDATING CONFIGURATION";
            case UPDATING_EXTENDED:
                return "UPDATING EXTENDED REQUESTS";
            case FOREGROUND_CHECK:
                return "FOREGROUND CHECK";
            default:
                throw new AssertionError();
        }
    }
}
