"""Whole icons from ChatGPT drafts (docs/sprite-style.md): one picture a sprite, drawn whole rather than put together
from a shared shape and a corner mark, so no two meanings share a drawing. Each sheet's draft is keyed, cut and fitted
by sprite_fit; an icon's ramps are the pack palette's that best cover its lit draft pixels (up to 5, chosen one by one),
so a sheet needs no hand-named materials. General: the sheets file says what each cell is.

    python3 tools/textures/whole_icons.py <drafts dir> <out dir> [--sheet preview.png]

<drafts dir>/sheets.json: {"<sheet>": {"grid": [columns, rows], "cells": ["<sprite path>" | null, ...],
"ramps": [optional palette ramps for every cell]}}, the draft
<drafts dir>/<sheet>_raw.png; each icon is written to <out dir>/<sprite path>.png.
"""
from __future__ import annotations

import argparse
import json
from pathlib import Path

import numpy as np
from PIL import Image

from sprite_fit import DARK, cells, fit, keyed, lab, ramp

HERE = Path(__file__).resolve().parent
RAMPS: dict[str, list[str]] = json.loads((HERE / "palette.json").read_text())["ramps"]
MOST_RAMPS = 5
GAIN = 0.04  # a ramp joins an icon's materials while it cuts the colour error left by at least this share
SAMPLE = 3  # every third draft pixel each way is enough to name the materials


def materials(part: np.ndarray) -> list[str]:
    """The palette ramps that, chosen one by one, most cut the colour error of a draft cell's lit pixels: the body's
    ramp first, then each accent that is worth its colours (a small bright part still earns its ramp)."""
    px = part[::SAMPLE, ::SAMPLE].reshape(-1, 4)
    px = px[(px[:, 3] > 0) & (px[:, :3].max(1) > DARK)][:, :3]
    names = list(RAMPS)
    if not len(px):
        return names[:1]
    lp = lab(px)
    # each pixel's distance to the nearest shade of each ramp: pixels x ramps
    dist = np.stack([np.sqrt(((lp[:, None, :] - lab(ramp(RAMPS[n]))[None]) ** 2).sum(-1)).min(1) for n in names], 1)
    chosen: list[int] = []
    left = np.full(len(lp), np.inf)
    while len(chosen) < MOST_RAMPS:
        totals = np.minimum(left[:, None], dist).sum(0)
        best = int(np.argmin(totals))
        if chosen and (best in chosen or left.sum() - totals[best] < GAIN * left.sum()):
            break
        chosen.append(best)
        left = np.minimum(left, dist[:, best])
    return [names[i] for i in chosen]


def fit_sheet(drafts: Path, sheet: str, spec: dict) -> dict[str, Image.Image]:
    out = {}
    for sprite, part in zip(spec["cells"], cells(keyed(drafts / f"{sheet}_raw.png"), *spec["grid"])):
        if sprite is None:
            continue
        if part is None:
            raise SystemExit(f"{sheet}: no drawing in the cell for {sprite}")
        names = spec.get("ramps") or materials(part)   # a sheet may fix its ramps, so a redrawn cell matches its set
        out[sprite] = fit(part, [ramp(RAMPS[n]) for n in names])
    return out


def preview(path: Path, icons: dict[str, Image.Image], cols: int = 10, scale: int = 6) -> None:
    """Each icon at 1x and enlarged, on a dark slot, as the style guide says to judge them."""
    cw, ch = 16 * scale + 30, 16 * scale + 8
    im = Image.new("RGBA", (cols * cw, -(-len(icons) // cols) * ch), (46, 40, 34, 255))
    for i, one in enumerate(icons.values()):
        x, y = (i % cols) * cw + 4, (i // cols) * ch + 4
        im.alpha_composite(one.resize((16 * scale, 16 * scale), Image.NEAREST), (x, y))
        im.alpha_composite(one, (x + 16 * scale + 6, y))
    im.save(path)


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("drafts", type=Path)
    ap.add_argument("out", type=Path)
    ap.add_argument("--sheet", type=Path, help="also write a preview of every icon")
    args = ap.parse_args()
    icons: dict[str, Image.Image] = {}
    for sheet, spec in json.loads((args.drafts / "sheets.json").read_text()).items():
        if sheet.startswith("_"):   # "_doc" and the like are notes
            continue
        if not (args.drafts / f"{sheet}_raw.png").exists():   # not drawn yet: its icons stay as they are
            print(f"{sheet}: no draft yet, skipped")
            continue
        icons.update(fit_sheet(args.drafts, sheet, spec))
    for sprite, im in icons.items():
        p = args.out / f"{sprite}.png"
        p.parent.mkdir(parents=True, exist_ok=True)
        im.save(p)
    if args.sheet:
        preview(args.sheet, icons)
    print(f"{len(icons)} whole icons written to {args.out}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
