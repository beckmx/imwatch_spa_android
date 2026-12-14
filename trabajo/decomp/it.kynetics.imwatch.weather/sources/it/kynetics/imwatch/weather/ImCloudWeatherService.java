package it.kynetics.imwatch.weather;

import android.app.Service;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;
import it.imwatch.common.Configuration;
import it.imwatch.common.FakeData;
import it.kynetics.imwatch.imcloud.ImCloudService;
import it.kynetics.imwatch.weather.contentprovider.WeatherProviderMetaData;
import it.kynetics.imwatch.weather.data.AppDataWeather;
import it.kynetics.imwatch.weather.data.ErrorCodeWeather;
import it.kynetics.imwatch.weather.data.WeatherCondition;
import it.kynetics.imwatch.weather.data.WeatherLocation;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/* loaded from: classes.dex */
public class ImCloudWeatherService extends Service {
    public static final String KEY_ERROR_CODE = "KEY_ERROR_CODE";
    public static final String PREFS = "it.kynetics.imwatch.weather.pref";
    private ImCloudWeatherServiceBinder binder = new ImCloudWeatherServiceBinder();
    private SharedPreferences preferences;

    private class ImCloudWeatherServiceBinder extends ImCloudService.Stub {
        private ImCloudWeatherServiceBinder() {
        }

        @Override // it.kynetics.imwatch.imcloud.ImCloudService
        public void updateFromCloud(boolean z, String str) throws RemoteException {
            if (Configuration.LOG_ENABLED) {
                Log.i("WEATHER", "Received app data [" + str + "]");
            }
            try {
                ImCloudWeatherService.this.clearDb();
                AppDataWeather parse = AppDataWeather.parse(str);
                ErrorCodeWeather errorCode = parse.getErrorCode();
                SharedPreferences.Editor edit = ImCloudWeatherService.this.preferences.edit();
                edit.putInt(ImCloudWeatherService.KEY_ERROR_CODE, errorCode.getErrorCode());
                edit.commit();
                if (!FakeData.firstSyncDone(ImCloudWeatherService.this)) {
                    FakeData.setFirstSyncDone(ImCloudWeatherService.this);
                    ImCloudWeatherService.this.getContentResolver().delete(WeatherProviderMetaData.WeatherTableMetaData.CONTENT_URI, null, null);
                }
                ArrayList<WeatherLocation> arrayList = new ArrayList();
                for (WeatherLocation weatherLocation : parse.getLocations()) {
                    if (weatherLocation.isError()) {
                        if (weatherLocation.isHomeLocation()) {
                            edit.putInt(ImCloudWeatherService.KEY_ERROR_CODE, ErrorCodeWeather.WRONG_LOCATION_HOME.getErrorCode());
                            edit.commit();
                        }
                    } else if (ImCloudWeatherService.this.isNewLocation(arrayList, weatherLocation) || weatherLocation.isHomeLocation()) {
                        arrayList.add(weatherLocation);
                    }
                }
                for (WeatherLocation weatherLocation2 : arrayList) {
                    Iterator<WeatherCondition> it2 = weatherLocation2.getConditions().iterator();
                    while (it2.hasNext()) {
                        ImCloudWeatherService.this.insertWeatherCondition(weatherLocation2, it2.next());
                    }
                }
            } catch (Exception e) {
                if (Configuration.LOG_ENABLED) {
                    Log.e("WEATHER", "Error updating data from cloud", e);
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void clearDb() {
        getContentResolver().delete(WeatherProviderMetaData.WeatherTableMetaData.CONTENT_URI, null, null);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void insertWeatherCondition(WeatherLocation weatherLocation, WeatherCondition weatherCondition) {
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

    /* JADX INFO: Access modifiers changed from: private */
    public boolean isNewLocation(List<WeatherLocation> list, WeatherLocation weatherLocation) {
        Iterator<WeatherLocation> it2 = list.iterator();
        while (it2.hasNext()) {
            if (it2.next().getLocation().equalsIgnoreCase(weatherLocation.getLocation())) {
                return false;
            }
        }
        return true;
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        if (Configuration.LOG_ENABLED && intent != null) {
            Log.i("WEATHER", "On bind with intent [" + intent.getPackage() + "]");
        }
        return this.binder;
    }

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        this.preferences = getSharedPreferences(PREFS, 0);
    }
}
