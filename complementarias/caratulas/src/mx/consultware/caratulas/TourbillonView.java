package mx.consultware.caratulas;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;

import java.util.Calendar;

/**
 * Caratula analogica con tourbillon a las 6. La jaula gira una vuelta por minuto y hace de
 * segundero; dentro, el volante oscila y la rueda de escape avanza a saltos.
 *
 * Consumo: la esfera (guilloche, indices, ventana) se pinta una sola vez en un Bitmap RGB_565.
 * Cada cuadro (10 por segundo) solo repinta el cuadrado de la ventana; las agujas de hora y
 * minuto se recalculan cada 10 s con un redibujo completo.
 */
public class TourbillonView extends CaraView {
    private static final long CUADRO_MS = 100;     // 10 cuadros por segundo
    private static final float VOLANTE_HZ = 1.25f; // oscilacion visible (uno real va a 3-4 Hz)
    private static final float VOLANTE_AMPL = 120f; // mas amplitud = efecto rueda de carreta

    private Bitmap esfera;
    private float cx, cy, R, wx, wy, wr;
    private float angHora, angMin;
    private int pasoAgujas = -1;
    private float angJaula, angVolante, angEscape;

    private final Paint pAcero = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pAceroBorde = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pOro = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pEspiral = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pRubi = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pPavonado = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pClara = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pOscura = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pSombra = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Path brazo, rueda, espiral, agujaIzq, agujaDer, horaIzq, horaDer, puntero;
    private final float[] masas = new float[16], rayos = new float[6];

    // La esfera se pinta una vez por proceso y tamaño: reabrir la caratula no la repinta
    private static Bitmap esferaCache;
    private static int cacheW, cacheH;

    public TourbillonView(Context c) {
        super(c);
        pAcero.setColor(0xFFD9DEE6);
        pAceroBorde.setColor(0xFF59616D);
        pAceroBorde.setStyle(Paint.Style.STROKE);
        pOro.setColor(0xFFD2AE5A);
        pOro.setStyle(Paint.Style.STROKE);
        pEspiral.setColor(0xFF7FA3E0);
        pEspiral.setStyle(Paint.Style.STROKE);
        pRubi.setColor(0xFFC0163A);
        pPavonado.setColor(0xFF3F6FD8);
        pClara.setColor(0xFFF4F6F9);
        pOscura.setColor(0xFF8C95A3);
        pSombra.setColor(0x66000000);
    }

    @Override
    protected void geometria(int w, int h) {
        cx = w / 2f;
        cy = h / 2f;
        R = Math.min(w, h) / 2f - 1;
        wr = R * 0.29f;
        wx = cx;
        wy = cy + R * 0.42f;
        pAceroBorde.setStrokeWidth(Math.max(0.8f, R * 0.008f));
        pOro.setStrokeWidth(Math.max(1.5f, wr * 0.09f));
        pEspiral.setStrokeWidth(Math.max(0.7f, R * 0.006f));
        crearFormas();
        if (esferaCache == null || cacheW != w || cacheH != h) {
            esferaCache = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
            cacheW = w;
            cacheH = h;
            pintarEsfera(new Canvas(esferaCache), w, h);
        }
        esfera = esferaCache;
        pasoAgujas = -1;
    }

