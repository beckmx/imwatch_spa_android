#!/usr/bin/env python3
"""Lector YAFFS2 minimo (pagina 2048 + spare 64, tags empaquetados yaffs2, little-endian).
Uso: python3 -I unyaffs2.py list IMAGEN
     python3 -I unyaffs2.py extract IMAGEN DIR_DESTINO   (no aplica uid/gid; guarda manifest.tsv)
"""
import struct, sys, os

CHUNK, SPARE = 2048, 64
EXTRA_HEADER_INFO_FLAG = 0x80000000
ALL_EXTRA = 0xF0000000
TYPES = {0: 'unknown', 1: 'file', 2: 'symlink', 3: 'dir', 4: 'hardlink', 5: 'special'}

def scan(path):
    size = os.path.getsize(path)
    hdrs = {}   # objId -> (seq, idx, header dict)
    data = {}   # (objId, chunkId) -> (seq, idx, byteCount)
    with open(path, 'rb') as f:
        idx = 0
        while True:
            buf = f.read(CHUNK + SPARE)
            if len(buf) < CHUNK + SPARE:
                break
            seq, oid, cid, nbytes = struct.unpack('<4I', buf[CHUNK:CHUNK+16])
            if seq in (0, 0xFFFFFFFF) or oid in (0, 0xFFFFFFFF):
                idx += 1; continue
            is_hdr = (cid == 0) or (cid & EXTRA_HEADER_INFO_FLAG)
            if cid & EXTRA_HEADER_INFO_FLAG:
                oid &= ~ALL_EXTRA & 0xFFFFFFFF
            if is_hdr:
                h = buf[:512]
                typ, parent = struct.unpack('<Ii', h[0:8])
                name = h[10:266].split(b'\0', 1)[0].decode('utf8', 'replace')
                mode, uid, gid, at, mt, ct, fsize, equiv = struct.unpack('<5IIii', h[268:300])
                alias = h[300:460].split(b'\0', 1)[0].decode('utf8', 'replace')
                rec = dict(type=TYPES.get(typ, str(typ)), parent=parent, name=name, mode=mode,
                           uid=uid, gid=gid, mtime=mt, size=fsize, equiv=equiv, alias=alias)
                old = hdrs.get(oid)
                if old is None or seq >= old[0]:
                    hdrs[oid] = (seq, idx, rec)
            else:
                k = (oid, cid)
                old = data.get(k)
                if old is None or seq >= old[0]:
                    data[k] = (seq, idx, nbytes)
            idx += 1
    return hdrs, data

def paths(hdrs):
    out = {}
    def p(oid, depth=0):
        if oid == 1: return ''
        if oid in out: return out[oid]
        if oid not in hdrs or depth > 64: return None
        rec = hdrs[oid][2]
        if rec['parent'] in (3, 4): return None
        pp = p(rec['parent'], depth + 1)
        if pp is None: return None
        out[oid] = pp + '/' + rec['name']
        return out[oid]
    for oid in hdrs: p(oid)
    return out

def main():
    mode, img = sys.argv[1], sys.argv[2]
    hdrs, data = scan(img)
    ps = paths(hdrs)
    if mode == 'list':
        for oid in sorted(ps, key=lambda o: ps[o]):
            r = hdrs[oid][2]
            extra = (' -> ' + r['alias']) if r['type'] == 'symlink' else ''
            print('%-8s %06o %5d %5d %9d %s%s' % (r['type'], r['mode'] & 0o7777, r['uid'], r['gid'],
                  r['size'] if r['type'] == 'file' else 0, ps[oid], extra))
        return
    dest = sys.argv[3]
    os.makedirs(dest, exist_ok=True)
    man = open(os.path.join(dest, '..', os.path.basename(dest.rstrip('/')) + '.manifest.tsv'), 'w')
    with open(img, 'rb') as f:
        for oid in sorted(ps, key=lambda o: ps[o]):
            r = hdrs[oid][2]
            rel = ps[oid].lstrip('/')
            target = os.path.join(dest, rel)
            man.write('%s\t%s\t%o\t%d\t%d\t%d\t%s\n' % (rel, r['type'], r['mode'] & 0o7777, r['uid'], r['gid'], r['size'], r['alias']))
            if r['type'] == 'dir':
                os.makedirs(target, exist_ok=True)
            elif r['type'] == 'symlink':
                os.makedirs(os.path.dirname(target), exist_ok=True)
                if os.path.lexists(target): os.remove(target)
                os.symlink(r['alias'], target)
            elif r['type'] == 'file':
                os.makedirs(os.path.dirname(target), exist_ok=True)
                remaining = r['size']; cid = 1
                with open(target, 'wb') as o:
                    while remaining > 0:
                        ent = data.get((oid, cid))
                        if ent is None:
                            o.write(b'\0' * min(CHUNK, remaining)); remaining -= min(CHUNK, remaining)
                        else:
                            f.seek(ent[1] * (CHUNK + SPARE))
                            n = min(ent[2], remaining)
                            o.write(f.read(CHUNK)[:n]); remaining -= n
                        cid += 1
                os.chmod(target, (r['mode'] & 0o777) | 0o600)
    man.close()

if __name__ == '__main__':
    main()
