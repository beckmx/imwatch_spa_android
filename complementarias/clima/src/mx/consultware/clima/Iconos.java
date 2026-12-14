package mx.consultware.clima;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * Iconos del clima dibujados con vectores (nítidos a cualquier tamaño, con versión de noche).
 * Todo se dibuja en una caja de 100x100 unidades centrada en (cx, cy) y escalada a "lado" píxeles.
 * Los degradados se crean una vez por tamaño de caja: el Canvas se escala, así que sirven para todos.
 */
final class Iconos {

    static final int DESPEJADO = 0, POCO_NUBOSO = 1, NUBLADO = 2, NIEBLA = 3, LLOVIZNA = 4, LLUVIA = 5,
            AGUANIEVE = 6, NIEVE = 7, TORMENTA = 8, CHUBASCO = 9;

    /** WMO (Open-Meteo) a tipo de icono. */
    static int tipo(int wmo) {
        switch (wmo) {
            case 0: return DESPEJADO;
            case 1: case 2: return POCO_NUBOSO;
            case 3: return NUBLADO;
            case 45: case 48: return NIEBLA;
            case 51: case 53: case 55: return LLOVIZNA;
            case 61: case 63: case 65: return LLUVIA;
            case 80: case 81: case 82: return CHUBASCO;
            case 56: case 57: case 66: case 67: return AGUANIEVE;
            case 71: case 73: case 75: case 77: case 85: case 86: return NIEVE;
            case 95: case 96: case 99: return TORMENTA;
            default: return NUBLADO;
        }
    }

    static String texto(int wmo, boolean dia) {
        switch (wmo) {
            case 0: return dia ? "Soleado" : "Despejado";
            case 1: return "Casi despejado";
            case 2: return "Parcialmente nublado";
            case 3: return "Nublado";
            case 45: return "Niebla";
            case 48: return "Niebla con escarcha";
            case 51: return "Llovizna ligera";
            case 53: return "Llovizna";
            case 55: return "Llovizna intensa";
            case 56: case 57: return "Llovizna helada";
            case 61: return "Lluvia ligera";
            case 63: return "Lluvia";
            case 65: return "Lluvia intensa";
            case 66: case 67: return "Lluvia helada";
            case 71: return "Nevada ligera";
            case 73: return "Nevada";
            case 75: return "Nevada intensa";
            case 77: return "Granizo fino";
            case 80: return "Chubascos ligeros";
            case 81: return "Chubascos";
            case 82: return "Chubascos fuertes";
            case 85: case 86: return "Chubascos de nieve";
            case 95: return "Tormenta eléctrica";
            case 96: case 99: return "Tormenta con granizo";
            default: return "Sin dato";
        }
    }

    private static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint T = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path RAYO = new Path(), LUNA = new Path(), NUBE = new Path();
    private static Shader solSh, lunaSh, nubeClara, nubeGris, nubeOscura;
    private static final RectF R = new RectF();

    static {
        T.setStyle(Paint.Style.STROKE);
        T.setStrokeCap(Paint.Cap.ROUND);
        // rayo
        RAYO.moveTo(54, 52); RAYO.lineTo(40, 76); RAYO.lineTo(51, 76); RAYO.lineTo(44, 98);
        RAYO.lineTo(66, 68); RAYO.lineTo(54, 68); RAYO.lineTo(62, 52); RAYO.close();
        // nube: base plana redondeada y tres "bolas" (unión con Path.FillType.WINDING)
        NUBE.setFillType(Path.FillType.WINDING);
        NUBE.addCircle(34, 52, 15, Path.Direction.CW);
        NUBE.addCircle(56, 42, 21, Path.Direction.CW);
        NUBE.addCircle(76, 55, 13, Path.Direction.CW);
        R.set(18, 50, 90, 68);
        NUBE.addRoundRect(R, 9, 9, Path.Direction.CW);
        // luna creciente: arco exterior + arco interior entre los dos puntos de corte
        luna(LUNA, 50, 50, 30, 15, -13);
        solSh = new RadialGradient(44, 42, 26, 0xFFFFE680, 0xFFF5A623, Shader.TileMode.CLAMP);
        lunaSh = new LinearGradient(30, 25, 65, 80, 0xFFF4F1E1, 0xFFC9C3A4, Shader.TileMode.CLAMP);
        nubeClara = new LinearGradient(0, 22, 0, 68, 0xFFFFFFFF, 0xFFC6CFDA, Shader.TileMode.CLAMP);
        nubeGris = new LinearGradient(0, 22, 0, 68, 0xFFB7C0CC, 0xFF7B8696, Shader.TileMode.CLAMP);
        nubeOscura = new LinearGradient(0, 22, 0, 68, 0xFF8892A2, 0xFF434B5A, Shader.TileMode.CLAMP);
    }

    private Iconos() {}

    /** Creciente: círculo (cx,cy,r) menos otro del mismo radio desplazado (dx,dy). */
    private static void luna(Path p, float cx, float cy, float r, float dx, float dy) {
        double d = Math.sqrt(dx * dx + dy * dy);
        double base = Math.toDegrees(Math.atan2(dy, dx));          // hacia el círculo que tapa
        double medio = Math.toDegrees(Math.acos(d / (2 * r)));     // semiángulo de los cortes, visto desde cada centro
        float a1 = (float) (base + medio), barrido = (float) (360 - 2 * medio);
        R.set(cx - r, cy - r, cx + r, cy + r);
        p.arcTo(R, a1, barrido, true);                             // exterior: de un corte al otro por el lado lejano
        R.set(cx + dx - r, cy + dy - r, cx + dx + r, cy + dy + r);
        // interior: del segundo corte de regreso al primero, por el arco del círculo que tapa (visto desde su
        // centro los cortes están en base+180±medio; se va de +medio a -medio, en contra del reloj)
        float b1 = (float) (base + 180 + medio);
        p.arcTo(R, b1, (float) (-2 * medio), false);
        p.close();
    }

