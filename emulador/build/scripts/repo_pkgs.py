# Lista paquetes de un repository2-*.xml de Google: path, revision, obsolete y archivos (url, tamano, sha1, host-os)
import sys, re, xml.etree.ElementTree as ET
path_re = re.compile(sys.argv[2])
root = ET.parse(sys.argv[1]).getroot()
for rp in root.iter('remotePackage'):
    p = rp.get('path')
    if not path_re.search(p): continue
    rev = rp.find('revision')
    revs = '.'.join(x.text for x in rev) if rev is not None else '?'
    obs = rp.get('obsolete') or (rp.find('obsolete').text if rp.find('obsolete') is not None else '')
    disp = rp.findtext('display-name')
    print('%s rev=%s obsolete=%s "%s"' % (p, revs, obs, disp))
    for a in rp.iter('archive'):
        c = a.find('complete')
        print('    host=%s arch=%s size=%s sha1=%s url=%s' % (a.findtext('host-os'), a.findtext('host-arch'), c.findtext('size'), c.findtext('checksum'), c.findtext('url')))
