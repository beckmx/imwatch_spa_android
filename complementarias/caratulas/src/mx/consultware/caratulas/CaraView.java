package mx.consultware.caratulas;

import android.content.Context;
import android.os.Handler;
import android.view.View;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Base de una caratula. Lleva un reloj propio con Handler y solo corre entre iniciar() y detener()
 * (onResume/onPause de la actividad). En Android 1.6, apagar la pantalla pausa la actividad, asi
 * que con la pantalla apagada no se gasta CPU.
 *
 * Cada subclase decide cada cuanto avanzar (retardo) y que region invalidar en alPaso(). Las
 * agujas lentas (hora, minuto) se guardan en campos y solo cambian con un redibujo completo:
 * asi una invalidacion parcial nunca dibuja una aguja en dos posiciones distintas.
 */
public abstract class CaraView extends View {
    protected final Calendar cal = Calendar.getInstance();
    private final Handler handler = new Handler();
    private boolean corriendo;

    private final Runnable paso = new Runnable() {
        public void run() {
            if (!corriendo) return;
            long ahora = System.currentTimeMillis();
            cal.setTimeInMillis(ahora);
            alPaso(ahora, false);
            handler.postDelayed(this, Math.max(10, retardo(ahora)));
        }
    };

    public CaraView(Context c) {
        super(c);
        setBackgroundDrawable(null);
    }

    public void iniciar() {
        if (corriendo) return;
        corriendo = true;
        handler.removeCallbacks(paso);
        long ahora = System.currentTimeMillis();
        cal.setTimeZone(TimeZone.getDefault());
        cal.setTimeInMillis(ahora);
        alPaso(ahora, true);
        invalidate();
        handler.postDelayed(paso, Math.max(10, retardo(ahora)));
    }

    public void detener() {
        corriendo = false;
        handler.removeCallbacks(paso);
    }

    /** Cambio de hora o de zona horaria: recalcula todo y redibuja completo. */
    public void horaCambiada() {
        cal.setTimeZone(TimeZone.getDefault());
        long ahora = System.currentTimeMillis();
        cal.setTimeInMillis(ahora);
        alPaso(ahora, true);
        invalidate();
        // el paso pendiente se calculo con el reloj viejo: se reprograma para seguir alineado
        if (corriendo) {
            handler.removeCallbacks(paso);
            handler.postDelayed(paso, Math.max(10, retardo(ahora)));
        }
    }

    @Override
    protected final void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (w <= 0 || h <= 0) return;
        geometria(w, h);
        // iniciar() corre en onResume, antes del primer layout: sin esto el primer cuadro
        // saldria con la hora en cero hasta el siguiente paso
        long ahora = System.currentTimeMillis();
        cal.setTimeInMillis(ahora);
        alPaso(ahora, true);
    }

    /** Arma la geometria y los Bitmap para un tamaño de pantalla. */
    protected abstract void geometria(int w, int h);

    /** Actualiza el estado con la hora actual (cal ya esta puesto) e invalida lo necesario. */
    protected abstract void alPaso(long ahora, boolean completo);

    /** Milisegundos hasta el siguiente paso. */
    protected abstract long retardo(long ahora);

    // ---------------------------------------------------------------- ayudas de dibujo

    /** Une el rectangulo (l,t,r,b) a un acumulado [4]; si esta vacio lo toma tal cual. */
    protected static void unir(float[] acc, float l, float t, float r, float b) {
        if (acc[0] > acc[2]) { acc[0] = l; acc[1] = t; acc[2] = r; acc[3] = b; return; }
        if (l < acc[0]) acc[0] = l;
        if (t < acc[1]) acc[1] = t;
        if (r > acc[2]) acc[2] = r;
        if (b > acc[3]) acc[3] = b;
    }

    protected void invalidar(float[] acc) {
        if (acc[0] > acc[2]) return;
        invalidate((int) Math.floor(acc[0]) - 1, (int) Math.floor(acc[1]) - 1,
                (int) Math.ceil(acc[2]) + 1, (int) Math.ceil(acc[3]) + 1);
    }

    protected static void vaciar(float[] acc) {
        acc[0] = 1; acc[1] = 1; acc[2] = 0; acc[3] = 0;
    }
}
