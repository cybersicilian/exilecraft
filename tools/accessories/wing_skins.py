#!/usr/bin/env python3
"""Worn skins for the eight wings: each pair's own art on vanilla's elytra sheet (64x32), so Exile Core's
`gadget/client/WornGadgets` can draw it on the wearer with the elytra's model and motion.

    uv run --with pillow --with numpy python tools/accessories/wing_skins.py [--check] [--sheet OUT.png]

A skin is fitted by rule from the same draft as the item icon (tools/textures/item_drafts/gadgets_01_raw.png): the
left wing of the drawn pair, its root to the right, is reduced to the wing box's 10x20 face and every pixel takes the
nearest shade of the icon's ramps (item_drafts/sheets.json). The elytra's wing is one box at texOffs(22, 0): its back
face is at (36, 2) with the wearer's spine on the right, its front face at (24, 2) mirrored. The right wing is the
model's mirror of the left, so one drawing serves both.
"""
from __future__ import annotations

import io
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/textures"))
from sprite_fit import cells, keyed, lab, ramp  # noqa: E402

DRAFTS = ROOT / "tools/textures/item_drafts"
OUT = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/entity/wings"
RAMPS = json.loads((ROOT / "tools/textures/palette.json").read_text())["ramps"]
W, H = 10, 20  # the wing box's face
BACK, FRONT = (36, 2), (24, 2)


def wing(part: np.ndarray, shades: np.ndarray) -> np.ndarray:
    """One wing on the 10x20 face, RGBA: the drawn pair's left half, trimmed, each cell the nearest ramp shade."""
    half = part[:, :part.shape[1] // 2]
    ys, xs = np.flatnonzero(half[..., 3].sum(1) > 0), np.flatnonzero(half[..., 3].sum(0) > 0)
    half = half[ys[0]:ys[-1] + 1, xs[0]:xs[-1] + 1]
    big = Image.fromarray(half.clip(0, 255).astype(np.uint8), "RGBA")
    small = np.asarray(big.resize((W * 4, H * 4), Image.NEAREST), float).reshape(H, 4, W, 4, 4)
    out = np.zeros((H, W, 4), np.uint8)
    pal = lab(shades)
    for y in range(H):
        for x in range(W):
            px = small[y, :, x].reshape(-1, 4)
            ink = px[px[:, 3] > 127]
            if len(ink) * 2 < len(px):
                continue
            colour = np.median(ink[:, :3], 0)
            out[y, x, :3] = shades[np.argmin(((pal - lab(colour)) ** 2).sum(1))]
            out[y, x, 3] = 255
    return out


def skins() -> dict[str, Image.Image]:
    spec = json.loads((DRAFTS / "sheets.json").read_text())["gadgets_01"]
    parts = cells(keyed(DRAFTS / "gadgets_01_raw.png"), *spec["grid"])
    out: dict[str, Image.Image] = {}
    for cell, part in zip(spec["cells"], parts):
        (name, ramps), = cell.items()
        pid = name.split("/")[-1]
        if not pid.endswith(("_wings", "_pinions")):
            continue
        face = wing(part, np.concatenate([ramp(RAMPS[r]) for r in ramps]))
        sheet = np.zeros((32, 64, 4), np.uint8)
        sheet[BACK[1]:BACK[1] + H, BACK[0]:BACK[0] + W] = face
        sheet[FRONT[1]:FRONT[1] + H, FRONT[0]:FRONT[0] + W] = face[:, ::-1]
        out[pid] = Image.fromarray(sheet, "RGBA")
    return out


def data(im: Image.Image) -> bytes:
    buf = io.BytesIO()
    im.save(buf, "PNG")
    return buf.getvalue()


def main() -> int:
    args = sys.argv[1:]
    made = skins()
    if "--sheet" in args:
        im = Image.new("RGBA", (len(made) * 96 + 8, 176), (58, 62, 70, 255))
        for i, skin in enumerate(made.values()):
            one = skin.crop((BACK[0], BACK[1], BACK[0] + W, BACK[1] + H))
            pair = Image.new("RGBA", (W * 2, H))
            pair.paste(one, (0, 0))
            pair.paste(one.transpose(Image.FLIP_LEFT_RIGHT), (W, 0))
            im.alpha_composite(pair.resize((W * 8, H * 8), Image.NEAREST), (8 + i * 96, 8))
        im.save(args[args.index("--sheet") + 1])
        return 0
    stale = [pid for pid, im in made.items() if not (OUT / f"{pid}.png").exists() or (OUT / f"{pid}.png").read_bytes() != data(im)]
    if "--check" in args:
        print("OK: wing skins up to date." if not stale else "stale: " + ", ".join(stale))
        return 1 if stale else 0
    OUT.mkdir(parents=True, exist_ok=True)
    for pid in stale:
        (OUT / f"{pid}.png").write_bytes(data(made[pid]))
    print(f"Wrote {len(stale)} of {len(made)} wing skins.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
