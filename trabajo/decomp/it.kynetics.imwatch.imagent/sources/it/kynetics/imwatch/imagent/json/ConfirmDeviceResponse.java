package it.kynetics.imwatch.imagent.json;

import com.google.gson.Gson;

/* loaded from: classes.dex */
public class ConfirmDeviceResponse {
    private ConfirmDeviceError error;

    public static ConfirmDeviceResponse parse(String str) {
        return (ConfirmDeviceResponse) new Gson().fromJson(str, ConfirmDeviceResponse.class);
    }

    public ConfirmDeviceError getError() {
        return this.error;
    }

    public void setError(ConfirmDeviceError confirmDeviceError) {
        this.error = confirmDeviceError;
    }
}
