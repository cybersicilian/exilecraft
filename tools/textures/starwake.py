#!/usr/bin/env python3
"""The Starwake's alien block set (#2288; docs/progression/eldritch-end.md), drawn by pixel_style's rules:

    python3 tools/textures/starwake.py

Palette (Ian's 2026-12-05 eldritch-end card): the outside palette — bruised violet, bone white, oil-slick iridescence,
and cold glowing cyan; never black-and-red, never a recolour of End stone. Blocks (with LabPBR _n/_s maps), written to
mods/exile-frontier/src/main/resources/assets/exile_frontier/textures/block/:
- starwake_loam: bruised-violet alien soil with bone-white dust grains and dark oil-slick clods.
- starwake_crust_top / starwake_crust_side: bruised violet crust webbed with bone-white ridges and cold glowing cyan
  pores; the side drapes an iridescent fringe over Starwake loam.
- starwake_slate: dark oil-slick iridescent slate broken by angular bone-white seams and cold glowing cyan fissures.
- starwake_tendril: cross sprite of wrong-geometry branching bone-white stalks tipped with cold glowing cyan nodes.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).parent))
import pixel_style as ps  # noqa: E402
from pbr import maps  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "mods/exile-frontier/src/main/resources/assets/exile_frontier/textures/block"
RAMPS: dict[str, list[str]] = dict(json.loads((Path(__file__).parent / "palette.json").read_text())["ramps"])

# Outside palette ramps, darkest first (docs/progression/eldritch-end.md):
# bruised violet, oil-slick iridescence (indigo-teal-plum), bone white, cold glowing cyan.
RAMPS["bruised_violet"] = ["181026", "27193c", "3a2556", "513572", "6a4c8e", "8669ab"]
RAMPS["oil_slick"] = ["10141c", "1a2232", "23354a", "2b4d5e", "3e6678", "5c7d96", "8498b8"]
RAMPS["outside_bone"] = ["6c6874", "8f8a96", "b5b1bc", "d5d2db", "eae8ef", "f7f6fa"]
RAMPS["cold_cyan"] = ["124658", "1e738c", "2ea8bf", "4ed9ea", "86f4ff", "d0fbff"]

N = ps.N
ALL = np.ones((N, N), bool)


def starwake_loam() -> tuple[ps.Canvas, np.ndarray]:
    c = ps.Canvas("bruised_violet")
    c.set(ALL, ps.clumps(8801, [0, 1, 2, 3, 4], [2, 4, 5, 3, 1], grain=1))
    slick = ps.clumps(8802, [0, 1, 2, 3], [5, 3, 1, 1], grain=0) >= 2
    c.set(slick, ps.clumps(8803, [1, 2, 3, 4], [2, 4, 3, 1], grain=1), "oil_slick")
    bone = np.zeros((N, N), bool)
    for x, y in ps.rng(8804).integers(0, N, (6, 2)):
        bone[y, x] = True
    c.set(bone, 3, "outside_bone")
    glow = np.zeros((N, N), bool)
    for x, y in ps.rng(8805).integers(0, N, (2, 2)):
        glow[y, x] = True
    c.set(glow, 4, "cold_cyan")
    return c, glow


def starwake_crust_top() -> tuple[ps.Canvas, np.ndarray]:
    c = ps.Canvas("bruised_violet")
    c.set(ALL, ps.clumps(8811, [1, 2, 3, 4], [2, 5, 4, 2], grain=0.8))
    slick = ps.clumps(8812, [0, 1, 2, 3], [4, 3, 2, 1], grain=0.6) >= 2
    c.set(slick, ps.clumps(8813, [2, 3, 4, 5], [2, 4, 3, 1], grain=0.6), "oil_slick")
    # Wrong-geometry angular bone-white ridges cutting across the crust
    ridge = ps.path([(1, 2), (5, 2), (6, 6), (11, 6), (14, 10)]) | ps.path([(2, 13), (7, 11), (10, 14)])
    c.set(ridge, 3, "outside_bone")
    c.set(np.roll(ridge, 1, 0) & ~ridge, 1, "bruised_violet")  # crisp drop shadow under ridge
    pores = np.zeros((N, N), bool)
    for x, y in ((4, 4), (10, 3), (12, 11), (3, 10), (8, 8)):
        pores[y, x] = True
    c.set(pores, 4, "cold_cyan")
    return c, pores


def starwake_crust_side() -> tuple[ps.Canvas, np.ndarray]:
    c, glow = starwake_loam()
    hang = ps.rng(8821).integers(3, 7, N)
    fringe = np.array([[y < hang[x] for x in range(N)] for y in range(N)])
    c.set(fringe, ps.clumps(8822, [2, 3, 4, 5], [2, 4, 3, 1], grain=0.6), "oil_slick")
    # Bone-white teeth along the hanging rim
    lip = np.array([[y == hang[x] - 1 for x in range(N)] for y in range(N)])
    teeth = lip & (np.arange(N)[None, :] % 3 == 0)
    c.set(teeth, 4, "outside_bone")
    pores = np.zeros((N, N), bool)
    for x, y in ((2, 1), (7, 2), (13, 1)):
        pores[y, x] = True
    c.set(pores, 4, "cold_cyan")
    return c, glow | pores


def starwake_slate() -> tuple[ps.Canvas, np.ndarray]:
    c = ps.Canvas("oil_slick")
    label, seams = ps.cells(8831, 6)
    c.set(ALL, ps.clumps(8832, [0, 1, 2, 3], [2, 5, 4, 2], grain=1))
    ps.per_unit(c, label, 8833, (-1, 0, 0, 1))
    ps.bevel(c, label, top=+1, left=+1, bottom=-1, right=-1, lo=0, hi=5)
    # Bruised-violet plates mixed into the oil-slick slate
    violet_plate = (label % 3 == 0) & ~seams
    c.set(violet_plate, ps.clumps(8834, [1, 2, 3], [3, 4, 2], grain=1), "bruised_violet")
    # Angular bone-white fracture & cold glowing cyan core
    vein = ps.crack(c, [(1, 2), (4, 6), (9, 5), (13, 9), (14, 14)], groove=0, lip_by=-1)
    vein |= ps.crack(c, [(2, 12), (6, 11), (8, 14)], groove=0, lip_by=-1)
    lip = np.roll(vein, -1, 0) & ~vein
    c.set(lip, 3, "outside_bone")
    c.set(vein, 4, "cold_cyan")
    return c, vein


TENDRIL = [
    "................",
    "......cc........",
    ".....cCCc.......",
    "......bb....cc..",
    "..cc...b...cCCc.",
    ".cCCc..B....bb..",
    "..bb...b...b....",
    "...b..Bb..Bb....",
    "...B..bB..b.....",
    "....b.bB.b......",
    "....BbbBbb......",
    ".....vBbv.......",
    ".....vBBv.......",
    "....vvBBvv......",
    "....vvbbvv......",
    ".....vvvv.......",
]


def starwake_tendril() -> tuple[ps.Canvas, np.ndarray]:
    c = ps.Canvas("outside_bone", 3)
    c.clear(ALL)
    m = ps.stamp(TENDRIL)
    for ch, (mat, shade) in {
        "v": ("bruised_violet", 2),
        "b": ("outside_bone", 2),
        "B": ("outside_bone", 4),
        "c": ("cold_cyan", 3),
        "C": ("cold_cyan", 5),
    }.items():
        c.set(m[ch], shade, mat)
        c.alpha[m[ch]] = 255
    return c, m["c"] | m["C"]


def save(name: str, c: ps.Canvas, kind: str, glow: np.ndarray | None = None) -> None:
    img = c.render(RAMPS)
    OUT.mkdir(parents=True, exist_ok=True)
    img.save(OUT / f"{name}.png")
    n, s = maps(img, kind, glow)
    n.save(OUT / f"{name}_n.png")
    s.save(OUT / f"{name}_s.png")


def main() -> None:
    loam, loam_glow = starwake_loam()
    save("starwake_loam", loam, "stone", loam_glow)
    top, top_glow = starwake_crust_top()
    save("starwake_crust_top", top, "stone", top_glow)
    side, side_glow = starwake_crust_side()
    save("starwake_crust_side", side, "stone", side_glow)
    slate, slate_glow = starwake_slate()
    save("starwake_slate", slate, "stone", slate_glow)
    tendril, tendril_glow = starwake_tendril()
    save("starwake_tendril", tendril, "stone", tendril_glow)
    print("starwake textures written to", OUT)


if __name__ == "__main__":
    main()
