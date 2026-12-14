package it.kynetics.imwatch.common.rss;

import java.util.ArrayList;
import java.util.List;

/* loaded from: classes.dex */
public class RssContent {
    private String author;
    private String date;
    private List<RssContentItem> items = new ArrayList();
    private String title;

    public List<RssContentItem> getItems() {
        return this.items;
    }

    public String getDate() {
        return this.date;
    }

    public String getAuthor() {
        return this.author;
    }

    public void addItem(RssContentItem item) {
        this.items.add(item);
    }

    public void setDate(String date) {
        this.date = date;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getTitle() {
        return this.title;
    }

    public void setTitle(String title) {
        this.title = title;
    }
}
