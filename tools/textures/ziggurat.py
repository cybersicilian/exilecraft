#!/usr/bin/env python3
"""The Scintillant Sands' and the ziggurat's textures (docs/ziggurat.md), drawn by pixel_style's rules from the
palette's scintillant (lilac sand), glimmer (rose-lilac crystal) and sandstone ramps:

    python3 tools/textures/ziggurat.py

Blocks (with LabPBR _n/_s maps):
- scintillant_sand: fine lilac grains with a few glints of glimmer in them.
- glimmer_crystal: a cluster of three crystal spikes for a cross model, lit from the top-left.
- ziggurat_seal: a sandstone ashlar panel cut with a glowing glyph (the gate and stair seals).
- egress_stone_side / _top / _top_lit: a sandstone pedestal; its top rune glows when the floor is cleared.
- ziggurat_ward / ziggurat_ward_cracked: faceted crystal for the ward obelisk, whole and struck.
- glyph_tile / glyph_tile_lit: the puzzle panel's tile, an ashlar cut with an eye in a lozenge, dark or burning.
- sinking_sand: the parkour floor, scintillant sand gone dark and loose, swirling where it pours away.
The trial plate (trial_plate) is modelled from egress_stone_top_lit and egress_stone_side and has no texture of its own.
Particles: glint_0..3, a white four-point twinkle swelling (the particle tints it rose to lilac).
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
import pixel_style as ps  # noqa: E402
from pbr import maps  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "mods/exile-frontier/src/main/resources/assets/exile_frontier/textures"
RAMPS: dict[str, list[str]] = json.loads((Path(__file__).parent / "palette.json").read_text())["ramps"]
N = ps.N


def scintillant_sand() -> tuple[ps.Canvas, np.ndarray]:
    c = ps.Canvas("scintillant")
    c.set(np.ones((N, N), bool), ps.clumps(4101, [1, 2, 3, 4, 5], [1, 3, 5, 3, 1], grain=0.6))
    glints = np.zeros((N, N), bool)
    for x, y in ps.rng(4102).integers(0, N, (7, 2)):
        glints[y, x] = True
    c.set(glints, 6, "glimmer")
    return c, glints


def glimmer_crystal() -> tuple[ps.Canvas, np.ndarray]:
    c = ps.Canvas("glimmer", 3)
    c.clear(np.ones((N, N), bool))
    lit = np.zeros((N, N), bool)
    for cx, top, half in ((7, 1, 1), (3, 6, 1), (12, 4, 1)):  # spikes: centre column, tip row, half width
        for y in range(top, 15):
            w = 0 if y == top else min(half, (y - top + 1) // 2)
            for x in range(cx - w, cx + w + 1):
                shade = 5 if x < cx else 4 if x == cx else 2
                if y == top:
                    shade = 6
                c.alpha[y, x] = 255
                c.idx[y, x] = shade
                lit[y, x] = True
        c.idx[top + 2, cx] = 6  # a bright fleck under each tip
    c.idx[14, :][c.alpha[14, :] > 0] = 1  # the cluster's foot in shadow
    return c, lit


def ashlar(seed: int) -> tuple[ps.Canvas, np.ndarray]:
    """A sandstone panel: one big cut block, framed by its joint."""
    c = ps.Canvas("sandstone")
    label, joint = ps.courses([(16, [16], 0)])
    c.set(np.ones((N, N), bool), ps.clumps(seed, [2, 3, 4], [2, 5, 2], grain=1))
    ps.bevel(c, label, top=+1, left=+1, bottom=-1, lo=1, hi=5)
    c.set(joint, 1)
    return c, label


GLYPH = [
    "................",
    "................",
    "................",
    "......g..g......",
    "......g..g......",
    "...gggg..gggg...",
    "......g..g......",
    "......g..g......",
    "...g..gggg..g...",
    "...g........g...",
    "...gggg..gggg...",
    "......g..g......",
    "......g..g......",
    "................",
    "................",
    "................",
]


def ziggurat_seal() -> tuple[ps.Canvas, np.ndarray]:
    c, _ = ashlar(4201)
    g = ps.stamp(GLYPH)["g"]
    shadow = np.roll(np.roll(g, 1, 0), 1, 1) & ~g
    c.shift(shadow, -2, 1)
    c.set(g, 5, "glimmer")
    return c, g


EYE = [
    "................",
    "................",
    ".......g........",
    "......g.g.......",
    ".....g...g......",
    "....g.....g.....",
    "...g..ggg..g....",
    "..g..g.g.g..g...",
    "...g..ggg..g....",
    "....g.....g.....",
    ".....g...g......",
    "......g.g.......",
    ".......g........",
    "................",
    "................",
    "................",
]


def glyph_tile(lit: bool) -> tuple[ps.Canvas, np.ndarray]:
    c, _ = ashlar(4601)
    g = ps.stamp(EYE)["g"]
    shadow = np.roll(np.roll(g, 1, 0), 1, 1) & ~g
    c.shift(shadow, -2, 1)
    if lit:  # the lozenge fills with light, so a lit tile reads across the room
        yy, xx = np.mgrid[0:N, 0:N]
        inside = (np.abs(xx - 7) + np.abs(yy - 7) < 5) & ~g
        c.set(inside, 3, "glimmer")
        c.set(g, 5, "glimmer")
        c.set(ps.path([(7, 7), (7, 7)]), 6, "glimmer")
        return c, g | inside
    c.set(g, 1)
    return c, np.zeros((N, N), bool)


def sinking_sand() -> ps.Canvas:
    c = ps.Canvas("scintillant")
    c.set(np.ones((N, N), bool), ps.clumps(4701, [0, 1, 2, 3], [1, 3, 4, 2], grain=0.8))
    swirl = ps.path([(2, 3), (5, 2), (8, 3), (9, 6)]) | ps.path([(13, 9), (11, 12), (8, 13), (6, 12)]) \
        | ps.path([(1, 11), (3, 13)]) | ps.path([(12, 2), (14, 4)])
    c.set(swirl, 4)
    c.set(np.roll(swirl, 1, 0) & ~swirl, 0)
    flecks = np.zeros((N, N), bool)
    for x, y in ps.rng(4702).integers(0, N, (4, 2)):
        flecks[y, x] = True
    c.set(flecks & ~swirl, 5, "glimmer")
    return c


def egress_side() -> ps.Canvas:
    c, _ = ashlar(4301)
    band = np.zeros((N, N), bool)
    band[5:11, 1:15] = True
    c.set(band, ps.clumps(4302, [2, 3], [2, 3]))
    for x in range(2, 14, 3):  # a row of cut marks along the band
        c.set(ps.path([(x, 6), (x + 1, 9)]), 1)
    c.set(ps.path([(1, 5), (14, 5)]), 4)
    c.set(ps.path([(1, 10), (14, 10)]), 1)
    return c


def egress_top(lit: bool) -> tuple[ps.Canvas, np.ndarray]:
    c, _ = ashlar(4401)
    d = ps.rings(7.5, 7.5, p=2.0)
    ring = (d >= 4.2) & (d < 5.2)
    dot = d < 1.6
    spokes = ps.path([(7, 1), (7, 3)]) | ps.path([(7, 12), (7, 14)]) | ps.path([(1, 7), (3, 7)]) | ps.path([(12, 7), (14, 7)])
    rune = ring | dot | spokes
    if lit:
        c.set(rune, 5, "glimmer")
        c.set(dot, 6, "glimmer")
    else:
        c.set(rune, 1)
    return c, rune if lit else np.zeros((N, N), bool)


def ward(cracked: bool) -> tuple[ps.Canvas, np.ndarray]:
    c = ps.Canvas("glimmer")
    label, border = ps.cells(4501, 7)
    c.set(np.ones((N, N), bool), ps.clumps(4502, [3, 4], [3, 2], grain=1))
    ps.bevel(c, label, top=+2, left=+1, bottom=-1, lo=2, hi=6)
    c.set(border, 2)
    if cracked:
        ps.crack(c, [(2, 0), (5, 4), (4, 8), (8, 11), (7, 15)], groove=0, lip_by=-1)
        ps.crack(c, [(15, 3), (11, 6), (12, 10)], groove=0, lip_by=-1)
    glow = c.idx >= 4
    return c, glow


def glint(frame: int) -> Image.Image:
    """8x8 twinkle: a point, then a cross whose arms grow."""
    a = np.zeros((8, 8, 4), np.uint8)
    arms = [0, 1, 2, 3][frame]
    for i in range(-arms, arms + 1):
        v = 255 if i == 0 else 200 - 40 * (abs(i) - 1)
        a[3 + i, 3] = a[3, 3 + i] = [255, 255, 255, v]
    if frame >= 2:
        for dx, dy in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
            a[3 + dy, 3 + dx] = [255, 255, 255, 110]
    return Image.fromarray(a, "RGBA")


def save(name: str, c: ps.Canvas, kind: str, glow: np.ndarray | None) -> None:
    img = c.render(RAMPS)
    out = ASSETS / "block"
    out.mkdir(parents=True, exist_ok=True)
    img.save(out / f"{name}.png")
    n, s = maps(img, kind, glow)
    n.save(out / f"{name}_n.png")
    s.save(out / f"{name}_s.png")


def main() -> None:
    sand, glints = scintillant_sand()
    save("scintillant_sand", sand, "stone", glints)
    crystal, lit = glimmer_crystal()
    save("glimmer_crystal", crystal, "stone", lit)
    seal, rune = ziggurat_seal()
    save("ziggurat_seal", seal, "stone", rune)
    save("egress_stone_side", egress_side(), "stone", None)
    top, _ = egress_top(False)
    save("egress_stone_top", top, "stone", None)
    top_lit, glow = egress_top(True)
    save("egress_stone_top_lit", top_lit, "stone", glow)
    for cracked, name in ((False, "ziggurat_ward"), (True, "ziggurat_ward_cracked")):
        w, g = ward(cracked)
        save(name, w, "stone", g)
    for lit, name in ((False, "glyph_tile"), (True, "glyph_tile_lit")):
        t, g = glyph_tile(lit)
        save(name, t, "stone", g)
    save("sinking_sand", sinking_sand(), "stone", None)
    particles = ASSETS / "particle"
    particles.mkdir(parents=True, exist_ok=True)
    for f in range(4):
        glint(f).save(particles / f"glint_{f}.png")
    print("ziggurat textures written to", ASSETS)


if __name__ == "__main__":
    main()
