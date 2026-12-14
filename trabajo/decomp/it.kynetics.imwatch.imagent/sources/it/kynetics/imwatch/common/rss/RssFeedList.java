package it.kynetics.imwatch.common.rss;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;

/* loaded from: classes.dex */
public class RssFeedList {
    private List<RssFeed> feeds = new ArrayList();

    public static RssFeedList parse(String str) {
        return (RssFeedList) new Gson().fromJson(str, RssFeedList.class);
    }

    public void addFeed(String str) {
        this.feeds.add(new RssFeed(str));
    }

    public List<RssFeed> getFeeds() {
        return this.feeds;
    }

    public void setFeeds(List<RssFeed> list) {
        this.feeds = list;
    }
}
