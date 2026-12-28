"""Tinted, layered, animated and 18 px item sprites from ChatGPT drafts (docs/sprite-style.md, #1794): what
item_drafts.py's one-drawing-one-texture table cannot hold. A drawing of the assembled object gives every layer of it,
lined up (a vessel and its liquid, a pelt's three tints), and an animated strip is one drawing recoloured or shifted.

The drafts folder and the table sit beside this file, under its own name; a sheet with no raw there is one of
item_drafts' (a shiny fish is its plain fish's drawing in other colours).

    python3 tools/textures/layered_drafts.py                    # write the textures
    python3 tools/textures/layered_drafts.py --check            # exit 1 if a texture is stale
    python3 tools/textures/layered_drafts.py --out DIR          # write them under DIR instead, at their repository paths
    python3 tools/textures/layered_drafts.py --sheet out.png    # before / after, 1x and 6x on the slot colour

The table: {sheet: {"grid": [columns, rows], "cells": {"<number>": [entry, ...]}}}, cells numbered in reading order.
An entry, every key but `snap` and `textures` optional:
  snap      the ramps the drawing is split into (palette names or their own shades)
  size      the grid the object is fitted to (16)         canvas   the texture's width and height (16)
  at        its top left on the canvas (centred)          bare     drop the draft's own outline first (layers, glass)
  dark      how light the draft's outline is (62); lower for an object of dark material
  rim       "dark" (default), "lit" (only the shaded side is dark: glass), "none"
  cut       [[x0, y0, x1, y1], ...] boxes emptied         set      [[x, y, ramp, shade], ...] single pixels
  textures  {texture: spec}; a spec is {} or has
    paint   ramps to draw in (`snap`'s)                   only     the ramps kept, as indexes (all)
    box     [x0, y0, x1, y1] kept                         top      shade of each column's topmost kept pixel (a liquid's surface)
    put     [[x, y, shade], ...] single pixels over it    glass    {ramp: alpha} of a ramp seen through, but for its darkest shade
    frames  [{paint, put, shift}, ...] a strip, one spec a frame; shift is {"x,y": shades} or a number for all
    across  the strip runs to the right, not down
"""
from __future__ import annotations

import argparse
import io
import json
import subprocess
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import item_drafts  # noqa: E402
import sprite_fit  # noqa: E402
from sprite_fit import bared, capped, cells, keyed, rimmed, vote  # noqa: E402

NAME = Path(__file__).stem
DRAFTS = HERE / NAME
OUTLINE = sprite_fit.DARK
TABLE: dict = json.loads((HERE / f"{NAME}.json").read_text())


def lit(mat: np.ndarray, idx: np.ndarray) -> None:
    """Glass: the edge toward the light keeps its light, the other is the dark rim."""
    s = np.pad(mat >= 0, 1)
    solid, down, east = s[1:-1, 1:-1], s[2:, 1:-1], s[1:-1, 2:]
    idx[solid & (~down | ~east)] = 0


