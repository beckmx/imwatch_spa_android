package it.kynetics.imwatch.weather.data;

import java.util.ArrayList;
import java.util.List;

/* loaded from: classes.dex */
public class WeatherLocation {
    private List<WeatherCondition> conditions = new ArrayList();
    private boolean isError = false;
    private boolean isHomeLocation;
    private String location;

    public WeatherLocation(String str, boolean z) {
        this.location = str;
        this.isHomeLocation = z;
    }

    public void addCondition(WeatherCondition weatherCondition) {
        this.conditions.add(weatherCondition);
    }

    public List<WeatherCondition> getConditions() {
        return this.conditions;
    }

    public String getLocation() {
        return this.location;
    }

    public boolean isError() {
        return this.isError;
    }

    public boolean isHomeLocation() {
        return this.isHomeLocation;
    }

    public void setConditions(List<WeatherCondition> list) {
        this.conditions = list;
    }

    public void setError(boolean z) {
        this.isError = z;
    }

    public void setHomeLocation(boolean z) {
        this.isHomeLocation = z;
    }

    public void setLocation(String str) {
        this.location = str;
    }
}
