package it.kynetics.imwatch.imagent.json;

/* loaded from: classes.dex */
public class InstallAppItem {
    private String apk;
    private String id;
    private boolean installed;
    private String name;
    private long sizeInBytes;
    private int version;
    private String versionName;

    public InstallAppItem() {
    }

    public InstallAppItem(String str, String str2, int i, String str3, boolean z, String str4, long j) {
        this.id = str;
        this.name = str2;
        this.version = i;
        this.versionName = str3;
        this.installed = z;
        this.apk = str4;
        this.sizeInBytes = j;
    }

    public String getApk() {
        return this.apk;
    }

    public String getId() {
        return this.id;
    }

    public String getName() {
        return this.name;
    }

    public long getSizeInBytes() {
        return this.sizeInBytes;
    }

    public int getVersion() {
        return this.version;
    }

    public String getVersionName() {
        return this.versionName;
    }

    public boolean isInstalled() {
        return this.installed;
    }
}
