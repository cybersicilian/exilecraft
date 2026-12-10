#!/usr/bin/env python3
"""Rockhounding specimens (#830, #315): each mineral's own face, drawn by pixel_style's rules on palette.json ramps.

A specimen is a small lump (models/block/specimen.json) whose faces sample the texture's middle (x 4-11, y 4-11),
so each design keeps its tell-tale there, and still tiles. Each mineral is told apart by the habit a rockhound knows
it by, not by colour alone:
- pyrite_cube: brassy cubes of uneven size, each face striated, neighbours' striations at right angles.
- quartz_point: milky prism faces, each lit on its left edge, crossed by quartz's horizontal striations.
- malachite: concentric bands of light and dark green, wobbling as real banding does.
- geode_nodule: a knobbly grey-brown rind of bumps and pits (the nodule uncracked: what you find is the rock).
- fossil: an ammonite in bone, its coil a spiral groove and its outer whorl ribbed, set in bedded sandstone.
- beryl_crystal: green hexagonal prism faces striated lengthwise, the faces' edges bright.
- rough_opal: wood opal from a petrified heart (#2063): grey-brown wood grain gone to stone, threaded with milky opal
  seams along the grain, and in the seams the opal's play of colour, a green, a blue and a fire fleck.
- rough_jet: jet in the peat face (#1806): a black lump with a glassy lustre, its conchoidal ripples spreading from a
  strike at the top left, lit along its top and left rim and with one glint, sitting in brown peat laid in beds.

    python3 tools/textures/specimens.py                  # write the textures
    python3 tools/textures/specimens.py --sheet <png>    # also a sheet: each at 8x, tiled 3x3, and on its lump
    python3 tools/textures/specimens.py --check          # exit 1 if any output is stale
"""
from __future__ import annotations

import argparse
import io
import json
import sys
from pathlib import Path
from typing import Callable

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
from pixel_style import N, Canvas, bevel, cells, clumps, courses, rings, rng, streaks  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/block"
RAMPS: dict[str, list[str]] = json.loads((Path(__file__).parent / "palette.json").read_text())["ramps"]
YY, XX = np.mgrid[0:N, 0:N]


def pyrite_cube() -> Canvas:
    c = Canvas("pyrite", 3)
    label, joint = courses([(6, [7, 5, 4], 1), (5, [4, 6, 6], 3), (5, [6, 5, 5], 0)])
    c.set(~joint, clumps(8301, [2, 3, 4], [2, 5, 2]))
    for u in np.unique(label[label > 0]):  # striations: across on one cube, down on the next
        m = label == u
        c.shift(m & (((YY if u % 2 else XX) % 2) == 0), -1, 1)
    bevel(c, label, top=+2, left=+1, bottom=-1, right=-1, lo=1, hi=6)
    c.set(joint, 1)
    return c


def quartz_point() -> Canvas:
    c = Canvas("quartz", 3)
    label, joint = courses([(N, [4, 5, 3, 4], 2)])  # tall prism faces, each a column
    c.set(~joint, streaks(8401, 0, [2, 3, 4], [1, 4, 2], run=(3, 8)))
    c.shift(~joint & ((YY % 4) == 1), -1, 1)  # horizontal striations across every face
    bevel(c, label, top=0, left=+2, bottom=0, right=-1, lo=1, hi=5)
    c.set(joint, 1)
    return c


def malachite() -> Canvas:
    c = Canvas("malachite", 3)
    wob = clumps(8501, [0, 1, 2], [1, 2, 1], grain=2) * 0.45
    d = rings(7.5, 8.0, p=2.2) + wob
    band = np.floor(d / 1.35).astype(int)
    shade = np.array([1, 3, 5, 2, 4, 1, 3, 5, 2, 4, 2])
    c.idx[:] = shade[np.clip(band, 0, len(shade) - 1)]
    c.shift(clumps(8502, [0, 1], [5, 1]) == 1, 1, 0, 5)
    return c


def geode_nodule() -> Canvas:
    c = Canvas("stone", 3)
    label, border = cells(8601, 5)
    c.set(label > 0, clumps(8602, [2, 3, 3], [1, 4, 2], grain=2))
    bevel(c, label, top=+1, left=+1, bottom=-1, right=0, lo=1, hi=5)
    c.set(border, 1)
    pits = (rng(8603).random((N, N)) < 0.03) & (label > 0)
    c.set(pits, 1)
    c.shift(np.roll(np.roll(pits, -1, 0), -1, 1) & (label > 0), -1, 1)  # each pit's lip, above-left
    return c


def ammonite(cx: float = 8.0, cy: float = 8.0, outer: float = 5.4, turn: float = 2.2) -> tuple[np.ndarray, ...]:
    """(shell, spiral groove, ribs) masks: a disc, an Archimedean groove coiling in at `turn` px a whorl, and
    short radial ribs across the outer whorl."""
    dx, dy = XX - cx, YY - cy
    r, th = np.hypot(dx, dy), np.arctan2(dy, dx) % (2 * np.pi)
    shell = r <= outer
    # distance to the nearest arm of r = turn * (th / 2pi + k)
    k = np.round(r / turn - th / (2 * np.pi))
    groove = shell & (np.abs(r - turn * (th / (2 * np.pi) + k)) < 0.45) & (r > 0.8) & (r < outer - 0.9)
    ribs = shell & ~groove & (r > outer - 2.0) & (np.abs(((th * 10 / (2 * np.pi)) % 1) - 0.5) < 0.12)
    return shell, groove, ribs


