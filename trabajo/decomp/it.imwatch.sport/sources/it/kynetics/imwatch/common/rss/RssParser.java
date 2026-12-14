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

    public RssContent getResult() {
        return this.rssContent;
    }

    @Override // org.xml.sax.helpers.DefaultHandler, org.xml.sax.ContentHandler
    public void startElement(String uri, String localName, String qName, Attributes attributes) throws SAXException {
        this.currentElement = true;
        if (localName.equals(TAG_ITEM)) {
            this.insideItem = true;
            this.rssItem = new RssContentItem();
        }
    }

    @Override // org.xml.sax.helpers.DefaultHandler, org.xml.sax.ContentHandler
    public void endElement(String uri, String localName, String qName) throws SAXException {
        this.currentElement = false;
        if (localName.equals("title")) {
            if (!this.insideItem) {
                this.rssContent.setTitle(this.currentValue);
            } else {
                this.rssItem.setTitle(this.currentValue);
            }
        } else if (localName.equals(TAG_PUBDATE)) {
            if (this.insideItem) {
                this.rssItem.setDate(this.currentValue);
            }
        } else if (localName.equals(TAG_DESCRIPTION)) {
            if (this.insideItem) {
                this.rssItem.setDescription(this.currentValue);
            }
        } else if (localName.equals(TAG_ITEM)) {
            this.rssContent.addItem(this.rssItem);
            this.rssItem = null;
            this.insideItem = false;
        }
        this.currentValue = "";
    }

    @Override // org.xml.sax.helpers.DefaultHandler, org.xml.sax.ContentHandler
    public void characters(char[] ch, int start, int length) throws SAXException {
        this.currentValue += new String(ch, start, length);
    }
}
