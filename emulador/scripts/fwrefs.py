import zipfile, struct, sys, re
# Collect references to framework resource IDs (0x01xxxxxx) in binary XML and resources.arsc of an APK
def scan_blob(b, out):
    # Res_value: size(u16)=8, res0(u8)=0, dataType(u8), data(u32)
    for m in re.finditer(rb'\x08\x00\x00[\x01\x02]', b):
        p = m.start()
        if p + 8 <= len(b):
            v = struct.unpack('<I', b[p+4:p+8])[0]
            if (v >> 24) == 0x01:
                out.add(v)
    # attribute name resource map chunk (0x0180) in XML
    pos = 0
    if b[:2] == b'\x03\x00':
        pos = 8
        while pos + 8 <= len(b):
            t, hs, sz = struct.unpack('<HHI', b[pos:pos+8])
            if sz == 0: break
            if t == 0x0180:
                n = (sz - 8)//4
                for v in struct.unpack('<%dI' % n, b[pos+8:pos+8+4*n]):
                    if (v >> 24) == 0x01: out.add(v)
            pos += sz
for apk in sys.argv[1:]:
    z = zipfile.ZipFile(apk)
    out = set()
    for n in z.namelist():
        if n.endswith('.xml') or n == 'resources.arsc':
            scan_blob(z.read(n), out)
    print(apk.split('/')[-1], len(out), 'max_by_type:', {hex(t): hex(max(v for v in out if (v>>16)&0xff==t)) for t in sorted(set((v>>16)&0xff for v in out))})
    print(' '.join(hex(v) for v in sorted(out)))
