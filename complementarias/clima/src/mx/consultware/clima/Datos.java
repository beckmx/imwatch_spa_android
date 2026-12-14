package mx.consultware.clima;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Pronóstico de Open-Meteo por ciudad (una sola petición trae todas) y su caché en disco, para que la pantalla
 * funcione sin conexión. Horas en segundos epoch; utcOffset en segundos (zona de la ciudad).
 */
final class Datos {

    static final class Ciudad {
        final String nombre, region, pais;
        final double lat, lon;
        Ciudad(String nombre, String region, String pais, double lat, double lon) {
            this.nombre = nombre; this.region = region; this.pais = pais; this.lat = lat; this.lon = lon;
        }
        /** Para la app original: "Ciudad, País" (el launcher muestra lo que va antes de la coma). */
        String etiqueta() { return nombre + ", " + pais; }
    }

    static final class Pronostico {
        double lat, lon;      // los que devuelve Open-Meteo (ajustados a su malla, a ~0.05° de lo pedido)
        long hora;            // current.time
        int utcOffset;
        double temp, aparente, viento, precipitacion;
        int humedad, codigo, vientoDir;
        boolean dia;
        // próximas 24 h
        long[] hTiempo; double[] hTemp; int[] hCodigo, hProb; boolean[] hDia;
        // 7 días
        long[] dTiempo, dSalida, dPuesta; int[] dCodigo, dProb; double[] dMax, dMin, dUv, dVientoMax;
    }

    static final String ARCHIVO = "pronostico.json";

    private Datos() {}

    static String url(Ciudad[] c) {
        StringBuilder lat = new StringBuilder(), lon = new StringBuilder();
        for (int i = 0; i < c.length; i++) {
            if (i > 0) { lat.append(','); lon.append(','); }
            lat.append(c[i].lat); lon.append(c[i].lon);
        }
        return "http://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                + "&current=temperature_2m,apparent_temperature,relative_humidity_2m,is_day,weather_code,"
                + "wind_speed_10m,wind_direction_10m,precipitation"
                + "&hourly=temperature_2m,weather_code,precipitation_probability,is_day"
                + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,"
                + "sunrise,sunset,uv_index_max,wind_speed_10m_max"
                + "&timezone=auto&forecast_days=7&forecast_hours=24&timeformat=unixtime";
    }

    /**
     * Con una ciudad Open-Meteo devuelve un objeto; con varias, un arreglo en el mismo orden.
     * Los valores que falten quedan en NaN / -1: una ciudad con datos incompletos no tumba a las demás
     * (la pantalla pone "–" y OpenMeteo.armar decide qué se entrega a la app original).
     */
    static Pronostico[] parsear(String json, int n) throws JSONException {
        String s = json.trim();
        JSONArray arr;
        if (s.startsWith("[")) arr = new JSONArray(s);
        else { arr = new JSONArray(); arr.put(new JSONObject(s)); }
        if (arr.length() != n) throw new JSONException("se esperaban " + n + " ciudades y llegaron " + arr.length());
        Pronostico[] r = new Pronostico[n];
        for (int i = 0; i < n; i++) {
            try {
                r[i] = uno(arr.getJSONObject(i));
            } catch (JSONException e) {
                if (i == 0) throw e;            // sin la casa no sirve la respuesta
                r[i] = null;                    // otra ciudad incompleta: su página dice "sin datos"
                android.util.Log.w(Receptor.TAG, "ciudad " + i + " sin datos utilizables: " + e.getMessage());
            }
        }
        return r;
    }

