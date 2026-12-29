"""Model the #3807 furnishings. Use pack wicker, glazed copper and vanilla timber at block scale."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
FACING = dict(north=0, east=90, south=180, west=270)
TEX = dict(oak='oak_planks', dark='dark_oak_planks', leg='stripped_spruce_log',
           cord='hay_block_side', straw='hay_block_top', wool='red_wool', trim='white_wool',
           rim='terracotta', peg='stripped_oak_log_top', metal='copper_block', glass='glass',
           water='light_blue_stained_glass', basket='exile_core:block/basket_side',
           panel='exile_core:block/wattle_door_bottom', porcelain='smooth_stone')


def write(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + '\n')


def build(name, facing=False, levels=1, leaf=False):
    ns = 'exile_wilderness' if name in ('lashed_stool', 'upholstered_chair') else 'exile_core'
    assets = ROOT / 'mods' / ns.replace('_', '-') / 'src/main/resources/assets' / ns
    variants = {}
    for state in range(levels):
        base = name if not state else f'{name}_{state}'
        model = f'{ns}:block/{base}'
        for direction, angle in (FACING.items() if facing else [(None, 0)]):
            fields = []
            if facing:
                fields.append(f'facing={direction}')
            if leaf:
                fields.append('open=' + ('true' if state else 'false'))
            elif levels > 1:
                fields.append(f'level={state}')
            variants[','.join(fields)] = dict(model=model, y=angle)
        elements = []
        textures = {'particle': 'minecraft:block/oak_planks'}

        def box(t, x, y, z, u, v, w):
            assert 0 <= x < u <= 16 and 0 <= y < v <= 16 and 0 <= z < w <= 16
            textures[t] = TEX[t] if ':' in TEX[t] else 'minecraft:block/' + TEX[t]
            faces = {side: dict(texture='#' + t) for side in [*FACING, 'up', 'down']}
            elements.append({'from': [x, y, z], 'to': [u, v, w], 'faces': faces})

        def legs(height, back=0):
            for x in (2, 12):
                for z in (2, 12):
                    box('leg', x, 0, z, x+2, height, z+2)
                    if z == 12 and back:
                        box('leg', x, height+2, z, x+2, back, z+2)
                    box('peg', x+.5, height-1.5, z-.1, x+1.5, height-.5, z)

        if leaf:
            def slat(t, x, y, u, v, front=6.5, rear=9.5):
                if state:
                    box(t, front-6, y, x, rear-6, v, u)
                else:
                    box(t, x, y, front, u, v, rear)
            for x in (0, 14):
                slat('leg', x, 0, x+2, 16)
            for y in (0, 14):
                slat('oak', 2, y, 14, y+2)
            if name == 'casement_window':
                slat('glass', 2, 2, 14, 14, 7.5, 8.5)
                slat('dark', 7.5, 2, 8.5, 14, 7, 9)
                slat('dark', 2, 7.5, 14, 8.5, 7.1, 8.9)
                slat('metal', 13, 6, 15, 8, 6, 6.5)
            else:
                slat('panel', 2, 2, 14, 14, 7, 9)
            for y in (2, 12):
                slat('cord', 0, y, 3, y+1, 6, 6.5)
        elif name in ('lashed_stool', 'upholstered_chair'):
            chair = name == 'upholstered_chair'
            legs(7, 16 if chair else 0)
            box('wool' if chair else 'basket', 2, 7, 2, 14, 9, 14)
            if chair:
                box('dark', 4, 14, 12, 12, 16, 14)
                box('wool', 4, 10, 12.5, 12, 14, 13.5)
                box('trim', 2, 7, 1.9, 14, 7.5, 2)
            else:
                for x in (3, 11):
                    box('cord', x, 6, 1.8, x+2, 9.1, 14.2)
        elif name in ('low_table', 'refectory_table'):
            high = name == 'refectory_table'
            y = 14 if high else 7
            legs(y)
            box('leg', 4, 2, 7, 12, 4, 9)
            for x in (2, 12):
                box('leg', x, 2, 4, x+2, 4, 12)
            box('dark' if high else 'oak', 0, y, 0, 16, 15.9 if high else y+2, 16)
            if high:
                box('oak', 1, 3, 1, 15, 4, 15)
                box('wool', 5, 15.9, 0, 11, 16, 16)
                for x in (2, 12):
                    box('metal', x, 13, 1.9, x+2, 14, 2)
        elif name in ('washstand', 'plumbed_basin'):
            fitted = name == 'plumbed_basin'
            legs(8)
            box('dark' if fitted else 'oak', 1, 8, 1, 15, 10, 15)
            bowl = 'porcelain' if fitted else 'rim'
            box(bowl, 3, 10, 3, 13, 11, 13)
            for a in (2, 12):
                box(bowl, a, 11, 2, a+2, 14, 14)
                box(bowl, 4, 11, a, 12, 14, a+2)
            if state:
                box('water', 4, 11, 4, 12, 11 + state*.85, 12)
            if fitted:
                box('metal', 7, 0, 7, 9, 8, 9)
                box('metal', 7, 10, 14, 9, 16, 16)
                box('metal', 7, 15, 10, 9, 16, 14)
        elif name.endswith('_mat'):
            bound = name == 'drying_mat'
            box('wool' if bound else 'straw', 1, 0, 0, 15, 1, 16)
            for x in (0, 15):
                box('dark' if bound else 'cord', x, 0, 0, x+1, 1, 16)
            for z in ((1, 3, 12, 14) if bound else (2, 13)):
                box('trim' if bound else 'basket', 1, 1, z, 15, 1.08, z+1)
        elif name == 'pantry_cupboard':
            box('dark', 0, 0, 14, 16, 16, 16)
            for x in (0, 15):
                box('leg', x, 0, 1, x+1, 16, 14)
            for y in (0, 5, 10, 15):
                box('oak', 1, y, 1, 15, y+1, 14)
            for y in (1, 6, 11):
                box('dark', 1, y, 1, 15, y+.5, 2)
        else:
            net = name == 'fodder_net'
            box('leg', 2, 13, 12, 14, 15, 16)
            for x in (2, 13):
                box('cord', x, 4, 10, x+1, 14, 12)
            box('basket', 1, 3, 2, 15, 5, 13)
            for x in (1, 14):
                box('basket', x, 5, 2, x+1, 9, 13)
            box('basket', 2, 5, 12, 14, 9, 13)
            for x in range(2, 14, 3 if net else 1):
                box('cord' if net else 'basket', x, 5, 2, x+1, 9, 3)
            box('leg', 1, 9, 2, 15, 10, 3)
        obj = dict(parent='minecraft:block/block', textures=textures, elements=elements)
        if name == 'casement_window':
            obj['render_type'] = 'minecraft:cutout'
        write(assets / f'models/block/{base}.json', obj)
    write(assets / f'blockstates/{name}.json', dict(variants=variants))
    write(assets / f'models/item/{name}.json', dict(parent=f'{ns}:block/{name}'))


if __name__ == '__main__':
    for piece in ('lashed_stool', 'upholstered_chair', 'low_table', 'refectory_table',
                  'pantry_basket', 'pantry_cupboard', 'fodder_net'):
        build(piece, True)
    for piece in ('straw_mat', 'drying_mat'):
        build(piece)
    for piece in ('washstand', 'plumbed_basin'):
        build(piece, levels=4)
    for piece in ('wattle_window', 'casement_window'):
        build(piece, True, 2, True)
