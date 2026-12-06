"""Skill, perk and modifier pictures from ChatGPT drafts (docs/sprite-style.md, #1794), as pixel grids: icon_drafts/<sheet>_raw.png,
cut and fitted by sprite_fit. A picture's letter drawing (tools/skills/icons/shapes, modifier_icons_art.py) still says its
materials, its size and what may be repainted; the draft says its form and light. skill_icons and modifier_icons draw
from these grids, so the repaints and outline stay theirs. A corner mark ("+name", 2 to 7 px) has a draft too, read pixel for
pixel (mark()). No draft, no change.

icon_drafts/sheets.json: {"<sheet>": {"grid": [columns, rows], "cells": ["<shape>" | "@<modifier>" | null, ...]}}
"""
from __future__ import annotations

import json
from functools import cache
from pathlib import Path

import numpy as np

from sprite_fit import DARK, LIT, bared, capped, cells, keyed, lab, ramp, vote

HERE = Path(__file__).resolve().parent
DRAFTS = HERE / "icon_drafts"
RAMPS: dict[str, list[str]] = json.loads((HERE / "palette.json").read_text())["ramps"]
INK = "#"
ASTRAY = 8.0  # Lab a sprite pixel: a material strays this much for every pixel past the first from where it was
MIDDLE = 0.5  # the usual light of a material; a pale draft is brought down to it, so it keeps its highlights
SHADES = 12  # colours in a picture with its outline, so that a corner mark brings it to about 16
FINE = 4  # steps a sprite pixel
MARK = "+"  # a corner mark, 2 to 7 px: too small to fit by vote, so its draft is read on the mark's own grid
INKED = 0.6  # a picture with ink lines of its own (a page, a face) takes one where 40% of a cell is dark

# pixel -> (letter, ramp, light): light is True or False in a letter drawing (shaded by its edges), or the draft's own
# shade from 0 to 1, -1 for a dark opening.
Grid = dict[tuple[int, int], tuple[str, str, "bool | float"]]


@cache
def parts() -> dict[str, np.ndarray]:
    out = {}
    for sheet, spec in json.loads((DRAFTS / "sheets.json").read_text()).items():
        for name, part in zip(spec["cells"], cells(keyed(DRAFTS / f"{sheet}_raw.png"), *spec["grid"])):
            if name and part is None:
                raise SystemExit(f"{sheet}: no drawing for {name}")
            if name:
                out[name] = part if name.startswith(MARK) else bared(part)
    return out


