package it.imwatch.launcher.bertha.utils;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.SQLException;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.util.Log;
import it.imwatch.common.util.DebugHelper;

/* loaded from: classes.dex */
public class QuickAppsDataSource {
    private SQLiteDatabase database;
    private final QuickAppsDBOpenHelper dbHelper;
    private static final String[] QUICKAPPS_DEFAULT_PACKAGES = {"it.imwatch.phone.tardis", "it.kynetics.imwatch.email", "it.imwatch.phone.tardis", "it.kynetics.imwatch.watch"};
    private static final String[] QUICKAPPS_DEFAULT_ACTIVITIES = {"it.imwatch.phone.tardis.DialerProxyActivity", "it.kynetics.imwatch.email.EmailActivity", "it.imwatch.phone.tardis.ContactsProxyActivity", "it.kynetics.imwatch.watch.WatchActivity"};
    private final String TAG = QuickAppsDataSource.class.getSimpleName();
    private final boolean DEBUG = DebugHelper.isDebug();
    private final boolean VERBOSE = DebugHelper.isVerboseDebug();
    private final String[] allColumns = {QuickAppsDBOpenHelper.COLUMN_ID, QuickAppsDBOpenHelper.COLUMN_PACKAGENAME, QuickAppsDBOpenHelper.COLUMN_ACTIVITYNAME};

    public QuickAppsDataSource(Context context) {
        this.dbHelper = new QuickAppsDBOpenHelper(context);
    }

    private QuickApp[] createDefaultQuickApps() {
        if (!isDbEmpty()) {
            throw new IllegalStateException("The database must be empty for us to create the default entries.");
        }
        try {
            this.database.execSQL("DROP TABLE IF EXISTS quickapps");
        } catch (SQLiteException e) {
            if (e.getMessage().contains("no such table: quickapps")) {
                Log.i(this.TAG, "Creating the quickapps table (doesn't exist yet)");
            }
        }
        QuickAppsDBOpenHelper.createQuickAppsTable(this.database);
        QuickApp[] quickAppArr = new QuickApp[QUICKAPPS_DEFAULT_PACKAGES.length];
        for (int i = 0; i < QUICKAPPS_DEFAULT_PACKAGES.length; i++) {
            if (this.DEBUG) {
                Log.d(this.TAG, "Adding default quickapp " + i + " to DB.\n\t> Package: " + QUICKAPPS_DEFAULT_PACKAGES[i] + "\n\t> Activity class: " + QUICKAPPS_DEFAULT_ACTIVITIES[i]);
            }
            ContentValues contentValues = new ContentValues();
            contentValues.put(QuickAppsDBOpenHelper.COLUMN_PACKAGENAME, QUICKAPPS_DEFAULT_PACKAGES[i]);
            contentValues.put(QuickAppsDBOpenHelper.COLUMN_ACTIVITYNAME, QUICKAPPS_DEFAULT_ACTIVITIES[i]);
            long insert = this.database.insert(QuickAppsDBOpenHelper.TABLE_QUICKAPPS, null, contentValues);
            if (this.VERBOSE) {
                Log.d(this.TAG, "Default quickapp " + i + " added to DB.\n\t> Package: " + QUICKAPPS_DEFAULT_PACKAGES[i] + "\n\t> Activity class: " + QUICKAPPS_DEFAULT_ACTIVITIES[i] + "\n\t> Database ID: " + insert);
            }
            quickAppArr[i] = new QuickApp(insert, QUICKAPPS_DEFAULT_PACKAGES[i], QUICKAPPS_DEFAULT_ACTIVITIES[i]);
        }
        return quickAppArr;
    }

    public static int getDefaultAppsCount() {
        return QUICKAPPS_DEFAULT_PACKAGES.length;
    }

    private boolean isDbEmpty() {
        if (this.database == null || !this.database.isOpen()) {
            throw new IllegalStateException("The database connection is not available. Open it first!");
        }
        try {
            Cursor query = this.database.query(QuickAppsDBOpenHelper.TABLE_QUICKAPPS, new String[]{QuickAppsDBOpenHelper.COLUMN_ID}, null, null, null, null, null);
            if (query != null) {
                if (query.getCount() > 0) {
                    query.close();
                    return false;
                }
                query.close();
            }
            return true;
        } catch (SQLiteException e) {
            return true;
        }
    }

    public void close() {
        this.dbHelper.close();
        if (this.database == null || !this.database.isOpen()) {
            return;
        }
        this.database.close();
    }

    public QuickApp getDefaultForPosition(int i) {
        return new QuickApp(i, QUICKAPPS_DEFAULT_PACKAGES[i], QUICKAPPS_DEFAULT_ACTIVITIES[i]);
    }

    public boolean isOpen() {
        return this.database != null && this.database.isOpen();
    }

    public QuickApp[] loadQuickApps() {
        if (this.database == null || !this.database.isOpen()) {
            throw new IllegalStateException("The database connection is not available. Open it first!");
        }
        Log.d(this.TAG, "Loading quick apps");
        if (isDbEmpty()) {
            Log.i(this.TAG, "The quick apps DB is empty; using defaults...");
            return createDefaultQuickApps();
        }
        QuickApp[] quickAppArr = new QuickApp[QUICKAPPS_DEFAULT_PACKAGES.length];
        Cursor query = this.database.query(QuickAppsDBOpenHelper.TABLE_QUICKAPPS, this.allColumns, null, null, null, null, null);
        query.moveToFirst();
        while (!query.isAfterLast()) {
            QuickApp quickApp = new QuickApp(query.getLong(query.getColumnIndex(QuickAppsDBOpenHelper.COLUMN_ID)) - 1, query.getString(query.getColumnIndex(QuickAppsDBOpenHelper.COLUMN_PACKAGENAME)), query.getString(query.getColumnIndex(QuickAppsDBOpenHelper.COLUMN_ACTIVITYNAME)));
            quickAppArr[(int) quickApp.getId()] = quickApp;
            query.moveToNext();
        }
        query.close();
        return quickAppArr;
    }

    public void open() throws SQLException {
        this.database = this.dbHelper.getWritableDatabase();
    }

    public void updateQuickApp(QuickApp quickApp) {
        long id = quickApp.getId() + 1;
        Log.d(this.TAG, "Updating quick app entry " + id + ": " + quickApp.getActivityName());
        ContentValues contentValues = new ContentValues();
        contentValues.put(QuickAppsDBOpenHelper.COLUMN_PACKAGENAME, quickApp.getPackageName());
        contentValues.put(QuickAppsDBOpenHelper.COLUMN_ACTIVITYNAME, quickApp.getActivityName());
        try {
            this.database.update(QuickAppsDBOpenHelper.TABLE_QUICKAPPS, contentValues, "_id = ?", new String[]{Long.toString(id)});
        } catch (SQLiteException e) {
            if (e.getMessage().contains("no such table: quickapps")) {
                Log.w(this.TAG, "It seems like we can't update the quick app because the table doesn't exist. I'm going to recreate it");
                createDefaultQuickApps();
                try {
                    this.database.update(QuickAppsDBOpenHelper.TABLE_QUICKAPPS, contentValues, "_id = ?", new String[]{Long.toString(id)});
                } catch (SQLiteException e2) {
                    Log.w(this.TAG, "Unable to update the requested quickapp", e2);
                }
            }
        }
    }
}
