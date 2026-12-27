"""Rebuild hand-fed frames from their block patterns and the four existing era sheets.

Run python3 tools/multiblocks/hand_models.py [--check]. Each mechanism occupies
the centre of its frame, with a south-facing plate on the controller.
"""
import argparse
import json

import formed_models as fm

# Bed, frame, moving part, contrast.
SHEETS = {
    'hearth': ('stone_footing', 'timber_frame', 'rope_lashing', 'plank_deck'),
    'mill': ('oak_frame_with_iron_strap', 'riveted_copper_panel', 'iron_strap_grid', 'brass_fitting'),
    'foundry': ('steel_plate', 'cast_iron_panel', 'steel_grille', 'hazard_stripe'),
    'star': ('dark_ceramic', 'white_ceramic_panel', 'crystal_lattice', 'gilt_conduit'),
}


def render(p, res):
    era = fm.era_of(p.data['upgrades']['act'])
    bed, frame, core, trim = SHEETS[era]
    look = fm.Look(p, era)
    fm.cubes(look, 'C', frame, up=trim)
    mode = p.form['mechanism']
    for c in p.cells('B'):
        if c[1] == 0:
            look.body.cube(c, side=bed, up=frame)
        else:
            look.body.px(c, 0, 2, 0, 16, 14, 16, bed)
            look.body.px(c, 1, 0, 1, 15, 16, 15, trim)
    for c in p.cells('S'):
        if mode in ('flue', 'basin'):
            look.body.px(c, 1, 0, 1, 15, 16, 15, frame)
            for y in (1, 13):
                look.body.px(c, 0, y, 0, 16, y+2, 16, trim)
        else:
            look.body.post(c, frame, 9)
            look.body.px(c, 2, 0, 2, 14, 3, 14, trim)
            look.body.px(c, 2, 13, 2, 14, 16, 14, trim)

    # Keep the plate visible. The mechanism sits on the deck behind it.
    x, y, z = p.ctrl
    z -= int(p.d > 1)
    y += 1
    pin = (x + .5, y + .5, z + .5)
    cell = (x, y, z)
    s = look.body
    if mode == 'drum':
        rotor = look.signature('drum', pin, 'x', 'spin')
        for i in (0, 1):
            rotor.px(cell, 1, 2+3*i, 5-3*i, 15, 14-3*i, 11+3*i, core)
        rotor.px(cell, 0, 6, 6, 16, 10, 10, trim)
        for a in (-2, 16):
            s.px(cell, a, 0, 4, a+2, 11, 12, bed)
    elif mode == 'press':
        head = look.signature('ram', pin, 'y', 'slide', 4)
        head.px(cell, 1, 2, 1, 15, 6, 15, core)
        head.px(cell, 6, 6, 6, 10, 20, 10, trim)
        s.px(cell, 0, 13, 0, 16, 16, 16, frame)
    elif mode == 'screen':
        tray = look.signature('sieve', pin, 'x', 'slide', 2)
        for i in range(1, 16, 3):
            tray.px(cell, i, 5, 1, i+1, 6, 15, core)
        for i in (0, 14):
            tray.px(cell, 0, 4, i, 16, 8, i+2, trim)
            s.px(cell, i, 0, 0, i+2, 4, 16, bed)
    elif mode == 'basin':
        stir = look.signature('paddle', pin, 'y', 'spin')
        stir.px(cell, 7, 1, 7, 9, 15, 9, trim)
        stir.px(cell, 2, 2, 7, 14, 6, 9, core)
        for a in (0, 14):
            s.px(cell, a, 0, 0, a+2, 9, 16, frame)
            s.px(cell, 2, 0, a, 14, 9, a+2, frame)
    elif mode == 'flue':
        fan = look.signature('fan', pin, 'z', 'spin')
        fan.px(cell, 2, 7, 8, 14, 9, 10, trim)
        fan.px(cell, 7, 2, 8, 9, 14, 10, core)
        s.px(cell, 0, 0, 0, 16, 16, 7, bed)
    else:
        raise ValueError(mode)
    return fm.build(p, look, res)


def main(check):
    stale = []
    for path in sorted((fm.CORE / 'data/exile_core/exile/multiblocks').glob('*.json')):
        data = json.loads(path.read_text())
        if 'process' not in data.get('form', {}):
            continue
        models, keys = render(fm.Pattern(path.stem, data), fm.CORE)
        if any(data['form'].get(k) != v for k, v in keys.items()):
            data['form'].update(keys)
            models[path] = json.dumps(data, indent=2, ensure_ascii=False) + '\n'
        for target, text in models.items():
            if target.exists() and target.read_text() == text:
                continue
            if check:
                stale.append(target.name)
            else:
                target.write_text(text)
    if stale:
        raise SystemExit(f'Stale hand process models: {stale}')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    main(parser.parse_args().check)
