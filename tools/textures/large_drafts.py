"""Sprites that are not 16 px, from ChatGPT drafts (docs/sprite-style.md, #1794): large_drafts/<sheet>_raw.png, cut and fitted
by sprite_fit at each sprite's own size, as large_drafts/sheets.json says. The drafts are not repeatable, so they and their prompts are
committed; this step is.

    python3 tools/textures/large_drafts.py                  # write the textures into the repository
    python3 tools/textures/large_drafts.py --out DIR        # write them under DIR instead, by the same paths
    python3 tools/textures/large_drafts.py --check          # exit 1 if a texture is stale
    python3 tools/textures/large_drafts.py --sheet out.png  # before (HEAD) / after, 1x and enlarged on the slot colour

large_drafts/sheets.json: {sheet: {"grid": [columns, rows], "key": "green"?, "cells": [[sprite, ...], ...]}}, cells in reading order.
A sheet's background is magenta, or green when its sprites are pink. A cell's sprites (several, when one drawing serves
recoloured variants) are each:
  file     the texture, from the repository's root
  canvas   [width, height] of the texture
  size     the square the drawing is fitted to; at: its corner on the canvas (default centred)
  snap     the ramps the draft's pixels belong to: palette.json names or lists of shades, dark to light
  paint    the same ramps recoloured (default snap)
  holes    true: background the drawing encloses is an opening, so dark
  dark     a draft pixel darker than this is outline (default 62); lower for a thing that is itself dark
  frame    [top, bottom]: black inside a one-pixel ring, the top half one colour and the bottom half the other; the black
           is the drawing's outline, so it gets no rim of its own
Sprites naming one file are laid over one another in order.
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
ROOT = next((p for p in HERE.parents if (p / "tools/textures/sprite_fit.py").exists()), Path.cwd())
sys.path.insert(0, str(ROOT / "tools/textures"))
import sprite_fit  # noqa: E402
from item_drafts import colours  # noqa: E402

DRAFTS = HERE / "large_drafts"
SHEETS: dict = json.loads((HERE / "large_drafts/sheets.json").read_text())
LARGE = 24  # from this size a sprite may hold 24 colours


def draft(sheet: str, key: str) -> np.ndarray:
    """The sheet with its background keyed out; a green one is keyed as its negative's magenta."""
    path = DRAFTS / f"{sheet}_raw.png"
    if key != "green":
        return sprite_fit.keyed(path)
    negative = io.BytesIO()
    Image.fromarray(255 - np.array(Image.open(path).convert("RGB"))).save(negative, "png")
    out = sprite_fit.keyed(negative)
    out[..., :3] = 255 - out[..., :3]
    return out


