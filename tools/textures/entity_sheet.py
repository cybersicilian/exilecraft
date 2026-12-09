#!/usr/bin/env python3
"""Shared drawing for box-UV entity textures: the boss and creature generators paint through this.

A generator lists its model's boxes as ``name: ((u, v, width, height, depth), material)``, the same numbers as its Java
model's ``texOffs`` and ``addBox``, so the two change together. This module gives it the palette's ramps, Minecraft's
box-UV face regions, clumpy noise and streaks, a sheet of named layers (the base texture and any glow masks), a
``plate`` that paints a whole box in its material by vanilla's rules (clumps over the middle shades, lit top row and
left column, dark bottom row, tops a shade lighter and undersides two darker), a layout check, and the
write-or-``--check`` main every generator ends with.
"""
from __future__ import annotations

import argparse
import io
import json
import os
from collections.abc import Callable

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RGBA = tuple[int, int, int, int]
Box = tuple[int, int, int, int, int]
Rect = tuple[int, int, int, int]
Boxes = dict[str, tuple[Box, str]]
SIDES = ("top", "bottom", "east", "north", "west", "south")
# A face's shade lift: tops catch the light, undersides and the far sides fall away.
LIFT = {"top": 1, "bottom": -2, "north": 0, "east": 0, "west": -1, "south": -1}
# Where each material's body sits on its ramp when nothing else says.
BASE_SHADE = {"copper": 2, "brass": 3, "cast_iron": 3, "blackened_iron": 2, "iron": 2, "slag": 3, "cobalt": 3,
              "ink": 1, "verdigris": 2, "linen": 3, "steel": 3, "bellbronze": 3, "glass": 2, "resonance": 3}
# Restains one texel of a plate: (side, i, j, face width, face height, shade, noise) -> (material, shade), or None to
# leave it. Generators use it for verdigris running down copper, rust creeping up iron, soot and the like.
Weather =Callable[[str, int, int, int, int, int, float], tuple[str, int] | None]


def ramps() -> dict[str, list[RGBA]]:
    with open(os.path.join(HERE, "palette.json")) as f:
        raw = json.load(f)["ramps"]
    return {k: [(int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16), 255) for c in v] for k, v in raw.items()}


def regions(box: Box) -> dict[str, Rect]:
    """Minecraft's box UV: each face's (x, y, width, height) on the sheet. North is the front (-z); east is the face
    at the box's -x, west at its +x; "top" is the face seen from above in game, "bottom" the one seen from below."""
    u, v, w, h, d = box
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "east": (u, v + d, d, h),
            "north": (u + d, v + d, w, h), "west": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h)}


def check_layout(boxes: Boxes, width: int, height: int) -> None:
    """Raise if a box's faces leave the sheet or overlap another box's faces."""
    taken = np.full((height, width), "", dtype=object)
    for name, (box, _) in boxes.items():
        for side, (x, y, w, h) in regions(box).items():
            if x < 0 or y < 0 or x + w > width or y + h > height:
                raise ValueError(f"{name} {side} leaves the {width}x{height} sheet")
            clash = {str(o) for o in taken[y:y + h, x:x + w].flat if o and o != name}
            if clash:
                raise ValueError(f"{name} {side} overlaps {', '.join(sorted(clash))}")
            taken[y:y + h, x:x + w] = name


def seed(name: str) -> int:
    return sum(ord(c) * (i + 7) for i, c in enumerate(name))


def noise(rng: np.random.Generator, w: int, h: int) -> np.ndarray:
    """Clumpy noise in 0..1: coarse values smoothed once, so shades sit in patches, not salt."""
    c = rng.random((h + 2, w + 2))
    return (c[:-2, 1:-1] + c[2:, 1:-1] + c[1:-1, :-2] + c[1:-1, 2:] + 2 * c[1:-1, 1:-1]) / 6


def runs(rng: np.random.Generator, w: int, longest: int) -> np.ndarray:
    """How far a stain runs down (or creeps up) each column: neighbours differ by little, so it reads as a streak."""
    out, at = np.zeros(w, dtype=int), int(rng.integers(0, longest + 1))
    for i in range(w):
        out[i] = at
        at = int(np.clip(at + rng.choice([-2, -1, 0, 0, 1, 1]), 0, longest))
    return out


