#!/usr/bin/env python3
"""Paint the summon models' deliberately small, hard-edged UV palettes."""
from pathlib import Path
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[3] / 'mods/exile-tinkers/src/main/resources/assets/exile_tinkers/textures/entity'

def make(name, base, dark, light, accent):
    im = Image.new('RGBA', (64, 64), base)
    d = ImageDraw.Draw(im)
    # Broad bands supply shaded faces on the model's box UVs; no smoothing or noise.
    for y in range(0, 64, 8):
        d.rectangle((0, y, 63, y + 1), fill=dark)
        d.rectangle((0, y + 2, 63, y + 2), fill=light)
    if name == 'wyrmling':
        d.rectangle((0, 38, 63, 45), fill=dark)
        d.rectangle((2, 40, 61, 44), fill=accent)
        d.rectangle((5, 18, 6, 19), fill=light)
        d.rectangle((12, 18, 13, 19), fill=light)
    else:
        # Painted highlights and dark rims read as polished, pale blue glass beads.
        for x in range(0, 64, 8):
            d.rectangle((x, 0, x + 7, 7), fill=dark)
            d.rectangle((x + 1, 1, x + 6, 6), fill=base)
            d.rectangle((x + 2, 1, x + 4, 2), fill=light)
            d.point((x + 5, 5), fill=accent)
    OUT.mkdir(parents=True, exist_ok=True)
    im.save(OUT / (name + '.png'))

make('wyrmling', '#4d6860', '#293e3c', '#b5c9a2', '#78988a')
make('bead_serpent', '#6fa8ae', '#315e68', '#d7f4e9', '#9ed6d2')
