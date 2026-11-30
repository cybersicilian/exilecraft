#!/usr/bin/env python3
"""Brews in the world: the bottles drawn on a brew shelf or set down on a surface, and the shelf's model.

One 16x16 block texture, `exile_core:block/brew_bottle`, is a UV atlas: each face of each bottle samples a rectangle
of its own size (RECTS), so every bottle face is drawn at the block grid's pixel density. The three vessels match the
item sprites in core_items.py: the round flask with its long neck and cork, the tall draught, the squat coating vial
under its leather stopper. Glass is the `glass` ramp, rimmed on its edges and clear inside (the models render cutout,
so the liquid inside shows through); the liquid is the `tint` greys that BrewItem.tint multiplies by the brew's own
colour (tintindex 0), as the item's liquid layer is; corks are `wood`, stoppers `leather`.

The bottle models are written next to the texture, from the same RECTS, so the UVs always match the atlas. The
shelf model (planks and stripped oak, as the weapon rack is) is written here too.

    python3 tools/textures/brew_bottles.py                    # write the texture and models
    python3 tools/textures/brew_bottles.py --sheet out.png    # plus an 8x review of the atlas
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from pixel_style import N, Canvas  # noqa: E402

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
ASSETS = ROOT / "mods/exile-core/src/main/resources/assets/exile_core"
RAMPS: dict[str, list[str]] = json.loads((HERE / "palette.json").read_text())["ramps"]
# The same liquid greys core_items.py tints; not a material, so kept out of palette.json.
RAMPS = {**RAMPS, "tint": ["7c7c7c", "9c9c9c", "bcbcbc", "dadada", "f4f4f4"]}
TEXTURE = "exile_core:block/brew_bottle"

# name -> (x, y, w, h) on the atlas
RECTS: dict[str, tuple[int, int, int, int]] = {
    "draught_side": (0, 0, 4, 6),     # the coating vial samples its lower four rows
    "flask_side": (4, 0, 6, 5),
    "flask_top": (10, 0, 6, 6),
    "liquid": (0, 6, 6, 6),           # every liquid face samples its top-left corner: the top row is the surface
    "small_top": (6, 6, 4, 4),        # draught and coating shoulders
    "neck_side": (10, 6, 2, 3),
    "cork_top": (12, 6, 3, 3),
    "cork_side": (12, 9, 3, 1),
    "stopper_top": (12, 10, 3, 3),
    "stopper_side": (12, 13, 3, 2),
}


def paint(c: Canvas, name: str, mat: str, shades: np.ndarray) -> None:
    x, y, w, h = RECTS[name]
    for dy in range(h):
        for dx in range(w):
            s = int(shades[dy, dx])
            if s < 0:
                continue
            c.mat[y + dy, x + dx], c.idx[y + dy, x + dx], c.alpha[y + dy, x + dx] = mat, s, 255


def glass_side(w: int, h: int) -> np.ndarray:
    """Clear glass: lit left rim, shaded right rim, a shoulder line on top, the base below, one glint."""
    s = np.full((h, w), -1)
    s[:, 0], s[:, -1] = 3, 1
    s[0, :] = 3
    s[0, 0] = 4
    s[-1, :] = 1
    s[-1, 0] = 2
    s[-1, -1] = 0
    if w >= 4 and h >= 4:
        s[1:3, 1] = 5   # the glint, as on the item sprite's '5' column
    return s


def glass_top(w: int) -> np.ndarray:
    """Looking down at the shoulder: a ring of glass, clear in the middle where the neck rises and the liquid shows."""
    s = np.full((w, w), -1)
    s[0, :], s[:, 0] = 4, 3
    s[-1, :], s[:, -1] = 1, 2
    s[0, 0] = 5
    return s


def liquid() -> np.ndarray:
    """The tint layer: a bright surface row, faces mid, the right edge and bottom darker, a few slow swirls."""
    s = np.full((6, 6), 3)
    s[0, :] = 4
    s[1:, -1] = 2
    s[-1, :] = 2
    s[-1, -1] = 1
    s[2, 1], s[3, 3], s[4, 2] = 2, 4, 2
    return s


def cork(w: int, h: int, top: bool) -> np.ndarray:
    """Wood or leather: lit top-left, the grain running down the side."""
    s = np.full((h, w), 4 if top else 3)
    if top:
        s[0, :], s[:, 0] = 5, 5
        s[-1, -1] = 3
    else:
        s[:, -1] = 2
        s[0, :] = 4
    return s


def atlas() -> Canvas:
    c = Canvas("glass", 0)
    c.alpha[:] = 0
    paint(c, "draught_side", "glass", glass_side(4, 6))
    paint(c, "flask_side", "glass", glass_side(6, 5))
    paint(c, "flask_top", "glass", glass_top(6))
    paint(c, "small_top", "glass", glass_top(4))
    neck = np.array([[4, 2], [4, 2], [3, 1]])
    paint(c, "neck_side", "glass", neck)
    paint(c, "liquid", "tint", liquid())
    paint(c, "cork_top", "wood", cork(3, 3, True))
    paint(c, "cork_side", "wood", cork(3, 1, False))
    paint(c, "stopper_top", "leather", cork(3, 3, True))
    paint(c, "stopper_side", "leather", cork(3, 2, False))
    return c


# ---------------------------------------------------------------- models

SIDES = ("north", "south", "east", "west")


def uv(name: str, w: float, h: float, dy: float = 0) -> list[float]:
    x, y, _, _ = RECTS[name]
    return [x, y + dy, x + w, y + dy + h]


def box(name: str, frm: list[float], to: list[float], side: list[float], top: list[float] | None,
        tint: bool = False, down: bool = False) -> dict:
    faces = {f: {"uv": side, "texture": "#bottle"} for f in SIDES}
    if top is not None:
        faces["up"] = {"uv": top, "texture": "#bottle"}
    if down:
        faces["down"] = {"uv": top or side, "texture": "#bottle"}
    if tint:
        for f in faces.values():
            f["tintindex"] = 0
    return {"name": name, "from": frm, "to": to, "faces": faces}


def bottle(body: tuple[float, float], liquid_h: float, side: str, side_dy: float, top: str,
           neck_h: float, cap: str, cap_w: float, cap_h: float) -> list[dict]:
    """A vessel centred on the block's middle, standing on y=0: body `w` wide and `h` tall, liquid inside, a glass
    neck `neck_h` tall (none when 0) and a cork or stopper `cap_w` wide on top."""
    w, h = body
    lo, hi = 8 - w / 2, 8 + w / 2
    inset = 0.2
    els = [
        box("liquid", [lo + inset, inset, lo + inset], [hi - inset, liquid_h, hi - inset],
            uv("liquid", w - 2 * inset, liquid_h - inset), uv("liquid", w - 2 * inset, w - 2 * inset), tint=True),
        box("glass", [lo, 0, lo], [hi, h, hi], uv(side, w, h, side_dy), uv(top, w, w), down=True),
    ]
    y = h
    if neck_h:
        els.append(box("neck", [7, y, 7], [9, y + neck_h, 9], uv("neck_side", 2, neck_h), None))
        y += neck_h
    c0, c1 = 8 - cap_w / 2, 8 + cap_w / 2
    kind = "stopper" if cap == "stopper" else "cork"
    els.append(box(kind, [c0, y, c0], [c1, y + cap_h, c1], uv(f"{kind}_side", cap_w, min(cap_h, RECTS[f"{kind}_side"][3])),
                   uv(f"{kind}_top", cap_w, cap_w)))
    return els


BOTTLES = {
    "flask": bottle((6, 5), 3.6, "flask_side", 0, "flask_top", 3, "cork", 3, 1),
    "draught": bottle((4, 6), 4.6, "draught_side", 0, "small_top", 2, "cork", 2, 1),
    "coating": bottle((4, 4), 3.0, "draught_side", 2, "small_top", 0, "stopper", 3, 1.5),
}


def bottle_model(elements: list[dict]) -> dict:
    return {"ambientocclusion": False, "textures": {"bottle": TEXTURE, "particle": TEXTURE}, "elements": elements}


def shelf_model() -> dict:
    """Facing north: a back board against the block behind (south), two sides and three boards, 7 deep."""
    def el(name: str, frm: list[int], to: list[int], tex: str) -> dict:
        return {"name": name, "from": frm, "to": to,
                "faces": {f: {"texture": tex} for f in ("north", "south", "east", "west", "up", "down")}}
    return {
        "parent": "minecraft:block/block",
        "textures": {"side": "minecraft:block/stripped_oak_log", "board": "minecraft:block/oak_planks",
                     "particle": "minecraft:block/oak_planks"},
        "elements": [
            el("back", [1, 0, 15], [15, 16, 16], "#board"),
            el("left side", [0, 0, 8], [1, 16, 16], "#side"),
            el("right side", [15, 0, 8], [16, 16, 16], "#side"),
            el("bottom board", [1, 0, 8], [15, 1, 15], "#board"),
            el("middle board", [1, 7, 8], [15, 8, 15], "#board"),
            el("top board", [1, 15, 8], [15, 16, 15], "#board"),
        ],
    }


def write_json(path: Path, data: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n")


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet", type=Path)
    args = ap.parse_args()
    img = atlas().render(RAMPS)
    out = ASSETS / "textures/block/brew_bottle.png"
    img.save(out)
    for name, els in BOTTLES.items():
        write_json(ASSETS / f"models/block/brew_bottle/{name}.json", bottle_model(els))
    write_json(ASSETS / "models/block/brew_shelf.json", shelf_model())
    if args.sheet:
        bg = Image.new("RGBA", (N, N), (60, 52, 44, 255))
        bg.alpha_composite(img)
        bg.resize((N * 16, N * 16), Image.NEAREST).save(args.sheet)
    print(f"{out.relative_to(ROOT)}, {len(BOTTLES)} bottle models and the shelf model")


if __name__ == "__main__":
    main()
