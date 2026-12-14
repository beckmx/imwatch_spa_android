package it.kynetics.imwatch.weather;

import android.content.Context;
import it.kynetics.imwatch.weather.data.WeatherCondition;
import it.kynetics.imwatch.weather.data.WeatherLocation;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Random;

/* loaded from: classes.dex */
public class FakeWeatherGenerator {
    private static final int CONDITIONS_PER_LOCATIONS = 3;
    private static final int LOCATIONS_TO_GENERATE = 3;
    private static final String[] FAHRENHEIT_COUNTRIES = {"USA", "US", "UMI", "UM", "CYM", "KY", "PLW", "PW", "BHS", "BS", "BLZ", "BZ"};
    private static final String[] LOCATIONS_NAMES = {"Las Vegas, NV", "Milan, Italy", "Easter Island, Chile"};
    private static final int[][] AVG_TEMPS = {new int[]{9, 11, 15, 20, 23, 30, 35, 32, 28, 22, 12, 8}, new int[]{3, 5, 10, 13, 17, 22, 25, 26, 21, 15, 8, 3}, new int[]{23, 24, 24, 23, 21, 19, 18, 18, 19, 20, 21, 22}};
    private static int[] availableConditions = {0, 2, 3, 4, 5, 6, 7, 11, 15};

    public static List<WeatherLocation> generateWeatherLocations(Context context) {
        ArrayList arrayList = new ArrayList();
        Random random = new Random();
        Calendar calendar = Calendar.getInstance();
        int i = calendar.get(2);
        char currentTemperatureUnit = getCurrentTemperatureUnit(context);
        int i2 = 0;
        while (i2 < 3) {
            WeatherLocation weatherLocation = new WeatherLocation(LOCATIONS_NAMES[i2], i2 == 0);
            for (int i3 = 0; i3 < 3; i3++) {
                long currentTimeMillis = System.currentTimeMillis() - (random.nextInt(100) * 60000);
                int nextInt = (AVG_TEMPS[i2][i] - 3) + random.nextInt(6);
                if (currentTemperatureUnit == 'F') {
                    nextInt = ((int) (nextInt * 1.8f)) + 32;
                }
                int i4 = availableConditions[random.nextInt(availableConditions.length)];
                if (i3 == 0) {
                    weatherLocation.addCondition(new WeatherCondition(String.valueOf(calendar.getTimeInMillis() + (86400000 * i3)), nextInt + " °" + currentTemperatureUnit, nextInt + " °" + currentTemperatureUnit, nextInt + " °" + currentTemperatureUnit, i4));
                }
                weatherLocation.addCondition(new WeatherCondition(String.valueOf(calendar.getTimeInMillis() + (86400000 * i3)), nextInt + " °" + currentTemperatureUnit, nextInt + " °" + currentTemperatureUnit, null, i4));
            }
            arrayList.add(weatherLocation);
            i2++;
        }
        return arrayList;
    }

    private static char getCurrentTemperatureUnit(Context context) {
        String iSO3Country = context.getResources().getConfiguration().locale.getISO3Country();
        for (int i = 0; i < FAHRENHEIT_COUNTRIES.length; i++) {
            if (FAHRENHEIT_COUNTRIES[i].equals(iSO3Country)) {
                return 'F';
            }
        }
        return 'C';
    }
}
