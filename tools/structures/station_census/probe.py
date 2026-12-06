import pickle, collections, sys
sys.path.insert(0, '.')
from stations_census import TSET, is_air
every = pickle.load(open('station_templates.pkl', 'rb'))
want = sys.argv[1:]
for jar, path, size, blocks in every:
    if path not in want:
        continue
    at = {(x, y, z): (n, p) for x, y, z, n, p in blocks}
    print('==', path, size)
    for (x, y, z), (n, p) in list(at.items()):
        if n not in TSET:
            continue
        below = at.get((x, y - 1, z), ('VOID', {}))[0]
        above = at.get((x, y + 1, z), ('VOID', {}))[0]
        side = collections.Counter(at.get((x + dx, y, z + dz), ('VOID', {}))[0].split(':')[-1] for dx, dz in ((1,0),(-1,0),(0,1),(0,-1)))
        print(f'  {n.split(":")[1]:18} {x},{y},{z} {p} below={below.split(":")[-1]} above={above.split(":")[-1]} side={dict(side)}')
