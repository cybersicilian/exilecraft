"""What the pack's structure templates place: stand-in motifs and blocks the pack removed (docs/structure-rewrites.md).

Reads every template in a mods folder (and vanilla's jar), then counts the cut stations the structure rewrite replaces,
the decor stand-ins Exile Wilderness's motifs replace (#1864: railings, shutters, tables, seats; trapdoor floors) and
the ones nothing replaces yet (#1865: wall panels, hung trapdoor shelves, planters, one-armed stairs), with the
templates using each most. The motif tests here are rough copies of the Java ones, for counting. Reading the jars
takes a few minutes: --save keeps them in a pickle that --load and gen_ledger_swaps.py --report reuse.

  python3 -I tools/structures/census.py pack-run/client/mods [--save OUT.pkl | --load OUT.pkl]
"""
import collections
import glob
import os
import pickle
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from templates import templates  # noqa: E402

VANILLA = os.path.expanduser('~/.gradle/caches/fabric-loom/1.21.1/minecraft-extracted_server.jar')
SIDES = {'north': (0, -1), 'south': (0, 1), 'west': (-1, 0), 'east': (1, 0)}
OPPOSITE = {'north': 'south', 'south': 'north', 'west': 'east', 'east': 'west'}
STATIONS = ('minecraft:crafting_table', 'minecraft:furnace', 'minecraft:blast_furnace', 'minecraft:brewing_stand')


def load(mods, save=None, cached=None):
    if cached:
        return pickle.load(open(cached, 'rb'))
    jars = sorted(glob.glob(f'{mods}/*.jar')) + ([VANILLA] if os.path.exists(VANILLA) else [])
    out = [(os.path.basename(j), path, size, blocks) for j, path, size, blocks in templates(jars)]
    if save:
        pickle.dump(out, open(save, 'wb'))
    return out


def is_air(name):
    return name is None or name.endswith(':air') or name.endswith('cave_air')


def is_glass(name):
    return name is not None and ('glass' in name or 'window' in name)


NOT_FULL = ('_trapdoor', '_slab', '_stairs', '_fence', '_fence_gate', '_wall', '_door', '_pane', '_carpet', '_button',
            '_pressure_plate', 'torch', 'lantern', 'chain', 'ladder', 'vine', '_sign', '_bars', 'rail', 'candle', 'pot',
            'chest', '_bed', 'banner', 'cobweb', 'scaffolding', 'flower', 'grass', 'fern', 'sapling', 'snow', 'jigsaw')
CLIMB = ('ladder', 'vine', 'scaffolding', '_stairs')


def trapdoor_floors(at):
    """Shut trapdoors laid as a floor that the floor motif rewrites: a rough copy of Floors.java's tests."""
    def name(pos):
        return (at.get(pos) or (None, {}))[0]

    def placed_air(pos):  # air the template places, not space outside it (Java's PieceView.isAir)
        return name(pos) is not None and is_air(name(pos))

    def solid(pos):
        n = name(pos)
        return n is not None and not is_air(n) and not any(k in n for k in NOT_FULL)

    def shut(pos):
        n, p = at.get(pos) or (None, {})
        return n is not None and n.endswith('_trapdoor') and p.get('open') != 'true' and p.get('waterlogged') != 'true'

    out, judged = set(), set()
    for start in at:
        if start in judged or not shut(start):
            continue
        half = at[start][1].get('half', 'bottom')
        group, todo = [], [start]
        judged.add(start)
        while todo:
            x, y, z = todo.pop()
            group.append((x, y, z))
            for dx, dz in SIDES.values():
                nxt = (x + dx, y, z + dz)
                if nxt not in judged and shut(nxt) and at[nxt][1].get('half', 'bottom') == half:
                    judged.add(nxt)
                    todo.append(nxt)
        if 4 * sum(solid((x, y + 1, z)) for x, y, z in group) > len(group):
            continue
        cells = set(group)
        square = any({(x + 1, y, z), (x, y, z + 1), (x + 1, y, z + 1)} <= cells for x, y, z in group)
        xs, zs = {x for x, _, _ in group}, {z for _, _, z in group}
        side = (0, 1) if len(zs) == 1 else (1, 0)
        bridge = len(group) >= 3 and (len(xs) == 1 or len(zs) == 1) and all(
            placed_air((x, y - 1, z)) and not solid((x + side[0], y, z + side[1]))
            and not solid((x - side[0], y, z - side[1])) for x, y, z in group)
        if not (len(group) > 4 and square or bridge):
            continue
        for x, y, z in group:
            below = name((x, y - 1, z)) or ''
            metal = 'iron' in name((x, y, z)) or 'copper' in name((x, y, z))
            if not metal and not any(k in below for k in CLIMB):
                out.add((x, y, z))
    return out


