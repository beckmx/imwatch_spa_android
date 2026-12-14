package net.sourceforge.cardme.vcard.errors;

/* loaded from: classes.dex */
public enum ErrorSeverity {
    FATAL(100),
    WARNING(10),
    NONE(0);

    private int level;

    ErrorSeverity(int i) {
        this.level = 0;
        this.level = i;
    }

    public int getLevel() {
        return this.level;
    }
}