def fossil() -> Canvas:
    c = Canvas("sandstone", 3)
    c.set(np.ones((N, N), bool), streaks(8701, 1, [2, 3, 4], [2, 5, 2], run=(3, 9)))
    c.shift((YY % 5) == 4, -1, 1)  # bedding planes
    shell, groove, ribs = ammonite()
    lit = np.where(XX + YY < 15, 5, np.where(XX + YY < 19, 4, 3))
    c.set(shell, lit, "bone")
    c.set(ribs, lit - 1, "bone")
    c.set(groove, 1, "bone")
    edge = shell & ~(np.roll(shell, -1, 0) & np.roll(shell, -1, 1))
    c.shift(edge, -1, 1)
    shadow = np.roll(np.roll(shell, 1, 0), 1, 1) & ~shell  # the shell stands proud of the matrix
    c.set(shadow, 1, "sandstone")
    return c


def beryl_crystal() -> Canvas:
    c = Canvas("beryl", 3)
    label, joint = courses([(N, [5, 4, 4, 3], 1)])
    c.set(~joint, streaks(8801, 0, [2, 3, 4], [1, 3, 2], run=(4, 10)))
    c.shift(~joint & ((XX % 2) == 0) & (label % 2 == 1), -1, 1)  # striations along the prism
    bevel(c, label, top=0, left=+2, bottom=0, right=-1, lo=1, hi=6)
    c.set(joint, 0)
    return c


def rough_opal() -> Canvas:
    c = Canvas("wood", 2)
    c.set(np.ones((N, N), bool), streaks(8901, 0, [1, 2, 3], [2, 5, 2], run=(4, 12)))  # the grain, gone to stone
    c.shift((XX % 5) == 0, -1, 1)  # growth lines down the grain
    sway = np.round(np.sin(YY / 2.6 + 1.0) * 1.2).astype(int)
    seam = (((XX - sway) % 7 == 3) | ((XX - sway) % 7 == 4)) & (rng(8902).random((N, N)) < 0.85)
    c.set(seam, np.where(XX + YY < 16, 5, 4), "quartz")  # milky opal along the grain, lit from the top left
    c.set(np.roll(seam, 1, 1) & ~seam, 1, "wood")  # each seam sits in its crack
    fire = rng(8903).random((N, N))
    c.set(seam & (fire < 0.10), 5, "beryl")
    c.set(seam & (fire >= 0.10) & (fire < 0.18), 5, "sapphire")
    c.set(seam & (fire >= 0.18) & (fire < 0.23), 3, "ember")
    return c


def rough_jet() -> Canvas:
    c = Canvas("peat", 3)
    c.set(np.ones((N, N), bool), streaks(9001, 1, [2, 3, 4], [2, 5, 2], run=(3, 9)))  # peat laid down in beds
    c.shift((YY % 4) == 3, -1, 1)  # partings between the beds
    lump = rings(8.0, 8.5, p=2.0) + clumps(9002, [0, 1], [3, 2], grain=2) * 0.6 < 5.0
    c.set(lump, 1, "carbon")
    ripple = lump & ((np.floor(rings(5.5, 6.0, p=2.0) / 1.6).astype(int) % 2) == 1)  # conchoidal fracture
    c.set(ripple, 2, "carbon")
    rim = lump & (~np.roll(lump, 1, 0) | ~np.roll(lump, 1, 1))  # the lump's top and left edge catch the light
    c.set(rim, 5, "carbon")
    c.set(lump & (rings(6.5, 6.5, p=2.0) < 1.2), 6, "carbon")  # the glassy glint that tells jet from coal
    c.set(np.roll(np.roll(lump, 1, 0), 1, 1) & ~lump, 0, "peat")  # it stands proud of the peat
    return c


DESIGNS: dict[str, Callable[[], Canvas]] = {
    "specimen_pyrite_cube": pyrite_cube, "specimen_quartz_point": quartz_point, "specimen_malachite": malachite,
    "specimen_geode_nodule": geode_nodule, "specimen_fossil": fossil, "specimen_beryl_crystal": beryl_crystal,
    "specimen_rough_opal": rough_opal, "specimen_rough_jet": rough_jet,
}


def png(im: Image.Image) -> bytes:
    buf = io.BytesIO()
    im.save(buf, "PNG")
    return buf.getvalue()


def sheet(imgs: dict[str, Image.Image], path: Path) -> None:
    """Per specimen: 8x, a 3x3 tile at 3x, and the lump's sampled middle (x 4-11, y 4-11) at 8x."""
    out = Image.new("RGBA", (128 + 144 + 64 + 40, len(imgs) * 152 + 8), (46, 40, 34, 255))
    for j, im in enumerate(imgs.values()):
        y = 8 + j * 152
        out.paste(im.resize((128, 128), Image.NEAREST), (8, y))
        tile = Image.new("RGBA", (48, 48))
        for k in range(9):
            tile.paste(im, (k % 3 * 16, k // 3 * 16))
        out.paste(tile.resize((144, 144), Image.NEAREST), (144, y))
        out.paste(im.crop((4, 4, 12, 12)).resize((64, 64), Image.NEAREST), (296, y))
    out.save(path)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet", type=Path)
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    imgs = {name: fn().render(RAMPS) for name, fn in DESIGNS.items()}
    stale = [n for n, im in imgs.items() if args.check and (not (OUT / f"{n}.png").exists()
                                                            or (OUT / f"{n}.png").read_bytes() != png(im))]
    if not args.check:
        for name, im in imgs.items():
            (OUT / f"{name}.png").write_bytes(png(im))
    if args.sheet:
        sheet(imgs, args.sheet)
    if stale:
        sys.exit(f"{len(stale)} stale, e.g. {stale[0]}")
    print("specimens up to date" if args.check else f"wrote {len(imgs)} specimen textures")


if __name__ == "__main__":
    main()
