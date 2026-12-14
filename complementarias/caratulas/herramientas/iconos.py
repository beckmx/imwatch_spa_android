"""Genera los iconos (ldpi 36 px, mdpi 48 px) de las caratulas. Uso: python3 -I iconos.py <carpeta res>"""
import math, sys
from PIL import Image, ImageDraw

K = 8  # dibuja a 8x y reduce

def lienzo(n):
    return Image.new("RGBA", (n * K, n * K), (0, 0, 0, 0))

def circulo(d, cx, cy, r, **kw):
    d.ellipse([cx - r, cy - r, cx + r, cy + r], **kw)

def gradiente(n):
    im = lienzo(n); d = ImageDraw.Draw(im); s = n * K
    d.rounded_rectangle([0, 0, s - 1, s - 1], radius=s * 0.22, fill=(8, 8, 10, 255))
    w = int(s * 0.07)
    # "10" naranja y "08" plateado, trazo fino
    def uno(x, col): d.line([(x, s*0.36), (x + s*0.07, s*0.30), (x + s*0.07, s*0.70)], fill=col, width=w)
    def cero(x, col): d.rounded_rectangle([x, s*0.30, x + s*0.15, s*0.70], radius=s*0.075, outline=col, width=w)
    def ocho(x, col):
        d.ellipse([x + s*0.01, s*0.30, x + s*0.14, s*0.49], outline=col, width=w)
        d.ellipse([x, s*0.49, x + s*0.15, s*0.70], outline=col, width=w)
    uno(s*0.08, (255, 200, 50)); cero(s*0.25, (255, 140, 30))
    cero(s*0.52, (235, 236, 240)); ocho(s*0.74, (150, 155, 165))
    circulo(d, s*0.80, s*0.10, s*0.045, fill=(255, 167, 51))
    return im

def tourbillon(n):
    im = lienzo(n); d = ImageDraw.Draw(im); s = n * K; c = s / 2
    circulo(d, c, c, s*0.48, fill=(23, 37, 64, 255), outline=(190, 196, 206), width=int(s*0.03))
    for i in range(12):
        a = math.radians(i * 30)
        if i == 6: continue
        d.line([(c + math.sin(a)*s*0.33, c - math.cos(a)*s*0.33), (c + math.sin(a)*s*0.42, c - math.cos(a)*s*0.42)],
               fill=(235, 238, 243), width=int(s*0.035))
    wy, wr = c + s*0.20, s*0.15
    circulo(d, c, wy, wr, fill=(14, 15, 18), outline=(220, 225, 232), width=int(s*0.02))
    for i in range(3):
        a = math.radians(i * 120 + 20)
        d.line([(c, wy), (c + math.cos(a)*wr*0.9, wy + math.sin(a)*wr*0.9)], fill=(217, 222, 230), width=int(s*0.03))
    circulo(d, c, wy, wr*0.55, outline=(210, 174, 90), width=int(s*0.02))
    circulo(d, c, wy, s*0.025, fill=(192, 22, 58))
    d.line([(c, c), (c - s*0.17, c - s*0.15)], fill=(244, 246, 249), width=int(s*0.05))
    d.line([(c, c), (c + s*0.05, c - s*0.36)], fill=(244, 246, 249), width=int(s*0.035))
    return im

def anillo(n):
    s = n * K; c = s / 2
    im = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    R, f = s * 0.48, 52 / 60  # anillo lleno hasta el minuto 52, degradado de indigo a rosa
    pal = [(0, (28, 17, 80)), (0.35, (58, 26, 158)), (0.72, (123, 47, 216)), (1, (210, 95, 230))]
    px = im.load()
    for y in range(s):
        for x in range(s):
            if (x - c)**2 + (y - c)**2 > R*R: continue
            a = (math.degrees(math.atan2(x - c, c - y)) + 360) % 360 / 360
            if a > f: px[x, y] = (18, 11, 38, 255); continue
            t0 = a / f
            for (p, cp), (q, cq) in zip(pal, pal[1:]):
                if t0 <= q:
                    t = (t0 - p) / (q - p); px[x, y] = tuple(int(cp[i] + (cq[i] - cp[i]) * t) for i in range(3)) + (255,)
                    break
    d = ImageDraw.Draw(im)
    circulo(d, c, c, s*0.21, fill=(7, 5, 12))
    w = int(s * 0.075)  # un "8" blanco
    d.ellipse([c - s*0.10, c - s*0.22, c + s*0.10, c - s*0.01], outline=(255, 255, 255), width=w)
    d.ellipse([c - s*0.12, c - s*0.03, c + s*0.12, c + s*0.22], outline=(255, 255, 255), width=w)
    a = math.radians(52 * 6)
    circulo(d, c + math.sin(a)*s*0.34, c - math.cos(a)*s*0.34, s*0.07, fill=(245, 243, 250))
    return im

def buceo(n):
    im = lienzo(n); d = ImageDraw.Draw(im); s = n * K; c = s / 2
    circulo(d, c, c, s*0.49, fill=(30, 31, 35, 255), outline=(140, 146, 156), width=int(s*0.02))
    circulo(d, c, c, s*0.38, fill=(5, 5, 6))
    d.polygon([(c, s*0.13), (c - s*0.05, s*0.04), (c + s*0.05, s*0.04)], fill=(220, 224, 230))
    for i in range(12):
        if i in (0, 3): continue
        a = math.radians(i * 30)
        circulo(d, c + math.sin(a)*s*0.29, c - math.cos(a)*s*0.29, s*0.04, fill=(239, 245, 223))
    d.polygon([(c, s*0.25), (c - s*0.05, s*0.16), (c + s*0.05, s*0.16)], fill=(239, 245, 223))
    d.rectangle([c + s*0.20, c - s*0.05, c + s*0.33, c + s*0.05], fill=(247, 247, 242))
    d.line([(c, c), (c + s*0.14, c + s*0.12)], fill=(221, 225, 231), width=int(s*0.06))
    d.line([(c, c), (c - s*0.06, c - s*0.30)], fill=(221, 225, 231), width=int(s*0.045))
    d.line([(c, c), (c - s*0.26, c + s*0.10)], fill=(216, 35, 42), width=int(s*0.015))
    return im

res = sys.argv[1]
for carpeta, n in (("drawable-ldpi", 36), ("drawable-mdpi", 48)):
    for nombre, f in (("ic_gradiente", gradiente), ("ic_tourbillon", tourbillon), ("ic_buceo", buceo), ("ic_anillo", anillo)):
        f(n).resize((n, n), Image.LANCZOS).save(f"{res}/{carpeta}/{nombre}.png", optimize=True)
print("iconos ok")
