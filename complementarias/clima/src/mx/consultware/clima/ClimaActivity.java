package mx.consultware.clima;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;

import java.io.File;

/**
 * Pantalla de clima propia (Pantalla). Lee la caché que deja ServicioClima; mientras está visible revisa
 * cada segundo si hay datos nuevos o si cambió el estado del alimentador, y repinta cada minuto.
 * La caché solo se vuelve a leer cuando cambia el archivo (leer y parsear en el i.MX233 no es gratis).
 */
public class ClimaActivity extends Activity implements Pantalla.Oyente {

    private Pantalla pantalla;
    private final Handler h = new Handler();
    private long mtime = -1, minuto = -1;
    private boolean hayDatos;

    private final Runnable revisar = new Runnable() {
        public void run() {
            refrescar();
            h.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        pantalla = new Pantalla(this, this);
        setContentView(pantalla);
        irA(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        irA(i);
    }

    /** Pruebas: am start --ei ciudad N --ei pagina M, o --ez galeria true. */
    private void irA(Intent i) {
        if (i == null) return;
        pantalla.galeria(i.getBooleanExtra("galeria", false));
        if (i.getBooleanExtra("avisos", false)) Avisos.programar(this);           // pruebas
        if (i.getBooleanExtra("aviso_prueba", false)) {                          // pruebas: alerta inventada
            long t = System.currentTimeMillis() / 1000;
            Avisos.Evento ll = new Avisos.Evento(true, t, t + 3 * 3600);
            ll.prob = 70; ll.codigo = 63;
            Avisos.Evento fr = new Avisos.Evento(false, t, t + 5 * 3600);
            fr.tmin = 8; fr.tminHora = t + 2 * 3600;
            AvisoActivity.mostrar(this, Estado.CIUDADES[0].nombre, -21600,
                    i.getBooleanExtra("prueba_lluvia", true) ? ll : null, i.getBooleanExtra("prueba_frio", true) ? fr : null);
        }
        if (i.hasExtra("ciudad") || i.hasExtra("pagina")) {
            refrescar();
            pantalla.ir(i.getIntExtra("ciudad", -1), i.getIntExtra("pagina", -1));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refrescar();
        ciudadVista(pantalla.ciudadVisible());   // al abrir también cuenta como vista
        h.postDelayed(revisar, 1000);
        // Las alarmas se pierden si el sistema detiene la app: al abrirla se vuelven a programar (usa la caché).
        try { Avisos.programar(this); } catch (RuntimeException e) { android.util.Log.e(Receptor.TAG, "avisos", e); }
        // Al abrir: si el dato es viejo o la caché falta / es de otras ciudades, pedir uno nuevo. Como lo pidió
        // el usuario, un fallo por falta de red no alarga la pausa de las actualizaciones automáticas.
        if (!ServicioClima.corriendo() && Estado.tocaAlAbrir(this, System.currentTimeMillis(), !hayDatos)) {
            ServicioClima.iniciar(this, true);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(revisar);
        pantalla.pausar();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        h.removeCallbacks(revisar);
        if (pantalla != null) pantalla.soltarBitmaps();
    }

    /**
     * Guarda la ciudad visible en "vista.xml" legible por otras apps: la carátula Panel
     * (mx.consultware.caratulas) la lee y muestra la temperatura de esa ciudad desde el provider del clima;
     * la carátula Franjas también usa las coordenadas.
     */
    public void ciudadVista(int ciudad) {
        if (ciudad < 0 || ciudad >= Estado.CIUDADES.length) return;
        Datos.Ciudad cd = Estado.CIUDADES[ciudad];
        String etiqueta = cd.etiqueta();
        SharedPreferences sp = getSharedPreferences("vista", MODE_WORLD_READABLE);
        // commit() en 1.6 escribe en el hilo de la UI: solo si cambio (o si falta la latitud de versiones viejas)
        if (etiqueta.equals(sp.getString("ciudad", null)) && sp.contains("lat")) return;
        // las coordenadas son para la carátula Franjas (salida y puesta del sol)
        sp.edit().putString("ciudad", etiqueta).putFloat("lat", (float) cd.lat).putFloat("lon", (float) cd.lon).commit();
    }

    public void actualizar() {
        if (!ServicioClima.corriendo()) ServicioClima.iniciar(this, true);
        refrescar();
    }

    private void refrescar() {
        File f = getFileStreamPath(Datos.ARCHIVO);
        long m = f.exists() ? f.lastModified() : 0;
        long min = System.currentTimeMillis() / 60000;
        if (m != mtime) {
            mtime = m;
            Datos.Pronostico[] p = m == 0 ? null : Datos.cargar(this, Estado.CIUDADES);
            hayDatos = p != null;
            pantalla.datos(Estado.CIUDADES, p, m);
            minuto = min;
        } else if (min != minuto) {
            minuto = min;
            pantalla.olvidar();     // "hace N min", la hora y la posición del sol cambian
        }
        pantalla.estado(ServicioClima.corriendo(), Estado.prefs(this).getString(Estado.K_ERROR, ""));
    }
}
