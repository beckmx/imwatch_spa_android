package mx.consultware.clima;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

import java.util.ArrayList;

/**
 * Avisos de lluvia y de frío (≤ 10°) para la casa, con el pronóstico por hora guardado en la caché:
 * no hace falta internet a la hora del aviso. Un "episodio" es una racha de horas seguidas con la condición;
 * se avisa una vez, al empezar. Se recalcula todo cada vez (después de cada descarga, al sonar la alarma,
 * al reiniciar y al cambiar la hora), así que la alarma programada siempre corresponde al pronóstico vigente.
 */
final class Avisos {

    static final int FRIO_MAX = 10;               // °C, redondeado como se ve en pantalla
    static final int PROB_LLUVIA = 60;            // % por hora que cuenta como lluvia aunque el código no lo sea
    static final int SILENCIO_DESDE = 22, SILENCIO_HASTA = 7;  // hora local de la ciudad: los avisos esperan a las 7
    static final long SEPARACION = 3 * 3600;      // s: un episodio que empieza a menos de esto del anterior es el mismo
    static final String ACCION = "mx.consultware.clima.AVISO";
    /** Hasta cuándo dura el último episodio avisado de cada tipo (s epoch); se alarga si el pronóstico lo alarga. */
    static final String K_LLUVIA = "aviso_lluvia_hasta", K_FRIO = "aviso_frio_hasta", K_PROXIMO = "aviso_proximo";

    /** Un aviso a mostrar: lo que pasa, desde cuándo y el dato que importa. */
    static final class Evento {
        final boolean lluvia;      // si no, frío
        final long inicio, fin;    // s epoch: cuándo empieza y cuándo termina el episodio
        boolean abierto;           // sigue hasta el final del pronóstico (no se sabe cuándo termina)
        boolean dia = true;        // si al empezar es de día (para el icono)
        long cuando;               // s epoch: cuándo avisar (inicio, o ahora si ya empezó, o las 7)
        int prob = -1, codigo = -1;
        double tmin = Double.NaN;
        long tminHora;
        Evento(boolean lluvia, long inicio, long fin) { this.lluvia = lluvia; this.inicio = inicio; this.fin = fin; }
    }

    private Avisos() {}

    static boolean llueve(Datos.Pronostico p, int i) {
        int c = p.hCodigo[i];
        boolean codigo = (c >= 51 && c <= 67) || (c >= 71 && c <= 86) || c >= 95;
        return codigo || p.hProb[i] >= PROB_LLUVIA;
    }

    static boolean frio(Datos.Pronostico p, int i) {
        double t = p.hTemp[i];
        return !Double.isNaN(t) && Math.floor(t + 0.5) <= FRIO_MAX;
    }

    /**
     * Episodios por avisar, de los dos tipos, con su hora de aviso ya ajustada al silencio nocturno.
     * - Lluvia: en Open-Meteo la lluvia (y su probabilidad) de la hora HH es la de la hora ANTERIOR, así que un
     *   episodio con horas marcadas 15..17 va de 14:00 a 17:00. La temperatura sí es la de ese instante.
     * - La caché empieza en la hora de la descarga: un episodio en curso aparece "empezando" en cada descarga.
     *   Por eso se recuerda hasta cuándo dura lo ya avisado (hasta[0] lluvia, hasta[1] frío): lo que empiece
     *   antes de hasta + SEPARACION es el mismo episodio, no se avisa y alarga hasta (se modifica aquí).
     * - Se omiten los que acaban antes de poder avisarse (por ejemplo, todo de noche).
     * Función pura salvo hasta[]: se prueba en la Mac.
     */
    static ArrayList<Evento> calcular(Datos.Pronostico p, long ahora, long[] hasta, int offset) {
        ArrayList<Evento> r = new ArrayList<Evento>();
        if (p == null || p.hTiempo == null) return r;
        for (int tipo = 0; tipo < 2; tipo++) {
            boolean esLluvia = tipo == 0;
            int n = p.hTiempo.length;
            int i = 0;
            while (i < n) {
                if (!(esLluvia ? llueve(p, i) : frio(p, i))) { i++; continue; }
                int a = i;
                while (i < n && (esLluvia ? llueve(p, i) : frio(p, i))) i++;
                long inicio = esLluvia ? p.hTiempo[a] - 3600 : p.hTiempo[a];
                long fin = esLluvia ? p.hTiempo[i - 1] : p.hTiempo[i - 1] + 3600;
                if (fin <= ahora) continue;                              // ya pasó
                if (hasta[tipo] > 0 && inicio <= hasta[tipo] + SEPARACION) {
                    if (fin > hasta[tipo]) hasta[tipo] = fin;            // el mismo episodio, más largo
                    continue;
                }
                long cuando = fueraDeSilencio(Math.max(inicio, ahora), offset);
                if (cuando >= fin) continue;                             // todo el episodio cae en la noche
                Evento e = new Evento(esLluvia, inicio, fin);
                e.abierto = i == n;
                e.cuando = cuando;
                e.codigo = p.hCodigo[a];
                e.dia = p.hDia[a];
                for (int k = a; k < i; k++) {
                    if (p.hProb[k] > e.prob) e.prob = p.hProb[k];
                    // la mínima que falta por venir (desde la hora del aviso), no una que ya pasó
                    if (p.hTiempo[k] + 3600 <= cuando || Double.isNaN(p.hTemp[k])) continue;
                    if (Double.isNaN(e.tmin) || p.hTemp[k] < e.tmin) { e.tmin = p.hTemp[k]; e.tminHora = p.hTiempo[k]; }
                }
                r.add(e);
            }
        }
        return r;
    }

