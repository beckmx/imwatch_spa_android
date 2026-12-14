package mx.consultware.clima;

import android.content.Context;
import android.content.SharedPreferences;

/** Configuración y último resultado, en SharedPreferences "clima". */
final class Estado {

    /**
     * Casa primero (es la que sale en el launcher). Se bajan todas en una sola petición; se ven con swipe
     * lateral en la pantalla propia y en la app original. Nombres únicos.
     */
    static final Datos.Ciudad[] CIUDADES = {
            new Datos.Ciudad("Monterrey", "Nuevo León", "México", 25.67, -100.31),
            new Datos.Ciudad("San Luis Potosí", "San Luis Potosí", "México", 22.15, -100.98),
            new Datos.Ciudad("Morelia", "Michoacán", "México", 19.70, -101.19),
    };

    /** Entre actualizaciones automáticas. La manual (botón) no espera. */
    static final long INTERVALO_MS = 20L * 60 * 1000;
    /** Pausa tras fallos seguidos: 2, 4, 8 … hasta 60 min (iws reconecta el PAN cada 10 s con pantalla encendida). */
    static final long PAUSA_BASE_MS = 2L * 60 * 1000, PAUSA_MAX_MS = 60L * 60 * 1000;
    /** Con estos fallos seguidos o menos, el aviso de imagent (red ya lista) no respeta la pausa. */
    static final int FALLOS_SIN_PAUSA_IMAGENT = 2;

    private static final String PREFS = "clima";
    static final String K_OK = "ultimo_ok", K_INTENTO = "ultimo_intento", K_RESUMEN = "resumen",
            K_ERROR = "error", K_OK_N = "ok_total", K_FALLO_N = "fallo_total", K_SEGUIDOS = "fallos_seguidos";

    private Estado() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static long pausa(int seguidos) {
        if (seguidos <= 0) return 0;
        long p = PAUSA_BASE_MS;
        for (int i = 1; i < seguidos && p < PAUSA_MAX_MS; i++) p *= 2;
        return Math.min(p, PAUSA_MAX_MS);
    }

    /** ¿Toca actualizar por un evento automático? deImagent = SYNC_STATE_CHANGED active=true (red ya con IP). */
    static boolean toca(Context c, long ahora, boolean deImagent) {
        SharedPreferences p = prefs(c);
        long ok = p.getLong(K_OK, 0), intento = p.getLong(K_INTENTO, 0);
        int seguidos = p.getInt(K_SEGUIDOS, 0);
        // Si el reloj del i'm Watch saltó hacia atrás (NTP), se corrigen los valores y siguen las reglas normales.
        if (ok > ahora || intento > ahora) {
            if (ok > ahora) ok = 0;
            if (intento > ahora) intento = 0;
            p.edit().putLong(K_OK, ok).putLong(K_INTENTO, intento).commit();
        }
        if (ahora - ok < INTERVALO_MS) return false;
        long espera = (deImagent && seguidos <= FALLOS_SIN_PAUSA_IMAGENT) ? 0 : pausa(seguidos);
        return ahora - intento >= espera;
    }

    static void intento(Context c, long ahora) {
        prefs(c).edit().putLong(K_INTENTO, ahora).commit();
    }

    /** Datos nuevos guardados. aviso = problema no fatal (la app original no se actualizó), o "". */
    static void exito(Context c, long ahora, String resumen, String aviso) {
        SharedPreferences p = prefs(c);
        p.edit().putLong(K_OK, ahora).putString(K_RESUMEN, resumen).putString(K_ERROR, aviso)
                .putInt(K_SEGUIDOS, 0).putInt(K_OK_N, p.getInt(K_OK_N, 0) + 1).commit();
    }

    /** Al abrir la pantalla: reintentar como mucho cada PAUSA_BASE_MS, sin contar como fallo automático. */
    static boolean tocaAlAbrir(Context c, long ahora, boolean sinCache) {
        SharedPreferences p = prefs(c);
        long ok = p.getLong(K_OK, 0), intento = p.getLong(K_INTENTO, 0);
        if (ok > ahora) ok = 0;
        if (intento > ahora) intento = 0;
        if (!sinCache && ahora - ok < INTERVALO_MS) return false;
        return ahora - intento >= PAUSA_BASE_MS;
    }

    /**
     * permanente = no tiene caso reintentar pronto (sin app de clima, datos inválidos): pausa máxima.
     * contar = false para intentos que pidió el usuario (abrir, botón): no alargan la pausa de los automáticos.
     */
    static void fallo(Context c, String error, boolean permanente, boolean contar) {
        SharedPreferences p = prefs(c);
        if (!contar && !permanente) {
            p.edit().putString(K_ERROR, error).putInt(K_FALLO_N, p.getInt(K_FALLO_N, 0) + 1).commit();
            return;
        }
        int seguidos = p.getInt(K_SEGUIDOS, 0) + 1;
        if (permanente) seguidos = Math.max(seguidos, 7); // 2·2^6 min > 60 min
        p.edit().putString(K_ERROR, error).putInt(K_SEGUIDOS, seguidos)
                .putInt(K_FALLO_N, p.getInt(K_FALLO_N, 0) + 1).commit();
    }
}
