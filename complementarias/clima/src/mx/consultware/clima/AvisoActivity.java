package mx.consultware.clima;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.PowerManager;
import android.os.Vibrator;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;

/**
 * Alerta visible de lluvia o frío: enciende la pantalla, suena la gotita (respeta silencio y vibración del
 * reloj) y deja una notificación por si no se vio. Se cierra con un toque o sola al minuto.
 */
public class AvisoActivity extends Activity {

    static final int NOTIF = 1;
    private static final long CIERRE_MS = 60000;
    private static final String E_TITULO = "titulo", E_LINEA1 = "linea1", E_LINEA2 = "linea2",
            E_LLUVIA = "lluvia", E_FRIO = "frio", E_DIA = "dia", E_CIUDAD = "ciudad";

    private final Handler h = new Handler();
    private MediaPlayer mp;
    private final Runnable cerrar = new Runnable() {
        public void run() { finish(); }
    };

    /** Desde el receptor: notificación + pantalla encendida + esta Activity. */
    static void mostrar(Context ctx, String ciudad, int off, Avisos.Evento lluvia, Avisos.Evento frio) {
        if (lluvia == null && frio == null) return;
        String titulo = Avisos.titulo(lluvia, frio);
        String l1 = lluvia != null ? Avisos.detalleLluvia(lluvia, off) : Avisos.detalleFrio(frio, off);
        String l2 = (lluvia != null && frio != null)
                ? "Frío: " + Avisos.detalleFrio(frio, off).split(";")[0].toLowerCase() : "";
        Log.i(Receptor.TAG, "aviso: " + titulo + " · " + l1 + (l2.length() > 0 ? " · " + l2 : ""));

        Intent abrir = new Intent(ctx, ClimaActivity.class).putExtra("ciudad", 0).putExtra("pagina", 1)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Notification n = new Notification(R.drawable.ic_aviso, titulo + " en " + ciudad, System.currentTimeMillis());
        n.setLatestEventInfo(ctx, titulo + " en " + ciudad, l1,
                PendingIntent.getActivity(ctx, 0, abrir, PendingIntent.FLAG_UPDATE_CURRENT));
        n.flags |= Notification.FLAG_AUTO_CANCEL;
        ((NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE)).notify(NOTIF, n);

        // Encender la pantalla unos segundos (en 1.6 no existen FLAG_TURN_SCREEN_ON ni FLAG_SHOW_WHEN_LOCKED).
        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.FULL_WAKE_LOCK
                | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE, "ClimaAviso");
        wl.acquire(10000);

        Intent i = new Intent(ctx, AvisoActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(E_TITULO, titulo).putExtra(E_LINEA1, l1).putExtra(E_LINEA2, l2)
                .putExtra(E_LLUVIA, lluvia != null).putExtra(E_FRIO, frio != null).putExtra(E_CIUDAD, ciudad)
                .putExtra(E_DIA, lluvia != null ? lluvia.dia : frio.dia)
                .putExtra("codigo", lluvia != null ? lluvia.codigo : -1);
        ctx.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(new Vista(this));
        avisar();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        setContentView(new Vista(this));
        avisar();
    }

    private void avisar() {
        h.removeCallbacks(cerrar);
        h.postDelayed(cerrar, CIERRE_MS);
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        int modo = am.getRingerMode();
        if (modo != AudioManager.RINGER_MODE_SILENT) {
            try {
                ((Vibrator) getSystemService(Context.VIBRATOR_SERVICE)).vibrate(new long[]{0, 120, 90, 120}, -1);
            } catch (RuntimeException e) { /* sin vibrador */ }
        }
        if (modo == AudioManager.RINGER_MODE_NORMAL) sonar();
    }

