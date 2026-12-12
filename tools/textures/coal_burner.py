#!/usr/bin/env python3
"""Create's blaze burner read as our coal burner (#917): its blaze head becomes a heap of coals, no face.

Create draws the burner's head from 16x16 UV sheets (`create:block/blaze_<state>`): four 8x8 quarters, the sides, the
front, the top and the bottom of an 8-pixel cube. This writes each from our drawn coal faces (block_faces.py, sheet
coal_burner: `create:block/blaze_burner/coal_glow` and `coal_hot`), each quarter a different 8x8 window of the face so
the heap doesn't repeat, into Exile Core's mod_look top pack. The cage (Create's dark metal brazier) stays; the name is
one_name's ("Coal Burner").

    python3 tools/textures/coal_burner.py           # write the head textures
    python3 tools/textures/coal_burner.py --check   # exit 1 if any is stale

Run from the repository root.
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

import numpy as np
from PIL import Image

LOOK = Path("mods/exile-core/src/main/resources/resourcepacks/mod_look/assets/create/textures/block")
SOURCE = LOOK / "blaze_burner"

# Each head state: which coal face it is made of, and a brightness (embers banked, burning, superheated).
STATES = {"blaze_inert": ("coal_glow", 0.55), "blaze_idle": ("coal_glow", 1.0), "blaze_active": ("coal_hot", 1.0),
          "blaze_super": ("coal_hot", 1.12), "blaze_super_active": ("coal_hot", 1.2)}
# The window of the 16x16 face each 8x8 quarter takes, by the quarter's place in the UV sheet.
WINDOWS = {(0, 0): (0, 0), (8, 0): (8, 4), (0, 8): (4, 8), (8, 8): (8, 8)}


def head(face: np.ndarray, light: float) -> np.ndarray:
    out = np.zeros((16, 16, 4), dtype=np.uint8)
    for (x, y), (wx, wy) in WINDOWS.items():
        part = face[wy:wy + 8, wx:wx + 8].astype(float)
        part[..., :3] = np.clip(part[..., :3] * light, 0, 255)
        out[y:y + 8, x:x + 8] = part.astype(np.uint8)
    out[..., 3] = 255
    return out


def textures() -> dict[Path, np.ndarray]:
    out = {}
    for name, (face, light) in STATES.items():
        src = np.array(Image.open(SOURCE / f"{face}.png").convert("RGBA"))
        out[LOOK / f"{name}.png"] = head(src, light)
    return out


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    stale = []
    for path, img in textures().items():
        if path.exists() and np.array_equal(np.array(Image.open(path).convert("RGBA")), img):
            continue
        stale.append(str(path))
        if not args.check:
            Image.fromarray(img).save(path)
    if args.check and stale:
        print("stale:", ", ".join(stale))
        return 1
    print(f"{len(stale)} of {len(STATES)} written" if not args.check else "ok")
    return 0


if __name__ == "__main__":
    sys.exit(main())
