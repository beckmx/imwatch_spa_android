import struct, zipfile, sys, re

def uleb(d, p):
    r = 0; s = 0
    while True:
        b = d[p]; p += 1
        r |= (b & 0x7f) << s
        if not b & 0x80: break
        s += 7
    return r, p

def dex_strings(d):
    n, off = struct.unpack('<II', d[56:64])
    out = []
    for i in range(n):
        so = struct.unpack('<I', d[off+4*i:off+4*i+4])[0]
        l, p = uleb(d, so)
        e = d.index(b'\0', p)
        out.append(d[p:e].decode('utf8', 'replace'))
    return out

def dex_classes(d, strings):
    tn, toff = struct.unpack('<II', d[64:72])
    types = [strings[struct.unpack('<I', d[toff+4*i:toff+4*i+4])[0]] for i in range(tn)]
    cn, coff = struct.unpack('<II', d[96:104])
    classes = []
    for i in range(cn):
        cidx, flags, sup = struct.unpack('<III', d[coff+32*i:coff+32*i+12])
        classes.append((types[cidx], types[sup] if sup != 0xffffffff else None))
    return classes

def load(path):
    if path.endswith('.dex'):
        return open(path,'rb').read()
    z = zipfile.ZipFile(path)
    return z.read('classes.dex')

if __name__ == '__main__':
    mode = sys.argv[1]
    pat = re.compile(sys.argv[2]) if mode in ('grep',) else None
    for p in sys.argv[3 if pat else 2:]:
        d = load(p)
        s = dex_strings(d)
        if mode == 'grep':
            for x in s:
                if pat.search(x): print(p.split('/')[-1], '|', x)
        elif mode == 'classes':
            for c, sup in dex_classes(d, s):
                print(p.split('/')[-1], '|', c, '<', sup)
        elif mode == 'all':
            for x in s: print(x)
