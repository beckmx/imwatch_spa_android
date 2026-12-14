package it.kynetics.imwatch.weather;

import android.app.Activity;
import android.app.Dialog;
import android.content.ContentValues;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.util.Log;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import it.imwatch.common.ConnectionManager;
import it.imwatch.common.ErrorManager;
import it.imwatch.common.FakeData;
import it.imwatch.common.util.Base64;
import it.kynetics.imwatch.weather.contentprovider.WeatherContentProvider;
import it.kynetics.imwatch.weather.contentprovider.WeatherProviderMetaData;
import it.kynetics.imwatch.weather.data.ErrorCodeWeather;
import it.kynetics.imwatch.weather.data.WeatherCondition;
import it.kynetics.imwatch.weather.data.WeatherLocation;
import java.util.ArrayList;
import java.util.GregorianCalendar;
import java.util.List;

/* loaded from: classes.dex */
public class WeatherActivity extends Activity {
    private static final int CONFIGURATION_DIALOG = 1;
    private static final int CONNECTION_DIALOG = 0;
    private static final int ERROR_DIALOG = 2;
    private static final String PREF_LAST_FAKE_INIT = "last_fake_init";
    private static final String TAG = WeatherActivity.class.getSimpleName();
    private static final int WRONG_HOME_LOCATION_DIALOG = 3;
    private String errorMessage;
    private ImageView imgWeatherCondition;
    private LinearLayout llWeatherForecast;
    private LinearLayout llWeatherLocation;
    private Cursor mCursor = null;
    private GestureDetector mGestureDetector;
    private List<String> mLocation;
    private SharedPreferences preferences;
    private TextView txtWeatherContition;
    private TextView txtWeatherDate;
    private TextView txtWeatherLocation;
    private TextView txtWeatherTemperature;
    private TextView txtWeatherTemperatureMaxMin;

