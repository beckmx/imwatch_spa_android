#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
imgkit - edita imagenes ext2/ext3 (p. ej. /system del i'm Watch, Android 1.6)
sin montarlas: extrae a una carpeta editable y reempaca aplicando SOLO los
cambios con debugfs (e2fsprogs). Tambien monta imagenes FAT con hdiutil.

Solo biblioteca estandar. Se ejecuta con "python3 -I" mediante la envoltura
bash "imgkit" que esta junto a este archivo.

Subcomandos: info, extraer, diff, empacar, ls, cat, stat, montar-fat, desmontar.
Ver README.md.
"""

import argparse
import base64
import hashlib
import json
import os
import plistlib
import re
import shutil
import signal
import stat
import struct
import subprocess
import sys
import tempfile
import time
import traceback
import unicodedata

VERSION = "1.1"
FORMATO_MANIFEST = 1

DIR_E2FS = os.environ.get("IMGKIT_E2FSPROGS", "/opt/homebrew/opt/e2fsprogs/sbin")
DEBUGFS = os.path.join(DIR_E2FS, "debugfs")
E2FSCK = os.path.join(DIR_E2FS, "e2fsck")
DUMPE2FS = os.path.join(DIR_E2FS, "dumpe2fs")
HDIUTIL = "/usr/bin/hdiutil"

# debugfs -f lee cada linea con fgets(buf, BUFSIZ) y BUFSIZ es 1024 en macOS:
# una linea mas larga se parte en dos comandos. Dejamos margen.
MAX_LINEA_DEBUGFS = 1000

# Features que el lector propio y el flujo de empaque aceptan (ext2/ext3 clasicos).
FEATURES_PERMITIDAS = {
    "has_journal", "ext_attr", "resize_inode", "dir_index", "filetype",
    "needs_recovery", "sparse_super", "large_file", "dir_nlink",
    "extra_isize", "flex_bg", "uninit_bg", "sparse_super2", "imagic_inodes",
}

# Campos de dumpe2fs -h que deben quedar identicos entre original y salida.
CLAVES_ESTRUCTURALES = [
    "Filesystem volume name", "Filesystem UUID", "Filesystem magic number",
    "Filesystem revision #", "Filesystem features", "Filesystem flags",
    "Default mount options", "Filesystem OS type", "Inode count",
    "Block count", "Reserved block count", "First block", "Block size",
    "Fragment size", "Reserved GDT blocks", "Blocks per group",
    "Fragments per group", "Inodes per group", "Inode blocks per group",
    "First inode", "Inode size", "Journal inode", "Default directory hash",
    "Directory Hash Seed", "Journal backup", "Journal features",
    "Total journal size", "Total journal blocks", "Max transaction length",
    "Fast commit length", "Errors behavior", "Reserved blocks uid",
    "Reserved blocks gid", "Maximum mount count", "Check interval",
    "Filesystem created",
]

TIPO_POR_MODO = {
    0o100000: "archivo",
    0o040000: "directorio",
    0o120000: "symlink",
    0o020000: "dispositivo_caracter",
    0o060000: "dispositivo_bloque",
    0o010000: "fifo",
    0o140000: "socket",
}
MODO_POR_TIPO = dict((v, k) for k, v in TIPO_POR_MODO.items())
ESPECIALES = ("dispositivo_caracter", "dispositivo_bloque", "fifo", "socket")

PREFIJOS_XATTR = {
    1: b"user.", 2: b"system.posix_acl_access", 3: b"system.posix_acl_default",
    4: b"trusted.", 6: b"security.", 7: b"system.", 8: b"system.richacl",
}

INCOMPAT_SOPORTADO = 0x0002 | 0x0004 | 0x0200  # filetype, needs_recovery, flex_bg
EXT4_EXTENTS_FL = 0x00080000
EXT4_INLINE_DATA_FL = 0x10000000
EXT2_INDEX_FL = 0x00001000

# Archivos que macOS crea solo (Finder): se ignoran si no estan en el manifest.
def es_basura_mac(nombre):
    return nombre == b".DS_Store" or nombre.startswith(b"._")


class ErrorKit(Exception):
    pass


class Terminado(BaseException):
    """SIGTERM/SIGHUP: se lanza como excepcion para que corran los 'finally' que
    borran los temporales (con SIGINT ya pasa lo mismo via KeyboardInterrupt)."""

    def __init__(self, signum):
        BaseException.__init__(self, signum)
        self.signum = signum


def _al_recibir_senal(signum, _frame):
    for s in (signal.SIGTERM, signal.SIGHUP):
        signal.signal(s, signal.SIG_IGN)  # una segunda senal no corta la limpieza
    raise Terminado(signum)


class senales_bloqueadas(object):
    """Bloquea SIGINT/SIGTERM/SIGHUP durante un tramo que no debe quedar a medias;
    una senal pendiente se entrega (y se convierte en excepcion) al salir."""

    def __enter__(self):
        self.viejo = None
        try:
            self.viejo = signal.pthread_sigmask(signal.SIG_BLOCK, {signal.SIGINT, signal.SIGTERM, signal.SIGHUP})
        except (AttributeError, OSError, ValueError):
            pass
        return self

    def __exit__(self, *a):
        if self.viejo is not None:
            signal.pthread_sigmask(signal.SIG_SETMASK, self.viejo)
        return False


def limpiar(ruta):
    """Borra una carpeta/archivo temporal sin que una senal la deje a medias."""
    with senales_bloqueadas():
        if os.path.isdir(ruta) and not os.path.islink(ruta):
            shutil.rmtree(ruta, ignore_errors=True)
        elif os.path.lexists(ruta):
            try:
                os.remove(ruta)
            except OSError:
                pass


def fallar(msg):
    raise ErrorKit(msg)


def decir(msg=""):
    print(msg, flush=True)


def mostrar(ruta):
    """Ruta (bytes) a texto imprimible sin reventar con bytes no UTF-8."""
    if isinstance(ruta, bytes):
        return ruta.decode("utf-8", "backslashreplace")
    return ruta


def fmt_modo(perm):
    """Permisos en octal con setuid/setgid/sticky: '0644', '0755', '04755', '06755', '01777'."""
    return "0%03o" % (perm & 0o7777)


def parse_modo(valor, contexto):
    """'0644', '644', '06755', '0o755' o con bits de tipo ('0100644') -> (perm, bits_tipo|None)."""
    if not isinstance(valor, str):
        fallar("%s: 'modo' debe ser texto octal, p. ej. \"0644\" o \"06755\"" % contexto)
    s = valor.strip().lower()
    if s.startswith("0o"):
        s = s[2:]
    if not s or not re.match(r"^[0-7]+$", s):
        fallar("%s: modo invalido %r (usa octal, p. ej. \"0644\")" % (contexto, valor))
    v = int(s, 8)
    if v > 0o177777:
        fallar("%s: modo fuera de rango %r" % (contexto, valor))
    return v & 0o7777, (v & 0o170000) or None


def padre(ruta):
    if ruta == b"/":
        return None
    p = ruta.rsplit(b"/", 1)[0]
    return p or b"/"


def ancestros(ruta):
    p = padre(ruta)
    while p is not None:
        yield p
        p = padre(p)


def unir(base, nombre):
    return (b"" if base == b"/" else base) + b"/" + nombre


def profundidad(ruta):
    return 0 if ruta == b"/" else ruta.count(b"/")


# ---------------------------------------------------------------- procesos

ENTORNO_C = dict(os.environ, LC_ALL="C", LANG="C", LANGUAGE="C")


def ejecutar(cmd, cwd=None, binario=False):
    """Ejecuta cmd; devuelve (codigo, salida stdout+stderr combinadas en orden)."""
    try:
        p = subprocess.run(cmd, cwd=cwd, stdout=subprocess.PIPE,
                           stderr=subprocess.STDOUT, env=ENTORNO_C)
    except OSError as ex:
        fallar("no se pudo ejecutar %s: %s" % (cmd[0], ex))
    if binario:
        return p.returncode, p.stdout
    return p.returncode, p.stdout.decode("utf-8", "replace")


def comprobar_herramientas():
    for h in (DEBUGFS, E2FSCK, DUMPE2FS):
        if not os.access(h, os.X_OK):
            fallar("no encuentro %s (define IMGKIT_E2FSPROGS con la carpeta sbin de e2fsprogs)" % h)


def md5_archivo(ruta):
    h = hashlib.md5()
    with open(ruta, "rb") as f:
        while True:
            b = f.read(1 << 20)
            if not b:
                break
            h.update(b)
    return h.hexdigest()


def copiar_con_md5(origen, destino):
    """Copia origen -> destino (que no debe existir) y devuelve (md5, tamano)."""
    h = hashlib.md5()
    n = 0
    with open(origen, "rb") as fi, open(destino, "xb") as fo:
        while True:
            b = fi.read(1 << 20)
            if not b:
                break
            h.update(b)
            fo.write(b)
            n += len(b)
    return h.hexdigest(), n


def escribir_json(ruta, datos):
    try:
        texto = json.dumps(datos, ensure_ascii=False, indent=1, sort_keys=False)
        crudo = texto.encode("utf-8")
    except UnicodeEncodeError:  # nombres no UTF-8 (surrogates): escapamos todo
        crudo = json.dumps(datos, ensure_ascii=True, indent=1).encode("ascii")
    tmp = ruta + ".tmp"
    with open(tmp, "wb") as f:
        f.write(crudo + b"\n")
    os.replace(tmp, ruta)


# ---------------------------------------------------------------- protecciones

def carpetas_protegidas():
    base = os.path.dirname(os.path.dirname(os.path.realpath(__file__)))
    res = [os.path.join(base, "particiones"), os.path.join(base, "respaldo_emmc")]
    extra = os.environ.get("IMGKIT_PROTEGIDOS", "")
    res.extend(d for d in extra.split(":") if d)
    return [os.path.realpath(d) for d in res]


# APFS (por defecto) no distingue mayusculas ni normalizacion Unicode, y una misma
# carpeta tiene varios caminos (/Users/... y /System/Volumes/Data/Users/...). Por eso
# las protecciones no comparan cadenas sino identidad (st_dev, st_ino) del ancestro
# existente, y como respaldo la cadena sin mayusculas y en NFD.

def _identidad(ruta):
    try:
        st = os.stat(ruta)
    except (OSError, ValueError):
        return None
    return (st.st_dev, st.st_ino)


def _clave_texto(ruta):
    return unicodedata.normalize("NFD", unicodedata.normalize("NFD", ruta).casefold())


def dentro_de(ruta, carpeta):
    """True si 'ruta' es 'carpeta' o queda debajo de ella (exista o no 'ruta'),
    escrita con cualquier combinacion de mayusculas, normalizacion o symlinks."""
    real = os.path.realpath(ruta)
    creal = os.path.realpath(carpeta)
    kc, kr = _clave_texto(creal).rstrip(os.sep), _clave_texto(real)
    if kc and (kr == kc or kr.startswith(kc + os.sep)):
        return True
    idc = _identidad(creal)
    if idc is None:
        return False
    actual = real
    while True:
        if _identidad(actual) == idc:
            return True
        sig = os.path.dirname(actual)
        if sig == actual:
            return False
        actual = sig


def misma_ruta(a, b):
    """True si 'a' y 'b' nombran la misma entrada (aunque no exista todavia)."""
    ra, rb = os.path.realpath(a), os.path.realpath(b)
    if _clave_texto(ra) == _clave_texto(rb):
        return True
    ia = _identidad(ra)
    if ia is not None and ia == _identidad(rb):
        return True
    pa = _identidad(os.path.dirname(ra))
    return pa is not None and pa == _identidad(os.path.dirname(rb)) and \
        _clave_texto(os.path.basename(ra)) == _clave_texto(os.path.basename(rb))


def en_protegida(ruta):
    """Carpeta protegida que contiene a 'ruta' o que es 'ruta' (o None)."""
    for d in carpetas_protegidas():
        if dentro_de(ruta, d):
            return d
    return None


def en_carpeta_kit(ruta):
    """True si 'ruta' cae en la carpeta del propio kit (herramientas/)."""
    return dentro_de(ruta, os.path.dirname(os.path.realpath(__file__)))


def originales_por_identidad(limite=20000):
    """(st_dev, st_ino) -> ruta de los archivos que hay en las carpetas protegidas."""
    res = {}
    for d in carpetas_protegidas():
        for raiz, _dirs, archivos in os.walk(d):
            for f in archivos:
                i = _identidad(os.path.join(raiz, f))
                if i is not None:
                    res.setdefault(i, os.path.join(raiz, f))
                if len(res) >= limite:
                    return res
    return res


def motivo_original(ruta, origen_manifest=None):
    """Devuelve por que 'ruta' cuenta como original (o None si no lo es)."""
    d = en_protegida(ruta)
    if d:
        return "esta dentro de la carpeta protegida %s" % d
    if origen_manifest and misma_ruta(ruta, origen_manifest):
        return "es (un enlace a) la imagen original del manifest"
    try:
        st = os.stat(ruta)
    except (OSError, ValueError):
        return None
    orig = originales_por_identidad().get((st.st_dev, st.st_ino))
    if orig:
        return "es un enlace a %s, que esta en una carpeta protegida" % orig
    if not (st.st_mode & 0o222):
        return "es de solo lectura (chmod 444): se trata como original"
    return None


# ---------------------------------------------------------------- dumpe2fs / e2fsck

def leer_dumpe2fs(img):
    codigo, out = ejecutar([DUMPE2FS, "-h", img])
    if codigo != 0 or "Filesystem magic number" not in out:
        return None, out
    campos = {}
    for linea in out.splitlines():
        m = re.match(r"^([A-Za-z][^:]*):\s*(.*?)\s*$", linea)
        if m and m.group(1) not in campos:
            campos[m.group(1)] = m.group(2)
    return campos, out


def lista_features(campos):
    return [f for f in campos.get("Filesystem features", "").split() if f != "(none)"]


def describir_e2fsck(c):
    if c == 0:
        return "0 (limpio)"
    partes = []
    for bit, txt in ((1, "corrigio errores/reprodujo journal"), (2, "pide reiniciar"),
                     (4, "errores SIN corregir"), (8, "error operativo"),
                     (16, "error de uso"), (32, "cancelado"), (128, "error de biblioteca")):
        if c & bit:
            partes.append(txt)
    return "%d (%s)" % (c, ", ".join(partes))


def resumen_e2fsck(out):
    """Lineas relevantes de la salida de e2fsck (sin el banner ni 'Pass N')."""
    res = []
    for l in out.splitlines():
        s = l.strip()
        if not s or s.startswith("e2fsck ") or re.match(r"^Pass \d", s):
            continue
        res.append(s)
    return res


def e2fsck_fy_aceptable(c):
    return (c & ~3) == 0


def sniff_fat(img):
    try:
        with open(img, "rb") as f:
            b = f.read(512)
    except OSError:
        return None
    if len(b) < 512 or b[510:512] != b"\x55\xaa":
        return None
    if b[82:90] == b"FAT32   ":
        return "FAT32"
    if b[54:62] in (b"FAT12   ", b"FAT16   ", b"FAT     "):
        return b[54:62].decode().strip()
    return None


# ---------------------------------------------------------------- lector ext2/3 propio
# Lector de solo lectura en Python puro. Sirve para el manifest y, sobre todo,
# para verificar de forma independiente lo que hizo debugfs.

class Inodo(object):
    __slots__ = ("numero", "modo", "uid", "gid", "tamano", "atime", "ctime",
                 "mtime", "enlaces", "bloques512", "flags", "i_block",
                 "i_block_crudo", "file_acl")

    @property
    def tipo(self):
        return TIPO_POR_MODO.get(self.modo & 0o170000)


class LectorExt(object):
    def __init__(self, ruta):
        self.ruta = ruta
        self.fd = os.open(ruta, os.O_RDONLY)
        try:
            self._superbloque()
        except Exception:
            os.close(self.fd)
            raise

    def __enter__(self):
        return self

    def __exit__(self, *a):
        os.close(self.fd)

    def _pread(self, n, off):
        d = os.pread(self.fd, n, off)
        if len(d) != n:
            fallar("lectura corta en %s (offset %d)" % (self.ruta, off))
        return d

    def _superbloque(self):
        sb = self._pread(1024, 1024)
        if struct.unpack_from("<H", sb, 0x38)[0] != 0xEF53:
            fallar("%s no es un sistema de archivos ext2/3/4" % self.ruta)
        (self.n_inodos, self.n_bloques, _, _, _, self.primer_bloque,
         log_bs) = struct.unpack_from("<7I", sb, 0)
        self.bs = 1024 << log_bs
        self.bloques_por_grupo = struct.unpack_from("<I", sb, 0x20)[0]
        self.inodos_por_grupo = struct.unpack_from("<I", sb, 0x28)[0]
        rev = struct.unpack_from("<I", sb, 0x4C)[0]
        if rev == 0:
            self.tam_inodo = 128
            self.incompat = self.ro_compat = 0
        else:
            self.tam_inodo = struct.unpack_from("<H", sb, 0x58)[0]
            _, self.incompat, self.ro_compat = struct.unpack_from("<3I", sb, 0x5C)
        no_sop = self.incompat & ~INCOMPAT_SOPORTADO
        if no_sop:
            fallar("%s usa features incompat no soportadas (0x%x): solo ext2/ext3 clasicos" %
                   (self.ruta, no_sop))
        self.con_tipo = bool(self.incompat & 0x0002)
        self.huge_file = bool(self.ro_compat & 0x0008)
        n_grupos = (self.n_bloques - self.primer_bloque + self.bloques_por_grupo - 1) \
            // self.bloques_por_grupo
        gdt = self._pread(32 * n_grupos, (self.primer_bloque + 1) * self.bs)
        self.tablas = [struct.unpack_from("<I", gdt, 32 * g + 8)[0] for g in range(n_grupos)]
        self.ptrs = self.bs // 4

    def inodo(self, numero):
        if not 1 <= numero <= self.n_inodos:
            fallar("inodo fuera de rango: %d" % numero)
        g, i = divmod(numero - 1, self.inodos_por_grupo)
        raw = self._pread(128, self.tablas[g] * self.bs + i * self.tam_inodo)
        n = Inodo()
        n.numero = numero
        (n.modo, uid_lo, tam_lo, n.atime, n.ctime, n.mtime, _dtime, gid_lo,
         n.enlaces, bloques_lo, n.flags) = struct.unpack_from("<HHIIIIIHHII", raw, 0)
        n.i_block = struct.unpack_from("<15I", raw, 0x28)
        n.i_block_crudo = raw[0x28:0x28 + 60]
        _gen, acl_lo, tam_hi = struct.unpack_from("<III", raw, 0x64)
        bloques_hi, acl_hi, uid_hi, gid_hi = struct.unpack_from("<4H", raw, 0x74)
        n.uid = uid_lo | (uid_hi << 16)
        n.gid = gid_lo | (gid_hi << 16)
        n.file_acl = acl_lo | (acl_hi << 32)
        if (n.modo & 0o170000) == 0o040000:
            n.tamano = tam_lo  # en directorios el campo alto es i_dir_acl
        else:
            n.tamano = tam_lo | (tam_hi << 32)
        n.bloques512 = bloques_lo | ((bloques_hi << 32) if self.huge_file else 0)
        return n

    def _expandir(self, bloque, nivel, cuantos):
        cuantos = min(cuantos, self.ptrs ** nivel)
        if bloque == 0:
            return [0] * cuantos
        if bloque >= self.n_bloques:
            fallar("puntero indirecto fuera de rango: %d" % bloque)
        ptrs = struct.unpack("<%dI" % self.ptrs, self._pread(self.bs, bloque * self.bs))
        if nivel == 1:
            return list(ptrs[:cuantos])
        res = []
        sub = self.ptrs ** (nivel - 1)
        for p in ptrs:
            falta = cuantos - len(res)
            if falta <= 0:
                break
            res.extend(self._expandir(p, nivel - 1, min(sub, falta)))
        return res

    def lista_bloques(self, n):
        if n.flags & (EXT4_EXTENTS_FL | EXT4_INLINE_DATA_FL):
            fallar("el inodo %d usa extents/inline_data: no soportado" % n.numero)
        total = (n.tamano + self.bs - 1) // self.bs
        res = list(n.i_block[:min(total, 12)])
        nivel = 1
        for idx in (12, 13, 14):
            falta = total - len(res)
            if falta <= 0:
                break
            res.extend(self._expandir(n.i_block[idx], nivel, falta))
            nivel += 1
        if len(res) < total:
            fallar("inodo %d demasiado grande para el mapa de bloques" % n.numero)
        for b in res:
            if b >= self.n_bloques:
                fallar("bloque fuera de rango en inodo %d: %d" % (n.numero, b))
        return res

    def contenido(self, n):
        bloques = self.lista_bloques(n)
        restante = n.tamano
        i = 0
        while i < len(bloques) and restante > 0:
            b = bloques[i]
            j = i + 1
            if b == 0:
                while j < len(bloques) and bloques[j] == 0 and j - i < 1024:
                    j += 1
                datos = bytes((j - i) * self.bs)
            else:
                while j < len(bloques) and bloques[j] == bloques[j - 1] + 1 and j - i < 1024:
                    j += 1
                datos = self._pread((j - i) * self.bs, b * self.bs)
            if len(datos) > restante:
                datos = datos[:restante]
            restante -= len(datos)
            yield datos
            i = j

    def md5(self, n):
        h = hashlib.md5()
        for d in self.contenido(n):
            h.update(d)
        return h.hexdigest()

    def destino_symlink(self, n):
        ea = (self.bs // 512) if n.file_acl else 0
        if n.bloques512 - ea == 0:  # symlink rapido (criterio del kernel ext3)
            if n.tamano > 60:
                fallar("symlink rapido con tamano invalido (inodo %d)" % n.numero)
            return bytes(n.i_block_crudo[:n.tamano])
        return b"".join(self.contenido(n))

    def dispositivo(self, n):
        if n.i_block[0]:
            v = n.i_block[0]
            return [(v >> 8) & 0xff, v & 0xff]
        v = n.i_block[1]
        return [(v & 0xfff00) >> 8, (v & 0xff) | ((v >> 12) & 0xfff00)]

    def xattrs(self, n):
        if not n.file_acl:
            return None
        if n.file_acl >= self.n_bloques:
            fallar("bloque de xattr fuera de rango (inodo %d)" % n.numero)
        b = self._pread(self.bs, n.file_acl * self.bs)
        if struct.unpack_from("<I", b, 0)[0] != 0xEA020000:
            fallar("bloque de atributos extendidos invalido (inodo %d)" % n.numero)
        res = {}
        off = 32
        while off + 4 <= self.bs and struct.unpack_from("<I", b, off)[0] != 0:
            if off + 16 > self.bs:
                fallar("xattr truncado (inodo %d)" % n.numero)
            nlen, nidx, voff, vinum, vsize = struct.unpack_from("<BBHII", b, off)
            if vinum:
                fallar("xattr en inodo aparte (ea_inode): no soportado")
            nombre = PREFIJOS_XATTR.get(nidx, ("?%d." % nidx).encode()) + b[off + 16:off + 16 + nlen]
            res[nombre] = b[voff:voff + vsize]
            off += (16 + nlen + 3) & ~3
        return res

    def entradas_directorio(self, n):
        datos = b"".join(self.contenido(n))
        if len(datos) % self.bs:
            fallar("directorio con tamano no multiplo del bloque (inodo %d)" % n.numero)
        res = []
        for base in range(0, len(datos), self.bs):
            off = 0
            while off < self.bs:
                if off + 8 > self.bs:
                    fallar("entrada de directorio truncada (inodo %d)" % n.numero)
                ino, rec_len = struct.unpack_from("<IH", datos, base + off)
                if self.con_tipo:
                    nlen = datos[base + off + 6]
                else:
                    nlen = struct.unpack_from("<H", datos, base + off + 6)[0]
                if rec_len < 8 or rec_len % 4 or off + rec_len > self.bs or 8 + nlen > rec_len:
                    fallar("entrada de directorio corrupta (inodo %d)" % n.numero)
                if ino:
                    nombre = bytes(datos[base + off + 8:base + off + 8 + nlen])
                    if nombre not in (b".", b".."):
                        if not nombre or b"/" in nombre or b"\0" in nombre:
                            fallar("nombre invalido en directorio (inodo %d)" % n.numero)
                        res.append((nombre, ino))
                off += rec_len
        return res

    def recorrer(self):
        """dict ruta(bytes) -> Inodo de todo el arbol a partir de la raiz (inodo 2)."""
        raiz = self.inodo(2)
        if raiz.tipo != "directorio":
            fallar("el inodo raiz no es un directorio")
        res = {b"/": raiz}
        pila = [(b"/", raiz)]
        vistos = {2}
        while pila:
            ruta, nodo = pila.pop()
            for nombre, ino in self.entradas_directorio(nodo):
                r = unir(ruta, nombre)
                h = self.inodo(ino)
                if h.tipo is None:
                    fallar("tipo de inodo desconocido en %s" % mostrar(r))
                if h.enlaces == 0:
                    fallar("%s apunta al inodo %d que tiene 0 enlaces" % (mostrar(r), ino))
                res[r] = h
                if h.tipo == "directorio":
                    if ino in vistos:
                        fallar("directorio con mas de un nombre (inodo %d)" % ino)
                    vistos.add(ino)
                    pila.append((r, h))
        return res


def entrada_de_inodo(L, n, con_md5=True):
    e = {"tipo": n.tipo, "modo": fmt_modo(n.modo), "uid": n.uid, "gid": n.gid,
         "tamano": n.tamano, "mtime": n.mtime, "inodo": n.numero, "enlaces": n.enlaces}
    if n.flags:
        e["flags"] = n.flags
    if n.tipo == "archivo":
        if con_md5:
            e["md5"] = L.md5(n)
    elif n.tipo == "symlink":
        e["destino"] = os.fsdecode(L.destino_symlink(n))
    elif n.tipo in ("dispositivo_caracter", "dispositivo_bloque"):
        e["dispositivo"] = L.dispositivo(n)
    if n.file_acl:
        xa = L.xattrs(n)
        e["xattrs"] = dict((os.fsdecode(k), base64.b64encode(v).decode("ascii"))
                           for k, v in sorted(xa.items()))
    return e


def listar_imagen(img):
    """Lee toda la imagen con el lector propio: dict ruta -> entrada (estilo manifest)."""
    with LectorExt(img) as L:
        nodos = L.recorrer()
        return dict((r, entrada_de_inodo(L, n)) for r, n in nodos.items())


# ---------------------------------------------------------------- guiones de debugfs

def q(b):
    """Cita un argumento para el parser 'ss' de debugfs: comillas dobles, "" = comilla."""
    if b"\n" in b or b"\r" in b or b"\0" in b:
        fallar("no se puede pasar a debugfs un nombre con salto de linea/retorno/NUL: %r" % b)
    return b'"' + b.replace(b'"', b'""') + b'"'


class Guion(object):
    """Lista de comandos de debugfs con el tipo de salida esperado para cada uno."""

    def __init__(self):
        self.lineas = []

    def agregar(self, partes, esperado):
        linea = b" ".join(partes)
        if len(linea) > MAX_LINEA_DEBUGFS:
            fallar("comando de debugfs demasiado largo (%d bytes; maximo %d por el BUFSIZ de macOS): %s..." %
                   (len(linea), MAX_LINEA_DEBUGFS, mostrar(linea[:120])))
        if b"\n" in linea or b"\r" in linea or linea.startswith(b"#"):
            fallar("comando de debugfs invalido: %r" % linea[:120])
        self.lineas.append((linea, esperado))

    def sif(self, ruta, campo, valor):
        self.agregar([b"sif", q(ruta), campo, valor], "silencio")

    def __len__(self):
        return len(self.lineas)


RE_ALLOC = re.compile(rb"^Allocated inode: (\d+)$")
RE_LS_P = re.compile(rb"^/(\d+)/([0-7]+)/(-?\d+)/(-?\d+)/(.*)/(\d*)/$")


def correr_guion(img, guion, cwd, escritura):
    """Corre el guion con debugfs -f y valida la salida de cada comando.
    Devuelve la lista de salidas (lista de lineas bytes) por comando."""
    ruta = os.path.join(cwd, "guion.debugfs")
    with open(ruta, "wb") as f:
        for linea, _ in guion.lineas:
            f.write(linea + b"\n")
    cmd = [DEBUGFS] + (["-w"] if escritura else []) + ["-f", "guion.debugfs", img]
    codigo, out = ejecutar(cmd, cwd=cwd, binario=True)
    lineas = out.split(b"\n")
    if lineas and lineas[-1] == b"":
        lineas.pop()
    preambulo, salidas = [], []
    k = 0
    for l in lineas:
        if k < len(guion.lineas) and l == b"debugfs: " + guion.lineas[k][0]:
            salidas.append([])
            k += 1
        elif not salidas:
            preambulo.append(l)
        else:
            salidas[-1].append(l)
    errores = []
    for l in preambulo:
        if l.strip() and not re.match(rb"^debugfs \d+\.\d+", l):
            errores.append("al abrir: " + mostrar(l))
    if k != len(guion.lineas):
        errores.append("debugfs solo ejecuto %d de %d comandos" % (k, len(guion.lineas)))
    for (linea, esperado), sal in zip(guion.lineas, salidas):
        utiles = [l for l in sal if l.strip()]
        if esperado == "write":
            ok = len(utiles) == 1 and RE_ALLOC.match(utiles[0])
        elif esperado == "ls":
            ok = all(RE_LS_P.match(l) for l in utiles)
        else:  # silencio, rm, dump
            ok = not utiles
        if not ok:
            errores.append("%s -> %s" % (mostrar(linea), " | ".join(mostrar(l) for l in utiles) or "(sin salida)"))
    if codigo != 0:
        errores.append("debugfs termino con codigo %d" % codigo)
    if errores:
        msg = "\n  ".join(errores[:40])
        if len(errores) > 40:
            msg += "\n  ... (%d errores mas)" % (len(errores) - 40)
        fallar("debugfs reporto problemas:\n  " + msg)
    return salidas


def verificar_con_debugfs(img, entradas, cwd):
    """Cruza el listado del lector propio con 'ls -p' de debugfs (inodo, modo
    completo, uid, gid y tamano de cada entrada). Devuelve lista de diferencias."""
    hijos = {}
    for r in entradas:
        if r != b"/":
            hijos.setdefault(padre(r), {})[r.rsplit(b"/", 1)[1]] = entradas[r]
    dirs = sorted((e["inodo"], r) for r, e in entradas.items() if e["tipo"] == "directorio")
    g = Guion()
    for ino, _r in dirs:
        g.agregar([b"ls", b"-p", b"<%d>" % ino], "ls")
    salidas = correr_guion(img, g, cwd, escritura=False)
    dif = []
    for (ino, r), sal in zip(dirs, salidas):
        vistos = {}
        for l in sal:
            m = RE_LS_P.match(l)
            if not m:
                continue
            nombre = m.group(5)
            # ls incluye las entradas vacias (inodo 0) de bloques sin usar, p. ej. lost+found
            if nombre in (b".", b"..") or int(m.group(1)) == 0:
                continue
            vistos[nombre] = (int(m.group(1)), int(m.group(2), 8),
                              int(m.group(3)) & 0xFFFFFFFF, int(m.group(4)) & 0xFFFFFFFF, m.group(6))
        esperados = hijos.get(r, {})
        if set(vistos) != set(esperados):
            dif.append("%s: nombres distintos lector vs debugfs (%s / %s)" % (
                mostrar(r), sorted(mostrar(x) for x in set(esperados) - set(vistos)),
                sorted(mostrar(x) for x in set(vistos) - set(esperados))))
            continue
        for nombre, v in vistos.items():
            e = esperados[nombre]
            modo = MODO_POR_TIPO[e["tipo"]] | int(e["modo"], 8)
            tam = b"" if e["tipo"] == "directorio" else (b"%d" % e["tamano"])
            if v != (e["inodo"], modo, e["uid"], e["gid"], tam):
                dif.append("%s: lector %r vs debugfs %r" % (
                    mostrar(unir(r, nombre)), (e["inodo"], oct(modo), e["uid"], e["gid"], tam), v))
    return dif


# ---------------------------------------------------------------- base comun

def preparar_base(origen, destino, md5_esperado=None):
    """Copia la imagen original a 'destino' verificando md5 y corre e2fsck -fy en
    la copia (reproduce el journal). El original solo se lee."""
    md5_copia, tam = copiar_con_md5(origen, destino)
    if md5_esperado and md5_copia != md5_esperado:
        fallar("el md5 de %s es %s pero el manifest dice %s: la imagen original cambio" %
               (origen, md5_copia, md5_esperado))
    if md5_archivo(destino) != md5_copia:
        fallar("la copia temporal %s no coincide con el original" % destino)
    codigo, out = ejecutar([E2FSCK, "-fy", destino])
    if not e2fsck_fy_aceptable(codigo):
        fallar("e2fsck -fy fallo sobre la copia temporal: %s\n%s" % (describir_e2fsck(codigo), out))
    return md5_copia, tam, codigo, out


# ---------------------------------------------------------------- info

def cmd_info(a):
    comprobar_herramientas()
    img = os.path.abspath(a.img)
    if not os.path.isfile(img):
        fallar("no existe la imagen %s" % img)
    campos, out = leer_dumpe2fs(img)
    decir("Imagen: %s (%d bytes)" % (img, os.path.getsize(img)))
    if campos is None:
        fat = sniff_fat(img)
        if fat:
            decir("Tipo: %s (no es ext2/3/4). Usa: imgkit montar-fat %s <punto>" % (fat, a.img))
            return 0
        fallar("no es ext2/3/4 ni FAT reconocible:\n%s" % out.strip())
    feats = lista_features(campos)
    nr = "needs_recovery" in feats
    tipo = "ext4" if {"extent", "extents", "64bit", "flex_bg", "huge_file"} & set(feats) else (
        "ext3" if "has_journal" in feats else "ext2")
    bs = int(campos.get("Block size", "0") or 0)
    nb = int(campos.get("Block count", "0") or 0)
    fb = int(campos.get("Free blocks", "0") or 0)
    ni = int(campos.get("Inode count", "0") or 0)
    fi = int(campos.get("Free inodes", "0") or 0)
    decir("Tipo: %s   Etiqueta: %s   UUID: %s" % (tipo, campos.get("Filesystem volume name"),
                                                   campos.get("Filesystem UUID")))
    decir("Features: %s" % " ".join(feats))
    decir("Flags: %s   Opciones de montaje por defecto: %s" % (
        campos.get("Filesystem flags", ""), campos.get("Default mount options", "")))
    decir("Estado: %s   needs_recovery: %s" % (
        campos.get("Filesystem state"),
        "SI (journal con transacciones sin aplicar: se montaba en vivo)" if nr else "no"))
    decir("Bloques: %d de %d bytes, libres %d (%.1f%%, %.1f MiB)" % (
        nb, bs, fb, 100.0 * fb / nb if nb else 0, fb * bs / 1048576.0))
    decir("Inodos: %d de %s bytes, libres %d, usados %d" % (ni, campos.get("Inode size"), fi, ni - fi))
    decir("Montajes: %s/%s   Ultimo montaje: %s   Ultima escritura: %s   Ultima revision: %s" % (
        campos.get("Mount count"), campos.get("Maximum mount count"), campos.get("Last mount time"),
        campos.get("Last write time"), campos.get("Last checked")))
    if "has_journal" in feats:
        decir("Journal: %s, features %s, secuencia %s, inicio %s" % (
            campos.get("Total journal size"), campos.get("Journal features"),
            campos.get("Journal sequence"), campos.get("Journal start")))
    no_sop = sorted(set(feats) - FEATURES_PERMITIDAS)
    if no_sop:
        decir("AVISO: features fuera de lo que soporta extraer/empacar: %s" % " ".join(no_sop))
    decir("")
    if not nr:
        codigo, out = ejecutar([E2FSCK, "-fn", img])  # -n abre en solo lectura
        decir("e2fsck -fn (sobre la imagen, solo lectura): %s" % describir_e2fsck(codigo))
        for l in resumen_e2fsck(out):
            decir("  " + l)
        return 0
    tmp = tempfile.mkdtemp(prefix="imgkit_info_")
    try:
        copia = os.path.join(tmp, "copia.img")
        decir("Hay needs_recovery: trabajo sobre una copia temporal (el original no se escribe).")
        md5, _tam = copiar_con_md5(img, copia)
        decir("md5 de la imagen: %s" % md5)
        c1, o1 = ejecutar([E2FSCK, "-fn", copia])
        decir("e2fsck -fn sobre la copia SIN reproducir el journal: %s" % describir_e2fsck(c1))
        for l in resumen_e2fsck(o1):
            decir("  " + l)
        c2, o2 = ejecutar([E2FSCK, "-fy", copia])
        decir("e2fsck -fy sobre la copia (reproduce el journal): %s" % describir_e2fsck(c2))
        for l in resumen_e2fsck(o2):
            decir("  " + l)
        c3, o3 = ejecutar([E2FSCK, "-fn", copia])
        decir("e2fsck -fn sobre la copia CON el journal aplicado: %s" % describir_e2fsck(c3))
        for l in resumen_e2fsck(o3):
            decir("  " + l)
        c2campos, _ = leer_dumpe2fs(copia)
        if c2campos:
            decir("Tras aplicar el journal: bloques libres %s, inodos libres %s, features: %s" % (
                c2campos.get("Free blocks"), c2campos.get("Free inodes"),
                " ".join(lista_features(c2campos))))
    finally:
        limpiar(tmp)
    return 0


# ---------------------------------------------------------------- extraer

def sensibilidad_fs(directorio):
    """(distingue_mayusculas, distingue_normalizacion_unicode) del FS del Mac."""
    d = tempfile.mkdtemp(prefix=".imgkit_caso_", dir=directorio)
    try:
        open(os.path.join(d, "a"), "w").close()
        mayus = not os.path.exists(os.path.join(d, "A"))
        open(os.path.join(d, unicodedata.normalize("NFC", u"é")), "w").close()
        norm = not os.path.exists(os.path.join(d, unicodedata.normalize("NFD", u"é")))
    finally:
        limpiar(d)
    return mayus, norm


def clave_nombre(s, mayus, norm):
    if not norm:
        s = unicodedata.normalize("NFD", s)
    if not mayus:
        s = s.casefold()
    if not norm:
        s = unicodedata.normalize("NFD", s)
    return s


def detectar_choques(rutas, mayus, norm):
    """Devuelve (omitidos{ruta: motivo}, choques[(dir, [nombres])])."""
    hijos = {}
    for r in rutas:
        if r != b"/":
            p, nombre = r.rsplit(b"/", 1)
            hijos.setdefault(p or b"/", []).append(nombre)
    omitidos, choques = {}, []
    for p in sorted(hijos):
        grupos = {}
        for nb in sorted(hijos[p]):
            try:
                s = nb.decode("utf-8")
            except UnicodeDecodeError:
                omitidos[unir(p, nb)] = "nombre no es UTF-8 valido (APFS no lo admite)"
                continue
            grupos.setdefault(clave_nombre(s, mayus, norm), []).append(nb)
        for g in grupos.values():
            if len(g) > 1:
                choques.append((p, g))
                for nb in g[1:]:
                    omitidos[unir(p, nb)] = "choque de mayusculas/normalizacion con %s" % mostrar(unir(p, g[0]))
    for r in rutas:
        if r not in omitidos:
            for an in ancestros(r):
                if an in omitidos:
                    omitidos[r] = "dentro de %s, que no se extrajo" % mostrar(an)
                    break
    return omitidos, choques


def modo_mac(e):
    """Permisos que se ponen en el Mac: solo orientativos y siempre editables."""
    perm = int(e["modo"], 8) & 0o755
    return perm | (0o700 if e["tipo"] == "directorio" else 0o600)


def cmd_extraer(a):
    comprobar_herramientas()
    img = os.path.abspath(a.img)
    dest = os.path.abspath(a.dir)
    if not os.path.isfile(img):
        fallar("no existe la imagen %s" % img)
    if os.path.exists(dest) and not os.path.isdir(dest):
        fallar("%s existe y no es una carpeta" % dest)
    prot = en_protegida(dest)
    if prot:
        fallar("me niego a escribir en %s: esta dentro de la carpeta protegida %s" % (dest, prot))
    if en_carpeta_kit(dest):
        fallar("me niego a escribir en %s: es la carpeta del propio kit (usa trabajo/)" % dest)
    arbol = os.path.join(dest, "arbol")
    man = os.path.join(dest, "manifest.json")
    if os.path.lexists(arbol) or os.path.lexists(man):
        fallar("%s ya tiene arbol/ o manifest.json; borralos o usa otra carpeta" % dest)
    campos, out = leer_dumpe2fs(img)
    if campos is None:
        fat = sniff_fat(img)
        if fat:
            fallar("%s es %s, no ext2/3: usa 'imgkit montar-fat'" % (img, fat))
        fallar("%s no es ext2/3/4:\n%s" % (img, out.strip()))
    feats = lista_features(campos)
    no_sop = sorted(set(feats) - FEATURES_PERMITIDAS)
    if no_sop:
        fallar("features no soportadas por imgkit: %s" % " ".join(no_sop))
    # Carpetas que crea extraer: si falla se quitan (solo si quedaron vacias).
    creadas = []
    x = dest
    while not os.path.lexists(x) and os.path.dirname(x) != x:
        creadas.append(x)
        x = os.path.dirname(x)
    tmp = None
    exito = False
    try:
        try:
            os.makedirs(dest, exist_ok=True)
            tmp = tempfile.mkdtemp(prefix=".imgkit_tmp_", dir=dest)
        except OSError as ex:
            fallar("no puedo escribir en %s: %s" % (dest, ex.strerror or ex))
        cuenta, n_omit = _extraer_en(a, img, dest, arbol, man, campos, feats, tmp)
        exito = True
    finally:
        if tmp:
            limpiar(tmp)
        if not exito:
            for c in creadas:  # de la mas profunda a la mas alta
                try:
                    os.rmdir(c)
                except OSError:
                    break
    decir("Listo: %s" % ", ".join("%d %s" % (v, k) for k, v in sorted(cuenta.items())))
    decir("  arbol:    %s" % arbol)
    decir("  manifest: %s" % man)
    if n_omit:
        decir("  %d entradas no extraidas (especiales o choques); siguen en el manifest y empacar las conserva." % n_omit)
    return 0


def _extraer_en(a, img, dest, arbol, man, campos, feats, tmp):
    """Trabajo de extraer sobre la carpeta temporal 'tmp'. Si falla borra lo que
    haya creado (arbol/ y manifest.json.tmp). Devuelve (conteo, no_extraidas)."""
    arbol_creado = False
    try:
        decir("Copiando %s a una copia temporal y calculando md5..." % img)
        base = os.path.join(tmp, "base.img")
        md5_origen, tam, c_fsck, o_fsck = preparar_base(img, base)
        decir("md5 origen: %s" % md5_origen)
        decir("e2fsck -fy en la copia: %s%s" % (
            describir_e2fsck(c_fsck), " (journal reproducido)" if "needs_recovery" in feats else ""))
        base_campos, _ = leer_dumpe2fs(base)
        with LectorExt(base) as L:
            nodos = L.recorrer()
            mayus, norm = sensibilidad_fs(dest)
            omitidos, choques = detectar_choques(list(nodos), mayus, norm)
            if omitidos:
                lineas = []
                for p, g in choques:
                    lineas.append("  en %s: %s" % (mostrar(p), ", ".join(mostrar(x) for x in g)))
                for r in sorted(omitidos):
                    if "UTF-8" in omitidos[r]:
                        lineas.append("  %s: %s" % (mostrar(r), omitidos[r]))
                if not a.forzar:
                    fallar("hay nombres que no se pueden crear tal cual en este Mac (distingue mayusculas: %s, "
                           "distingue normalizacion Unicode: %s); no extraigo nada:\n%s\n"
                           "Usa --forzar para extraer omitiendo esos nombres (quedan en el manifest como "
                           "no_extraido y empacar los conserva intactos)." % (
                               "si" if mayus else "no", "si" if norm else "no", "\n".join(lineas)))
                decir("AVISO --forzar: se omiten %d rutas por choques de nombres:" % len(omitidos))
                for l in lineas:
                    decir(l)
                for r in sorted(omitidos):
                    decir("  omitida: %s (%s)" % (mostrar(r), omitidos[r]))
            decir("Leyendo %d entradas y calculando md5..." % len(nodos))
            entradas = dict((r, entrada_de_inodo(L, n)) for r, n in nodos.items())
        for r, motivo in omitidos.items():
            entradas[r]["no_extraido"] = motivo
        for r, e in entradas.items():
            if e["tipo"] in ESPECIALES and "no_extraido" not in e:
                e["no_extraido"] = "archivo especial (%s): no se puede crear en el Mac" % e["tipo"]

        # Cruce independiente de metadatos con debugfs.
        dif = verificar_con_debugfs(base, entradas, tmp)
        if dif:
            fallar("el lector propio y debugfs no coinciden:\n  " + "\n  ".join(dif[:30]))

        # Volcado del contenido con debugfs (un dump por inodo, a nombres numericos).
        stg = os.path.join(tmp, "stg")
        os.mkdir(stg)
        md5_ino = {}
        rutas_ino = {}
        for r in sorted(entradas):
            e = entradas[r]
            if e["tipo"] == "archivo":
                md5_ino[e["inodo"]] = e["md5"]
                if "no_extraido" not in e:
                    rutas_ino.setdefault(e["inodo"], []).append(r)
        g = Guion()
        for ino in sorted(rutas_ino):
            g.agregar([b"dump", b"<%d>" % ino, b"stg/%d" % ino], "silencio")
        if len(g):
            correr_guion(base, g, tmp, escritura=False)
        for ino in sorted(rutas_ino):
            m = md5_archivo(os.path.join(stg, "%d" % ino))
            if m != md5_ino[ino]:
                fallar("el contenido del inodo %d difiere entre debugfs (%s) y el lector propio (%s)" %
                       (ino, m, md5_ino[ino]))
        nombres_ino = {}
        for r, e in entradas.items():
            if e["tipo"] != "directorio":
                nombres_ino[e["inodo"]] = nombres_ino.get(e["inodo"], 0) + 1
        for r, e in entradas.items():
            if e["tipo"] != "directorio" and nombres_ino[e["inodo"]] != e["enlaces"]:
                decir("AVISO: %s: el inodo %d tiene %d enlaces pero %d nombres" % (
                    mostrar(r), e["inodo"], e["enlaces"], nombres_ino[e["inodo"]]))

        # Construccion del arbol.
        decir("Creando %s ..." % arbol)
        os.mkdir(arbol, 0o700)
        arbol_creado = True
        ab = os.fsencode(arbol)
        sb = os.fsencode(stg)
        primero = {}
        orden = sorted(r for r in entradas if r != b"/" and "no_extraido" not in entradas[r])
        for r in orden:
            e = entradas[r]
            d = ab + r
            if e["tipo"] == "directorio":
                os.mkdir(d, 0o700)
            elif e["tipo"] == "archivo":
                ino = e["inodo"]
                if ino in primero:
                    os.link(primero[ino], d)
                else:
                    os.rename(sb + b"/%d" % ino, d)
                    primero[ino] = d
            elif e["tipo"] == "symlink":
                os.symlink(os.fsencode(e["destino"]), d)
        for r in orden:
            e = entradas[r]
            d = ab + r
            if e["tipo"] == "archivo":
                os.chmod(d, modo_mac(e))
                os.utime(d, (e["mtime"], e["mtime"]))
            elif e["tipo"] == "symlink":
                try:
                    os.utime(d, (e["mtime"], e["mtime"]), follow_symlinks=False)
                except (NotImplementedError, OSError):
                    pass
        for r in sorted((x for x in orden if entradas[x]["tipo"] == "directorio"),
                        key=profundidad, reverse=True) + [b"/"]:
            e = entradas[r]
            d = ab + (r if r != b"/" else b"")
            os.chmod(d, modo_mac(e))
            os.utime(d, (e["mtime"], e["mtime"]))

        # Comprobacion del arbol creado contra lo esperado.
        mac, _ign, otros, ilegibles = recorrer_mac(ab, entradas)
        esperadas = set(orden) | {b"/"}
        if set(mac) != esperadas or otros or ilegibles:
            fallar("el arbol extraido no coincide con la imagen (faltan %d, sobran %d)" % (
                len(esperadas - set(mac)), len(set(mac) - esperadas)))
        for r in orden:
            e = entradas[r]
            if e["tipo"] != mac[r].tipo:
                fallar("tipo distinto tras extraer %s" % mostrar(r))
            if e["tipo"] == "symlink" and mac[r].destino != os.fsencode(e["destino"]):
                fallar("destino de symlink distinto tras extraer %s" % mostrar(r))
            if e["tipo"] == "archivo" and mac[r].st.st_size != e["tamano"]:
                fallar("tamano distinto tras extraer %s" % mostrar(r))

        cuenta = {}
        for e in entradas.values():
            cuenta[e["tipo"]] = cuenta.get(e["tipo"], 0) + 1
        manifest = {
            "formato": FORMATO_MANIFEST,
            "herramienta": "imgkit %s" % VERSION,
            "creado": time.strftime("%Y-%m-%d %H:%M:%S"),
            "origen": {"ruta": img, "md5": md5_origen, "tamano": tam},
            "fs": {
                "features": feats,
                "needs_recovery_en_origen": "needs_recovery" in feats,
                "tamano_bloque": int(campos.get("Block size", "0")),
                "etiqueta": campos.get("Filesystem volume name"),
                "uuid": campos.get("Filesystem UUID"),
                "bloques_libres": int(base_campos.get("Free blocks", "0")) if base_campos else None,
                "inodos_libres": int(base_campos.get("Free inodes", "0")) if base_campos else None,
            },
            "e2fsck_fy": {"codigo": c_fsck, "resumen": resumen_e2fsck(o_fsck)},
            "mac": {"distingue_mayusculas": mayus, "distingue_normalizacion": norm},
            "conteo": cuenta,
            "entradas": dict((os.fsdecode(r), entradas[r]) for r in sorted(entradas)),
        }
        escribir_json(man, manifest)
    except BaseException:
        if arbol_creado:  # cmd_extraer comprobo que no existian arbol/ ni manifest.json
            limpiar(arbol)
            limpiar(man)
        limpiar(man + ".tmp")
        raise
    return cuenta, sum(1 for e in entradas.values() if "no_extraido" in e)


# ---------------------------------------------------------------- arbol del Mac y plan

class InfoMac(object):
    __slots__ = ("tipo", "st", "abs", "destino", "_md5")

    def md5(self):
        if self._md5 is None:
            self._md5 = md5_archivo(self.abs)
        return self._md5


def _error_os(ex):
    return ex.strerror or str(ex)


def recorrer_mac(arbol_b, entradas):
    """Recorre el arbol del Mac sin seguir symlinks. Devuelve (dict ruta->InfoMac,
    ignorados, otros_tipos, ilegibles). 'ilegibles' es {ruta: motivo} de lo que
    no se pudo leer (p. ej. chmod 000): si es una carpeta, su contenido es
    desconocido (no se da por borrado)."""
    res, ignorados, otros, ilegibles = {}, [], [], {}
    try:
        st = os.lstat(arbol_b)
    except OSError as ex:
        fallar("no puedo leer %s: %s" % (mostrar(arbol_b), _error_os(ex)))
    if not stat.S_ISDIR(st.st_mode):
        fallar("%s no es un directorio" % mostrar(arbol_b))
    i = InfoMac()
    i.tipo, i.st, i.abs, i.destino, i._md5 = "directorio", st, arbol_b, None, None
    res[b"/"] = i
    pila = [b"/"]
    while pila:
        rel = pila.pop()
        absd = arbol_b + (b"" if rel == b"/" else rel)
        try:
            with os.scandir(absd) as it:
                items = sorted(it, key=lambda de: de.name)
        except OSError as ex:
            ilegibles[rel] = "no se puede listar la carpeta (%s)" % _error_os(ex)
            continue
        for de in items:
            r = unir(rel, de.name)
            if es_basura_mac(de.name) and r not in entradas:
                ignorados.append(r)
                continue
            try:
                st = os.lstat(de.path)
            except OSError as ex:
                ilegibles[r] = "no se puede consultar (%s)" % _error_os(ex)
                continue
            i = InfoMac()
            i.st, i.abs, i.destino, i._md5 = st, de.path, None, None
            if stat.S_ISDIR(st.st_mode):
                i.tipo = "directorio"
                pila.append(r)
            elif stat.S_ISREG(st.st_mode):
                i.tipo = "archivo"
            elif stat.S_ISLNK(st.st_mode):
                i.tipo = "symlink"
                try:
                    i.destino = os.readlink(de.path)
                except OSError as ex:
                    ilegibles[r] = "no se puede leer el symlink (%s)" % _error_os(ex)
                    continue
            else:
                otros.append(r)
                continue
            res[r] = i
    return res, ignorados, otros, ilegibles


def normalizar_ruta_meta(k):
    partes = [p for p in k.split("/") if p]
    if any(p in (".", "..") for p in partes):
        fallar("ruta invalida en metadatos.json: %r" % k)
    return "/" + "/".join(partes)


def cargar_manifest(d):
    ruta = os.path.join(d, "manifest.json")
    if not os.path.isfile(ruta):
        fallar("no existe %s (primero: imgkit extraer <img> %s)" % (ruta, d))
    try:
        with open(ruta, "rb") as f:
            m = json.loads(f.read().decode("utf-8"))
    except OSError as ex:
        fallar("no puedo leer %s: %s" % (ruta, _error_os(ex)))
    except ValueError as ex:  # incluye UnicodeDecodeError y JSONDecodeError
        fallar("%s esta danado (no es el JSON de imgkit: %s). Vuelve a extraer en otra carpeta." % (ruta, ex))
    if not isinstance(m, dict) or m.get("formato") != FORMATO_MANIFEST or \
            not isinstance(m.get("entradas"), dict) or not isinstance(m.get("origen"), dict):
        fallar("formato de manifest desconocido en %s" % ruta)
    ent = dict((os.fsencode(k), v) for k, v in m["entradas"].items())
    return m, ent


def cargar_metadatos(d):
    ruta = os.path.join(d, "metadatos.json")
    if not os.path.exists(ruta):
        return {}
    try:
        with open(ruta, "rb") as f:
            datos = json.loads(f.read().decode("utf-8"))
    except OSError as ex:
        fallar("no puedo leer %s: %s" % (ruta, _error_os(ex)))
    except ValueError as ex:
        fallar("metadatos.json no es JSON valido: %s" % ex)
    if not isinstance(datos, dict):
        fallar("metadatos.json debe ser un objeto {\"/ruta\": {\"uid\":0,\"gid\":0,\"modo\":\"0644\"}}")
    res = {}
    for k, v in datos.items():
        if not isinstance(k, str) or not k.startswith("/"):
            fallar("clave invalida en metadatos.json: %r (debe ser ruta absoluta dentro del FS)" % k)
        if not isinstance(v, dict):
            fallar("metadatos.json[%s] debe ser un objeto" % k)
        extra = set(v) - {"uid", "gid", "modo"}
        if extra:
            fallar("campos desconocidos en metadatos.json[%s]: %s" % (k, ", ".join(sorted(extra))))
        o = {}
        for campo in ("uid", "gid"):
            if campo in v:
                x = v[campo]
                if isinstance(x, bool) or not isinstance(x, int) or not 0 <= x <= 0xFFFFFFFF:
                    fallar("metadatos.json[%s].%s debe ser un entero 0..4294967295" % (k, campo))
                o[campo] = x
        if "modo" in v:
            o["modo"], o["_bits_tipo"] = parse_modo(v["modo"], "metadatos.json[%s]" % k)
        r = os.fsencode(normalizar_ruta_meta(k))
        if r in res:
            fallar("ruta repetida en metadatos.json: %s" % k)
        res[r] = o
    return res


class Plan(object):
    pass


def calcular_plan(d):
    d = os.path.abspath(d)
    m, ent = cargar_manifest(d)
    meta = cargar_metadatos(d)
    arbol = os.path.join(d, "arbol")
    if not os.path.isdir(arbol):
        fallar("no existe %s" % arbol)
    mac, ignorados, otros, ilegibles = recorrer_mac(os.fsencode(arbol), ent)
    p = Plan()
    p.dir, p.manifest, p.ent, p.meta, p.mac = d, m, ent, meta, mac
    p.ignorados = ignorados
    p.modificados, p.nuevos, p.borrados = [], [], []
    p.reemplazos = set()
    p.overrides = {}
    p.meta_nuevos = {}
    p.errores, p.avisos = [], []
    for r in otros:
        p.errores.append("%s: tipo de archivo no soportado en el arbol (fifo/socket/dispositivo)" % mostrar(r))
    for r in sorted(ilegibles):
        p.errores.append("%s: %s en el Mac; dale permisos (p. ej. chmod -R u+rwX) y repite" %
                         (mostrar(r), ilegibles[r]))

    def desconocido(r):
        """Ruta que no se pudo leer en el Mac, o que esta dentro de una carpeta ilegible."""
        if r in ilegibles and r not in mac:
            return True
        return any(an in ilegibles for an in ancestros(r))

    avisos_permisos = []
    for r in sorted(ent):
        e = ent[r]
        if r == b"/" or "no_extraido" in e or desconocido(r):
            continue
        mi = mac.get(r)
        if mi is None:
            p.borrados.append(r)
            continue
        if mi.tipo != e["tipo"]:
            p.borrados.append(r)
            p.nuevos.append(r)
            p.reemplazos.add(r)
            continue
        if e["tipo"] == "archivo":
            try:
                distinto = mi.st.st_size != e["tamano"] or mi.md5() != e["md5"]
            except OSError as ex:
                p.errores.append("%s: no se puede leer en el Mac (%s); dale permiso de lectura (chmod u+r) y repite" %
                                 (mostrar(r), _error_os(ex)))
                continue
            if distinto:
                p.modificados.append(r)
        elif e["tipo"] == "symlink":
            if mi.destino != os.fsencode(e["destino"]):
                p.modificados.append(r)
        if e["tipo"] in ("archivo", "directorio") and stat.S_IMODE(mi.st.st_mode) != modo_mac(e):
            avisos_permisos.append((r, "%s: los permisos en el Mac cambiaron (%s); se ignoran, usa metadatos.json" %
                                    (mostrar(r), fmt_modo(stat.S_IMODE(mi.st.st_mode)))))
    borr = set(p.borrados)
    for r in sorted(ent):
        if "no_extraido" in ent[r] and r not in borr and any(an in borr for an in ancestros(r)):
            p.borrados.append(r)
            borr.add(r)
    for r in sorted(mac):
        if r not in ent:
            p.nuevos.append(r)
        elif "no_extraido" in ent[r] and r not in borr:
            p.errores.append("%s existe en la imagen pero no se extrajo (%s): no se puede reemplazar" %
                             (mostrar(r), ent[r]["no_extraido"]))
    p.nuevos = sorted(set(p.nuevos))
    p.borrados = sorted(set(p.borrados))
    nuevos = set(p.nuevos)

    # metadatos.json
    for r, o in sorted(meta.items()):
        if r in nuevos:
            tipo = mac[r].tipo
            if o.get("_bits_tipo") and o["_bits_tipo"] != MODO_POR_TIPO[tipo]:
                p.errores.append("metadatos.json[%s]: el modo indica otro tipo de archivo" % mostrar(r))
            p.meta_nuevos[r] = o
        elif r in ent and r not in borr:
            e = ent[r]
            if o.get("_bits_tipo") and o["_bits_tipo"] != MODO_POR_TIPO[e["tipo"]]:
                p.errores.append("metadatos.json[%s]: el modo indica otro tipo de archivo" % mostrar(r))
            p.overrides[r] = o
        elif r in borr:
            p.errores.append("metadatos.json[%s]: la ruta se esta borrando" % mostrar(r))
        else:
            p.errores.append("metadatos.json[%s]: la ruta no existe ni en la imagen ni en el arbol" % mostrar(r))

    # Limitaciones conocidas.
    for r in p.modificados + p.borrados:
        if ent[r].get("xattrs"):
            p.errores.append("%s tiene atributos extendidos: debugfs 1.47.4 no libera su bloque EA al "
                             "borrar/reemplazar (e2fsck quedaria con errores); no soportado" % mostrar(r))
    bs = int(m.get("fs", {}).get("tamano_bloque") or 1024)
    for r in p.nuevos + p.modificados:
        mi = mac[r]
        if mi.tipo == "archivo" and mi.st.st_size >= (1 << 31):
            p.errores.append("%s pesa 2 GiB o mas: requeriria la feature large_file" % mostrar(r))
        if mi.tipo == "symlink":
            if not mi.destino:
                p.errores.append("%s: symlink con destino vacio" % mostrar(r))
            elif len(mi.destino) >= bs:
                p.errores.append("%s: destino de symlink de %d bytes (maximo %d)" % (mostrar(r), len(mi.destino), bs - 1))
            elif any(c in mi.destino for c in (b"\n", b"\r", b"\0")):
                p.errores.append("%s: destino de symlink con salto de linea" % mostrar(r))
            elif b"\n" not in r and b"\r" not in r and \
                    len(q(r)) + len(q(mi.destino)) + 10 > MAX_LINEA_DEBUGFS:
                p.errores.append("%s: ruta+destino demasiado largos para una linea de debugfs" % mostrar(r))
    for r in p.nuevos + p.modificados + p.borrados + list(p.overrides):
        if b"\n" in r or b"\r" in r or b"\0" in r:
            p.errores.append("%r: nombres con salto de linea no se pueden pasar a debugfs" % r)
        elif 2 * len(q(r)) + 20 > MAX_LINEA_DEBUGFS:
            p.errores.append("%s: ruta demasiado larga para las lineas de debugfs (BUFSIZ 1024 en macOS)" % mostrar(r))
    for r in p.nuevos:
        nombre = r.rsplit(b"/", 1)[1]
        if len(nombre) > 255:  # EXT2_NAME_LEN; APFS limita caracteres, no bytes
            p.errores.append("%s: el nombre ocupa %d bytes en UTF-8 y ext2/ext3 admite como maximo 255 bytes "
                             "por nombre (APFS lo acepta porque cuenta caracteres); acortalo" %
                             (mostrar(r), len(nombre)))
    # Archivos a escribir (modificados + nuevos) agrupados por inodo del Mac, para
    # conservar/crear hardlinks. Si un archivo a escribir comparte inodo del Mac con
    # un archivo existente sin cambios, se enlaza a ese inodo de la imagen.
    a_borrar = borr | set(p.modificados)
    mac_igual = {}
    for r in sorted(ent):
        e = ent[r]
        if e["tipo"] == "archivo" and "no_extraido" not in e and r not in a_borrar and \
                r in mac and mac[r].tipo == "archivo":
            mac_igual.setdefault((mac[r].st.st_dev, mac[r].st.st_ino), r)
    escribir = [r for r in p.modificados if ent[r]["tipo"] == "archivo"] + \
               [r for r in p.nuevos if mac[r].tipo == "archivo"]
    for r in escribir:
        try:
            with open(mac[r].abs, "rb"):
                pass
        except OSError as ex:
            p.errores.append("%s: no se puede leer en el Mac (%s); dale permiso de lectura (chmod u+r) y repite" %
                             (mostrar(r), _error_os(ex)))
    grupos, orden = {}, []
    p.enlazar, p.hardlink_de = [], {}
    for r in sorted(escribir):
        k = (mac[r].st.st_dev, mac[r].st.st_ino)
        if k in mac_igual:
            p.enlazar.append((r, mac_igual[k]))
            p.hardlink_de[r] = mac_igual[k]
            o = p.overrides.get(r) or p.meta_nuevos.get(r)
            if o:
                e = ent[mac_igual[k]]
                if any(c in o and o[c] != (int(e["modo"], 8) if c == "modo" else e[c]) for c in ("uid", "gid", "modo")):
                    p.errores.append("%s es un hardlink (en el Mac) de %s: pon su override en %s" % (
                        mostrar(r), mostrar(mac_igual[k]), mostrar(mac_igual[k])))
            continue
        if k not in grupos:
            grupos[k] = []
            orden.append(k)
        else:
            p.hardlink_de[r] = grupos[k][0]
        grupos[k].append(r)
    p.grupos = [grupos[k] for k in orden]
    p.grupo_de = dict((r, gr) for gr in p.grupos for r in gr)
    p.avisos.extend(txt for r, txt in avisos_permisos if r not in p.hardlink_de)
    p.meta_de = {}
    for gr in p.grupos:
        try:
            m4 = meta_grupo(p, gr)
        except ErrorKit as ex:
            p.errores.append(str(ex))
            continue
        for r in gr:
            p.meta_de[r] = m4
    for r, ref in p.enlazar:
        p.meta_de[r] = meta_existente(p, ref)
    # Overrides sobre distintos nombres de un mismo inodo deben coincidir.
    por_inodo = {}
    for r in p.overrides:
        e = ent[r]
        if e["tipo"] != "directorio":
            por_inodo.setdefault(e["inodo"], []).append(r)
    for ino, rs in por_inodo.items():
        if len(rs) > 1:
            vals = set(tuple(sorted((k, v) for k, v in p.overrides[x].items() if not k.startswith("_"))) for x in rs)
            if len(vals) > 1:
                p.errores.append("metadatos.json da valores distintos a nombres del mismo inodo (hardlinks): %s" %
                                 ", ".join(mostrar(x) for x in rs))
    return p


def meta_existente(p, r):
    """(uid, gid, perm, flags) final de una ruta que ya existia en la imagen."""
    e = p.ent[r]
    o = p.overrides.get(r) or p.meta_nuevos.get(r) or {}
    return (o.get("uid", e["uid"]), o.get("gid", e["gid"]),
            o.get("modo", int(e["modo"], 8)), e.get("flags", 0))


def meta_nueva(p, r):
    """(uid, gid, perm, origen) de una ruta nueva: metadatos.json o 0/0 y el modo
    del Mac sin escritura para grupo/otros (symlinks: 0777)."""
    mi = p.mac[r]
    o = p.meta_nuevos.get(r, {})
    if mi.tipo == "symlink":
        perm_def = 0o777
    else:
        perm_def = stat.S_IMODE(mi.st.st_mode) & ~0o022
    origen = "metadatos.json" if o else "por defecto"
    return o.get("uid", 0), o.get("gid", 0), o.get("modo", perm_def), origen


def hay_cambios(p):
    return bool(p.modificados or p.nuevos or p.borrados or p.overrides)


# ---------------------------------------------------------------- diff

def describir_override(p, r):
    e = p.ent[r]
    o = p.overrides[r]
    partes, iguales = [], []
    for campo, antes, fmt in (("uid", e["uid"], str), ("gid", e["gid"], str), ("modo", int(e["modo"], 8), fmt_modo)):
        if campo not in o:
            continue
        if o[campo] == antes:
            iguales.append("%s %s" % (campo, fmt(antes)))
        else:
            partes.append("%s %s->%s" % (campo, fmt(antes), fmt(o[campo])))
    txt = ", ".join(partes) if partes else "sin cambio real"
    if iguales:
        txt += " (ya tenia %s)" % ", ".join(iguales)
    return txt


def meta_a_mostrar(p, r):
    """(uid, gid, perm, de_donde) que tendra en la imagen una ruta nueva o modificada."""
    mi = p.mac[r]
    existente = r in p.ent and r not in p.reemplazos
    if mi.tipo == "archivo" and r in p.meta_de:
        uid, gid, perm, _f = p.meta_de[r]
        if r in p.hardlink_de and p.hardlink_de[r] in p.ent and (r, p.hardlink_de[r]) in p.enlazar:
            origen = "hardlink de %s: comparte su inodo" % mostrar(p.hardlink_de[r])
        elif any(x in p.overrides or x in p.meta_nuevos for x in p.grupo_de.get(r, [r])):
            origen = "metadatos.json"
        elif any(x in p.ent and x not in p.reemplazos for x in p.grupo_de.get(r, [r])):
            origen = "dueno/modo de la imagen"
        else:
            origen = "por defecto"
        if r in p.hardlink_de and (r, p.hardlink_de[r]) not in p.enlazar:
            origen += ", hardlink de %s" % mostrar(p.hardlink_de[r])
        return uid, gid, perm, origen
    if existente:
        uid, gid, perm, _f = meta_existente(p, r)
        return uid, gid, perm, ("metadatos.json" if r in p.overrides else "dueno/modo de la imagen")
    return meta_nueva(p, r)


def cmd_diff(a):
    p = calcular_plan(a.dir)
    if a.json:
        def lista(rutas, nuevos):
            res = []
            for r in rutas:
                mi = p.mac.get(r)
                d = {"ruta": os.fsdecode(r), "tipo": mi.tipo if nuevos else p.ent[r]["tipo"]}
                if mi is not None and (nuevos or mi.tipo == p.ent[r]["tipo"]):
                    uid, gid, perm, origen = meta_a_mostrar(p, r)
                    d.update(uid=uid, gid=gid, modo=fmt_modo(perm), metadatos=origen)
                    if mi.tipo == "archivo":
                        d["tamano"] = mi.st.st_size
                    if mi.tipo == "symlink":
                        d["destino"] = os.fsdecode(mi.destino)
                    if r in p.hardlink_de:
                        d["hardlink_de"] = os.fsdecode(p.hardlink_de[r])
                if nuevos:
                    d["reemplaza"] = r in p.reemplazos
                res.append(d)
            return res
        salida = {
            "origen": p.manifest["origen"],
            "modificados": lista(p.modificados, False),
            "nuevos": lista(p.nuevos, True),
            "borrados": [dict(ruta=os.fsdecode(r), tipo=p.ent[r]["tipo"], no_extraido="no_extraido" in p.ent[r])
                         for r in p.borrados],
            "overrides": [dict(ruta=os.fsdecode(r), cambio=describir_override(p, r)) for r in sorted(p.overrides)],
            "ignorados": [os.fsdecode(r) for r in p.ignorados],
            "avisos": p.avisos, "errores": p.errores,
            "hay_cambios": hay_cambios(p),
        }
        print(json.dumps(salida, ensure_ascii=True, indent=1))
        return 1 if p.errores else 0
    decir("Origen: %s (md5 %s)" % (p.manifest["origen"]["ruta"], p.manifest["origen"]["md5"]))
    if not hay_cambios(p):
        decir("Sin cambios detectados, pero hay errores (abajo): lo que no se pudo leer no se reviso."
              if p.errores else "Sin cambios pendientes.")
    if p.modificados:
        decir("Modificados (%d):" % len(p.modificados))
        for r in p.modificados:
            e, mi = p.ent[r], p.mac[r]
            if e["tipo"] == "archivo":
                uid, gid, perm, origen = meta_a_mostrar(p, r)
                extra = "%d -> %d bytes, %s %d:%d, %s" % (e["tamano"], mi.st.st_size, fmt_modo(perm), uid, gid, origen)
                if e["enlaces"] > 1:
                    extra += "; en la imagen era un inodo con %d nombres" % e["enlaces"]
            else:
                extra = "symlink: %s -> %s" % (e["destino"], mostrar(mi.destino))
            decir("  M %s  (%s)" % (mostrar(r), extra))
    if p.nuevos:
        decir("Nuevos (%d):" % len(p.nuevos))
        for r in p.nuevos:
            mi = p.mac[r]
            uid, gid, perm, origen = meta_a_mostrar(p, r)
            extra = "%s %s %d:%d, %s" % (mi.tipo, fmt_modo(perm), uid, gid, origen)
            if mi.tipo == "archivo":
                extra += ", %d bytes" % mi.st.st_size
            elif mi.tipo == "symlink":
                extra += ", -> %s" % mostrar(mi.destino)
            if r in p.reemplazos:
                extra += ", reemplaza un %s" % p.ent[r]["tipo"]
            decir("  A %s  (%s)" % (mostrar(r), extra))
    if p.borrados:
        decir("Borrados (%d):" % len(p.borrados))
        for r in p.borrados:
            e = p.ent[r]
            extra = e["tipo"] + (", no extraido" if "no_extraido" in e else "")
            decir("  D %s  (%s)" % (mostrar(r), extra))
    if p.overrides:
        decir("Overrides de metadatos.json (%d):" % len(p.overrides))
        for r in sorted(p.overrides):
            decir("  O %s  (%s)" % (mostrar(r), describir_override(p, r)))
    if p.ignorados:
        decir("Ignorados (basura del Finder, no se empacan): %s" % ", ".join(mostrar(r) for r in p.ignorados))
    for x in p.avisos:
        decir("AVISO: " + x)
    for x in p.errores:
        decir("ERROR: " + x)
    if p.errores:
        decir("Hay %d errores: 'imgkit empacar' se negara hasta corregirlos." % len(p.errores))
    return 1 if p.errores else 0


# ---------------------------------------------------------------- empacar

def construir_guion(p, stg):
    """Genera el guion de debugfs y el listado esperado de la imagen resultante."""
    ent, mac = p.ent, p.mac
    g = Guion()
    esperado = {}
    for r, e in ent.items():
        x = dict(e)
        x.pop("no_extraido", None)
        if x["tipo"] == "archivo":
            x["_grupo"] = ("orig", e["inodo"])
        esperado[r] = x
    tocados = set()
    enlaces = {}  # inodo original -> enlaces que le quedaran

    # 1) Borrar: borrados, reemplazos y lo que se reescribe (archivos y symlinks modificados).
    a_borrar = set(p.borrados) | set(p.modificados)
    for r in sorted(a_borrar, key=lambda x: (-profundidad(x), x)):
        e = ent[r]
        if e["tipo"] == "directorio":
            g.agregar([b"rmdir", q(r)], "rm")
        else:
            g.agregar([b"rm", q(r)], "rm")
            if e["tipo"] == "archivo":
                enlaces[e["inodo"]] = enlaces.get(e["inodo"], e["enlaces"]) - 1
        esperado.pop(r, None)
        tocados.add(padre(r))

    # 2) Directorios nuevos (padres primero).
    nuevos_dirs = sorted((r for r in p.nuevos if mac[r].tipo == "directorio"), key=lambda x: (profundidad(x), x))
    for r in nuevos_dirs:
        uid, gid, perm, _o = meta_nueva(p, r)
        mt = int(mac[r].st.st_mtime)
        g.agregar([b"mkdir", q(r)], "silencio")
        g.sif(r, b"mode", b"0%o" % (0o040000 | perm))
        g.sif(r, b"uid", b"%d" % uid)
        g.sif(r, b"gid", b"%d" % gid)
        g.sif(r, b"mtime", b"@%d" % mt)
        esperado[r] = {"tipo": "directorio", "modo": fmt_modo(perm), "uid": uid, "gid": gid,
                       "mtime": mt, "inodo": None, "enlaces": None, "tamano": None}
        tocados.add(padre(r))

    # 3) Archivos a escribir (modificados + nuevos): un 'write' por grupo de
    #    hardlinks del Mac (ver calcular_plan) y 'link' para los demas nombres.
    for n, rutas in enumerate(p.grupos, 1):
        nombre = b"f%d" % n
        md5n, tam = copiar_con_md5(mac[rutas[0]].abs, os.path.join(os.fsencode(stg), nombre))
        if tam >= (1 << 31):
            fallar("%s pesa 2 GiB o mas" % mostrar(rutas[0]))
        uid, gid, perm, flags = meta_grupo(p, rutas)
        mt = int(mac[rutas[0]].st.st_mtime)
        g.agregar([b"write", nombre, q(rutas[0])], "write")
        for r2 in rutas[1:]:
            g.agregar([b"link", q(rutas[0]), q(r2)], "silencio")
        g.sif(rutas[0], b"mode", b"0%o" % (0o100000 | perm))
        g.sif(rutas[0], b"uid", b"%d" % uid)
        g.sif(rutas[0], b"gid", b"%d" % gid)
        if len(rutas) > 1:
            g.sif(rutas[0], b"links_count", b"%d" % len(rutas))
        if flags:
            g.sif(rutas[0], b"flags", b"0x%x" % flags)
        g.sif(rutas[0], b"mtime", b"@%d" % mt)
        for r2 in rutas:
            x = {"tipo": "archivo", "modo": fmt_modo(perm), "uid": uid, "gid": gid, "tamano": tam,
                 "md5": md5n, "mtime": mt, "inodo": None, "enlaces": len(rutas), "_grupo": ("nuevo", n)}
            if flags:
                x["flags"] = flags
            esperado[r2] = x
            tocados.add(padre(r2))
    for r_nuevo, r_exist in p.enlazar:
        ino = ent[r_exist]["inodo"]
        g.agregar([b"link", q(r_exist), q(r_nuevo)], "silencio")
        enlaces[ino] = enlaces.get(ino, ent[r_exist]["enlaces"]) + 1
        esperado[r_nuevo] = dict(esperado[r_exist])
        tocados.add(padre(r_nuevo))
    # Ajuste de links_count de inodos originales que ganaron nombres nuevos.
    ganaron = set(ent[x]["inodo"] for _n, x in p.enlazar)
    for ino in sorted(ganaron):
        ref = sorted(r for r, e in esperado.items() if e.get("_grupo") == ("orig", ino))[0]
        g.sif(ref, b"links_count", b"%d" % enlaces[ino])
    for ino, n_enl in enlaces.items():
        for r, e in esperado.items():
            if e.get("_grupo") == ("orig", ino):
                e["enlaces"] = n_enl

    # 4) Symlinks nuevos y modificados.
    syms = sorted([r for r in p.modificados if ent[r]["tipo"] == "symlink"] +
                  [r for r in p.nuevos if mac[r].tipo == "symlink"])
    for r in syms:
        destino = mac[r].destino
        if r in ent and r not in p.reemplazos:
            uid, gid, perm, _f = meta_existente(p, r)
        else:
            uid, gid, perm, _o = meta_nueva(p, r)
        mt = int(mac[r].st.st_mtime)
        g.agregar([b"symlink", q(r), q(destino)], "silencio")
        if perm != 0o777:
            g.sif(r, b"mode", b"0%o" % (0o120000 | perm))
        if uid:
            g.sif(r, b"uid", b"%d" % uid)
        if gid:
            g.sif(r, b"gid", b"%d" % gid)
        g.sif(r, b"mtime", b"@%d" % mt)
        esperado[r] = {"tipo": "symlink", "modo": fmt_modo(perm), "uid": uid, "gid": gid,
                       "tamano": len(destino), "destino": os.fsdecode(destino), "mtime": mt,
                       "inodo": None, "enlaces": 1}
        tocados.add(padre(r))

    # 5) Overrides de metadatos.json sobre entradas existentes no reescritas.
    for r in sorted(p.overrides):
        if r in a_borrar:
            continue
        e = ent[r]
        o = p.overrides[r]
        if "modo" in o:
            g.sif(r, b"mode", b"0%o" % (MODO_POR_TIPO[e["tipo"]] | o["modo"]))
        if "uid" in o:
            g.sif(r, b"uid", b"%d" % o["uid"])
        if "gid" in o:
            g.sif(r, b"gid", b"%d" % o["gid"])
        hermanos = [r]
        if e["tipo"] == "archivo":
            hermanos = [x for x, y in esperado.items() if y.get("_grupo") == ("orig", e["inodo"])]
        for h in hermanos:
            if "modo" in o:
                esperado[h]["modo"] = fmt_modo(o["modo"])
            if "uid" in o:
                esperado[h]["uid"] = o["uid"]
            if "gid" in o:
                esperado[h]["gid"] = o["gid"]

    # Directorios: enlaces = 2 + subdirectorios; en los tocados el tamano puede crecer.
    subdirs = {}
    for r, e in esperado.items():
        if e["tipo"] == "directorio" and r != b"/":
            subdirs[padre(r)] = subdirs.get(padre(r), 0) + 1
    for r, e in esperado.items():
        if e["tipo"] == "directorio":
            e["enlaces"] = 2 + subdirs.get(r, 0)
            if r in tocados:
                # Al agregar/quitar entradas el directorio puede crecer y libext2fs
                # podria quitar el indice htree: no se exige tamano ni el bit INDEX.
                e["tamano"] = None
                e["_flags_sin_indice"] = e.pop("flags", 0) & ~EXT2_INDEX_FL
    return g, esperado


def meta_grupo(p, rutas):
    """(uid, gid, perm, flags) para un grupo de nombres que seran un solo inodo nuevo.
    Base: el inodo existente si algun nombre ya existia (manifest), si no los
    valores por defecto del primer nombre; encima, los overrides de metadatos.json
    de cualquiera de los nombres (deben coincidir entre si)."""
    existentes = [r for r in rutas if r in p.ent and r not in p.reemplazos]
    if existentes:
        e = p.ent[existentes[0]]
        uid, gid, perm, flags = e["uid"], e["gid"], int(e["modo"], 8), e.get("flags", 0)
    else:
        uid, gid, flags = 0, 0, 0
        perm = stat.S_IMODE(p.mac[rutas[0]].st.st_mode) & ~0o022
    final = {"uid": uid, "gid": gid, "modo": perm}
    fijados = {}
    for r in rutas:
        o = p.overrides.get(r) or p.meta_nuevos.get(r) or {}
        for campo in ("uid", "gid", "modo"):
            if campo in o:
                if campo in fijados and fijados[campo] != o[campo]:
                    fallar("metadatos.json da %s distinto a nombres del mismo inodo: %s" %
                           (campo, ", ".join(mostrar(x) for x in rutas)))
                fijados[campo] = o[campo]
    final.update(fijados)
    return final["uid"], final["gid"], final["modo"], flags


def comparar_listados(esperado, real):
    problemas = []
    for r in sorted(set(esperado) - set(real)):
        problemas.append("falta %s" % mostrar(r))
    for r in sorted(set(real) - set(esperado)):
        problemas.append("sobra %s" % mostrar(r))
    grupo_inodos, inodo_grupos = {}, {}
    for r in sorted(set(esperado) & set(real)):
        ee, rr = esperado[r], real[r]
        for campo, valor in ee.items():
            if campo.startswith("_") or valor is None:
                continue
            if rr.get(campo) != valor:
                problemas.append("%s: %s esperado %r, quedo %r" % (mostrar(r), campo, valor, rr.get(campo)))
        for campo in ("flags", "xattrs"):
            if campo in rr and campo not in ee and not (campo == "flags" and "_flags_sin_indice" in ee):
                problemas.append("%s: aparecio %s=%r" % (mostrar(r), campo, rr[campo]))
        if "_flags_sin_indice" in ee and (rr.get("flags", 0) & ~EXT2_INDEX_FL) != ee["_flags_sin_indice"]:
            problemas.append("%s: flags %r" % (mostrar(r), rr.get("flags", 0)))
        if "_grupo" in ee:
            grupo_inodos.setdefault(ee["_grupo"], set()).add(rr["inodo"])
            inodo_grupos.setdefault(rr["inodo"], set()).add(ee["_grupo"])
    for k, s in grupo_inodos.items():
        if len(s) > 1:
            problemas.append("hardlinks del grupo %r quedaron en inodos distintos %s" % (k, sorted(s)))
    for i, s in inodo_grupos.items():
        if len(s) > 1:
            problemas.append("el inodo %d quedo compartido por grupos distintos %s" % (i, sorted(s)))
    return problemas


def comparar_superbloques(c_orig, c_sal):
    dif = []
    for k in CLAVES_ESTRUCTURALES:
        a, b = c_orig.get(k), c_sal.get(k)
        if k == "Filesystem features":
            a = " ".join(sorted(set((a or "").split()) - {"needs_recovery"}))
            b = " ".join(sorted(set((b or "").split()) - {"needs_recovery"}))
        if a != b:
            dif.append("%s: original %r, salida %r" % (k, a, b))
    if "needs_recovery" in lista_features(c_sal):
        dif.append("la salida quedo con needs_recovery")
    if c_sal.get("Filesystem state") != "clean":
        dif.append("estado de la salida: %r" % c_sal.get("Filesystem state"))
    return dif


def cmd_empacar(a):
    comprobar_herramientas()
    d = os.path.abspath(a.dir)
    salida = os.path.abspath(a.img_salida)
    p = calcular_plan(d)
    origen = p.manifest["origen"]["ruta"]
    md5_orig = p.manifest["origen"]["md5"]
    motivo = motivo_original(salida, origen)
    if motivo:
        fallar("me niego a escribir %s: %s" % (salida, motivo))
    if en_carpeta_kit(salida):
        fallar("me niego a escribir %s: es la carpeta del propio kit (usa trabajo/)" % salida)
    for nombre in ("manifest.json", "metadatos.json", "manifest.json.tmp"):
        if misma_ruta(salida, os.path.join(d, nombre)):
            fallar("me niego a escribir %s: es el %s de %s y imgkit lo necesita" % (salida, nombre, d))
    ab = os.path.join(d, "arbol")
    if misma_ruta(salida, d) or dentro_de(salida, ab):
        fallar("la salida no puede ser %s ni ir dentro de %s: apareceria como archivo nuevo" % (d, ab))
    if os.path.lexists(salida):
        if not a.sobrescribir:
            fallar("%s ya existe (usa --sobrescribir)" % salida)
        if not os.path.isfile(salida) or os.path.islink(salida):
            fallar("%s existe y no es un archivo normal" % salida)
    carpeta = os.path.dirname(salida)
    if not os.path.isdir(carpeta):
        fallar("no existe la carpeta de salida %s" % carpeta)
    if not os.access(carpeta, os.W_OK | os.X_OK):
        fallar("no tengo permiso para escribir en la carpeta de salida %s" % carpeta)
    if not os.path.isfile(origen):
        fallar("no encuentro la imagen original del manifest: %s" % origen)
    if p.errores:
        fallar("hay errores en los cambios pendientes:\n  " + "\n  ".join(p.errores))
    for x in p.avisos:
        decir("AVISO: " + x)
    c_orig, out = leer_dumpe2fs(origen)
    if c_orig is None:
        fallar("dumpe2fs no pudo leer el original:\n%s" % out)

    try:
        tmp = tempfile.mkdtemp(prefix=".imgkit_tmp_", dir=carpeta)
    except OSError as ex:
        fallar("no puedo crear un temporal en %s: %s" % (carpeta, _error_os(ex)))
    exito = False
    huecos = {}
    img = os.path.join(tmp, "salida.img")
    try:
        decir("Copiando el original %s ..." % origen)
        _md5, _tam, c_fsck, o_fsck = preparar_base(origen, img, md5_orig)
        decir("md5 del original verificado (%s); e2fsck -fy en la copia: %s" % (md5_orig, describir_e2fsck(c_fsck)))
        base = listar_imagen(img)
        esperado_base = {}
        for r, e in p.ent.items():
            x = dict(e)
            x.pop("no_extraido", None)
            esperado_base[r] = x
        dif = comparar_listados(esperado_base, base)
        if dif:
            fallar("la copia con el journal aplicado no coincide con el manifest:\n  " + "\n  ".join(dif[:30]))
        stg = os.path.join(tmp, "stg")
        os.mkdir(stg)
        g, esperado = construir_guion(p, stg)
        if len(g):
            decir("Aplicando %d comandos con debugfs -w ..." % len(g))
            correr_guion(img, g, stg, escritura=True)
        else:
            decir("Sin cambios: la salida sera el original con el journal aplicado.")
        codigo, out = ejecutar([E2FSCK, "-fn", img])
        if codigo != 0:
            fallar("e2fsck -fn sobre la salida no salio limpio: %s\n%s" % (describir_e2fsck(codigo), out))
        decir("e2fsck -fn sobre la salida: %s" % describir_e2fsck(codigo))
        c_sal, out = leer_dumpe2fs(img)
        if c_sal is None:
            fallar("dumpe2fs no pudo leer la salida:\n%s" % out)
        dif = comparar_superbloques(c_orig, c_sal)
        if dif:
            fallar("el superbloque/features de la salida difieren del original:\n  " + "\n  ".join(dif))
        decir("Features identicas al original: %s (needs_recovery: original %s, salida no)" % (
            " ".join(lista_features(c_sal)), "si" if "needs_recovery" in lista_features(c_orig) else "no"))
        real = listar_imagen(img)
        problemas = comparar_listados(esperado, real)
        problemas += verificar_con_debugfs(img, real, tmp)
        if problemas:
            fallar("la verificacion de la salida fallo:\n  " + "\n  ".join(problemas[:40]))
        huecos = contar_huecos(img, p, real)
        md5_sal = md5_archivo(img)
        with senales_bloqueadas():
            os.replace(img, salida)
            exito = True
    finally:
        limpiar(tmp)
        if not exito:
            decir("La salida NO se escribio (%s no se creo/modifico)." % salida)
    n_ok = len(esperado)
    decir("")
    decir("Resumen:")
    decir("  modificados %d, nuevos %d, borrados %d, overrides %d" % (
        len(p.modificados), len(p.nuevos), len(p.borrados), len(p.overrides)))
    for r in p.modificados:
        decir("    M %s" % mostrar(r))
    for r in p.nuevos:
        decir("    A %s" % mostrar(r))
    for r in p.borrados:
        decir("    D %s" % mostrar(r))
    for r in sorted(p.overrides):
        decir("    O %s (%s)" % (mostrar(r), describir_override(p, r)))
    decir("  verificacion: %d entradas releidas coinciden (md5, modo, uid, gid, symlinks, mtime, "
          "inodos de lo no tocado, hardlinks) y debugfs ls -p concuerda" % n_ok)
    decir("  bloques libres %s, inodos libres %s" % (c_sal.get("Free blocks"), c_sal.get("Free inodes")))
    if huecos:
        bs = int(c_sal.get("Block size", "1024") or 1024)
        decir("  AVISO: %d archivos escritos quedaron dispersos: debugfs guarda como huecos los bloques de %d bytes "
              "que son todo ceros. Se leen igual (mismo md5), pero en el reloj escribir dentro de esos huecos "
              "necesitara bloques libres:" % (len(huecos), bs))
        for r in sorted(huecos)[:20]:
            decir("    %s (%d bloques sin asignar)" % (mostrar(r), huecos[r]))
        if len(huecos) > 20:
            decir("    ... y %d mas" % (len(huecos) - 20))
    decir("  salida: %s" % salida)
    decir("  md5:    %s" % md5_sal)
    return 0


def contar_huecos(img, p, real):
    """{ruta: bloques sin asignar} de los archivos que escribio debugfs y quedaron dispersos."""
    res = {}
    with LectorExt(img) as L:
        for gr in p.grupos:
            e = real.get(gr[0])
            if not e or e["tipo"] != "archivo":
                continue
            h = sum(1 for b in L.lista_bloques(L.inodo(e["inodo"])) if b == 0)
            if h:
                res[gr[0]] = h
    return res


# ---------------------------------------------------------------- atajos de lectura

def imagen_legible(img, crudo, tmp):
    """Si la imagen tiene needs_recovery devuelve una copia temporal con el journal
    aplicado (salvo --crudo); si no, la propia imagen (debugfs la abre solo lectura)."""
    campos, out = leer_dumpe2fs(img)
    if campos is None:
        fallar("%s no es ext2/3/4:\n%s" % (img, out.strip()))
    if "needs_recovery" in lista_features(campos) and not crudo:
        copia = os.path.join(tmp, "copia.img")
        copiar_con_md5(img, copia)
        codigo, _ = ejecutar([E2FSCK, "-fy", copia])
        if not e2fsck_fy_aceptable(codigo):
            fallar("e2fsck -fy fallo en la copia temporal (%s); prueba con --crudo" % describir_e2fsck(codigo))
        print("(needs_recovery: leo una copia temporal con el journal aplicado; --crudo para leer tal cual)",
              file=sys.stderr, flush=True)
        return copia
    return img


def cmd_atajo(a):
    comprobar_herramientas()
    img = os.path.abspath(a.img)
    if not os.path.isfile(img):
        fallar("no existe la imagen %s" % img)
    ruta = os.fsencode(a.ruta)
    if a.cmd == "ls":
        pedido = b"ls -l " + q(ruta)
    elif a.cmd == "cat":
        pedido = b"cat " + q(ruta)
    else:
        pedido = b"stat " + q(ruta)
    tmp = tempfile.mkdtemp(prefix="imgkit_atajo_")
    try:
        leer = imagen_legible(img, a.crudo, tmp)
        try:
            pr = subprocess.run([DEBUGFS, "-R", os.fsdecode(pedido), leer], stdout=subprocess.PIPE,
                                stderr=subprocess.PIPE, env=ENTORNO_C)
        except OSError as ex:
            fallar("no se pudo ejecutar debugfs: %s" % ex)
    finally:
        limpiar(tmp)
    sys.stdout.buffer.write(pr.stdout)
    sys.stdout.buffer.flush()
    errores = [l for l in pr.stderr.decode("utf-8", "replace").splitlines()
               if l.strip() and not re.match(r"^debugfs \d+\.\d+", l)]
    for l in errores:
        print(l, file=sys.stderr)
    return 1 if (errores or pr.returncode) else 0


# ---------------------------------------------------------------- FAT con hdiutil
# En macOS 26+ los volumenes FAT se montan con FSKit, y FSKit no puede montar dentro
# de las carpetas que protege TCC (~/Documents, ~/Desktop, ~/Downloads, iCloud...):
# hdiutil falla con "no mountable file systems". Si <punto> esta en una de ellas,
# montar-fat monta el volumen en una carpeta auxiliar propia (por usuario, 0700,
# fuera de TCC) y deja <punto> como enlace simbolico a ella; desmontar lo deshace.

def sin_avisos_hdiutil(out):
    # En macOS recientes hdiutil avisa que esta obsoleto (sigue funcionando).
    return "\n".join(l for l in out.splitlines() if "is deprecated" not in l).strip()


def carpetas_tcc():
    casa = os.path.expanduser("~")
    return [os.path.join(casa, d) for d in
            ("Documents", "Desktop", "Downloads", os.path.join("Library", "Mobile Documents"),
             os.path.join("Library", "CloudStorage"))]


def en_carpeta_tcc(ruta):
    return any(dentro_de(ruta, d) for d in carpetas_tcc())


def ruta_raiz_montajes():
    """Carpeta auxiliar de montajes: $IMGKIT_MONTAJES o <temporal del usuario>/imgkit_montajes."""
    base = os.environ.get("IMGKIT_MONTAJES")
    if not base:
        try:
            t = os.confstr(65537)  # _CS_DARWIN_USER_TEMP_DIR (/var/folders/../T/), no depende de $TMPDIR
        except (ValueError, OSError):
            t = None
        base = os.path.join(t or tempfile.gettempdir(), "imgkit_montajes")
    return os.path.realpath(os.path.abspath(base))


def limpiar_restos_montajes(base, antiguedad=600):
    """Quita carpetas auxiliares vacias y sin montar de montajes viejos (p. ej. tras un
    'kill -9' o un reinicio) cuyo enlace ya no existe."""
    try:
        nombres = os.listdir(base)
    except OSError:
        return
    ahora = time.time()
    for n in nombres:
        real = os.path.join(base, n)
        if not n.startswith("montaje_") or n.endswith(".json") or os.path.ismount(real):
            continue
        try:
            if ahora - os.lstat(real).st_mtime < antiguedad:
                continue
        except OSError:
            continue
        reg = leer_registro(real)
        if reg and enlace_de_imgkit(reg["punto"]):
            continue  # su enlace sigue ahi: lo limpia 'imgkit desmontar <punto>'
        try:
            os.rmdir(real)  # solo si esta vacia
        except OSError:
            continue
        limpiar(real + ".json")


def raiz_montajes():
    base = ruta_raiz_montajes()
    if en_carpeta_tcc(base) or en_protegida(base):
        fallar("la carpeta de montajes %s no sirve (esta en ~/Documents o similar, o es protegida); "
               "define IMGKIT_MONTAJES con otra, p. ej. /tmp/imgkit_montajes" % base)
    try:
        os.makedirs(base, mode=0o700, exist_ok=True)
        st = os.lstat(base)
    except OSError as ex:
        fallar("no puedo crear la carpeta de montajes %s: %s" % (base, _error_os(ex)))
    if not stat.S_ISDIR(st.st_mode) or st.st_uid != os.getuid() or (st.st_mode & 0o077):
        fallar("%s debe ser una carpeta tuya con permisos 0700" % base)
    limpiar_restos_montajes(base)
    return base


def leer_registro(real):
    """Registro <montaje>.json que deja montar-fat junto a cada montaje auxiliar."""
    try:
        with open(real + ".json", "rb") as f:
            r = json.loads(f.read().decode("utf-8"))
    except (OSError, ValueError):
        return None
    if isinstance(r, dict) and isinstance(r.get("punto"), str) and r.get("montaje") == real:
        return r
    return None


def mismo_nombre(a, b):
    """True si 'a' y 'b' nombran la misma entrada SIN seguir un symlink final."""
    return misma_ruta(os.path.dirname(a), os.path.dirname(b)) and \
        _clave_texto(os.path.basename(a)) == _clave_texto(os.path.basename(b))


def enlace_de_imgkit(punto):
    """(montaje_auxiliar, registro) si 'punto' es un enlace que creo montar-fat; si no, None."""
    if not os.path.islink(punto):
        return None
    try:
        destino = os.readlink(punto)
    except OSError:
        return None
    if not os.path.isabs(destino):
        destino = os.path.join(os.path.dirname(punto), destino)
    destino = os.path.normpath(destino)
    reg = leer_registro(destino)
    if reg is None:
        # Enlace roto a una carpeta auxiliar que ya no existe (el sistema vacio el
        # temporal, p. ej. tras reiniciar): tambien es de imgkit y se puede quitar.
        if not os.path.lexists(destino) and os.path.basename(destino).startswith("montaje_") and \
                os.path.dirname(destino) == ruta_raiz_montajes():
            return destino, {"punto": punto, "montaje": destino, "era_directorio_vacio": False}
        return None
    if not mismo_nombre(reg["punto"], punto):
        return None
    return destino, reg


def adjuntos_de(img):
    """[(dispositivo, punto_de_montaje|None)] de cada vez que 'img' esta adjunta (hdiutil info)."""
    codigo, out = ejecutar([HDIUTIL, "info", "-plist"], binario=True)
    if codigo != 0:
        return []
    try:
        datos = plistlib.loads(out[out.find(b"<?xml"):])
    except Exception:
        return []
    res = []
    for im in datos.get("images", []):
        ruta = im.get("image-path") or ""
        if not ruta or not misma_ruta(ruta, img):
            continue
        for ent in im.get("system-entities", []):
            dev = ent.get("dev-entry")
            if dev and re.match(r"^/dev/disk\d+(s\d+)?$", dev):
                res.append((dev, ent.get("mount-point")))
    return res


def soltar_adjuntos(img, previos=()):
    """Desconecta lo que quedo adjunto de 'img' tras un fallo (no lo que ya estaba antes)."""
    ya = set(d for d, _m in previos)
    for dev, _m in adjuntos_de(img):
        if dev not in ya and re.match(r"^/dev/disk\d+$", dev):
            ejecutar([HDIUTIL, "detach", dev])


def adjuntar(img, punto, rw):
    cmd = [HDIUTIL, "attach", "-imagekey", "diskimage-class=CRawDiskImage",
           "-mountpoint", punto, "-nobrowse", "-noautoopen"]
    if not rw:
        cmd.append("-readonly")
    cmd.append(img)
    codigo, out = ejecutar(cmd)
    return codigo == 0 and os.path.ismount(punto), codigo, out


def quitar_montaje_auxiliar(real, reg):
    """Tras desmontar: quita el enlace <punto>, devuelve la carpeta vacia si la habia,
    y borra la carpeta auxiliar y su registro."""
    punto = reg.get("punto")
    msg = []
    if punto:
        enl = enlace_de_imgkit(punto)
        if enl and enl[0] == real:
            try:
                os.remove(punto)
                msg.append("quite el enlace %s" % punto)
                if reg.get("era_directorio_vacio"):
                    os.mkdir(punto)
                    msg.append("deje %s como carpeta vacia, como estaba" % punto)
            except OSError as ex:
                msg.append("no pude quitar el enlace %s: %s" % (punto, _error_os(ex)))
    try:
        os.rmdir(real)
    except OSError:
        pass
    limpiar(real + ".json")
    return msg


def cmd_montar_fat(a):
    img = os.path.abspath(a.img)
    punto = os.path.abspath(a.punto)
    if not os.path.isfile(img):
        fallar("no existe la imagen %s" % img)
    if not os.access(img, os.R_OK):
        fallar("no tengo permiso para leer %s" % img)
    tipo = sniff_fat(img)
    if not tipo:
        fallar("%s no parece una imagen FAT (sin sector de arranque FAT)" % img)
    if a.rw:
        motivo = motivo_original(img)
        if motivo:
            fallar("me niego a montar %s en lectura-escritura: %s. Copiala primero y monta la copia." % (img, motivo))
        if not os.access(img, os.W_OK):
            fallar("%s no es escribible" % img)
    prot = en_protegida(punto)
    if prot:
        fallar("me niego a montar dentro de la carpeta protegida %s" % prot)
    if en_carpeta_kit(punto):
        fallar("me niego a montar dentro de la carpeta del propio kit (usa trabajo/)")
    enl = enlace_de_imgkit(punto)
    if enl:
        fallar("%s ya es un enlace de imgkit a %s (%s): usa 'imgkit desmontar %s'" % (
            punto, enl[0], "montado" if os.path.ismount(enl[0]) else "ya no esta montado", punto))
    if os.path.islink(punto):
        fallar("%s es un enlace simbolico: indica una carpeta vacia o una ruta que no exista" % punto)
    if os.path.ismount(punto):
        fallar("%s ya es un punto de montaje" % punto)
    era_dir = False
    if os.path.exists(punto):
        if not os.path.isdir(punto) or os.listdir(punto):
            fallar("%s debe ser un directorio vacio" % punto)
        era_dir = True
    previos = adjuntos_de(img)
    if previos:
        fallar("%s ya esta adjunta (%s); desmontala primero" % (
            img, ", ".join("%s en %s" % (d, m) if m else d for d, m in previos)))
    if en_carpeta_tcc(punto):
        return montar_con_enlace(a, img, tipo, punto, era_dir, previos)
    creado = False
    if not era_dir:
        try:
            os.makedirs(punto)
        except OSError as ex:
            fallar("no puedo crear %s: %s" % (punto, _error_os(ex)))
        creado = True
    ok = False
    try:
        ok, codigo, out = adjuntar(img, punto, a.rw)
    finally:
        if not ok:
            soltar_adjuntos(img, previos)
            if creado:
                try:
                    os.rmdir(punto)
                except OSError:
                    pass
    if not ok:
        if "no mountable file systems" in out:
            # Otra carpeta donde FSKit no puede montar: se intenta con la carpeta auxiliar.
            decir("AVISO: hdiutil no pudo montar en %s (%s); pruebo con una carpeta auxiliar y un enlace." % (
                punto, sin_avisos_hdiutil(out)))
            return montar_con_enlace(a, img, tipo, punto, era_dir, previos)
        fallar("hdiutil attach fallo (%d):\n%s" % (codigo, sin_avisos_hdiutil(out)))
    dev = re.findall(r"(/dev/disk\d+(?:s\d+)?)", out)
    decir("Montada %s (%s) en %s, %s" % (img, tipo, punto, "LECTURA-ESCRITURA" if a.rw else "solo lectura"))
    if dev:
        decir("Dispositivo: %s" % dev[0])
    decir("Para desmontar: imgkit desmontar %s" % punto)
    return 0


def montar_con_enlace(a, img, tipo, punto, era_dir, previos):
    raiz = raiz_montajes()
    real = tempfile.mkdtemp(prefix="montaje_", dir=raiz)
    reg = {"imgkit": VERSION, "montaje": real, "punto": punto, "imagen": img, "rw": bool(a.rw),
           "era_directorio_vacio": era_dir, "creado": time.strftime("%Y-%m-%d %H:%M:%S")}
    montado = enlazado = quite_dir = False
    padres = []  # carpetas que hubo que crear para el enlace (se quitan si falla)
    x = os.path.dirname(punto)
    while not os.path.lexists(x) and os.path.dirname(x) != x:
        padres.append(x)
        x = os.path.dirname(x)
    try:
        escribir_json(real + ".json", reg)
        ok, codigo, out = adjuntar(img, real, a.rw)
        if not ok:
            fallar("hdiutil attach fallo (%d) incluso en la carpeta auxiliar %s:\n%s" % (
                codigo, real, sin_avisos_hdiutil(out)))
        montado = True
        if era_dir:
            os.rmdir(punto)
            quite_dir = True
        try:
            os.makedirs(os.path.dirname(punto), exist_ok=True)
            os.symlink(real, punto)
        except OSError as ex:
            fallar("no puedo crear el enlace %s: %s" % (punto, _error_os(ex)))
        enlazado = True
    except BaseException:
        if enlazado:
            try:
                os.remove(punto)
            except OSError:
                pass
        if quite_dir:
            try:
                os.mkdir(punto)
            except OSError:
                pass
        for p in padres:
            try:
                os.rmdir(p)
            except OSError:
                break
        if montado:
            c, _o = ejecutar([HDIUTIL, "detach", real])
            if c != 0:
                ejecutar([HDIUTIL, "detach", real, "-force"])
        soltar_adjuntos(img, previos)
        try:
            os.rmdir(real)
        except OSError:
            pass
        limpiar(real + ".json")
        raise
    dev = re.findall(r"(/dev/disk\d+(?:s\d+)?)", out)
    decir("Montada %s (%s) en %s, %s" % (img, tipo, punto, "LECTURA-ESCRITURA" if a.rw else "solo lectura"))
    decir("FSKit no puede montar FAT en esa carpeta (en este macOS pasa dentro de ~/Documents, ~/Desktop, "
          "~/Downloads e iCloud, por TCC): el volumen quedo en %s y %s es un enlace simbolico a el "
          "(con 'ls -l' o 'find' usa %s/)." % (real, punto, punto))
    if dev:
        decir("Dispositivo: %s" % dev[0])
    decir("Para desmontar: imgkit desmontar %s" % punto)
    return 0


def desmontar_punto(punto, forzar):
    cmd = [HDIUTIL, "detach", punto]
    if forzar:
        cmd.append("-force")
    codigo, out = ejecutar(cmd)
    if codigo != 0:
        fallar("hdiutil detach fallo (%d):\n%s\n(cierra lo que use %s o usa --forzar)" % (
            codigo, sin_avisos_hdiutil(out), punto))


def cmd_desmontar(a):
    punto = os.path.abspath(a.punto)
    enl = enlace_de_imgkit(punto)
    if enl:
        real, reg = enl
        if os.path.ismount(real):
            desmontar_punto(real, a.forzar)
            decir("Desmontado %s (el volumen estaba en %s)" % (punto, real))
        else:
            decir("%s no estaba montado (enlace viejo de imgkit, p. ej. tras reiniciar)." % punto)
        for m in quitar_montaje_auxiliar(real, reg):
            decir("  " + m)
        return 0
    if os.path.islink(punto):
        fallar("%s es un enlace simbolico que no creo 'imgkit montar-fat'" % punto)
    if not os.path.ismount(punto):
        fallar("%s no es un punto de montaje" % punto)
    desmontar_punto(punto, a.forzar)
    decir("Desmontado %s" % punto)
    reg = leer_registro(os.path.realpath(punto))
    if reg:  # era la carpeta auxiliar de un montaje con enlace
        for m in quitar_montaje_auxiliar(os.path.realpath(punto), reg):
            decir("  " + m)
    return 0


# ---------------------------------------------------------------- main

def main(argv=None):
    try:
        sys.stdout.reconfigure(errors="backslashreplace")
        sys.stderr.reconfigure(errors="backslashreplace")
    except AttributeError:
        pass
    ap = argparse.ArgumentParser(
        prog="imgkit",
        description="Extrae, edita y reempaca imagenes ext2/ext3 sin montarlas (debugfs); monta FAT con hdiutil.")
    ap.add_argument("--version", action="version", version="imgkit %s" % VERSION)
    sub = ap.add_subparsers(dest="cmd", metavar="subcomando")
    s = sub.add_parser("info", help="resumen de dumpe2fs -h y chequeo con e2fsck (sin escribir el original)")
    s.add_argument("img")
    s = sub.add_parser("extraer", help="copia editable del FS en <dir>/arbol + <dir>/manifest.json")
    s.add_argument("img")
    s.add_argument("dir")
    s.add_argument("--forzar", action="store_true",
                   help="extraer aunque haya nombres que chocan en el Mac (se omiten y se listan)")
    s = sub.add_parser("diff", help="cambios pendientes en <dir>/arbol contra el manifest")
    s.add_argument("dir")
    s.add_argument("--json", action="store_true", help="salida en JSON")
    s = sub.add_parser("empacar", help="genera una imagen nueva aplicando solo los cambios")
    s.add_argument("dir")
    s.add_argument("img_salida")
    s.add_argument("--sobrescribir", action="store_true", help="reemplazar img_salida si ya existe")
    for c, h in (("ls", "lista un directorio (debugfs ls -l)"), ("cat", "vuelca un archivo a stdout"),
                 ("stat", "muestra el inodo (debugfs stat)")):
        s = sub.add_parser(c, help=h)
        s.add_argument("img")
        s.add_argument("ruta")
        s.add_argument("--crudo", action="store_true",
                       help="no aplicar el journal en una copia temporal aunque haya needs_recovery")
    s = sub.add_parser("montar-fat", help="monta una imagen FAT con hdiutil (solo lectura salvo --rw)")
    s.add_argument("img")
    s.add_argument("punto")
    s.add_argument("--rw", action="store_true", help="lectura-escritura (se niega con originales)")
    s = sub.add_parser("desmontar", help="desmonta un punto de montaje creado con montar-fat")
    s.add_argument("punto")
    s.add_argument("--forzar", action="store_true", help="hdiutil detach -force")
    a = ap.parse_args(argv)
    if not a.cmd:
        ap.print_help()
        return 2
    despacho = {"info": cmd_info, "extraer": cmd_extraer, "diff": cmd_diff, "empacar": cmd_empacar,
                "ls": cmd_atajo, "cat": cmd_atajo, "stat": cmd_atajo,
                "montar-fat": cmd_montar_fat, "desmontar": cmd_desmontar}
    for s in (signal.SIGTERM, signal.SIGHUP):
        signal.signal(s, _al_recibir_senal)
    try:
        return despacho[a.cmd](a) or 0
    except ErrorKit as ex:
        print("ERROR: %s" % ex, file=sys.stderr, flush=True)
        return 1
    except KeyboardInterrupt:
        print("Interrumpido (SIGINT); temporales borrados.", file=sys.stderr, flush=True)
        return 130
    except Terminado as ex:
        print("Interrumpido (senal %d); temporales borrados." % ex.signum, file=sys.stderr, flush=True)
        return 128 + ex.signum
    except OSError as ex:  # problemas del Mac (permisos, disco lleno...) sin traceback
        donde = " (%s)" % ex.filename if getattr(ex, "filename", None) else ""
        print("ERROR: %s%s" % (_error_os(ex), donde), file=sys.stderr, flush=True)
        return 1
    except Exception as ex:
        print("ERROR interno de imgkit: %s: %s" % (type(ex).__name__, ex), file=sys.stderr, flush=True)
        if os.environ.get("IMGKIT_DEBUG"):
            traceback.print_exc()
        else:
            print("(define IMGKIT_DEBUG=1 para ver el detalle)", file=sys.stderr, flush=True)
        return 1


if __name__ == "__main__":
    sys.exit(main())
