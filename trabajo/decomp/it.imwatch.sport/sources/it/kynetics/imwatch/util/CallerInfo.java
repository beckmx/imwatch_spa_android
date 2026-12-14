package it.kynetics.imwatch.util;

import android.content.Context;
import android.database.Cursor;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.provider.Contacts;
import android.text.TextUtils;

/* loaded from: classes.dex */
public class CallerInfo {
    private static final String TAG = CallerInfo.class.getSimpleName();
    public Drawable cachedPhoto;
    public boolean contactExists;
    public Uri contactRefUri;
    public Uri contactRingtoneUri;
    public boolean isCachedPhotoCurrent;
    public String name;
    public boolean needUpdate;
    public String numberLabel;
    public int numberType;
    public long person_id;
    public String phoneLabel;
    public String phoneNumber;
    public int photoResource;
    public boolean shouldSendToVoicemail;

    public static CallerInfo getCallerInfo(Context context, Uri contactRef, Cursor cursor) {
        int typeColumnIndex;
        CallerInfo info = new CallerInfo();
        info.photoResource = 0;
        info.phoneLabel = null;
        info.numberType = 0;
        info.numberLabel = null;
        info.cachedPhoto = null;
        info.isCachedPhotoCurrent = false;
        info.contactExists = false;
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                int columnIndex = cursor.getColumnIndex("name");
                if (columnIndex != -1) {
                    info.name = cursor.getString(columnIndex);
                }
                int columnIndex2 = cursor.getColumnIndex("number");
                if (columnIndex2 != -1) {
                    info.phoneNumber = cursor.getString(columnIndex2);
                }
                int columnIndex3 = cursor.getColumnIndex("label");
                if (columnIndex3 != -1 && (typeColumnIndex = cursor.getColumnIndex("type")) != -1) {
                    info.numberType = cursor.getInt(typeColumnIndex);
                    info.numberLabel = cursor.getString(columnIndex3);
                    info.phoneLabel = Contacts.Phones.getDisplayLabel(context, info.numberType, info.numberLabel).toString();
                }
                int columnIndex4 = cursor.getColumnIndex("person");
                if (columnIndex4 != -1) {
                    info.person_id = cursor.getLong(columnIndex4);
                } else {
                    int columnIndex5 = cursor.getColumnIndex("_id");
                    if (columnIndex5 != -1) {
                        info.person_id = cursor.getLong(columnIndex5);
                    }
                }
                int columnIndex6 = cursor.getColumnIndex("custom_ringtone");
                if (columnIndex6 != -1 && cursor.getString(columnIndex6) != null) {
                    info.contactRingtoneUri = Uri.parse(cursor.getString(columnIndex6));
                } else {
                    info.contactRingtoneUri = null;
                }
                int columnIndex7 = cursor.getColumnIndex("send_to_voicemail");
                info.shouldSendToVoicemail = columnIndex7 != -1 && cursor.getInt(columnIndex7) == 1;
                info.contactExists = true;
            }
            cursor.close();
        }
        info.needUpdate = false;
        info.name = normalize(info.name);
        info.contactRefUri = contactRef;
        return info;
    }

    public static CallerInfo getCallerInfo(Context context, Uri contactRef) {
        return getCallerInfo(context, contactRef, context.getContentResolver().query(contactRef, null, null, null, null));
    }

    public static CallerInfo getCallerInfo(Context context, String number) {
        if (TextUtils.isEmpty(number)) {
            return null;
        }
        Uri contactUri = Uri.withAppendedPath(Contacts.Phones.CONTENT_FILTER_URL, Uri.encode(number));
        CallerInfo info = getCallerInfo(context, contactUri);
        if (TextUtils.isEmpty(info.phoneNumber)) {
            info.phoneNumber = number;
            return info;
        }
        return info;
    }

    public static String getCallerId(Context context, String number) {
        CallerInfo info = getCallerInfo(context, number);
        if (info == null) {
            return null;
        }
        String name = info.name;
        if (!TextUtils.isEmpty(name)) {
            return name;
        }
        return number;
    }

    private static String normalize(String s) {
        if (s == null || s.length() > 0) {
            return s;
        }
        return null;
    }
}
