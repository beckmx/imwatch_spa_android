# Reporta codificacion (UTF-8 vs UTF-16) de los string pools y tamanos de ResTable_config en un APK
import sys, zipfile, struct
def pools(buf, base, end, out, depth=0):
    off = base
    while off + 8 <= end:
        typ, hsz, size = struct.unpack_from('<HHI', buf, off)
        if size < 8: break
        if typ == 0x0001:
            cnt, scnt, flags = struct.unpack_from('<III', buf, off + 8)
            out.append(('pool', 'UTF-8' if flags & 0x100 else 'UTF-16', cnt))
        elif typ == 0x0200:   # RES_TABLE_PACKAGE_TYPE -> recorrer hijos
            pools(buf, off + hsz, off + size, out, depth + 1)
        elif typ == 0x0201:   # RES_TABLE_TYPE_TYPE -> config.size en offset 20
            cfgsz, = struct.unpack_from('<I', buf, off + 20)
            flags = buf[off + 9]
            out.append(('type', 'config.size=%d' % cfgsz, 'flags=0x%02x' % flags))
        off += size
for apk in sys.argv[1:]:
    z = zipfile.ZipFile(apk)
    print('==', apk)
    for name in ['resources.arsc', 'AndroidManifest.xml', 'res/layout/main.xml']:
        try: b = z.read(name)
        except KeyError: continue
        typ, hsz, size = struct.unpack_from('<HHI', b, 0)
        out = []
        pools(b, hsz, size, out)
        kinds = {}
        for o in out: kinds[o[:2]] = kinds.get(o[:2], 0) + 1
        print('  %-22s' % name, '; '.join('%s %s x%d' % (k[0], k[1], v) for k, v in kinds.items()))
    print('  compresion:', {i.filename: ('stored' if i.compress_type == 0 else 'deflate') for i in z.infolist() if i.filename in ('resources.arsc','classes.dex')})
