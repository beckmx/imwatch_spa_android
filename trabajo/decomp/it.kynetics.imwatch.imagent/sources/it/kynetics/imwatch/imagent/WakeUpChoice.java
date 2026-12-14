package it.kynetics.imwatch.imagent;

/* loaded from: classes.dex */
public enum WakeUpChoice {
    NEVER(0, -1),
    FIFTEEN_MINUTES(1, 900000),
    THIRTY_MINUTES(2, 1800000);

    private final int choiceId;
    private long timeValue;

    WakeUpChoice(int i, long j) {
        this.choiceId = i;
        this.timeValue = j;
    }

    public static WakeUpChoice getChoice(int i) {
        switch (i) {
            case 0:
                return NEVER;
            case 1:
                return FIFTEEN_MINUTES;
            case 2:
                return THIRTY_MINUTES;
            default:
                throw new AssertionError("Forgot completing WakeUpChoice enum?");
        }
    }

    public int getChoiceId() {
        return this.choiceId;
    }

    public long getTimeValue() {
        return this.timeValue;
    }
}
