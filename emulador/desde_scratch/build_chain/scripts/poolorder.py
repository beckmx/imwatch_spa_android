import sys, zipfile, struct
def walk(b, base, end, path):
    off = base
    while off + 8 <= end:
        typ, hsz, size = struct.unpack_from('<HHI', b, off)
        if size < 8: break
        if typ == 0x0001:
            cnt, scnt, flags = struct.unpack_from('<III', b, off + 8)
            print('   %s pool @%d: %s, %d strings' % (path, off, 'UTF-8' if flags & 0x100 else 'UTF-16', cnt))
        elif typ == 0x0200:
            print('   package header size=%d' % hsz)
            walk(b, off + hsz, off + size, path + '/package')
        off += size
for apk in sys.argv[1:]:
    z = zipfile.ZipFile(apk); b = z.read('resources.arsc')
    print('==', apk); typ, hsz, size = struct.unpack_from('<HHI', b, 0); walk(b, hsz, size, 'table')
