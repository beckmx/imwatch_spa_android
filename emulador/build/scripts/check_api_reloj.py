#!/usr/bin/env python3
"""Verifica que un APK/dex solo use clases, metodos y campos que EXISTEN en el framework real del reloj.
Uso: python3 -I check_api_reloj.py <app.apk|classes.dex> <dir_framework_del_reloj> [jar_extra ...]
Lee los classes.dex de core.jar, framework.jar, ext.jar (y extras, p.ej. com.stonestreetone.bluetopiapm.jar)."""
import sys, os, struct, zipfile

def uleb(b, i):
    r = s = 0
    while True:
        x = b[i]; i += 1; r |= (x & 0x7f) << s
        if x < 0x80: return r, i
        s += 7

class Dex:
    def __init__(self, b):
        self.b = b
        u = lambda o: struct.unpack_from('<I', b, o)[0]
        ns, so = u(0x38), u(0x3c); nt, to = u(0x40), u(0x44); np_, po = u(0x48), u(0x4c)
        nf, fo = u(0x50), u(0x54); nm, mo = u(0x58), u(0x5c); nc, co = u(0x60), u(0x64)
        self.strs = []
        for k in range(ns):
            off = u(so + 4 * k); _, p = uleb(b, off); e = b.index(b'\0', p)
            self.strs.append(b[p:e].decode('utf-8', 'replace'))
        self.types = [self.strs[u(to + 4 * k)] for k in range(nt)]
        self.protos = []
        for k in range(np_):
            _, ret, poff = struct.unpack_from('<III', b, po + 12 * k)
            params = []
            if poff:
                n = u(poff); params = [self.types[struct.unpack_from('<H', b, poff + 4 + 2 * j)[0]] for j in range(n)]
            self.protos.append('(' + ''.join(params) + ')' + self.types[ret])
        self.fields = [(self.types[c], self.strs[n], self.types[t]) for c, t, n in
                       (struct.unpack_from('<HHI', b, fo + 8 * k) for k in range(nf))]
        self.methods = [(self.types[c], self.strs[n], self.protos[p]) for c, p, n in
                        (struct.unpack_from('<HHI', b, mo + 8 * k) for k in range(nm))]
        self.classes = {}
        for k in range(nc):
            ci, fl, sup, ioff, _, _, cdo, _ = struct.unpack_from('<8I', b, co + 32 * k)
            name = self.types[ci]
            ifaces = []
            if ioff:
                n = u(ioff); ifaces = [self.types[struct.unpack_from('<H', b, ioff + 4 + 2 * j)[0]] for j in range(n)]
            meths, flds = set(), set()
            if cdo:
                i = cdo; sf, i = uleb(b, i); inf, i = uleb(b, i); dm, i = uleb(b, i); vm, i = uleb(b, i)
                idx = 0
                for j in range(sf + inf):
                    if j == sf: idx = 0
                    d, i = uleb(b, i); _, i = uleb(b, i); idx += d; f = self.fields[idx]; flds.add((f[1], f[2]))
                idx = 0
                for j in range(dm + vm):
                    if j == dm: idx = 0
                    d, i = uleb(b, i); _, i = uleb(b, i); _, i = uleb(b, i); idx += d; m = self.methods[idx]; meths.add((m[1], m[2]))
            self.classes[name] = {'super': None if sup == 0xffffffff else self.types[sup], 'ifaces': ifaces, 'm': meths, 'f': flds}

def dex_bytes(path):
    if path.endswith('.dex'):
        return [open(path, 'rb').read()]
    z = zipfile.ZipFile(path)
    return [z.read(n) for n in z.namelist() if n.startswith('classes') and n.endswith('.dex')]

def main():
    app_path, fw_dir = sys.argv[1], sys.argv[2]
    extras = sys.argv[3:]
    world = {}
    for j in ['core.jar', 'framework.jar', 'ext.jar'] + extras:
        p = j if os.path.isabs(j) else os.path.join(fw_dir, j)
        for b in dex_bytes(p):
            world.update(Dex(b).classes)
    apps = [Dex(b) for b in dex_bytes(app_path)]
    own = {}
    for d in apps: own.update(d.classes)
    allc = dict(world); allc.update(own)

    def resolve(cls, kind, key, seen=None):
        seen = seen or set()
        if cls in seen or cls not in allc: return cls in allc and False
        seen.add(cls); c = allc[cls]
        if key in c[kind]: return True
        for nxt in ([c['super']] if c['super'] else []) + c['ifaces']:
            if resolve(nxt, kind, key, seen): return True
        return False

    problems = []
    for d in apps:
        for t in d.types:
            base = t.lstrip('[')
            if base.startswith('L') and base not in allc:
                problems.append('CLASE inexistente en el reloj: ' + base)
        for (c, n, p) in d.methods:
            if c.startswith('['): continue
            if c not in allc: continue  # ya reportada como clase
            if not resolve(c, 'm', (n, p)) and not resolve('Ljava/lang/Object;', 'm', (n, p)):
                problems.append('METODO inexistente en el reloj: %s->%s%s' % (c, n, p))
        for (c, n, t) in d.fields:
            if c in allc and not resolve(c, 'f', (n, t)):
                problems.append('CAMPO inexistente en el reloj: %s->%s:%s' % (c, n, t))
    ext_m = sum(1 for d in apps for m in d.methods if m[0] not in own)
    print('clases del framework del reloj cargadas: %d; clases de la app: %d; refs a metodos externos: %d' % (len(world), len(own), ext_m))
    if problems:
        for p in sorted(set(problems)): print('  X', p)
        print('RESULTADO: %d referencias NO existen en el reloj (fallarian en tiempo de ejecucion o en dexopt)' % len(set(problems)))
        sys.exit(1)
    print('RESULTADO: OK, todas las referencias existen en el framework del reloj')

if __name__ == '__main__':
    main()
