#!/usr/bin/env python3
"""Tile the Thrummother's hand-pixeled heat bees into the heat-ball shell."""
from pathlib import Path
from PIL import Image

assets = Path(__file__).resolve().parents[2] / 'mods/exile-frontier/src/main/resources/assets/exile_frontier/textures'
frames = [Image.open(assets / f'particle/thrummother/heat_{i}.png').convert('RGBA') for i in range(3)]
image = Image.new('RGBA', (64, 32))
for row in range(4):
    for col in range(8):
        image.alpha_composite(frames[(col + row * 2) % 3], (col * 8, row * 8))
image.save(assets / 'entity/thrum_heat_ball.png')
