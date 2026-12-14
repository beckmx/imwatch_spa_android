package it.kynetics.imwatch.common.rss;

import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/* loaded from: classes.dex */
public class RssParser extends DefaultHandler {
    private static final String TAG_AUTHOR = "author";
    private static final String TAG_CONTENT = "content";
    private static final String TAG_CONTENT_ENCODED = "content:encoded";
    private static final String TAG_DC_AUTHOR = "dc:author";
    private static final String TAG_DC_DATE = "dc:date";
    private static final String TAG_DESCRIPTION = "description";
    private static final String TAG_ENTRY = "entry";
    private static final String TAG_ITEM = "item";
    private static final String TAG_LINK = "link";
    private static final String TAG_PUBDATE = "pubDate";
    private static final String TAG_TITLE = "title";
    private static final String TAG_UPDATED = "updated";
    private RssContentItem rssItem;
    boolean currentElement = false;
    String currentValue = "";
    private RssContent rssContent = new RssContent();
    private boolean insideItem = false;

    @Override // org.xml.sax.helpers.DefaultHandler, org.xml.sax.ContentHandler
    public void characters(char[] cArr, int i, int i2) throws SAXException {
        this.currentValue += new String(cArr, i, i2);
    }

    @Override // org.xml.sax.helpers.DefaultHandler, org.xml.sax.ContentHandler
    public void endElement(String str, String str2, String str3) throws SAXException {
        this.currentElement = false;
        if (str2.equals(TAG_TITLE)) {
            if (this.insideItem) {
                this.rssItem.setTitle(this.currentValue);
            } else {
                this.rssContent.setTitle(this.currentValue);
            }
        } else if (str2.equals(TAG_PUBDATE)) {
            if (this.insideItem) {
                this.rssItem.setDate(this.currentValue);
            }
        } else if (str2.equals(TAG_DESCRIPTION)) {
            if (this.insideItem) {
                this.rssItem.setDescription(this.currentValue);
            }
        } else if (str2.equals(TAG_ITEM)) {
            this.rssContent.addItem(this.rssItem);
            this.rssItem = null;
            this.insideItem = false;
        }
        this.currentValue = "";
    }

    public RssContent getResult() {
        return this.rssContent;
    }

    @Override // org.xml.sax.helpers.DefaultHandler, org.xml.sax.ContentHandler
    public void startElement(String str, String str2, String str3, Attributes attributes) throws SAXException {
        this.currentElement = true;
        if (str2.equals(TAG_ITEM)) {
            this.insideItem = true;
            this.rssItem = new RssContentItem();
        }
    }
}
