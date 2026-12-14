"""Icono de una caratula a partir de su captura (PNG cuadrado).
Uso: python3 -I icono_cifras.py captura.png <carpeta res> [nombre, por defecto ic_cifras]"""
import sys
from PIL import Image, ImageDraw
cap, res = sys.argv[1], sys.argv[2]
nombre = sys.argv[3] if len(sys.argv) > 3 else "ic_cifras"
im = Image.open(cap).convert("RGBA")
n0 = min(im.size); im = im.crop((0, 0, n0, n0))
for carpeta, n in (("drawable-ldpi", 36), ("drawable-mdpi", 48)):
    s = n * 8
    big = im.resize((s, s), Image.LANCZOS)
    masc = Image.new("L", (s, s), 0)
    ImageDraw.Draw(masc).rounded_rectangle([0, 0, s - 1, s - 1], radius=s * 0.22, fill=255)
    out = Image.new("RGBA", (s, s), (0, 0, 0, 0)); out.paste(big, (0, 0), masc)
    out.resize((n, n), Image.LANCZOS).save(f"{res}/{carpeta}/{nombre}.png", optimize=True)
print("icono", nombre, "ok")
