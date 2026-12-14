package it.imwatch.common.util;

/* loaded from: classes.dex */
public class FatHelper {
    private static final String TAG = FatHelper.class.getSimpleName();

    public static String escapeFileName(String filename) {
        return filename.replace("{", "{oc}").replace("}", "{cc}").replace("?", "{qm}").replace("[", "{os}").replace("[", "{cs}").replace("/", "{fs}").replace("\\", "{bs}").replace("=", "{eq}").replace("+", "{pl}").replace("<", "{lt}").replace(">", "{gt}").replace(":", "{cn}").replace(";", "{sc}").replace("\"", "{qt}").replace(",", "{cm}").replace("*", "{as}").replace("|", "{pp}").replace("^", "{ap}");
    }

    public static String unescapeFileName(String filename) {
        return filename.replace("{oc}", "{").replace("{cc}", "}").replace("{qm}", "?").replace("{os}", "[").replace("{cs}", "[").replace("{fs}", "/").replace("{bs}", "\\").replace("{eq}", "=").replace("{pl}", "+").replace("{lt}", "<").replace("{gt}", ">").replace("{cn}", ":").replace("{sc}", ";").replace("{qt}", "\"").replace("{cm}", ",").replace("{as}", "*").replace("{pp}", "|").replace("{ap}", "^");
    }
}
