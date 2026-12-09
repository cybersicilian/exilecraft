"""Where structure templates place vanilla work stations, the room around each, and which multiblock stamps fit.

Reads the pickle census.py --save writes: a list of (jar, 'ns:path', size, blocks), blocks (x, y, z, name, props).
Template-local coordinates. A cell is 'air' when the template places air there, 'void' when it is inside the bounds but
the template places nothing (structure void), 'oob' outside the bounds.

  python3 -I stations_census.py templates.pkl OUT_DIR
"""
import collections
import json
import os
import pickle
import sys

M = 'minecraft:'
TARGETS = [M + b for b in (
    'crafting_table', 'furnace', 'blast_furnace', 'smoker', 'brewing_stand', 'crafter', 'smithing_table', 'anvil',
    'chipped_anvil', 'damaged_anvil', 'stonecutter', 'loom', 'cartography_table', 'fletching_table', 'grindstone',
    'enchanting_table')]
CONTEXT = [M + b for b in ('lectern', 'cauldron', 'water_cauldron', 'lava_cauldron', 'barrel', 'composter', 'bell')]
TSET, CSET = set(TARGETS), set(CONTEXT)
DIRS = [(1, 0), (0, 1), (-1, 0), (0, -1)]

# Decor that can be carved away without changing the building: lights, plants, pots, carpets, cobwebs, snow layers,
# buttons, plates, signs, banners, heads, chains. Not carvable: slabs, stairs, fences, walls, trapdoors, doors, beds,
# chests, barrels and any other container or station (furniture, structure or loot), glass, leaves.
CARVE_KEYS = ('torch', 'lantern', 'candle', 'flower_pot', 'potted_', '_carpet', 'cobweb', 'vine', 'glow_lichen',
              'short_grass', 'tall_grass', 'fern', 'dead_bush', 'sapling', '_button', 'pressure_plate', '_sign',
              '_banner', '_head', '_skull', 'chain', 'flower', 'poppy', 'dandelion', 'tulip', 'orchid', 'allium',
              'azure_bluet', 'oxeye', 'cornflower', 'lily_of_the_valley', 'rose_bush', 'peony', 'lilac', 'sunflower',
              'mushroom', 'moss_carpet', 'pink_petals', 'hanging_roots', 'lever', 'tripwire', 'redstone_wire')
NOT_FULL = ('_trapdoor', '_slab', '_stairs', '_fence', '_fence_gate', '_wall', '_door', '_pane', '_bars', 'rail',
            'ladder', 'scaffolding', '_bed', 'chest', 'barrel', 'shulker', 'glass', 'leaves', 'jigsaw', 'structure_',
            'water', 'lava', 'bubble', 'campfire', 'cauldron', 'lectern', 'bell', 'composter', 'hopper', 'anvil',
            'table', 'stand', 'grindstone', 'stonecutter', 'loom', 'smoker', 'furnace', 'crafter', 'snow', 'cake',
            'skull', 'head', 'pot', 'end_rod', 'lightning_rod', 'post', 'beam')
FULL_EXACT = {M + 'snow_block', M + 'sea_lantern', M + 'jack_o_lantern', M + 'brown_mushroom_block',
              M + 'red_mushroom_block', M + 'mushroom_stem'}
PASS_THROUGH = ('torch', 'lantern', 'chain', 'cobweb', 'vine', 'lichen', 'flower', 'grass', 'fern', 'button', '_sign',
                'banner', 'rail', 'tripwire', 'candle', 'redstone_wire', 'ladder', 'sapling', 'roots')

