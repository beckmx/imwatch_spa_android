package it.kynetics.imwatch.weather.data;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;

/* loaded from: classes.dex */
public class AppDataWeather {
    private ErrorCodeWeather errorCode;
    private List<WeatherLocation> locations = new ArrayList();

    public static AppDataWeather parse(String str) {
        return (AppDataWeather) new Gson().fromJson(str, AppDataWeather.class);
    }

    public void addLocation(WeatherLocation weatherLocation) {
        this.locations.add(weatherLocation);
    }

    public ErrorCodeWeather getErrorCode() {
        return this.errorCode;
    }

    public List<WeatherLocation> getLocations() {
        return this.locations;
    }

    public void setErrorCode(ErrorCodeWeather errorCodeWeather) {
        this.errorCode = errorCodeWeather;
    }

    public void setLocations(List<WeatherLocation> list) {
        this.locations = list;
    }
}
