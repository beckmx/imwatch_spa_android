package it.kynetics.imwatch.common.rss;

import java.util.ArrayList;
import java.util.List;

/* loaded from: classes.dex */
public class RssContent {
    private String author;
    private String date;
    private List<RssContentItem> items = new ArrayList();
    private String title;

    public void addItem(RssContentItem rssContentItem) {
        this.items.add(rssContentItem);
    }

    public String getAuthor() {
        return this.author;
    }

    public String getDate() {
        return this.date;
    }

    public List<RssContentItem> getItems() {
        return this.items;
    }

    public String getTitle() {
        return this.title;
    }

    public void setAuthor(String str) {
        this.author = str;
    }

    public void setDate(String str) {
        this.date = str;
    }

    public void setTitle(String str) {
        this.title = str;
    }
}