CLASSES = {
    'smithy': ('anvil', 'grindstone', M + 'lava', 'lava_cauldron', 'smithing_table', 'blast_furnace', 'iron_block',
               'forge', 'bellows', 'magma_block', 'iron_bars'),
    'kitchen': ('smoker', 'campfire', M + 'barrel', 'stove', 'cooking_pot', 'cutting_board', 'skillet', 'cake',
                'kitchen', 'counter', 'oven', 'pantry', 'sink', 'basket', 'crate', 'hay_block', 'pie', 'bread',
                'melon', 'pumpkin', 'cabinet', 'fridge', 'icebox', 'cupboard'),
    'library': ('bookshelf', 'lectern', 'enchanting_table', 'book', 'scroll', 'desk', 'quill', 'shelf', 'candle',
                'globe'),
    'apothecary': ('brewing_stand', M + 'cauldron', M + 'water_cauldron', 'potion', 'alembic', 'alchemy', 'herb',
                   'jar', 'flask', 'decanter'),
    'workshop': ('crafting_table', '_log', '_wood', 'stripped_', 'sawmill', 'workbench', 'fletching_table', 'saw',
                 'tool_rack', 'woodcutter', 'chopping', 'stonecutter', 'crafter'),
    'textile': ('loom', '_wool', 'spinning', 'sewing', 'tailor'),
    'cartographer': ('cartography_table', 'globe', 'atlas', 'map_', '_map', 'compass'),
}
ORDER = ['smithy', 'apothecary', 'cartographer', 'textile', 'library', 'kitchen', 'workshop']


def is_air(n):
    return n == M + 'air' or n == M + 'cave_air'


def carvable(n):
    if n in FULL_EXACT:
        return False
    return any(k in n for k in CARVE_KEYS) and 'stairs' not in n and 'slab' not in n and 'chest' not in n


def full(n):
    if n in FULL_EXACT:
        return True
    return (not is_air(n) and n not in TSET and n not in CSET and not carvable(n)
            and not any(k in n for k in NOT_FULL))


class Piece:
    def __init__(self, size, blocks):
        self.size = size or [0, 0, 0]
        self.at, self.props = {}, {}
        for x, y, z, n, p in blocks:
            if n != M + 'structure_void':
                self.at[(x, y, z)] = n
                self.props[(x, y, z)] = p

    def inb(self, p):
        return all(0 <= p[i] < self.size[i] for i in range(3))

    def cell(self, p):
        """'oob', 'void', 'air', or the block name."""
        if not self.inb(p):
            return 'oob'
        n = self.at.get(p)
        if n is None:
            return 'void'
        return 'air' if is_air(n) else n

    def supported(self, p):
        """A block, or terrain: below the template's floor, or structure void, keeps the world's own ground."""
        return self.cell((p[0], p[1] - 1, p[2])) != 'air'


def add(p, d, k=1):
    return (p[0] + d[0] * k, p[1], p[2] + d[1] * k)


def judge_flat(piece, cells):
    """Floor cells beside the station: 'air' (all air, supported), 'carve' (air or decor, supported), or a reason."""
    worst = 'air'
    for c in cells:
        s = piece.cell(c)
        if s in ('oob', 'void'):
            return 'nofit:bounds'
        if s != 'air':
            if s in TSET:
                worst = 'merge'
            elif not carvable(s):
                return 'nofit:blocked'
            elif worst == 'air':
                worst = 'carve'
        if not piece.supported(c):
            return 'nofit:unsupported'
    return worst


def best(results):
    rank = {'air': 0, 'carve': 1, 'merge': 2, 'nofit:blocked': 3, 'nofit:unsupported': 4, 'nofit:bounds': 5}
    return min(results, key=lambda r: rank[r])


def flat_stamps(piece, s):
    out = {}
    out['pair'] = best([judge_flat(piece, [add(s, d)]) for d in DIRS])
    rows = []
    for d in DIRS:
        rows.append(judge_flat(piece, [add(s, d), add(s, d, 2)]))
    for d in DIRS[:2]:
        rows.append(judge_flat(piece, [add(s, d), add(s, d, -1)]))
    out['row3'] = best(rows)
    out['corner'] = best([judge_flat(piece, [add(s, DIRS[i]), add(s, DIRS[(i + 1) % 4])]) for i in range(4)])
    benches = []
    for a in (DIRS[0], DIRS[2]):
        for b in (DIRS[1], DIRS[3]):
            benches.append(judge_flat(piece, [add(s, a), add(s, b), add(add(s, a), b)]))
    out['bench2x2'] = best(benches)
    return out


