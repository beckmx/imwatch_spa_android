package mx.consultware.clima;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Baja el clima de Open-Meteo por HTTP simple (el reloj solo habla TLS 1.0) y arma el appData que
 * entiende la app de clima original (AppDataWeather, parseado con Gson 1.x). Es un port de
 * complementarias/nube/datos.py (clima, validar_clima) con dos mejoras:
 * - el pronóstico son los 3 días SIGUIENTES (hoy ya sale arriba como "Hoy");
 * - llovizna = lluvia y tormenta con granizo = tormenta eléctrica (antes salían como "Neblina"/"Tormenta").
 * Regla de oro: la app original borra su base ANTES de parsear, así que solo se entrega un JSON validado.
 */
final class OpenMeteo {

    /** Lo que el reloj enseña en pantalla, para el resumen de ClimaActivity. */
    static final class Resultado {
        String json, resumen;
        String omitidas = "";   // ciudades que no se entregaron, para el aviso
        int ciudades;       // cuántas se entregaron (las que no traen datos completos se omiten, salvo la casa)
    }

    private static final int CONECTAR_MS = 6000, LEER_MS = 8000;

    private OpenMeteo() {}

    /** Arma el appData de la app original con lo que ya bajó Datos (una sola petición para todas las ciudades). */
    static Resultado armar(Datos.Ciudad[] ciudades, Datos.Pronostico[] p) throws JSONException, ReglaRota {
        if (ciudades == null || ciudades.length == 0 || p == null || p.length != ciudades.length)
            throw new ReglaRota("sin ciudades");
        JSONArray locs = new JSONArray();
        StringBuilder omitidas = new StringBuilder();
        for (int i = 0; i < ciudades.length; i++) {
            try {
                if (p[i] == null) throw new ReglaRota("Open-Meteo no mandó sus datos");
                locs.put(ubicacion(ciudades[i], p[i], i == 0));
            } catch (ReglaRota e) {
                if (i == 0) throw e;                    // sin la casa no se entrega nada
                android.util.Log.w(Receptor.TAG, ciudades[i].nombre + " se omite en la app original: " + e.getMessage());
                omitidas.append(omitidas.length() > 0 ? ", " : "").append(ciudades[i].nombre);
            }
        }
        JSONObject d = new JSONObject();
        d.put("errorCode", "SUCCESS"); // Gson hace Enum.valueOf: tiene que ser el NOMBRE, no 0
        d.put("locations", locs);
        validar(d);
        JSONObject c = locs.getJSONObject(0).getJSONArray("conditions").getJSONObject(0);
        Resultado r = new Resultado();
        r.json = d.toString();
        r.ciudades = locs.length();
        r.omitidas = omitidas.toString();
        r.resumen = ciudades[0].etiqueta() + "  " + c.getString("tempCurrent")
                + "  (máx " + c.getString("tempMax") + ", mín " + c.getString("tempMin") + ")";
        return r;
    }

    private static JSONObject ubicacion(Datos.Ciudad u, Datos.Pronostico p, boolean casa)
            throws JSONException, ReglaRota {
        if (p.dTiempo.length < 4) throw new ReglaRota("Open-Meteo mandó menos de 4 días");
        // Sin código de clima no se inventa "nublado": mejor no entregar (la casa conserva sus datos).
        if (p.codigo < 0) throw new ReglaRota("falta el clima actual");
        for (int k = 1; k <= 3; k++) if (p.dCodigo[k] < 0) throw new ReglaRota("falta el clima del día " + k);
        // La hora la da el servidor, no el reloj del i'm Watch (si se reinició podría estar en 1970).
        long ahora = p.hora * 1000L;
        JSONArray conds = new JSONArray();
        JSONObject actual = new JSONObject();
        actual.put("date", Long.toString(ahora));
        actual.put("tempCurrent", temp(p.temp));
        actual.put("tempMax", temp(p.dMax[0]));
        actual.put("tempMin", temp(p.dMin[0]));
        actual.put("weatherId", weatherId(p.codigo, -1));
        conds.put(actual);
        for (int k = 1; k <= 3; k++) {
            // La app original saca el nombre del día con la zona horaria DEL RELOJ: se usa la fecha local de la
            // ubicación (daily.time + utc_offset) y el mediodía de esa fecha en la zona del reloj.
            long mediodia = mediodiaEnZonaDelReloj(p.dTiempo[k] + p.utcOffset);
            JSONObject c = new JSONObject();
            c.put("date", Long.toString(Math.max(mediodia, ahora + k)));
            c.put("tempMax", temp(p.dMax[k]));
            c.put("tempMin", temp(p.dMin[k]));
            c.put("weatherId", weatherId(p.dCodigo[k], p.dProb[k]));
            conds.put(c);
        }
        JSONObject l = new JSONObject();
        l.put("location", u.etiqueta());
        l.put("isHomeLocation", casa);
        l.put("isError", false);
        l.put("conditions", conds);
        return l;
    }

