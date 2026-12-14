import sys, xml.etree.ElementTree as ET
def local(t): return t.split('}',1)[-1]
def find(el, name):
    if el is None: return None
    for c in el:
        if local(c.tag)==name: return c
    return None
def txt(el, name):
    c = find(el, name)
    return c.text.strip() if c is not None and c.text else None
path = sys.argv[1]
want = sys.argv[2:]  # path prefixes
root = ET.parse(path).getroot()
chans = {}
for c in root:
    if local(c.tag)=='channel':
        chans[c.get('id')] = c.text
for pkg in root:
    if local(pkg.tag)!='remotePackage': continue
    p = pkg.get('path')
    if not any(p==w or p.startswith(w) for w in want): continue
    rev = find(pkg,'revision')
    r = '.'.join(f"{local(c.tag)[0]}{c.text}" for c in rev) if rev is not None else None
    r2 = '.'.join(c.text for c in rev if local(c.tag) in ('major','minor','micro')) if rev is not None else None
    disp = txt(pkg,'display-name')
    chref = find(pkg,'channelRef')
    ch = chans.get(chref.get('ref')) if chref is not None else None
    obs = pkg.get('obsolete')
    print(f"--- path={p} rev={r2} ({r}) channel={ch} obsolete={obs} name={disp!r}")
    archives = find(pkg,'archives')
    if archives is None: continue
    for a in archives:
        comp = find(a,'complete')
        os_ = txt(a,'host-os'); bits=txt(a,'host-bits'); arch=txt(a,'host-arch')
        print(f"    os={os_} bits={bits} arch={arch} size={txt(comp,'size')} url={txt(comp,'url')} sha1={txt(comp,'checksum')}")
