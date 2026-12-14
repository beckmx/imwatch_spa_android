import sys, html
from html.parser import HTMLParser

class P(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.lines = []
        self.cur = None
        self.depth = 0
    def handle_starttag(self, tag, attrs):
        a = dict(attrs)
        if tag == 'td' and 'FileContents-lineContents' in (a.get('class') or ''):
            self.cur = []
            self.depth = 1
        elif self.cur is not None and tag == 'td':
            self.depth += 1
    def handle_endtag(self, tag):
        if self.cur is not None and tag == 'td':
            self.depth -= 1
            if self.depth == 0:
                self.lines.append(''.join(self.cur))
                self.cur = None
    def handle_data(self, data):
        if self.cur is not None:
            self.cur.append(data)

src = open(sys.argv[1], encoding='utf8').read()
p = P(); p.feed(src)
sys.stdout.write('\n'.join(p.lines) + '\n')
