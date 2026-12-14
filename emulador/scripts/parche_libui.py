# Parche de libui.so del reloj para el framebuffer goldfish (16 bpp RGB565).
# Solo para imagenes de emulador. Nunca aplicar al reloj real.
# Uso: python3 -I parche_libui.py RUTA_COPIA_libui.so
import sys, hashlib
MD5_ORIGINAL = 'bc6fc124c1b6429da6b5c768de878c92'
PARCHES = [
    (0x1a160, b'\x18\x21', b'\x10\x21'),  # movs r1,#24 -> #16 : info.bits_per_pixel
    (0x1a420, b'\x03\x21', b'\x04\x21'),  # movs r1,#3 -> #4  : GGL_PIXEL_FORMAT_RGB_888 -> RGB_565
]
p = sys.argv[1]
d = bytearray(open(p, 'rb').read())
if hashlib.md5(d).hexdigest() != MD5_ORIGINAL:
    sys.exit('md5 distinto: no es la libui.so original del reloj; no se parchea')
for off, antes, despues in PARCHES:
    if bytes(d[off:off+2]) != antes:
        sys.exit('bytes inesperados en 0x%x' % off)
    d[off:off+2] = despues
open(p, 'wb').write(d)
print('parcheado', p, hashlib.md5(d).hexdigest())
