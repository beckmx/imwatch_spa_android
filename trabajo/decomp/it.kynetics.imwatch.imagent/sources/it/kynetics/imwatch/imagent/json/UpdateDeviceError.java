package it.kynetics.imwatch.imagent.json;

/* loaded from: classes.dex */
public enum UpdateDeviceError {
    SUCCESS(0, "Success"),
    DEVICE(1, "Device not found"),
    TIME(2, "Time error. A request with the same device serial number has been done recently. Wait and retry."),
    PASSWORD(3, "Incorrect password"),
    FIRMWARE_OLD(4, "Old firmware"),
    FIRMWARE_MISSING_OR_INCORRECT(5, "Firmware is missing or not valid"),
    WAITING_CONFIRMATION(6, "Waiting user confirmation to register device"),
    NEW_TERMS(7, "New terms to be accepted"),
    NEW_NON_BLOCKING_FIRMWARE(8, "New non-blocking firmware"),
    GENERAL(100, "General error");

    private final int code;
    private final String message;

    UpdateDeviceError(int i, String str) {
        this.code = i;
        this.message = str;
    }

    public int getCode() {
        return this.code;
    }

    public String getMessage() {
        return this.message;
    }
}
