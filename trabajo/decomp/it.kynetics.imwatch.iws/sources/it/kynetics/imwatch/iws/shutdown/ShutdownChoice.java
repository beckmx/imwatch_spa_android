package it.kynetics.imwatch.iws.shutdown;

/* loaded from: classes.dex */
public enum ShutdownChoice {
    NEVER(0, -1, -1),
    ONE_HOUR(1, 12, 300000),
    TWO_HOURS(2, 12, 600000),
    THREE_HOURS(3, 18, 600000),
    FOUR_HOURS(4, 24, 600000);

    private final int choiceId;
    private final long interval;
    private final int tries;

    ShutdownChoice(int i, int i2, long j) {
        this.choiceId = i;
        this.tries = i2;
        this.interval = j;
    }

    public static ShutdownChoice getChoice(int i) {
        switch (i) {
            case 0:
                return NEVER;
            case 1:
                return ONE_HOUR;
            case 2:
                return TWO_HOURS;
            case 3:
                return THREE_HOURS;
            case 4:
                return FOUR_HOURS;
            default:
                throw new AssertionError("Forgot completing ShutdownChoice enum?");
        }
    }

    public int getChoiceId() {
        return this.choiceId;
    }

    public long getInexactInterval() {
        return this.interval;
    }

    public int getTries() {
        return this.tries;
    }
}
