"""Icono de la barra de estado para el aviso: gota blanca (ldpi 19 px, mdpi 25 px). Uso: python3 -I icono_aviso.py <res>"""
import os, sys
from PIL import Image, ImageDraw
K = 8
def icono(n):
    s = n * K; im = Image.new("RGBA", (s, s), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    cx, r = s / 2, s * 0.30
    cy = s * 0.62
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(255, 255, 255, 255))
    d.polygon([(cx, s * 0.06), (cx - r * 0.93, cy - r * 0.37), (cx + r * 0.93, cy - r * 0.37)], fill=(255, 255, 255, 255))
    return im.resize((n, n), Image.LANCZOS)
for carpeta, n in (("drawable-ldpi", 19), ("drawable-mdpi", 25)):
    os.makedirs(os.path.join(sys.argv[1], carpeta), exist_ok=True)
    icono(n).save(os.path.join(sys.argv[1], carpeta, "ic_aviso.png"))