def framed(canvas: list[int], top: str, bottom: str) -> Image.Image:
    w, h = canvas
    img = Image.new("RGBA", (w, h), f"#{bottom}")
    img.paste(Image.new("RGBA", (w, h // 2), f"#{top}"), (0, 0))
    img.paste(Image.new("RGBA", (w - 2, h - 2), (0, 0, 0, 255)), (1, 1))
    return img


def filled(part: np.ndarray) -> np.ndarray:
    """The object with the background it encloses made its outline's dark."""
    outside = np.pad(part[..., 3] == 0, 1, constant_values=True)
    reach = np.zeros_like(outside)
    reach[0] = True
    while True:
        p = np.pad(reach, 1)
        grown = outside & (reach | p[:-2, 1:-1] | p[2:, 1:-1] | p[1:-1, :-2] | p[1:-1, 2:])
        if (grown == reach).all():
            break
        reach = grown
    out = part.copy()
    out[(part[..., 3] == 0) & ~reach[1:-1, 1:-1]] = (0, 0, 0, 255)
    return out


def bounded(mat: np.ndarray, idx: np.ndarray) -> None:
    """A dark cell belongs to the commonest lit material beside it, not to the sprite's main one."""
    lit = np.pad(np.where(idx > 0, mat, -1), 1, constant_values=-1)
    for y, x in np.argwhere((mat >= 0) & (idx == 0)):
        near = lit[y:y + 3, x:x + 3]
        near = near[near >= 0]
        if len(near) and mat[y, x] not in near:
            mat[y, x] = np.bincount(near).argmax()


def drawn(part: np.ndarray, snap: list[np.ndarray], paint: list[np.ndarray], size: int, rim: bool) -> Image.Image:
    """sprite_fit.fit, with bounded rims, or (for a black field) without the drawing's outline or a rim."""
    mat, idx = sprite_fit.vote(part if rim else sprite_fit.bared(part), snap, size)
    bounded(mat, idx)
    if rim:
        sprite_fit.rimmed(mat, idx)
    sprite_fit.capped(mat, idx)
    out = np.zeros((size, size, 4), np.uint8)
    for k, r in enumerate(paint):
        out[mat == k] = np.hstack([r[idx[mat == k]], np.full(((mat == k).sum(), 1), 255)])
    return Image.fromarray(out, "RGBA")


def sprites() -> dict[str, Image.Image]:
    out: dict[str, Image.Image] = {}
    for sheet, spec in SHEETS.items():
        parts = list(sprite_fit.cells(draft(sheet, spec.get("key", "magenta")), *spec["grid"]))
        for cell, part in zip(spec["cells"], parts):
            for s in cell:
                if part is None:
                    raise SystemExit(f"{sheet}: no drawing for {s['file']}")
                large = s["size"] >= LARGE
                sprite_fit.MOST, sprite_fit.LIT = (24, 0.5) if large else (16, 0.34)  # a large sprite keeps finer dark lines
                sprite_fit.DARK = s.get("dark", 62)
                part = filled(part) if s.get("holes") else part
                snap, size = colours(s["snap"]), s["size"]
                icon = drawn(part, snap, colours(s.get("paint", s["snap"])), size, "frame" not in s)
                if s["file"] not in out:
                    out[s["file"]] = framed(s["canvas"], *s["frame"]) if "frame" in s else Image.new("RGBA", tuple(s["canvas"]))
                base = out[s["file"]]
                base.alpha_composite(icon, tuple(s.get("at") or ((base.width - size) // 2, (base.height - size) // 2)))
    return out


def before(file: str) -> Image.Image | None:
    got = subprocess.run(["git", "show", f"HEAD:{file}"], cwd=ROOT, capture_output=True)
    return Image.open(io.BytesIO(got.stdout)).convert("RGBA") if got.returncode == 0 else None


def review(imgs: dict[str, Image.Image], out: Path, zoom: int = 6) -> None:
    """Rows of before over after, at 1x and enlarged."""
    rows, x, y, tall, gap = [], 0, 0, 0, 8
    for file, icon in imgs.items():
        w, h = icon.width * (zoom + 1) + gap * 2, (icon.height * zoom + gap) * 2
        if x + w > 1800:
            x, y, tall = 0, y + tall + gap, 0
        rows.append((x, y, file, icon))
        x, tall = x + w, max(tall, h)
    img = Image.new("RGBA", (1800, y + tall + gap), (34, 28, 24, 255))
    for x, y, file, icon in rows:
        for j, im in enumerate((before(file), icon)):
            if im is not None:
                top = y + j * (icon.height * zoom + gap)
                img.alpha_composite(im.resize((im.width * zoom, im.height * zoom), Image.NEAREST), (x, top))
                img.alpha_composite(im, (x + im.width * zoom + 4, top))
    img.save(out)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--out", type=Path, default=ROOT)
    ap.add_argument("--sheet", type=Path)
    ap.add_argument("--only", default="", help="with --sheet: the files holding this text")
    args = ap.parse_args()
    imgs = sprites()
    if args.sheet:
        review({f: im for f, im in imgs.items() if args.only in f}, args.sheet)
        return
    stale = [f for f, im in imgs.items() if not (args.out / f).exists()
             or not np.array_equal(np.array(Image.open(args.out / f).convert("RGBA")), np.array(im))]
    if args.check:
        sys.exit("stale: " + ", ".join(stale) if stale else 0)
    for f in stale:
        (args.out / f).parent.mkdir(parents=True, exist_ok=True)
        imgs[f].save(args.out / f)
    print(f"{len(stale)} of {len(imgs)} textures written")


if __name__ == "__main__":
    main()
