package it.imwatch.common;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;

/* loaded from: classes.dex */
public class UpdateIntervalChecker {
    private static final String LAST_UPDATE_TIMESTAMP_PREF = "last_update_time";

    public static boolean isItOkToUpdateNow(Context context, long j) {
        SharedPreferences defaultSharedPreferences = PreferenceManager.getDefaultSharedPreferences(context);
        long j2 = defaultSharedPreferences.getLong(LAST_UPDATE_TIMESTAMP_PREF, -2147483648L);
        long currentTimeMillis = System.currentTimeMillis();
        boolean z = j2 + j < currentTimeMillis;
        if (z) {
            defaultSharedPreferences.edit().putLong(LAST_UPDATE_TIMESTAMP_PREF, currentTimeMillis).commit();
        }
        return z;
    }
}
