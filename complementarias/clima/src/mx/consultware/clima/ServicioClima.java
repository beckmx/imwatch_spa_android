package mx.consultware.clima;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import java.io.IOException;

/**
 * Un ciclo: bajar Open-Meteo (reintentos durante unos 20 s, porque el aviso del PAN llega antes que la IP),
 * validar, entregar a la app de clima original (hasta 3 veces) y comprobar en su provider que quedó bien.
 * Todo el ciclo cabe en PLAZO_MS; el wakelock se suelta a mano y, como red de seguridad, a los TOPE_MS.
 * El arranque y el final se hacen en el hilo principal, así no hay carreras con el wakelock ni con stopSelf.
 */
public class ServicioClima extends Service {

    private static final String TAG = Receptor.TAG;
    static final String EXTRA_MANUAL = "manual";
    private static final long PLAZO_MS = 45000, TOPE_MS = 60000;
    /** Segundos desde el inicio en que se intenta bajar el clima. */
    private static final long[] INTENTOS_DESCARGA_MS = {0, 3000, 6000, 10000, 15000, 21000};
    private static final int ENTREGAS = 3;

    private static PowerManager.WakeLock wl;
    private static Handler principal;
    private static boolean corriendo;           // solo se lee/escribe en el hilo principal
    private int ultimoStartId;

    private static final Runnable porTope = new Runnable() {
        public void run() {
            Log.w(TAG, "wakelock soltado por tope de " + TOPE_MS + " ms");
            if (wl != null && wl.isHeld()) wl.release();
        }
    };

    static boolean corriendo() { return corriendo; }

    private static Handler principal() {
        if (principal == null) principal = new Handler(Looper.getMainLooper());
        return principal;
    }

    /** Toma el wakelock sin plazo propio (en 1.6 release() no cancela el liberador de acquire(timeout)). */
    private static void tomar(Context ctx) {
        if (wl == null) {
            PowerManager pm = (PowerManager) ctx.getApplicationContext().getSystemService(Context.POWER_SERVICE);
            wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ClimaDirecto");
            wl.setReferenceCounted(false);
        }
        wl.acquire();
        principal().removeCallbacks(porTope);
        principal().postDelayed(porTope, TOPE_MS);
    }

    private static void soltar() {
        principal().removeCallbacks(porTope);
        if (wl != null && wl.isHeld()) wl.release();
    }

    /** Llamar desde el hilo principal. manual = lo pidió el usuario (botón, abrir la pantalla). */
    static void iniciar(Context ctx, boolean manual) {
        tomar(ctx); // antes de startService: al volver de onReceive el CPU puede dormirse
        ctx.startService(new Intent(ctx, ServicioClima.class).putExtra(EXTRA_MANUAL, manual));
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onStart(Intent intent, int startId) {
        ultimoStartId = startId;
        if (corriendo) return;                  // el ciclo en curso ya cubre esta petición
        corriendo = true;
        tomar(this);
        final Context ctx = getApplicationContext();
        final boolean manual = intent != null && intent.getBooleanExtra(EXTRA_MANUAL, false);
        new Thread(new Runnable() {
            public void run() {
                try {
                    ciclo(ctx, manual);
                } catch (Throwable t) {
                    Log.e(TAG, "ciclo", t);
                    Estado.fallo(ctx, t.toString(), false, !manual);
                } finally {
                    principal().post(new Runnable() {
                        public void run() {
                            corriendo = false;
                            soltar();
                            stopSelfResult(ultimoStartId); // si llegó otro start, el servicio sigue
                        }
                    });
                }
            }
        }, "clima").start();
    }

    private static void ciclo(Context ctx, boolean manual) {
        long inicio = SystemClock.elapsedRealtime();
        Estado.intento(ctx, System.currentTimeMillis());
        Datos.Ciudad[] ciudades = Estado.CIUDADES;

        // 1) Descarga (una petición para todas las ciudades) y lectura
        Datos.Pronostico[] p = null;
        String json = null, error = "";
        for (int i = 0; i < INTENTOS_DESCARGA_MS.length && p == null; i++) {
            long falta = inicio + INTENTOS_DESCARGA_MS[i] - SystemClock.elapsedRealtime();
            if (falta > 0) SystemClock.sleep(falta);
            if (SystemClock.elapsedRealtime() - inicio > PLAZO_MS - 15000) break; // dejar tiempo a la entrega
            try {
                json = OpenMeteo.bajar(Datos.url(ciudades));
                p = Datos.parsear(json, ciudades.length);
            } catch (IOException e) {
                error = "red: " + e.getMessage();   // el PAN puede no tener IP todavía: reintentar
                Log.w(TAG, "descarga " + (i + 1) + ": " + error);
            } catch (Exception e) {
                error = "respuesta inesperada: " + e;
                break;
            }
        }
        if (p == null) {
            Log.w(TAG, "no se actualizó el clima: " + error);
            Estado.fallo(ctx, error, false, !manual);
            return;
        }
        final boolean guardado = Datos.guardar(ctx, json);
        String avisoCache = guardado ? "" : "no se pudo guardar el pronóstico en el reloj; ";
        if (guardado) {
            try { Avisos.programar(ctx); } catch (RuntimeException e) { Log.e(TAG, "avisos", e); }
        }

        // 2) appData para la app original (si algo no cuadra, no se entrega: su base se conserva)
        OpenMeteo.Resultado r;
        try {
            r = OpenMeteo.armar(ciudades, p);
        } catch (Exception e) {
            terminar(ctx, guardado, manual, ciudades[0].etiqueta(), avisoCache + "app original: datos inválidos: " + e.getMessage());
            return;
        }
        if (!Empuje.disponible(ctx)) {
            terminar(ctx, guardado, manual, r.resumen, avisoCache + "no está la app de clima original");
            return;
        }

        // 3) Entrega (reintentar solo esto si algo falla)
        for (int i = 1; i <= ENTREGAS; i++) {
            long queda = PLAZO_MS - (SystemClock.elapsedRealtime() - inicio);
            if (queda < 3000) { error = "sin tiempo para entregar: " + error; break; }
            try {
                Empuje.empujar(ctx, r.json, Math.min(8000, queda));
                String mal = Empuje.revisar(ctx, r.ciudades);
                if (mal == null) {
                    terminar(ctx, guardado, manual, r.resumen, avisoCache
                            + (r.omitidas.length() > 0 ? "app original sin: " + r.omitidas : ""));
                    Log.i(TAG, "clima entregado: " + r.resumen + " (entrega " + i + ", "
                            + (SystemClock.elapsedRealtime() - inicio) + " ms)");
                    return;
                }
                error = mal;
            } catch (Exception e) {
                error = "entrega: " + e;
            }
            Log.w(TAG, "entrega " + i + " falló: " + error);
            SystemClock.sleep(1500);
        }
        Log.w(TAG, "datos nuevos en la pantalla propia, pero la app original no se actualizó: " + error);
        terminar(ctx, guardado, manual, r.resumen, avisoCache + "app original: " + error);
    }

    /** Si la caché no se guardó, la pantalla sigue vieja: no cuenta como actualización (se reintenta). */
    private static void terminar(Context ctx, boolean guardado, boolean manual, String resumen, String aviso) {
        if (aviso.endsWith("; ")) aviso = aviso.substring(0, aviso.length() - 2);
        if (guardado) Estado.exito(ctx, System.currentTimeMillis(), resumen, aviso);
        else Estado.fallo(ctx, aviso, false, !manual);
    }
}
