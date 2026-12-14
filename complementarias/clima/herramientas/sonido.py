"""Sonido del aviso: dos gotitas de agua (barrido de tono hacia arriba con caída rápida) y un tintineo suave.
WAV PCM 16 bits mono 22050 Hz, que Android 1.6 reproduce sin problema. Uso: python3 -I sonido.py <salida.wav>"""
import math, struct, sys, wave
SR = 22050
def gota(t0, f0, f1, dur, vol, buf):
    n = int(dur * SR); fase = 0.0
    for i in range(n):
        x = i / n
        f = f0 + (f1 - f0) * (x ** 0.6)          # la gota "sube" de tono
        fase += 2 * math.pi * f / SR
        env = (1 - math.exp(-i / (0.002 * SR))) * math.exp(-x * 6)
        j = int(t0 * SR) + i
        buf[j] += vol * env * math.sin(fase)
def campana(t0, f, dur, vol, buf):
    n = int(dur * SR)
    for i in range(n):
        x = i / SR
        env = (1 - math.exp(-i / (0.003 * SR))) * math.exp(-x * 5.5)
        s = math.sin(2 * math.pi * f * x) + 0.35 * math.sin(2 * math.pi * f * 2.76 * x) * math.exp(-x * 9)
        buf[int(t0 * SR) + i] += vol * env * s
total = 1.0
buf = [0.0] * int(total * SR + SR)
gota(0.00, 600, 1500, 0.09, 0.55, buf)
gota(0.16, 700, 1750, 0.09, 0.50, buf)
campana(0.32, 1318.5, 0.65, 0.32, buf)        # mi6
campana(0.32, 1975.5, 0.55, 0.12, buf)        # si6, quinta encima
buf = buf[:int(total * SR)]
pico = max(abs(v) for v in buf)
with wave.open(sys.argv[1], 'wb') as w:
    w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
    w.writeframes(b''.join(struct.pack('<h', int(v / pico * 0.85 * 32767)) for v in buf))
