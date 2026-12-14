package mx.consultware.caratulas;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Iconos pequeños del clima segun el weatherId de la app de clima original (0..12). Lo usan Panel y Franjas. */
final class IconoClima {
    private final Paint pIcono = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pLinea = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path p = new Path();
    private final RectF r = new RectF();
    private final int acento;   // color del rayo

    IconoClima(int acento) {
        this.acento = acento;
        pLinea.setStyle(Paint.Style.STROKE);
        pLinea.setStrokeCap(Paint.Cap.ROUND);
        pLinea.setStrokeJoin(Paint.Join.ROUND);
    }

    /** Dibuja el icono centrado en (x, y), de radio ~rr. id < 0: un punto. */
    void dibujar(Canvas c, int id, float x, float y, float rr, int color) {
        pIcono.setColor(color);
        pLinea.setColor(color);
        pLinea.setStrokeWidth(Math.max(1.3f, rr * 0.22f));
        boolean sol = id == 11, nube = id != 11, lluvia = id == 0 || id == 7 || id == 8,
                nieve = id == 1 || id == 8 || id == 9, rayo = id == 2 || id == 10 || id == 12, niebla = id == 4 || id == 5;
        if (id < 0) { c.drawCircle(x, y, rr * 0.25f, pIcono); return; }
        if (sol || id == 6) {
            float sx = id == 6 ? x - rr * 0.35f : x, sy = id == 6 ? y - rr * 0.35f : y, sr = id == 6 ? rr * 0.38f : rr * 0.5f;
            c.drawCircle(sx, sy, sr, pIcono);
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * i / 4;
                float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
                c.drawLine(sx + ca * sr * 1.4f, sy + sa * sr * 1.4f, sx + ca * sr * 1.9f, sy + sa * sr * 1.9f, pLinea);
            }
        }
        if (nube) {
            float ny = (lluvia || nieve || rayo) ? y - rr * 0.25f : y;
            if (id == 6) pIcono.setColor(color);
            c.drawCircle(x - rr * 0.35f, ny + rr * 0.1f, rr * 0.38f, pIcono);
            c.drawCircle(x + rr * 0.1f, ny - rr * 0.1f, rr * 0.5f, pIcono);
            c.drawCircle(x + rr * 0.55f, ny + rr * 0.15f, rr * 0.33f, pIcono);
            r.set(x - rr * 0.73f, ny + rr * 0.1f, x + rr * 0.88f, ny + rr * 0.48f);
            c.drawRoundRect(r, rr * 0.19f, rr * 0.19f, pIcono);
            float yb = ny + rr * 0.7f;
            if (lluvia) for (int i = -1; i <= 1; i++) c.drawLine(x + i * rr * 0.45f, yb, x + i * rr * 0.45f - rr * 0.15f, yb + rr * 0.4f, pLinea);
            if (nieve) for (int i = -1; i <= 1; i += 2) c.drawCircle(x + i * rr * 0.4f, yb + rr * 0.25f, rr * 0.12f, pIcono);
            if (rayo) {
                p.reset();
                p.moveTo(x + rr * 0.1f, yb - rr * 0.1f); p.lineTo(x - rr * 0.2f, yb + rr * 0.35f);
                p.lineTo(x + rr * 0.05f, yb + rr * 0.35f); p.lineTo(x - rr * 0.1f, yb + rr * 0.75f);
                p.lineTo(x + rr * 0.35f, yb + rr * 0.2f); p.lineTo(x + rr * 0.1f, yb + rr * 0.2f); p.close();
                pIcono.setColor(acento);
                c.drawPath(p, pIcono);
                pIcono.setColor(color);
            }
            if (niebla) {
                c.drawLine(x - rr * 0.7f, yb, x + rr * 0.7f, yb, pLinea);
                c.drawLine(x - rr * 0.5f, yb + rr * 0.3f, x + rr * 0.5f, yb + rr * 0.3f, pLinea);
            }
        }
    }
}
