package it.kynetics.imwatch.common.rss;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;

/* loaded from: classes.dex */
public class RssFeedList {
    private List<RssFeed> feeds = new ArrayList();

    public List<RssFeed> getFeeds() {
        return this.feeds;
    }

    public void setFeeds(List<RssFeed> feeds) {
        this.feeds = feeds;
    }

    public void addFeed(String url) {
        this.feeds.add(new RssFeed(url));
    }

    public static RssFeedList parse(String json) {
        Gson gson = new Gson();
        return (RssFeedList) gson.fromJson(json, RssFeedList.class);
    }
}
