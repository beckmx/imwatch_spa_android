import sys, re, html
t = open(sys.argv[1], 'rb').read().decode('utf-8', 'replace')
links = re.findall(r'<a[^>]+href="([^"]+)"[^>]*>(.*?)</a>', t, re.S | re.I)
t = re.sub(r'(?is)<(script|style)[^>]*>.*?</\1>', ' ', t)
t = re.sub(r'(?s)<[^>]+>', '\n', t)
t = html.unescape(t)
lines = [l.strip() for l in t.splitlines() if l.strip()]
print('\n'.join(lines)[:int(sys.argv[2]) if len(sys.argv) > 2 else 6000])
print('---- LINKS')
for h, txt in links:
    txt = re.sub(r'(?s)<[^>]+>', '', txt).strip()
    print(h, '|', html.unescape(txt)[:60])
