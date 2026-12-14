package it.kynetics.imwatch.imagent.json;

/* loaded from: classes.dex */
public class DownloadApkItem {
    private String apk;
    private String id;
    private int version;
    private String versionName;

    public DownloadApkItem(String str, int i, String str2, String str3) {
        this.id = str;
        this.version = i;
        this.versionName = str2;
        this.apk = str3;
    }

    public String getApk() {
        return this.apk;
    }

    public String getId() {
        return this.id;
    }

    public int getVersion() {
        return this.version;
    }

    public String getVersionName() {
        return this.versionName;
    }
}
