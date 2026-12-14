package mx.consultware.caratulas;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;

import java.util.Calendar;

/**
 * Caratula de buceo: bisel de ceramica con escala de 60 minutos, indices luminiscentes, fecha con
 * lupa a las 3 y segundero de barrido a 8 pasos por segundo (como un calibre de 28 800 a/h).
 *
 * Consumo: la esfera se pinta en un Bitmap RGB_565 (se rehace al cambiar el dia) y, cada 10 s, se
 * compone con las agujas de hora y minuto en otro Bitmap. Cada paso solo repinta el segundero, en
 * el rectangulo que lo cubre en su posicion anterior y la nueva.
 */
public class BuceoView extends CaraView {
    private static final int PASOS_POR_SEG = 8;
    private static final long PASO_MS = 1000 / PASOS_POR_SEG;

    private Bitmap esfera, compuesto;
    private Canvas lienzoCompuesto;
    private int diaEsfera = -1;

    // La esfera (con la fecha) se pinta una vez por proceso, tamaño y dia
    private static Bitmap esferaCache;
    private static int cacheW, cacheH, cacheDia = -1;
    private float cx, cy, R;
    private float angHora, angMin, angSeg = -1;
    private int pasoAgujas = -1;
    private final float[] sucio = new float[4];

    private final Paint pMetal = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pMetalBorde = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pLume = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pRojo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pSombra = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pSeg = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Path hora, horaLume, minuto, minutoLume;

    public BuceoView(Context c) {
        super(c);
        pMetal.setColor(0xFFDDE1E7);
        pMetalBorde.setColor(0xFF6E7682);
        pMetalBorde.setStyle(Paint.Style.STROKE);
        pLume.setColor(0xFFEFF5DF);
        pRojo.setColor(0xFFD8232A);
        pSombra.setColor(0x73000000);
        pSeg.setColor(0xFFDDE1E7);
        pSeg.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    protected void geometria(int w, int h) {
        cx = w / 2f;
        cy = h / 2f;
        R = Math.min(w, h) / 2f - 1;
        pMetalBorde.setStrokeWidth(Math.max(0.8f, R * 0.009f));
        pSeg.setStrokeWidth(Math.max(1.2f, R * 0.016f));
        crearAgujas();
        if (esferaCache == null || cacheW != w || cacheH != h) {
            esferaCache = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
            cacheW = w;
            cacheH = h;
            cacheDia = -1;
        }
        esfera = esferaCache;
        if (compuesto == null || compuesto.getWidth() != w || compuesto.getHeight() != h) {
            compuesto = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
            lienzoCompuesto = new Canvas(compuesto);
        }
        diaEsfera = -1;
        pasoAgujas = -1;
    }

    private void crearAgujas() {
        // hora: baston ancho con lume y punta redondeada
        float L = R * 0.47f, a = R * 0.085f, t = R * 0.10f;
        hora = new Path();
        hora.addRoundRect(new RectF(-a / 2, -L, a / 2, t), a / 2, a / 2, Path.Direction.CW);
        horaLume = new Path();
        horaLume.addRoundRect(new RectF(-a * 0.28f, -L + a * 0.25f, a * 0.28f, -R * 0.10f),
                a * 0.28f, a * 0.28f, Path.Direction.CW);
        // minuto: espada
        float M = R * 0.72f, b = R * 0.07f;
        minuto = new Path();
        minuto.moveTo(0, -M);
        minuto.lineTo(b / 2, -M + b * 1.4f);
        minuto.lineTo(b / 2, t);
        minuto.lineTo(-b / 2, t);
        minuto.lineTo(-b / 2, -M + b * 1.4f);
        minuto.close();
        minutoLume = new Path();
        float c = b * 0.28f;
        minutoLume.moveTo(0, -M + b * 0.5f);
        minutoLume.lineTo(c, -M + b * 1.5f);
        minutoLume.lineTo(c, -R * 0.12f);
        minutoLume.lineTo(-c, -R * 0.12f);
        minutoLume.lineTo(-c, -M + b * 1.5f);
        minutoLume.close();
    }

    private void pintarEsfera(Canvas c, int w, int h, int dia) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setDither(true);
        c.drawColor(Color.BLACK);

        // Bisel de ceramica: anillo con brillo giratorio
        float rExt = R, rInt = R * 0.79f, rMed = (rExt + rInt) / 2f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(rExt - rInt);
        p.setShader(new SweepGradient(cx, cy,
                new int[]{0xFF26272B, 0xFF0E0F11, 0xFF34363B, 0xFF101113, 0xFF2B2C31, 0xFF26272B}, null));
        c.drawCircle(cx, cy, rMed, p);
        p.setShader(null);
        p.setStrokeWidth(Math.max(1f, R * 0.012f));
        p.setColor(0xFF8B929C);
        c.drawCircle(cx, cy, rExt - p.getStrokeWidth() / 2, p);
        p.setColor(0xFF4A4F57);
        c.drawCircle(cx, cy, rInt, p);

        // Escala del bisel
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFD9DDE3);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(R * 0.115f);
        float altoTexto = -p.ascent() * 0.78f;
        for (int m = 0; m < 60; m++) {
            c.save();
            c.rotate(m * 6, cx, cy);
            if (m == 0) {
                Path tri = new Path();
                tri.moveTo(cx, cy - rInt - R * 0.025f);
                tri.lineTo(cx - R * 0.075f, cy - rExt + R * 0.035f);
                tri.lineTo(cx + R * 0.075f, cy - rExt + R * 0.035f);
                tri.close();
                c.drawPath(tri, p);
                p.setColor(0xFFEFF5DF);
                c.drawCircle(cx, cy - rMed + R * 0.005f, R * 0.025f, p);
                p.setColor(0xFFD9DDE3);
            } else if (m % 10 == 0) {
                c.drawText(String.valueOf(m), cx, cy - rMed + altoTexto / 2f, p);
            } else if (m % 5 == 0) {
                c.drawRect(cx - R * 0.018f, cy - rExt + R * 0.05f, cx + R * 0.018f, cy - rInt - R * 0.04f, p);
            } else if (m < 15) {
                c.drawRect(cx - R * 0.006f, cy - rExt + R * 0.06f, cx + R * 0.006f, cy - rInt - R * 0.07f, p);
            }
            c.restore();
        }

