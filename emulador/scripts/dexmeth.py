import struct, sys
from dexstr import dex_strings, uleb, load
from dexrefs import sz
NAMES = {0x0e:'return-void',0x0f:'return',0x11:'return-object',0x12:'const/4',0x1a:'const-string',0x22:'new-instance',0x27:'throw',0x28:'goto',0x29:'goto/16',0x38:'if-eqz',0x39:'if-nez',0x0d:'move-exception',0x0c:'move-result-object',0x0a:'move-result'}
def run(path, cls, meth):
    d = load(path)
    strings = dex_strings(d)
    tn, toff = struct.unpack('<II', d[64:72])
    types = [strings[struct.unpack('<I', d[toff+4*i:toff+4*i+4])[0]] for i in range(tn)]
    mn, moff = struct.unpack('<II', d[88:96])
    methods = []
    for i in range(mn):
        c, proto, name = struct.unpack('<HHI', d[moff+8*i:moff+8*i+8])
        methods.append((types[c], strings[name]))
    fn, foff = struct.unpack('<II', d[80:88])
    fields = []
    for i in range(fn):
        c, typ, name = struct.unpack('<HHI', d[foff+8*i:foff+8*i+8])
        fields.append((types[c], strings[name]))
    cn, coff = struct.unpack('<II', d[96:104])
    for i in range(cn):
        cidx, flags, sup, ifs, src, ann, cdata, sval = struct.unpack('<8I', d[coff+32*i:coff+32*i+32])
        if types[cidx] != cls or not cdata: continue
        p = cdata
        sf, p = uleb(d, p); inf, p = uleb(d, p); dm, p = uleb(d, p); vm, p = uleb(d, p)
        for _ in range(sf + inf):
            _, p = uleb(d, p); _, p = uleb(d, p)
        for cnt in (dm, vm):
            midx = 0
            for _ in range(cnt):
                diff, p = uleb(d, p); acc, p = uleb(d, p); code, p = uleb(d, p)
                midx += diff
                if methods[midx][1] != meth or not code: continue
                regs, ins, outs, tries, dbg, insns = struct.unpack('<HHHHII', d[code:code+16])
                print('method', cls, meth, 'regs', regs, 'tries', tries, 'insns', insns)
                ip = code + 16; end = ip + insns*2; base = ip
                while ip < end:
                    u = struct.unpack('<H', d[ip:ip+2])[0]; op = u & 0xff
                    if op == 0 and (u>>8) in (1,2,3): break
                    extra = ''
                    if op == 0x1a: extra = repr(strings[struct.unpack('<H', d[ip+2:ip+4])[0]])
                    elif 0x6e <= op <= 0x72 or 0x74 <= op <= 0x78:
                        t = methods[struct.unpack('<H', d[ip+2:ip+4])[0]]; extra = t[0]+'->'+t[1]
                    elif op in (0x1c,0x1f,0x20,0x22,0x23): extra = types[struct.unpack('<H', d[ip+2:ip+4])[0]]
                    elif 0x52 <= op <= 0x6d: t = fields[struct.unpack('<H', d[ip+2:ip+4])[0]]; extra = t[0]+'->'+t[1]
                    elif op in (0x28,): extra = 'off %d' % struct.unpack('<b', bytes([u>>8]))[0]
                    elif 0x32 <= op <= 0x3d: extra = 'off %d' % struct.unpack('<h', d[ip+2:ip+4])[0]
                    print('  %04x op %02x %s %s' % ((ip-base)//2, op, NAMES.get(op,''), extra))
                    ip += sz(op)*2
                if tries:
                    tp = code + 16 + insns*2 + (2 if insns % 2 else 0)
                    for t in range(tries):
                        st, cntc, h = struct.unpack('<IHH', d[tp+8*t:tp+8*t+8])
                        print('  try %04x..%04x handler_off %d' % (st, st+cntc, h))
                    hp = tp + 8*tries
                    hsize, hp2 = uleb(d, hp)
                    for _ in range(hsize):
                        n, hp2 = uleb(d, hp2)
                        n = struct.unpack('<i', struct.pack('<I', n & 0xffffffff))[0] if n & 0x40 and False else n
                        # sleb128 decode
                        hp3 = hp
                        break
if __name__ == '__main__':
    run(sys.argv[1], sys.argv[2], sys.argv[3])
