"""Binds a generated sheet to the textures it redraws: adds it to item_drafts/sheets.json with each sprite's ramps.

    python3 tools/textures/item_drafts_bind.py <sheet> <columns> <cells.json> [--rows N] [--skip ns:item/name ...]

Pass --rows when the prompt asked for more rows than the cells fill (a "5 columns by 4 rows" sheet of 11 icons):
without it the grid is cut into only as many rows as the cells need, and every row after the first is misread.

cells.json lists [texture, current file] in reading order (the file empty or absent for a new sprite, which takes the
ramps nearest its draft). A sprite keeps the palette ramps its current texture is drawn
in, or takes up to four that come nearest to the draft's colours, or failing that its own. One whose new colours stray far from its current ones
(a wrong cell, a lost identity) is left unbound and named.
"""
from __future__ import annotations

import argparse
import json
from pathlib import Path

import numpy as np
from PIL import Image

from item_drafts import DRAFTS, RAMPS, SHEETS, colours
from sprite_fit import DARK, cells, fit, keyed, lab, ramp

STRAY = 24.0  # mean Lab distance between the old sprite's colours and the new one's
RESERVED = {"resonance", "ember", "fur_tint", "ink"}  # they mean something, or tint
WEIGHT = np.array([0.6, 1.0, 1.0])
LABS = {k: lab(ramp(v)) * WEIGHT for k, v in RAMPS.items()}


def solid(icon: np.ndarray) -> np.ndarray:
    return icon[icon[..., 3] > 127][:, :3].astype(float)


def kept(old: np.ndarray) -> list[str]:
    """The ramps the current texture is drawn in, if it is drawn in the palette's."""
    px = [bytes(p.astype(np.uint8)).hex() for p in solid(old)]
    left, found = set(px), []
    while left:
        name = max(RAMPS, key=lambda k: sum(p in RAMPS[k] for p in px if p in left))
        if not left & set(RAMPS[name]):
            break
        found.append(name)
        left -= set(RAMPS[name])
    return found[:4] if sum(p in left for p in px) < 0.1 * len(px) else []


def nearest(part: np.ndarray) -> list[str]:
    lit = (part[..., 3] > 0) & (part[..., :3].mean(2) > DARK)
    px = lab(part[..., :3][lit][::17]) * WEIGHT
    far = {k: np.sqrt(((px[:, None] - v[None]) ** 2).sum(-1)).min(1) for k, v in LABS.items() if k not in RESERVED}
    chosen, best = [], np.full(len(px), 1e9)
    while len(chosen) < 4:
        k = min(far, key=lambda n: np.minimum(best, far[n]).mean())
        gain = np.minimum(best, far[k])
        if chosen and gain.mean() > 0.88 * best.mean():
            break
        chosen.append(k)
        best = gain
    return chosen


def own(old: np.ndarray) -> list[list[str]]:
    """Up to three six-shade ramps of the current texture's own colours, for one no palette ramp comes near."""
    px = solid(old)
    hue = lab(px)[:, 1:]
    centres = hue[[0]]
    while len(centres) < 3:
        far = np.linalg.norm(hue[:, None] - centres[None], axis=2).min(1)
        if far.max() < 18:
            break
        centres = np.vstack([centres, hue[far.argmax()]])
    group = np.linalg.norm(hue[:, None] - centres[None], axis=2).argmin(1)
    ramps = []
    for g in np.unique(group):
        mine = px[group == g]
        mine = mine[np.argsort(mine.mean(1))]
        ramps.append([bytes(mine[round(i * (len(mine) - 1) / 5)].astype(np.uint8)).hex() for i in range(6)])
    return ramps


def stray(old: np.ndarray, new: np.ndarray) -> float:
    """How far each set of colours lies from the other, at worst."""
    a, b = lab(solid(old)), lab(solid(new))
    d = np.sqrt((((a[:, None] - b[None]) * (0.5, 1, 1)) ** 2).sum(-1))
    return float(max(d.min(1).mean(), d.min(0).mean()) + 0.5 * np.linalg.norm((a.mean(0) - b.mean(0)) * (0.5, 1, 1)))


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("sheet")
    ap.add_argument("columns", type=int)
    ap.add_argument("cells", type=Path)
    ap.add_argument("--skip", nargs="*", default=[])
    ap.add_argument("--rows", type=int, help="rows the sheet was drawn in, when it has empty cells at its end "
                                             "(a 5x4 prompt with 11 icons); default: just enough for the cells")
    args = ap.parse_args()
    wanted = json.loads(args.cells.read_text())
    grid = [args.columns, args.rows or -(-len(wanted) // args.columns)]
    bound = []
    for (name, file), part in zip(wanted, cells(keyed(DRAFTS / f"{args.sheet}_raw.png"), *grid)):
        bound.append({})
        if part is None or name in args.skip:
            continue
        if not file or not Path(file).exists():  # a new sprite: the ramps nearest its draft
            bound[-1] = {name: nearest(part)}
            continue
        old = np.array(Image.open(file).convert("RGBA"))
        for ramps in (kept(old) or nearest(part), own(old)):
            far = stray(old, np.array(fit(part, colours(ramps))))
            if far <= STRAY:
                break
        else:
            print(f"left as it is: {name} (strays {far:.0f})")
            continue
        bound[-1] = {name: ramps}
    SHEETS[args.sheet] = {"grid": grid, "cells": bound}
    text = ",\n".join(f'  "{n}": {{"grid": {s["grid"]}, "cells": [\n' + ",\n".join("    " + json.dumps(c) for c in s["cells"])
                      + "\n  ]}" for n, s in SHEETS.items())
    (DRAFTS / "sheets.json").write_text("{\n" + text + "\n}\n")
    print(f"{args.sheet}: {sum(map(bool, bound))} of {len(wanted)} bound")


if __name__ == "__main__":
    main()
