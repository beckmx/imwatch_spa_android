package it.kynetics.imwatch.common.rss;

/* loaded from: classes.dex */
public class RssContentItem {
    public String date;
    public String description;
    public String title;

    public RssContentItem() {
    }

    public RssContentItem(String title, String date, String description) {
        this.title = title;
        this.date = date;
        this.description = description;
    }

    public String getTitle() {
        return this.title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDate() {
        return this.date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public String getDescription() {
        return this.description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
