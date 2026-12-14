import sys, importlib.util
spec = importlib.util.spec_from_file_location('chk', sys.argv[1]); chk = importlib.util.module_from_spec(spec); spec.loader.exec_module(chk)
fw = sys.argv[2]; world = {}
for j in ['core.jar', 'framework.jar', 'ext.jar']:
    for b in chk.dex_bytes(fw + '/' + j): world.update(chk.Dex(b).classes)
def has_method(cls, name, seen=None):
    seen = seen or set()
    if cls not in world or cls in seen: return False
    seen.add(cls); c = world[cls]
    if any(m[0] == name for m in c['m']): return True
    return any(has_method(x, name, seen) for x in ([c['super']] if c['super'] else []) + c['ifaces'])
items = [l.strip() for l in sys.stdin if l.strip()]
for it in items:
    if '#' in it:
        cls, m = it.split('#'); d = 'L' + cls.replace('.', '/') + ';'
        ok = has_method(d, m)
    else:
        d = 'L' + it.replace('.', '/') + ';'; ok = d in world
    print(('SI ' if ok else 'NO ') + it)
