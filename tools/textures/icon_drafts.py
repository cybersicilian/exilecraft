"""Skill, perk and modifier pictures from ChatGPT drafts (docs/sprite-style.md, #1794), as pixel grids: icon_drafts/<sheet>_raw.png,
cut and fitted by sprite_fit. A picture's letter drawing (tools/skills/icons/shapes, modifier_icons_art.py) still says its
materials, its size and what may be repainted; the draft says its form and light. skill_icons and modifier_icons draw
from these grids, so the corner marks, repaints and outline stay theirs. No draft, no change.

icon_drafts/sheets.json: {"<sheet>": {"grid": [columns, rows], "cells": ["<shape>" | "@<modifier>" | null, ...]}}
"""
from __future__ import annotations

import json
from functools import cache
from pathlib import Path

import numpy as np

from sprite_fit import LIT, bared, capped, cells, keyed, ramp, vote

HERE = Path(__file__).resolve().parent
DRAFTS = HERE / "icon_drafts"
RAMPS: dict[str, list[str]] = json.loads((HERE / "palette.json").read_text())["ramps"]
INK = "#"
ASTRAY = 8.0  # Lab a sprite pixel: a material strays this much for every pixel past the first from where it was
MIDDLE = 0.5  # the usual light of a material; a pale draft is brought down to it, so it keeps its highlights
SHADES = 12  # colours in a picture with its outline, so that a corner mark brings it to about 16
FINE = 4  # steps a sprite pixel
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
                out[name] = bared(part)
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


def redrawn(name: str, art: Grid) -> Grid:
    """The draft of a picture in its letter drawing's materials and size; the letter drawing itself if it has no draft."""
    part = parts().get(name)
    if part is None:
        return art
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