class Sheet:
    """A texture and its masks, all the same size; ``put`` paints the base and, when asked, the same texel on masks."""

    def __init__(self, boxes: Boxes, width: int, height: int, layers: tuple[str, ...] = ("glow",)) -> None:
        check_layout(boxes, width, height)
        self.boxes = boxes
        self.layers = {name: np.zeros((height, width, 4), dtype=np.uint8) for name in ("base", *layers)}
        self.r = ramps()

    def put(self, x: int, y: int, material: str, shade: int, *masks: str) -> None:
        ramp = self.r[material]
        colour = ramp[int(np.clip(shade, 0, len(ramp) - 1))]
        self.layers["base"][y, x] = colour
        for mask in masks:
            self.layers[mask][y, x] = colour

    def face(self, name: str, side: str) -> Rect:
        return regions(self.boxes[name][0])[side]

    def plate(self, name: str, weather: Weather | None = None, base: int | None = None) -> None:
        """A whole box in its material: clumps, the lit and shaded edges, then ``weather`` may restain a texel."""
        box, material = self.boxes[name]
        rng = np.random.default_rng(seed(name))
        top = len(self.r[material]) - 1
        mid = BASE_SHADE.get(material, top // 2) if base is None else base
        for side, (x, y, w, h) in regions(box).items():
            n = noise(rng, w, h)
            coarse = np.repeat(np.repeat(noise(rng, (w + 1) // 2, (h + 1) // 2), 2, axis=0), 2, axis=1)[:h, :w]
            idx = mid + LIFT[side] + (n > 0.62).astype(int) - (n < 0.36).astype(int)
            upright = side not in ("top", "bottom")
            if upright and h > 1:
                idx[0, :] += 1
                idx[-1, :] -= 1
                if w > 2:
                    idx[:, 0] += 1
                    idx[:, -1] -= 1
            idx = np.clip(idx, 0, top)
            for j in range(h):
                for i in range(w):
                    mat, shade = material, int(idx[j, i])
                    if weather is not None:
                        stain = weather(side, i, j, w, h, shade, float(n[j, i]), float(coarse[j, i]))
                        if stain is not None:
                            mat, shade = stain
                    self.put(x + i, y + j, mat, shade)

    def fill(self, name: str, side: str, material: str, shade: int, *masks: str, inset: int = 0) -> None:
        x, y, w, h = self.face(name, side)
        for j in range(inset, h - inset):
            for i in range(inset, w - inset):
                self.put(x + i, y + j, material, shade, *masks)

    def rivets(self, name: str, side: str, step: int, rows: tuple[int, ...], material: str, shade: int) -> None:
        x, y, w, h = self.face(name, side)
        for j in rows:
            for i in range(1, w - 1, step):
                self.put(x + i, y + (j % h), material, shade)


def png(a: np.ndarray) -> bytes:
    out = io.BytesIO()
    Image.fromarray(a, "RGBA").save(out, "PNG", optimize=True)
    return out.getvalue()


Output = np.ndarray | str  # an RGBA texture, or a generated source file


def main(doc: str, outputs: Callable[[], dict[str, Output]],
         previews: Callable[[], dict[str, Image.Image]] | None = None) -> int:
    """Write each output (path: RGBA array or text), or with ``--check`` exit 1 when any on disk differs;
    ``--preview DIR`` also renders the generator's previews there."""
    ap = argparse.ArgumentParser(description=doc, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true", help="exit 1 if the outputs are stale")
    ap.add_argument("--preview", metavar="DIR", help="also render preview images into DIR")
    args = ap.parse_args()
    stale = []
    for path, value in outputs().items():
        if args.check:
            if not os.path.exists(path):
                stale.append(path)
            elif isinstance(value, str):
                with open(path) as f:
                    if f.read() != value:
                        stale.append(path)
            elif not np.array_equal(np.asarray(Image.open(path).convert("RGBA")), value):
                stale.append(path)
            continue
        with open(path, "w" if isinstance(value, str) else "wb") as f:
            f.write(value if isinstance(value, str) else png(value))
        print("wrote", os.path.normpath(path))
    if args.preview and previews is not None:
        os.makedirs(args.preview, exist_ok=True)
        for name, img in previews().items():
            img.save(os.path.join(args.preview, name))
            print("preview", os.path.join(args.preview, name))
    if stale:
        print("stale:", ", ".join(os.path.relpath(s) for s in stale))
    return 1 if stale else 0
