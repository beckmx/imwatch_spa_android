package it.kynetics.imwatch.weather.contentprovider;

import android.net.Uri;
import android.provider.BaseColumns;

/* loaded from: classes.dex */
public class WeatherProviderMetaData {
    public static final String AUTHORITY = "it.kynetics.imwatch.weather.contentprovider.WeatherContentProvider";
    public static final String DATABASE_FILENAME = "imwatch_weather.db";
    public static final int DATABASE_VERSION = 1;
    public static final String WEATHER_TABLE_NAME = "WEATHER";

    public static final class WeatherTableMetaData implements BaseColumns {
        public static final String CONDITION = "condition";
        public static final String CONTENT_ITEM_TYPE = "vnd.android.cursor.item/vnd.weatherprovider.weather";
        public static final String CONTENT_TYPE = "vnd.android.cursor.dir/vnd.weatherprovider.weather";
        public static final Uri CONTENT_URI = Uri.parse("content://it.kynetics.imwatch.weather.contentprovider.WeatherContentProvider/weather");
        public static final String DATE = "date";
        public static final String IS_HOME_LOCATION = "is_home_location";
        public static final String LOCATION = "location";
        public static final String TABLE_NAME = "WEATHER";
        public static final String TEMP_CUR = "temp_cur";
        public static final String TEMP_MAX = "temp_max";
        public static final String TEMP_MIN = "temp_min";
    }
}
