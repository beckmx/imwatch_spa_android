import sys, struct, os

def parse(path):
    d = open(path,'rb').read()
    if d[:4] != b'\x7fELF':
        return None
    cls = d[4]; endian = d[5]
    if cls != 1: return {'err':'not32'}
    e = '<' if endian == 1 else '>'
    (e_type, e_machine, e_version, e_entry, e_phoff, e_shoff, e_flags, e_ehsize,
     e_phentsize, e_phnum, e_shentsize, e_shnum, e_shstrndx) = struct.unpack(e+'HHIIIIIHHHHHH', d[16:52])
    phs = []
    for i in range(e_phnum):
        off = e_phoff + i*e_phentsize
        p_type,p_offset,p_vaddr,p_paddr,p_filesz,p_memsz,p_flags,p_align = struct.unpack(e+'8I', d[off:off+32])
        phs.append((p_type,p_offset,p_vaddr,p_filesz,p_memsz))
    def v2o(v):
        for (t,o,va,fs,ms) in phs:
            if t==1 and va <= v < va+fs:
                return v - va + o
        return None
    dyn = [p for p in phs if p[0]==2]
    interp = [p for p in phs if p[0]==3]
    res = {'type':e_type,'machine':e_machine,'flags':hex(e_flags),'needed':[], 'soname':None,'interp':None,'undef':[], 'defined':[]}
    if interp:
        o=interp[0][1]; res['interp']=d[o:o+interp[0][3]].rstrip(b'\0').decode()
    if not dyn: return res
    o = dyn[0][1]; n = dyn[0][3]//8
    ents = []
    for i in range(n):
        tag,val = struct.unpack(e+'iI', d[o+i*8:o+i*8+8])
        if tag == 0: break
        ents.append((tag,val))
    strtab = symtab = None; strsz=0; hashv=None; syment=16
    for tag,val in ents:
        if tag==5: strtab=val
        elif tag==6: symtab=val
        elif tag==10: strsz=val
        elif tag==4: hashv=val
        elif tag==11: syment=val
    so = v2o(strtab)
    def s(off):
        end = d.index(b'\0', so+off)
        return d[so+off:end].decode('latin1')
    for tag,val in ents:
        if tag==1: res['needed'].append(s(val))
        elif tag==14: res['soname']=s(val)
    if hashv is not None and symtab is not None:
        ho = v2o(hashv)
        nbucket,nchain = struct.unpack(e+'II', d[ho:ho+8])
        sto = v2o(symtab)
        for i in range(1,nchain):
            st_name,st_value,st_size,st_info,st_other,st_shndx = struct.unpack(e+'IIIBBH', d[sto+i*syment:sto+i*syment+16])
            name = s(st_name)
            bind = st_info>>4; typ = st_info & 0xf
            if st_shndx==0:
                if name: res['undef'].append(name)
            else:
                if name and bind in (1,2): res['defined'].append(name)
    return res

if __name__=='__main__':
    import json
    mode = sys.argv[1]
    for p in sys.argv[2:]:
        if os.path.islink(p) or not os.path.isfile(p): continue
        r = parse(p)
        if r is None: continue
        if mode=='needed':
            print(os.path.relpath(p, os.environ.get('BASE','/')), '|', r.get('soname'), '|', r.get('interp'), '|', ' '.join(r['needed']), '| flags', r['flags'], 'mach', r['machine'])
        elif mode=='undef':
            print('##', p); print('\n'.join(sorted(r['undef'])))
        elif mode=='defined':
            print('##', p); print('\n'.join(sorted(r['defined'])))
