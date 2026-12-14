package it.kynetics.imwatch.imagent.json;

import com.google.gson.Gson;

/* loaded from: classes.dex */
public class ConfirmDeviceRequest {
    private String firmware;
    private String id;

    public String getFirmware() {
        return this.firmware;
    }

    public String getId() {
        return this.id;
    }

    public void setFirmware(String str) {
        this.firmware = str;
    }

    public void setId(String str) {
        this.id = str;
    }

    public String toJSON() {
        return new Gson().toJson(this);
    }
}
