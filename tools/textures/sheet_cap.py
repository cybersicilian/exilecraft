#!/usr/bin/env python3
"""Cap an entity sheet at 1024 texels a side (Ian, 2026-12-11, #2725: boss skins at 1024).

A boss is painted at two texels a model pixel (``geo_paint.py --density 2``), so a large boss's sheet came out
2048 x 2048: 16 MB on the GPU, 48 MB with its glowmask and cracks layers. GeckoLib divides UVs by the model's own
``texture_width``/``texture_height`` (model pixels), so the PNG can be any multiple of that and the model is unchanged.
A sheet over the cap is halved until it fits:

- skins, glowmasks, heat sheets and variants: each 2 x 2 block averaged with premultiplied alpha (no dark fringes);
- damage maps (``*_cracks.png``, ``geo_cracks.py``): each block keeps its one texel with the highest alpha, the first
  to show, exactly, since alpha is the damage threshold and the colour's low bits are flags (glow, wet, no glint).

    python3 tools/textures/sheet_cap.py PNG...          # report which are over the cap
    python3 tools/textures/sheet_cap.py --write PNG...  # halve them in place
"""
from __future__ import annotations

import argparse
import sys

import numpy as np
from PIL import Image

CAP = 1024


def _blocks(a: np.ndarray) -> np.ndarray:
    h, w = a.shape[:2]
    return a[: h - h % 2, : w - w % 2].reshape(h // 2, 2, w // 2, 2, a.shape[2]).transpose(0, 2, 1, 3, 4) \
        .reshape(h // 2, w // 2, 4, a.shape[2])


def halve_colour(a: np.ndarray) -> np.ndarray:
    """2 x 2 premultiplied-alpha average of an RGBA uint8 array."""
    f = _blocks(a.astype(np.float64) / 255.0)
    alpha = f[..., 3:4]
    rgb = (f[..., :3] * alpha).sum(2)
    al = alpha.sum(2)
    out_rgb = np.where(al > 0, rgb / np.maximum(al, 1e-9), 0.0)
    out = np.concatenate([out_rgb, al / 4.0], axis=2)
    return np.clip(np.rint(out * 255.0), 0, 255).astype(np.uint8)


def halve_damage(a: np.ndarray) -> np.ndarray:
    """2 x 2 blocks keep their highest-alpha texel unchanged (ties: the first in reading order)."""
    b = _blocks(a)
    pick = b[..., 3].argmax(axis=2)
    return np.take_along_axis(b, pick[..., None, None], axis=2)[:, :, 0, :]


def cap(a: np.ndarray, damage: bool = False) -> np.ndarray:
    """The sheet halved until neither side is over CAP."""
    while max(a.shape[:2]) > CAP:
        a = halve_damage(a) if damage else halve_colour(a)
    return a


def is_damage(path: str) -> bool:
    return path.endswith("_cracks.png")


def main(argv: list[str]) -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("pngs", nargs="+")
    ap.add_argument("--write", action="store_true")
    args = ap.parse_args(argv)
    over = 0
    for path in args.pngs:
        a = np.asarray(Image.open(path).convert("RGBA"))
        if max(a.shape[:2]) <= CAP:
            continue
        over += 1
        out = cap(a, is_damage(path))
        print(f"{path}: {a.shape[1]}x{a.shape[0]} -> {out.shape[1]}x{out.shape[0]}")
        if args.write:
            Image.fromarray(out, "RGBA").save(path, "PNG", optimize=True)
    return 1 if over and not args.write else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