    private void crearFormas() {
        // Brazo de la jaula, apuntando hacia arriba desde el centro de la ventana (0,0)
        float r = wr * 0.88f, a0 = wr * 0.13f, a1 = wr * 0.07f;
        brazo = new Path();
        brazo.moveTo(-a0, 0);
        brazo.lineTo(-a1, -r);
        brazo.lineTo(a1, -r);
        brazo.lineTo(a0, 0);
        brazo.close();
        puntero = new Path();
        puntero.moveTo(-wr * 0.06f, -r);
        puntero.lineTo(0, -wr * 1.03f);
        puntero.lineTo(wr * 0.06f, -r);
        puntero.close();

        // Rueda de escape: 15 dientes
        rueda = new Path();
        float re = wr * 0.21f, ri = re * 0.72f;
        int n = 15;
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n;
            double b = a + 2 * Math.PI / n * 0.55;
            double c = a + 2 * Math.PI / n;
            float x1 = (float) (ri * Math.cos(a)), y1 = (float) (ri * Math.sin(a));
            float x2 = (float) (re * Math.cos(b)), y2 = (float) (re * Math.sin(b));
            float x3 = (float) (ri * Math.cos(c)), y3 = (float) (ri * Math.sin(c));
            if (i == 0) rueda.moveTo(x1, y1); else rueda.lineTo(x1, y1);
            rueda.lineTo(x2, y2);
            rueda.lineTo(x3, y3);
        }
        rueda.close();
        rueda.addCircle(0, 0, ri * 0.35f, Path.Direction.CCW);

        // Espiral del volante (Arquimedes, 4 vueltas)
        espiral = new Path();
        float e0 = wr * 0.06f, e1 = wr * 0.30f;
        int pasos = 72;
        for (int i = 0; i <= pasos; i++) {
            double t = 4 * 2 * Math.PI * i / pasos;
            float rr = e0 + (e1 - e0) * i / pasos;
            float x = (float) (rr * Math.cos(t)), y = (float) (rr * Math.sin(t));
            if (i == 0) espiral.moveTo(x, y); else espiral.lineTo(x, y);
        }

        // Agujas Dauphine: dos mitades para el efecto facetado; apuntan hacia arriba desde (0,0)
        horaIzq = mitadDauphine(R * 0.50f, R * 0.085f, -1);
        horaDer = mitadDauphine(R * 0.50f, R * 0.085f, 1);
        agujaIzq = mitadDauphine(R * 0.80f, R * 0.07f, -1);
        agujaDer = mitadDauphine(R * 0.80f, R * 0.07f, 1);

