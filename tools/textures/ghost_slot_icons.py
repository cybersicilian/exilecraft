"""Ghost-slot silhouettes (#277): the empty-slot pictures Exile Core's GhostIcons draws for a slot whose items have no
one picture (a slot that charges whatever holds energy). Drawn by vanilla's own rule for its empty-slot icons
(item/empty_armor_slot_*, item/empty_slot_*): a 16x16 outline drawing, 1 px lines in one flat grey (85, 85, 85),
a few inner lines for detail, no fill and no shading. Ours are original drawings, not traced from vanilla's.

    python3 tools/textures/ghost_slot_icons.py           # write the sprites
    python3 tools/textures/ghost_slot_icons.py --check   # exit 1 if any is stale

They land in Exile Core's GUI sprites (textures/gui/sprites/ghost/<name>.png), named in data by
assets/<ns>/exile_ghosts/*.json as "sprite": "exile_core:ghost/<name>".
"""
from __future__ import annotations

import io
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/gui/sprites/ghost"
LINE = (85, 85, 85, 255)  # vanilla's empty-slot grey

ICONS: dict[str, list[str]] = {
    # A cell standing on end, its terminal cap on top, a bolt across it: anything that holds a charge.
    "chargeable": [
        "................",
        "......++++......",
        "......+..+......",
        "....+++..+++....",
        "....+......+....",
        "....+...++.+....",
        "....+..++..+....",
        "....+.++...+....",
        "....+.++++.+....",
        "....+...++.+....",
        "....+..++..+....",
        "....+.++...+....",
        "....+......+....",
        "....++++++++....",
        "................",
        "................",
    ],
}


def draw(art: list[str]) -> bytes:
    assert len(art) == 16 and all(len(r) == 16 for r in art), "icons are 16x16"
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(art):
        for x, ch in enumerate(row):
            if ch == "+":
                im.putpixel((x, y), LINE)
    buf = io.BytesIO()
    im.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def main(check: bool) -> int:
    stale = []
    for name, art in ICONS.items():
        path = OUT / f"{name}.png"
        want = draw(art)
        if check:
            have = Image.open(path).convert("RGBA").tobytes() if path.exists() else None
            if have != Image.open(io.BytesIO(want)).convert("RGBA").tobytes():
                stale.append(path)
            continue
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(want)
        print("wrote", path.relative_to(ROOT))
    for p in stale:
        print("stale:", p.relative_to(ROOT))
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main("--check" in sys.argv[1:]))
