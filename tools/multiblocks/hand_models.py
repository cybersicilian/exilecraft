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


# Insets and wear surfaces, kept on the existing era atlases.
DETAIL = {
    'hearth': ('pegged_corner', 'rawhide_panel'),
    'mill': ('copper_corner', 'banded_hoop'),
    'foundry': ('bolted_flange', 'chequer_plate'),
    'star': ('crystal_inlay', 'gold_filigree'),
}


def render(p, res):
    era = fm.era_of(p.data['upgrades']['act'])
    bed, frame, core, trim = SHEETS[era]
    look = fm.Look(p, era)
    fm.cubes(look, 'C', frame, up=trim)
    mode = p.form['mechanism']
    boss, edge = DETAIL[era]
    x, y, z = p.ctrl
    cell = (x, y + 1, z - int(p.d > 1))
    for c in p.cells('B'):
        if c[1] == 0:
            look.body.cube(c, side=bed, up=frame)
        else:
            look.body.px(c, 0, 2, 0, 16, 14, 16, bed)
            look.body.px(c, 1, 0, 1, 15, 16, 15, trim)
    for c in p.cells('S'):
        if c == cell:  # The central mechanism replaces the upright inside it.
            continue
        if mode in ('flue', 'basin'):
            look.body.px(c, 1, 0, 1, 15, 16, 15, frame)
            for y in (1, 13):
                look.body.px(c, 0, y, 0, 16, y+2, 16, trim)
        else:
            look.body.post(c, frame, 9)
            look.body.px(c, 2, 0, 2, 14, 3, 14, trim)
            look.body.px(c, 2, 13, 2, 14, 16, 14, trim)

    # The crowns of the frames carry the suspended bays. Bridge the inset caps, leaving
    # the work opening and its full stroke clear. The post itself stays inside its cell.
    for (i, j, k), key in p.at.items():
        if j < 2 or key not in ('B', 'S'):
            continue
        for dx, dz in ((1, 0), (0, 1)):
            if (i+dx, j, k+dz) not in p.at:
                continue
            s = look.body
            if dx:
                s.px((i,j,k), 11, 5, 6, 21, 10, 10, frame)
                s.px((i,j,k), 15, 4.5, 5.5, 17, 10.5, 10.5, edge)
            else:
                s.px((i,j,k), 6, 5, 11, 10, 10, 21, frame)
                s.px((i,j,k), 5.5, 4.5, 15, 10.5, 10.5, 17, edge)

    # Keep the plate visible. The mechanism sits on the deck behind it.
    pin = tuple(v + .5 for v in cell)
    s = look.body
    if mode == 'drum':
        rotor = look.signature('drum', pin, 'x', 'spin')
        for i in (0, 1):
            rotor.px(cell, 1, 2+3*i, 5-3*i, 15, 14-3*i, 11+3*i, core)
        rotor.px(cell, 0, 6, 6, 16, 10, 10, trim)
        # Two bands carry staggered teeth. Leave a gap under the moving drum.
        for a in (2, 12):
            rotor.px(cell, a, 1.5, 5, a+2, 14.5, 11, edge)
            rotor.px(cell, a, 5, 1.5, a+2, 11, 14.5, edge)
        for i in range(3):
            a = 4.5 + 2.5*i
            rotor.px(cell, a, 13.9, 6+i, a+1.5, 15, 8+i, trim)
        for a in (-2, 16):
            s.px(cell, a, 0, 4, a+2, 11, 12, bed)
            s.px(cell, a-.25, 5, 5, a+2.25, 11.5, 11, boss)
    elif mode == 'press':
        head = look.signature('ram', pin, 'y', 'slide', 4)
        head.px(cell, 1, 2, 1, 15, 6, 15, core)
        head.px(cell, 6, 6, 6, 10, 20, 10, trim)
        head.px(cell, 2, 1.5, 2, 14, 2, 14, edge)
        head.px(cell, 4, 6, 4, 12, 7.5, 12, boss)
        head.px(cell, 4, 3, 15, 12, 5, 15.5, trim)
        s.px(cell, -1.5, 13, 0, 17.5, 16, 16, frame)
        s.px(cell, 4, 12, 4, 12, 13, 12, trim)
        s.px(cell, 2, 0, 2, 14, 1, 14, bed)
        for a in (-1.5, 15.5):
            for b in (0, 14):
                s.px(cell, a, 0, b, a+2, 13, b+2, edge)
                s.px(cell, a-.25, 10, b, a+2.25, 12.5, b+2, boss)
    elif mode == 'screen':
        tray = look.signature('sieve', pin, 'x', 'slide', 2)
        for i in range(1, 16, 3):
            tray.px(cell, i, 5, 1, i+1, 6, 15, core)
        for i in (4, 8, 12):
            tray.px(cell, 1, 6, i, 15, 6.65, i+1, edge)
        for i in (0, 14):
            tray.px(cell, 0, 4, i, 16, 8, i+2, trim)
            s.px(cell, i, 0, 0, i+2, 4, 16, bed)
            tray.px(cell, i, 6, 2, i+2, 8, 14, trim)
            for a in (1, 12):
                tray.px(cell, a, 8, i, a+3, 9, i+2, boss)
        s.px(cell, 2, 0, 1, 14, 1.5, 15, frame)
    elif mode == 'basin':
        stir = look.signature('paddle', pin, 'y', 'spin')
        stir.px(cell, 7, 1, 7, 9, 15, 9, trim)
        stir.px(cell, 2.5, 2, 7, 13.5, 6, 9, core)
        stir.px(cell, 6, 10, 6, 10, 12, 10, boss)
        # An off-centre grip keeps the rotation readable above the lip.
        stir.px(cell, 6, 13, 6.5, 13, 14.5, 9.5, edge)
        stir.px(cell, 11, 14.5, 7, 13, 16, 9, boss)
        stir.px(cell, 3, 4, 9, 5, 7, 10, edge)
        stir.px(cell, 11, 4, 6, 13, 7, 7, edge)
        s.px(cell, 6, 0, 6, 10, 1, 10, boss)
        for a in (0, 14):
            s.px(cell, a, 0, 0, a+2, 9, 16, frame)
            s.px(cell, 2, 0, a, 14, 9, a+2, frame)
            s.px(cell, a, 9, 0, a+2, 10, 16, edge)
            s.px(cell, 2, 9, a, 14, 10, a+2, edge)
    elif mode == 'flue':
        fan = look.signature('fan', pin, 'z', 'spin')
        fan.px(cell, 2, 7, 8, 14, 9, 10, trim)
        fan.px(cell, 7, 2, 8, 9, 14, 10, core)
        # Swept blade tips and a front bearing. The corners stay outside the rotor radius.
        for a, b in ((2, 9), (9, 11), (11, 4), (4, 2)):
            fan.px(cell, a, b, 8.25, a+3, b+3, 9.75, edge)
        fan.px(cell, 6, 6, 7, 10, 10, 11, boss)
        fan.px(cell, 7, 7, 11, 9, 9, 12, trim)
        s.px(cell, 0, 0, 0, 16, 16, 7, bed)
        for a in (0, 14):
            for b in (0, 14):
                s.px(cell, a, b, 7, a+2, b+2, 10, trim)
            s.px(cell, a, 2, 7, a+2, 14, 8, frame)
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