        float rb = wr * 0.60f;
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * i / 4;
            masas[2 * i] = (float) (rb * Math.cos(a));
            masas[2 * i + 1] = (float) (rb * Math.sin(a));
        }
        for (int i = 0; i < 3; i++) {
            double a = 2 * Math.PI * i / 3;
            rayos[2 * i] = (float) (rb * Math.cos(a));
            rayos[2 * i + 1] = (float) (rb * Math.sin(a));
        }
    }

    private static Path mitadDauphine(float largo, float ancho, int lado) {
        Path p = new Path();
        p.moveTo(0, -largo);
        p.lineTo(lado * ancho / 2f, -largo * 0.16f);
        p.lineTo(0, largo * 0.14f);
        p.close();
        return p;
    }

    private void pintarEsfera(Canvas c, int w, int h) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        // Fondo azul noche con viñeta
        p.setShader(new RadialGradient(cx, cy - R * 0.2f, R * 1.45f,
                new int[]{0xFF2C3F63, 0xFF172540, 0xFF070C17}, new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);

        // Guilloche en roseta: circulos cuyos centros giran sobre un circulo pequeño
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1f);
        p.setColor(0x12FFFFFF);
        for (int i = 0; i < 48; i++) {
            double a = 2 * Math.PI * i / 48;
            c.drawCircle(cx + (float) (R * 0.08f * Math.cos(a)), cy + (float) (R * 0.08f * Math.sin(a)),
                    R * 0.58f, p);
        }
        // Anillo satinado de la escala
        p.setColor(0x0EFFFFFF);
        for (float r = R * 0.70f; r < R * 0.88f; r += 2f) c.drawCircle(cx, cy, r, p);

        // Escala de minutos
        p.setColor(0xFFB9C1CE);
        for (int i = 0; i < 60; i++) {
            c.save();
            c.rotate(i * 6, cx, cy);
            boolean cinco = i % 5 == 0;
            p.setStrokeWidth(cinco ? Math.max(1.4f, R * 0.016f) : Math.max(0.8f, R * 0.007f));
            c.drawLine(cx, cy - R * 0.97f, cx, cy - R * (cinco ? 0.90f : 0.93f), p);
            c.restore();
        }

        // Indices aplicados (bastones pulidos con sombra); a las 6 esta la ventana
        p.setStyle(Paint.Style.FILL);
        float ia = R * 0.045f;
        for (int i = 0; i < 12; i++) {
            if (i == 6) continue;
            float r1 = (i == 5 || i == 7) ? R * 0.76f : R * 0.70f;
            c.save();
            c.rotate(i * 30, cx, cy);
            if (i == 0) {
                baston(c, p, cx - ia * 1.1f, cy, ia, r1, R * 0.87f);
                baston(c, p, cx + ia * 1.1f, cy, ia, r1, R * 0.87f);
            } else {
                baston(c, p, cx, cy, ia, r1, R * 0.87f);
            }
            c.restore();
        }

        // Rotulo
        p.setColor(0xFFC9D0DB);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(Math.max(8f, R * 0.085f));
        p.setFakeBoldText(false);
        c.drawText("TOURBILLON", cx, cy - R * 0.36f, p);
        p.setTextSize(Math.max(6f, R * 0.06f));
        p.setColor(0xFF8F9BAE);
        c.drawText("CALIBRE  ·  21 RUBÍES", cx, cy - R * 0.26f, p);

        // Ventana: platina oscura con perlage
        p.setShader(new RadialGradient(wx, wy - wr * 0.3f, wr * 1.2f,
                0xFF2A2D33, 0xFF0B0C0F, Shader.TileMode.CLAMP));
        c.drawCircle(wx, wy, wr, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1f);
        p.setColor(0x26FFFFFF);
        float pr = wr * 0.20f;
        for (float yy = wy - wr; yy <= wy + wr; yy += pr * 0.9f) {
            for (float xx = wx - wr; xx <= wx + wr; xx += pr * 0.9f) {
                float dx = xx - wx, dy = yy - wy;
                if (dx * dx + dy * dy < (wr - pr) * (wr - pr)) c.drawCircle(xx, yy, pr * 0.8f, p);
            }
        }
        // Bisel pulido de la ventana
        p.setStrokeWidth(Math.max(2f, R * 0.035f));
        p.setShader(new SweepGradient(wx, wy,
                new int[]{0xFFEEF1F5, 0xFF6C7480, 0xFFDDE2E8, 0xFF5A626E, 0xFFEEF1F5}, null));
        c.drawCircle(wx, wy, wr + R * 0.012f, p);
        p.setShader(null);
        // Marcas de segundos alrededor de la ventana (cada 5 s)
        p.setColor(0xFFB9C1CE);
        for (int i = 0; i < 12; i++) {
            c.save();
            c.rotate(i * 30, wx, wy);
            p.setStrokeWidth(i % 3 == 0 ? Math.max(1.3f, R * 0.014f) : Math.max(0.8f, R * 0.008f));
            c.drawLine(wx, wy - wr - R * 0.035f, wx, wy - wr - R * (i % 3 == 0 ? 0.075f : 0.06f), p);
            c.restore();
        }
    }

    private void baston(Canvas c, Paint p, float x, float y, float ancho, float r1, float r2) {
        p.setShader(null);
        p.setColor(0x70000000);
        c.drawRect(x - ancho / 2 + 1.2f, y - r2 + 1.6f, x + ancho / 2 + 1.2f, y - r1 + 1.6f, p);
        p.setColor(0xFF9AA3B1);
        c.drawRect(x - ancho / 2, y - r2, x + ancho / 2, y - r1, p);
        p.setColor(0xFFF2F4F8);
        c.drawRect(x - ancho / 2, y - r2, x, y - r1, p);
    }

    @Override
    protected void alPaso(long ahora, boolean completo) {
        if (esfera == null) return;
        int seg = cal.get(Calendar.SECOND);
        int ms = cal.get(Calendar.MILLISECOND);
        int min = cal.get(Calendar.MINUTE);
        int hora = cal.get(Calendar.HOUR);
        float t = (ahora % 60000L) / 1000f;
        angJaula = 6f * (seg + ms / 1000f);
        angVolante = (float) (VOLANTE_AMPL * Math.sin(2 * Math.PI * VOLANTE_HZ * t));
        // la rueda de escape salta un diente en cada paso del volante por el centro
        angEscape = 24f * (int) Math.floor(t * 2 * VOLANTE_HZ);

        int paso = (hora * 60 + min) * 6 + seg / 10;
        if (completo || paso != pasoAgujas) {
            pasoAgujas = paso;
            angMin = 6f * (min + (seg / 10) / 6f);
            angHora = 30f * (hora + min / 60f);
            invalidate();
        } else {
            int m = (int) (wr * 1.12f) + 2;
            invalidate((int) wx - m, (int) wy - m, (int) wx + m, (int) wy + m);
        }
    }

    @Override
    protected long retardo(long ahora) {
        return CUADRO_MS - (ahora % CUADRO_MS);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (esfera == null) { c.drawColor(Color.BLACK); return; }
        c.drawBitmap(esfera, 0, 0, null);

        // ---- tourbillon
        c.save();
        c.translate(wx, wy);
        c.rotate(angJaula);
        // volante (debajo de los puentes)
        c.save();
        c.rotate(angVolante);
        float rb = wr * 0.60f;
        c.drawCircle(0, 0, rb, pOro);
        pOro.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 8; i++) c.drawCircle(masas[2 * i], masas[2 * i + 1], wr * 0.05f, pOro);
        pOro.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 3; i++) c.drawLine(0, 0, rayos[2 * i], rayos[2 * i + 1], pOro);
        c.restore();
        // espiral: "respira" con el volante
        c.save();
        float k = 1f + 0.06f * (float) Math.sin(Math.toRadians(angVolante));
        c.scale(k, k);
        c.rotate(angVolante * 0.35f);
        c.drawPath(espiral, pEspiral);
        c.restore();
        // rueda de escape, montada en la jaula
        c.save();
        c.translate(wr * 0.47f, wr * 0.30f);
        c.rotate(angEscape);
        c.drawPath(rueda, pAcero);
        c.drawPath(rueda, pAceroBorde);
        c.restore();
        // puentes de la jaula (tres brazos) y anillo
        for (int i = 0; i < 3; i++) {
            c.save();
            c.rotate(i * 120);
            c.drawPath(brazo, pAcero);
            c.drawPath(brazo, pAceroBorde);
            c.drawCircle(0, -wr * 0.88f, wr * 0.075f, pAcero);
            c.drawCircle(0, -wr * 0.88f, wr * 0.075f, pAceroBorde);
            c.restore();
        }
        c.drawPath(puntero, pPavonado);
        c.drawCircle(0, 0, wr * 0.15f, pAcero);
        c.drawCircle(0, 0, wr * 0.15f, pAceroBorde);
        c.drawCircle(0, 0, wr * 0.075f, pRubi);
        c.restore();

        // ---- agujas
        float sx = R * 0.016f, sy = R * 0.026f;
        dibujarAguja(c, angHora, horaIzq, horaDer, sx, sy);
        dibujarAguja(c, angMin, agujaIzq, agujaDer, sx, sy);
        c.drawCircle(cx, cy, R * 0.045f, pAcero);
        c.drawCircle(cx, cy, R * 0.045f, pAceroBorde);
        c.drawCircle(cx, cy, R * 0.018f, pOscura);
    }

    private void dibujarAguja(Canvas c, float ang, Path izq, Path der, float sx, float sy) {
        c.save();
        c.translate(cx + sx, cy + sy);
        c.rotate(ang);
        c.drawPath(izq, pSombra);
        c.drawPath(der, pSombra);
        c.restore();
        c.save();
        c.translate(cx, cy);
        c.rotate(ang);
        c.drawPath(izq, pClara);
        c.drawPath(der, pOscura);
        c.restore();
    }
}
