import sys, re, html
s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
# Find version headings and darwin links in document order
tokens = []
for m in re.finditer(r'(Emulator\s+\d+\.\d+\.\d+[^<]{0,80})|(https?://[^"\s<]*emulator[-_]darwin[^"\s<]*)|(https?://[^"\s<]*emulator[-_]linux[^"\s<]*)', s):
    tokens.append((m.start(), m.group(0)))
out = []
cur = None
for pos, t in tokens:
    if t.startswith('Emulator'):
        cur = html.unescape(t.strip())
        out.append(['H', cur])
    else:
        out.append(['L', t])
for kind, t in out:
    print(kind, t)