def judge_box(piece, cells, wall_test):
    """Cells that must be air (or brickable): 'air' all air, 'fit' air or brickable wall, 'carve' plus decor."""
    worst = 'air'
    for c in cells:
        s = piece.cell(c)
        if s in ('oob', 'void'):
            return 'nofit:bounds'
        if s == 'air':
            continue
        if wall_test(s):
            worst = 'fit' if worst == 'air' else worst
        elif carvable(s):
            worst = 'carve'
        else:
            return 'nofit:blocked'
    return worst


def best_box(results):
    rank = {'air': 0, 'fit': 1, 'carve': 2, 'nofit:blocked': 3, 'nofit:bounds': 4}
    return min(results, key=lambda r: rank[r])


def shaft(piece, s):
    x, y, z = s
    col = [(x, y + k, z) for k in (1, 2, 3)]
    walls = [(x + dx, y + k, z + dz) for k in (1, 2, 3) for dx in (-1, 0, 1) for dz in (-1, 0, 1) if dx or dz]
    colr = judge_box(piece, col, lambda n: False)  # column must be open (air or decor)
    wallr = judge_box(piece, walls, full)
    if colr.startswith('nofit'):
        return 'nofit:column-' + colr.split(':')[1], colr, wallr
    if wallr.startswith('nofit'):
        return 'nofit:walls-' + wallr.split(':')[1], colr, wallr
    if colr == 'air' and wallr in ('air', 'fit'):
        return 'fit', colr, wallr
    return 'carve', colr, wallr


def shaft_roof(piece, s):
    """Bloomery whose shaft may punch up through a ceiling: column and walls each air or a full block."""
    x, y, z = s
    cells = [(x + dx, y + k, z + dz) for k in (1, 2, 3) for dx in (-1, 0, 1) for dz in (-1, 0, 1)]
    return judge_box(piece, cells, full)


def kiln(piece, s, lift):
    """3x3x3 cube with the station centred on one face (lift 0: y-1..y+1), or bottom-centre of it (lift 1: y..y+2)."""
    res = []
    for d in DIRS:
        lat = (d[1], d[0])
        cells = []
        for depth in range(3):
            for w in (-1, 0, 1):
                for h in range(3):
                    dy = h - 1 + lift
                    c = (s[0] - d[0] * depth + lat[0] * w, s[1] + dy, s[2] - d[1] * depth + lat[1] * w)
                    if c != s:
                        cells.append(c)
        res.append(judge_box(piece, cells, full))
    return best_box(res)


def roofed(piece, s):
    for k in range(1, 5):
        n = piece.cell((s[0], s[1] + k, s[2]))
        if n not in ('oob', 'void', 'air') and not any(t in n for t in PASS_THROUGH):
            return True
    return False


def classify(piece, s, station):
    score = collections.Counter()
    per = collections.Counter()
    x, y, z = s
    for dx in range(-3, 4):
        for dz in range(-3, 4):
            for dy in range(-1, 3):
                n = piece.at.get((x + dx, y + dy, z + dz))
                if n is None or is_air(n):
                    continue
                if (dx, dy, dz) == (0, 0, 0):
                    n = station
                for cls, keys in CLASSES.items():
                    if any(k in n for k in keys):
                        w = 2 if n in TSET or n in CSET or (dx, dy, dz) == (0, 0, 0) else 1
                        if cls == 'workshop' and n != station and ('_log' in n or '_wood' in n or 'stripped_' in n):
                            w = 0.25  # walls of log cabins are weak evidence
                        if cls == 'library' and 'candle' in n:
                            w = 0.5
                        cap = 0.75 if w == 0.25 else 4 if w == 2 else 2
                        key = (cls, 'log' if w == 0.25 else n)
                        add_w = min(w, cap - per[key])
                        if add_w > 0:
                            per[key] += add_w
                            score[cls] += add_w
    if not score:
        return 'other', score
    top = max(score.values())
    if top < 1.5:
        return 'other', score
    return next(c for c in ORDER if score[c] == top), score


