package it.imwatch.launcher.bertha.views;

import android.app.AlertDialog;
import android.content.Context;
import android.database.ContentObserver;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Handler;
import android.util.AttributeSet;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import it.imwatch.common.util.DebugHelper;
import it.imwatch.launcher.bertha.R;
import java.io.File;

/* loaded from: classes.dex */
public class WeatherView extends LinearLayout {
    public static final String AUTHORITY = "it.kynetics.imwatch.weather.contentprovider.WeatherContentProvider";
    private static final String COLUMN_CONDITION = "condition";
    private static final String COLUMN_LOCATION = "location";
    private static final String COLUMN_TEMPERATURE = "temp_cur";
    private static final int EASTER_EGG_CLICKS = 20;
    private boolean mClickMeMaybe;
    private Context mContext;
    private final View.OnFocusChangeListener mEEggFocusChangeListener;
    private final View.OnClickListener mEEggOnClickListener;
    private int mEasterEggClicksLeft;
    private ImageView mImgCondition;
    private TextView mTxtLocation;
    private TextView mTxtTemperature;
    public static final String TAG = WeatherView.class.getSimpleName();
    public static final boolean DEBUG = DebugHelper.isDebug();
    public static final Uri CONTENT_URI = Uri.parse("content://it.kynetics.imwatch.weather.contentprovider.WeatherContentProvider/weather");

    public enum ConditionType {
        SUNNY(R.drawable.sunny, "Sunny"),
        CHANCE_OF_SNOW(R.drawable.snow1, "Chance of snow"),
        CHANCE_OF_STORM(R.drawable.tstorm1, "Chance of storm"),
        CLOUDY(R.drawable.cloudy5, "Cloudy"),
        DUST(R.drawable.cloudy5, "Dust"),
        FLURRIES(R.drawable.dust, "Flurries"),
        FOG(R.drawable.mist, "Fog"),
        HAZE(R.drawable.cloudy5, "Haze"),
        ICY(R.drawable.icy, "Icy"),
        MIST(R.drawable.shower1, "Mist"),
        MOSTLY_CLOUDY(R.drawable.cloudy5, "Mostly cloudy"),
        PARTLY_CLOUDY(R.drawable.cloudy1, "Partly cloudy"),
        RAIN(R.drawable.shower2, "Rain"),
        RAIN_SNOW(R.drawable.sleet, "Rain snow"),
        SHOWERS(R.drawable.shower2, "Showers"),
        SLEET(R.drawable.sleet, "Sleet"),
        SMOKE(R.drawable.fog, "Smoke"),
        SNOW(R.drawable.snow4, "Snow"),
        STORM(R.drawable.shower3, "Storm"),
        CHANCE_OF_RAIN(R.drawable.shower1, "Chance of rain"),
        THUNDERSTORM(R.drawable.tstorm3, "Thunderstorm");

        private final int mImageType;
        private final String mName;

        ConditionType(int i, String str) {
            this.mImageType = i;
            this.mName = str;
        }

        public int getImage() {
            return this.mImageType;
        }

        @Override // java.lang.Enum
        public String toString() {
            return this.mName;
        }
    }

    private class WeatherChangeObserver extends ContentObserver {
        public WeatherChangeObserver() {
            super(new Handler());
        }

        @Override // android.database.ContentObserver
        public void onChange(boolean z) {
            super.onChange(z);
            WeatherView.this.setWeather();
        }
    }

