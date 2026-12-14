package it.kynetics.imwatch.weather.contentprovider;

import android.content.ContentProvider;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.UriMatcher;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.database.sqlite.SQLiteOpenHelper;
import android.database.sqlite.SQLiteQueryBuilder;
import android.net.Uri;
import android.text.TextUtils;
import it.kynetics.imwatch.weather.contentprovider.WeatherProviderMetaData;
import java.util.HashMap;
import java.util.Map;

/* loaded from: classes.dex */
public class WeatherContentProvider extends ContentProvider {
    private static final Map<String, String> PROJECTION_MAP;
    private static final UriMatcher URI_MATCHER = new UriMatcher(-1);
    private static final int WEATHER_COLLECTION_URI_INDICATOR = 1;
    private static final int WEATHER_URI_INDICATOR = 2;
    private WeatherProviderSQLiteOpenHelper weatherOpenHelper;

    private static class WeatherProviderSQLiteOpenHelper extends SQLiteOpenHelper {
        public WeatherProviderSQLiteOpenHelper(Context context, String str, SQLiteDatabase.CursorFactory cursorFactory, int i) {
            super(context, str, cursorFactory, i);
        }

        @Override // android.database.sqlite.SQLiteOpenHelper
        public void onCreate(SQLiteDatabase sQLiteDatabase) {
            StringBuilder sb = new StringBuilder();
            sb.append("CREATE TABLE ");
            sb.append("WEATHER");
            sb.append(" (").append("_id");
            sb.append(" INTEGER PRIMARY KEY AUTOINCREMENT,");
            sb.append(WeatherProviderMetaData.WeatherTableMetaData.DATE);
            sb.append(" TEXT NOT NULL,");
            sb.append(WeatherProviderMetaData.WeatherTableMetaData.CONDITION);
            sb.append(" TEXT NOT NULL,");
            sb.append(WeatherProviderMetaData.WeatherTableMetaData.LOCATION);
            sb.append(" TEXT NOT NULL,");
            sb.append(WeatherProviderMetaData.WeatherTableMetaData.IS_HOME_LOCATION);
            sb.append(" TEXT NOT NULL,");
            sb.append(WeatherProviderMetaData.WeatherTableMetaData.TEMP_MAX);
            sb.append(" INTEGER,");
            sb.append(WeatherProviderMetaData.WeatherTableMetaData.TEMP_MIN);
            sb.append(" INTEGER,");
            sb.append(WeatherProviderMetaData.WeatherTableMetaData.TEMP_CUR);
            sb.append(" INTEGER)");
            sQLiteDatabase.execSQL(sb.toString());
        }

        @Override // android.database.sqlite.SQLiteOpenHelper
        public void onUpgrade(SQLiteDatabase sQLiteDatabase, int i, int i2) {
            sQLiteDatabase.execSQL("DROP TABLE IF EXISTS WEATHER");
            onCreate(sQLiteDatabase);
        }
    }

    static {
        URI_MATCHER.addURI(WeatherProviderMetaData.AUTHORITY, "weather", 1);
        URI_MATCHER.addURI(WeatherProviderMetaData.AUTHORITY, "weather/#", 2);
        PROJECTION_MAP = new HashMap();
        PROJECTION_MAP.put("_id", "_id");
        PROJECTION_MAP.put(WeatherProviderMetaData.WeatherTableMetaData.DATE, WeatherProviderMetaData.WeatherTableMetaData.DATE);
        PROJECTION_MAP.put(WeatherProviderMetaData.WeatherTableMetaData.LOCATION, WeatherProviderMetaData.WeatherTableMetaData.LOCATION);
        PROJECTION_MAP.put(WeatherProviderMetaData.WeatherTableMetaData.IS_HOME_LOCATION, WeatherProviderMetaData.WeatherTableMetaData.IS_HOME_LOCATION);
        PROJECTION_MAP.put(WeatherProviderMetaData.WeatherTableMetaData.CONDITION, WeatherProviderMetaData.WeatherTableMetaData.CONDITION);
        PROJECTION_MAP.put(WeatherProviderMetaData.WeatherTableMetaData.TEMP_MAX, WeatherProviderMetaData.WeatherTableMetaData.TEMP_MAX);
        PROJECTION_MAP.put(WeatherProviderMetaData.WeatherTableMetaData.TEMP_MIN, WeatherProviderMetaData.WeatherTableMetaData.TEMP_MIN);
        PROJECTION_MAP.put(WeatherProviderMetaData.WeatherTableMetaData.TEMP_CUR, WeatherProviderMetaData.WeatherTableMetaData.TEMP_CUR);
    }

    public static boolean exist(String str) {
        SQLiteDatabase sQLiteDatabase = null;
        try {
            sQLiteDatabase = SQLiteDatabase.openDatabase(str, null, 1);
        } catch (SQLiteException e) {
            e.printStackTrace();
        }
        if (sQLiteDatabase != null) {
            sQLiteDatabase.close();
        }
        return sQLiteDatabase != null;
    }

    @Override // android.content.ContentProvider
    public int delete(Uri uri, String str, String[] strArr) {
        SQLiteDatabase writableDatabase = this.weatherOpenHelper.getWritableDatabase();
        int i = 0;
        switch (URI_MATCHER.match(uri)) {
            case 1:
                writableDatabase.delete("WEATHER", str, strArr);
                break;
            case 2:
                String str2 = uri.getPathSegments().get(1);
                StringBuilder sb = new StringBuilder();
                sb.append("_id").append("=").append(str2);
                if (!TextUtils.isEmpty(str)) {
                    sb.append(" AND (").append(str).append(" )");
                }
                i = writableDatabase.delete("WEATHER", sb.toString(), strArr);
                break;
            default:
                throw new IllegalArgumentException("Uri " + uri + " is notvalid");
        }
        getContext().getContentResolver().notifyChange(uri, null);
        return i;
    }

