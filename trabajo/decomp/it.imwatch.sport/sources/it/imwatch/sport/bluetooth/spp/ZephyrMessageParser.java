package it.imwatch.sport.bluetooth.spp;

/* loaded from: classes.dex */
public class ZephyrMessageParser {
    private static final byte[] CADENCE_BUG_FW_ID = {26, 0, 49, 101, 80, 0, 49, 98};
    public static final int ZEPHYR_HXM_BYTE_CRC = 58;
    public static final int ZEPHYR_HXM_BYTE_ETX = 59;
    public static final int ZEPHYR_HXM_BYTE_STX = 0;
    public int batteryLevel;
    public int lastHeartRate = 0;

    public void parseBuffer(byte[] buffer) {
        this.lastHeartRate = buffer[12] & 255;
        this.batteryLevel = buffer[11];
    }

    public boolean isValid(byte[] buffer) {
        return buffer.length > 59 && buffer[0] == 2 && buffer[59] == 3 && getCrc8(buffer, 3, 55) == buffer[58];
    }

    public int getFrameSize() {
        return 60;
    }

    public int findNextAlignment(byte[] buffer) {
        for (int i = 0; i < buffer.length - 1; i++) {
            if (buffer[i] == 3 && buffer[i + 1] == 2) {
                return i;
            }
        }
        return -1;
    }

    public static byte getCrc8(byte[] buffer, int start, int length) {
        byte crc = 0;
        for (int i = start; i < start + length; i++) {
            crc = crc8PushByte(crc, buffer[i]);
        }
        return crc;
    }

    private static byte crc8PushByte(byte crc, byte add) {
        int i;
        byte crc2 = (byte) (crc ^ add);
        for (int i2 = 0; i2 < 8; i2++) {
            if ((crc2 & 1) != 0) {
                i = ((crc2 & 255) >> 1) ^ 140;
            } else {
                i = (crc2 & 255) >> 1;
            }
            crc2 = (byte) i;
        }
        return crc2;
    }
}