        // Esfera negra lacada
        p.setShader(new RadialGradient(cx - R * 0.2f, cy - R * 0.25f, rInt * 1.25f,
                new int[]{0xFF1E2024, 0xFF08090A, 0xFF000000}, new float[]{0f, 0.6f, 1f},
                Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, rInt - 1, p);
        p.setShader(null);

        // Pista de minutos
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0xFFA8AFB8);
        float rp = rInt - R * 0.015f;
        for (int i = 0; i < 60; i++) {
            c.save();
            c.rotate(i * 6, cx, cy);
            p.setStrokeWidth(i % 5 == 0 ? Math.max(1.2f, R * 0.012f) : Math.max(0.7f, R * 0.006f));
            c.drawLine(cx, cy - rp, cx, cy - rp + R * (i % 5 == 0 ? 0.05f : 0.03f), p);
            c.restore();
        }

        // Indices luminiscentes con marco de metal
        float rI = R * 0.63f;
        for (int i = 0; i < 12; i++) {
            if (i == 3) continue; // fecha
            c.save();
            c.rotate(i * 30, cx, cy);
            if (i == 0) {
                Path tri = new Path();
                tri.moveTo(cx, cy - R * 0.54f);
                tri.lineTo(cx - R * 0.085f, cy - R * 0.715f);
                tri.lineTo(cx + R * 0.085f, cy - R * 0.715f);
                tri.close();
                indice(c, tri);
            } else if (i == 6 || i == 9) {
                Path r = new Path();
                r.addRect(new RectF(cx - R * 0.04f, cy - R * 0.715f, cx + R * 0.04f, cy - R * 0.53f),
                        Path.Direction.CW);
                indice(c, r);
            } else {
                Path o = new Path();
                o.addCircle(cx, cy - rI, R * 0.062f, Path.Direction.CW);
                indice(c, o);
            }
            c.restore();
        }

        // Rotulos
        p.setStyle(Paint.Style.FILL);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(Math.max(8f, R * 0.085f));
        p.setColor(0xFFE6E9ED);
        c.drawText("PROFUNDO", cx, cy - R * 0.30f, p);
        p.setTypeface(Typeface.DEFAULT);
        p.setTextSize(Math.max(6f, R * 0.06f));
        p.setColor(0xFFB8BFC8);
        c.drawText("AUTOMÁTICO", cx, cy - R * 0.20f, p);
        p.setColor(0xFFD8232A);
        c.drawText("300 m · 1000 ft", cx, cy + R * 0.33f, p);

