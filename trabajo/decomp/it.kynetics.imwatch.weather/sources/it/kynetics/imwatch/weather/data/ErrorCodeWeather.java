package it.kynetics.imwatch.weather.data;

/* loaded from: classes.dex */
public enum ErrorCodeWeather {
    SUCCESS(0),
    NOT_CONFIGURED(1),
    WRONG_LOCATION(2),
    WRONG_LOCATION_HOME(3),
    GENERAL_ERROR(100);

    private int errorCode;

    ErrorCodeWeather(int i) {
        this.errorCode = i;
    }

    public static ErrorCodeWeather parse(int i) {
        for (ErrorCodeWeather errorCodeWeather : values()) {
            if (errorCodeWeather.getErrorCode() == i) {
                return errorCodeWeather;
            }
        }
        return null;
    }

    public int getErrorCode() {
        return this.errorCode;
    }
}
