import struct, zipfile, sys

def parse_axml(data):
    # returns list of (event, depth, tag, attrs)
    pos = 0
    typ, hsz, size = struct.unpack('<HHI', data[0:8])
    pos = 8
    strings = []
    resids = []
    out = []
    ns = {}
    depth = 0
    while pos < len(data):
        ctype, chsz, csize = struct.unpack('<HHI', data[pos:pos+8])
        if ctype == 0x0001:  # string pool
            scount, stcount, flags, sstart, ststart = struct.unpack('<IIIII', data[pos+8:pos+28])
            utf8 = flags & (1<<8)
            offs = struct.unpack('<%dI' % scount, data[pos+28:pos+28+4*scount])
            base = pos + sstart
            for o in offs:
                p = base + o
                if utf8:
                    l = data[p]; p += 1
                    if l & 0x80: p += 1
                    l2 = data[p]; p += 1
                    if l2 & 0x80:
                        l2 = ((l2 & 0x7f) << 8) | data[p]; p += 1
                    strings.append(data[p:p+l2].decode('utf8', 'replace'))
                else:
                    l = struct.unpack('<H', data[p:p+2])[0]; p += 2
                    if l & 0x8000:
                        l = ((l & 0x7fff) << 16) | struct.unpack('<H', data[p:p+2])[0]; p += 2
                    strings.append(data[p:p+2*l].decode('utf-16le', 'replace'))
        elif ctype == 0x0180:
            n = (csize - 8)//4
            resids = list(struct.unpack('<%dI' % n, data[pos+8:pos+8+4*n]))
        elif ctype == 0x0100:
            pre, uri = struct.unpack('<II', data[pos+16:pos+24])
            ns[uri] = pre
        elif ctype == 0x0102:
            nsi, namei, attstart, attsize, attcount = struct.unpack('<IIHHH', data[pos+16:pos+30])
            tag = strings[namei]
            attrs = []
            ap = pos + 16 + attstart
            for i in range(attcount):
                ans, aname, araw, vsize, vres0, vtype, vdata = struct.unpack('<IIIHBBI', data[ap:ap+20])
                name = strings[aname] if aname < len(strings) else '?'
                if (not name) and aname < len(resids):
                    name = 'res0x%08x' % resids[aname]
                if araw != 0xffffffff:
                    val = strings[araw]
                elif vtype == 0x03:
                    val = strings[vdata]
                elif vtype == 0x12:
                    val = 'true' if vdata else 'false'
                elif vtype == 0x10:
                    val = str(struct.unpack('<i', struct.pack('<I', vdata))[0])
                elif vtype == 0x11:
                    val = '0x%x' % vdata
                elif vtype == 0x01:
                    val = '@0x%08x' % vdata
                elif vtype == 0x02:
                    val = '?0x%08x' % vdata
                else:
                    val = 'type%d:0x%x' % (vtype, vdata)
                attrs.append((name, val))
                ap += 20
            out.append(('start', depth, tag, attrs))
            depth += 1
        elif ctype == 0x0103:
            depth -= 1
        pos += csize
        if csize == 0: break
    return out

def manifest(apk):
    z = zipfile.ZipFile(apk)
    data = z.read('AndroidManifest.xml')
    return parse_axml(data), z.namelist()

if __name__ == '__main__':
    mode = sys.argv[1]
    for apk in sys.argv[2:]:
        ev, names = manifest(apk)
        print('=====', apk.split('/')[-1], '| dex:', 'classes.dex' in names, '| libs:', [n for n in names if n.startswith('lib/')], '| size', sum(1 for _ in names))
        for e, d, tag, attrs in ev:
            if mode == 'brief' and tag not in ('manifest','uses-permission','permission','application','uses-library','uses-sdk','instrumentation','original-package','uses-feature','protected-broadcast'):
                if tag in ('activity','service','receiver','provider'):
                    a = dict(attrs)
                    print('  '*d + tag, a.get('name'), {k:v for k,v in a.items() if k in ('process','exported','permission','authorities','sharedUserId','enabled','screenOrientation','launchMode','theme','label')})
                elif tag in ('action','category') and mode=='brief':
                    print('  '*d + tag, dict(attrs).get('name'))
                continue
            print('  '*d + tag, ' '.join('%s=%s' % (k, v) for k, v in attrs))