    static void dibujar(Canvas c, int tipo, boolean dia, float cx, float cy, float lado) {
        c.save();
        c.translate(cx - lado / 2, cy - lado / 2);
        c.scale(lado / 100f, lado / 100f);
        float trazo = Math.max(1.2f, 100f / lado); // ~1 px mínimo en pantalla
        switch (tipo) {
            case DESPEJADO:
                if (dia) sol(c, 50, 50, 1f, trazo); else luna(c, 0, 0, 1f);
                break;
            case POCO_NUBOSO:
                if (dia) sol(c, 38, 34, 0.78f, trazo); else luna(c, -14, -16, 0.8f);
                nube(c, nubeClara, 6, 12);
                break;
            case NUBLADO:
                c.save(); c.translate(14, -12); c.scale(0.8f, 0.8f); nube(c, nubeGris, 0, 0); c.restore();
                nube(c, nubeClara, -4, 10);
                break;
            case NIEBLA:
                nube(c, nubeGris, 0, -6);
                T.setColor(0xFFC9D2DD); T.setStrokeWidth(6);
                c.drawLine(18, 76, 82, 76, T);
                c.drawLine(26, 88, 74, 88, T);
                break;
            case LLOVIZNA:
                nube(c, nubeClara, 0, -8);
                P.setShader(null); P.setColor(0xFF6EC3FF);
                for (int i = 0; i < 3; i++) {
                    c.drawCircle(34 + i * 16, 76 + (i % 2) * 6, 3.2f, P);
                    c.drawCircle(26 + i * 16, 90 - (i % 2) * 4, 3.2f, P);
                }
                break;
            case LLUVIA:
            case CHUBASCO:
                if (tipo == CHUBASCO) { if (dia) sol(c, 34, 26, 0.7f, trazo); else luna(c, -18, -24, 0.72f); }
                nube(c, tipo == CHUBASCO ? nubeClara : nubeGris, tipo == CHUBASCO ? 8 : 0, tipo == CHUBASCO ? -4 : -8);
                gotas(c, 4);
                break;
            case AGUANIEVE:
                nube(c, nubeGris, 0, -8);
                gotas(c, 2);
                copo(c, 64, 84, 7, trazo);
                break;
            case NIEVE:
                nube(c, nubeClara, 0, -8);
                copo(c, 32, 80, 7, trazo); copo(c, 52, 90, 7, trazo); copo(c, 70, 78, 7, trazo);
                break;
            case TORMENTA:
                nube(c, nubeOscura, 0, -10);
                P.setShader(null); P.setColor(0xFFFFD43B);
                c.drawPath(RAYO, P);
                T.setColor(0xFF6EC3FF); T.setStrokeWidth(4);
                c.drawLine(30, 70, 25, 82, T);
                c.drawLine(78, 70, 73, 82, T);
                break;
            default:
                nube(c, nubeGris, 0, 0);
        }
        c.restore();
    }

    private static void sol(Canvas c, float x, float y, float esc, float trazo) {
        c.save();
        c.translate(x, y);
        c.scale(esc, esc);
        c.translate(-44, -42);                // el degradado está centrado en (44,42)
        T.setShader(null);
        T.setColor(0xFFFFC233);
        T.setStrokeWidth(Math.max(5, trazo));
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * i / 4;
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
            c.drawLine(44 + ca * 30, 42 + sa * 30, 44 + ca * 40, 42 + sa * 40, T);
        }
        P.setColor(0xFFFFFFFF); P.setShader(solSh);
        c.drawCircle(44, 42, 22, P);
        P.setShader(null);
        c.restore();
    }

    private static void luna(Canvas c, float dx, float dy, float esc) {
        c.save();
        c.translate(50 + dx, 50 + dy);
        c.scale(esc, esc);
        c.translate(-50, -50);
        P.setColor(0xFFFFFFFF); P.setShader(lunaSh);
        c.drawPath(LUNA, P);
        P.setShader(null);
        P.setColor(0x33A89F7A);           // un par de cráteres discretos
        c.drawCircle(30, 52, 4, P);   // dentro de la parte iluminada (lejos del círculo que tapa)
        c.drawCircle(42, 64, 3, P);
        c.restore();
    }

    private static void nube(Canvas c, Shader sh, float dx, float dy) {
        c.save();
        c.translate(dx, dy);
        P.setColor(0xFFFFFFFF); P.setShader(sh);
        c.drawPath(NUBE, P);
        P.setShader(null);
        c.restore();
    }

    private static void gotas(Canvas c, int n) {
        T.setShader(null);
        T.setColor(0xFF5AB4FF);
        T.setStrokeWidth(5);
        float paso = 60f / n;
        for (int i = 0; i < n; i++) {
            float x = 28 + paso * i + paso / 2 - 4;
            float y = 72 + (i % 2) * 6;
            c.drawLine(x + 4, y, x - 2, y + 14, T);
        }
    }

    private static void copo(Canvas c, float x, float y, float r, float trazo) {
        T.setShader(null);
        T.setColor(0xFFE6F2FF);
        T.setStrokeWidth(Math.max(2.5f, trazo));
        for (int i = 0; i < 3; i++) {
            double a = Math.PI * i / 3;
            float ca = (float) Math.cos(a) * r, sa = (float) Math.sin(a) * r;
            c.drawLine(x - ca, y - sa, x + ca, y + sa, T);
        }
    }
}
