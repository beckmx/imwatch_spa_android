package it.imwatch.common.util;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.Contacts;
import android.util.Log;

/* loaded from: classes.dex */
public class ContactsHelper {
    private static final String TAG = ContactsHelper.class.getSimpleName();

    public static int getContactIdFromNumber(String str, Context context) {
        String normalize = normalize(str);
        ContentResolver contentResolver = context.getContentResolver();
        Log.d(TAG, "Matching number " + str + " (normalized: " + normalize + ")");
        int maybeMatchNumber = maybeMatchNumber(normalize, contentResolver, false);
        if (maybeMatchNumber >= 0) {
            return maybeMatchNumber;
        }
        int maybeMatchNumber2 = maybeMatchNumber(normalize, contentResolver, true);
        if (maybeMatchNumber2 >= 0) {
            return maybeMatchNumber2;
        }
        return -1;
    }

    private static int maybeMatchNumber(String str, ContentResolver contentResolver, boolean z) {
        Cursor query = contentResolver.query(Uri.withAppendedPath(Contacts.Phones.CONTENT_FILTER_URL, Uri.encode(str)), null, "number" + (!z ? "='?'" : " like '%?'"), new String[]{str}, "name ASC");
        if (query == null || !query.moveToFirst()) {
            return -1;
        }
        return query.getInt(query.getColumnIndex("person"));
    }

    public static String normalize(String str) {
        if (str == null) {
            return "";
        }
        String replaceAll = str.replaceAll("[^0-9+]", "");
        return replaceAll.startsWith("00") ? replaceAll.replaceFirst("00", "+") : replaceAll;
    }
}