    /* renamed from: it.kynetics.imwatch.weather.WeatherActivity$1, reason: invalid class name */
    static /* synthetic */ class AnonymousClass1 {
        static final /* synthetic */ int[] $SwitchMap$it$kynetics$imwatch$weather$data$ErrorCodeWeather = new int[ErrorCodeWeather.values().length];

        static {
            try {
                $SwitchMap$it$kynetics$imwatch$weather$data$ErrorCodeWeather[ErrorCodeWeather.GENERAL_ERROR.ordinal()] = 1;
            } catch (NoSuchFieldError e) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$weather$data$ErrorCodeWeather[ErrorCodeWeather.NOT_CONFIGURED.ordinal()] = 2;
            } catch (NoSuchFieldError e2) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$weather$data$ErrorCodeWeather[ErrorCodeWeather.SUCCESS.ordinal()] = WeatherActivity.WRONG_HOME_LOCATION_DIALOG;
            } catch (NoSuchFieldError e3) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$weather$data$ErrorCodeWeather[ErrorCodeWeather.WRONG_LOCATION.ordinal()] = 4;
            } catch (NoSuchFieldError e4) {
            }
            try {
                $SwitchMap$it$kynetics$imwatch$weather$data$ErrorCodeWeather[ErrorCodeWeather.WRONG_LOCATION_HOME.ordinal()] = 5;
            } catch (NoSuchFieldError e5) {
            }
        }
    }

    public enum ConditionType {
        SUNNY(R.drawable.sunny, R.string.sunny),
        CHANCE_OF_SNOW(R.drawable.snow1, R.string.chance_of_snow),
        CHANCE_OF_STORM(R.drawable.tstorm1, R.string.chance_of_storm),
        CLOUDY(R.drawable.cloudy5, R.string.cloudy),
        DUST(R.drawable.cloudy5, R.string.dust),
        FLURRIES(R.drawable.dust, R.string.flurries),
        FOG(R.drawable.mist, R.string.fog),
        HAZE(R.drawable.cloudy5, R.string.haze),
        ICY(R.drawable.icy, R.string.icy),
        MIST(R.drawable.shower1, R.string.mist),
        MOSTLY_CLOUDY(R.drawable.cloudy5, R.string.mostly_cloudy),
        PARTLY_CLOUDY(R.drawable.cloudy1, R.string.partly_cloudy),
        RAIN(R.drawable.shower2, R.string.rain),
        RAIN_SNOW(R.drawable.sleet, R.string.rain_snow),
        SHOWERS(R.drawable.shower2, R.string.showers),
        SLEET(R.drawable.sleet, R.string.sleet),
        SMOKE(R.drawable.fog, R.string.smoke),
        SNOW(R.drawable.snow4, R.string.snow),
        STORM(R.drawable.shower3, R.string.storm),
        CHANCE_OF_RAIN(R.drawable.shower1, R.string.chance_of_rain),
        THUNDERSTORM(R.drawable.tstorm3, R.string.thunderstorm);

        private int idName;
        private int imageType;

        ConditionType(int i, int i2) {
            this.imageType = i;
            this.idName = i2;
        }

        public int getIdName() {
            return this.idName;
        }

        public int getImage() {
            return this.imageType;
        }
    }

    private ConditionType getConditionType(int i) {
        ConditionType conditionType = ConditionType.SUNNY;
        switch (i) {
            case 0:
                return ConditionType.CHANCE_OF_RAIN;
            case 1:
                return ConditionType.CHANCE_OF_SNOW;
            case 2:
                return ConditionType.CHANCE_OF_STORM;
            case WRONG_HOME_LOCATION_DIALOG /* 3 */:
                return ConditionType.CLOUDY;
            case Base64.CRLF /* 4 */:
                return ConditionType.FOG;
            case 5:
                return ConditionType.MIST;
            case 6:
                return ConditionType.PARTLY_CLOUDY;
            case 7:
                return ConditionType.RAIN;
            case Base64.URL_SAFE /* 8 */:
                return ConditionType.SLEET;
            case 9:
                return ConditionType.SNOW;
            case 10:
                return ConditionType.STORM;
            case 11:
                return ConditionType.SUNNY;
            case 12:
                return ConditionType.THUNDERSTORM;
            case 13:
                return ConditionType.CHANCE_OF_STORM;
            case 14:
                return ConditionType.SLEET;
            default:
                return conditionType;
        }
    }

    private String getTemp(String str) {
        if (str == null) {
            return null;
        }
        byte[] bytes = str.getBytes();
        byte[] bArr = new byte[bytes.length - 1];
        for (int i = 0; i < bArr.length - 3; i++) {
            bArr[i] = bytes[i];
        }
        String str2 = new String(new char[]{176});
        bArr[bArr.length - 3] = str2.getBytes()[0];
        bArr[bArr.length - 2] = str2.getBytes()[1];
        bArr[bArr.length - 1] = bytes[bytes.length - 1];
        return new String(bArr);
    }

    private boolean handleError() {
        ErrorCodeWeather parse = ErrorCodeWeather.parse(this.preferences.getInt(ImCloudWeatherService.KEY_ERROR_CODE, -1));
        if (parse == null) {
            return false;
        }
        switch (AnonymousClass1.$SwitchMap$it$kynetics$imwatch$weather$data$ErrorCodeWeather[parse.ordinal()]) {
            case 1:
            case WRONG_HOME_LOCATION_DIALOG /* 3 */:
                return false;
            case 2:
                showDialog(1);
                return true;
            case Base64.CRLF /* 4 */:
                this.errorMessage = getString(R.string.error_wrong_location);
                showDialog(2);
                return false;
            case 5:
                getContentResolver().delete(WeatherProviderMetaData.WeatherTableMetaData.CONTENT_URI, null, null);
                showDialog(WRONG_HOME_LOCATION_DIALOG);
                return true;
            default:
                throw new RuntimeException("Error code [" + parse + "] not handled");
        }
    }

    private void initCurrentConditions(Cursor cursor) {
        if (this.mLocation.size() == 1) {
            this.llWeatherLocation.setBackgroundResource(R.drawable.background_location);
        } else if (this.mLocation.get(0).equalsIgnoreCase(cursor.getString(cursor.getColumnIndex(WeatherProviderMetaData.WeatherTableMetaData.LOCATION)))) {
            this.llWeatherLocation.setBackgroundResource(R.drawable.background_location_first);
        } else if (this.mLocation.get(this.mLocation.size() - 1).equalsIgnoreCase(cursor.getString(cursor.getColumnIndex(WeatherProviderMetaData.WeatherTableMetaData.LOCATION)))) {
            this.llWeatherLocation.setBackgroundResource(R.drawable.background_location_last);
        } else {
            this.llWeatherLocation.setBackgroundResource(R.drawable.background_location_element);
        }
        this.txtWeatherLocation.setText(cursor.getString(cursor.getColumnIndex(WeatherProviderMetaData.WeatherTableMetaData.LOCATION)));
        this.txtWeatherDate.setText(getResources().getString(R.string.today).toUpperCase());
        ConditionType conditionType = getConditionType(Integer.parseInt(cursor.getString(cursor.getColumnIndex(WeatherProviderMetaData.WeatherTableMetaData.CONDITION))));
        this.imgWeatherCondition.setImageResource(conditionType.getImage());
        this.txtWeatherContition.setText(getString(conditionType.getIdName()));
        String temp = getTemp(cursor.getString(cursor.getColumnIndex(WeatherProviderMetaData.WeatherTableMetaData.TEMP_MIN)));
        String temp2 = getTemp(cursor.getString(cursor.getColumnIndex(WeatherProviderMetaData.WeatherTableMetaData.TEMP_MAX)));
        String temp3 = getTemp(cursor.getString(cursor.getColumnIndex(WeatherProviderMetaData.WeatherTableMetaData.TEMP_CUR)));
        this.txtWeatherTemperatureMaxMin.setText(temp + " | " + temp2);
        this.txtWeatherTemperature.setText(temp3);
    }

    private void initFakeDB() {
        getContentResolver().delete(WeatherProviderMetaData.WeatherTableMetaData.CONTENT_URI, null, null);
        for (WeatherLocation weatherLocation : FakeWeatherGenerator.generateWeatherLocations(this)) {
            for (WeatherCondition weatherCondition : weatherLocation.getConditions()) {
                ContentValues contentValues = new ContentValues();
                contentValues.put(WeatherProviderMetaData.WeatherTableMetaData.DATE, weatherCondition.getDate());
                contentValues.put(WeatherProviderMetaData.WeatherTableMetaData.CONDITION, Integer.valueOf(weatherCondition.getWeatherId()));
                contentValues.put(WeatherProviderMetaData.WeatherTableMetaData.LOCATION, weatherLocation.getLocation());
                contentValues.put(WeatherProviderMetaData.WeatherTableMetaData.IS_HOME_LOCATION, Boolean.valueOf(weatherLocation.isHomeLocation()));
                contentValues.put(WeatherProviderMetaData.WeatherTableMetaData.TEMP_CUR, weatherCondition.getTempCurrent());
                contentValues.put(WeatherProviderMetaData.WeatherTableMetaData.TEMP_MAX, weatherCondition.getTempMax());
                contentValues.put(WeatherProviderMetaData.WeatherTableMetaData.TEMP_MIN, weatherCondition.getTempMin());
                getContentResolver().insert(WeatherProviderMetaData.WeatherTableMetaData.CONTENT_URI, contentValues);
            }
        }
        PreferenceManager.getDefaultSharedPreferences(this).edit().putLong(PREF_LAST_FAKE_INIT, System.currentTimeMillis()).commit();
    }

    private void initForecastsConditions(Cursor cursor) {
        this.llWeatherForecast.removeAllViews();
        cursor.moveToFirst();
        while (!cursor.isAfterLast()) {
            if (getTemp(cursor.getString(cursor.getColumnIndex(WeatherProviderMetaData.WeatherTableMetaData.TEMP_CUR))) == null) {
                LinearLayout linearLayout = new LinearLayout(this);
                LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, -1);
                layoutParams.weight = 1.0f;
                linearLayout.setLayoutParams(layoutParams);
                linearLayout.setOrientation(1);
                linearLayout.setGravity(17);
                ImageView imageView = new ImageView(this);
                imageView.setLayoutParams(new ViewGroup.LayoutParams(42, 42));
                imageView.setImageResource(getConditionType(Integer.parseInt(cursor.getString(cursor.getColumnIndex(WeatherProviderMetaData.WeatherTableMetaData.CONDITION)))).getImage());
                TextView textView = new TextView(this);
                textView.setLayoutParams(new ViewGroup.LayoutParams(-2, -2));
                new GregorianCalendar().setTimeInMillis(Long.parseLong(cursor.getString(cursor.getColumnIndex(WeatherProviderMetaData.WeatherTableMetaData.DATE))));
                String str = getResources().getStringArray(R.array.days)[r0.get(7) - 1];
                System.out.println(str);
                textView.setText(str.toUpperCase());
                textView.setSingleLine(true);
                textView.setTextColor(getResources().getColor(R.color.white));
                textView.setTextSize(15.0f);
                linearLayout.addView(textView);
                linearLayout.addView(imageView);
                this.llWeatherForecast.addView(linearLayout);
                ImageView imageView2 = new ImageView(this);
                imageView2.setLayoutParams(new ViewGroup.LayoutParams(-2, -2));
                imageView2.setImageResource(R.drawable.separator);
                this.llWeatherForecast.addView(imageView2);
                cursor.moveToNext();
            } else {
                cursor.moveToNext();
            }
        }
    }

    private List<String> initLocations() {
        ArrayList arrayList = new ArrayList();
        Cursor cursor = null;
        try {
            cursor = getContentResolver().query(WeatherProviderMetaData.WeatherTableMetaData.CONTENT_URI, null, null, null, null);
            if (cursor.moveToFirst()) {
                while (!cursor.isAfterLast()) {
                    String string = cursor.getString(cursor.getColumnIndex(WeatherProviderMetaData.WeatherTableMetaData.LOCATION));
                    if (!arrayList.contains(string)) {
                        arrayList.add(string);
                    }
                    cursor.moveToNext();
                }
            }
            return arrayList;
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }

    private boolean isFakeWeatherExpired() {
        return 259200000 + PreferenceManager.getDefaultSharedPreferences(this).getLong(PREF_LAST_FAKE_INIT, 0L) < System.currentTimeMillis();
    }

    @Override // android.app.Activity, android.view.Window.Callback
    public boolean dispatchTouchEvent(MotionEvent motionEvent) {
        if (this.mGestureDetector == null || !this.mGestureDetector.onTouchEvent(motionEvent)) {
            return super.dispatchTouchEvent(motionEvent);
        }
        return true;
    }

    public void initConditions(Cursor cursor) {
        if (cursor.moveToFirst()) {
            if (getTemp(cursor.getString(cursor.getColumnIndex(WeatherProviderMetaData.WeatherTableMetaData.TEMP_CUR))) == null) {
                cursor.moveToNext();
            }
            initCurrentConditions(cursor);
            if (cursor.moveToNext()) {
                initForecastsConditions(cursor);
            }
        }
        if (cursor != null) {
            cursor.close();
        }
    }

    @Override // android.app.Activity
    public void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        setContentView(R.layout.main);
        this.preferences = getSharedPreferences(ImCloudWeatherService.PREFS, 0);
        this.txtWeatherDate = (TextView) findViewById(R.id.txtWeatherDate);
        this.txtWeatherContition = (TextView) findViewById(R.id.txtWeatherContition);
        this.txtWeatherTemperature = (TextView) findViewById(R.id.txtWeatherTemperature);
        this.txtWeatherTemperatureMaxMin = (TextView) findViewById(R.id.txtWeatherTemperatureMaxMin);
        this.imgWeatherCondition = (ImageView) findViewById(R.id.imgWeatherCondition);
        this.txtWeatherLocation = (TextView) findViewById(R.id.txtWeatherLocation);
        this.llWeatherForecast = (LinearLayout) findViewById(R.id.llWeatherForecast);
        this.llWeatherLocation = (LinearLayout) findViewById(R.id.llWeatherLocation);
    }

    @Override // android.app.Activity
    protected Dialog onCreateDialog(int i) {
        switch (i) {
            case 0:
                return ConnectionManager.createAlarmDialog(this, 0);
            case 1:
                return ConnectionManager.createAlarmDialog(this, 1);
            case 2:
                return ErrorManager.createErrorDialog(this, this.errorMessage, false);
            case WRONG_HOME_LOCATION_DIALOG /* 3 */:
                return ErrorManager.createErrorDialog(this, getString(R.string.error_wrong_home_location), true);
            default:
                return null;
        }
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        super.onDestroy();
        if (this.mCursor != null) {
            this.mCursor.close();
        }
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        if (!WeatherContentProvider.exist(getDatabasePath(WeatherProviderMetaData.DATABASE_FILENAME).getAbsolutePath()) || (!FakeData.firstSyncDone(this) && isFakeWeatherExpired())) {
            Log.d(TAG, "We need to init the fake DB");
            initFakeDB();
        }
        if (handleError()) {
            return;
        }
        this.mLocation = initLocations();
        if (this.mLocation != null) {
            this.mGestureDetector = new GestureDetector(new WeatherGestureDetector(this, this.mLocation));
            this.mCursor = getContentResolver().query(WeatherProviderMetaData.WeatherTableMetaData.CONTENT_URI, null, "is_home_location = ?", new String[]{"1"}, "date ASC");
            initConditions(this.mCursor);
        }
    }
}
