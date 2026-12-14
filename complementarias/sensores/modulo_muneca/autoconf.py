#!/usr/bin/env python3
"""Genera include/generated/autoconf.h a partir de un .config (como 'make silentoldconfig')."""
import sys
out = ["/* generado por autoconf.py desde /proc/config.gz del reloj */", "#define AUTOCONF_INCLUDED"]
for l in open(sys.argv[1]):
    l = l.strip()
    if not l.startswith("CONFIG_") or "=" not in l:
        continue
    k, v = l.split("=", 1)
    if v == "y":
        out.append("#define %s 1" % k)
    elif v == "m":
        out.append("#define %s_MODULE 1" % k)
    elif v != "n":
        out.append("#define %s %s" % (k, v))
open(sys.argv[2], "w").write("\n".join(out) + "\n")
