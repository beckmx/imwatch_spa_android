package it.kynetics.imwatch.imagent.json;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;

/* loaded from: classes.dex */
public class InstallAppRequest {
    private List<InstallAppItem> apps;

    public InstallAppRequest() {
        this.apps = new ArrayList();
    }

    public InstallAppRequest(List<InstallAppItem> list) {
        this.apps = list;
    }

    public List<InstallAppItem> getApps() {
        return this.apps;
    }

    public void setApps(List<InstallAppItem> list) {
        this.apps = list;
    }

    public String toJSON() {
        return new Gson().toJson(this);
    }
}
