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

    public static int getContactIdFromNumber(String phoneNumber, Context context) {
        String normNumber = normalize(phoneNumber);
        ContentResolver contentResolver = context.getContentResolver();
        Log.d(TAG, "Matching number " + phoneNumber + " (normalized: " + normNumber + ")");
        int id = maybeMatchNumber(normNumber, contentResolver, false);
        if (id >= 0) {
            return id;
        }
        int id2 = maybeMatchNumber(normNumber, contentResolver, true);
        if (id2 >= 0) {
            return id2;
        }
        return -1;
    }

    public static String normalize(String number) {
        if (number == null) {
            return "";
        }
        String number2 = number.replaceAll("[^0-9+]", "");
        if (number2.startsWith("00")) {
            return number2.replaceFirst("00", "+");
        }
        return number2;
    }

    private static int maybeMatchNumber(String phoneNumber, ContentResolver resolver, boolean like) {
        Uri uri = Uri.withAppendedPath(Contacts.Phones.CONTENT_FILTER_URL, Uri.encode(phoneNumber));
        Cursor cursor = resolver.query(uri, null, "number" + (!like ? "='?'" : " like '%?'"), new String[]{phoneNumber}, "name ASC");
        if (cursor != null && cursor.moveToFirst()) {
            return cursor.getInt(cursor.getColumnIndex("person"));
        }
        return -1;
    }
}