def motifs(blocks):
    """(motif, count) for one template."""
    at = {(x, y, z): (n, p) for x, y, z, n, p in blocks}
    floors = trapdoor_floors(at)

    def name(x, y, z):
        return (at.get((x, y, z)) or (None, {}))[0]

    def props(x, y, z):
        return (at.get((x, y, z)) or (None, {}))[1]

    found = collections.Counter()
    for x, y, z, n, p in blocks:
        if n in STATIONS:
            found[f'station {n} (rewrite)'] += 1
        if n.endswith('_trapdoor') and p.get('open') == 'true':
            sx, sz = SIDES[OPPOSITE[p.get('facing', 'north')]]
            behind = name(x + sx, y, z + sz)
            floor = name(x, y - 1, z)
            if is_air(behind) and is_air(name(x + sx, y - 1, z + sz)) and not is_air(floor):
                found['railing (motif, #1864)'] += 1
            elif behind and not is_air(behind) and not is_glass(behind):
                window = any(is_glass(name(x + sx + dx, y, z + sz + dz)) or is_glass(name(x + sx + 2 * dx, y, z + sz + 2 * dz))
                             for dx, dz in SIDES.values() if (dx, dz) not in ((sx, sz), (-sx, -sz)))
                planter = any('dirt' in (name(x + sx, y + k, z + sz) or '') or 'grass_block' in (name(x + sx, y + k, z + sz) or '')
                              for k in (0, -1))
                found['shutter (motif, #1864)' if window else 'planter (open, #1865)' if planter else 'wall panel (open, #1865)'] += 1
        elif (x, y, z) in floors:
            found['floor (motif, trapdoor floors)'] += 1
        elif n.endswith('_trapdoor') and p.get('half') == 'top' and is_air(name(x, y - 1, z)):
            found['hung trapdoor: shelf or awning (open, #1865)'] += 1
        if (n.endswith('_fence') or n.endswith('_wall')) and not is_air(name(x, y - 1, z)):
            top = name(x, y + 1, z) or ''
            if top.endswith(('_trapdoor', 'pressure_plate', '_carpet')):
                found['table (motif, #1864, lone wooden posts)'] += 1
        if n.endswith('_stairs') and p.get('half') == 'bottom' and p.get('shape', 'straight') == 'straight':
            f = p.get('facing', 'north')
            arms = 0
            for d, (dx, dz) in SIDES.items():
                if d in (f, OPPOSITE[f]):
                    continue
                m = name(x + dx, y, z + dz) or ''
                arms += m.endswith('_trapdoor') and props(x + dx, y, z + dz).get('open') == 'true' or m.endswith('wall_sign')
            if arms == 2:
                found['seat (motif, #1864, wooden stairs)'] += 1
            elif arms == 1:
                found['one-armed stair (open, #1865)'] += 1
    return found


def main():
    args = sys.argv[1:]
    save = args[args.index('--save') + 1] if '--save' in args else None
    cached = args[args.index('--load') + 1] if '--load' in args else None
    every = load(args[0] if args and not args[0].startswith('--') else 'pack-run/client/mods', save, cached)
    total = collections.Counter()
    where = collections.defaultdict(collections.Counter)
    for _jar, path, _size, blocks in every:
        for motif, n in motifs(blocks).items():
            total[motif] += n
            where[motif][path] += n
    print(f'{len(every)} templates')
    for motif, n in total.most_common():
        top = ', '.join(p for p, _ in where[motif].most_common(3))
        print(f'{n:7} {motif:42} {top}')


if __name__ == '__main__':
    main()