KINDS = [('village/town', ('village', 'town', 'settlement', 'hamlet')),
         ('ruin', ('ruin', 'abandon', 'destroyed', 'broken')),
         ('castle/fort/keep', ('castle', 'fort', 'donjon', 'keep', 'citadel', 'sanctum', 'mansion', 'palace',
                               'cathedral', 'monastery', 'temple')),
         ('outpost/tower/camp', ('outpost', 'outstation', 'tower', 'camp', 'watch', 'lair', 'base')),
         ('dungeon/stronghold', ('dungeon', 'stronghold', 'crypt', 'catacomb', 'vault', 'underground', 'mine')),
         ('house (standalone)', ('house', 'hut', 'cabin', 'cottage', 'home', 'farm', 'shack', 'tavern', 'inn'))]


def kind(path, piece):
    p = path.split(':', 1)[1].lower()
    jig = any('jigsaw' in n for n in piece.at.values())
    for k, keys in KINDS:
        if any(w in p for w in keys):
            return k + (' (jigsaw)' if jig and k != 'village/town' else '')
    return 'other (jigsaw)' if jig else 'other (single piece)'


def decor_use(piece, s, n):
    """Why a station looks like decoration, not a work place: hung grindstone, nothing under it, wall-mounted."""
    p = piece.props.get(s, {})
    if n == M + 'grindstone' and p.get('face', 'floor') != 'floor':
        return 'grindstone on ' + p.get('face')
    x, y, z = s
    six = [(x + 1, y, z), (x - 1, y, z), (x, y, z + 1), (x, y, z - 1), (x, y + 1, z), (x, y - 1, z)]
    if sum(piece.at.get(c) == n for c in six) >= 2:
        return 'building material (run of the same block)'
    if not piece.supported(s):
        return 'nothing under it'
    under = piece.cell(six[5])
    if any(k in under for k in ('_stairs', '_wall', '_fence', 'chain', 'hopper', '_bars')):
        return 'on a stair, wall, fence or hopper (ornament)'
    sides = [piece.cell(c) for c in six[:4]]
    above = piece.cell(six[4])
    if all(c not in ('air',) and not carvable(c) for c in sides) and above not in ('air',) and not carvable(above):
        return 'embedded (no open face)'
    return None


def clusters(stations):
    """Single-linkage groups of stations within 4 blocks (Chebyshev) of each other."""
    left = list(range(len(stations)))
    out = []
    while left:
        group, todo = [], [left.pop()]
        while todo:
            i = todo.pop()
            group.append(i)
            for j in left[:]:
                a, b = stations[i][0], stations[j][0]
                if max(abs(a[k] - b[k]) for k in range(3)) <= 4:
                    left.remove(j)
                    todo.append(j)
        out.append([stations[i] for i in group])
    return out