def expected(old: Grid, materials: list[str], shape: tuple[int, int]) -> np.ndarray:
    """What counts against a material at each draft pixel: how far, in sprite pixels, the letter drawing has it."""
    at = np.array(list(old))
    (w, h), (rows, columns) = at.max(0) + 1, shape
    ys, xs = np.mgrid[:h * FINE, :w * FINE]
    where = (np.stack([xs, ys], -1) + 0.5) / FINE
    far = [np.min([np.abs(where - (x + 0.5, y + 0.5)).max(-1) for (x, y), c in old.items() if c[1] == r], axis=0)
           for r in materials]
    bias = (ASTRAY * np.maximum(0, np.array(far) - 1)) ** 2
    return bias[:, np.arange(rows) * (h * FINE) // rows][:, :, np.arange(columns) * (w * FINE) // columns]


def mark(part: np.ndarray, art: Grid) -> Grid:
    """A corner mark's draft, one step a pixel on its letter drawing's grid and a rim around it: the rim is dropped (the
    icon draws its own), and a pixel is its material's nearest shade."""
    at = np.array(list(art))
    (w, h), (rows, columns) = at.max(0) + 3, part.shape[:2]
    materials = list(dict.fromkeys(r for _, r, _ in art.values() if r != INK))
    solid, seen = np.zeros((h + 2, w + 2), bool), np.zeros((h, w, 3))
    for y in range(h):
        for x in range(w):
            middle = part[int((y + 0.3) * rows / h):int((y + 0.7) * rows / h) + 1,
                          int((x + 0.3) * columns / w):int((x + 0.7) * columns / w) + 1].reshape(-1, 4)
            if (middle[:, 3] > 0).mean() > 0.5:
                solid[y + 1, x + 1], seen[y, x] = True, np.median(middle[middle[:, 3] > 0][:, :3], axis=0)
    rim = max(DARK, 0.45 * seen.mean(-1).max())  # a pale mark's rim is a mid grey
    beside = np.min([np.roll(solid, by, (0, 1)) for by in ((0, 1), (1, 0), (0, -1), (-1, 0))], axis=0)
    around = np.min([np.roll(solid, (dy, dx), (0, 1)) for dy in (-1, 0, 1) for dx in (-1, 0, 1)], axis=0)
    out: Grid = {}
    for y in range(1, h - 1):
        for x in range(1, w - 1):
            light = seen[y, x].mean()
            at_rim = light <= rim and not beside[y + 1, x + 1] or light <= DARK and not around[y + 1, x + 1]
            if not solid[y + 1, x + 1] or at_rim:
                continue
            near = min(art, key=lambda p: abs(p[0] - x + 1) + abs(p[1] - y + 1))
            if light <= DARK:
                here = art[near]
                out[x - 1, y - 1] = (here[0], here[1], False if here[1] == INK else -1.0)
                continue
            far = [((((lab(seen[y, x][None]) - lab(ramp(RAMPS[r]))[1:]) * (0.6, 1, 1)) ** 2).sum(-1)) for r in materials]
            astray = [min(abs(p[0] - x + 1) + abs(p[1] - y + 1) for p, c in art.items() if c[1] == r) for r in materials]
            k = int(np.argmin([f.min() + (ASTRAY * max(0, a - 1)) ** 2 for f, a in zip(far, astray)]))
            letter = min((p for p, c in art.items() if c[1] == materials[k]),
                         key=lambda p: abs(p[0] - x + 1) + abs(p[1] - y + 1))
            out[x - 1, y - 1] = (art[letter][0], materials[k], float(far[k].argmin() / (len(far[k]) - 1)))
    return out


def redrawn(name: str, art: Grid) -> Grid:
    """The draft of a picture in its letter drawing's materials and size; the letter drawing itself if it has no draft."""
    part = parts().get(name)
    if part is None:
        return art
    if name.startswith(MARK):
        return mark(part, art)
    old = list(art.items())
    at = np.array([p for p, _ in old])
    materials = list(dict.fromkeys(r for _, (_, r, _) in old if r != INK))
    ink = any(r == INK for _, (_, r, _) in old)
    mat, idx = vote(part, [ramp(RAMPS[r]) for r in materials], int(at.max()) + 1, INKED if ink else LIT,
                    expected(art, materials, part.shape[:2]))
    capped(mat, idx, max(2 * len(materials), SHADES - len(materials)))  # each material's outline is one more colour
    out: Grid = {}
    for k, wanted in enumerate(materials):
        top = len(RAMPS[wanted]) - 1
        light = (idx - 1) / (top - 1)
        lit = light[(mat == k) & (idx > 0)]
        usual = float(np.median(lit)) if len(lit) else 0.0
        if usual > 0.95:  # a flat pale face: all of it is the usual light
            light = light * MIDDLE
        elif usual > MIDDLE:
            light = np.clip(light, 0, 1) ** (np.log(MIDDLE) / np.log(usual))
        for y, x in np.argwhere(mat == k):
            if ink and not idx[y, x]:
                out[int(x), int(y)] = (INK, INK, False)
                continue
            near = min((i for i, (_, c) in enumerate(old) if c[1] == wanted), key=lambda i: abs(at[i] - (x, y)).sum())
            out[int(x), int(y)] = (old[near][1][0], wanted, float(light[y, x]) if idx[y, x] else -1.0)
    left, up = min(x for x, _ in out), min(y for _, y in out)
    return {(x - left, y - up): v for (x, y), v in out.items()}