    private void sonar() {
        parar();
        AssetFileDescriptor fd = null;
        try {
            fd = getResources().openRawResourceFd(R.raw.gotita);
            mp = new MediaPlayer();
            mp.setAudioStreamType(AudioManager.STREAM_NOTIFICATION);
            mp.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                public void onCompletion(MediaPlayer m) { parar(); }
            });
            mp.prepare();
            mp.start();
        } catch (Exception e) {
            Log.w(Receptor.TAG, "no sonó el aviso: " + e);
            parar();
        } finally {
            if (fd != null) try { fd.close(); } catch (java.io.IOException e) { /* nada */ }
        }
    }

    private void parar() {
        if (mp != null) {
            try { mp.release(); } catch (RuntimeException e) { /* nada */ }
            mp = null;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        h.removeCallbacks(cerrar);
        parar();
    }

    /** Pantalla de la alerta, con el mismo estilo que la de clima. */
    private final class Vista extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Typeface normal = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL);
        private final Typeface negrita = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
        private final RectF r = new RectF();

        Vista(Context c) { super(c); }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_UP) finish();
            return true;
        }

        @Override
        protected void onDraw(Canvas c) {
            Intent in = getIntent();
            boolean lluvia = in.getBooleanExtra(E_LLUVIA, false), frio = in.getBooleanExtra(E_FRIO, false);
            boolean dia = in.getBooleanExtra(E_DIA, true);
            int w = getWidth(), h = getHeight();
            int a = lluvia ? 0xFF24405E : 0xFF1F4F7A, b = lluvia ? 0xFF0A111B : 0xFF0A1626;
            p.setColor(0xFFFFFFFF);
            p.setShader(new LinearGradient(0, 0, 0, h, a, b, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);

            // icono: lluvia (según el código) y/o termómetro
            if (lluvia && frio) {
                Iconos.dibujar(c, Iconos.tipo(in.getIntExtra("codigo", 63)), dia, w / 2f - 38, 64, 76);
                termometro(c, w / 2f + 42, 64, 70);
            } else if (lluvia) {
                Iconos.dibujar(c, Iconos.tipo(in.getIntExtra("codigo", 63)), dia, w / 2f, 64, 92);
            } else {
                termometro(c, w / 2f, 64, 86);
            }
            texto(c, in.getStringExtra(E_TITULO), w / 2f, 136, 22, 0xFFFFFFFF, true);
            texto(c, in.getStringExtra(E_CIUDAD), w / 2f, 156, 13, 0xB3FFFFFF, false);
            renglones(c, in.getStringExtra(E_LINEA1), 180, w, 13, 0xFFFFFFFF);
            String l2 = in.getStringExtra(E_LINEA2);
            if (l2 != null && l2.length() > 0) renglones(c, l2, 212, w, 12, 0xFF9FD0FF);
            texto(c, "Toca para cerrar", w / 2f, h - 6, 10, 0x80FFFFFF, false);
        }

        private void termometro(Canvas c, float cx, float cy, float alto) {
            float k = alto / 100f;
            p.setShader(null);
            p.setColor(0xFFE6EEF7);
            r.set(cx - 9 * k, cy - 46 * k, cx + 9 * k, cy + 22 * k);
            c.drawRoundRect(r, 9 * k, 9 * k, p);
            c.drawCircle(cx, cy + 30 * k, 17 * k, p);
            p.setColor(0xFF4DA8FF);
            r.set(cx - 4.5f * k, cy - 6 * k, cx + 4.5f * k, cy + 26 * k);
            c.drawRect(r, p);
            c.drawCircle(cx, cy + 30 * k, 12 * k, p);
            p.setColor(0xFF7C8A9C);
            for (int i = 0; i < 4; i++) c.drawRect(cx + 11 * k, cy - 38 * k + i * 12 * k, cx + 17 * k, cy - 36 * k + i * 12 * k, p);
        }

        private void texto(Canvas c, String s, float x, float y, float tam, int color, boolean bold) {
            if (s == null) return;
            p.setShader(null);
            p.setTypeface(bold ? negrita : normal);
            p.setTextSize(tam);
            p.setColor(color);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText(s, x, y, p);
            p.setTextAlign(Paint.Align.LEFT);
        }

        /** Hasta 2 renglones centrados. */
        private void renglones(Canvas c, String s, float y, int w, float tam, int color) {
            if (s == null) return;
            p.setTypeface(normal);
            p.setTextSize(tam);
            float ancho = w - 20;
            if (p.measureText(s) <= ancho) { texto(c, s, w / 2f, y, tam, color, false); return; }
            int n = p.breakText(s, true, ancho, null);
            int esp = s.lastIndexOf(' ', n);
            if (esp > 0) n = esp;
            texto(c, s.substring(0, n).trim(), w / 2f, y, tam, color, false);
            String resto = s.substring(n).trim();
            int m = p.breakText(resto, true, ancho, null);
            texto(c, m < resto.length() ? resto.substring(0, Math.max(0, m - 1)) + "…" : resto, w / 2f, y + tam + 4, tam, color, false);
        }
    }
}