    private static Pronostico uno(JSONObject o) throws JSONException {
        Pronostico p = new Pronostico();
        p.lat = o.optDouble("latitude", Double.NaN);
        p.lon = o.optDouble("longitude", Double.NaN);
        p.utcOffset = o.optInt("utc_offset_seconds", 0);
        JSONObject c = o.getJSONObject("current");
        p.hora = c.getLong("time");
        p.temp = num(c, "temperature_2m");
        p.aparente = num(c, "apparent_temperature");
        p.humedad = c.optInt("relative_humidity_2m", -1);
        p.dia = c.optInt("is_day", 1) == 1;
        p.codigo = c.optInt("weather_code", -1);
        p.viento = num(c, "wind_speed_10m");
        p.vientoDir = c.optInt("wind_direction_10m", -1);
        p.precipitacion = num(c, "precipitation");

        JSONObject h = o.getJSONObject("hourly");
        JSONArray ht = h.getJSONArray("time");
        int nh = ht.length();
        p.hTiempo = new long[nh]; p.hTemp = new double[nh]; p.hCodigo = new int[nh]; p.hProb = new int[nh];
        p.hDia = new boolean[nh];
        JSONArray a1 = h.optJSONArray("temperature_2m"), a2 = h.optJSONArray("weather_code"),
                a3 = h.optJSONArray("precipitation_probability"), a4 = h.optJSONArray("is_day");
        for (int i = 0; i < nh; i++) {
            p.hTiempo[i] = ht.getLong(i);
            p.hTemp[i] = val(a1, i);
            p.hCodigo[i] = a2 == null ? -1 : a2.optInt(i, -1);
            p.hProb[i] = (a3 == null || a3.isNull(i)) ? -1 : a3.optInt(i, -1);
            p.hDia[i] = a4 == null || a4.optInt(i, 1) == 1;
        }

        JSONObject d = o.getJSONObject("daily");
        JSONArray dt = d.getJSONArray("time");
        int nd = dt.length();
        p.dTiempo = new long[nd]; p.dSalida = new long[nd]; p.dPuesta = new long[nd];
        p.dCodigo = new int[nd]; p.dProb = new int[nd];
        p.dMax = new double[nd]; p.dMin = new double[nd]; p.dUv = new double[nd]; p.dVientoMax = new double[nd];
        JSONArray b1 = d.optJSONArray("weather_code"), b2 = d.optJSONArray("temperature_2m_max"),
                b3 = d.optJSONArray("temperature_2m_min"), b4 = d.optJSONArray("precipitation_probability_max"),
                b5 = d.optJSONArray("sunrise"), b6 = d.optJSONArray("sunset"), b7 = d.optJSONArray("uv_index_max"),
                b8 = d.optJSONArray("wind_speed_10m_max");
        for (int i = 0; i < nd; i++) {
            p.dTiempo[i] = dt.getLong(i);
            p.dCodigo[i] = b1 == null ? -1 : b1.optInt(i, -1);
            p.dMax[i] = val(b2, i);
            p.dMin[i] = val(b3, i);
            p.dProb[i] = (b4 == null || b4.isNull(i)) ? -1 : b4.optInt(i, -1);
            p.dSalida[i] = (b5 == null || b5.isNull(i)) ? 0 : b5.optLong(i, 0);
            p.dPuesta[i] = (b6 == null || b6.isNull(i)) ? 0 : b6.optLong(i, 0);
            p.dUv[i] = (b7 == null || b7.isNull(i)) ? Double.NaN : b7.optDouble(i, Double.NaN);
            p.dVientoMax[i] = (b8 == null || b8.isNull(i)) ? Double.NaN : b8.optDouble(i, Double.NaN);
        }
        if (nd < 4) throw new JSONException("menos de 4 días");
        return p;
    }

    private static double num(JSONObject o, String k) {
        return o.isNull(k) ? Double.NaN : o.optDouble(k, Double.NaN);
    }

    private static double val(JSONArray a, int i) {
        return (a == null || a.isNull(i)) ? Double.NaN : a.optDouble(i, Double.NaN);
    }

    /** ¿La caché es de estas ciudades, en este orden? (por si cambia la lista entre versiones) */
    static boolean coincide(Ciudad[] c, Pronostico[] p) {
        if (p == null || c == null || p.length != c.length) return false;
        for (int i = 0; i < c.length; i++) {
            if (p[i] == null) { if (i == 0) return false; continue; }
            if (Double.isNaN(p[i].lat) || Double.isNaN(p[i].lon) || Math.abs(p[i].lat - c[i].lat) > 0.25 || Math.abs(p[i].lon - c[i].lon) > 0.25)
                return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ caché

    /** false si no se pudo escribir (la pantalla se quedaría con datos viejos). */
    static boolean guardar(Context ctx, String json) {
        FileOutputStream f = null;
        try {
            f = ctx.openFileOutput(ARCHIVO + ".tmp", Context.MODE_PRIVATE);
            f.write(json.getBytes("UTF-8"));
            f.close();
            f = null;
            if (!ctx.getFileStreamPath(ARCHIVO + ".tmp").renameTo(ctx.getFileStreamPath(ARCHIVO))) {
                throw new IOException("rename");
            }
            return true;
        } catch (IOException e) {
            android.util.Log.w(Receptor.TAG, "no se guardó la caché: " + e);
            return false;
        } finally {
            if (f != null) try { f.close(); } catch (IOException e) { /* nada */ }
        }
    }

    /** null si no hay caché, no se puede leer o es de otras ciudades. */
    static Pronostico[] cargar(Context ctx, Ciudad[] ciudades) {
        FileInputStream f = null;
        try {
            f = ctx.openFileInput(ARCHIVO);
            ByteArrayOutputStream out = new ByteArrayOutputStream(8192);
            byte[] buf = new byte[4096];
            int k;
            while ((k = f.read(buf)) > 0) out.write(buf, 0, k);
            Pronostico[] p = parsear(new String(out.toByteArray(), "UTF-8"), ciudades.length);
            return coincide(ciudades, p) ? p : null;
        } catch (Exception e) {
            return null;
        } finally {
            if (f != null) try { f.close(); } catch (IOException e) { /* nada */ }
        }
    }
}
