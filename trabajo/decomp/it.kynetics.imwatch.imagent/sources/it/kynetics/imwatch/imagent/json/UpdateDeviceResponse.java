package it.kynetics.imwatch.imagent.json;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;

/* loaded from: classes.dex */
public class UpdateDeviceResponse {
    private List<UpdateApp> apps = new ArrayList();
    private UpdateDeviceError error;
    private String newPassword;
    private String userEmail;

    public static UpdateDeviceResponse parse(String str) {
        return (UpdateDeviceResponse) new Gson().fromJson(str, UpdateDeviceResponse.class);
    }

    public List<UpdateApp> getApps() {
        return this.apps;
    }

    public UpdateDeviceError getError() {
        return this.error;
    }

    public String getNewPassword() {
        return this.newPassword;
    }

    public String getUserEmail() {
        return this.userEmail;
    }

    public void setError(UpdateDeviceError updateDeviceError) {
        this.error = updateDeviceError;
    }

    public void setNewPassword(String str) {
        this.newPassword = str;
    }

    public void setUserEmail(String str) {
        this.userEmail = str;
    }

    public void uninstallApp(String str, int i) {
        this.apps.add(new UpdateApp(str, null, i, null, false, false, false, null, null, 0L));
    }

    public void updateApp(String str, String str2, int i, String str3, boolean z, boolean z2, boolean z3, String str4, String str5, long j) {
        this.apps.add(new UpdateApp(str, str2, i, str3, z, z2, z3, str4, str5, j));
    }
}
