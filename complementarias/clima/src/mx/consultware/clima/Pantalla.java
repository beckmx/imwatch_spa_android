package mx.consultware.clima;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Pantalla de clima propia, pensada para 240x240. Swipe lateral: ciudad. Swipe vertical: página
 * (Ahora, Por hora, 7 días, Sol). Mantener presionado: actualizar.
 * Cada página se pinta una vez a un Bitmap; al arrastrar solo se mueven bitmaps (barato en el i.MX233).
 */
final class Pantalla extends View {

    interface Oyente {
        void actualizar();
        /** Cambió la ciudad visible (la carátula Panel muestra la última vista). */
        void ciudadVista(int ciudad);
    }

    int ciudadVisible() { return ci; }

    static final int PAGINAS = 4;
    private static final String[] DIAS = {"Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb"};
    private static final String[] DIAS_LARGOS = {"domingo", "lunes", "martes", "miércoles", "jueves", "viernes", "sábado"};
    private static final String[] PUNTOS = {"N", "NE", "E", "SE", "S", "SO", "O", "NO"};

    private final Oyente oyente;
    private Datos.Ciudad[] ciudades = new Datos.Ciudad[0];
    private Datos.Pronostico[] datos;
    private long guardado;          // cuándo se bajaron (mtime de la caché), ms
    private boolean actualizando;
    private String aviso = "";

    private int ci, pg;             // ciudad y página visibles
    private Bitmap[] cache = new Bitmap[0];

