"""Incremental, low-load template read: one jar at a time, keeping only templates that place a target station.

Vanilla first, then structure-heavy mods by name, then the rest. A template is parsed only if its decompressed bytes
name a target block. After every jar the kept templates go to station_templates.pkl and progress to progress.json, so
an interrupted run loses nothing; a rerun skips jars already done.

  python3 -I collect.py MODS_DIR OUT_DIR [--only-priority]
"""
import glob
import gzip
import json
import os
import pickle
import re
import sys
import time
import zipfile

sys.path.insert(0, '/Users/iancaltabiano/Documents/Projects/exilecraft/tools/structures')
from templates import read_nbt, blocks_of  # noqa: E402

TPL = re.compile(r'data/([a-z0-9_.-]+)/structures?/(.+)\.nbt$')
NEEDLES = [b'minecraft:' + n.encode() for n in (
    'crafting_table', 'furnace', 'smoker', 'brewing_stand', 'crafter', 'smithing_table', 'anvil', 'stonecutter',
    'loom', 'cartography_table', 'fletching_table', 'grindstone', 'enchanting_table')]
KEYS = ('village', 'town', 'structure', 'dungeon', 'ruin', 'castle', 'tower', 'incendium', 'yung', 'terralith', 'mca',
        'ctov', 'moog', 'better', 'repurposed', 'dungeons', 'settle', 'mansion', 'outpost', 'fort', 'city', 'house',
        'medieval', 'kingdom', 'nova', 'cobble', 'explor', 'temple', 'tavern', 'camp')
VANILLA = os.path.expanduser('~/.gradle/caches/fabric-loom/1.21.1/minecraft-client.jar')


def main():
    mods, out = sys.argv[1], sys.argv[2]
    only_priority = '--only-priority' in sys.argv
    jars = sorted(glob.glob(f'{mods}/*.jar'))
    pri = [j for j in jars if any(k in os.path.basename(j).lower() for k in KEYS)]
    rest = [j for j in jars if j not in pri]
    order = [VANILLA] + pri + ([] if only_priority else rest)
    pkl, prog = os.path.join(out, 'station_templates.pkl'), os.path.join(out, 'progress.json')
    kept = pickle.load(open(pkl, 'rb')) if os.path.exists(pkl) else []
    state = json.load(open(prog)) if os.path.exists(prog) else {'done': [], 'templates_seen': 0, 'per_jar': {}}
    for i, jar in enumerate(order):
        base = os.path.basename(jar)
        if base in state['done']:
            continue
        t0 = time.time()
        seen = hit = 0
        try:
            z = zipfile.ZipFile(jar)
            names = [n for n in z.namelist() if TPL.match(n)]
        except (zipfile.BadZipFile, OSError):
            names = []
        for name in names:
            seen += 1
            try:
                raw = z.read(name)
                try:
                    raw = gzip.decompress(raw)
                except OSError:
                    pass
                if not any(nd in raw for nd in NEEDLES):
                    continue
                root = read_nbt(raw)
            except Exception:  # noqa: BLE001 - unreadable template, skip
                continue
            if not isinstance(root, dict) or 'blocks' not in root:
                continue
            m = TPL.match(name)
            kept.append((base, f'{m.group(1)}:{m.group(2)}', root.get('size'), blocks_of(root)))
            hit += 1
        state['done'].append(base)
        state['templates_seen'] += seen
        state['per_jar'][base] = {'templates': seen, 'with_targets': hit, 'priority': jar in pri or jar == VANILLA}
        if hit or not os.path.exists(pkl):
            pickle.dump(kept, open(pkl + '.tmp', 'wb'))
            os.replace(pkl + '.tmp', pkl)
        json.dump(state, open(prog + '.tmp', 'w'), indent=1)
        os.replace(prog + '.tmp', prog)
        if names:
            print(f'[{i + 1}/{len(order)}] {base}: {seen} templates, {hit} with targets, {time.time() - t0:.1f}s',
                  flush=True)
    print('DONE', len(kept), 'templates kept of', state['templates_seen'], flush=True)


if __name__ == '__main__':
    main()