    public WeatherView(Context context, AttributeSet attributeSet) {
        super(context, attributeSet);
        this.mEEggOnClickListener = new View.OnClickListener() { // from class: it.imwatch.launcher.bertha.views.WeatherView.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                WeatherView.access$010(WeatherView.this);
                if (WeatherView.this.mEasterEggClicksLeft <= 0) {
                    Log.i(WeatherView.TAG, "So long, and thanks for all the fish!   -- Bertha");
                    Log.i(WeatherView.TAG, "Don't know me? Check this out: http://en.wikipedia.org/wiki/Big_Bertha_(howitzer)");
                    WeatherView.this.mImgCondition.setImageResource(R.drawable.im);
                    AlertDialog.Builder builder = new AlertDialog.Builder(WeatherView.this.getContext());
                    ImageView imageView = new ImageView(WeatherView.this.getContext());
                    imageView.setLayoutParams(new ViewGroup.LayoutParams(-1, -1));
                    imageView.setImageResource(R.drawable.bertha);
                    builder.setView(imageView);
                    builder.setCancelable(true);
                    builder.show();
                    WeatherView.this.mEasterEggClicksLeft = WeatherView.EASTER_EGG_CLICKS;
                }
            }
        };
        this.mEEggFocusChangeListener = new View.OnFocusChangeListener() { // from class: it.imwatch.launcher.bertha.views.WeatherView.2
            @Override // android.view.View.OnFocusChangeListener
            public void onFocusChange(View view, boolean z) {
                if (z) {
                    return;
                }
                Log.v(WeatherView.TAG, "Ooops! Still " + WeatherView.this.mEasterEggClicksLeft + " left...");
                WeatherView.this.mEasterEggClicksLeft = WeatherView.EASTER_EGG_CLICKS;
            }
        };
        this.mEasterEggClicksLeft = EASTER_EGG_CLICKS;
        this.mClickMeMaybe = false;
        this.mContext = context;
        this.mContext.getContentResolver().registerContentObserver(CONTENT_URI, true, new WeatherChangeObserver());
        setupUI();
        setWeather();
    }

    static /* synthetic */ int access$010(WeatherView weatherView) {
        int i = weatherView.mEasterEggClicksLeft;
        weatherView.mEasterEggClicksLeft = i - 1;
        return i;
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
            case 3:
                return ConditionType.CLOUDY;
            case 4:
                return ConditionType.FOG;
            case 5:
                return ConditionType.MIST;
            case 6:
                return ConditionType.PARTLY_CLOUDY;
            case 7:
                return ConditionType.RAIN;
            case 8:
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
                Log.w(TAG, "Unknown weather ID: " + i);
                return conditionType;
        }
    }

    private String getTemp(String str) {
        if (str == null) {
            return null;
        }
        byte[] bytes = str.getBytes();
        byte[] bArr = new byte[bytes.length - 1];
        System.arraycopy(bytes, 0, bArr, 0, bArr.length - 3);
        String str2 = new String(new char[]{176});
        bArr[bArr.length - 3] = str2.getBytes()[0];
        bArr[bArr.length - 2] = str2.getBytes()[1];
        bArr[bArr.length - 1] = bytes[bytes.length - 1];
        return new String(bArr);
    }

    private void setEmptyUI() {
        this.mImgCondition.setImageResource(ConditionType.SUNNY.getImage());
        this.mTxtTemperature.setText("--");
        this.mTxtLocation.setText(android.R.string.unknownName);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void setWeather() {
        Cursor cursor = null;
        if (!new File("/data/data/it.kynetics.imwatch.weather/databases/imwatch_weather.db").exists()) {
            Log.w(TAG, "Weather database not found");
            return;
        }
        try {
            Cursor query = this.mContext.getContentResolver().query(CONTENT_URI, null, "is_home_location = ?", new String[]{"1"}, "date ASC");
            if (query.moveToFirst()) {
                if (getTemp(query.getString(query.getColumnIndex(COLUMN_TEMPERATURE))) == null) {
                    query.moveToNext();
                }
                this.mImgCondition.setImageResource(getConditionType(Integer.parseInt(query.getString(query.getColumnIndex(COLUMN_CONDITION)))).getImage());
                this.mTxtTemperature.setText(getTemp(query.getString(query.getColumnIndex(COLUMN_TEMPERATURE))));
                String string = query.getString(query.getColumnIndex(COLUMN_LOCATION));
                this.mTxtLocation.setText(string.substring(0, string.indexOf(",")));
            } else {
                Log.w(TAG, "Nothing found in the weather database");
            }
            if (query != null) {
                query.close();
            }
        } catch (Throwable th) {
            if (0 != 0) {
                cursor.close();
            }
            throw th;
        }
    }

    private void setupUI() {
        setOrientation(0);
        setGravity(17);
        LayoutInflater.from(this.mContext).inflate(R.layout.weatherview, (ViewGroup) this, true);
        this.mTxtTemperature = (TextView) findViewById(R.id.txt_temperature);
        this.mImgCondition = (ImageView) findViewById(R.id.img_condition);
        this.mTxtLocation = (TextView) findViewById(R.id.txt_location);
        Typeface createFromAsset = Typeface.createFromAsset(this.mContext.getAssets(), "Roboto-Regular.ttf");
        this.mTxtTemperature.setTypeface(createFromAsset);
        this.mTxtLocation.setTypeface(createFromAsset);
        this.mTxtLocation.setClickable(true);
        this.mTxtLocation.setOnClickListener(this.mEEggOnClickListener);
        this.mImgCondition.setClickable(true);
        this.mImgCondition.setOnClickListener(this.mEEggOnClickListener);
        this.mImgCondition.setOnFocusChangeListener(this.mEEggFocusChangeListener);
        setEmptyUI();
    }

    @Override // android.view.ViewGroup, android.view.View
    public boolean dispatchTouchEvent(MotionEvent motionEvent) {
        if (motionEvent.getAction() == 0) {
            this.mClickMeMaybe = true;
        } else if (this.mClickMeMaybe && motionEvent.getAction() == 1) {
            this.mEEggOnClickListener.onClick(this);
            this.mClickMeMaybe = false;
        } else {
            this.mClickMeMaybe = false;
        }
        return super.dispatchTouchEvent(motionEvent);
    }
}
