#!/usr/bin/env python3
"""Generate mineral-coloured gem icons and a review sheet from gems.json.

The standalone models are staging assets: Apotheosis selects gems through its own
renderer, and #683 must provide a cut property before they can be selected in game.
"""
import argparse
import colorsys
import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / 'mods/exile-tinkers/src/main/resources/assets/apotheosis'
CATALOG = ROOT / 'docs/progression/gems.json'
SHEET = ROOT / 'docs/art/gems-contact-sheet.png'

# Faceting is an art choice; the catalogue currently says only "facet".
STEP = {'beryl', 'tourmaline', 'kunzite', 'tanzanite', 'kyanite'}
ROSE = {'garnet', 'spinel', 'pyrite'}
BRILLIANT = {'carbon', 'diamond', 'moissanite', 'lonsdaleite', 'zircon'}
SHAPES = {
    'rough': [(3, 11), (3, 6), (6, 3), (9, 2), (12, 5), (13, 10), (10, 13), (6, 13)],
    'cabochon': [(3, 10), (3, 7), (5, 4), (7, 3), (9, 3), (11, 4), (13, 7), (13, 10), (11, 12), (5, 12)],
    'whole': [(4, 5), (6, 3), (10, 3), (12, 5), (13, 8), (12, 11), (10, 13), (6, 13), (4, 11), (3, 8)],
    'table': [(3, 6), (6, 3), (10, 3), (13, 6), (13, 10), (10, 13), (6, 13), (3, 10)],
    'step': [(3, 5), (5, 3), (11, 3), (13, 5), (13, 11), (11, 13), (5, 13), (3, 11)],
    'rose': [(8, 2), (12, 5), (14, 8), (12, 11), (8, 14), (4, 11), (2, 8), (4, 5)],
    'brilliant': [(8, 2), (12, 4), (14, 8), (12, 12), (8, 14), (4, 12), (2, 8), (4, 4)],
}

def cut_for(gem):
    if gem['cut'] in ('cabochon', 'whole'):
        return gem['cut']
    if gem['cut'] != 'facet':
        raise ValueError(f"Unknown cut: {gem['cut']}")
    for choices, cut in ((STEP, 'step'), (ROSE, 'rose'), (BRILLIANT, 'brilliant')):
        if gem['family'] in choices or gem['id'] in choices:
            return cut
    return 'table'

def ramp(hex_colour):
    rgb = tuple(int(hex_colour[i:i+2], 16) / 255 for i in (0, 2, 4))
    h, s, v = colorsys.rgb_to_hsv(*rgb)
    return [tuple(round(c * 255) for c in colorsys.hsv_to_rgb(h, s * sat, min(1, v * scale + add))) + (255,)
            for sat, scale, add in ((1, .30, .02), (1, .55, .03), (1, .78, .04), (.9, 1, .04), (.65, 1, .19), (.35, 1, .35))]