    /** Si t cae entre las 22:00 y las 7:00 locales de la ciudad (utc_offset), la siguiente 7:00; si no, t. */
    static long fueraDeSilencio(long t, int offset) {
        long local = t + offset;
        long dia = local >= 0 ? local / 86400 : (local - 86399) / 86400;
        long h = (local - dia * 86400) / 3600;
        if (h >= SILENCIO_HASTA && h < SILENCIO_DESDE) return t;
        if (h >= SILENCIO_DESDE) dia++;
        return dia * 86400 + SILENCIO_HASTA * 3600L - offset;
    }

    // ------------------------------------------------------------------ Android

    private static PendingIntent pendiente(Context ctx) {
        Intent i = new Intent(ctx, AvisoReceptor.class).setAction(ACCION);
        return PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static Datos.Pronostico casa(Context ctx) {
        Datos.Pronostico[] p = Datos.cargar(ctx, Estado.CIUDADES);
        return p == null ? null : p[0];
    }

    private static long[] hasta(SharedPreferences sp) {
        return new long[]{sp.getLong(K_LLUVIA, 0), sp.getLong(K_FRIO, 0)};
    }

    private static void guardarHasta(SharedPreferences sp, long[] antes, long[] h) {
        if (antes[0] != h[0] || antes[1] != h[1]) sp.edit().putLong(K_LLUVIA, h[0]).putLong(K_FRIO, h[1]).commit();
    }

    /** Recalcula y deja programada la alarma del siguiente aviso (o ninguna). Barato: usa la caché. */
    static void programar(Context ctx) {
        programar(ctx, casa(ctx));
    }

    private static void programar(Context ctx, Datos.Pronostico p) {
        SharedPreferences sp = Estado.prefs(ctx);
        long ahora = System.currentTimeMillis() / 1000;
        long[] antes = hasta(sp), h = hasta(sp);
        ArrayList<Evento> ev = calcular(p, ahora, h, p == null ? 0 : p.utcOffset);
        guardarHasta(sp, antes, h);
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = pendiente(ctx);
        long proximo = 0;
        for (int i = 0; i < ev.size(); i++) {
            long c = ev.get(i).cuando;
            if (proximo == 0 || c < proximo) proximo = c;
        }
        if (proximo == 0) {
            am.cancel(pi);
            sp.edit().putLong(K_PROXIMO, 0).commit();
            Log.i(Receptor.TAG, "avisos: nada programado");
            return;
        }
        am.set(AlarmManager.RTC_WAKEUP, proximo * 1000L, pi);
        sp.edit().putLong(K_PROXIMO, proximo).commit();
        Log.i(Receptor.TAG, "avisos: próximo a las " + new java.util.Date(proximo * 1000L));
    }

    /** Sonó la alarma: avisa lo que toca ahora (según la caché de este momento) y programa lo siguiente. */
    static void sonar(Context ctx) {
        SharedPreferences sp = Estado.prefs(ctx);
        long ahora = System.currentTimeMillis() / 1000;
        Datos.Pronostico p = casa(ctx);
        long[] antes = hasta(sp), h = hasta(sp);
        ArrayList<Evento> ev = calcular(p, ahora, h, p == null ? 0 : p.utcOffset);
        Evento lluvia = null, frio = null;
        for (int i = 0; i < ev.size(); i++) {
            Evento e = ev.get(i);
            if (e.cuando > ahora + 60) continue;                 // todavía no
            if (e.lluvia && lluvia == null) lluvia = e;
            if (!e.lluvia && frio == null) frio = e;
        }
        if (lluvia != null) h[0] = Math.max(h[0], lluvia.fin);
        if (frio != null) h[1] = Math.max(h[1], frio.fin);
        guardarHasta(sp, antes, h);
        if (lluvia != null || frio != null) {
            AvisoActivity.mostrar(ctx, Estado.CIUDADES[0].nombre, p.utcOffset, lluvia, frio);
        }
        programar(ctx, p);
    }

    // ------------------------------------------------------------------ textos

    static String titulo(Evento lluvia, Evento frio) {
        if (lluvia != null && frio != null) return "Lluvia y frío";
        if (lluvia != null) return tipoLluvia(lluvia.codigo);
        return "Hace frío";
    }

    static String tipoLluvia(int c) {
        if (c >= 95) return "Tormenta";
        if ((c >= 71 && c <= 77) || c == 85 || c == 86) return "Nieve";
        if (c >= 51 && c <= 57) return "Llovizna";
        return "Va a llover";
    }

    static String detalleLluvia(Evento e, int off) {
        StringBuilder s = new StringBuilder();
        s.append(e.inicio <= System.currentTimeMillis() / 1000 ? "Desde las " : "A partir de las ")
                .append(Pantalla.hm(e.inicio, off));
        if (!e.abierto) s.append(" hasta las ").append(Pantalla.hm(e.fin, off));
        if (e.prob > 0) s.append(" · ").append(e.prob).append("%");
        return s.toString();
    }

    static String detalleFrio(Evento e, int off) {
        String min = Double.isNaN(e.tmin) ? "" : e.tminHora > e.cuando
                ? "Bajará a " + Pantalla.redondo(e.tmin) + "° a las " + Pantalla.hm(e.tminHora, off)
                : "Está a " + Pantalla.redondo(e.tmin) + "°";
        String sube = e.abierto ? "" : "sube de 10° a las " + Pantalla.hm(e.fin, off);
        return min.length() > 0 && sube.length() > 0 ? min + "; " + sube : min + sube;
    }
}
