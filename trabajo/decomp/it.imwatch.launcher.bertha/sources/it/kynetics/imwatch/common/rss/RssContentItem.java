package it.kynetics.imwatch.common.rss;

/* loaded from: classes.dex */
public class RssContentItem {
    public String date;
    public String description;
    public String title;

    public RssContentItem() {
    }

    public RssContentItem(String str, String str2, String str3) {
        this.title = str;
        this.date = str2;
        this.description = str3;
    }

    public String getDate() {
        return this.date;
    }

    public String getDescription() {
        return this.description;
    }

    public String getTitle() {
        return this.title;
    }

    public void setDate(String str) {
        this.date = str;
    }

    public void setDescription(String str) {
        this.description = str;
    }

    public void setTitle(String str) {
        this.title = str;
    }
}
