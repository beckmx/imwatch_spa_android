package it.imwatch.common;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;
import android.util.Log;
import java.util.Locale;

/* loaded from: classes.dex */
public class FakeData {
    private static final String PREF_FIRST_SYNC = "first_sync_done";
    private static final String PREF_LAST_FAKE_LANGUAGE = "last_fake_language";
    private static final String TAG = FakeData.class.getSimpleName();

    public static boolean firstSyncDone(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context).getBoolean(PREF_FIRST_SYNC, false);
    }

    public static boolean needToInitFake(Context context) {
        SharedPreferences defaultSharedPreferences = PreferenceManager.getDefaultSharedPreferences(context);
        Locale locale = context.getResources().getConfiguration().locale;
        boolean z = defaultSharedPreferences.getBoolean(PREF_FIRST_SYNC, false);
        String string = defaultSharedPreferences.getString(PREF_LAST_FAKE_LANGUAGE, "");
        saveCurrentLocaleLang(context);
        return (z || string.equals(locale.getISO3Language())) ? false : true;
    }

    public static void saveCurrentLocaleLang(Context context) {
        SharedPreferences defaultSharedPreferences = PreferenceManager.getDefaultSharedPreferences(context);
        Locale locale = context.getResources().getConfiguration().locale;
        Log.d(TAG, "Current language: " + locale.getLanguage() + ", displayed: " + locale.getDisplayLanguage() + ", ISO 3: " + locale.getISO3Language());
        defaultSharedPreferences.edit().putString(PREF_LAST_FAKE_LANGUAGE, locale.getISO3Language()).commit();
    }

    public static void setFirstSyncDone(Context context) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().putBoolean(PREF_FIRST_SYNC, true).commit();
    }
}
