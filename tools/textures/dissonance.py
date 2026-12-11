#!/usr/bin/env python3
"""The Dissonance's ground and the two things that hold its front (#3003), drawn by pixel_style's rules:

    python3 tools/textures/dissonance.py

The palette is the Splinter Matriarch's (docs/bosses/03-splinter-matriarch.md § Palette): the Dissonance's stone is
her chitin ink-violet, and soured Resonance glints in it as cloudy lilac shardglass. Blocks (with LabPBR _n/_s maps),
in mods/exile-frontier/src/main/resources/assets/exile_frontier/textures/block/:
- sour_soil: mauve-brown crumbs, darker clods, a few shardglass grains.
- sour_turf_top / sour_turf_side: grey-violet withered turf; the side hangs a ragged fringe over sour soil.
- sour_stone: chitin ink-violet clumps cut by two lilac-lipped cracks (Resonance soured in the rock).
- bellbronze_edging: bell-metal strips, a riveted band in running courses: the order's tune-keeping trim.
- chime_lily_plant: a cross sprite of two stems hung with small pale bells, Resonance-white at the mouth.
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
# The sour ground's own ramps, darkest first: soil a soured mauve-brown, turf a grey-violet gone dull.
RAMPS["sour_soil"] = ["1c1420", "2a1f2e", "3a2b3e", "4b3a50", "5e4a63", "735d78", "8a7390"]
RAMPS["sour_turf"] = ["2a2236", "3b3049", "4f4361", "655878", "7c6f8e", "948aa6"]
N = ps.N
ALL = np.ones((N, N), bool)


def sour_soil() -> ps.Canvas:
    c = ps.Canvas("sour_soil")
    c.set(ALL, ps.clumps(3301, [1, 2, 3, 4, 5], [1, 3, 5, 3, 1], grain=1))
    grains = np.zeros((N, N), bool)
    for x, y in ps.rng(3302).integers(0, N, (4, 2)):
        grains[y, x] = True
    c.set(grains, 3, "shardglass")
    return c


def turf_top() -> ps.Canvas:
    c = ps.Canvas("sour_turf")
    c.set(ALL, ps.clumps(3311, [1, 2, 3, 4], [2, 5, 4, 2], grain=0.6))
    return c


def turf_side() -> ps.Canvas:
    c = sour_soil()
    hang = ps.rng(3312).integers(2, 5, N)  # the fringe's depth in each column
    fringe = np.array([[y < hang[x] for x in range(N)] for y in range(N)])
    c.set(fringe, ps.clumps(3313, [3, 4, 5], [3, 5, 2], grain=0.5), "sour_turf")
    lip = np.array([[y == hang[x] - 1 for x in range(N)] for y in range(N)])
    c.shift(lip, -1, 1)  # the fringe's ragged edge in shadow
    return c


def sour_stone() -> tuple[ps.Canvas, np.ndarray]:
    c = ps.Canvas("violet_chitin")
    c.set(ALL, ps.clumps(3321, [1, 2, 3, 4], [2, 5, 4, 1], grain=1))
    veins = ps.crack(c, [(1, 3), (5, 5), (8, 4), (11, 8)], groove=0, lip_by=-1)
    veins |= ps.crack(c, [(9, 13), (12, 12), (15, 14)], groove=0, lip_by=-1)
    glow = np.roll(veins, -1, 0) & ~veins  # the lilac lip above each vein
    c.set(glow, 2, "shardglass")
    return c, glow


def bellbronze_edging() -> ps.Canvas:
    c = ps.Canvas("bellbronze")
    label, joint = ps.courses([(4, [16], 0), (4, [8, 8], 4), (4, [16], 0), (4, [8, 8], 4)])
    c.set(ALL, ps.clumps(3331, [3, 4, 5], [2, 5, 2], grain=1))
    ps.bevel(c, label, top=+2, left=+1, bottom=-2, lo=1, hi=6)
    c.set(joint, 0)
    rivets = np.zeros((N, N), bool)
    for x, y in ((3, 1), (12, 1), (7, 9), (15, 9)):
        rivets[y, x] = True
    c.set(rivets, 6)
    return c


LILY = [
    "................",
    "....bb......bb..",
    "...bBBb....bBBb.",
    "...bwwb....bwwb.",
    "....ss......s...",
    ".....s.....s....",
    ".bb..s....s.....",
    "bBBb.s...s..bb..",
    "bwwb..s.s..bBBb.",
    ".s....s.s..bwwb.",
    "..s...sss...s...",
    "...s..ss...s....",
    "....s.ss..s.....",
    ".....sss.s......",
    "......sss.......",
    "......ss........",
]


def chime_lily() -> tuple[ps.Canvas, np.ndarray]:
    c = ps.Canvas("foliage", 3)
    c.clear(ALL)
    m = ps.stamp(LILY)
    for ch, (mat, shade) in {"s": ("foliage", 3), "b": ("shardglass", 1), "B": ("shardglass", 3),
                             "w": ("resonance", 5)}.items():
        c.set(m[ch], shade, mat)
        c.alpha[m[ch]] = 255
    stems = m["s"]
    c.shift(stems & np.roll(stems, 1, 1), +1, 1)  # light from the left along the stems
    return c, m["w"]


def save(name: str, c: ps.Canvas, kind: str, glow: np.ndarray | None = None) -> None:
    img = c.render(RAMPS)
    OUT.mkdir(parents=True, exist_ok=True)
    img.save(OUT / f"{name}.png")
    n, s = maps(img, kind, glow)
    n.save(OUT / f"{name}_n.png")
    s.save(OUT / f"{name}_s.png")


def main() -> None:
    save("sour_soil", sour_soil(), "stone")
    save("sour_turf_top", turf_top(), "stone")
    save("sour_turf_side", turf_side(), "stone")
    stone, glow = sour_stone()
    save("sour_stone", stone, "stone", glow)
    save("bellbronze_edging", bellbronze_edging(), "metal")
    lily, mouths = chime_lily()
    save("chime_lily_plant", lily, "stone", mouths)
    print("dissonance textures written to", OUT)


if __name__ == "__main__":
    main()