    /** segLocal = segundos desde 1970 en hora local de la ubicación (medianoche de su día). */
    static long mediodiaEnZonaDelReloj(long segLocal) {
        java.util.Calendar utc = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
        long dias = segLocal >= 0 ? segLocal / 86400 : (segLocal - 86399) / 86400;
        utc.setTimeInMillis(dias * 86400000L);
        java.util.Calendar loc = java.util.Calendar.getInstance(); // zona por defecto del reloj
        loc.clear();
        loc.set(utc.get(java.util.Calendar.YEAR), utc.get(java.util.Calendar.MONTH),
                utc.get(java.util.Calendar.DAY_OF_MONTH), 12, 0, 0);
        return loc.getTimeInMillis();
    }

    /** "26 °C": la app y el launcher quitan los 3 bytes previos a la letra; "26°C" saldría "2°C". */
    static String temp(double v) throws ReglaRota {
        if (Double.isNaN(v) || Double.isInfinite(v)) throw new ReglaRota("temperatura inválida");
        return Long.toString((long) Math.floor(v + 0.5)) + " °C";
    }

    /**
     * WMO -> ids de la app original (0..12). 0 lluvia probable, 1 nieve probable, 2 tormenta probable,
     * 3 nublado, 4 niebla, 5 neblina, 6 medio nublado, 7 lluvia, 8 aguanieve, 9 nieve, 10 tormenta,
     * 11 soleado, 12 tormenta eléctrica. No hay iconos de noche.
     */
    static int weatherId(int wmo, int prob) {
        int w;
        switch (wmo) {
            case 0: case 1: w = 11; break;
            case 2: w = 6; break;
            case 3: w = 3; break;
            case 45: case 48: w = 4; break;
            case 51: case 53: case 55: case 61: case 63: case 65: case 80: case 81: case 82: w = 7; break;
            case 56: case 57: case 66: case 67: w = 8; break;
            case 71: case 73: case 75: case 77: case 85: case 86: w = 9; break;
            case 95: case 96: case 99: w = 12; break;
            default: return 3;
        }
        if (prob >= 0 && prob < 50) {
            if (w == 7) return 0;
            if (w == 9) return 1;
            if (w == 12) return 2;
        }
        return w;
    }

    /**
     * En Android 1.6 setConnectTimeout no cubre el DNS y el resolver puede tardar 20 s o más: se resuelve
     * antes en un hilo aparte con plazo. Lo resuelto queda en la caché de InetAddress para la conexión.
     */
    static void resolver(final String host, long plazoMs) throws IOException {
        final Object[] r = new Object[1];
        Thread t = new Thread(new Runnable() {
            public void run() {
                try { java.net.InetAddress.getByName(host); r[0] = Boolean.TRUE; }
                catch (Exception e) { r[0] = e; }
            }
        }, "dns");
        t.setDaemon(true);
        t.start();
        try { t.join(plazoMs); } catch (InterruptedException e) { throw new IOException("interrumpido"); }
        if (r[0] == Boolean.TRUE) return;
        if (r[0] instanceof Exception) throw new IOException("DNS: " + r[0]);
        throw new IOException("DNS sin respuesta en " + plazoMs + " ms");
    }

