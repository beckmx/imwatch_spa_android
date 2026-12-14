import sys, xml.etree.ElementTree as ET
def local(t): return t.split('}',1)[-1]
def find(el, name):
    for c in el:
        if local(c.tag)==name: return c
    return None
def findall(el, name):
    return [c for c in el.iter() if local(c.tag)==name]
def txt(el, name):
    c = find(el, name)
    return c.text.strip() if c is not None and c.text else None
path = sys.argv[1]
root = ET.parse(path).getroot()
print("ROOT", root.tag)
for pkg in root:
    kind = local(pkg.tag)
    if kind not in ('platform','tool','system-image','platform-tool','sample','source'):
        continue
    api = txt(pkg,'api-level')
    rev = find(pkg,'revision')
    if rev is not None and len(list(rev)):
        r = '.'.join((c.text or '') for c in rev)
    else:
        r = rev.text if rev is not None else None
    ver = txt(pkg,'version')
    desc = txt(pkg,'description')
    obs = find(pkg,'obsolete') is not None
    show = False
    if kind=='platform' and api in ('4',):
        show=True
    if kind=='tool':
        show=True
    if kind=='system-image' and api=='4':
        show=True
    if not show: continue
    print(f"--- {kind} api={api} ver={ver} rev={r} obsolete={obs} desc={desc!r}")
    archives = find(pkg,'archives')
    if archives is None: continue
    for a in archives:
        os_ = txt(a,'host-os') or txt(a,'os')
        bits = txt(a,'host-bits')
        size = txt(a,'size')
        url = txt(a,'url')
        cs = find(a,'checksum')
        print(f"    os={os_} bits={bits} size={size} url={url} sha1={cs.text.strip() if cs is not None else None}")
