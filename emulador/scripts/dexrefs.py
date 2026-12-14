import struct, zipfile, sys, re
from dexstr import dex_strings, uleb, load

SIZES = {}
def sz(op):
    if op in (0x02,0x05,0x08,0x13,0x15,0x16,0x19,0x1a,0x1c,0x1f,0x20,0x22,0x23,0x29): return 2
    if op in (0x03,0x06,0x09,0x14,0x17,0x1b,0x24,0x25,0x26,0x2a,0x2b,0x2c): return 3
    if op == 0x18: return 5
    if 0x2d <= op <= 0x3d: return 2
    if 0x44 <= op <= 0x6d: return 2
    if 0x6e <= op <= 0x72 or 0x74 <= op <= 0x78: return 3
    if 0x90 <= op <= 0xaf: return 2
    if 0xd0 <= op <= 0xe2: return 2
    return 1

def parse(d):
    strings = dex_strings(d)
    tn, toff = struct.unpack('<II', d[64:72])
    types = [strings[struct.unpack('<I', d[toff+4*i:toff+4*i+4])[0]] for i in range(tn)]
    pn, poff = struct.unpack('<II', d[72:80])
    protos = []
    for i in range(pn):
        shorty, ret, params = struct.unpack('<III', d[poff+12*i:poff+12*i+12])
        plist = []
        if params:
            n = struct.unpack('<I', d[params:params+4])[0]
            plist = [types[struct.unpack('<H', d[params+4+2*j:params+6+2*j])[0]] for j in range(n)]
        protos.append('(' + ''.join(plist) + ')' + types[ret])
    mn, moff = struct.unpack('<II', d[88:96])
    methods = []
    for i in range(mn):
        cls, proto, name = struct.unpack('<HHI', d[moff+8*i:moff+8*i+8])
        methods.append((types[cls], strings[name], protos[proto]))
    fn, foff = struct.unpack('<II', d[80:88])
    fields = []
    for i in range(fn):
        cls, typ, name = struct.unpack('<HHI', d[foff+8*i:foff+8*i+8])
        fields.append((types[cls], strings[name], types[typ]))
    cn, coff = struct.unpack('<II', d[96:104])
    result = []  # (class, method, kind, value)
    natives = []
    for i in range(cn):
        cidx, flags, sup, ifs, src, ann, cdata, sval = struct.unpack('<8I', d[coff+32*i:coff+32*i+32])
        cname = types[cidx]
        if not cdata: continue
        p = cdata
        sf, p = uleb(d, p); inf, p = uleb(d, p); dm, p = uleb(d, p); vm, p = uleb(d, p)
        for _ in range(sf + inf):
            _, p = uleb(d, p); _, p = uleb(d, p)
        for cnt in (dm, vm):
            midx = 0
            for _ in range(cnt):
                diff, p = uleb(d, p); acc, p = uleb(d, p); code, p = uleb(d, p)
                midx += diff
                m = methods[midx]
                if acc & 0x100:
                    natives.append((cname, m[1], m[2]))
                if not code: continue
                insns = struct.unpack('<I', d[code+12:code+16])[0]
                ip = code + 16
                end = ip + insns*2
                while ip < end:
                    u = struct.unpack('<H', d[ip:ip+2])[0]
                    op = u & 0xff
                    if op == 0 and (u >> 8) in (1,2,3):
                        k = u >> 8
                        if k == 1:
                            n = struct.unpack('<H', d[ip+2:ip+4])[0]; ip += (n*2+4)*2
                        elif k == 2:
                            n = struct.unpack('<H', d[ip+2:ip+4])[0]; ip += (n*4+2)*2
                        else:
                            w = struct.unpack('<H', d[ip+2:ip+4])[0]; n = struct.unpack('<I', d[ip+4:ip+8])[0]
                            ip += ((n*w+1)//2 + 4)*2
                        continue
                    if op == 0x1a:
                        si = struct.unpack('<H', d[ip+2:ip+4])[0]
                        result.append((cname, m[1], 'str', strings[si]))
                    elif op == 0x1b:
                        si = struct.unpack('<I', d[ip+2:ip+6])[0]
                        result.append((cname, m[1], 'str', strings[si]))
                    elif 0x6e <= op <= 0x72 or 0x74 <= op <= 0x78:
                        mi = struct.unpack('<H', d[ip+2:ip+4])[0]
                        t = methods[mi]
                        result.append((cname, m[1], 'call', t[0] + '->' + t[1] + t[2]))
                    elif 0x52 <= op <= 0x6d:
                        fi = struct.unpack('<H', d[ip+2:ip+4])[0]
                        t = fields[fi]
                        result.append((cname, m[1], 'field', t[0] + '->' + t[1]))
                    elif op in (0x1c, 0x1f, 0x20, 0x22, 0x23):
                        ti = struct.unpack('<H', d[ip+2:ip+4])[0]
                        result.append((cname, m[1], 'type', types[ti]))
                    ip += sz(op)*2
    return result, natives, methods

if __name__ == '__main__':
    mode = sys.argv[1]
    if mode == 'natives':
        for p in sys.argv[2:]:
            r, nat, _ = parse(load(p))
            for c, n, s in nat:
                print(p.split('/')[-1], c, n, s)
    elif mode == 'grep':
        pat = re.compile(sys.argv[2])
        kinds = sys.argv[3].split(',')
        for p in sys.argv[4:]:
            r, nat, _ = parse(load(p))
            seen = set()
            for c, m, k, v in r:
                if k in kinds and pat.search(v):
                    key = (c, m, k, v)
                    if key in seen: continue
                    seen.add(key)
                    print(p.split('/')[-1], '|', c, m, '|', k, v)
