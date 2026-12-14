package it.kynetics.imwatch.imagent.json;

/* loaded from: classes.dex */
public class UpdateApp {
    private String apk;
    private String appData;
    private String id;
    private boolean installed;
    private String name;
    private boolean notificationActive;
    private long sizeInBytes;
    private boolean subscriptionExpired;
    private int version;
    private String versionName;

    public UpdateApp(String str, String str2, int i, String str3, boolean z, boolean z2, boolean z3, String str4, String str5, long j) {
        this.id = str;
        this.name = str2;
        this.version = i;
        this.versionName = str3;
        this.installed = z;
        this.notificationActive = z2;
        this.subscriptionExpired = z3;
        this.apk = str4;
        this.appData = str5;
        this.sizeInBytes = j;
    }

    public String getApk() {
        return this.apk;
    }

    public String getAppData() {
        return this.appData;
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

    public boolean isNotificationActive() {
        return this.notificationActive;
    }

    public boolean isSubscriptionExpired() {
        return this.subscriptionExpired;
    }
}