    @Override // android.content.ContentProvider
    public String getType(Uri uri) {
        switch (URI_MATCHER.match(uri)) {
            case 1:
                return WeatherProviderMetaData.WeatherTableMetaData.CONTENT_TYPE;
            case 2:
                return WeatherProviderMetaData.WeatherTableMetaData.CONTENT_ITEM_TYPE;
            default:
                throw new IllegalArgumentException("Uri " + uri + "is not valid");
        }
    }

    @Override // android.content.ContentProvider
    public Uri insert(Uri uri, ContentValues contentValues) {
        if (URI_MATCHER.match(uri) != 1) {
            throw new IllegalArgumentException("Uri not Valid " + uri);
        }
        if (!contentValues.containsKey(WeatherProviderMetaData.WeatherTableMetaData.DATE)) {
            throw new IllegalArgumentException("date is mandatory");
        }
        if (!contentValues.containsKey(WeatherProviderMetaData.WeatherTableMetaData.CONDITION)) {
            throw new IllegalArgumentException("condition is mandatory");
        }
        if (!contentValues.containsKey(WeatherProviderMetaData.WeatherTableMetaData.LOCATION)) {
            throw new IllegalArgumentException("location is mandatory");
        }
        if (!contentValues.containsKey(WeatherProviderMetaData.WeatherTableMetaData.IS_HOME_LOCATION)) {
            throw new IllegalArgumentException("is_home_location is mandatory");
        }
        SQLiteDatabase writableDatabase = this.weatherOpenHelper.getWritableDatabase();
        long insert = writableDatabase.insert("WEATHER", WeatherProviderMetaData.WeatherTableMetaData.TEMP_MAX, contentValues);
        if (insert > 0) {
            Uri withAppendedId = ContentUris.withAppendedId(WeatherProviderMetaData.WeatherTableMetaData.CONTENT_URI, insert);
            getContext().getContentResolver().notifyChange(withAppendedId, null);
            return withAppendedId;
        }
        long insert2 = writableDatabase.insert("WEATHER", WeatherProviderMetaData.WeatherTableMetaData.TEMP_MIN, contentValues);
        if (insert2 > 0) {
            Uri withAppendedId2 = ContentUris.withAppendedId(WeatherProviderMetaData.WeatherTableMetaData.CONTENT_URI, insert2);
            getContext().getContentResolver().notifyChange(withAppendedId2, null);
            return withAppendedId2;
        }
        long insert3 = writableDatabase.insert("WEATHER", WeatherProviderMetaData.WeatherTableMetaData.TEMP_CUR, contentValues);
        if (insert3 <= 0) {
            throw new IllegalStateException("Insert failed! ");
        }
        Uri withAppendedId3 = ContentUris.withAppendedId(WeatherProviderMetaData.WeatherTableMetaData.CONTENT_URI, insert3);
        getContext().getContentResolver().notifyChange(withAppendedId3, null);
        return withAppendedId3;
    }

    @Override // android.content.ContentProvider
    public boolean onCreate() {
        this.weatherOpenHelper = new WeatherProviderSQLiteOpenHelper(getContext(), WeatherProviderMetaData.DATABASE_FILENAME, null, 1);
        return true;
    }

    @Override // android.content.ContentProvider
    public Cursor query(Uri uri, String[] strArr, String str, String[] strArr2, String str2) {
        SQLiteQueryBuilder sQLiteQueryBuilder = new SQLiteQueryBuilder();
        sQLiteQueryBuilder.setTables("WEATHER");
        sQLiteQueryBuilder.setProjectionMap(PROJECTION_MAP);
        switch (URI_MATCHER.match(uri)) {
            case 1:
                break;
            case 2:
                sQLiteQueryBuilder.appendWhere("_id=" + uri.getPathSegments().get(1));
                break;
            default:
                throw new IllegalArgumentException("Uri " + uri + "is not valid");
        }
        Cursor query = sQLiteQueryBuilder.query(this.weatherOpenHelper.getReadableDatabase(), strArr, str, strArr2, null, null, str2 != null ? str2 : null);
        query.setNotificationUri(getContext().getContentResolver(), uri);
        return query;
    }

    @Override // android.content.ContentProvider
    public int update(Uri uri, ContentValues contentValues, String str, String[] strArr) {
        SQLiteDatabase writableDatabase = this.weatherOpenHelper.getWritableDatabase();
        int i = 0;
        switch (URI_MATCHER.match(uri)) {
            case 1:
                writableDatabase.update("WEATHER", contentValues, str, strArr);
                break;
            case 2:
                String str2 = uri.getPathSegments().get(1);
                StringBuilder sb = new StringBuilder();
                sb.append("_id").append("=").append(str2);
                if (!TextUtils.isEmpty(str)) {
                    sb.append(" AND (").append(str).append(" )");
                }
                i = writableDatabase.update("WEATHER", contentValues, sb.toString(), strArr);
                break;
            default:
                throw new IllegalArgumentException("Uri " + uri + " is notvalid");
        }
        getContext().getContentResolver().notifyChange(uri, null);
        return i;
    }
}
