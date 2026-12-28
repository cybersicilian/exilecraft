"""Cross-check the portable guide against progression, renderer assets and Ponder."""
import gzip
import sys
from collections import Counter

from build_book import ROOT, book, read

sys.path[:0] = [str(ROOT/'tools/advancements'), str(ROOT/'tools/diegetics')]
from ids import Ids
import gen_form_ponder
import gen_ponder


def check():
    ledger = Ids.load()
    plans = book()
    optional = {}
    ingredients = set()
    for base in plans:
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
    assert len(set(optional.values())) == len(optional)
    for block in ingredients:
        assert not ledger.no_item(block), block
    forms = gen_form_ponder.OUT
    scenes = read(forms)['scenes']
    assert scenes == gen_form_ponder.build()['scenes']
    for key, scene in scenes.items():
        payload = gen_ponder.dump(gen_ponder.template(gen_ponder.size(scene),gen_ponder.blocks(scene)))
        assert gzip.decompress(forms.with_name(key+'.nbt').read_bytes()) == payload, key
    print(f'{len(plans)} layouts, {len(optional)} upgrades in four orientations, '
          f'{len(ingredients)} materials, {len(scenes)} matching frame schematics')


if __name__ == '__main__':
    check()
