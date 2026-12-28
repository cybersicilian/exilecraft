"""Fit the pack crops and MA's four tinted elements. Run alongside item_icon_models.py."""
import argparse
import io
import json

import numpy as np

from crop_mineral_drafts import grades, paint
from item_icon_models import RES, CROPS, ELEMENTS
from mystical_grist import SPILLS
from sprite_fit import rimmed

# Both sheets are in this order. The rest use motifs from the earlier harvest.
SHEET = """
mercury titanium cursed_metal tungsten cast_iron nethersteel
shadow_steel enderite arsenic lithium cinderite cinderslime
andesite_alloy salt verdigris_alloy bellbronze scarlet_neodymium azure_neodymium
cloggrum froststeel utherium regalium rogdorium scorchsteel
forgotten_metal zanite ambrosium golden_amber icestone jade
gravitite echo_shard adamant energite chromatic_compound refined_radiance
""".split()
# Kernel, mineral specimen, bank of grains.
EXTRA = {
    'starsteel': (20, 33, 5), 'duratium': (19, 34, 4), 'prometheum': (22, 32, 6),
    'air': (23, 30, 3), 'earth': (5, 19, 2), 'water': (14, 36, 1), 'fire': (17, 32, 4),
}
LEAF = '1c341f 305426 507831 77a337 a3cd53 e1f78d'.split()
NEUTRAL = '393939 707070 a2a2a2 c5c5c5 e5e5e5 ffffff'.split()


def facets(colour):
    """Keep the flower hue, with cool shadows and a near-white glint even on dark metals."""
    rgb = np.array(list(bytes.fromhex(colour.lstrip("#"))), float)
    body = rgb * np.clip(176 / rgb.max(), 0.83, 2.1)
    sky = np.array([188, 212, 255])
    values = (body * .19 + [14, 10, 19], body * .43 + [8, 6, 15], body * .74 + [3, 2, 6],
              body, body * .55 + sky * .5, body * .24 + [187, 190, 189])
    return [bytes(np.clip(v, 0, 255).astype('uint8')).hex() for v in values]


def pair(name):
    if name in EXTRA:
        seed, mineral, spill = EXTRA[name]
        return grades('kernels', seed, 16), grades('grist', mineral, 16), spill
    cell = SHEET.index(name) + 1
    seed = grades('arcane_kernels', cell, 16).copy()
    grist = grades('arcane_grist', cell, 16).copy()
    if name == 'arsenic':
        seed[1, 6:8] = [11, 10]
        seed[7:10, 2:5] = [[0, 0, 0], [5, 5, 4], [4, 4, 3]]
    if name == 'scorchsteel':
        grist[2, 8] = 5
        grist[6:9, 2:5] = [[5, 5, 4], [5, 4, 3], [0, 3, 3]]
    return seed, grist, cell % len(SPILLS)


# Seeds whose silhouettes echo their specimens carry a leaf on the opposite side.
SHOOTS = {
    "mercury": (0, 4), "cursed_metal": (5, 0), "shadow_steel": (6, 0),
    "enderite": (4, 0), "cinderite": (0, 4), "cinderslime": (0, 1),
    "andesite_alloy": (7, 0), "froststeel": (0, 2), "scorchsteel": (0, 6),
    "ambrosium": (0, 2), "icestone": (0, 6), "echo_shard": (3, 5),
    "adamant": (0, 3), "energite": (0, 1), "refined_radiance": (0, 2), "starsteel": (0, 3),
}


def shoot(name, seed):
    if name not in SHOOTS:
        return seed
    seed = seed.copy()
    x, y = SHOOTS[name]
    for dy, row in enumerate(("0000", "0ba90", "098870", ".00770", "....0")):
        for dx, ch in enumerate(row):
            if ch != ".":
                seed[y+dy, x+dx] = int(ch, 16)
    return seed


def banked(sample, spill):
    grid = sample.copy()
    grid[12:] = -1
    for y, row in enumerate(SPILLS[spill], 10):
        for x, ch in enumerate(row):
            if ch != '.':
                grid[y, x] = int(ch)
    shades = np.maximum(grid, 0)
    rimmed(np.where(grid >= 0, 0, -1), shades)
    return np.where(grid < 0, -1, shades)


def icons(crops):
    colours = {c['name']: facets(c['color']) for c in crops}
    colours.update(dict.fromkeys(ELEMENTS, NEUTRAL))
    if set(colours) != set(SHEET) | EXTRA.keys():
        raise ValueError('Update the named crop drawings to match mystical_crops.json')
    for name, shades in colours.items():
        seed, mineral, spill = pair(name)
        leaves = NEUTRAL if name in ELEMENTS else LEAF
        yield f'seeds/{name}_seeds.png', paint(shoot(name, seed), shades + leaves)
        yield f'essence/{name}_essence.png', paint(banked(mineral, spill), shades)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    for name, image in icons(json.loads((RES / CROPS).read_bytes())['crops']):
        path = RES / 'assets/mysticalagriculture/textures/item' / name
        out = io.BytesIO()
        image.save(out, 'PNG', optimize=True)
        if not path.exists() or path.read_bytes() != out.getvalue():
            if args.check:
                raise SystemExit(f'Stale crop icon {path}')
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(out.getvalue())


if __name__ == '__main__':
    main()
