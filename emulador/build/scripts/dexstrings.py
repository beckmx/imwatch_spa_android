import sys, zipfile, struct, re
def uleb(b, i):
    r = 0; s = 0
    while True:
        x = b[i]; i += 1
        r |= (x & 0x7f) << s
        if x < 0x80: return r, i
        s += 7
def strings(dex):
    n, off = struct.unpack_from('<II', dex, 0x38)
    out = []
    for k in range(n):
        so, = struct.unpack_from('<I', dex, off + 4*k)
        ln, p = uleb(dex, so)
        e = dex.index(b'\0', p)
        out.append(dex[p:e].decode('utf-8', 'replace'))
    return out
apk = sys.argv[1]; pat = re.compile(sys.argv[2]) if len(sys.argv) > 2 else None
with zipfile.ZipFile(apk) as z:
    dex = z.read('classes.dex')
print('# dex magic', dex[:8])
for s in strings(dex):
    if pat is None or pat.search(s):
        print(s)