def paint(gem, shape):
    p = ramp(gem['colour'])
    im = Image.new('RGBA', (16, 16))
    d = ImageDraw.Draw(im)
    d.polygon(SHAPES[shape], fill=p[0])
    # Inset masks leave a closed dark rim, with top-left lighting.
    mask = Image.new('1', (16, 16)); m = ImageDraw.Draw(mask)
    m.polygon(SHAPES[shape], fill=1)
    pixels = im.load(); inside = mask.load()
    for y in range(1, 15):
        for x in range(1, 15):
            if inside[x,y] and all(inside[x+dx,y+dy] for dx,dy in ((-1,0),(1,0),(0,-1),(0,1))):
                pixels[x,y] = p[3 if x+y < 14 else 2]
    if shape == 'rough':
        d.line([(5, 6), (8, 4), (7, 10), (5, 11)], fill=p[4], width=1)
        d.line([(8, 4), (11, 7), (10, 11)], fill=p[1], width=1)
    elif shape in ('cabochon', 'whole'):
        d.line([(5, 7), (6, 5), (9, 5)], fill=p[4], width=1)
        d.line([(5, 9), (5, 7)], fill=p[4], width=1)
        d.line([(7, 11), (10, 11), (11, 10)], fill=p[1], width=1)
    else:
        d.polygon([(5,6), (7,4), (10,4), (12,6), (11,9), (8,11), (5,9)], fill=p[3])
        d.line([(4,6), (7,7), (8,11), (5,12)], fill=p[1], width=1)
        d.line([(7,4), (7,7), (11,6), (12,5)], fill=p[4], width=1)
        if shape == 'step':
            d.rectangle((6, 6, 10, 9), outline=p[4])
        elif shape in ('rose', 'brilliant'):
            d.line([(8,3), (8,7), (12,10)], fill=p[4])
            d.line([(4,10), (8,7), (8,13)], fill=p[1])
    ident = gem['id']
    if shape != 'rough':
        if 'agate' in ident or ident == 'onyx':
            d.line([(4,9), (6,8), (9,9), (12,8)], fill=p[4], width=1)
            d.line([(5,11), (7,10), (10,11), (11,10)], fill=p[1], width=1)
        if 'opal' in ident or ident == 'ammolite':
            # Complementary mineral flashes, not a smooth rainbow gradient.
            d.point((6,8), fill=(103, 214, 184, 255)); d.point((9,6), fill=(242, 170, 111, 255)); d.point((10,10), fill=(145, 176, 230, 255))
        if ident in ('cats_eye', 'tigers_eye'):
            d.line([(7,5), (8,7), (8,10), (9,11)], fill=p[5], width=1)
        if ident == 'black_star_sapphire':
            d.line([(8,5), (8,11)], fill=p[5]); d.line([(5,8), (11,8)], fill=p[5]); d.line([(6,6), (10,10)], fill=p[4]); d.line([(10,6), (6,10)], fill=p[4])
    return im

def main():
    parser = argparse.ArgumentParser(); parser.add_argument('--check', action='store_true'); args = parser.parse_args()
    gems = json.loads(CATALOG.read_text())['gems']
    if len(gems) != 79 or len({g['id'] for g in gems}) != len(gems):
        raise ValueError('Expected 79 uniquely identified gems')
    sheet = Image.new('RGB', (800, ((len(gems)+3)//4)*48 + 24), '#292b30'); draw = ImageDraw.Draw(sheet)
    draw.text((8, 5), 'Rough / cut    (native 16 px)', fill='white')
    stale = []
    import io
    def write(path, data):
        if args.check:
            if not path.exists() or path.read_bytes() != data: stale.append(str(path.relative_to(ROOT)))
        else:
            path.parent.mkdir(parents=True, exist_ok=True); path.write_bytes(data)
    def png(im):
        out = io.BytesIO(); im.save(out, format='PNG'); return out.getvalue()
    for index, gem in enumerate(gems):
        x = (index % 4)*200; y = 24 + (index//4)*48
        for n, shape in enumerate(('rough', cut_for(gem))):
            im = paint(gem, shape); name = f"{gem['id']}_{'rough' if n == 0 else 'cut'}"
            write(ASSETS / 'textures/items/gems' / f'{name}.png', png(im))
            model = {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'apotheosis:items/gems/{name}'}}
            write(ASSETS / 'models/item/gems' / f'{name}.json', (json.dumps(model, indent=2)+'\n').encode())
            sheet.paste(im, (x+4+n*19, y+2), im)
        draw.text((x+43, y+3), gem['name'][:23], fill='white')
        draw.text((x+43, y+17), cut_for(gem), fill='#b8bbc2')
    write(SHEET, png(sheet))
    if stale:
        print('Stale or missing outputs:', *stale, sep='\n'); raise SystemExit(1)
    print(f"{'Checked' if args.check else 'Generated'} {len(gems)} gem pairs, models and contact sheet")

if __name__ == '__main__': main()
