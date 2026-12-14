package it.imwatch.common.util;

import net.sourceforge.cardme.util.VCardUtils;

/* loaded from: classes.dex */
public class FatHelper {
    private static final String TAG = FatHelper.class.getSimpleName();

    public static String escapeFileName(String str) {
        return str.replace("{", "{oc}").replace("}", "{cc}").replace("?", "{qm}").replace("[", "{os}").replace("[", "{cs}").replace("/", "{fs}").replace("\\", "{bs}").replace(VCardUtils.LABEL_DELIMETER, "{eq}").replace("+", "{pl}").replace("<", "{lt}").replace(">", "{gt}").replace(":", "{cn}").replace(";", "{sc}").replace("\"", "{qt}").replace(",", "{cm}").replace("*", "{as}").replace("|", "{pp}").replace("^", "{ap}");
    }

    public static String unescapeFileName(String str) {
        return str.replace("{oc}", "{").replace("{cc}", "}").replace("{qm}", "?").replace("{os}", "[").replace("{cs}", "[").replace("{fs}", "/").replace("{bs}", "\\").replace("{eq}", VCardUtils.LABEL_DELIMETER).replace("{pl}", "+").replace("{lt}", "<").replace("{gt}", ">").replace("{cn}", ":").replace("{sc}", ";").replace("{qt}", "\"").replace("{cm}", ",").replace("{as}", "*").replace("{pp}", "|").replace("{ap}", "^");
    }
}
