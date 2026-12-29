"""Offline checks for #3807. Exercise the effective pack, the actual room palettes and each model state."""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'tools/multiblocks'))
from check_frame_sources import read_world, recipes, require

CORE = ROOT / 'mods/exile-core/src/main/resources'
DATA = CORE / 'data/exile_core'
WILD = ROOT / 'mods/exile-wilderness/src/main'
SITE = WILD / 'resources/data/exile_wilderness/exile'
PAIRS = {
    'lashed_stool': ('upholstered_chair', 'camp_seat', 'chair'),
    'low_table': ('refectory_table', 'camp_table', 'long_table'),
    'washstand': ('plumbed_basin', 'camp_wash', 'sink'),
    'straw_mat': ('drying_mat', 'camp_mat', 'rug'),
    'pantry_basket': ('pantry_cupboard', 'camp_basket', 'pantry'),
    'fodder_net': ('feeding_trough', 'camp_net', 'trough'),
    'wattle_window': ('casement_window', 'camp_shutter', None),
}


def load(path):
    return json.loads(path.read_text())


def item(name):
    if name == 'feeding_trough':
        return 'animal_feeding_trough:feeding_trough'
    return ('exile_wilderness:' if 'chair' in name or 'stool' in name else 'exile_core:') + name


def check():
    pack = read_world()
    choices = set(map(item, PAIRS)) | {item(a) for a, _, _ in PAIRS.values()}
    raw = pack.raw
    records = [rec for rid, row in raw.items() if recipes.station(row) == 'grid'
               and (rec := recipes.read(rid, row, pack.tags, pack.origin, pack.world))]
    rust = load(SITE / 'decor_palettes/rustic.json')['roles']
    fitted = load(SITE / 'decor_palettes/capital_settler.json')['roles']
    plan = (SITE / 'capitals/settler.json').read_text()
    land = WILD / 'java/com/cybersicilian/exile_wilderness/world/landmark'
    builders = ''.join((land / (s+'.java')).read_text() for s in ['TrapperLodgeBuilder', 'HusbandryWayside'])
    parts = {'exile_core:' + n for n in ('wooden_frame','rope_hinge','woven_panel','wooden_peg','straw_stuffing')}
    early = parts | {'exile_tinkers:cordage', 'minecraft:stick', 'minecraft:bowl', 'minecraft:oak_planks'}
    for low, (high, camp, town) in PAIRS.items():
        require(item(low) in rust[camp] and f'"{camp}"' in builders, camp)
        if town:
            require(item(high) in fitted[town] and f'"role": "{town}"' in plan, town)
        else:
            require('"' + item(high) + '|' in plan, high)
        node = load(DATA / f'advancement/landfall/home_{low}.json')
        require(node['criteria']['c0']['conditions']['match'] == item(low), low)
        for name in (low, high):
            out = item(name)
            matches = [r for r in records if r.out == out]
            require(len(matches) == 1, f'{name}: {[r.id for r in matches]}')
            rec = matches[0]
            where, cells, side, count, _ = pack.inspect(out, rec.id)
            expected = 'sewing_table' if name == 'drying_mat' else 'crafting_stump'
            require(where == 'exile_core:' + expected and count == 1, f'{name}: {where}, {count}')
            require(not any(c & choices for c in cells), f'{name} consumes furniture')
            require(any(c & parts for c in cells), f'{name} lacks joinery or stuffing')
            if name == low:
                require(side == 2 and all(c & early for c in cells), f'{name}: check inputs')
            else:
                require(side == 3 and any(not c & early for c in cells), f'{name}: missing fitted inputs')
            for other in records:
                if other is rec or other.where != rec.where or len(rec.cells) != len(other.cells):
                    continue
                require(not recipes.relate(rec, other, recipes.overlaps), f'{name} overlaps {other.id}')
            if name == 'feeding_trough':
                continue
            ns = out.split(':')[0]
            root = WILD / 'resources' if ns == 'exile_wilderness' else CORE
            art = root / 'assets' / ns
            variants = load(art / f'blockstates/{name}.json')['variants']
            for v in variants.values():
                model = load(art / ('models/' + v['model'].split(':')[1] + '.json'))
                require(model['elements'], name)
            require((root / f'data/{ns}/loot_table/blocks/{name}.json').is_file(), name)
            require('block.' + ns + '.' + name in load(art / 'lang/en_us.json'), name)
        print(f'{low} -> {high}: independent bills, both placements')
    print(f'All seven pairs checked against {len(records)} grid recipes.')


if __name__ == '__main__':
    check()
