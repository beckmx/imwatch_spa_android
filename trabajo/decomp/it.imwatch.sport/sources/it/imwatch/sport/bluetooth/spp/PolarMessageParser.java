package it.imwatch.sport.bluetooth.spp;

/* loaded from: classes.dex */
public class PolarMessageParser {
    public int lastHeartRate = 0;

    private boolean packetValid(byte[] buffer, int i) {
        boolean headerValid = (buffer[i] & 255) == 254;
        boolean checkbyteValid = (buffer[i + 2] & 255) == 255 - (buffer[i + 1] & 255);
        boolean sequenceValid = (buffer[i + 3] & 255) < 16;
        return headerValid && checkbyteValid && sequenceValid;
    }

    public void parseBuffer(byte[] buffer) {
        int heartRate = 0;
        boolean heartrateValid = false;
        int i = 0;
        while (true) {
            if (i >= buffer.length - 8) {
                break;
            }
            heartrateValid = packetValid(buffer, i);
            if (!heartrateValid) {
                i++;
            } else {
                heartRate = buffer[i + 5] & 255;
                break;
            }
        }
        if (!heartrateValid && (heartRate = (int) (this.lastHeartRate * 0.8d)) < 50) {
            heartRate = 0;
        }
        this.lastHeartRate = heartRate;
    }

    public boolean isValid(byte[] buffer) {
        return packetValid(buffer, 0);
    }

    public int getFrameSize() {
        return 16;
    }

    public int findNextAlignment(byte[] buffer) {
        for (int i = 0; i < buffer.length - 8; i++) {
            if (packetValid(buffer, i)) {
                return i;
            }
        }
        return -1;
    }
}
