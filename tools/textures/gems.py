#!/usr/bin/env python3
"""Generate mineral-coloured gem icons and a review sheet from gems.json.

GemModels selects the rough or polished model from the lapidary mapping.
"""
import argparse
import colorsys
from crop_mineral_drafts import grades, paint as indexed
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
def cut_for(gem):
    if gem['cut'] in ('cabochon', 'whole'):
        return gem['cut']
    if gem['cut'] != 'facet':
        raise ValueError(f"Unknown cut: {gem['cut']}")
    for choices, cut in ((STEP, 'step'), (ROSE, 'rose'), (BRILLIANT, 'brilliant')):
        if gem['family'] in choices or gem['id'] in choices:
            return cut
    return 'table'

# Each entry is a mineral habit and a polished face from precious_raw, in reading order.
# Cabochons keep a domed polish. The lapidary still chooses rough/cut by catalogue ID.
FACES = {
    "ruby": (7, 19), "padparadscha": (9, 25), "yellow_sapphire": (11, 21),
    "green_sapphire": (8, 27), "sapphire": (1, 28), "indigo_sapphire": (12, 30),
    "violet_sapphire": (16, 22), "white_sapphire": (13, 24), "black_star_sapphire": (10, 31),
    "emerald": (1, 26), "aquamarine": (16, 33), "heliodor": (8, 30), "morganite": (12, 26),
    "red_beryl": (11, 33), "garnet": (2, 32), "spessartine": (9, 35), "tsavorite": (15, 23),
    "demantoid": (5, 29), "moonstone": (3, 36), "sunstone": (15, 31), "labradorite": (17, 31),
    "amazonite": (7, 36), "carnelian": (15, 36), "tigers_eye": (17, 31), "moss_agate": (6, 31),
    "fire_agate": (10, 36), "citrine": (1, 24), "snow_quartz": (16, 31),
    "rutilated_quartz": (4, 29), "amethyst": (8, 27), "chrysoprase": (3, 31),
    "bloodstone": (10, 31), "rock_crystal": (5, 22), "rose_quartz": (15, 31),
    "smoky_quartz": (1, 21), "agate": (6, 36), "jasper": (15, 31), "aventurine": (5, 36),
    "onyx": (17, 36), "opal": (6, 31), "fire_opal": (11, 22), "black_opal": (10, 31),
    "diamond": (7, 19), "lonsdaleite": (12, 27), "moissanite": (8, 23), "cats_eye": (3, 36),
    "alexandrite": (16, 24), "malachite": (9, 36), "turquoise": (10, 31),
    "chrysocolla": (6, 36), "rhodochrosite": (12, 31), "rhodonite": (7, 36),
    "purpurite": (3, 31), "celestine": (13, 21), "selenite": (14, 31),
    "hematite": (9, 36), "pyrite": (2, 20), "obsidian": (11, 31), "moldavite": (4, 24),
    "fulgurite": (14, 31), "pearl": (18, 36), "amber": (15, 31), "jet": (3, 36),
    "ammolite": (9, 31), "topaz": (1, 20), "tourmaline": (14, 33), "zircon": (5, 23),
    "jade": (3, 31), "peridot": (7, 28), "spinel": (2, 29), "kunzite": (13, 26),
    "tanzanite": (1, 30), "iolite": (11, 32), "kyanite": (14, 33), "fluorite": (2, 20),
    "charoite": (17, 31), "autunite": (12, 36), "lapis_lazuli": (15, 31), "painite": (8, 27),
}


def ramp(hex_colour):
    rgb = tuple(c / 255 for c in bytes.fromhex(hex_colour))
    h, s, v = colorsys.rgb_to_hsv(*rgb)
    # Lift dark stones out of the slot. Preserve hue in the body, desaturate the glint.
    levels = (.11 + .1*v, .18 + .28*v, .24 + .46*v, .37 + .55*v, .65 + .34*v, 1)
    factors = (.66, .9, 1, .9, .55, .14)
    return [bytes(round(255*c) for c in colorsys.hsv_to_rgb(h, s*f, level)).hex()
            for level, f in zip(levels, factors)]


def paint(gem, shape):
    ident = gem["id"]
    rough = shape == "rough"
    cell = FACES[ident][0 if rough else 1]
    grid = grades("precious", cell, 16).copy()
    if rough and ident != "pearl":
        # Secondary crystals break up the matrix on otherwise related mineral habits.
        flank = FLAKES.get(ident)
        if flank:
            x, y, rows = flank
            for j, row in enumerate(rows):
                for i, ch in enumerate(row):
                    if ch != ".":
                        grid[y+j, x+i] = int(ch)
    colours = ramp(gem["colour"])
    im = indexed(grid, colours)
    p = ["#" + h for h in colours]
    d = ImageDraw.Draw(im)
    if not rough:
        if "agate" in ident or ident in ("onyx", "malachite", "rhodochrosite", "charoite"):
            d.line([(3,9), (6,7), (9,9), (12,7)], fill=p[4])
            d.line([(4,11), (6,9), (9,11), (11,10)], fill=p[1])
        if "opal" in ident or ident in ("ammolite", "labradorite"):
            d.line((5,8,6,7), "#67d6b8")
            d.line((9,6,10,6), "#f2aa6f")
            d.line((8,11,9,10), "#91b0e6")
        if ident in ("cats_eye", "tigers_eye"):
            d.line((6,3,9,12), fill=p[4], width=2)
            d.line((6,4,9,11), fill=p[5])
        if ident in ("lapis_lazuli", "bloodstone", "aventurine", "sunstone"):
            d.point([(5,9), (8,6), (9,7), (7,11), (11,5)],
                    fill="#bd252a" if ident == "bloodstone" else "#ffcb61")
        if ident == "black_star_sapphire":
            for ray in [(8,3,8,12), (3,8,12,8), (5,5,11,11), (11,5,5,11)]:
                d.line(ray, fill=p[5])
    return im


CHIPS = (
    (0, 10, (".00...", "05400.", "043430", "032210", ".0100.", "..0...")),
    (10, 9, ("...00.", "..0540", ".05430", "043320", "03210.", ".000..")),
    (0, 5, (".00.", "0540", "0430", "0320", ".020", ".00.")),
    (9, 11, ("...00..", "..0540.", "0054320", "0432100", ".0000..")),
    (10, 2, ("...00.", "..0540", ".04320", "04320.", "0320..", ".00...")),
    (1, 11, ("..00.", ".0540", "05420", "03210", ".000.")),
    (11, 6, ("..00.", ".0540", "05430", "04210", "0210.", ".00..")),
)
FLAKES = {name: CHIPS[index] for index, group in enumerate((
    "diamond emerald citrine violet_sapphire rock_crystal fire_agate fluorite amber jade rose_quartz",
    "amethyst bloodstone garnet jasper smoky_quartz labradorite malachite amazonite tanzanite",
    "heliodor charoite celestine spinel zircon moldavite",
    "white_sapphire onyx red_beryl opal jet peridot lapis_lazuli",
    "painite morganite hematite black_opal kyanite rhodonite obsidian sunstone",
    "moissanite topaz sapphire turquoise carnelian kunzite lonsdaleite alexandrite",
    "demantoid rhodochrosite iolite black_star_sapphire purpurite selenite snow_quartz",
)) for name in group.split()}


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
