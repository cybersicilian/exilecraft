"""Inventory art for effects stored as components on a flask, draught or coating."""
from __future__ import annotations

from functools import lru_cache
from pathlib import Path
import re

import icons

SOURCE = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/java/com/cybersicilian/exile_core/alchemy"


@lru_cache(maxsize=1)
def liquid_palette() -> tuple[int, ...]:
    """Use the same palette as BrewItem.liquid. Fail if its contract changes."""
    code = (SOURCE / "BrewItem.java").read_text(encoding="utf-8")
    match = re.search(r"\bLIQUIDS\s*=\s*\{([^}]+)\}", code)
    if not match or "Math.floorMod(brew.effects().get(0).id().hashCode(), LIQUIDS.length)" not in code:
        raise ValueError("Check BrewItem.liquid before exporting brew icons")
    colors = tuple(int(value, 16) for value in re.findall(r"0x[0-9a-fA-F]{6}\b", match[1]))
    if not colors:
        raise ValueError("Empty brew palette")
    return colors


def liquid(effect: str) -> int:
    """Java String.hashCode is signed. The first effect includes its tier suffix."""
    value = 0
    for unit in effect.encode("ascii"):  # registry paths contain only ASCII
        value = (31 * value + unit) & 0xffffffff
    if value >= 0x80000000:
        value -= 0x100000000
    palette = liquid_palette()
    return palette[value % len(palette)]


def bottle(effect: str, model: dict | None, textures: dict[str, bytes | Path]) -> dict | None:
    """Bake tint index 0 under the untinted vessel. Identical bottles share a file."""
    if not model or not (layers := model.get("l")) or len(layers) < 2:
        return None
    color = liquid(effect)
    key = f"{layers[0]}/{layers[1].partition(':')[2]}/{color:06x}"
    if key not in textures:
        if not all(key in textures for key in layers):
            return None
        source = {k: v if isinstance((v := textures[k]), bytes) else v.read_bytes() for k in layers}
        raw = icons.render({**model, "tints": [color]}, source, {})
        if not raw:
            return None
        textures[key] = raw
    return {"i": key}
