package it.kynetics.imwatch.imagent.json;

import com.google.gson.Gson;

/* loaded from: classes.dex */
public class UpdateDeviceRequest {
    private String firmware;
    private String id;
    private String password;

    public UpdateDeviceRequest(String str, String str2, String str3) {
        this.id = str;
        this.password = str2;
        this.firmware = str3;
    }

    public String toJSON() {
        return new Gson().toJson(this);
    }
}