def fitted(part: np.ndarray, e: dict) -> tuple[np.ndarray, np.ndarray]:
    """The drawing on its canvas: each pixel's ramp (-1 where empty) and shade."""
    size, canvas = e.get("size", 16), e.get("canvas", e.get("size", 16))
    sprite_fit.DARK = e.get("dark", OUTLINE)
    mat, idx = vote(bared(part) if e.get("bare") else part, item_drafts.colours(e["snap"]), size)
    {"dark": rimmed, "lit": lit, "none": lambda *_: None}[e.get("rim", "dark")](mat, idx)
    capped(mat, idx)
    x, y = e.get("at", [(canvas - size) // 2] * 2)
    big_mat, big_idx = np.full((canvas, canvas), -1), np.zeros((canvas, canvas), int)
    for py, px in zip(*np.nonzero(mat >= 0)):
        if 0 <= py + y < canvas and 0 <= px + x < canvas:
            big_mat[py + y, px + x], big_idx[py + y, px + x] = mat[py, px], idx[py, px]
    for x0, y0, x1, y1 in e.get("cut", []):
        big_mat[y0:y1, x0:x1] = -1
    for px, py, ramp, shade in e.get("set", []):
        big_mat[py, px], big_idx[py, px] = ramp, shade
    return big_mat, big_idx


def drawn(mat: np.ndarray, idx: np.ndarray, snap: list, spec: dict) -> Image.Image:
    """One texture (or one frame of a strip) of a fitted drawing."""
    keep = mat >= 0
    if "only" in spec:
        keep &= np.isin(mat, spec["only"])
    if "box" in spec:
        x0, y0, x1, y1 = spec["box"]
        inside = np.zeros_like(keep)
        inside[y0:y1, x0:x1] = True
        keep &= inside
    shades = idx.copy()
    shift = spec.get("shift", 0)
    if isinstance(shift, dict):
        for at, by in shift.items():
            x, y = map(int, at.split(","))
            shades[y, x] += by
    else:
        shades += shift
    if "top" in spec:
        shades[keep & ~np.pad(keep, ((1, 0), (0, 0)))[:-1]] = spec["top"]
    out = np.zeros((*mat.shape, 4), np.uint8)
    for k, r in enumerate(item_drafts.colours(spec.get("paint", snap))):
        at = keep & (mat == k)
        out[at, :3] = r[np.clip(shades[at], 0, len(r) - 1)]
        out[at, 3] = np.where(idx[at] > 0, spec.get("glass", {}).get(str(k), 255), 255)
    for x, y, shade in spec.get("put", []):
        out[y, x] = [*bytes.fromhex(shade), 255]
    return Image.fromarray(out, "RGBA")


def texture(mat: np.ndarray, idx: np.ndarray, snap: list, spec: dict) -> Image.Image:
    if "frames" not in spec:
        return drawn(mat, idx, snap, spec)
    frames = [drawn(mat, idx, snap, {**spec, **f}) for f in spec["frames"]]
    w, h = frames[0].size
    n = len(frames)
    strip = Image.new("RGBA", (w * n, h) if spec.get("across") else (w, h * n))
    for i, f in enumerate(frames):
        strip.paste(f, (w * i, 0) if spec.get("across") else (0, h * i))
    return strip


def sprites() -> dict[str, Image.Image]:
    out: dict[str, Image.Image] = {}
    for sheet, spec in TABLE.items():
        raw = DRAFTS / f"{sheet}_raw.png"
        parts = list(cells(keyed(raw if raw.exists() else item_drafts.DRAFTS / raw.name), *spec["grid"]))
        for number, entries in spec["cells"].items():
            for e in entries:
                part = parts[int(number) - 1]
                if part is None:
                    raise SystemExit(f"{sheet}: no drawing in cell {number}")
                mat, idx = fitted(part, e)
                out |= {n: texture(mat, idx, e["snap"], s) for n, s in e["textures"].items()}
    return out


def before(name: str) -> Image.Image | None:
    rel = item_drafts.path(name).relative_to(item_drafts.ROOT)
    got = subprocess.run(["git", "show", f"HEAD:{rel}"], cwd=item_drafts.ROOT, capture_output=True)
    return Image.open(io.BytesIO(got.stdout)).convert("RGBA") if got.returncode == 0 else None


def review(imgs: dict[str, Image.Image], out: Path, columns: int = 10) -> None:
    img = Image.new("RGBA", (columns * 132, -(-len(imgs) // columns) * 232), (34, 28, 24, 255))
    for i, (name, icon) in enumerate(imgs.items()):
        x, y = i % columns * 132, i // columns * 232
        for j, im in enumerate((before(name), icon)):
            if im is not None:
                n = min(im.size)
                im = im.crop((0, 0, n, n))
                img.alpha_composite(im.resize((n * 6, n * 6), Image.NEAREST), (x + 2, y + 2 + j * 112))
                img.alpha_composite(im, (x + 112, y + 88 + j * 112))
    img.save(out)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--out", type=Path)
    ap.add_argument("--sheet", type=Path)
    args = ap.parse_args()
    imgs = sprites()
    if args.sheet:
        review(imgs, args.sheet)
        return
    stale = []
    for name, im in imgs.items():
        # Whole skill drawings are inputs to skill_icons.py, which ships them with its other icons.
        prefix = "exile_core:gui/sprites/"
        if name.startswith(prefix):
            file = HERE.parent / "skills/icons/whole" / (name.removeprefix(prefix) + ".png")
        else:
            file = item_drafts.path(name)
        if args.out:
            file = args.out / file.relative_to(item_drafts.ROOT)
            file.parent.mkdir(parents=True, exist_ok=True)
        if not file.exists() or not np.array_equal(np.array(Image.open(file).convert("RGBA")), np.array(im)):
            stale.append(name)
            if not args.check:
                file.parent.mkdir(parents=True, exist_ok=True)
                im.save(file)
    if args.check:
        sys.exit("stale: " + ", ".join(stale) if stale else 0)
    print(f"{len(stale)} of {len(imgs)} textures written")


if __name__ == "__main__":
    main()