        // Fecha con lupa a las 3
        float fx = cx + R * 0.555f, fy = cy;
        float lw = R * 0.13f, lh = R * 0.12f;
        p.setColor(0xFFF7F7F2);
        c.drawRect(fx - lw, fy - lh, fx + lw, fy + lh, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1.2f, R * 0.014f));
        p.setColor(0xFFB9C0C9);
        c.drawRect(fx - lw, fy - lh, fx + lw, fy + lh, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF111111);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(R * 0.18f);
        float ah = -p.ascent() * 0.72f;
        c.drawText(String.valueOf(dia), fx, fy + ah / 2f, p);
        // reflejo del cristal de la lupa
        p.setShader(new LinearGradient(fx - lw, fy - lh, fx + lw, fy + lh,
                0x40BFE3FF, 0x00BFE3FF, Shader.TileMode.CLAMP));
        c.drawRect(fx - lw, fy - lh, fx + lw, fy, p);
        p.setShader(null);
    }

    private void indice(Canvas c, Path forma) {
        c.save();
        c.translate(R * 0.012f, R * 0.018f);
        c.drawPath(forma, pSombra);
        c.restore();
        c.drawPath(forma, pLume);
        c.drawPath(forma, pMetalBorde);
    }

    @Override
    protected void alPaso(long ahora, boolean completo) {
        if (esfera == null) return;
        int seg = cal.get(Calendar.SECOND);
        int ms = cal.get(Calendar.MILLISECOND);
        int min = cal.get(Calendar.MINUTE);
        int h12 = cal.get(Calendar.HOUR);
        int dia = cal.get(Calendar.DAY_OF_MONTH);

        vaciar(sucio);
        if (angSeg >= 0) cajaSegundero(angSeg);
        angSeg = 6f * (seg + (ms / PASO_MS) / (float) PASOS_POR_SEG);
        cajaSegundero(angSeg);

        if (dia != diaEsfera) {
            diaEsfera = dia;
            if (cacheDia != dia) {
                cacheDia = dia;
                pintarEsfera(new Canvas(esfera), esfera.getWidth(), esfera.getHeight(), dia);
            }
            completo = true;
        }
        int paso = (h12 * 60 + min) * 6 + seg / 10;
        if (completo || paso != pasoAgujas) {
            pasoAgujas = paso;
            angMin = 6f * (min + (seg / 10) / 6f);
            angHora = 30f * (h12 + min / 60f);
            // esfera + agujas lentas en un solo Bitmap: cada paso solo pinta el segundero encima
            float ox = R * 0.018f, oy = R * 0.028f;
            lienzoCompuesto.drawBitmap(esfera, 0, 0, null);
            aguja(lienzoCompuesto, angHora, hora, horaLume, ox, oy);
            aguja(lienzoCompuesto, angMin, minuto, minutoLume, ox, oy);
            invalidate();
        } else {
            invalidar(sucio);
        }
    }

    /** Agrega al rectangulo sucio la caja del segundero (cola, punta, circulo de lume, sombra). */
    private void cajaSegundero(float ang) {
        double a = Math.toRadians(ang);
        float sx = (float) Math.sin(a), sy = (float) -Math.cos(a);
        float m = R * 0.08f;
        float x1 = cx - sx * R * 0.20f, y1 = cy - sy * R * 0.20f;
        float x2 = cx + sx * R * 0.76f, y2 = cy + sy * R * 0.76f;
        unir(sucio, Math.min(x1, x2) - m, Math.min(y1, y2) - m, Math.max(x1, x2) + m, Math.max(y1, y2) + m);
    }

    @Override
    protected long retardo(long ahora) {
        return PASO_MS - (ahora % PASO_MS);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (esfera == null || diaEsfera < 0) { c.drawColor(Color.BLACK); return; }
        c.drawBitmap(compuesto, 0, 0, null);
        float ox = R * 0.018f, oy = R * 0.028f;

        // segundero: sombra, varilla, circulo de lume con marco, punta roja
        c.save();
        c.translate(cx + ox * 1.3f, cy + oy * 1.3f);
        c.rotate(angSeg);
        pSombra.setStrokeWidth(pSeg.getStrokeWidth());
        c.drawLine(0, R * 0.20f, 0, -R * 0.74f, pSombra);
        c.drawCircle(0, -R * 0.50f, R * 0.05f, pSombra);
        c.restore();
        c.save();
        c.translate(cx, cy);
        c.rotate(angSeg);
        c.drawLine(0, R * 0.20f, 0, -R * 0.74f, pSeg);
        c.drawCircle(0, -R * 0.50f, R * 0.05f, pMetal);
        c.drawCircle(0, -R * 0.50f, R * 0.034f, pLume);
        c.drawRect(-pSeg.getStrokeWidth() / 2, -R * 0.74f, pSeg.getStrokeWidth() / 2, -R * 0.64f, pRojo);
        c.drawCircle(0, 0, R * 0.045f, pMetal);
        c.drawCircle(0, 0, R * 0.045f, pMetalBorde);
        c.restore();
    }

    private void aguja(Canvas c, float ang, Path forma, Path lume, float ox, float oy) {
        c.save();
        c.translate(cx + ox, cy + oy);
        c.rotate(ang);
        c.drawPath(forma, pSombra);
        c.restore();
        c.save();
        c.translate(cx, cy);
        c.rotate(ang);
        c.drawPath(forma, pMetal);
        c.drawPath(forma, pMetalBorde);
        c.drawPath(lume, pLume);
        c.restore();
    }
}
