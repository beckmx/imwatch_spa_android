package it.kynetics.imwatch.iws.utils;

/* loaded from: classes.dex */
public enum BluetoothProfileType {
    TETHERING,
    CALLS,
    MESSAGES,
    ADDRESS_BOOK;

    private static final String ADDRESS_BOOK_STRING = "Address book";
    private static final String CALLS_STRING = "Calls";
    private static final String MESSAGES_STRING = "Messages";
    private static final String TETHERING_STRING = "Tethering";

    public BluetoothConnectionType getConnectionType() {
        switch (this) {
            case TETHERING:
            case CALLS:
            case MESSAGES:
                return BluetoothConnectionType.ALWAYS_ON;
            case ADDRESS_BOOK:
                return BluetoothConnectionType.ONE_SHOT;
            default:
                throw new AssertionError();
        }
    }

    @Override // java.lang.Enum
    public String toString() {
        switch (this) {
            case TETHERING:
                return TETHERING_STRING;
            case CALLS:
                return CALLS_STRING;
            case MESSAGES:
                return MESSAGES_STRING;
            case ADDRESS_BOOK:
                return ADDRESS_BOOK_STRING;
            default:
                throw new AssertionError();
        }
    }
}
