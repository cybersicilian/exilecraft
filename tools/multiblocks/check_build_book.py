"""Cross-check the portable guide against progression, renderer assets and Ponder."""
import gzip
import sys
from collections import Counter

from build_book import ROOT, book, read, supplies
from frame_stock import frames, materials
import frame_components as internals

sys.path[:0] = [str(ROOT/'tools/advancements'), str(ROOT/'tools/diegetics')]
from ids import Ids
import gen_form_ponder
import gen_ponder


def check():
    ledger = Ids.load()
    plans = book()
    sources = supplies()
    patterns = frames()
    assert "create:content_observer" in sources and "minecraft:observer" not in sources
    for base in plans:
        carried = Counter({k:v for k,v in base['counts'].items() if k != "minecraft:water"})
        assert carried == materials(patterns[base['id']]), base['id']
        for roll in [base, base.get('yard'), *base.get('bays', [])]:
            if roll:
                assert set(roll['counts']) <= set(sources), (base['id'],set(roll['counts'])-set(sources))
    optional = {}
    ingredients = set()
    bays = 0
    for base in plans:
        if base['bays']:
            origin, footprint = None, set()
            for y, layer in enumerate(base['layers']):
                for z, row in enumerate(layer):
                    for x, key in enumerate(row):
                        if key == base['ctrl']:
                            origin = (x, y, z)
                        if key != ' ':
                            footprint.add((x, y, z))
            for bay in base['bays']:
                bays += 1
                assert 1 <= bay['limit'] <= 8 and any(bay['step'])
                for block in bay['counts']:
                    if block == 'minecraft:water':
                        continue
                    row = ledger.look('item', block)
                    assert row and row.change not in {'cut','merge','hide'} and not ledger.no_item(block), block
                    assert (row.act or 0) <= bay['act'], (base['id'], block, row)
                for i in range(bay['limit']):
                    start = [a+b+i*c for a,b,c in zip(origin, bay['start'], bay['step'])]
                    cells = {(start[0]+x,start[1]+y,start[2]+z) for y,layer in enumerate(bay['layers'])
                             for z,row in enumerate(layer) for x,key in enumerate(row) if key != ' '}
                    assert cells and not cells & footprint, (base['id'], cells & footprint)
                    if bay['role'] == 'bridge':
                        step = bay['step']
                        footprint |= {(x+step[0],y+step[1],z+step[2]) for x,y,z in footprint}
                        assert not cells & footprint, base['id']
                    else:
                        footprint.update(cells)
        for plan in (base, base['yard']):
            if not plan:
                continue
            width, depth, height = plan['size']
            counts = Counter()
            for key, block in plan['choices'].items():
                if block in ('air', 'any'):
                    continue
                counts[block] += sum(row.count(key) for layer in plan['layers'] for row in layer)
                row = ledger.look('item', block)
                assert row and row.change not in {'cut','merge','hide'}, (base['id'],block,row)
                if plan is base:
                    assert (row.act or 0) <= base['act'], (base['id'],block,row)
                ingredients.add(block)
            assert sum(counts.values()) == plan['total']
            for block, n in counts.items():
                assert plan['counts'][block] * (2 if block.endswith('_door') else 1) == n, (base['id'],block)
            if plan is base:
                continue
            optional[base['host']] = plan['name']
            assert 1 <= width <= 49 and width % 2 and 1 <= depth <= 49 and 1 <= height <= 48
            assert plan['total'] <= 2048 and len(counts) >= 5
            assert set(plan['keys']) == set(plan['choices'])
            cells = [(x-width//2,y,z+1) for y,layer in enumerate(plan['layers'])
                     for z,s in enumerate(layer) for x,ch in enumerate(s) if ch != ' ']
            for dx,dz in [(0,-1),(1,0),(0,1),(-1,0)]:
                placed = {(dx*z-dz*x,y,dz*z+dx*x) for x,y,z in cells}
                assert len(placed) == plan['total'] and (dx,0,dz) in placed
                assert all(x*dx+z*dz > 0 for x,_,z in placed)
    assert sum(bool(p['bays']) for p in plans) == 16 and bays == 34
    # A higher energy tier must exceed the previous tier at every shared grade.
    grades = ('brass', 'bronze', 'steel', 'cobalt', 'duratium')
    previous = {}
    blocks = 0
    for name in ('flywheel_bank', 'accumulator_bank', 'optical_reservoir'):
        stack = next(p['bays'] for p in plans if p['id'] == name)
        roles = [bank['role'] for bank in stack]
        central = [grade for grade in grades if grade in roles]
        sides = [role for role in roles if role not in central]
        assert sides == [f'{central[0]}_{i}' for i in range(2, 2 + len(sides))]
        limits = {g: 2 + len(sides) + i for i, g in enumerate(central)}
        assert all(limit > previous.get(grade, 0) for grade, limit in limits.items()), name
        total = sum(b['total'] for b in stack)
        assert total > blocks, name
        # Every extension must touch the base or an earlier extension.
        footprint = {(x-1, y, z-1) for x in range(3) for y in range(2) for z in range(2)}
        for bank in stack:
            a, b, c = bank['start']
            cells = {(a+x,b+y,c+z) for y,layer in enumerate(bank['layers'])
                     for z,row in enumerate(layer) for x,key in enumerate(row) if key != ' '}
            assert any((x+dx,y+dy,z+dz) in footprint for x,y,z in cells
                       for dx,dy,dz in ((1,0,0),(-1,0,0),(0,-1,0),(0,0,1),(0,0,-1))), (name,bank['role'])
            footprint.update(cells)
        previous, blocks = limits, total
    print(f'{bays} repeatable modules, progression and fit checked')
    assert len(set(optional.values())) == len(optional)
    for block in ingredients:
        assert not ledger.no_item(block), block
    forms = gen_form_ponder.OUT
    scenes = read(forms)['scenes']
    assert scenes == gen_form_ponder.build()['scenes']
    for family, slots in internals.PARTS.items():
        scene = scenes["frame_" + family]
        cells = [(tuple(row["at"]), row["id"]) for beat in scene["beats"] for row in beat.get("show", [])]
        for part in slots.values():
            block = "exile_core:" + part["id"]
            assert {block, "exile_core:tuned_" + part["id"]} <= set(scene["components"]), block
            positions = [at for at, name in cells if name == block]
            demos = [beat for beat in scene["beats"] if beat.get("item") == block and "Tune for more" in beat.get("say", "")]
            assert len(demos) == 1 and tuple(demos[0]["focus"]) in positions, block
            assert f"× {len(positions)}." in demos[0]["say"], block
    for key, scene in scenes.items():
        payload = gen_ponder.dump(gen_ponder.template(gen_ponder.size(scene),gen_ponder.blocks(scene)))
        assert gzip.decompress(forms.with_name(key+'.nbt').read_bytes()) == payload, key
    print(f'{len(plans)} layouts, {len(optional)} upgrades in four orientations, '
          f'{len(ingredients)} materials, {len(scenes)} matching frame schematics')


if __name__ == '__main__':
    check()
