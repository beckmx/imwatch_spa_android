"""Icono de Clima (ldpi 36 px, mdpi 48 px). Uso: python3 -I icono.py <carpeta res>"""
import sys
from PIL import Image, ImageDraw
K = 8
def icono(n):
    s = n * K; im = Image.new("RGBA", (s, s), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    fondo = Image.new("RGBA", (s, s))
    for y in range(s):  # degradado como el de la pantalla de día despejado
        f = y / (s - 1)
        fondo.paste((int(31 + (10 - 31) * f), int(100 + (31 - 100) * f), int(176 + (61 - 176) * f), 255), (0, y, s, y + 1))
    masc = Image.new("L", (s, s), 0)
    ImageDraw.Draw(masc).rounded_rectangle([0, 0, s - 1, s - 1], radius=s * 0.22, fill=255)
    im.paste(fondo, (0, 0), masc)
    cx, cy, r = s * 0.40, s * 0.40, s * 0.17
    for k in range(8):  # rayos
        import math; a = k * math.pi / 4
        d.line([(cx + math.cos(a) * r * 1.35, cy + math.sin(a) * r * 1.35),
                (cx + math.cos(a) * r * 1.85, cy + math.sin(a) * r * 1.85)], fill=(255, 196, 40), width=int(s * 0.05))
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(255, 205, 50))
    nube = (240, 244, 250)
    d.ellipse([s*0.30, s*0.52, s*0.58, s*0.80], fill=nube); d.ellipse([s*0.46, s*0.44, s*0.78, s*0.76], fill=nube)
    d.ellipse([s*0.62, s*0.56, s*0.88, s*0.82], fill=nube); d.rectangle([s*0.44, s*0.64, s*0.75, s*0.82], fill=nube)
    return im.resize((n, n), Image.LANCZOS)
res = sys.argv[1]
import os
for carpeta, n in (("drawable-ldpi", 36), ("drawable-mdpi", 48)):
    os.makedirs(os.path.join(res, carpeta), exist_ok=True)
    icono(n).save(os.path.join(res, carpeta, "ic_clima.png"))
