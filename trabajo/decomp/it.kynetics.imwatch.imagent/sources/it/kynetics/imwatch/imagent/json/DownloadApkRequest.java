package it.kynetics.imwatch.imagent.json;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;

/* loaded from: classes.dex */
public class DownloadApkRequest {
    private List<DownloadApkItem> apks;

    public DownloadApkRequest() {
        this.apks = new ArrayList();
    }

    public DownloadApkRequest(List<DownloadApkItem> list) {
        this.apks = list;
    }

    public List<DownloadApkItem> getApks() {
        return this.apks;
    }

    public void setApks(List<DownloadApkItem> list) {
        this.apks = list;
    }

    public String toJSON() {
        return new Gson().toJson(this);
    }
}
