"""Draws an icon for every biome in biomes.json that specs.py describes: what the Ledger pictures a biome with.

Usage: python3 tools/biome-icons/gen.py [--scan] [--sheet out.png] [--check]
  --scan  rebuild biomes.json from the game, pack-run/client/mods and the repo's own mods first
Writes <mod>/src/main/resources/assets/<ns>/textures/biome/<path>.png: a biome from one of this
repo's own mods goes into that mod, every other namespace into exile-core (which already ships
assets for other mods' namespaces). They are sprites of the blocks atlas, <ns>:biome/<path> (exile-core's
assets/minecraft/atlases/blocks.json).
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from scene import render  # noqa: E402
from specs import S  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(HERE))
OWN = {'exile_wilderness': 'exile-wilderness', 'exile_frontier': 'exile-frontier',
       'exile_scp': 'exile-scp', 'terramity': 'terramity'}


def target(bid):
    ns, path = bid.split(':', 1)
    mod = OWN.get(ns, 'exile-core')
    return os.path.join(ROOT, 'mods', mod, 'src/main/resources/assets', ns, 'textures/biome', path + '.png')


def scan():
    """Every biome in the game, the client's jars or this repo's mods that has no icon anywhere."""
    import glob
    import re
    import zipfile
    found, icons = {}, set()
    keys = ['sky_color', 'fog_color', 'grass_color', 'foliage_color', 'water_color']

    def take(ns, path, data):
        e = json.loads(data).get('effects', {})
        found[f'{ns}:{path}'] = {**{k[:-6]: '%06x' % (e[k] & 0xffffff) for k in keys if k in e},
                                 'temp': json.loads(data).get('temperature'),
                                 'rain': json.loads(data).get('has_precipitation')}

    bio = re.compile(r'data/([^/]+)/worldgen/biome/(.+)\.json$')
    tex = re.compile(r'assets/([^/]+)/textures/biome/(.+)\.png$')
    game = glob.glob(os.path.join(ROOT, 'mods/exile-core/build/moddev/artifacts/*-aka-minecraft-resources.jar'))
    for jar in game + [j for j in glob.glob(os.path.join(ROOT, 'pack-run/client/mods/*.jar')) if 'emi_ores' not in j]:
        try:
            z = zipfile.ZipFile(jar)
        except zipfile.BadZipFile:
            continue
        for n in z.namelist():
            if m := bio.match(n):
                take(m[1], m[2], z.read(n))
            elif m := tex.match(n):
                icons.add(f'{m[1]}:{m[2]}')
    for f in glob.glob(os.path.join(ROOT, 'mods/*/src/main/resources/data/*/worldgen/biome/**/*.json'), recursive=True):
        m = bio.search(f)
        take(m[1], m[2], open(f).read())
    for f in glob.glob(os.path.join(ROOT, 'mods/*/src/main/resources/assets/*/textures/biome/**/*.png'), recursive=True):
        m = tex.search(f)
        if f'{m[1]}:{m[2]}' not in S:  # our own output does not count as "has an icon"
            icons.add(f'{m[1]}:{m[2]}')
    out = {k: v for k, v in found.items() if k not in icons}
    old = json.load(open(os.path.join(HERE, 'biomes.json')))
    out.update({k: v for k, v in old.items() if k in S and k not in out})  # mods that left the client
    out = dict(sorted(out.items()))
    with open(os.path.join(HERE, 'biomes.json'), 'w') as fh:
        fh.write('{\n' + ',\n'.join(f'{json.dumps(k)}: {json.dumps(v)}' for k, v in out.items()) + '\n}\n')
    print(f'{len(out)} biomes ship no icon of their own (this tool draws them)')


def sheet(items, out, scale=6):
    from PIL import Image, ImageDraw
    cols, cell = 10, 16 * scale + 6
    im = Image.new('RGBA', (cols * cell, ((len(items) + cols - 1) // cols) * (cell + 12)), (40, 40, 40, 255))
    d = ImageDraw.Draw(im)
    for i, (bid, path) in enumerate(items):
        x, y = (i % cols) * cell, (i // cols) * (cell + 12)
        im.paste(Image.open(path).resize((16 * scale, 16 * scale), Image.NEAREST), (x, y))
        d.text((x, y + 16 * scale), bid.split(':')[1][-18:], fill='white')
    im.save(out)


def main(argv):
    if '--scan' in argv:
        scan()
    effects = json.load(open(os.path.join(HERE, 'biomes.json')))
    missing = sorted(set(effects) - set(S))
    if missing:
        print('no spec for:', ', '.join(missing))
    else:
        print(f'all {len(effects)} have a spec')
    if '--check' in argv:
        return 1 if missing else 0
    done = []
    for bid in sorted(S):
        out = target(bid)
        os.makedirs(os.path.dirname(out), exist_ok=True)
        render(bid, S[bid], effects.get(bid, {})).png(out)
        done.append((bid, out))
    if '--sheet' in argv:
        sheet(done, argv[argv.index('--sheet') + 1])
    print(f'{len(done)} icons written')
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
