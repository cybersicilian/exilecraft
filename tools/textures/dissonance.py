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

The look pass (2026-12-11, "the dissonance is terribly bland"): what grows on the sour ground.
- sour_shardglass: soured shardglass grown solid (spires, glassed trees): cloudy lilac facets, each lit top-left and
  shadowed bottom-right, cut by dark violet seams, a few Resonance-white glints (the emissive mask).
- shardglass_cluster: a cross sprite of lilac blades, tallest in the middle, Resonance-white at the tips (#3296's
  cluster; it wore amethyst's until now).
- swell_vent_top / _top_drawing / _side: a sour stone collar round a ring of shardglass lips about a dark throat; drawing,
  the throat glows Resonance-white. The side is sour stone with lilac seams climbing to the lip.

The chasm ramp (2026-12-12): lilac at the surface, blood ruby in the chasms and arteries, the biters' palette at
their deepest ends (SourVeins.java).
- sour_vein: blood-ruby stone (#6b0f1a to #a3192e) in clumps, shot through with dark branching veins, each with a
  brighter lip above it: the chasm and artery lining.
- vein_bulb: a swelling of ruby-to-rose membrane round a bright core (the emissive mask), dark veins running into it
  from the edges; the arteries' light.
- hive_crust: umber chitin plates over packed mud, each plate lit top-left, dried ochre resin on a few, pale bone
  flecks in the seams: where the arteries open into the biters' burrows.

The variety pass (2026-12-14, Ian: "ugly and disjointed with repetitive textures"): `python3 tools/textures/dissonance.py
ground` writes only the ground and chasm blocks, each in several drawings (`sour_stone`, `sour_stone_1` ...) that the
blockstates pick between at random and turn, so no crack, grain or plate lands on the same texel of every block. A
feature that would run off the tile's edge is kept inside it, since a neighbour is now a different drawing. The ramps
share an undertone: the vein's dark lines are the stone's ink-violet, one stone drawing in sixteen carries a ruby
thread, and one crust drawing has ruby in its seams, so each layer of the ramp shows in the one above it.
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
RAMPS["sour_soil"] = ["1a1322", "281e32", "372a45", "473858", "59486b", "6d5b80", "847297"]
RAMPS["sour_turf"] = ["2a2238", "3a304c", "4c4164", "60557b", "766b91", "8f85a9"]
# The chasm ramp: blood ruby (the lining's #6b0f1a to #a3192e at its heart), the bulbs' ruby-to-rose flesh, and the
# biters' umber chitin over packed mud.
RAMPS["blood_ruby"] = ["1c0306", "33060c", "4d0a13", "6b0f1a", "861426", "a3192e", "bf3242"]
RAMPS["vein_flesh"] = ["5a0c17", "7f1222", "a3192e", "c8344a", "e2667a", "f6a6b2", "fde3e7"]
RAMPS["hive_umber"] = ["1d130b", "2e1f12", "433019", "5a4122", "71532c", "8a6838"]
RAMPS["vein_ink"] = ["1f0718", "2e0d22", "43163a"]  # ruby gone to the stone's violet: the dark lines in the vein
RAMPS["packed_mud"] = ["2a1f18", "3d2e23", "54402f", "6b523c"]
N = ps.N
ALL = np.ones((N, N), bool)


def sour_soil(v: int = 0) -> ps.Canvas:
    c = ps.Canvas("sour_soil")
    c.set(ALL, ps.clumps(3301 + 40 * v, [1, 2, 3, 4, 5], [1, 4, 5, 3, 0.6], grain=1))
    grains = np.zeros((N, N), bool)
    for x, y in ps.rng(3302 + 40 * v).integers(0, N, ((3, 1, 0, 2)[v % 4], 2)):
        grains[y, x] = True
    c.set(grains, 2, "shardglass")
    if v % 4 == 2:  # a clod of the stone showing through
        c.set(ps.clumps(3303, [0, 1], [11, 1], grain=2) == 1, 3, "violet_chitin")
    return c


def turf_top(v: int = 0) -> ps.Canvas:
    c = ps.Canvas("sour_turf")
    c.set(ALL, ps.clumps(3311 + 40 * v, [1, 2, 3, 4], [2, 5, 4, 1.2], grain=(0.6, 1, 0.6, 1)[v % 4]))
    if v % 4 == 1:  # a few pale dead blades
        blades = ps.clumps(3314, [0, 1], [30, 1], grain=0) == 1
        c.set(blades, 5)
    if v % 4 == 3:  # worn through to the soil
        c.set(ps.clumps(3315, [0, 1], [9, 1], grain=2) == 1, 3, "sour_soil")
    return c


def turf_side(v: int = 0) -> ps.Canvas:
    c = sour_soil(v)
    hang = ps.rng(3312 + 40 * v).integers(2, 5, N)  # the fringe's depth in each column
    fringe = np.array([[y < hang[x] for x in range(N)] for y in range(N)])
    c.set(fringe, ps.clumps(3313 + 40 * v, [3, 4, 5], [3, 5, 2], grain=0.5), "sour_turf")
    lip = np.array([[y == hang[x] - 1 for x in range(N)] for y in range(N)])
    c.shift(lip, -1, 1)  # the fringe's ragged edge in shadow
    return c


# Each stone drawing's cracks, kept clear of the tile's edge: none, one, two short ones, none (pitted), a ruby thread.
STONE_CRACKS = [
    [],
    [[(3, 4), (6, 6), (9, 5), (11, 8)]],
    [[(9, 3), (11, 5), (12, 8)], [(3, 10), (5, 12), (8, 12)]],
    [],
    [[(4, 11), (6, 9), (9, 9), (11, 6), (12, 4)]],
]


def sour_stone(v: int = 0) -> tuple[ps.Canvas, np.ndarray]:
    c = ps.Canvas("violet_chitin")
    c.set(ALL, ps.clumps(3321 + 40 * v, [1, 2, 3, 4], [3, 6, 3.5, 0.6], grain=1))
    veins = np.zeros((N, N), bool)
    for pts in STONE_CRACKS[v % len(STONE_CRACKS)]:
        veins |= ps.crack(c, pts, groove=0, lip_by=-1)
    glow = np.roll(veins, -1, 0) & ~veins  # the lip above each vein
    if v % len(STONE_CRACKS) == 4:
        c.set(veins, 3, "blood_ruby")      # the chasm's ruby, threading up into the surface stone
        c.set(glow, 1, "vein_ink")
        return c, np.zeros((N, N), bool)
    if v % len(STONE_CRACKS) == 3:
        c.set(ps.clumps(3323, [0, 1], [24, 1], grain=0) == 1, 0)  # pits
    glow &= ps.clumps(3322 + v, [0, 1], [1, 2], grain=1) == 1       # the lilac lip is broken, not a ruled line
    c.set(glow, 1, "shardglass")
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


def sour_shardglass(v: int = 0) -> tuple[ps.Canvas, np.ndarray]:
    c = ps.Canvas("shardglass", 2)
    label, seams = ps.cells(3341 + 40 * v, (7, 5, 9)[v % 3])
    c.set(ALL, ps.clumps(3342 + 40 * v, [0, 1, 2], [2, 5, 3], grain=2))
    ps.per_unit(c, label, 3343 + 40 * v, (-1, 0, 0, 1))
    ps.bevel(c, label, top=+2, left=+1, bottom=-1, right=-1, lo=0, hi=4)
    c.set(seams, 3, "violet_chitin")
    glints = np.zeros((N, N), bool)
    for x, y in ps.rng(3344 + 40 * v).integers(0, N, ((5, 2, 3)[v % 3], 2)):
        if not seams[y, x]:
            glints[y, x] = True
    c.set(glints, 5, "resonance")
    return c, glints


CLUSTER = [
    "................",
    ".......w........",
    ".......B........",
    "......bBb.......",
    "..w...bBb...w...",
    "..B...bBb...B...",
    "..bb..bBb..bB...",
    "..bB..bBb..bB...",
    "...bB.bBb.bB....",
    "...bB.bBb.bB.w..",
    "....bBbBbbB..B..",
    ".w..bBbBbbB.bB..",
    ".B..dbbBbbBbB...",
    "..bBdbbBbbbB....",
    "...ddbbbbbbd....",
    "....dddddddd....",
]


def shardglass_cluster() -> tuple[ps.Canvas, np.ndarray]:
    c = ps.Canvas("shardglass", 2)
    c.clear(ALL)
    m = ps.stamp(CLUSTER)
    for ch, (mat, shade) in {"b": ("shardglass", 2), "B": ("shardglass", 4), "d": ("violet_chitin", 4),
                             "w": ("resonance", 5)}.items():
        c.set(m[ch], shade, mat)
        c.alpha[m[ch]] = 255
    return c, m["w"]


def swell_vent_top(drawing: bool) -> tuple[ps.Canvas, np.ndarray]:
    c, _ = sour_stone()
    d = ps.rings(7.5, 7.5, 2.0)
    lips = (d >= 3.2) & (d < 4.6)
    throat = d < 3.2
    c.set(lips, ps.clumps(3351, [2, 3, 4], [2, 4, 2], grain=0), "shardglass")
    c.shift(lips & (np.mgrid[0:N, 0:N][0] > 8), -1, 0)  # the lower lip in shadow
    glow = np.zeros((N, N), bool)
    if drawing:
        c.set(throat, np.clip(6 - (d * 1.6).astype(int), 2, 6), "resonance")
        glow = throat
    else:
        c.set(throat, np.clip((d * 0.9).astype(int), 0, 2), "violet_chitin")
    return c, glow


def swell_vent_side() -> ps.Canvas:
    c, _ = sour_stone()
    seams = ps.path([(4, 15), (5, 11), (4, 7), (6, 3), (6, 0)]) | ps.path([(11, 15), (12, 10), (10, 6), (11, 0)])
    c.set(seams, 2, "shardglass")
    c.set(np.zeros((N, N), bool) | (np.mgrid[0:N, 0:N][0] < 2), 3, "shardglass")  # the lip's edge
    return c


# Each vein drawing's dark lines, inside the tile: a trunk and its branches.
VEIN_LINES = [
    [[(3, 2), (5, 4), (4, 7), (7, 10), (6, 13)], [(5, 4), (9, 5), (12, 3)], [(7, 10), (11, 9), (13, 11)]],
    [[(12, 2), (10, 5), (11, 8), (8, 11), (9, 13)], [(10, 5), (6, 4), (3, 6)]],
    [[(2, 8), (5, 7), (8, 9), (11, 8), (13, 10)], [(8, 9), (7, 12), (9, 14)], [(5, 7), (6, 3)]],
    [[(4, 12), (6, 10), (6, 7), (9, 5)]],
]


def sour_vein(v: int = 0) -> ps.Canvas:
    c = ps.Canvas("blood_ruby")
    c.set(ALL, ps.clumps(3361 + 40 * v, [2, 3, 4, 5], [1.5, 4, 5, 0.8], grain=2))
    if v % 4 == 3:  # the sour stone it grew through still shows
        patch = ps.clumps(3363, [0, 1], [6, 1], grain=3) == 1
        c.set(patch, ps.clumps(3364, [1, 2], [2, 3], grain=1), "vein_ink")
    veins = np.zeros((N, N), bool)
    for i, pts in enumerate(VEIN_LINES[v % 4]):
        veins |= ps.crack(c, pts, groove=0, lip_by=-1)
    lips = np.roll(veins, -1, 0) & ~veins & (c.mat == "blood_ruby")
    c.shift(lips, +1, 0, 6)                 # each vein's upper lip catches the light
    c.set(veins, 0, "vein_ink")             # the lines lean to the stone's violet, not to black
    return c


def vein_bulb() -> tuple[ps.Canvas, np.ndarray]:
    c = ps.Canvas("vein_flesh")
    c.set(ALL, ps.clumps(3371, [1, 2, 3], [2, 5, 2], grain=1))
    d = ps.rings(7.5, 7.5, 2.0)
    c.set(d < 6.0, ps.clumps(3372, [2, 3], [2, 3], grain=1))
    c.set(d < 4.2, 4)
    c.set(d < 2.6, 5)
    c.set(d < 1.2, 6)
    c.shift((d >= 4.2) & (d < 6.0) & (np.mgrid[0:N, 0:N][0] > 9), -1, 1)  # the swelling's underside in shadow
    veins = ps.path([(0, 2), (3, 4), (4, 6)]) | ps.path([(15, 1), (12, 3), (11, 5)])
    veins |= ps.path([(1, 14), (3, 12), (5, 11)]) | ps.path([(14, 15), (12, 12), (11, 11)])
    veins |= ps.path([(0, 8), (2, 8)]) | ps.path([(8, 0), (8, 2)]) | ps.path([(15, 8), (13, 9)])
    c.set(veins, 1, "blood_ruby")
    glow = d < 4.2
    return c, glow


def hive_crust(v: int = 0) -> ps.Canvas:
    c = ps.Canvas("hive_umber")
    label, seams = ps.cells(3381 + 40 * v, (6, 5, 7, 6)[v % 4])
    c.set(ALL, ps.clumps(3382 + 40 * v, [2, 3, 4], [2, 5, 2], grain=1))
    ps.per_unit(c, label, 3383 + 40 * v, (-1, 0, 0, 1))
    ps.bevel(c, label, top=+2, left=+1, bottom=-1, right=-1, lo=1, hi=5)
    c.set(seams, ps.clumps(3384 + 40 * v, [0, 1], [2, 3], grain=0), "packed_mud")
    r = ps.rng(3385 + 40 * v)
    units = np.unique(label[label > 0])
    for u in r.choice(units, (2, 0, 1, 1)[v % 4], replace=False):  # dried resin pooled on a few plates
        plate = (label == u) & (ps.clumps(int(3386 + u), [0, 1], [3, 1], grain=1) == 1)
        c.set(plate, 3, "court_ochre")
    flecks = np.zeros((N, N), bool)  # old bone pressed into the mud between the plates
    for y, x in np.argwhere(seams)[r.choice(int(seams.sum()), (5, 2, 0, 3)[v % 4], replace=False)]:
        flecks[y, x] = True
    c.set(flecks, 3, "bone")
    if v % 4 == 2:  # the artery's ruby still wet in the seams
        wet = seams & (ps.clumps(3387, [0, 1], [3, 1], grain=1) == 1)
        c.set(wet, 3, "blood_ruby")
    return c


def save(name: str, c: ps.Canvas, kind: str, glow: np.ndarray | None = None) -> None:
    img = c.render(RAMPS)
    OUT.mkdir(parents=True, exist_ok=True)
    img.save(OUT / f"{name}.png")
    n, s = maps(img, kind, glow)
    n.save(OUT / f"{name}_n.png")
    s.save(OUT / f"{name}_s.png")


def name(base: str, v: int) -> str:
    return base if v == 0 else f"{base}_{v}"


def save_ground() -> None:
    """The ground blocks in all their drawings (`ground`): what the blockstates' random variants use."""
    for v in range(4):
        save(name("sour_soil", v), sour_soil(v), "stone")
        save(name("sour_turf_top", v), turf_top(v), "stone")
    for v in range(2):
        save(name("sour_turf_side", v), turf_side(v), "stone")
    for v in range(5):
        stone, glow = sour_stone(v)
        save(name("sour_stone", v), stone, "stone", glow)
    for v in range(3):
        glass, glints = sour_shardglass(v)
        save(name("sour_shardglass", v), glass, "stone", glints)


def main() -> None:
    save_ground()
    save("bellbronze_edging", bellbronze_edging(), "metal")
    lily, mouths = chime_lily()
    save("chime_lily_plant", lily, "stone", mouths)
    cluster, tips = shardglass_cluster()
    save("shardglass_cluster", cluster, "stone", tips)
    for drawing in (False, True):
        top, glow = swell_vent_top(drawing)
        save("swell_vent_top_drawing" if drawing else "swell_vent_top", top, "stone", glow)
    save("swell_vent_side", swell_vent_side(), "stone")
    save_chasm()
    print("dissonance textures written to", OUT)


def save_chasm() -> None:
    """Only the chasm ramp: `python3 tools/textures/dissonance.py chasm` leaves the older sour textures alone."""
    for v in range(4):
        save(name("sour_vein", v), sour_vein(v), "stone")
        save(name("hive_crust", v), hive_crust(v), "stone")
    bulb, core = vein_bulb()
    save("vein_bulb", bulb, "stone", core)


if __name__ == "__main__":
    if sys.argv[1:] == ["chasm"]:
        save_chasm()
        print("chasm textures written to", OUT)
    elif sys.argv[1:] == ["ground"]:
        save_ground()
        save_chasm()
        print("ground and chasm textures written to", OUT)
    else:
        main()
