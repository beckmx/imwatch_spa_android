#!/usr/bin/env python3
"""Lee del kernel del reloj el CRC (MODVERSIONS) de cada símbolo que importa el módulo y escribe versiones.h.

Los CRC están en __kcrctab_<símbolo> (/proc/kallsyms). Se leen por /dev/mem con la sonda
(dirección física = virtual - 0xC0000000 + 0x40000000). Uso:
  crc.py kallsyms.txt modulo.o versiones.h   (con la sonda ya en /data/local/tmp/sonda)
"""
import subprocess
import sys

RELOJ = "10.0.0.168:5555"


def sh(cmd):
    return subprocess.run(["perl", "-e", "alarm 15; exec @ARGV", "adb", "-s", RELOJ, "shell", cmd],
                          capture_output=True, text=True).stdout.strip()


def main():
    kall, obj, sal = sys.argv[1:4]
    dirs = {}
    for l in open(kall):
        p = l.split()
        if len(p) >= 3 and p[2].startswith("__kcrctab_"):
            dirs[p[2][len("__kcrctab_"):]] = int(p[0], 16)
    und = subprocess.run(["/usr/bin/objdump", "-t", obj], capture_output=True, text=True).stdout
    nombres = ["module_layout"] + sorted(l.split()[-1] for l in und.splitlines() if "*UND*" in l)
    filas = []
    for n in nombres:
        if n not in dirs:
            raise SystemExit("el kernel no exporta con CRC: " + n)
        fis = dirs[n] - 0xC0000000 + 0x40000000
        v = sh("/data/local/tmp/sonda m %x 1" % fis)
        crc = int(v, 16)
        filas.append((n, crc))
        print("%-24s 0x%08x" % (n, crc))
    with open(sal, "w") as f:
        f.write("/* generado por crc.py: CRC leídos del kernel del reloj (__kcrctab_*) */\n")
        f.write("static const struct modversion_info ____versions[]\n")
        f.write("__used __attribute__((section(\"__versions\"))) = {\n")
        for n, c in filas:
            f.write("\t{ 0x%08x, \"%s\" },\n" % (c, n))
        f.write("};\n")


main()
