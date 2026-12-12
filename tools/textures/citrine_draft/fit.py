"""Fit the saved citrine draft to its in-game 16-pixel icon."""
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(ROOT / 'tools/textures'))
from sprite_fit import cells, fit, keyed, ramp

part = next(cells(keyed(HERE / 'draft.png'), 1, 1))
assert part is not None
colors = ramp(['643515', '985016', 'c8791e', 'e3a335', 'f4c958', 'fff09a'])
fit(part, [colors]).save(ROOT / 'mods/exile-core/src/main/resources/assets/exile_core/textures/item/rough_citrine.png')
