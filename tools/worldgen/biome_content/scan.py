#!/usr/bin/env python3
"""Read a booted pack's mods and data packs for biome content; see README.md.

    python3 scan.py [SERVER_FOLDER] > writes scan.json beside this file
"""
import glob, json, os, re, sys, zipfile

R = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), '../../../pack-run/server')
srcs = [('jar', p) for p in sorted(glob.glob(R + '/mods/*.jar'))]
for d in sorted(glob.glob(R + '/datapacks/*')) + sorted(glob.glob(R + '/world/datapacks/*')):
    srcs.append(('dp', d))
PAT = re.compile(r'^data/([^/]+)/(worldgen/biome|worldgen/structure|worldgen/structure_set|tags/worldgen/biome|'
                 r'neoforge/biome_modifier|forge/biome_modifier)/(.+)\.json$')
B, T, S, SS, M = {}, {}, {}, {}, {}


def files(kind, p):
    if kind == 'jar' or p.endswith('.zip'):
        try:
            z = zipfile.ZipFile(p)
        except Exception:
            return
        for n in z.namelist():
            if PAT.match(n):
                yield n, z.read(n)
    elif os.path.isdir(p):
        for root, _, fs in os.walk(p):
            for f in fs:
                full = os.path.join(root, f)
                n = os.path.relpath(full, p)
                if PAT.match(n):
                    yield n, open(full, 'rb').read()


def flat(x, out):
    if isinstance(x, str):
        out.append(x)
    elif isinstance(x, list):
        for y in x:
            flat(y, out)


for kind, p in srcs:
    src = os.path.basename(p)[:40]
    for n, raw in files(kind, p):
        ns, typ, path = PAT.match(n).groups()
        rid = f'{ns}:{path}'
        try:
            j = json.loads(raw.decode('utf-8', 'replace'))
        except Exception:
            continue
        if typ == 'worldgen/biome':
            feats = []
            flat(j.get('features', []), feats)
            mobs = [e.get('type') for v in (j.get('spawners') or {}).values() for e in (v or []) if isinstance(e, dict)]
            ef = j.get('effects', {}) or {}
            B[rid] = dict(src=src, f=feats, m=mobs, p='particle' in ef, a='ambient_sound' in ef,
                          ad='additions_sound' in ef, mu='music' in ef)
        elif typ == 'tags/worldgen/biome':
            vals = [v if isinstance(v, str) else v.get('id') for v in j.get('values', [])]
            T[rid] = vals if (j.get('replace') or rid not in T) else T[rid] + vals
        elif typ == 'worldgen/structure':
            S[rid] = dict(b=j.get('biomes'), src=src, t=j.get('type'))
        elif typ == 'worldgen/structure_set':
            SS[rid] = [s.get('structure') if isinstance(s, dict) else s for s in j.get('structures', [])]
        else:
            sp = j.get('spawners')
            sp = sp if isinstance(sp, list) else [sp] if isinstance(sp, dict) else []
            M[rid] = dict(t=j.get('type'), b=j.get('biomes'), f=j.get('features'),
                          s=[x.get('type') for x in sp if isinstance(x, dict)] or None, src=src)
out = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'scan.json')
json.dump(dict(B=B, T=T, S=S, SS=SS, M=M), open(out, 'w'), separators=(',', ':'))
print(len(B), 'biomes,', len(S), 'structures,', len(M), 'biome modifiers ->', out)
