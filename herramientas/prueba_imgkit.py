#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Pruebas de punta a punta de imgkit (solo biblioteca estandar; correr con python3 -I).

  python3 -I prueba_imgkit.py sintetica [--conservar]   (a) imagenes ext3 sinteticas
  python3 -I prueba_imgkit.py arreglos                  fallas de la revision 1 (protecciones por
                                                        identidad, montar en trabajo/, nombres >255 bytes,
                                                        errores del Mac, senales, detalles menores)
  python3 -I prueba_imgkit.py fat                       montar-fat/desmontar (+ p1 solo lectura)
  python3 -I prueba_imgkit.py p5                        (b) particion /system real
  python3 -I prueba_imgkit.py originales                md5 de las imagenes originales

El "oraculo" que compara imagenes usa SOLO debugfs (ls -p, stat, dump), no el
lector propio de imgkit, para que la verificacion sea independiente.
Todo se escribe en ../trabajo y se borra al final (salvo trabajo/p5 y --conservar).
"""

import base64
import glob
import hashlib
import json
import os
import random
import re
import shutil
import signal
import subprocess
import sys
import tempfile
import time
import unicodedata

HERR = os.path.dirname(os.path.realpath(__file__))
RAIZ = os.path.dirname(HERR)
IMGKIT = os.path.join(HERR, "imgkit")
TRABAJO = os.path.join(RAIZ, "trabajo")
PARTICIONES = os.path.join(RAIZ, "particiones")
E2 = os.environ.get("IMGKIT_E2FSPROGS", "/opt/homebrew/opt/e2fsprogs/sbin")
DEBUGFS = os.path.join(E2, "debugfs")
E2FSCK = os.path.join(E2, "e2fsck")
MKE2FS = os.path.join(E2, "mke2fs")
DUMPE2FS = os.path.join(E2, "dumpe2fs")
ENTORNO_C = dict(os.environ, LC_ALL="C", LANG="C")

ORIGINALES = {
    "particiones/mmcblk0p5_system_ext3.img": "8a5f8adee8d74ce1c61aabf0f1f945b7",
    "particiones/mmcblk0p6_data_ext3.img": "e2938a5b882317c9ef76ab522aae87ba",
    "particiones/mmcblk0p3_factory.img": "65ad294a287ccf94d6e909bf5cc1f35c",
    "particiones/mmcblk0p4_boot_sb.img": "d9ae8a8a262a87a9f0c9e68e29e0fb7b",
    "particiones/mmcblk0p1_imdata_fat32.img": "4c7b1f54a0306863d2e549804becd3a9",
    "particiones/mmcblk0_inicio_1MiB.img": "5743a40206582da270ba3d161a454aac",
    "respaldo_emmc/mmcblk0_full.img": "722998988a8c258502037a37eff1bd50",
}

RESULTADOS = []


def chequear(nombre, cond, detalle=""):
    RESULTADOS.append((nombre, bool(cond)))
    linea = ("  OK    " if cond else "  FALLA ") + nombre
    if not cond and detalle != "":
        linea += "\n          " + str(detalle)[:3000].replace("\n", "\n          ")
    print(linea, flush=True)
    return bool(cond)


def seccion(t):
    print("\n== %s" % t, flush=True)


def correr(cmd, cwd=None, env=None):
    p = subprocess.run(cmd, cwd=cwd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, env=env or ENTORNO_C)
    return p.returncode, p.stdout, p.stderr


def ik(*args, **kw):
    env = dict(os.environ)
    env.update(kw.get("env", {}))
    c, o, e = correr([IMGKIT] + [str(x) for x in args], env=env)
    return c, (o + e).decode("utf-8", "replace")


def ik_bytes(*args):
    c, o, e = correr([IMGKIT] + [str(x) for x in args], env=dict(os.environ))
    return c, o, e.decode("utf-8", "replace")


def md5_archivo(ruta):
    h = hashlib.md5()
    with open(ruta, "rb") as f:
        for b in iter(lambda: f.read(1 << 20), b""):
            h.update(b)
    return h.hexdigest()


def md5_bytes(b):
    return hashlib.md5(b).hexdigest()


def copia_con_journal(origen, destino):
    shutil.copyfile(origen, destino)
    os.chmod(destino, 0o644)
    c, o, e = correr([E2FSCK, "-fy", destino])
    assert (c & ~3) == 0, "e2fsck -fy fallo en %s: %s" % (destino, o + e)


def features(img):
    c, o, e = correr([DUMPE2FS, "-h", img])
    for l in o.decode().splitlines():
        if l.startswith("Filesystem features:"):
            return set(l.split(":", 1)[1].split())
    return set()


def e2fsck_n(img):
    c, o, e = correr([E2FSCK, "-fn", img])
    return c


# ---------------------------------------------------------------- oraculo con debugfs

RE_LS = re.compile(rb"^/(\d+)/([0-7]+)/(-?\d+)/(-?\d+)/(.*)/(\d*)/$")
TIPOS = {0o100000: "archivo", 0o040000: "directorio", 0o120000: "symlink", 0o020000: "dispositivo_caracter",
         0o060000: "dispositivo_bloque", 0o010000: "fifo", 0o140000: "socket"}


def debugfs_guion(img, lineas, cwd):
    with open(os.path.join(cwd, "o.guion"), "wb") as f:
        f.write(b"\n".join(lineas) + b"\n")
    p = subprocess.run([DEBUGFS, "-f", "o.guion", img], cwd=cwd, stdout=subprocess.PIPE,
                       stderr=subprocess.STDOUT, env=ENTORNO_C)
    salidas, k = [], 0
    for l in p.stdout.split(b"\n"):
        if k < len(lineas) and l == b"debugfs: " + lineas[k]:
            salidas.append([])
            k += 1
        elif salidas:
            salidas[-1].append(l)
    assert k == len(lineas), "debugfs ejecuto %d de %d comandos" % (k, len(lineas))
    return salidas


def oraculo(img):
    """ruta(bytes) -> dict(inodo, tipo, modo, uid, gid, tamano, enlaces, mtime, md5|destino|disp) via debugfs."""
    tmp = tempfile.mkdtemp(prefix=".oraculo_", dir=TRABAJO)
    try:
        ent = {}
        pend = [(b"/", 2)]
        while pend:
            sal = debugfs_guion(img, [b"ls -p <%d>" % i for _r, i in pend], tmp)
            sig = []
            for (ruta, _i), lineas in zip(pend, sal):
                for l in lineas:
                    m = RE_LS.match(l)
                    if not m:
                        continue
                    nombre, ino = m.group(5), int(m.group(1))
                    if nombre == b".." or ino == 0:
                        continue
                    if nombre == b".":
                        if ruta != b"/":
                            continue
                        r = b"/"
                    else:
                        r = (b"" if ruta == b"/" else ruta) + b"/" + nombre
                    modo = int(m.group(2), 8)
                    ent[r] = {"inodo": ino, "tipo": TIPOS[modo & 0o170000], "modo": modo & 0o7777,
                              "uid": int(m.group(3)) & 0xFFFFFFFF, "gid": int(m.group(4)) & 0xFFFFFFFF}
                    if ent[r]["tipo"] == "directorio" and r != b"/":
                        sig.append((r, ino))
            pend = sig
        inodos = sorted(set(e["inodo"] for e in ent.values()))
        sal = debugfs_guion(img, [b"stat <%d>" % i for i in inodos], tmp)
        info = {}
        for i, lineas in zip(inodos, sal):
            txt = b"\n".join(lineas)
            d = {"enlaces": int(re.search(rb"Links: (\d+)", txt).group(1)),
                 "mtime": int(re.search(rb"mtime: 0x([0-9a-f]+)", txt).group(1), 16),
                 "tamano": int(re.search(rb"Size: (\d+)", txt).group(1))}
            m = re.search(rb'Fast link dest: "(.*)"', txt)
            if m:
                d["destino"] = m.group(1)
            m = re.search(rb"Device major/minor number: (\d+):(\d+)", txt)
            if m:
                d["disp"] = (int(m.group(1)), int(m.group(2)))
            info[i] = d
        volcar = sorted(set(e["inodo"] for e in ent.values() if e["tipo"] == "archivo" or
                            (e["tipo"] == "symlink" and "destino" not in info[e["inodo"]])))
        if volcar:
            debugfs_guion(img, [b"dump <%d> v%d" % (i, i) for i in volcar], tmp)
        for r, e in ent.items():
            e.update(info[e["inodo"]])
            if e["tipo"] == "archivo":
                e["md5"] = md5_archivo(os.path.join(tmp, "v%d" % e["inodo"]))
            elif e["tipo"] == "symlink" and "destino" not in e:
                with open(os.path.join(tmp, "v%d" % e["inodo"]), "rb") as f:
                    e["destino"] = f.read()
            if e["tipo"] == "directorio":
                e.pop("tamano")  # el tamano de un directorio no es contenido
        return ent
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


def diferencias(a, b, ignorar_rutas=(), campos_ignorar=()):
    dif = []
    for r in sorted(set(a) | set(b)):
        if r in ignorar_rutas:
            continue
        if r not in a or r not in b:
            dif.append((r, "solo en " + ("salida" if r not in a else "referencia")))
            continue
        for k in sorted(set(a[r]) | set(b[r])):
            if k in campos_ignorar:
                continue
            if a[r].get(k) != b[r].get(k):
                dif.append((r, k, a[r].get(k), b[r].get(k)))
    return dif


def manifest_vs_oraculo(man, ora):
    """Compara manifest.json con el oraculo de debugfs."""
    dif = []
    ent = dict((os.fsencode(k), v) for k, v in man["entradas"].items())
    for r in sorted(set(ent) | set(ora)):
        if r not in ent or r not in ora:
            dif.append((r, "falta en " + ("manifest" if r not in ent else "oraculo")))
            continue
        e, o = ent[r], ora[r]
        pares = [("tipo", e["tipo"], o["tipo"]), ("modo", int(e["modo"], 8), o["modo"]),
                 ("uid", e["uid"], o["uid"]), ("gid", e["gid"], o["gid"]),
                 ("inodo", e["inodo"], o["inodo"]), ("enlaces", e["enlaces"], o["enlaces"]),
                 ("mtime", e["mtime"], o["mtime"])]
        if e["tipo"] != "directorio":
            pares.append(("tamano", e["tamano"], o["tamano"]))
        if e["tipo"] == "archivo":
            pares.append(("md5", e.get("md5"), o.get("md5")))
        if e["tipo"] == "symlink":
            pares.append(("destino", os.fsencode(e["destino"]), o.get("destino")))
        if e["tipo"].startswith("dispositivo"):
            pares.append(("disp", tuple(e["dispositivo"]), o.get("disp")))
        for k, x, y in pares:
            if x != y:
                dif.append((r, k, x, y))
    return dif


# ---------------------------------------------------------------- imagen sintetica

NOMBRE_255 = ("n" * 251 + ".txt").encode()
DESTINO_LENTO = b"/0123456789/0123456789/0123456789/0123456789/0123456789/0123456789/fin"


def construir_sintetica(img, fuentes, con_choques=False, con_journal=True):
    os.makedirs(fuentes)
    rnd = random.Random(1234)

    def f(nombre, datos):
        with open(os.path.join(fuentes, nombre), "wb") as fh:
            fh.write(datos)

    f("build.prop", b"ro.prueba=CRUDO\nro.build.id=SINTETICA\n")
    f("su", b"\x7fELF su falso\n" * 10)
    f("toolbox", bytes(rnd.getrandbits(8) for _ in range(5000)))
    f("uno.apk", bytes(rnd.getrandbits(8) for _ in range(300 * 1024)))
    f("dos.apk", b"PK dos\n")
    f("vacio", b"")
    f("texto", b"contenido de texto\n")
    f("hard", b"contenido del hardlink\n")
    f("par", b"par de hardlinks\n")
    f("secreto", b"secreto\n")
    f("profundo", b"muy adentro\n")
    with open(os.path.join(fuentes, "disperso"), "wb") as fh:
        fh.write(b"inicio")
        fh.seek(70000 * 1024)
        fh.write(bytes(rnd.getrandbits(8) for _ in range(3000)))
    L = [
        "mkdir /bin", "mkdir /app", "mkdir /datos", "mkdir /datos/sub", "mkdir /datos/sub/profundo",
        "mkdir /datos/sub/profundo/nivel3", "mkdir /datos/sub/profundo/nivel3/nivel4",
        "mkdir /datos/sticky", "mkdir /datos/privado", "mkdir /enlaces", "mkdir /dev", "mkdir /xattr",
        "write build.prop /build.prop",
        "write su /bin/su", "sif /bin/su mode 0106755", "sif /bin/su gid 2000",
        "write toolbox /bin/toolbox", "sif /bin/toolbox mode 0100755", "sif /bin/toolbox gid 2000",
        "symlink /bin/sh toolbox",
        "write su /bin/setgid_tool", "sif /bin/setgid_tool mode 0102755",
        "write uno.apk /app/Uno.apk", "sif /app/Uno.apk uid 1000", "sif /app/Uno.apk gid 1000",
        "write dos.apk /app/Dos.apk", "sif /app/Dos.apk uid 1000", "sif /app/Dos.apk gid 1000",
        "write vacio /app/vacio.txt",
        'write texto "/app/con espacio ""y"" comillas.txt"',
        'write texto "/app/-raro #1 $x;`y`.txt"',
        'write texto "/app/ñandú café.txt"',
        "write hard /datos/hard_a", "sif /datos/hard_a mode 0100640", "sif /datos/hard_a uid 2000",
        "sif /datos/hard_a gid 3000", "link /datos/hard_a /datos/sub/hard_b", "sif /datos/hard_a links_count 2",
        "write par /datos/par1", "link /datos/par1 /datos/par2", "sif /datos/par1 links_count 2",
        "write profundo /datos/sub/profundo/nivel3/nivel4/archivo.txt",
        "write disperso /datos/sub/disperso.bin",
        "sif /datos/sticky mode 041777",
        "write secreto /datos/privado/secreto", "sif /datos/privado/secreto mode 0100400",
        "sif /datos/privado/secreto uid 70000", "sif /datos/privado/secreto gid 70001",
        "sif /datos/privado mode 040500",
        "write texto /datos/cero", "sif /datos/cero mode 0100000",
        "sif /datos mode 040771", "sif /datos uid 1000", "sif /datos gid 1000",
        "symlink /enlaces/rapido ../build.prop",
        "symlink /enlaces/lento " + DESTINO_LENTO.decode(),
        "symlink /enlaces/roto no/existe",
        "symlink /enlaces/a_dir ../app",
        "symlink /enlaces/abs /system/bin/sh",
        "cd /dev", "mknod null c 1 3", "mknod sda b 8 0", "mknod fifo p", "cd /",
        "sif /dev/null mode 020666", "sif /dev/sda mode 060660", "sif /dev/sda gid 6", "sif /dev/fifo mode 010644",
        "write texto /xattr/archivo_ea",
        "ea_set /xattr/archivo_ea user.prueba valor1",
        "ea_set /xattr/archivo_ea security.selinux u:object_r:system_file:s0",
        "write texto /" + NOMBRE_255.decode(),
        "sif /bin/su mtime @1300000000", "sif /app/Uno.apk mtime @1234567890", "sif /datos/hard_a mtime @1111111111",
        "sif /enlaces/roto mtime @1000000000", "sif /datos mtime @1200000000",
    ]
    if con_choques:
        L += ["mkdir /colision", "write texto /colision/Readme", "write dos.apk /colision/README",
              "mkdir /colision/Sub", "write texto /colision/Sub/a.txt",
              "mkdir /colision/sub", "write profundo /colision/sub/b.txt"]
    c, o, e = correr([MKE2FS, "-q", "-F", "-t", "ext3", "-b", "1024", "-I", "128", "-O", "^large_file",
                      "-L", "SINTETICA", img, "16M"])
    assert c == 0, o + e
    with open(os.path.join(fuentes, "construir.debugfs"), "wb") as fh:
        fh.write("\n".join(L).encode("utf-8") + b"\n")
    c, o, e = correr([DEBUGFS, "-w", "-f", "construir.debugfs", img], cwd=fuentes)
    salida = (o + e).decode("utf-8", "replace")
    raros = [l for l in salida.splitlines() if l.strip() and not l.startswith("debugfs")
             and not l.startswith("Allocated inode")]
    assert not raros, "errores construyendo la imagen sintetica: %s" % raros
    assert e2fsck_n(img) == 0, "la imagen sintetica no quedo limpia"
    if con_journal:
        # Transaccion pendiente en el journal que cambia el bloque de /build.prop:
        # crudo dice CRUDO, con el journal aplicado dice JRNAL.
        c, o, e = correr([DEBUGFS, "-R", "bmap /build.prop 0", img])
        blk = int(o.decode().strip().splitlines()[-1])
        with open(os.path.join(fuentes, "build.prop"), "rb") as fh:
            cont = fh.read().replace(b"CRUDO", b"JRNAL")
        f("bloque_journal", cont + b"\0" * (1024 - len(cont)))
        f("journal.debugfs", b"jo\njw -b %d bloque_journal\njc\n" % blk)
        c, o, e = correr([DEBUGFS, "-w", "-f", "journal.debugfs", img], cwd=fuentes)
        assert "needs_recovery" in features(img), "no quedo needs_recovery"


# ---------------------------------------------------------------- prueba (a)

def prueba_sintetica(conservar):
    base = os.path.join(TRABAJO, "prueba_sintetica")
    if os.path.exists(base):
        shutil.rmtree(base)
    os.makedirs(base)
    imgA = os.path.join(base, "A.img")
    construir_sintetica(imgA, os.path.join(base, "fuentesA"))
    ref = os.path.join(base, "A_ref.img")
    copia_con_journal(imgA, ref)
    ora_ref = oraculo(ref)
    feats_orig = features(imgA)
    md5_imgA = md5_archivo(imgA)

    seccion("info / atajos sobre imagen con needs_recovery")
    c, out = ik("info", imgA)
    chequear("info sale con 0", c == 0, out)
    chequear("info detecta needs_recovery", "needs_recovery: SI" in out, out)
    chequear("info reporta e2fsck sin journal, -fy y con journal", all(
        x in out for x in ("SIN reproducir", "reproduce el journal", "CON el journal aplicado")), out)
    c, o, e = ik_bytes("cat", imgA, "/build.prop")
    chequear("cat aplica el journal (JRNAL)", c == 0 and b"ro.prueba=JRNAL" in o, (c, o, e))
    c, o, e = ik_bytes("cat", "--crudo", imgA, "/build.prop")
    chequear("cat --crudo lee tal cual (CRUDO)", c == 0 and b"ro.prueba=CRUDO" in o, (c, o, e))
    c, out = ik("ls", imgA, "/app")
    chequear("ls lista nombres raros", c == 0 and "comillas.txt" in out and "Uno.apk" in out, out)
    c, out = ik("stat", imgA, "/bin/su")
    chequear("stat muestra modo 06755 y grupo 2000", c == 0 and "06755" in out and "2000" in out, out)
    c, out = ik("cat", imgA, "/no/existe")
    chequear("cat de ruta inexistente sale con error", c != 0, out)

    seccion("extraer")
    dirA = os.path.join(base, "A")
    c, out = ik("extraer", imgA, dirA)
    chequear("extraer sale con 0", c == 0, out)
    with open(os.path.join(dirA, "manifest.json"), "rb") as fh:
        man = json.loads(fh.read().decode("utf-8"))
    chequear("manifest: md5 del origen", man["origen"]["md5"] == md5_imgA, man["origen"])
    dif = manifest_vs_oraculo(man, ora_ref)
    chequear("manifest == oraculo debugfs con journal aplicado (%d entradas)" % len(ora_ref), not dif, dif[:10])
    arbol = os.path.join(dirA, "arbol")
    ab = os.fsencode(arbol)
    problemas = []
    for r, o in ora_ref.items():
        p = ab + (b"" if r == b"/" else r)
        e = man["entradas"][os.fsdecode(r)]
        if o["tipo"] in ("dispositivo_caracter", "dispositivo_bloque", "fifo", "socket"):
            if os.path.lexists(p) or "no_extraido" not in e:
                problemas.append((r, "especial extraido o sin no_extraido"))
            continue
        try:
            os.lstat(p)
        except OSError as ex:
            problemas.append((r, str(ex)))
            continue
        if o["tipo"] == "archivo":
            if md5_archivo(p) != o["md5"]:
                problemas.append((r, "md5"))
            if not os.access(p, os.W_OK):
                problemas.append((r, "no editable"))
        elif o["tipo"] == "symlink":
            if os.readlink(p) != o["destino"]:
                problemas.append((r, "destino"))
        elif o["tipo"] == "directorio":
            if not os.access(p, os.W_OK | os.X_OK):
                problemas.append((r, "directorio no editable"))
    chequear("arbol: contenido, symlinks y especiales correctos", not problemas, problemas[:10])
    chequear("arbol: hardlink conservado en el Mac",
             os.stat(os.path.join(arbol, "datos/hard_a")).st_ino == os.stat(os.path.join(arbol, "datos/sub/hard_b")).st_ino)
    with open(os.path.join(arbol, "build.prop"), "rb") as fh:
        chequear("arbol: build.prop con el journal aplicado", b"JRNAL" in fh.read())
    xa = man["entradas"]["/xattr/archivo_ea"].get("xattrs", {})
    chequear("manifest: xattrs registrados", base64.b64decode(xa.get("user.prueba", "")) == b"valor1" and
             base64.b64decode(xa.get("security.selinux", "")) == b"u:object_r:system_file:s0", xa)
    chequear("manifest: modo con setuid/setgid/sticky", man["entradas"]["/bin/su"]["modo"] == "06755" and
             man["entradas"]["/datos/sticky"]["modo"] == "01777" and
             man["entradas"]["/bin/setgid_tool"]["modo"] == "02755")
    chequear("manifest: uid > 65535", man["entradas"]["/datos/privado/secreto"]["uid"] == 70000 and
             man["entradas"]["/datos/privado/secreto"]["gid"] == 70001)
    chequear("manifest: dispositivo 1:3", man["entradas"]["/dev/null"].get("dispositivo") == [1, 3])
    c, out = ik("extraer", imgA, dirA)
    chequear("extraer se niega si ya existe arbol/manifest", c != 0 and "ya tiene" in out, out)

    seccion("diff / empacar sin cambios")
    c, out = ik("diff", dirA)
    chequear("diff vacio tras extraer", c == 0 and "Sin cambios pendientes." in out, out)
    sc = os.path.join(base, "A_sin_cambios.img")
    c, out = ik("empacar", dirA, sc)
    chequear("empacar sin cambios sale con 0", c == 0 and os.path.isfile(sc), out)
    dif = diferencias(ora_ref, oraculo(sc))
    chequear("sin cambios: oraculo identico al original con journal (md5, modo, uid, gid, symlinks, mtime, inodos)",
             not dif, dif[:10])
    chequear("sin cambios: e2fsck -fn limpio", e2fsck_n(sc) == 0)
    chequear("sin cambios: features = original sin needs_recovery", features(sc) == feats_orig - {"needs_recovery"},
             (features(sc), feats_orig))
    chequear("el original sintetico no cambio", md5_archivo(imgA) == md5_imgA)

    seccion("protecciones de empacar")
    md5_sc = md5_archivo(sc)
    c, out = ik("empacar", dirA, sc)
    chequear("se niega si la salida existe sin --sobrescribir", c != 0 and "ya existe" in out and md5_archivo(sc) == md5_sc, out)
    c, out = ik("empacar", dirA, sc, "--sobrescribir")
    chequear("--sobrescribir funciona", c == 0, out)
    c, out = ik("empacar", dirA, imgA, "--sobrescribir")
    chequear("se niega a escribir sobre la imagen original del manifest", c != 0 and "original" in out and
             md5_archivo(imgA) == md5_imgA, out)
    sl = os.path.join(base, "solo_lectura.img")
    shutil.copyfile(sc, sl)
    os.chmod(sl, 0o444)
    md5_sl = md5_archivo(sl)
    c, out = ik("empacar", dirA, sl, "--sobrescribir")
    chequear("se niega con un archivo chmod 444", c != 0 and "solo lectura" in out and md5_archivo(sl) == md5_sl, out)
    os.chmod(sl, 0o644)
    os.remove(sl)
    prot = os.path.join(base, "protegida")
    os.makedirs(prot)
    c, out = ik("empacar", dirA, os.path.join(prot, "x.img"), env={"IMGKIT_PROTEGIDOS": prot})
    chequear("se niega dentro de una carpeta protegida", c != 0 and "protegida" in out and
             not os.listdir(prot), out)
    c, out = ik("extraer", imgA, os.path.join(prot, "x"), env={"IMGKIT_PROTEGIDOS": prot})
    chequear("extraer se niega dentro de una carpeta protegida", c != 0 and "protegida" in out and
             not os.listdir(prot), out)
    c, out = ik("empacar", dirA, os.path.join(arbol, "x.img"))
    chequear("empacar se niega a dejar la salida dentro de arbol/", c != 0 and
             not os.path.exists(os.path.join(arbol, "x.img")), out)

    seccion("cambios: editar, agregar, borrar, metadatos, hardlinks, symlinks")
    nuevo_build = None
    with open(os.path.join(arbol, "build.prop"), "ab") as fh:
        fh.write(b"# cambio de prueba\n")
    with open(os.path.join(arbol, "build.prop"), "rb") as fh:
        nuevo_build = fh.read()
    with open(os.path.join(arbol, "bin/su"), "wb") as fh:
        fh.write(b"\x7fELF su nuevo\n")
    with open(os.path.join(arbol, "datos/hard_a"), "ab") as fh:  # en sitio: el hardlink del Mac sigue
        fh.write(b"linea agregada al hardlink\n")
    with open(os.path.join(arbol, "app/Nuevo.apk"), "wb") as fh:
        fh.write(b"PK nuevo apk\n" * 100)
    with open(os.path.join(arbol, "app/sin_meta.txt"), "wb") as fh:
        fh.write(b"sin metadatos\n")
    os.chmod(os.path.join(arbol, "app/sin_meta.txt"), 0o664)
    os.makedirs(os.path.join(arbol, "xbin"))
    with open(os.path.join(arbol, "xbin/su"), "wb") as fh:
        fh.write(b"#!/system/bin/sh\necho su\n")
    os.chmod(os.path.join(arbol, "xbin/su"), 0o755)
    os.makedirs(os.path.join(arbol, "nuevo/a/b/c"))
    with open(os.path.join(arbol, "nuevo/a/b/c/hondo.txt"), "wb") as fh:
        fh.write(b"hondo\n")
    with open(os.path.join(arbol, "nuevo/h1"), "wb") as fh:
        fh.write(b"par nuevo\n")
    os.link(os.path.join(arbol, "nuevo/h1"), os.path.join(arbol, "nuevo/h2"))
    os.symlink("../build.prop", os.path.join(arbol, "enlaces/nuevo"))
    os.remove(os.path.join(arbol, "enlaces/roto"))
    os.symlink("ahora/si", os.path.join(arbol, "enlaces/roto"))
    os.remove(os.path.join(arbol, "app/Dos.apk"))
    shutil.rmtree(os.path.join(arbol, "dev"))
    os.remove(os.path.join(arbol, "datos/par2"))
    os.remove(os.path.join(arbol, "enlaces/a_dir"))
    os.makedirs(os.path.join(arbol, "enlaces/a_dir"))
    with open(os.path.join(arbol, "enlaces/a_dir/dentro.txt"), "wb") as fh:
        fh.write(b"ahora es directorio\n")
    raro = "app/nuevo \"raro\" ñ #1.txt"
    with open(os.path.join(arbol, raro), "wb") as fh:
        fh.write(b"nombre raro\n")
    os.rename(os.path.join(arbol, "app/vacio.txt"), os.path.join(arbol, "app/vacio2.txt"))
    open(os.path.join(arbol, "app/.DS_Store"), "wb").close()
    os.link(os.path.join(arbol, "bin/toolbox"), os.path.join(arbol, "bin/toolbox_hl"))
    os.remove(os.path.join(arbol, "datos/cero"))  # ln -f: un existente pasa a ser hardlink de otro sin cambios
    os.link(os.path.join(arbol, "bin/toolbox"), os.path.join(arbol, "datos/cero"))
    meta = {"/app/Nuevo.apk": {"uid": 1000, "gid": 1000, "modo": "0644"},
            "/xbin": {"uid": 0, "gid": 2000, "modo": "0751"},
            "/xbin/su": {"uid": 0, "gid": 2000, "modo": "06755"},
            "/app/Uno.apk": {"uid": 1001, "gid": 1002, "modo": "0600"},
            "/datos/sticky": {"uid": 5, "modo": "01777"}}
    with open(os.path.join(dirA, "metadatos.json"), "w") as fh:
        json.dump(meta, fh, indent=1)
    esperados_m = {"/build.prop", "/bin/su", "/datos/hard_a", "/datos/sub/hard_b", "/enlaces/roto", "/datos/cero"}
    esperados_a = {"/app/Nuevo.apk", "/app/sin_meta.txt", "/xbin", "/xbin/su", "/nuevo", "/nuevo/a", "/nuevo/a/b",
                   "/nuevo/a/b/c", "/nuevo/a/b/c/hondo.txt", "/nuevo/h1", "/nuevo/h2", "/enlaces/nuevo",
                   "/enlaces/a_dir", "/enlaces/a_dir/dentro.txt", "/" + raro, "/app/vacio2.txt", "/bin/toolbox_hl"}
    esperados_d = {"/app/Dos.apk", "/dev", "/dev/null", "/dev/sda", "/dev/fifo", "/datos/par2", "/enlaces/a_dir",
                   "/app/vacio.txt"}
    esperados_o = {"/app/Uno.apk", "/datos/sticky"}
    c, out = ik("diff", "--json", dirA)
    try:
        dj = json.loads(out)
    except ValueError:
        dj = {}
    chequear("diff --json: modificados exactos", set(x["ruta"] for x in dj.get("modificados", [])) == esperados_m, out)
    chequear("diff --json: nuevos exactos", set(x["ruta"] for x in dj.get("nuevos", [])) == esperados_a,
             sorted(set(x["ruta"] for x in dj.get("nuevos", [])) ^ esperados_a))
    chequear("diff --json: borrados exactos (incluye especiales no extraidos)",
             set(x["ruta"] for x in dj.get("borrados", [])) == esperados_d,
             sorted(set(x["ruta"] for x in dj.get("borrados", [])) ^ esperados_d))
    chequear("diff --json: overrides exactos", set(x["ruta"] for x in dj.get("overrides", [])) == esperados_o, out)
    chequear("diff --json: .DS_Store ignorado y sin errores", dj.get("ignorados") == ["/app/.DS_Store"] and
             not dj.get("errores"), (dj.get("ignorados"), dj.get("errores")))
    c, out = ik("diff", dirA)
    chequear("diff texto lista M/A/D/O", c == 0 and "  M /build.prop" in out and "  A /xbin/su" in out and
             "  D /dev/null" in out and "  O /app/Uno.apk" in out, out)
    chequear("diff texto explica los hardlinks", "hardlink de /bin/toolbox: comparte su inodo" in out and
             "hardlink de /nuevo/h1" in out, out)
    print("    " + "\n    ".join(out.splitlines()))
    mod = os.path.join(base, "A_mod.img")
    c, out = ik("empacar", dirA, mod)
    chequear("empacar con cambios sale con 0", c == 0 and os.path.isfile(mod), out)
    om = oraculo(mod)
    b = lambda s: s.encode("utf-8")
    # toolbox gana un nombre (toolbox_hl) y par1 pierde uno (par2): cambia su numero de enlaces
    cambiadas = set(b(x) for x in esperados_m | esperados_a | esperados_d | esperados_o) | {b"/bin/toolbox", b"/datos/par1"}
    padres_tocados = {b"/", b"/app", b"/bin", b"/datos", b"/datos/sub", b"/enlaces", b"/nuevo"}
    dif = [d for d in diferencias(ora_ref, om, ignorar_rutas=cambiadas)
           if not (d[0] in padres_tocados and d[1] in ("tamano", "enlaces"))]
    chequear("todo lo no tocado sigue identico (md5, modo, uid, gid, symlinks, mtime, inodos)", not dif, dif[:10])

    def ok(r, **kv):
        e = om.get(b(r))
        malos = dict((k, (v, e.get(k) if e else None)) for k, v in kv.items() if not e or e.get(k) != v)
        return chequear("%s %s" % (r, ", ".join("%s=%s" % (k, oct(v) if k == "modo" else v) for k, v in kv.items())),
                        not malos, malos)

    ok("/build.prop", md5=md5_bytes(nuevo_build), modo=0o644, uid=0, gid=0, inodo=om[b"/build.prop"]["inodo"])
    ok("/bin/su", md5=md5_bytes(b"\x7fELF su nuevo\n"), modo=0o6755, uid=0, gid=2000)
    with open(os.path.join(arbol, "datos/hard_a"), "rb") as fh:
        md5_hard = md5_bytes(fh.read())
    ok("/datos/hard_a", md5=md5_hard, modo=0o640, uid=2000, gid=3000, enlaces=2)
    ok("/datos/sub/hard_b", md5=md5_hard, inodo=om[b"/datos/hard_a"]["inodo"], enlaces=2)
    ok("/app/Nuevo.apk", uid=1000, gid=1000, modo=0o644, md5=md5_bytes(b"PK nuevo apk\n" * 100))
    ok("/app/sin_meta.txt", uid=0, gid=0, modo=0o644)
    ok("/xbin", tipo="directorio", uid=0, gid=2000, modo=0o751)
    ok("/xbin/su", uid=0, gid=2000, modo=0o6755)
    ok("/nuevo/a/b/c/hondo.txt", md5=md5_bytes(b"hondo\n"), uid=0, gid=0, modo=0o644)
    ok("/nuevo/a/b/c", tipo="directorio", modo=0o755)
    ok("/nuevo/h1", enlaces=2)
    ok("/nuevo/h2", enlaces=2, inodo=om[b"/nuevo/h1"]["inodo"])
    ok("/enlaces/nuevo", tipo="symlink", destino=b"../build.prop", modo=0o777)
    ok("/enlaces/roto", tipo="symlink", destino=b"ahora/si", uid=0, gid=0)
    ok("/enlaces/a_dir", tipo="directorio")
    ok("/enlaces/a_dir/dentro.txt", md5=md5_bytes(b"ahora es directorio\n"))
    ok("/" + raro, md5=md5_bytes(b"nombre raro\n"))
    ok("/app/vacio2.txt", tamano=0)
    ok("/app/Uno.apk", uid=1001, gid=1002, modo=0o600, inodo=ora_ref[b"/app/Uno.apk"]["inodo"],
       md5=ora_ref[b"/app/Uno.apk"]["md5"], mtime=1234567890)
    ok("/datos/sticky", uid=5, modo=0o1777, gid=ora_ref[b"/datos/sticky"]["gid"])
    ok("/datos/par1", enlaces=1, inodo=ora_ref[b"/datos/par1"]["inodo"])
    ok("/bin/toolbox", enlaces=3, inodo=ora_ref[b"/bin/toolbox"]["inodo"], md5=ora_ref[b"/bin/toolbox"]["md5"])
    ok("/bin/toolbox_hl", enlaces=3, inodo=ora_ref[b"/bin/toolbox"]["inodo"])
    ok("/datos/cero", enlaces=3, inodo=ora_ref[b"/bin/toolbox"]["inodo"], modo=0o755, gid=2000,
       md5=ora_ref[b"/bin/toolbox"]["md5"])
    for r in ("/app/Dos.apk", "/dev", "/dev/null", "/dev/sda", "/dev/fifo", "/datos/par2", "/app/vacio.txt",
              "/app/.DS_Store"):
        chequear("%s ya no esta" % r, b(r) not in om)
    chequear("con cambios: e2fsck -fn limpio", e2fsck_n(mod) == 0)
    chequear("con cambios: features = original sin needs_recovery", features(mod) == feats_orig - {"needs_recovery"})

    seccion("limitaciones detectadas antes de escribir")
    ruta_ea = os.path.join(arbol, "xattr/archivo_ea")
    with open(ruta_ea, "rb") as fh:
        orig_ea = fh.read()
    with open(ruta_ea, "ab") as fh:
        fh.write(b"x")
    c, out = ik("diff", dirA)
    chequear("diff marca ERROR al modificar un archivo con xattrs", "ERROR" in out and "atributos extendidos" in out, out)
    no = os.path.join(base, "no_debe_existir.img")
    c, out = ik("empacar", dirA, no)
    chequear("empacar se niega (xattrs) y no crea la salida", c != 0 and not os.path.exists(no), out)
    with open(ruta_ea, "wb") as fh:
        fh.write(orig_ea)
    largo = os.path.join(arbol, "l" * 200, "m" * 200, "n" * 200)
    os.makedirs(largo)
    open(os.path.join(largo, "f"), "wb").close()
    c, out = ik("diff", dirA)
    chequear("diff marca ERROR con rutas demasiado largas para debugfs", "demasiado larga" in out, out)
    c, out = ik("empacar", dirA, no)
    chequear("empacar se niega (ruta larga) y no crea la salida", c != 0 and not os.path.exists(no), out)
    shutil.rmtree(os.path.join(arbol, "l" * 200))
    with open(os.path.join(dirA, "metadatos.json"), "w") as fh:
        json.dump({"/no/existe": {"uid": 1}}, fh)
    c, out = ik("diff", dirA)
    chequear("metadatos.json con ruta inexistente da ERROR", "no existe" in out and "ERROR" in out, out)
    with open(os.path.join(dirA, "metadatos.json"), "w") as fh:
        fh.write('{"/app/Uno.apk": {"modo": 644}}')
    c, out = ik("diff", dirA)
    chequear("metadatos.json con modo no textual da error claro", c != 0 and "octal" in out, out)
    os.remove(os.path.join(dirA, "metadatos.json"))

    seccion("choques de mayusculas, hardlink partido, borrado recursivo de no extraidos")
    imgB = os.path.join(base, "B.img")
    construir_sintetica(imgB, os.path.join(base, "fuentesB"), con_choques=True, con_journal=False)
    refB = os.path.join(base, "B_ref.img")
    copia_con_journal(imgB, refB)
    ora_B = oraculo(refB)
    dirB = os.path.join(base, "B")
    c, out = ik("extraer", imgB, dirB)
    chequear("extraer falla con choques de mayusculas y los lista", c != 0 and "Readme" in out and "README" in out
             and "Sub" in out and not os.path.exists(os.path.join(dirB, "arbol")), out)
    c, out = ik("extraer", "--forzar", imgB, dirB)
    chequear("extraer --forzar funciona y lista lo omitido", c == 0 and "omitida: /colision/Readme" in out and
             "omitida: /colision/sub/b.txt" in out, out)
    with open(os.path.join(dirB, "manifest.json"), "rb") as fh:
        manB = json.loads(fh.read().decode("utf-8"))
    chequear("manifest B == oraculo", not manifest_vs_oraculo(manB, ora_B))
    chequear("omitidos marcados no_extraido", all("no_extraido" in manB["entradas"][x] for x in
                                                   ("/colision/Readme", "/colision/sub", "/colision/sub/b.txt")))
    arbolB = os.path.join(dirB, "arbol")
    with open(os.path.join(arbolB, "colision/README"), "rb") as fh:
        chequear("se extrajo README (el primero en orden de bytes)", fh.read() == b"PK dos\n")
    c, out = ik("diff", dirB)
    chequear("diff B vacio", "Sin cambios pendientes." in out, out)
    scB = os.path.join(base, "B_sin_cambios.img")
    c, out = ik("empacar", dirB, scB)
    chequear("empacar B sin cambios conserva los omitidos", c == 0 and not diferencias(ora_B, oraculo(scB)), out)
    os.rename(os.path.join(arbolB, "colision/README"), os.path.join(arbolB, "colision/Readme.tmp"))
    os.rename(os.path.join(arbolB, "colision/Readme.tmp"), os.path.join(arbolB, "colision/Readme"))
    c, out = ik("diff", dirB)
    chequear("renombrar README->Readme choca con el omitido: ERROR", "no se extrajo" in out and "ERROR" in out, out)
    os.rename(os.path.join(arbolB, "colision/Readme"), os.path.join(arbolB, "colision/README"))
    with open(os.path.join(arbolB, "colision/README"), "ab") as fh:
        fh.write(b"mas\n")
    shutil.rmtree(os.path.join(arbolB, "colision/Sub"))
    tmpf = os.path.join(arbolB, "datos/hard_a.nuevo")
    with open(tmpf, "wb") as fh:
        fh.write(b"hardlink reemplazado\n")
    os.chmod(tmpf, 0o640)
    os.rename(tmpf, os.path.join(arbolB, "datos/hard_a"))  # rompe el hardlink en el Mac
    modB = os.path.join(base, "B_mod.img")
    c, out = ik("empacar", dirB, modB)
    chequear("empacar B con cambios sale con 0", c == 0, out)
    oB = oraculo(modB)
    chequear("Readme omitido intacto", oB.get(b"/colision/Readme") == ora_B[b"/colision/Readme"])
    chequear("sub/ omitido intacto", oB.get(b"/colision/sub/b.txt") == ora_B[b"/colision/sub/b.txt"] and
             b"/colision/sub" in oB)
    chequear("Sub/ borrado", b"/colision/Sub" not in oB and b"/colision/Sub/a.txt" not in oB)
    chequear("README modificado", oB[b"/colision/README"]["md5"] == md5_bytes(b"PK dos\nmas\n"))
    chequear("hardlink partido: hard_a nuevo inodo con 1 enlace y dueno original",
             oB[b"/datos/hard_a"]["md5"] == md5_bytes(b"hardlink reemplazado\n") and oB[b"/datos/hard_a"]["enlaces"] == 1
             and oB[b"/datos/hard_a"]["uid"] == 2000 and oB[b"/datos/hard_a"]["modo"] == 0o640)
    chequear("hardlink partido: hard_b conserva inodo y contenido con 1 enlace",
             oB[b"/datos/sub/hard_b"]["inodo"] == ora_B[b"/datos/sub/hard_b"]["inodo"] and
             oB[b"/datos/sub/hard_b"]["md5"] == ora_B[b"/datos/sub/hard_b"]["md5"] and oB[b"/datos/sub/hard_b"]["enlaces"] == 1)
    chequear("B con cambios: e2fsck -fn limpio", e2fsck_n(modB) == 0)
    shutil.rmtree(os.path.join(arbolB, "colision"))
    c, out = ik("empacar", "--sobrescribir", dirB, modB)
    oB = oraculo(modB)
    chequear("borrar /colision elimina tambien los no extraidos", c == 0 and not any(
        r.startswith(b"/colision") for r in oB) and e2fsck_n(modB) == 0, out)

    if conservar:
        print("\nSe conserva %s" % base)
    else:
        shutil.rmtree(base)


# ---------------------------------------------------------------- FAT

def prueba_fat():
    base = os.path.join(TRABAJO, "prueba_fat")
    if os.path.exists(base):
        shutil.rmtree(base)
    os.makedirs(base)
    mnt = tempfile.mkdtemp(prefix="imgkit_mnt_")  # fuera de ~/Documents (FSKit no monta ahi)
    os.rmdir(mnt)
    fat = os.path.join(base, "fat.img")
    with open(fat, "wb") as fh:
        fh.truncate(40 * 1024 * 1024)
    c, o, e = correr(["mformat", "-i", fat, "-F", "-v", "PRUEBA", "::"])
    hola = os.path.join(base, "hola.txt")
    with open(hola, "wb") as fh:
        fh.write(b"hola fat\n")
    c2, o2, e2 = correr(["mcopy", "-i", fat, hola, "::/HOLA.TXT"])
    chequear("imagen FAT32 de prueba creada con mtools", c == 0 and c2 == 0, (o, e, o2, e2))
    seccion("montar-fat")
    c, out = ik("montar-fat", fat, mnt)
    chequear("montar-fat (solo lectura) sale con 0", c == 0 and os.path.ismount(mnt), out)
    chequear("se ve el archivo", os.path.exists(os.path.join(mnt, "HOLA.TXT")))
    try:
        open(os.path.join(mnt, "nuevo.txt"), "wb").close()
        escribio = True
    except OSError:
        escribio = False
    chequear("en solo lectura no se puede escribir", not escribio)
    c, out = ik("desmontar", mnt)
    chequear("desmontar sale con 0", c == 0 and not os.path.ismount(mnt), out)
    c, out = ik("montar-fat", "--rw", fat, mnt)
    chequear("montar-fat --rw sobre una copia de trabajo", c == 0 and os.path.ismount(mnt), out)
    with open(os.path.join(mnt, "NUEVO.TXT"), "wb") as fh:
        fh.write(b"escrito en rw\n")
    c, out = ik("desmontar", mnt)
    chequear("desmontar tras escribir", c == 0, out)
    c, o, e = correr(["mtype", "-i", fat, "::/NUEVO.TXT"])
    chequear("lo escrito quedo en la imagen (mtools)", o == b"escrito en rw\n", (o, e))
    sl = os.path.join(base, "fat_444.img")
    shutil.copyfile(fat, sl)
    os.chmod(sl, 0o444)
    c, out = ik("montar-fat", "--rw", sl, mnt)
    chequear("--rw se niega con un archivo 444", c != 0 and "solo lectura" in out and not os.path.ismount(mnt), out)
    os.chmod(sl, 0o644)
    seccion("montar-fat con el punto dentro de ~/Documents (FSKit/TCC): carpeta auxiliar + enlace")
    dentro = os.path.join(base, "punto_en_documents")
    c, out = ik("montar-fat", fat, dentro)
    real = os.path.realpath(dentro)
    chequear("montar-fat en trabajo/ sale con 0 y deja un enlace a un volumen montado",
             c == 0 and os.path.islink(dentro) and os.path.ismount(real) and "enlace simbolico" in out, out)
    chequear("se ve el contenido a traves del enlace", os.path.exists(os.path.join(dentro, "HOLA.TXT")))
    try:
        open(os.path.join(dentro, "x.txt"), "wb").close()
        escribio = True
    except OSError:
        escribio = False
    chequear("el enlace lleva a un volumen de solo lectura", not escribio)
    c, out = ik("montar-fat", fat, dentro)
    chequear("montar otra vez en el mismo punto se niega", c != 0 and "ya es un enlace de imgkit" in out, out)
    c, out = ik("desmontar", dentro)
    chequear("desmontar el enlace: desmonta, quita el enlace y la carpeta auxiliar",
             c == 0 and not os.path.lexists(dentro) and not os.path.exists(real) and
             not os.path.exists(real + ".json"), out)
    c, out = ik("desmontar", dentro)
    chequear("un segundo desmontar se niega", c != 0 and "no es un punto de montaje" in out, out)
    vacio = os.path.join(base, "vacio")
    os.mkdir(vacio)
    c, out = ik("montar-fat", "--rw", fat, vacio)
    chequear("--rw con una carpeta vacia existente en trabajo/", c == 0 and os.path.islink(vacio), out)
    if c == 0:
        with open(os.path.join(vacio, "ENLACE.TXT"), "wb") as fh:
            fh.write(b"escrito via enlace\n")
    c, out = ik("desmontar", vacio)
    chequear("al desmontar la carpeta vacia vuelve a estar como antes",
             c == 0 and os.path.isdir(vacio) and not os.path.islink(vacio) and not os.listdir(vacio), out)
    c, o, e = correr(["mtype", "-i", fat, "::/ENLACE.TXT"])
    chequear("lo escrito por el enlace quedo en la imagen (mtools)", o == b"escrito via enlace\n", (o, e))
    c, out = ik("montar-fat", fat, vacio)
    real = os.path.realpath(vacio)
    correr(["hdiutil", "detach", real])  # desmontado por fuera de imgkit: queda un enlace viejo
    c, out = ik("desmontar", vacio)
    chequear("desmontar limpia un enlace viejo (volumen ya desmontado)",
             c == 0 and "no estaba montado" in out and os.path.isdir(vacio) and not os.path.islink(vacio)
             and not os.path.exists(real), out)
    os.rmdir(vacio)
    c, o, e = correr(["hdiutil", "info"])
    chequear("no queda ninguna imagen de prueba adjunta", fat.encode() not in o, o[-500:])
    p1 = os.path.join(PARTICIONES, "mmcblk0p1_imdata_fat32.img")
    if os.path.exists(p1):
        seccion("p1 original (solo lectura)")
        c, out = ik("montar-fat", "--rw", p1, mnt)
        chequear("--rw se niega con la p1 original", c != 0 and ("protegida" in out or "original" in out.lower())
                 and not os.path.ismount(mnt), out)
        c, out = ik("montar-fat", p1, mnt)
        ok = chequear("p1 original montada en solo lectura fuera de ~/Documents", c == 0 and os.path.ismount(mnt), out)
        if ok:
            print("    raiz de p1: %s" % sorted(os.listdir(mnt))[:15])
            c, out = ik("desmontar", mnt)
            chequear("p1 desmontada", c == 0 and not os.path.ismount(mnt), out)
        en_trabajo = os.path.join(base, "montaje_p1")
        c, out = ik("montar-fat", p1, en_trabajo)
        ok = chequear("p1 original montada en solo lectura en trabajo/ (enlace)",
                      c == 0 and os.path.islink(en_trabajo) and os.path.ismount(os.path.realpath(en_trabajo)), out)
        if ok:
            raiz = sorted(os.listdir(en_trabajo))
            print("    raiz de p1 via trabajo/: %s" % raiz)
            chequear("p1 via trabajo/: se ven DCIM, LOST.DIR, gallery, music, updates",
                     all(x in raiz for x in ("DCIM", "LOST.DIR", "gallery", "music", "updates")), raiz)
            try:
                open(os.path.join(en_trabajo, "x.txt"), "wb").close()
                escribio = True
            except OSError:
                escribio = False
            chequear("p1 via trabajo/: no se puede escribir", not escribio)
            c, out = ik("desmontar", en_trabajo)
            chequear("p1 via trabajo/: desmontada y sin enlace", c == 0 and not os.path.lexists(en_trabajo), out)
    if os.path.isdir(mnt) and not os.path.ismount(mnt):
        os.rmdir(mnt)
    shutil.rmtree(base)


# ---------------------------------------------------------------- arreglos de la revision 1

def importar_imgkit():
    """Importa imgkit.py sin escribir __pycache__ (para probar funciones sueltas)."""
    import importlib.util
    sys.dont_write_bytecode = True
    spec = importlib.util.spec_from_file_location("imgkit_mod", os.path.join(HERR, "imgkit.py"))
    m = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(m)
    return m


def listado(carpeta):
    """{nombre: (inodo, tamano, mtime, ctime, modo)} para comprobar que nada cambio."""
    res = {}
    for n in os.listdir(carpeta):
        st = os.lstat(os.path.join(carpeta, n))
        res[n] = (st.st_ino, st.st_size, st.st_mtime_ns, st.st_ctime_ns, st.st_mode)
    return res


def dar_permisos(base):
    """Devuelve permisos de escritura/lectura a todo 'base' (por si una prueba quedo a medias)."""
    if not os.path.isdir(base):
        return
    os.chmod(base, 0o755)
    for raiz, dirs, archivos in os.walk(base):
        for n in dirs:
            p = os.path.join(raiz, n)
            if not os.path.islink(p) and not os.path.ismount(p):
                os.chmod(p, 0o755)
        for n in archivos:
            p = os.path.join(raiz, n)
            if not os.path.islink(p):
                os.chmod(p, 0o644)


def temporales_en(carpeta):
    return glob.glob(os.path.join(glob.escape(carpeta), ".imgkit_tmp_*"))


def hdiutil_lista(ruta):
    c, o, e = correr(["hdiutil", "info"])
    return ruta.encode() in o


def crear_fat(ruta, mb=40):
    with open(ruta, "wb") as fh:
        fh.truncate(mb * 1024 * 1024)
    c, o, e = correr(["mformat", "-i", ruta, "-F", "-v", "PRUEBA", "::"])
    hola = ruta + ".hola"
    with open(hola, "wb") as fh:
        fh.write(b"hola fat\n")
    c2, o2, e2 = correr(["mcopy", "-i", ruta, hola, "::/HOLA.TXT"])
    os.remove(hola)
    return c == 0 and c2 == 0


def interrumpir(args, condicion, senal, limite=120):
    """Lanza imgkit y le manda 'senal' en cuanto se cumple 'condicion()'.
    Devuelve (codigo, salida, se_envio)."""
    p = subprocess.Popen([IMGKIT] + [str(x) for x in args], stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    enviada = False
    t0 = time.time()
    while p.poll() is None and time.time() - t0 < limite:
        if condicion():
            p.send_signal(senal)
            enviada = True
            break
        time.sleep(0.002)
    out = p.communicate()[0].decode("utf-8", "replace")
    return p.returncode, out, enviada


def procesos_con(texto):
    c, o, e = correr(["pgrep", "-f", texto])
    return [x for x in o.decode().split() if x.strip()]


def prueba_arreglos():
    base = os.path.join(TRABAJO, "prueba_arreglos")
    if os.path.exists(base):
        dar_permisos(base)
        shutil.rmtree(base)
    os.makedirs(base)
    montados = []
    try:
        _prueba_arreglos(base, montados)
    finally:
        for m in montados:
            if os.path.islink(m) or os.path.ismount(m):
                ik("desmontar", "--forzar", m)
        dar_permisos(base)
        shutil.rmtree(base, ignore_errors=True)


def _prueba_arreglos(base, montados):
    img = os.path.join(base, "A.img")
    construir_sintetica(img, os.path.join(base, "fuentesA"), con_journal=False)
    d = os.path.join(base, "A")
    c, out = ik("extraer", img, d)
    chequear("extraer imagen sintetica", c == 0, out)
    arbol = os.path.join(d, "arbol")
    manifest = os.path.join(d, "manifest.json")
    md5_img = md5_archivo(img)
    fat = os.path.join(base, "fat.img")
    chequear("imagen FAT32 de prueba", crear_fat(fat))

    # ---------------------------------------------------------------- 4f-bis
    seccion("4f-bis: carpeta protegida escrita con otras mayusculas, normalizacion o caminos (senuelo)")
    nombre_prot = unicodedata.normalize("NFC", u"protegída")
    prot = os.path.join(base, nombre_prot)
    os.makedirs(prot)
    decoy = os.path.join(prot, "decoy.img")
    with open(decoy, "wb") as fh:
        fh.write(bytes(random.Random(7).getrandbits(8) for _ in range(8000)))
    os.chmod(decoy, 0o644)  # escribible: solo lo protege la carpeta
    fat_prot = os.path.join(prot, "fat.img")
    shutil.copyfile(fat, fat_prot)
    os.chmod(fat_prot, 0o644)
    md5_decoy = md5_archivo(decoy)
    env = {"IMGKIT_PROTEGIDOS": prot}
    antes = listado(prot)
    mayus = nombre_prot.upper()
    variantes = [
        ("protegída/decoy.img tal cual", decoy),
        ("%s/decoy.img (mayusculas)" % mayus, os.path.join(base, mayus, "decoy.img")),
        ("Protegída/nuevo.img", os.path.join(base, u"Protegída", "nuevo.img")),
        ("protegída en NFD/decoy.img", os.path.join(base, unicodedata.normalize("NFD", nombre_prot), "decoy.img")),
        ("%s/sub/nuevo.img (subcarpeta inexistente)" % mayus, os.path.join(base, mayus, "sub", "nuevo.img")),
        ("A/../%s/otro.img" % mayus, os.path.join(base, "A", "..", mayus, "otro.img")),
    ]
    if decoy.startswith("/Users/"):
        variantes.append(("/System/Volumes/Data/Users/... (firmlink)", "/System/Volumes/Data" + decoy))
        variantes.append(("/users/... (minusculas en /Users)", "/users/" + decoy[len("/Users/"):]))
    enlace_dir = os.path.join(base, "enlace_a_PROT")
    os.symlink(os.path.join(base, mayus), enlace_dir)
    variantes.append(("enlace_a_PROT/decoy.img (symlink a la carpeta escrita en mayusculas)",
                      os.path.join(enlace_dir, "decoy.img")))
    for nombre, ruta in variantes:
        c, out = ik("empacar", d, ruta, "--sobrescribir", env=env)
        chequear("empacar --sobrescribir a %s se niega" % nombre,
                 c == 1 and "me niego" in out and "protegida" in out, out)
    c, out = ik("extraer", img, os.path.join(base, mayus, "ext"), env=env)
    chequear("extraer en %s/ext se niega" % mayus, c == 1 and "protegida" in out, out)
    mnt_no = os.path.join(base, "mnt_no")
    c, out = ik("montar-fat", "--rw", os.path.join(base, mayus, "fat.img"), mnt_no, env=env)
    chequear("montar-fat --rw de %s/fat.img se niega" % mayus, c == 1 and "me niego" in out and
             not os.path.lexists(mnt_no), out)
    hl = os.path.join(base, "hl_fat.img")
    os.link(fat_prot, hl)
    c, out = ik("montar-fat", "--rw", hl, mnt_no, env=env)
    chequear("montar-fat --rw de un hardlink (fuera) a un archivo protegido 644 se niega",
             c == 1 and "es un enlace a" in out and not os.path.lexists(mnt_no), out)
    os.remove(hl)
    c, out = ik("montar-fat", fat, os.path.join(base, mayus, "punto"), env=env)
    chequear("montar-fat con el punto en %s/punto se niega" % mayus, c == 1 and "protegida" in out, out)
    sin_ctime = lambda l: dict((k, v[:3] + v[4:]) for k, v in l.items())  # el hardlink de la prueba cambia ctime
    chequear("el senuelo no cambio y no aparecio nada en la carpeta protegida (inodo, tamano, mtime, modo, md5)",
             md5_archivo(decoy) == md5_decoy and sin_ctime(listado(prot)) == sin_ctime(antes), (listado(prot), antes))
    c, out = ik("empacar", d, os.path.join(base, "a.IMG"), "--sobrescribir")
    chequear("empacar --sobrescribir al origen del manifest escrito como a.IMG se niega",
             c == 1 and "original del manifest" in out and md5_archivo(img) == md5_img, out)

    seccion("4f-bis con las carpetas reales (funciones del kit; nada se escribe)")
    kit = importar_imgkit()
    si = [os.path.join(RAIZ, "RESPALDO_EMMC", "mmcblk0_full.img"),
          os.path.join(RAIZ, "PARTICIONES", "nuevo.img"),
          os.path.join(RAIZ, "Particiones", "sub", "x.img"),
          os.path.join(RAIZ, "trabajo", "..", "PARTICIONES", "mmcblk0p5_system_ext3.img"),
          os.path.join(RAIZ, "Respaldo_Emmc")]
    if RAIZ.startswith("/Users/"):
        si.append("/System/Volumes/Data" + os.path.join(RAIZ, "particiones", "nuevo.img"))
        si.append("/users/" + RAIZ[len("/Users/"):] + "/RESPALDO_EMMC/mmcblk0_full.img")
    for r in si:
        chequear("protegida: %s" % r, kit.en_protegida(r) is not None and kit.motivo_original(r) is not None,
                 (kit.en_protegida(r), kit.motivo_original(r)))
    for r in (os.path.join(RAIZ, "trabajo", "x.img"), os.path.join(RAIZ, "particiones_no", "x.img"),
              os.path.join(RAIZ, "Respaldo_emmc2", "x.img")):
        chequear("no protegida: %s" % r, kit.en_protegida(r) is None and kit.motivo_original(r) is None,
                 (kit.en_protegida(r), kit.motivo_original(r)))

    seccion("4f-bis por la linea de comandos con las carpetas reales (sin --sobrescribir y con un plan invalido)")
    with open(os.path.join(d, "metadatos.json"), "w") as fh:
        json.dump({"/no/existe": {"uid": 1}}, fh)  # aunque fallara la proteccion, empacar pararia antes de escribir
    respaldo = os.path.join(RAIZ, "respaldo_emmc")
    antes_p, antes_r = listado(PARTICIONES), listado(respaldo)
    c, out = ik("empacar", d, os.path.join(RAIZ, "RESPALDO_EMMC", "mmcblk0_full.img"))
    chequear("empacar a RESPALDO_EMMC/mmcblk0_full.img responde 'me niego' (antes: 'ya existe')",
             c == 1 and "me niego" in out and "ya existe" not in out, out)
    c, out = ik("empacar", d, os.path.join(RAIZ, "PARTICIONES", "nuevo.img"))
    chequear("empacar a PARTICIONES/nuevo.img responde 'me niego'", c == 1 and "me niego" in out, out)
    chequear("particiones/ y respaldo_emmc/ sin ningun cambio (inodo, tamano, mtime, ctime, modo)",
             listado(PARTICIONES) == antes_p and listado(respaldo) == antes_r)
    os.remove(os.path.join(d, "metadatos.json"))

    # ---------------------------------------------------------------- 5
    seccion("5: montar-fat en un punto bajo trabajo/ (dentro de ~/Documents)")
    p1 = os.path.join(PARTICIONES, "mmcblk0p1_imdata_fat32.img")
    pk = os.path.join(base, "prueba_kit")
    os.makedirs(pk)
    punto = os.path.join(pk, "montaje_p1")
    montados.append(punto)
    c, out = ik("montar-fat", p1, punto)
    print("    " + "\n    ".join(out.splitlines()))
    ok = chequear("montar-fat p1 (solo lectura) en trabajo/.../prueba_kit/montaje_p1 sale con 0",
                  c == 0 and os.path.islink(punto) and os.path.ismount(os.path.realpath(punto)), out)
    if ok:
        real = os.path.realpath(punto)
        raiz = sorted(os.listdir(punto))
        print("    ls montaje_p1: %s" % raiz)
        chequear("se ven .call, DCIM, LOST.DIR, gallery, logcat, manuals, music y updates",
                 all(x in raiz for x in (".call", "DCIM", "LOST.DIR", "gallery", "logcat", "manuals", "music",
                                         "updates")), raiz)
        c2, o2, e2 = correr(["touch", os.path.join(punto, "x")])
        c3, o3, e3 = correr(["mkdir", os.path.join(punto, "y")])
        chequear("touch y mkdir fallan (solo lectura)", c2 != 0 and c3 != 0 and b"Read-only" in e2 + e3, (e2, e3))
        c, out = ik("montar-fat", p1, punto)
        chequear("montar otra vez en el mismo punto se niega", c == 1 and "ya es un enlace" in out, out)
        c, out = ik("montar-fat", p1, os.path.join(pk, "otro"))
        chequear("montar la misma imagen en otro punto se niega (ya adjunta)", c == 1 and "ya esta adjunta" in out
                 and not os.path.lexists(os.path.join(pk, "otro")), out)
        c, out = ik("desmontar", punto)
        chequear("desmontar sale con 0 y quita enlace y carpeta auxiliar",
                 c == 0 and not os.path.lexists(punto) and not os.path.exists(real) and
                 not os.path.exists(real + ".json"), out)
        c, out = ik("desmontar", punto)
        chequear("un segundo desmontar se niega", c == 1, out)
    chequear("hdiutil info ya no lista la p1", not hdiutil_lista(p1))
    punto2 = os.path.join(base, "no", "existe", "aun", "montaje")
    montados.append(punto2)
    c, out = ik("montar-fat", fat, punto2)
    chequear("montar-fat crea las carpetas padre del enlace", c == 0 and os.path.islink(punto2), out)
    c, out = ik("desmontar", punto2)
    chequear("y desmonta", c == 0 and not os.path.lexists(punto2), out)

    seccion("montajes con enlace: IMGKIT_MONTAJES, enlace roto y restos viejos")
    raiz_prueba = tempfile.mkdtemp(prefix="imgkit_prueba_montajes_")  # fuera de ~/Documents
    os.rmdir(raiz_prueba)  # imgkit la crea (0700)
    envm = {"IMGKIT_MONTAJES": raiz_prueba}
    punto3 = os.path.join(base, "montaje_viejo")
    montados.append(punto3)
    try:
        c, out = ik("montar-fat", fat, punto3, env=envm)
        real3 = os.path.realpath(punto3)
        chequear("montar-fat usa IMGKIT_MONTAJES (carpeta 0700)",
                 c == 0 and real3.startswith(os.path.realpath(raiz_prueba) + "/") and
                 (os.stat(raiz_prueba).st_mode & 0o777) == 0o700, out)
        correr(["hdiutil", "detach", real3])
        os.rmdir(real3)
        os.remove(real3 + ".json")  # como si el sistema hubiera vaciado el temporal tras reiniciar
        chequear("queda un enlace roto", os.path.islink(punto3) and not os.path.exists(punto3))
        c, out = ik("desmontar", punto3, env=envm)
        chequear("desmontar quita el enlace roto de imgkit", c == 0 and "no estaba montado" in out and
                 not os.path.lexists(punto3), out)
        ajeno = os.path.join(base, "enlace_ajeno")
        os.symlink("/no/existe", ajeno)
        c, out = ik("desmontar", ajeno, env=envm)
        chequear("desmontar se niega con un enlace que no creo imgkit", c == 1 and os.path.islink(ajeno), out)
        os.remove(ajeno)
        viejo = os.path.join(raiz_prueba, "montaje_resto")
        os.mkdir(viejo)
        with open(viejo + ".json", "w") as fh:
            json.dump({"punto": "/no/existe", "montaje": viejo}, fh)
        os.utime(viejo, (time.time() - 3600, time.time() - 3600))
        reciente = os.path.join(raiz_prueba, "montaje_reciente")
        os.mkdir(reciente)
        c, out = ik("montar-fat", fat, punto3, env=envm)
        chequear("montar-fat limpia restos viejos (kill -9, reinicio) y respeta los recientes",
                 c == 0 and not os.path.exists(viejo) and not os.path.exists(viejo + ".json") and
                 os.path.isdir(reciente), out)
        c, out = ik("desmontar", punto3, env=envm)
        chequear("desmontar", c == 0 and not os.path.lexists(punto3), out)
        os.rmdir(reciente)
        chequear("la carpeta auxiliar quedo vacia", os.listdir(raiz_prueba) == [], os.listdir(raiz_prueba))
    finally:
        if os.path.islink(punto3):
            ik("desmontar", "--forzar", punto3, env=envm)
        shutil.rmtree(raiz_prueba, ignore_errors=True)

    # ---------------------------------------------------------------- nombres > 255 bytes
    seccion("nombres nuevos de mas de 255 bytes")
    salida = os.path.join(base, "salida.img")
    largo = u"ñ" * 200  # 400 bytes en UTF-8; APFS lo acepta
    pl = os.path.join(arbol, "app", largo)
    with open(pl, "wb") as fh:
        fh.write(b"x\n")
    c, out = ik("diff", d)
    chequear("diff marca ERROR (255 bytes) y sale con 1", c == 1 and "ERROR" in out and "255" in out and
             "400 bytes" in out, out)
    c, out = ik("empacar", d, salida)
    chequear("empacar se niega antes de escribir y explica el motivo", c == 1 and "255" in out and
             "Could not" not in out and "ext2_lookup" not in out and not os.path.exists(salida) and
             not temporales_en(base), out)
    os.remove(pl)
    pd = os.path.join(arbol, u"é" * 130)  # 260 bytes (APFS limita a 255 caracteres, no bytes)
    os.makedirs(pd)
    open(os.path.join(pd, "f"), "wb").close()
    c, out = ik("diff", d)
    chequear("directorio nuevo de 260 bytes: ERROR", c == 1 and "260 bytes" in out, out)
    shutil.rmtree(pd)
    justo = u"ñ" * 127 + u"x"  # 255 bytes justos
    pj = os.path.join(arbol, "app", justo)
    with open(pj, "wb") as fh:
        fh.write(b"255 bytes justos\n")
    c, out = ik("diff", d)
    chequear("un nombre de 255 bytes justos se acepta", c == 0 and "ERROR" not in out, out)
    c, out = ik("empacar", d, salida)
    o = oraculo(salida) if c == 0 else {}
    e = o.get(b"/app/" + justo.encode("utf-8"), {})
    chequear("y se empaca con el nombre exacto", c == 0 and e.get("md5") == md5_bytes(b"255 bytes justos\n"), out)
    os.remove(pj)
    if os.path.exists(salida):
        os.remove(salida)

    # ---------------------------------------------------------------- robustez
    seccion("robustez ante errores del Mac")
    bp = os.path.join(arbol, "build.prop")
    os.chmod(bp, 0)
    c, out = ik("diff", d)
    chequear("archivo chmod 000: diff da ERROR limpio (sin traceback), rc 1",
             c == 1 and "ERROR" in out and "/build.prop" in out and "Traceback" not in out, out)
    c, out = ik("empacar", d, salida)
    chequear("archivo chmod 000: empacar da ERROR limpio y no escribe",
             c == 1 and "ERROR" in out and "Traceback" not in out and not os.path.exists(salida), out)
    os.chmod(bp, 0o644)
    app = os.path.join(arbol, "app")
    os.chmod(app, 0)
    c, out = ik("diff", d)
    chequear("carpeta chmod 000: diff da ERROR limpio y NO da por borrado su contenido",
             c == 1 and "ERROR" in out and "/app" in out and "D /app" not in out and "Traceback" not in out, out)
    c, out = ik("empacar", d, salida)
    chequear("carpeta chmod 000: empacar da ERROR limpio y no escribe",
             c == 1 and "Traceback" not in out and not os.path.exists(salida), out)
    os.chmod(app, 0o755)
    nuevo = os.path.join(arbol, "nuevo_000.txt")
    with open(nuevo, "wb") as fh:
        fh.write(b"nuevo ilegible\n")
    os.chmod(nuevo, 0)
    c, out = ik("empacar", d, salida)
    chequear("archivo NUEVO chmod 000: empacar da ERROR limpio",
             c == 1 and "nuevo_000.txt" in out and "Traceback" not in out and not os.path.exists(salida), out)
    os.chmod(nuevo, 0o644)
    os.remove(nuevo)
    os.chmod(arbol, 0)
    c, out = ik("diff", d)
    chequear("arbol/ entero chmod 000: ERROR limpio", c == 1 and "ERROR" in out and "Traceback" not in out, out)
    os.chmod(arbol, 0o755)
    ro = os.path.join(base, "carpeta_ro")
    os.mkdir(ro)
    os.chmod(ro, 0o555)
    c, out = ik("empacar", d, os.path.join(ro, "x.img"))
    chequear("carpeta de salida sin permiso: ERROR limpio",
             c == 1 and "permiso" in out and "Traceback" not in out and not os.listdir(ro), out)
    c, out = ik("extraer", img, os.path.join(ro, "ext"))
    chequear("extraer en una carpeta sin permiso: ERROR limpio", c == 1 and "ERROR" in out and
             "Traceback" not in out and not os.listdir(ro), out)
    os.chmod(ro, 0o755)
    md5_man = md5_archivo(manifest)
    objetivos = [("manifest.json", manifest), ("MANIFEST.JSON", os.path.join(d, "MANIFEST.JSON")),
                 ("metadatos.json (no existe)", os.path.join(d, "metadatos.json")),
                 ("Metadatos.Json", os.path.join(d, "Metadatos.Json")),
                 ("ARBOL/x.img", os.path.join(d, "ARBOL", "x.img")),
                 ("la propia carpeta", d)]
    for nombre, obj in objetivos:
        c, out = ik("empacar", d, obj, "--sobrescribir")
        chequear("empacar --sobrescribir a <dir>/%s se niega" % nombre,
                 c == 1 and ("me niego" in out or "no puede" in out), out)
    md5_kit = md5_archivo(os.path.join(HERR, "imgkit.py"))
    c, out = ik("empacar", d, os.path.join(RAIZ, "HERRAMIENTAS", "imgkit.py"), "--sobrescribir")
    chequear("empacar --sobrescribir a HERRAMIENTAS/imgkit.py (el propio kit) se niega",
             c == 1 and "propio kit" in out and md5_archivo(os.path.join(HERR, "imgkit.py")) == md5_kit, out)
    c, out = ik("extraer", img, os.path.join(HERR, "ext"))
    chequear("extraer dentro de herramientas/ se niega", c == 1 and "propio kit" in out and
             not os.path.exists(os.path.join(HERR, "ext")), out)
    with open(os.path.join(d, "metadatos.json"), "w") as fh:
        fh.write("{}\n")
    c, out = ik("empacar", d, os.path.join(d, "metadatos.json"), "--sobrescribir")
    with open(os.path.join(d, "metadatos.json"), "rb") as fh:
        meta_bytes = fh.read()
    chequear("empacar --sobrescribir a un metadatos.json existente se niega y no lo toca",
             c == 1 and "me niego" in out and meta_bytes == b"{}\n", out)
    os.remove(os.path.join(d, "metadatos.json"))
    c, out = ik("diff", d)
    chequear("el manifest sigue intacto y diff funciona", md5_archivo(manifest) == md5_man and c == 0 and
             "Sin cambios pendientes." in out, out)
    shutil.copyfile(manifest, manifest + ".bak")
    with open(manifest, "wb") as fh:
        fh.write(b"\x89PNG\r\n\x1a\n\xff\xfe basura")
    c, out = ik("diff", d)
    chequear("manifest danado: ERROR limpio (sin UnicodeDecodeError)",
             c == 1 and "ERROR" in out and "Traceback" not in out, out)
    os.replace(manifest + ".bak", manifest)

    # ---------------------------------------------------------------- senales
    seccion("senales: SIGTERM/SIGHUP durante empacar y extraer no dejan temporales")
    with open(os.path.join(arbol, "build.prop"), "ab") as fh:
        fh.write(b"# para que empacar tenga trabajo\n")

    def tmp_existe():
        return bool(temporales_en(base))

    def guion_existe():
        return bool(glob.glob(os.path.join(glob.escape(base), ".imgkit_tmp_*", "stg", "guion.debugfs")))

    chequear("no hay temporales antes de las pruebas de senales", not temporales_en(base), temporales_en(base))
    for nombre, cond, sig in (("SIGTERM apenas se crea el temporal", tmp_existe, signal.SIGTERM),
                              ("SIGTERM con debugfs/verificacion en curso", guion_existe, signal.SIGTERM),
                              ("SIGHUP apenas se crea el temporal", tmp_existe, signal.SIGHUP)):
        c, out, enviada = interrumpir(["empacar", d, salida], cond, sig)
        chequear("empacar + %s: rc %d, sin .imgkit_tmp_*, sin salida y sin debugfs/e2fsck colgados" % (
            nombre, 128 + sig), enviada and c == 128 + sig and not temporales_en(base) and
            not os.path.exists(salida) and not procesos_con(".imgkit_tmp_"), (enviada, c, out))
    dest = os.path.join(base, "extraccion_cortada")

    def tmp_extraer():
        return bool(temporales_en(dest))

    def arbol_extraer():
        return os.path.isdir(os.path.join(dest, "arbol"))

    for nombre, cond in (("con la copia en curso", tmp_extraer), ("creando arbol/", arbol_extraer)):
        c, out, enviada = interrumpir(["extraer", img, dest], cond, signal.SIGTERM)
        if enviada and c == 0:
            print("    (extraer termino antes de la senal: %s no se pudo interrumpir a tiempo)" % nombre)
            shutil.rmtree(dest)
            continue
        chequear("extraer + SIGTERM %s: rc 143 y no queda la carpeta" % nombre,
                 enviada and c == 143 and not os.path.exists(dest), (enviada, c, out))

    # ---------------------------------------------------------------- detalles menores
    seccion("detalles menores")
    with open(os.path.join(d, "metadatos.json"), "w") as fh:
        json.dump({"/no/existe": {"uid": 1}}, fh)
    c, out = ik("diff", d)
    chequear("diff sale con 1 si lista errores semanticos", c == 1 and "ERROR" in out, out)
    c, out = ik("diff", "--json", d)
    chequear("diff --json tambien sale con 1", c == 1 and '"errores"' in out, out)
    os.remove(os.path.join(d, "metadatos.json"))
    c, out = ik("diff", d)
    chequear("diff sin errores sale con 0", c == 0, out)
    imgB = os.path.join(base, "B.img")
    construir_sintetica(imgB, os.path.join(base, "fuentesB"), con_choques=True, con_journal=False)
    dB = os.path.join(base, "B_nueva", "sub")
    c, out = ik("extraer", imgB, dB)
    chequear("extraer fallido (choques) no deja carpetas vacias", c == 1 and "mayusculas" in out and
             not os.path.exists(os.path.join(base, "B_nueva")), out)
    dis = os.path.join(arbol, "disperso_nuevo.bin")
    datos = b"inicio" + b"\0" * (64 * 1024) + b"fin"
    with open(dis, "wb") as fh:
        fh.write(datos)
    c, out = ik("empacar", d, salida)
    o = oraculo(salida) if c == 0 else {}
    chequear("empacar avisa de archivos dispersos y el contenido es identico",
             c == 0 and "dispersos" in out and "/disperso_nuevo.bin" in out and
             o.get(b"/disperso_nuevo.bin", {}).get("md5") == md5_bytes(datos), out)
    print("    " + "\n    ".join(l for l in out.splitlines() if "dispers" in l or "bloques sin asignar" in l))


# ---------------------------------------------------------------- prueba (b): p5 real

def prueba_p5():
    orig = os.path.join(PARTICIONES, "mmcblk0p5_system_ext3.img")
    dest = os.path.join(TRABAJO, "p5")
    sc = os.path.join(TRABAJO, "p5_sin_cambios.img")
    pr = os.path.join(TRABAJO, "p5_prueba.img")
    for x in (sc, pr):
        if os.path.exists(x):
            os.remove(x)
    ref = os.path.join(TRABAJO, ".p5_ref.img")
    crudo = os.path.join(TRABAJO, ".p5_crudo.img")
    seccion("referencias de p5 (copias temporales)")
    copia_con_journal(orig, ref)
    shutil.copyfile(orig, crudo)
    os.chmod(crudo, 0o644)
    ora_ref = oraculo(ref)
    ora_crudo = oraculo(crudo)
    os.remove(crudo)
    print("    p5: %d entradas" % len(ora_ref))
    try:
        seccion("info / extraer p5")
        c, out = ik("info", orig)
        chequear("info p5", c == 0 and "needs_recovery: SI" in out, out)
        print("    " + "\n    ".join(out.splitlines()))
        if not os.path.exists(os.path.join(dest, "manifest.json")):
            c, out = ik("extraer", orig, dest)
            chequear("extraer p5 a trabajo/p5", c == 0, out)
            print("    " + "\n    ".join(out.splitlines()))
        with open(os.path.join(dest, "manifest.json"), "rb") as fh:
            man = json.loads(fh.read().decode("utf-8"))
        dif = manifest_vs_oraculo(man, ora_ref)
        chequear("manifest p5 == oraculo debugfs (%d entradas)" % len(ora_ref), not dif, dif[:10])
        c, out = ik("diff", dest)
        chequear("diff p5 vacio", "Sin cambios pendientes." in out, out)

        seccion("empacar p5 sin cambios")
        c, out = ik("empacar", dest, sc)
        chequear("empacar p5 sin cambios", c == 0, out)
        print("    " + "\n    ".join(out.splitlines()))
        osc = oraculo(sc)
        dif = diferencias(ora_ref, osc)
        chequear("p5_sin_cambios: todo identico al original con journal (md5, modo, uid, gid, symlinks, mtime, inodos)",
                 not dif, dif[:10])
        dif = diferencias(ora_crudo, osc)
        chequear("p5_sin_cambios: identico tambien al original crudo (sin reproducir journal)", not dif, dif[:10])
        n_arch = sum(1 for e in osc.values() if e["tipo"] == "archivo")
        n_sym = sum(1 for e in osc.values() if e["tipo"] == "symlink")
        print("    comparados: %d archivos (md5), %d symlinks, %d entradas en total" % (n_arch, n_sym, len(osc)))
        chequear("p5_sin_cambios: e2fsck -fn limpio", e2fsck_n(sc) == 0)
        chequear("p5_sin_cambios: features = original sin needs_recovery",
                 features(sc) == features(orig) - {"needs_recovery"}, (features(sc), features(orig)))

        seccion("editar /build.prop y empacar")
        bp = os.path.join(dest, "arbol", "build.prop")
        st = os.stat(bp)
        with open(bp, "rb") as fh:
            original_bp = fh.read()
        nuevo = original_bp + (b"" if original_bp.endswith(b"\n") else b"\n") + b"# prueba imgkit\n"
        try:
            with open(bp, "wb") as fh:
                fh.write(nuevo)
            c, out = ik("diff", dest)
            chequear("diff muestra solo M /build.prop", c == 0 and "  M /build.prop" in out and "Nuevos" not in out
                     and "Borrados" not in out, out)
            print("    " + "\n    ".join(out.splitlines()))
            c, out = ik("empacar", dest, pr)
            chequear("empacar p5 con build.prop editado", c == 0, out)
            print("    " + "\n    ".join(out.splitlines()))
            opr = oraculo(pr)
            dif = diferencias(ora_ref, opr, ignorar_rutas={b"/build.prop"})
            chequear("p5_prueba: todo lo demas identico", not dif, dif[:10])
            e0, e1 = ora_ref[b"/build.prop"], opr[b"/build.prop"]
            chequear("p5_prueba: /build.prop nuevo contenido, mismo modo/uid/gid",
                     e1["md5"] == md5_bytes(nuevo) and (e1["modo"], e1["uid"], e1["gid"]) == (e0["modo"], e0["uid"], e0["gid"]),
                     (e0, e1))
            c, o, e = ik_bytes("cat", pr, "/build.prop")
            chequear("imgkit cat p5_prueba.img /build.prop termina en '# prueba imgkit'",
                     c == 0 and o.endswith(b"# prueba imgkit\n"), o[-80:])
            chequear("p5_prueba: e2fsck -fn limpio", e2fsck_n(pr) == 0)
            chequear("p5_prueba: features = original sin needs_recovery",
                     features(pr) == features(orig) - {"needs_recovery"})
        finally:
            with open(bp, "wb") as fh:
                fh.write(original_bp)
            os.utime(bp, (st.st_atime, st.st_mtime))
        c, out = ik("diff", dest)
        chequear("build.prop restaurado: diff vacio", c == 0 and "Sin cambios pendientes." in out, out)
    finally:
        for x in (sc, pr, ref, crudo):
            if os.path.exists(x):
                os.remove(x)


def prueba_originales():
    seccion("md5 de los originales")
    for rel, esperado in sorted(ORIGINALES.items()):
        ruta = os.path.join(RAIZ, rel)
        st = os.stat(ruta)
        chequear("%s md5 %s" % (rel, esperado), md5_archivo(ruta) == esperado)
        if rel.startswith("particiones/"):
            chequear("%s sigue en 444" % rel, (st.st_mode & 0o777) == 0o444, oct(st.st_mode))


def main():
    if len(sys.argv) < 2 or sys.argv[1] not in ("sintetica", "arreglos", "fat", "p5", "originales"):
        print(__doc__)
        return 2
    os.makedirs(TRABAJO, exist_ok=True)
    modo = sys.argv[1]
    if modo == "sintetica":
        prueba_sintetica("--conservar" in sys.argv)
    elif modo == "arreglos":
        prueba_arreglos()
    elif modo == "fat":
        prueba_fat()
    elif modo == "p5":
        prueba_p5()
    else:
        prueba_originales()
    fallas = [n for n, ok in RESULTADOS if not ok]
    print("\n%d chequeos, %d fallas" % (len(RESULTADOS), len(fallas)))
    for n in fallas:
        print("  FALLA: " + n)
    return 1 if fallas else 0


if __name__ == "__main__":
    sys.exit(main())
