package it.imwatch.launcher.bertha.utils;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;

/* loaded from: classes.dex */
public class QuickAppsDBOpenHelper extends SQLiteOpenHelper {
    public static final String COLUMN_ACTIVITYNAME = "activityname";
    public static final String COLUMN_ID = "_id";
    public static final String COLUMN_PACKAGENAME = "packagename";
    private static final String DATABASE_NAME = "quickapps.db";
    private static final int DATABASE_VERSION = 1;
    private static final String SQL_CREATE_QUICKAPPS_TABLE = "create table quickapps(_id integer primary key autoincrement, packagename text not null, activityname text not null);";
    public static final String TABLE_QUICKAPPS = "quickapps";
    private static final String TAG = QuickAppsDBOpenHelper.class.getSimpleName();

    public QuickAppsDBOpenHelper(Context context) {
        super(context, DATABASE_NAME, (SQLiteDatabase.CursorFactory) null, 1);
    }

    public static void createQuickAppsTable(SQLiteDatabase sQLiteDatabase) {
        sQLiteDatabase.execSQL(SQL_CREATE_QUICKAPPS_TABLE);
    }

    @Override // android.database.sqlite.SQLiteOpenHelper
    public void onCreate(SQLiteDatabase sQLiteDatabase) {
        createQuickAppsTable(sQLiteDatabase);
    }

    @Override // android.database.sqlite.SQLiteOpenHelper
    public void onUpgrade(SQLiteDatabase sQLiteDatabase, int i, int i2) {
        Log.w(TAG, "Upgrading database from version " + i + " to " + i2 + ", which will destroy all old data");
        sQLiteDatabase.execSQL("DROP TABLE IF EXISTS quickapps");
        onCreate(sQLiteDatabase);
    }
}
