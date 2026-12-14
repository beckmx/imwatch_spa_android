#!/usr/bin/env python3
"""Enlazador mínimo: un objeto ELF ARM (de clang -c) a un ejecutable estático de Linux ARM.

Junta las secciones con SHF_ALLOC en un solo segmento PT_LOAD (RWX) en 0x8000 y aplica las
relocalizaciones R_ARM_ABS32, R_ARM_REL32, R_ARM_CALL, R_ARM_JUMP24, R_ARM_PREL31 y R_ARM_NONE/V4BX.
Uso: enlazar.py entrada.o salida [simbolo_entrada]
"""
import struct
import sys

BASE = 0x8000


def main():
    ent, sal = sys.argv[1], sys.argv[2]
    entrada = sys.argv[3] if len(sys.argv) > 3 else "_start"
    d = open(ent, "rb").read()
    assert d[:4] == b"\x7fELF" and d[4] == 1 and d[5] == 1, "se espera ELF32 little endian"
    (e_shoff,) = struct.unpack_from("<I", d, 0x20)
    e_shentsize, e_shnum, e_shstrndx = struct.unpack_from("<HHH", d, 0x2E)
    secs = []
    for i in range(e_shnum):
        secs.append(struct.unpack_from("<IIIIIIIIII", d, e_shoff + i * e_shentsize))
    shstr = secs[e_shstrndx]

    def nombre(off, tabla):
        o = tabla[4] + off
        return d[o:d.index(b"\0", o)].decode()

    # disposición: secciones ALLOC en orden, alineadas
    SHF_ALLOC, SHT_NOBITS = 2, 8
    dir_sec = {}
    img = bytearray()
    for i, s in enumerate(secs):
        name, typ, flags, addr, off, size, link, info, align, entsize = s
        if not flags & SHF_ALLOC or size == 0:
            continue
        a = max(align, 1)
        while (BASE + len(img)) % a:
            img.append(0)
        dir_sec[i] = BASE + len(img)
        img += b"\0" * size if typ == SHT_NOBITS else d[off:off + size]

    # símbolos
    symtab = next(s for s in secs if s[1] == 2)
    strtab = secs[symtab[6]]
    simbolos = []
    for k in range(symtab[5] // 16):
        st_name, st_value, st_size, st_info, st_other, st_shndx = struct.unpack_from("<IIIBBH", d, symtab[4] + k * 16)
        simbolos.append((nombre(st_name, strtab), st_value, st_shndx))

    def valor(k):
        n, v, sh = simbolos[k]
        if sh == 0:
            raise SystemExit("símbolo sin definir: " + n)
        if sh >= 0xFF00:
            return v
        if sh not in dir_sec:
            raise SystemExit("símbolo en sección no cargada: " + n)
        return dir_sec[sh] + v

    for s in secs:
        if s[1] != 9:  # SHT_REL
            continue
        destino = s[7]
        if destino not in dir_sec:
            continue
        for k in range(s[5] // 8):
            r_off, r_info = struct.unpack_from("<II", d, s[4] + k * 8)
            tipo, simb = r_info & 0xFF, r_info >> 8
            P = dir_sec[destino] + r_off
            i = P - BASE
            (A,) = struct.unpack_from("<I", img, i)
            if tipo in (0, 40):  # NONE, V4BX
                continue
            S = valor(simb)
            if tipo == 2:  # ABS32
                struct.pack_into("<I", img, i, (S + A) & 0xFFFFFFFF)
            elif tipo == 3:  # REL32
                struct.pack_into("<I", img, i, (S + A - P) & 0xFFFFFFFF)
            elif tipo == 42:  # PREL31
                a = A & 0x7FFFFFFF
                if a & 0x40000000:
                    a -= 0x80000000
                struct.pack_into("<I", img, i, (A & 0x80000000) | ((S + a - P) & 0x7FFFFFFF))
            elif tipo in (28, 29):  # CALL, JUMP24 (modo ARM)
                imm = A & 0xFFFFFF
                if imm & 0x800000:
                    imm -= 0x1000000
                off = S + (imm << 2) - P
                if S & 1:
                    raise SystemExit("salto a Thumb no soportado")
                if not -(1 << 25) <= off < (1 << 25):
                    raise SystemExit("salto fuera de rango")
                struct.pack_into("<I", img, i, (A & 0xFF000000) | ((off >> 2) & 0xFFFFFF))
            else:
                raise SystemExit("relocalización no soportada: %d" % tipo)

    e = next((valor(k) for k, (n, v, sh) in enumerate(simbolos) if n == entrada), None)
    if e is None:
        raise SystemExit("no está el símbolo de entrada " + entrada)

    ehsize, phsize = 52, 32
    cuerpo_off = 0x1000
    ehdr = struct.pack("<4sBBBBB7sHHIIIIIHHHHHH", b"\x7fELF", 1, 1, 1, 0, 0, b"\0" * 7,
                       2, 40, 1, e, ehsize, 0, 0x05000000, ehsize, phsize, 1, 0, 0, 0)
    phdr = struct.pack("<IIIIIIII", 1, cuerpo_off, BASE, BASE, len(img), len(img) + 0x1000, 7, 0x1000)
    out = bytearray(ehdr + phdr)
    out += b"\0" * (cuerpo_off - len(out))
    out += img
    open(sal, "wb").write(out)
    print("%s: %d bytes, entrada 0x%x" % (sal, len(out), e))


main()
