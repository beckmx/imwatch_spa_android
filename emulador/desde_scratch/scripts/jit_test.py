# Simula lo que hace el TCG de QEMU1: generar codigo x86_64 en memoria RWX y ejecutarlo,
# luego reescribirlo (codigo auto-modificable) y volver a ejecutarlo.
import ctypes, mmap, platform
print("machine:", platform.machine())
try:
    m = mmap.mmap(-1, 4096, prot=mmap.PROT_READ | mmap.PROT_WRITE | mmap.PROT_EXEC)
except Exception as e:
    print("mmap RWX FALLO:", e); raise SystemExit(1)
buf = ctypes.c_char.from_buffer(m)
addr = ctypes.addressof(buf)
F = ctypes.CFUNCTYPE(ctypes.c_int)
def put(code):
    m.seek(0); m.write(code)
put(bytes([0xB8, 0x2A, 0, 0, 0, 0xC3]))      # mov eax,42 ; ret
print("llamada 1 ->", F(addr)())
put(bytes([0xB8, 0x07, 0, 0, 0, 0xC3]))      # mov eax,7 ; ret (reescritura)
print("llamada 2 (tras reescribir) ->", F(addr)())
