"""Fit the Sinew inventory sprite from its original draft."""
import json
from pathlib import Path

from sprite_fit import cells, fit, keyed, ramp

if __name__ == "__main__":
    here = Path(__file__).resolve().parent
    palette = json.loads((here / "palette.json").read_text())["ramps"]
    draft = keyed(here / "item_drafts/sinew_raw.png")
    sprite = fit(next(cells(draft, 1, 1)), [ramp(palette[k]) for k in ("parchment", "collier_leather")])
    sprite.save(here.parents[1] / "mods/exile-core/src/main/resources/assets/exile_core/textures/item/sinew.png")
