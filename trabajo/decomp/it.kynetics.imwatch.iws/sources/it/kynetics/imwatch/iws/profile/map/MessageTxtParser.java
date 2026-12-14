package it.kynetics.imwatch.iws.profile.map;

import it.kynetics.imwatch.iws.map.MapMessageBodyComponent;
import it.kynetics.imwatch.iws.profile.map.datatype.MapMessageBody;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.sourceforge.cardme.util.VCardUtils;

/* loaded from: classes.dex */
public class MessageTxtParser {
    private static MessageTxtParser mInstance = new MessageTxtParser();

    class Element {
        public String name;
        public String value;

        public Element(String str, String str2) {
            this.name = str;
            this.value = str2;
        }

        public String getName() {
            return this.name;
        }

        public String getValue() {
            return this.value;
        }

        public void setName(String str) {
            this.name = str;
        }

        public void setValue(String str) {
            this.value = str;
        }
    }

    public enum TagName {
        BEGIN,
        END,
        FN
    }

    public enum TagValue {
        BMSG,
        VCARD,
        BENV,
        BBODY,
        MSG
    }

    public static MessageTxtParser getInstance() {
        if (mInstance == null) {
            mInstance = new MessageTxtParser();
        }
        return mInstance;
    }

    public MapMessageBody getFilterElements(List<Element> list) {
        String str = null;
        String str2 = null;
        for (Element element : list) {
            if (element.getName() == null) {
                str2 = str2 == null ? element.getValue() : str2 + VCardUtils.LF + element.getValue();
            } else if (element.getName().startsWith(TagName.FN.toString())) {
                str = element.getValue();
            }
        }
        MapMessageBody mapMessageBody = new MapMessageBody();
        mapMessageBody.setComponent(MapMessageBodyComponent.SENDER, str);
        mapMessageBody.setComponent(MapMessageBodyComponent.TEXT, str2);
        return mapMessageBody;
    }

    public MapMessageBody parse(BufferedReader bufferedReader) {
        String str;
        String str2;
        ArrayList arrayList = new ArrayList();
        boolean z = false;
        while (true) {
            try {
                String readLine = bufferedReader.readLine();
                if (readLine == null) {
                    break;
                }
                String[] split = readLine.split(":");
                if (z) {
                    if (split.length > 1 && split[0].equals(TagName.END.toString()) && split[1].equals(TagValue.MSG.toString())) {
                        str = split[0];
                        str2 = split[1];
                        z = false;
                    } else {
                        str = null;
                        str2 = readLine;
                    }
                } else if (split.length > 1) {
                    str = split[0];
                    str2 = split[1];
                    if (str.equals(TagName.BEGIN.toString()) && str2.equals(TagValue.MSG.toString())) {
                        z = true;
                    }
                } else {
                    str = split[0];
                    str2 = null;
                }
                arrayList.add(new Element(str, str2));
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        return getFilterElements(arrayList);
    }
}
