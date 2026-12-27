#!/usr/bin/env python3
"""Offline contract model; actual noise-fill parity remains a game test gate."""
from pathlib import Path
import json

root = Path(__file__).resolve().parents[2]
source = (root / 'mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/world/sea/FathomGenerator.java').read_text()
settings = json.loads((root / 'mods/exile-wilderness/src/main/resources/data/exile_wilderness/worldgen/noise_settings/fathom.json').read_text())
assert 'heightOf(super.getBaseColumn(x, z, level, random), type, level)' in source
assert 'type.isOpaque().test(column.getBlock(y))' in source
assert source.count('nearAbyss(new ChunkPos(x >> 4, z >> 4))') == 2
assert settings['default_block']['Name'] == 'minecraft:deepslate'
assert settings['default_fluid']['Name'] == 'minecraft:water'
assert settings['sea_level'] > settings['noise']['min_y'] + settings['noise']['height'] - 1

# Predicates for the six vanilla types on the three states used by the noise fill.
predicates = {'OCEAN_FLOOR_WG': {'rock'}, 'OCEAN_FLOOR': {'rock'},
              'WORLD_SURFACE_WG': {'rock', 'water'}, 'WORLD_SURFACE': {'rock', 'water'},
              'MOTION_BLOCKING': {'rock', 'water'}, 'MOTION_BLOCKING_NO_LEAVES': {'rock', 'water'}}
def height(blocks, minimum, accepted):
    return next((minimum + i + 1 for i in range(len(blocks)-1, -1, -1) if blocks[i] in accepted), minimum)
for minimum, blocks, floor, surface in [
    (-8, ['rock', 'rock', 'air', 'rock', 'air', 'water', 'water', 'air'], -4, -1),
    (-1088, ['air'] * 8, -1088, -1088),
    (-32, ['rock'] * 16, -16, -16),
    (-16, ['air', 'water', 'water', 'air'], -16, -13),
]:
    for name, accepted in predicates.items():
        expected = floor if name.startswith('OCEAN') else surface
        assert height(blocks, minimum, accepted) == expected, (name, blocks)
for x in range(-257, 258):
    assert x >> 4 == x // 16
print('Fathom height source/data and adversarial model: pass (6 heightmaps)')
