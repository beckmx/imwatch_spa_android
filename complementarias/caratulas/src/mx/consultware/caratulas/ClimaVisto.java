package mx.consultware.caratulas;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;

/**
 * Clima de la ultima ciudad vista en la app Clima (mx.consultware.clima). Clima guarda en su vista.xml, legible
 * por otras apps, la etiqueta "Ciudad, País" y las coordenadas. La condicion actual sale del provider de la app
 * de clima original. Si no hay ciudad vista, se usa la de casa y luego la primera. Lo usan Panel y Franjas.
 */
final class ClimaVisto {
    static final Uri CLIMA = Uri.parse("content://it.kynetics.imwatch.weather.contentprovider.WeatherContentProvider/weather");
    private static final String[] CONDICION = {"Prob. de lluvia", "Prob. de nieve", "Prob. de tormenta", "Nublado",
            "Niebla", "Neblina", "Medio nublado", "Lluvia", "Aguanieve", "Nieve", "Tormenta", "Soleado", "Tormenta eléctrica"};

    String ciudad = "", temp = "", condicion = "";
    int id = -1;
    /** Coordenadas de la ciudad mostrada; NaN si no se conocen (la de casa o la primera no las traen). */
    double lat = Double.NaN, lon = Double.NaN;

    private Context ctxClima;

    /**
     * Lee de nuevo. Devuelve false si no hubo filas o hubo error (p. ej. a media actualizacion): entonces se
     * quedan los ultimos datos buenos.
     */
    boolean leer(Context c) {
        String vista = null;
        float vlat = Float.NaN, vlon = Float.NaN;
        try {
            if (ctxClima == null) ctxClima = c.createPackageContext("mx.consultware.clima", 0);
            // en 1.6 las SharedPreferences se recargan solas si el archivo cambio
            SharedPreferences sp = ctxClima.getSharedPreferences("vista", Context.MODE_WORLD_READABLE);
            vista = sp.getString("ciudad", null);
            vlat = sp.getFloat("lat", Float.NaN);
            vlon = sp.getFloat("lon", Float.NaN);
        } catch (Exception e) { ctxClima = null; /* Clima no instalada o vista.xml aun no existe */ }
        Cursor q = null;
        String loc = null, t = null, idTexto = null;
        int prioridad = 0;
        try {
            q = c.getContentResolver().query(CLIMA,
                    new String[]{"location", "temp_cur", "condition", "is_home_location"}, null, null, "date ASC");
            if (q != null) {
                while (q.moveToNext()) {
                    String tc = q.getString(1);
                    if (tc == null || tc.length() == 0) continue;           // solo la condicion actual
                    String l = q.getString(0);
                    int pr = (vista != null && vista.equals(l)) ? 3 : "1".equals(q.getString(3)) ? 2 : 1;
                    if (pr > prioridad) { prioridad = pr; loc = l; t = tc; idTexto = q.getString(2); }
                }
            }
        } catch (RuntimeException e) {
            loc = null;
        } finally {
            if (q != null) q.close();
        }
        if (loc == null) return false;
        int coma = loc.indexOf(',');
        ciudad = coma > 0 ? loc.substring(0, coma) : loc;
        // "16 °C" -> "16°"
        String n = t.replace("°C", "").replace("°F", "").replace("°", "").trim();
        temp = n.length() > 0 ? n + "°" : "";
        int k = -1;
        try { k = Integer.parseInt(idTexto); } catch (Exception e) { /* sin condicion */ }
        id = k;
        condicion = (k >= 0 && k < CONDICION.length) ? CONDICION[k] : "";
        boolean conCoord = prioridad == 3 && !Float.isNaN(vlat) && !Float.isNaN(vlon);
        lat = conCoord ? vlat : Double.NaN;
        lon = conCoord ? vlon : Double.NaN;
        return true;
    }
}
