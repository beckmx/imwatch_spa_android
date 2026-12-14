package it.kynetics.imwatch.iws.profile.map;

import android.util.Xml;
import it.kynetics.imwatch.iws.map.MapEventAttribute;
import it.kynetics.imwatch.iws.map.MapMsgAttribute;
import it.kynetics.imwatch.iws.profile.map.datatype.MapEvent;
import it.kynetics.imwatch.iws.profile.map.datatype.MapMsg;
import java.io.IOException;
import java.io.InputStream;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/* loaded from: classes.dex */
public class MapXmlParser {
    private static final String EVENT = "event";
    private static final String MAP_EVENT_REPORT = "MAP-event-report";
    private static final String MAP_MSG_LISTING = "MAP-msg-listing";
    private static final String MSG = "msg";
    private static final String ns = null;

    public static final long getDateTime(String str) throws ParseException {
        return new SimpleDateFormat("yyyyMMdd'T'kkmmss", Locale.getDefault()).parse(str).getTime();
    }

    private List<MapEvent> readEvents(XmlPullParser xmlPullParser) throws XmlPullParserException, IOException {
        ArrayList arrayList = new ArrayList();
        xmlPullParser.require(2, ns, MAP_EVENT_REPORT);
        while (xmlPullParser.next() != 3) {
            if (xmlPullParser.getEventType() == 2) {
                if (xmlPullParser.getName().equals(EVENT)) {
                    arrayList.add(readMapEvent(xmlPullParser));
                } else {
                    skip(xmlPullParser);
                }
            }
        }
        return arrayList;
    }

    private MapEvent readMapEvent(XmlPullParser xmlPullParser) throws XmlPullParserException, IOException {
        MapEvent mapEvent = new MapEvent();
        mapEvent.setAttribute(MapEventAttribute.TYPE, xmlPullParser.getAttributeValue(null, MapEventAttribute.TYPE.toString()));
        mapEvent.setAttribute(MapEventAttribute.HANDLE, xmlPullParser.getAttributeValue(null, MapEventAttribute.HANDLE.toString()));
        mapEvent.setAttribute(MapEventAttribute.FOLDER, xmlPullParser.getAttributeValue(null, MapEventAttribute.FOLDER.toString()));
        mapEvent.setAttribute(MapEventAttribute.MSG_TYPE, xmlPullParser.getAttributeValue(null, MapEventAttribute.MSG_TYPE.toString()));
        xmlPullParser.next();
        return mapEvent;
    }

    private MapMsg readMapMessage(XmlPullParser xmlPullParser) throws XmlPullParserException, IOException {
        MapMsg mapMsg = new MapMsg();
        mapMsg.setAttribute(MapMsgAttribute.HANDLE, xmlPullParser.getAttributeValue(null, MapMsgAttribute.HANDLE.toString()));
        mapMsg.setAttribute(MapMsgAttribute.SUBJECT, xmlPullParser.getAttributeValue(null, MapMsgAttribute.SUBJECT.toString()));
        mapMsg.setAttribute(MapMsgAttribute.DATETIME, xmlPullParser.getAttributeValue(null, MapMsgAttribute.DATETIME.toString()));
        if (xmlPullParser.getAttributeValue(null, MapMsgAttribute.SENDER_NAME.toString()) == null || xmlPullParser.getAttributeValue(null, MapMsgAttribute.SENDER_NAME.toString()).equals("null")) {
            mapMsg.setAttribute(MapMsgAttribute.SENDER_NAME, xmlPullParser.getAttributeValue(null, MapMsgAttribute.SENDER_ADDRESSING.toString()));
        } else {
            mapMsg.setAttribute(MapMsgAttribute.SENDER_NAME, xmlPullParser.getAttributeValue(null, MapMsgAttribute.SENDER_NAME.toString()));
        }
        mapMsg.setAttribute(MapMsgAttribute.SENDER_ADDRESSING, xmlPullParser.getAttributeValue(null, MapMsgAttribute.SENDER_ADDRESSING.toString()));
        mapMsg.setAttribute(MapMsgAttribute.TYPE, xmlPullParser.getAttributeValue(null, MapMsgAttribute.TYPE.toString()));
        mapMsg.setAttribute(MapMsgAttribute.SIZE, xmlPullParser.getAttributeValue(null, MapMsgAttribute.SIZE.toString()));
        mapMsg.setAttribute(MapMsgAttribute.RECEPTION_STATUS, xmlPullParser.getAttributeValue(null, MapMsgAttribute.RECEPTION_STATUS.toString()));
        mapMsg.setAttribute(MapMsgAttribute.ATTACHMENT_SIZE, xmlPullParser.getAttributeValue(null, MapMsgAttribute.ATTACHMENT_SIZE.toString()));
        xmlPullParser.next();
        return mapMsg;
    }

    private List<MapMsg> readMessages(XmlPullParser xmlPullParser) throws XmlPullParserException, IOException {
        ArrayList arrayList = new ArrayList();
        xmlPullParser.require(2, ns, MAP_MSG_LISTING);
        while (xmlPullParser.next() != 3) {
            if (xmlPullParser.getEventType() == 2) {
                if (xmlPullParser.getName().equals(MSG)) {
                    arrayList.add(readMapMessage(xmlPullParser));
                } else {
                    skip(xmlPullParser);
                }
            }
        }
        return arrayList;
    }

    private void skip(XmlPullParser xmlPullParser) throws XmlPullParserException, IOException {
        if (xmlPullParser.getEventType() != 2) {
            throw new IllegalStateException();
        }
        int i = 1;
        while (i != 0) {
            switch (xmlPullParser.next()) {
                case 2:
                    i++;
                    break;
                case 3:
                    i--;
                    break;
            }
        }
    }

    public List<MapEvent> parseEvents(InputStream inputStream) throws XmlPullParserException, IOException {
        try {
            XmlPullParser newPullParser = Xml.newPullParser();
            newPullParser.setFeature("http://xmlpull.org/v1/doc/features.html#process-namespaces", false);
            newPullParser.setInput(inputStream, null);
            newPullParser.nextTag();
            return readEvents(newPullParser);
        } finally {
            inputStream.close();
        }
    }

    public List<MapMsg> parseMessages(InputStream inputStream) throws XmlPullParserException, IOException {
        try {
            XmlPullParser newPullParser = Xml.newPullParser();
            newPullParser.setFeature("http://xmlpull.org/v1/doc/features.html#process-namespaces", false);
            newPullParser.setInput(inputStream, null);
            newPullParser.nextTag();
            return readMessages(newPullParser);
        } finally {
            inputStream.close();
        }
    }
}
