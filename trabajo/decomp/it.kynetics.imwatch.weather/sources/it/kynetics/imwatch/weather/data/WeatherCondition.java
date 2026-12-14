package it.kynetics.imwatch.weather.data;

/* loaded from: classes.dex */
public class WeatherCondition {
    private String date;
    private String tempCurrent;
    private String tempMax;
    private String tempMin;
    private int weatherId;

    public WeatherCondition(String str, String str2, String str3, String str4, int i) {
        this.date = str;
        this.tempMax = str2;
        this.tempMin = str3;
        this.weatherId = i;
        this.tempCurrent = str4;
    }

    public String getDate() {
        return this.date;
    }

    public String getTempCurrent() {
        return this.tempCurrent;
    }

    public String getTempMax() {
        return this.tempMax;
    }

    public String getTempMin() {
        return this.tempMin;
    }

    public int getWeatherId() {
        return this.weatherId;
    }

    public void setDate(String str) {
        this.date = str;
    }

    public void setTempCurrent(String str) {
        this.tempCurrent = str;
    }

    public void setTempMax(String str) {
        this.tempMax = str;
    }

    public void setTempMin(String str) {
        this.tempMin = str;
    }

    public void setWeatherId(int i) {
        this.weatherId = i;
    }
}