    static String bajar(String url) throws IOException {
        resolver(new URL(url).getHost(), 5000);
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(CONECTAR_MS);
        c.setReadTimeout(LEER_MS);
        c.setRequestProperty("Connection", "close");
        c.setRequestProperty("Accept-Encoding", "identity");
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);
            InputStream in = c.getInputStream();
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream(4096);
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    if (out.size() > 256 * 1024) throw new IOException("respuesta demasiado grande");
                }
                return new String(out.toByteArray(), "UTF-8");
            } finally {
                in.close();
            }
        } finally {
            c.disconnect();
        }
    }

    static final class ReglaRota extends Exception {
        ReglaRota(String m) { super(m); }
    }

    private static void exigir(boolean ok, String m) throws ReglaRota {
        if (!ok) throw new ReglaRota(m);
    }

    /** Reglas de WeatherView (launcher) y WeatherActivity; si una falla, no se entrega nada. */
    static void validar(JSONObject d) throws JSONException, ReglaRota {
        exigir("SUCCESS".equals(d.optString("errorCode")), "errorCode distinto de SUCCESS");
        JSONArray L = d.getJSONArray("locations");
        exigir(L.length() > 0 && L.getJSONObject(0).optBoolean("isHomeLocation"), "la casa debe ir primero");
        int casas = 0;
        java.util.HashSet<String> nombres = new java.util.HashSet<String>();
        for (int i = 0; i < L.length(); i++) {
            JSONObject l = L.getJSONObject(i);
            String nombre = l.getString("location");
            if (l.optBoolean("isHomeLocation")) casas++;
            exigir(nombres.add(nombre.toLowerCase()), "ubicación repetida: " + nombre);
            exigir(!l.optBoolean("isError", true), nombre + ": isError debe ser false");
            int coma = nombre.indexOf(',');
            exigir(coma > 0 && nombre.substring(coma + 1).trim().length() > 0, nombre + ": falta 'Ciudad, País'");
            JSONArray cs = l.getJSONArray("conditions");
            exigir(cs.length() == 4 && cs.getJSONObject(0).has("tempCurrent"), nombre + ": se esperan actual + 3 días");
            long primera = 0;
            for (int k = 0; k < cs.length(); k++) {
                JSONObject c = cs.getJSONObject(k);
                exigir(k == 0 || !c.has("tempCurrent"), nombre + ": tempCurrent solo en la actual");
                String fecha = c.getString("date");
                exigir(fecha.length() == 13 && soloDigitos(fecha), nombre + ": date debe ser texto de 13 dígitos");
                long f = Long.parseLong(fecha);
                if (k == 0) primera = f; else exigir(primera < f, nombre + ": la actual debe tener la fecha menor");
                int w = c.getInt("weatherId");
                exigir(w >= 0 && w <= 12, nombre + ": weatherId fuera de 0..12");
                String[] claves = {"tempCurrent", "tempMax", "tempMin"};
                for (int j = 0; j < claves.length; j++) {
                    if (c.has(claves[j])) exigir(tempValida(c.getString(claves[j])), nombre + ": temperatura mala");
                }
            }
        }
        exigir(casas == 1, "debe haber exactamente una casa");
    }

    private static boolean soloDigitos(String s) {
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) < '0' || s.charAt(i) > '9') return false;
        return true;
    }

    static boolean tempValida(String s) {
        try {
            byte[] b = s.getBytes("UTF-8");
            int n = b.length;
            return n >= 5 && b[n - 4] == ' ' && b[n - 3] == (byte) 0xC2 && b[n - 2] == (byte) 0xB0
                    && (b[n - 1] == 'C' || b[n - 1] == 'F');
        } catch (java.io.UnsupportedEncodingException e) {
            return false;
        }
    }
}