def main():
    src, outdir = sys.argv[1], sys.argv[2]
    every = pickle.load(open(src, 'rb'))
    seen, uniq, dups = set(), [], 0
    for jar, path, size, blocks in sorted(every, key=lambda t: t[0].startswith('minecraft-')):
        if path in seen:
            dups += 1
            continue
        seen.add(path)
        uniq.append((jar, path, size, blocks))

    total = collections.Counter()
    ctx_total = collections.Counter()
    tcount = collections.defaultdict(set)
    by_ns = collections.defaultdict(collections.Counter)
    by_tpl = collections.defaultdict(collections.Counter)
    cls_count = collections.defaultdict(collections.Counter)
    content_count = collections.defaultdict(collections.Counter)
    roof_count = collections.defaultdict(collections.Counter)
    fit = collections.defaultdict(lambda: collections.defaultdict(collections.Counter))
    fit_by_cls = collections.defaultdict(lambda: collections.defaultdict(collections.Counter))
    shaft_parts = collections.defaultdict(collections.Counter)
    templates_info = {}
    decor = collections.defaultdict(collections.Counter)
    placements = []
    hard = []
    for jar, path, size, blocks in uniq:
        piece = Piece(size, blocks)
        ns = path.split(':')[0]
        st, allst = [], []
        for (x, y, z), n in piece.at.items():
            if n in CSET:
                ctx_total[n] += 1
            if n not in TSET:
                continue
            s = (x, y, z)
            total[n] += 1
            tcount[n].add(path)
            by_ns[n][ns] += 1
            by_tpl[n][path] += 1
            content, score = classify(piece, s, n)
            roof = roofed(piece, s)
            dec = decor_use(piece, s, n)
            decor[n][dec or 'work place'] += 1
            cls = content if roof else 'outdoor/ruin'
            cls_count[n][cls] += 1
            content_count[n][content] += 1
            roof_count[n]['roofed' if roof else 'open'] += 1
            res = flat_stamps(piece, s)
            sh, colr, wallr = shaft(piece, s)
            res['shaft'] = sh
            res['shaft_roof'] = shaft_roof(piece, s)
            res['kiln3'] = kiln(piece, s, 0)
            res['kiln3_floor'] = kiln(piece, s, 1)
            shaft_parts[n]['column ' + colr] += 1
            shaft_parts[n]['walls ' + wallr] += 1
            for stamp, r in res.items():
                fit[n][stamp][r] += 1
                fit_by_cls[(n, cls)][stamp][r] += 1
            allst.append(n)
            if not dec:
                st.append((s, n))
            placements.append({'template': path, 'jar': jar, 'block': n, 'pos': s, 'class': cls, 'content': content,
                               'roofed': roof, 'decor': dec, 'fit': res})
        if allst:
            templates_info[path] = {'jar': jar, 'size': size, 'kind': kind(path, piece),
                                    'stations': dict(collections.Counter(allst)),
                                    'work_stations': dict(collections.Counter(n for _, n in st))}
            for group in clusters(st):
                types = collections.Counter(n for _, n in group)
                hard.append({'template': path, 'kind': kind(path, piece), 'size': size, 'distinct': len(types),
                             'count': len(group), 'stations': {k.split(':')[1]: v for k, v in types.items()}})

    hard.sort(key=lambda h: (-h['distinct'], -h['count'], h['template']))
    tpl_total = collections.Counter()
    for n in TARGETS:
        for p, c in by_tpl[n].items():
            tpl_total[p] += c

    def simplify(c):
        return dict(c.most_common())

    out = {
        'templates_read': len(every), 'templates_unique': len(uniq), 'duplicate_paths_dropped': dups,
        'templates_with_targets': len(templates_info),
        'totals': {n: total[n] for n in TARGETS}, 'context_totals': {n: ctx_total[n] for n in CONTEXT},
        'templates_per_block': {n: len(tcount[n]) for n in TARGETS},
        'by_namespace': {n: dict(by_ns[n].most_common(15)) for n in TARGETS},
        'top_templates_per_block': {n: dict(by_tpl[n].most_common(20)) for n in TARGETS},
        'top_templates_overall': [{'template': p, 'placements': c, **templates_info[p]}
                                  for p, c in tpl_total.most_common(60)],
        'class_counts': {n: simplify(cls_count[n]) for n in TARGETS},
        'content_class_counts': {n: simplify(content_count[n]) for n in TARGETS},
        'roof_counts': {n: simplify(roof_count[n]) for n in TARGETS},
        'fit': {n: {s: simplify(c) for s, c in fit[n].items()} for n in TARGETS},
        'fit_by_class': {f'{n}|{c}': {s: simplify(v) for s, v in d.items()} for (n, c), d in fit_by_cls.items()},
        'decor_use': {n: simplify(decor[n]) for n in TARGETS},
        'shaft_parts': {n: simplify(shaft_parts[n]) for n in TARGETS},
        'kind_counts': simplify(collections.Counter(t['kind'] for t in templates_info.values())),
        'placements_by_kind': simplify(collections.Counter(templates_info[p['template']]['kind'] for p in placements)),
        'hard_cases': hard[:60],
        'templates': templates_info,
        'placements': placements,
    }
    json.dump(out, open(os.path.join(outdir, 'census.json'), 'w'), indent=1, default=list)
    print('unique templates', len(uniq), 'dups', dups, 'with targets', len(templates_info), 'placements',
          len(placements))


if __name__ == '__main__':
    main()