    // arrastre
    private float x0, y0, dx, dy;
    private int eje;                // 0 sin decidir, 1 lateral, 2 vertical
    private boolean tocando, largo;
    private long animIni;
    private float animDesde, animHasta;
    private int animEje, animDestino; // al terminar: -1/0/+1 en el eje
    private boolean animando;
    private boolean pendiente;      // olvidar() pedido a media animación/arrastre: se hace al terminar
    private static final long ANIM_MS = 170;

    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pin = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trazo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bmp = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();
    private final Typeface normal = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL);
    private final Typeface negrita = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);

    private final Runnable presionLarga = new Runnable() {
        public void run() {
            if (!tocando || eje != 0) return;
            largo = true;
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            if (oyente != null) oyente.actualizar();
        }
    };

    Pantalla(Context c, Oyente o) {
        super(c);
        oyente = o;
        trazo.setStyle(Paint.Style.STROKE);
        trazo.setStrokeCap(Paint.Cap.ROUND);
        trazo.setStrokeJoin(Paint.Join.ROUND);
        setFocusable(true);
    }

    // ------------------------------------------------------------------ estado

    void datos(Datos.Ciudad[] c, Datos.Pronostico[] d, long guardadoMs) {
        ciudades = c;
        datos = d;
        guardado = guardadoMs;
        if (ci >= c.length) ci = 0;
        olvidar();
    }

    void estado(boolean actualizandoAhora, String avisoTexto) {
        String a = avisoTexto == null ? "" : avisoTexto;
        if (actualizandoAhora == actualizando && a.equals(aviso)) return;
        a = legible(a);
        boolean cambioAviso = !a.equals(aviso);
        actualizando = actualizandoAhora;
        aviso = a;
        if (cambioAviso) olvidar(); // el aviso va pintado en las páginas Sol y en la de "sin datos"
        invalidate();               // la franja de "Actualizando…" no va en la caché
    }

    /** El error técnico se queda en el registro; en pantalla, algo que se entienda. */
    private static String legible(String e) {
        if (e.startsWith("red:")) return "Sin internet. Revisa que el iPhone comparta su conexión por Bluetooth.";
        if (e.startsWith("respuesta inesperada")) return "Open-Meteo respondió algo inesperado; se reintentará.";
        return e;
    }

    /** Ir directo a una ciudad y página (pruebas: am start --ei ciudad N --ei pagina M). */
    void ir(int ciudad, int pagina) {
        if (animando) terminarAnim();
        if (ciudad >= 0 && ciudad < Math.max(1, ciudades.length)) {
            ci = ciudad;
            if (oyente != null) oyente.ciudadVista(ci);
        }
        if (pagina >= 0 && pagina < PAGINAS) pg = pagina;
        if (pendiente) soltarBitmaps();
        invalidate();
    }

    /**
     * La Activity se va (pantalla apagada, otra ventana): Android 1.6 no siempre manda ACTION_CANCEL, así que
     * se da por terminado el toque; si no, tocando quedaría en true y olvidar() nunca repintaría.
     */
    void pausar() {
        removeCallbacks(presionLarga);
        tocando = false;
        largo = false;
        eje = 0;
        dx = dy = 0;
        if (animando) terminarAnim();
        else if (pendiente) soltarBitmaps();
    }

    private boolean galeria;

    /** Pruebas: todos los iconos, de día y de noche (am start --ez galeria true). */
    void galeria(boolean si) {
        galeria = si;
        invalidate();
    }

    /**
     * Volver a pintar todo (datos nuevos, aviso nuevo o cambió el minuto). A media animación o arrastre se
     * pospone: repintar dos páginas en un cuadro congelaría el gesto en el i.MX233.
     */
    void olvidar() {
        if (tocando || animando) { pendiente = true; return; }
        soltarBitmaps();
    }

    void soltarBitmaps() {
        pendiente = false;
        int n = Math.max(1, ciudades.length) * PAGINAS;
        if (cache.length != n) {
            for (int i = 0; i < cache.length; i++) if (cache[i] != null) cache[i].recycle();
            cache = new Bitmap[n];
        } else {
            for (int i = 0; i < n; i++) if (cache[i] != null) { cache[i].recycle(); cache[i] = null; }
        }
        invalidate();
    }

    private Bitmap pagina(int c, int p) {
        int i = c * PAGINAS + p;
        if (i < 0 || i >= cache.length) return null;
        if (cache[i] == null) {
            int w = Math.max(1, getWidth()), h = Math.max(1, getHeight());
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
            long t0 = SystemClock.uptimeMillis();
            pintar(new Canvas(b), c, p, w, h);
            android.util.Log.d(Receptor.TAG, "página " + c + "/" + p + " pintada en " + (SystemClock.uptimeMillis() - t0) + " ms");
            cache[i] = b;
        }
        return cache[i];
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        soltarBitmaps();
    }

    // ------------------------------------------------------------------ toque

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
                if (animando) terminarAnim();
                x0 = e.getX(); y0 = e.getY(); dx = dy = 0; eje = 0; tocando = true; largo = false;
                postDelayed(presionLarga, 650);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (largo) return true;
                dx = e.getX() - x0; dy = e.getY() - y0;
                if (eje == 0 && (Math.abs(dx) > 10 || Math.abs(dy) > 10)) {
                    eje = Math.abs(dx) > Math.abs(dy) ? 1 : 2;
                    removeCallbacks(presionLarga);
                }
                if (eje != 0) invalidate();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(presionLarga);
                tocando = false;
                if (eje != 0 && !largo) soltar();
                else if (pendiente && !animando) { soltarBitmaps(); invalidate(); }
                eje = 0;
                return true;
        }
        return super.onTouchEvent(e);
    }

    private void soltar() {
        int lado = eje == 1 ? getWidth() : getHeight();
        float d = eje == 1 ? dx : dy;
        int dir = 0;
        if (Math.abs(d) > lado / 5) dir = d < 0 ? 1 : -1;        // arrastrar a la izquierda/arriba = siguiente
        if (dir != 0 && !hay(eje, dir)) dir = 0;
        animEje = eje;
        animDestino = dir;
        animDesde = limitar(eje, d);
        animHasta = -dir * lado;
        animIni = SystemClock.uptimeMillis();
        animando = true;
        invalidate();
    }

    private void terminarAnim() {
        animando = false;
        if (animEje == 1 && animDestino != 0) {
            ci += animDestino;
            if (oyente != null) oyente.ciudadVista(ci);
        }
        if (animEje == 2 && animDestino != 0) pg += animDestino;
        dx = dy = 0;
        if (pendiente && !tocando) soltarBitmaps();
        invalidate();
    }

    private boolean hay(int ejeX, int dir) {
        if (ejeX == 1) { int c = ci + dir; return c >= 0 && c < Math.max(1, ciudades.length); }
        int p = pg + dir;
        return p >= 0 && p < PAGINAS;
    }

    /** En las orillas el arrastre se frena (no hay más ciudades/páginas). */
    private float limitar(int ejeX, float d) {
        int dir = d < 0 ? 1 : -1;
        return hay(ejeX, dir) ? d : d / 3f;
    }

    // ------------------------------------------------------------------ dibujo

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (galeria) {
            fondo(c, null, w, h);
            for (int i = 0; i < 10; i++) {
                float x = 24 + (i % 5) * 48, y = 30 + (i / 5) * 116;
                Iconos.dibujar(c, i, true, x, y, 44);
                Iconos.dibujar(c, i, false, x, y + 52, 44);
            }
            return;
        }
        int ejeX = eje;
        float d = 0;
        if (animando) {
            float t = Math.min(1f, (SystemClock.uptimeMillis() - animIni) / (float) ANIM_MS);
            float k = 1 - (1 - t) * (1 - t);                    // desacelera
            d = animDesde + (animHasta - animDesde) * k;
            ejeX = animEje;
            if (t >= 1) { terminarAnim(); d = 0; ejeX = 0; }
            else invalidate();
        } else if (tocando && eje != 0) {
            d = limitar(eje, eje == 1 ? dx : dy);
        }
        Bitmap actual = pagina(ci, pg);
        if (ejeX == 0 || d == 0) {
            if (actual != null) c.drawBitmap(actual, 0, 0, bmp);
        } else {
            c.drawColor(Color.BLACK);
            int dir = d < 0 ? 1 : -1;
            Bitmap otra = null;
            if (hay(ejeX, dir)) otra = ejeX == 1 ? pagina(ci + dir, pg) : pagina(ci, pg + dir);
            if (ejeX == 1) {
                if (actual != null) c.drawBitmap(actual, d, 0, bmp);
                if (otra != null) c.drawBitmap(otra, d + dir * w, 0, bmp);
            } else {
                if (actual != null) c.drawBitmap(actual, 0, d, bmp);
                if (otra != null) c.drawBitmap(otra, 0, d + dir * h, bmp);
            }
        }
        indicadores(c, w, h);
        if (actualizando) franja(c, w, "Actualizando…");
    }

    private void indicadores(Canvas c, int w, int h) {
        pin.setShader(null);
        int n = ciudades.length;
        if (n > 1) {
            float x = w / 2f - (n - 1) * 5;
            for (int i = 0; i < n; i++) {
                pin.setColor(i == ci ? 0xFFFFFFFF : 0x66FFFFFF);
                c.drawCircle(x + i * 10, h - 5, i == ci ? 2.6f : 2f, pin);
            }
        }
        float y = h / 2f - (PAGINAS - 1) * 5;
        for (int i = 0; i < PAGINAS; i++) {
            pin.setColor(i == pg ? 0xFFFFFFFF : 0x66FFFFFF);
            c.drawCircle(w - 5, y + i * 10, i == pg ? 2.6f : 2f, pin);
        }
    }

    private void franja(Canvas c, int w, String s) {
        pin.setShader(null);
        pin.setColor(0xCC0A5BD8);
        c.drawRect(0, 0, w, 20, pin);
        texto(c, s, w / 2f, 15, 12, 0xFFFFFFFF, false, Paint.Align.CENTER);
    }

    private void pintar(Canvas c, int ciudad, int p, int w, int h) {
        Datos.Pronostico d = (datos != null && ciudad < datos.length) ? datos[ciudad] : null;
        fondo(c, d, w, h);
        if (d == null) {
            texto(c, "Clima", w / 2f, 92, 22, 0xFFFFFFFF, true, Paint.Align.CENTER);
            texto(c, "Todavía no hay datos.", w / 2f, 128, 14, 0xFFD5DDE8, false, Paint.Align.CENTER);
            texto(c, "Mantén presionado para", w / 2f, 160, 13, 0xFF9FB0C4, false, Paint.Align.CENTER);
            texto(c, "actualizar (requiere internet).", w / 2f, 178, 13, 0xFF9FB0C4, false, Paint.Align.CENTER);
            if (aviso.length() > 0) parrafo(c, aviso, 14, 200, w - 28, 11, 0xFFFFC36B, 2);
            return;
        }
        Datos.Ciudad cd = ciudades[ciudad];
        switch (p) {
            case 0: ahora(c, cd, d, w, h); break;
            case 1: horas(c, cd, d, w, h); break;
            case 2: semana(c, cd, d, w, h); break;
            default: sol(c, cd, d, w, h);
        }
    }

    // ------------------------------------------------------------------ páginas

    private void ahora(Canvas c, Datos.Ciudad cd, Datos.Pronostico d, int w, int h) {
        titulo(c, cd.nombre, w, 24);
        long ahoraSeg = ahora(d);
        long hoy = diaLocal(ahoraSeg, d.utcOffset), diaDato = diaLocal(d.hora, d.utcOffset);
        boolean viejo = ahoraSeg - d.hora > 3 * 3600L;
        String cuando = diaDato == hoy ? "Hoy" : diaDato == hoy - 1 ? "Ayer"
                : DIAS[diaSemana(d.hora, d.utcOffset)] + " " + cal(d.hora, d.utcOffset).get(Calendar.DAY_OF_MONTH);
        String hora = cuando + ", " + hm(d.hora, d.utcOffset) + (viejo ? " · dato viejo" : "");
        texto(c, hora, w / 2f, 42, 11, viejo ? 0xFFFFC36B : 0xB3FFFFFF, false, Paint.Align.CENTER);
        // máx/mín/lluvia del día de HOY (si la caché es de ayer, daily[0] ya no es hoy)
        int k = 0;
        while (k < d.dTiempo.length && diaLocal(d.dTiempo[k], d.utcOffset) < hoy) k++;
        boolean hayHoy = k < d.dTiempo.length && diaLocal(d.dTiempo[k], d.utcOffset) == hoy;
        double dmax = hayHoy ? d.dMax[k] : Double.NaN, dmin = hayHoy ? d.dMin[k] : Double.NaN;
        int prob = hayHoy ? d.dProb[k] : -1;

        Iconos.dibujar(c, Iconos.tipo(d.codigo), d.dia, 64, 96, 92);
        grande(c, redondo(d.temp), 178, 98, 62, w);

        texto(c, Iconos.texto(d.codigo, d.dia), w / 2f, 158, 15, 0xFFFFFFFF, false, Paint.Align.CENTER);

        // máx / mín / sensación
        float y = 180;
        String mx = redondo(dmax) + "°", mn = redondo(dmin) + "°";
        String se = Double.isNaN(d.aparente) ? "" : "  Sensación " + redondo(d.aparente) + "°";
        txt.setTextSize(13);
        txt.setTypeface(normal);
        float total = 12 + txt.measureText(mx) + 10 + 12 + txt.measureText(mn) + txt.measureText(se);
        float x = (w - total) / 2;
        flecha(c, x + 5, y - 5, true);
        x += 12;
        texto(c, mx, x, y, 13, 0xFFFFFFFF, false, Paint.Align.LEFT);
        x += txt.measureText(mx) + 10;
        flecha(c, x + 5, y - 5, false);
        x += 12;
        texto(c, mn, x, y, 13, 0xFFFFFFFF, false, Paint.Align.LEFT);
        x += txt.measureText(mn);
        texto(c, se, x, y, 13, 0xB3FFFFFF, false, Paint.Align.LEFT);

        // franja inferior: humedad, viento, lluvia
        pin.setShader(null);
        pin.setColor(0x26FFFFFF);
        c.drawRect(10, 194, w - 10, 195, pin);
        String hum = d.humedad >= 0 ? d.humedad + "%" : "–";
        String vie = Double.isNaN(d.viento) ? "–" : redondo(d.viento) + " " + rumbo(d.vientoDir);
        String llu = prob >= 0 ? prob + "%" : "–";
        dato(c, "Humedad", hum, w / 6f, w);
        dato(c, "Viento km/h", vie, w / 2f, w);
        dato(c, "Lluvia hoy", llu, w * 5 / 6f, w);
    }

    private void horas(Canvas c, Datos.Ciudad cd, Datos.Pronostico d, int w, int h) {
        titulo(c, cd.nombre, w, 22);
        long ahora = ahora(d);
        int ini = -1;
        for (int i = 0; i < d.hTiempo.length; i++) if (d.hTiempo[i] + 3600 > ahora) { ini = i; break; }
        int n = ini < 0 ? 0 : Math.min(13, d.hTiempo.length - ini);
        if (n >= 4) texto(c, "Próximas " + (n - 1) + " horas", w / 2f, 39, 11, n < 13 ? 0xFFFFC36B : 0xB3FFFFFF, false, Paint.Align.CENTER);
        if (n < 4) {
            texto(c, "Sin pronóstico reciente.", w / 2f, 120, 14, 0xFFFFC36B, false, Paint.Align.CENTER);
            texto(c, "Mantén presionado para actualizar.", w / 2f, 142, 12, 0xB3FFFFFF, false, Paint.Align.CENTER);
            return;
        }
        double tmin = 1e9, tmax = -1e9;
        for (int i = 0; i < n; i++) {
            double t = d.hTemp[ini + i];
            if (Double.isNaN(t)) continue;
            tmin = Math.min(tmin, t); tmax = Math.max(tmax, t);
        }
        if (tmax - tmin < 4) { double m = (tmax + tmin) / 2; tmin = m - 2; tmax = m + 2; }
        float izq = 18, der = w - 18, arriba = 96, abajo = 146;
        float paso = (der - izq) / (n - 1);
        float[] xs = new float[n], ys = new float[n];
        for (int i = 0; i < n; i++) {
            double t = d.hTemp[ini + i];
            xs[i] = izq + paso * i;
            ys[i] = Double.isNaN(t) ? (arriba + abajo) / 2 : (float) (abajo - (t - tmin) / (tmax - tmin) * (abajo - arriba));
        }
        // área bajo la curva
        path.reset();
        path.moveTo(xs[0], abajo + 14);
        for (int i = 0; i < n; i++) path.lineTo(xs[i], ys[i]);
        path.lineTo(xs[n - 1], abajo + 14);
        path.close();
        pin.setColor(0xFFFFFFFF); pin.setShader(new LinearGradient(0, arriba, 0, abajo + 14, 0x66FFB648, 0x00FFB648, Shader.TileMode.CLAMP));
        c.drawPath(path, pin);
        pin.setShader(null);
        path.reset();
        path.moveTo(xs[0], ys[0]);
        for (int i = 1; i < n; i++) path.lineTo(xs[i], ys[i]);
        trazo.setColor(0xFFFFC14D);
        trazo.setStrokeWidth(2.2f);
        trazo.setPathEffect(null);
        c.drawPath(path, trazo);

        for (int i = 0; i < n; i += 3) {
            int k = ini + i;
            pin.setColor(0xFFFFFFFF);
            c.drawCircle(xs[i], ys[i], 2.6f, pin);
            Iconos.dibujar(c, Iconos.tipo(d.hCodigo[k]), d.hDia[k], xs[i], 62, 28);
            texto(c, redondo(d.hTemp[k]) + "°", xs[i], ys[i] - 7, 12, 0xFFFFFFFF, true, Paint.Align.CENTER);
            texto(c, i == 0 ? "Ahora" : hora(d.hTiempo[k], d.utcOffset), xs[i], 176, 11, 0xCCFFFFFF, false, Paint.Align.CENTER);
        }
        // lluvia por hora
        texto(c, "Lluvia", 10, 194, 10, 0x99FFFFFF, false, Paint.Align.LEFT);
        float base = 226, alto = 24;
        int maxProb = 0;
        for (int i = 0; i < n; i++) {
            int pr = d.hProb[ini + i];
            if (pr > maxProb) maxProb = pr;
            if (pr <= 0) continue;
            pin.setColor(pr >= 50 ? 0xFF4DA8FF : 0xAA4DA8FF);
            r.set(xs[i] - 4, base - alto * pr / 100f, xs[i] + 4, base);
            c.drawRect(r, pin);
        }
        pin.setColor(0x33FFFFFF);
        c.drawRect(izq - 4, base, der + 4, base + 1, pin);
        if (maxProb == 0) texto(c, "sin lluvia", w / 2f, 220, 11, 0x99FFFFFF, false, Paint.Align.CENTER);
        else texto(c, "máx " + maxProb + "%", w - 10, 194, 10, 0xFF8CC8FF, false, Paint.Align.RIGHT);
    }

    private void semana(Canvas c, Datos.Ciudad cd, Datos.Pronostico d, int w, int h) {
        titulo(c, cd.nombre, w, 22);
        long hoy = diaLocal(ahora(d), d.utcOffset);
        int ini = 0;
        while (ini < d.dTiempo.length && diaLocal(d.dTiempo[ini], d.utcOffset) < hoy) ini++;
        int n = Math.min(7, d.dTiempo.length - ini);
        if (n <= 0) {
            texto(c, "Sin pronóstico reciente.", w / 2f, 120, 14, 0xFFFFC36B, false, Paint.Align.CENTER);
            return;
        }
        double lo = 1e9, hi = -1e9;
        for (int i = 0; i < n; i++) {
            if (!Double.isNaN(d.dMin[ini + i])) lo = Math.min(lo, d.dMin[ini + i]);
            if (!Double.isNaN(d.dMax[ini + i])) hi = Math.max(hi, d.dMax[ini + i]);
        }
        if (hi - lo < 1) hi = lo + 1;
        float y0 = 34, fila = (h - 12 - y0) / 7f;
        float bx0 = 132, bx1 = w - 46;
        for (int i = 0; i < n; i++) {
            int k = ini + i;
            float cy = y0 + fila * i + fila / 2;
            if (i > 0) { pin.setShader(null); pin.setColor(0x1AFFFFFF); c.drawRect(10, cy - fila / 2, w - 12, cy - fila / 2 + 1, pin); }
            String nom = diaLocal(d.dTiempo[k], d.utcOffset) == hoy ? "Hoy" : DIAS[diaSemana(d.dTiempo[k], d.utcOffset)];
            texto(c, nom, 12, cy + 5, 14, 0xFFFFFFFF, i == 0, Paint.Align.LEFT);
            Iconos.dibujar(c, Iconos.tipo(d.dCodigo[k]), true, 62, cy, 26);
            if (d.dProb[k] >= 20) texto(c, d.dProb[k] + "%", 78, cy + 4, 10, 0xFF8CC8FF, true, Paint.Align.LEFT);
            texto(c, redondo(d.dMin[k]) + "°", bx0 - 6, cy + 5, 13, 0xB3FFFFFF, false, Paint.Align.RIGHT);
            texto(c, redondo(d.dMax[k]) + "°", bx1 + 6, cy + 5, 13, 0xFFFFFFFF, false, Paint.Align.LEFT);
            // barra del rango con escala común de la semana
            pin.setShader(null);
            pin.setColor(0x26FFFFFF);
            r.set(bx0, cy - 2.5f, bx1, cy + 2.5f);
            c.drawRoundRect(r, 2.5f, 2.5f, pin);
            if (Double.isNaN(d.dMin[k]) || Double.isNaN(d.dMax[k])) continue;
            float a = (float) (bx0 + (d.dMin[k] - lo) / (hi - lo) * (bx1 - bx0));
            float b = (float) (bx0 + (d.dMax[k] - lo) / (hi - lo) * (bx1 - bx0));
            if (b - a < 5) b = a + 5;
            pin.setColor(0xFFFFFFFF); pin.setShader(new LinearGradient(a, 0, b, 0, colorTemp(d.dMin[k]), colorTemp(d.dMax[k]), Shader.TileMode.CLAMP));
            r.set(a, cy - 2.5f, b, cy + 2.5f);
            c.drawRoundRect(r, 2.5f, 2.5f, pin);
            pin.setShader(null);
            if (i == 0 && !Double.isNaN(d.temp) && diaLocal(d.hora, d.utcOffset) == hoy) { // temperatura actual
                float x = (float) (bx0 + (Math.max(lo, Math.min(hi, d.temp)) - lo) / (hi - lo) * (bx1 - bx0));
                pin.setColor(0xFF000000); c.drawCircle(x, cy, 4.2f, pin);
                pin.setColor(0xFFFFFFFF); c.drawCircle(x, cy, 3f, pin);
            }
        }
    }

    private void sol(Canvas c, Datos.Ciudad cd, Datos.Pronostico d, int w, int h) {
        titulo(c, cd.nombre, w, 22);
        long ahora = ahora(d);
        long hoy = diaLocal(ahora, d.utcOffset);
        int k = 0;
        while (k < d.dTiempo.length - 1 && diaLocal(d.dTiempo[k], d.utcOffset) < hoy) k++;
        if (diaLocal(d.dTiempo[k], d.utcOffset) == hoy)
            texto(c, cd.region, w / 2f, 39, 11, 0xB3FFFFFF, false, Paint.Align.CENTER);
        else
            texto(c, "Pronóstico viejo (" + diaLargo(d.dTiempo[k], d.utcOffset) + ")", w / 2f, 39, 11, 0xFFFFC36B, false, Paint.Align.CENTER);
        long sale = d.dSalida[k], pone = d.dPuesta[k];
        float cx = w / 2f, base = 120, rx = 88, ry = 62;
        // horizonte y arco punteado
        pin.setShader(null);
        pin.setColor(0x40FFFFFF);
        c.drawRect(cx - rx - 12, base, cx + rx + 12, base + 1, pin);
        r.set(cx - rx, base - ry, cx + rx, base + ry);
        trazo.setColor(0x80FFFFFF);
        trazo.setStrokeWidth(1.5f);
        trazo.setPathEffect(new DashPathEffect(new float[]{3, 4}, 0));
        c.drawArc(r, 180, 180, false, trazo);
        trazo.setPathEffect(null);
        if (sale > 0 && pone > sale) {
            float f = (ahora - sale) / (float) (pone - sale);
            if (f >= 0 && f <= 1) {
                double a = Math.PI * (1 - f);
                float sx = cx + (float) Math.cos(a) * rx, sy = base - (float) Math.sin(a) * ry;
                trazo.setColor(0xFFFFC233);
                trazo.setStrokeWidth(2.5f);
                c.drawArc(r, 180, 180 * f, false, trazo);
                Iconos.dibujar(c, Iconos.DESPEJADO, true, sx, sy, 34);
            } else {
                Iconos.dibujar(c, Iconos.DESPEJADO, false, cx, base - 30, 40);
            }
            texto(c, "Salida", 14, base + 20, 11, 0xB3FFFFFF, false, Paint.Align.LEFT);
            texto(c, hm(sale, d.utcOffset), 14, base + 38, 16, 0xFFFFFFFF, true, Paint.Align.LEFT);
            texto(c, "Puesta", w - 16, base + 20, 11, 0xB3FFFFFF, false, Paint.Align.RIGHT);
            texto(c, hm(pone, d.utcOffset), w - 16, base + 38, 16, 0xFFFFFFFF, true, Paint.Align.RIGHT);
            long luz = (pone - sale) / 60;
            texto(c, (luz / 60) + " h " + (luz % 60) + " min de luz", cx, base + 38, 11, 0xB3FFFFFF, false, Paint.Align.CENTER);
        }
        // UV y viento máximo
        double uv = d.dUv[k];
        if (!Double.isNaN(uv)) {
            int u = (int) Math.floor(uv + 0.5);
            String nivel = u <= 2 ? "Bajo" : u <= 5 ? "Moderado" : u <= 7 ? "Alto" : u <= 10 ? "Muy alto" : "Extremo";
            int col = u <= 2 ? 0xFF5BC236 : u <= 5 ? 0xFFF2C21B : u <= 7 ? 0xFFF28A1B : u <= 10 ? 0xFFE2403A : 0xFFA35BD8;
            pin.setColor(col);
            c.drawCircle(21, 179, 6, pin);
            texto(c, "UV " + u + " · " + nivel, 33, 184, 13, 0xFFFFFFFF, false, Paint.Align.LEFT);
        }
        if (!Double.isNaN(d.dVientoMax[k]))
            texto(c, "Viento hasta " + redondo(d.dVientoMax[k]) + " km/h", 14, 201, 11, 0xB3FFFFFF, false, Paint.Align.LEFT);
        // pie: cuándo se actualizó y el aviso del alimentador
        long min = Math.max(0, (System.currentTimeMillis() - guardado) / 60000);
        String act = guardado <= 0 ? "" : min < 1 ? "Actualizado hace menos de 1 min"
                : min < 120 ? "Actualizado hace " + min + " min" : "Actualizado hace " + (min / 60) + " h";
        if (aviso.length() > 0) parrafo(c, aviso, 14, 215, w - 28, 10, 0xFFFFC36B, 1);
        else texto(c, act, 14, 215, 11, 0x99FFFFFF, false, Paint.Align.LEFT);
        texto(c, "Mantén presionado para actualizar", 14, 228, 10, 0x80FFFFFF, false, Paint.Align.LEFT);
    }

    // ------------------------------------------------------------------ piezas

    private void fondo(Canvas c, Datos.Pronostico d, int w, int h) {
        int a = 0xFF1A2230, b = 0xFF07090D;
        if (d != null) {
            switch (Iconos.tipo(d.codigo)) {
                case Iconos.DESPEJADO: a = d.dia ? 0xFF1F64B0 : 0xFF141E44; b = d.dia ? 0xFF0A1F3D : 0xFF03050E; break;
                case Iconos.POCO_NUBOSO: a = d.dia ? 0xFF2D5B8C : 0xFF1A2244; b = d.dia ? 0xFF0E1E33 : 0xFF05070F; break;
                case Iconos.TORMENTA: a = 0xFF322B4A; b = 0xFF0B0915; break;
                case Iconos.LLUVIA: case Iconos.LLOVIZNA: case Iconos.CHUBASCO: case Iconos.AGUANIEVE:
                    a = d.dia ? 0xFF2A3B50 : 0xFF161E2A; b = 0xFF080C12; break;
                case Iconos.NIEVE: a = d.dia ? 0xFF4C5C70 : 0xFF222A36; b = 0xFF12161C; break;
                default: a = d.dia ? 0xFF3A4553 : 0xFF1B2028; b = 0xFF0D1015;
            }
        }
        pin.setColor(0xFFFFFFFF); pin.setShader(new LinearGradient(0, 0, 0, h, a, b, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, pin);
        pin.setShader(null);
    }

    private void titulo(Canvas c, String s, int w, float y) {
        float tam = 17;
        txt.setTypeface(negrita);
        txt.setTextSize(tam);
        while (tam > 11 && txt.measureText(s) > w - 30) { tam -= 1; txt.setTextSize(tam); }
        texto(c, s, w / 2f, y, tam, 0xFFFFFFFF, true, Paint.Align.CENTER);
    }

    private void texto(Canvas c, String s, float x, float y, float tam, int color, boolean bold, Paint.Align al) {
        txt.setTypeface(bold ? negrita : normal);
        txt.setTextSize(tam);
        txt.setColor(color);
        txt.setTextAlign(al);
        txt.setShader(null);
        c.drawText(s, x, y, txt);
        txt.setTextAlign(Paint.Align.LEFT);
    }

    /** Texto partido en renglones (máximo "lineas"); el último se corta con "…". */
    private void parrafo(Canvas c, String s, float x, float y, float ancho, float tam, int color, int lineas) {
        txt.setTypeface(normal);
        txt.setTextSize(tam);
        String resto = s;
        for (int i = 0; i < lineas && resto.length() > 0; i++) {
            int n = txt.breakText(resto, true, ancho, null);
            if (n < resto.length() && i < lineas - 1) {
                int esp = resto.lastIndexOf(' ', n);
                if (esp > 0) n = esp;
            } else if (n < resto.length()) {
                n = Math.max(0, txt.breakText(resto, true, ancho - txt.measureText("…"), null));
                texto(c, resto.substring(0, n) + "…", x, y + i * (tam + 3), tam, color, false, Paint.Align.LEFT);
                return;
            }
            texto(c, resto.substring(0, n), x, y + i * (tam + 3), tam, color, false, Paint.Align.LEFT);
            resto = resto.substring(n).trim();
        }
    }

    private void dato(Canvas c, String etiqueta, String valor, float x, int w) {
        texto(c, etiqueta, x, 210, 10, 0x99FFFFFF, false, Paint.Align.CENTER);
        texto(c, valor, x, 228, 14, 0xFFFFFFFF, false, Paint.Align.CENTER);
    }

    private void flecha(Canvas c, float x, float y, boolean arriba) {
        path.reset();
        if (arriba) { path.moveTo(x - 4.5f, y + 3); path.lineTo(x + 4.5f, y + 3); path.lineTo(x, y - 4); }
        else { path.moveTo(x - 4.5f, y - 3); path.lineTo(x + 4.5f, y - 3); path.lineTo(x, y + 4); }
        path.close();
        pin.setShader(null);
        pin.setColor(arriba ? 0xFFFF9F4D : 0xFF6CB8FF);
        c.drawPath(path, pin);
    }

    /** Temperatura grande con dígitos de trazo fino, alineada al centro en cx; se encoge si no cabe. */
    private void grande(Canvas c, String s, float cx, float cy, float alto, int w) {
        float esc = alto / Digitos.ALTO;
        float ancho = 0;
        for (int i = 0; i < s.length(); i++) ancho += (s.charAt(i) == '-' || s.charAt(i) == '\u2013' ? 36 : Digitos.ANCHO) + 14;
        ancho += 24;                                     // signo de grado
        float max = w - 116 - 10;
        if (ancho * esc > max) esc = max / ancho;
        float x = cx - ancho * esc / 2, y = cy - Digitos.ALTO * esc / 2;
        trazo.setColor(0xFFFFFFFF);
        trazo.setStrokeWidth(3.2f);
        trazo.setPathEffect(null);
        c.save();
        c.translate(x, y);
        c.scale(esc, esc);
        trazo.setStrokeWidth(3.2f / esc);
        float px = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '-' || ch == '\u2013') {
                c.drawLine(px + 4, 50, px + 32, 50, trazo);
                px += 36 + 14;
            } else if (ch >= '0' && ch <= '9') {
                c.save();
                c.translate(px, 0);
                c.drawPath(Digitos.de(ch - '0'), trazo);
                c.restore();
                px += Digitos.ANCHO + 14;
            }
        }
        c.drawCircle(px + 8, 9, 8, trazo);
        c.restore();
    }

    // ------------------------------------------------------------------ utilidades

    /**
     * "Ahora" en segundos. Si el reloj va atrás del dato (tras reiniciar puede marcar 1970 hasta que llega
     * el NTP), se usa la hora del dato: un reloj atrasado no hace viejo un pronóstico nuevo.
     */
    private static long ahora(Datos.Pronostico d) {
        return Math.max(System.currentTimeMillis() / 1000, d.hora);
    }

    static String redondo(double v) {
        if (Double.isNaN(v)) return "–";
        long n = (long) Math.floor(v + 0.5);
        return n == 0 ? "0" : Long.toString(n);           // sin "-0"
    }

    private static String rumbo(int grados) {
        if (grados < 0) return "";
        return PUNTOS[((grados + 22) % 360) / 45];
    }

    private static Calendar cal(long seg, int offset) {
        Calendar k = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        k.setTimeInMillis((seg + offset) * 1000L);
        return k;
    }

    static String hm(long seg, int offset) {
        Calendar k = cal(seg, offset);
        int m = k.get(Calendar.MINUTE);
        return k.get(Calendar.HOUR_OF_DAY) + ":" + (m < 10 ? "0" : "") + m;
    }

    private static String hora(long seg, int offset) {
        return Integer.toString(cal(seg, offset).get(Calendar.HOUR_OF_DAY));
    }

    private static int diaSemana(long seg, int offset) {
        return cal(seg, offset).get(Calendar.DAY_OF_WEEK) - 1;
    }

    static String diaLargo(long seg, int offset) {
        return DIAS_LARGOS[diaSemana(seg, offset)];
    }

    /** Número de día local (para comparar fechas sin horas). */
    private static long diaLocal(long seg, int offset) {
        long s = seg + offset;
        return s >= 0 ? s / 86400 : (s - 86399) / 86400;
    }

    /** De azul (frío) a naranja/rojo (calor). */
    private static int colorTemp(double t) {
        if (t <= 0) return 0xFF5AA0FF;
        if (t <= 10) return mezcla(0xFF5AA0FF, 0xFF4FD1C5, t / 10);
        if (t <= 20) return mezcla(0xFF4FD1C5, 0xFFFFD25A, (t - 10) / 10);
        if (t <= 30) return mezcla(0xFFFFD25A, 0xFFFF8A3D, (t - 20) / 10);
        return mezcla(0xFFFF8A3D, 0xFFE8453C, Math.min(1, (t - 30) / 10));
    }

    private static int mezcla(int a, int b, double f) {
        int r1 = (a >> 16) & 255, g1 = (a >> 8) & 255, b1 = a & 255;
        int r2 = (b >> 16) & 255, g2 = (b >> 8) & 255, b2 = b & 255;
        return 0xFF000000 | ((int) (r1 + (r2 - r1) * f) << 16) | ((int) (g1 + (g2 - g1) * f) << 8) | (int) (b1 + (b2 - b1) * f);
    }
}
