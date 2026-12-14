package it.kynetics.imwatch.weather;

import android.app.Activity;
import android.database.Cursor;
import it.kynetics.imwatch.gesture.swipe.SwipeGestureDetector;
import it.kynetics.imwatch.weather.contentprovider.WeatherProviderMetaData;
import java.util.List;

/* loaded from: classes.dex */
public class WeatherGestureDetector extends SwipeGestureDetector {
    public WeatherGestureDetector(Activity activity, List<String> list) {
        super(activity, list);
    }

    @Override // it.kynetics.imwatch.gesture.swipe.SwipeGestureDetector
    protected void changeConditions() {
        Cursor cursor = null;
        try {
            cursor = getContext().getContentResolver().query(WeatherProviderMetaData.WeatherTableMetaData.CONTENT_URI, null, "location = ?", new String[]{getList().get(getCurrentElement())}, "date ASC");
            if (cursor.moveToFirst()) {
                ((WeatherActivity) getContext()).initConditions(cursor);
            }
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }
}
