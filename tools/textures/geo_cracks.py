#!/usr/bin/env python3
"""Damage for a GeckoLib model: a damage map beside its skin that the game reveals as the model is hurt.

    python3 tools/textures/geo_cracks.py MODEL.geo.json MATERIALS.json SKIN.png OUT.png [--zones A B ..]
        [--origins BONE ..] [--molten] [--preview OUT.gif]

Used by ``bosses.py`` for every parted boss and parted mob (``CRACKS``). Each texel of the map is empty (alpha 0) or
damage's: its colour is what shows there, and its alpha says how much damage shows it: 254 at the first blow, 1 only
at the very end (alpha = 254 - 253 x the damage, 0..1). Exile Frontier's ``BossCracks`` draws a texel once its bone's
damage reaches it (``alpha >= 255 x (1 - damage)``), so the damage spreads outward from where it starts as the model
weakens. Flags ride in each colour's lowest bit: blue, the texel glows (a molten fissure); green, it is wet (fresh
blood: its growing edge glints red, not white); red, it never glints (the dark fringe).

The cracks are cut in 3D and read back onto the faces, so a crack runs on across a cube's edge onto the next face and
from one cube onto the one beside it. They are the walls of a cellular (Worley) fracture network in model space: fine
cells close to where a crack starts (a shatter), coarse ones away from it, warped so the lines run jagged, and the
farther from the start the more walls stay whole, so far off a few long cracks run out alone. A texel's damage is its
distance from the nearest start over that start's reach, so the network is uncovered from the start outward.

Damage has to read from across an arena (Ian, 2026-12-03: "damage is not showing very well"), so every crack is three
texels wide: the crack itself, a lip below and to its right (a lit edge, a hot halo, raw flesh), and a dark fringe
round both. It shows early (``EARLY``: a quarter of the way down, the plates are already split wide), and past half
damage whole cells of the network gouge out near where it started (``SPALL``): a chunk of plate knocked away to the
dark beneath, the molten heart showing through, an open wound.

Groups: every breakable zone (``--zones``: its bone and the bones under it, as ``BossParts`` wears it) cracks from a
start of its own, as its wear rises; the rest of the body from the ``--origins`` bones', one after another as the
model's health falls. Styles, by material (a bone's ``"cracks"`` in MATERIALS overrides): ``split`` a dark crack with
a lit lip (metals, stone); ``molten`` a glowing fissure with a hot halo, as ``skin.forks`` paints (``--molten``: a
furnace's metal splits this way); ``resonant`` the same fissure lit Resonance blue-white (the Splinter Matriarch's
chitin, set by its bones' ``"cracks"``); ``glass`` a pale fracture; ``wound`` for living tissue (``ORGANIC``: hide,
fur, chitin, flesh; Ian, 2026-12-03: "For organic parts of enemies; show damage as well"): a dark gash with a raw lip,
bruising round it and blood running down from it (a bone's ``"blood"`` names another ramp: an insect's green ichor);
``breach`` for plating over something alive (the Mossback Engine's casing over its woodlouse, #2062): the plate splits
with a lit lip as ``split`` does, but what it gouges open is the living shell beneath (a bone's ``"under"`` names its
ramp, ``hide`` by default) and the crack itself is a wound that bleeds; ``none`` for light, cloud and cloth.
"""
from __future__ import annotations

import argparse
import itertools
import json
import os
import sys

import numpy as np
from PIL import Image
from scipy.spatial import cKDTree

from geo_paint import look
from geo_preview import affine, faces, render, rot, transforms
from entity_sheet import seed
from skin import GLOWING, Skin

NO_CRACKS = GLOWING | {"storm_cloud", "linen", "ink"}
# Living tissue: it is wounded, not cracked (bone, horn and wood still crack).
ORGANIC = {"rumble_hide", "fur_tint", "tiger_fur", "ape_fur", "violet_chitin", "tallow", "biomass", "flesh"}
FINE, COARSE = 2.5, 7.0  # cell sizes, model pixels: the shatter right at a start, the long cracks away from it
WARP = 0.55  # how far the lines wander, model pixels
WIDTH = 0.42  # a wall's width in (F2 - F1), model pixels: a solid texel at two texels a pixel, never a dotted line
HOLD = 0.2  # the share of coarse walls that stay whole right at a start (more hold farther out)
SPREAD = 0.05  # each wall's own lag, as damage, so cracks don't advance as one front
EARLY = 1.5  # a texel shows at (its place in the spread) ** EARLY: the first blows already split the plates wide
SPALL, SPALL_REACH, SPALL_FROM = 0.2, 0.42, 0.45  # fine cells that gouge out near a start, how far out, from when
SLASH_AREA, SLASH_LONG, SLASH_WIDE = 40.0, (2.4, 5.0), (0.4, 0.7)  # skin a slash, its half-length, its half-width
RAKE, RAKE_GAP = 0.25, 1.7  # the odds a slash is a claw rake (three side by side), and their spacing, pixels
DRIP, DRIP_ON, DRIP_LONG = 0.22, 0.72, 4  # a wound's texels that bleed, each drop's odds of running on, its longest run

GLOW, WET, QUIET = 1, 2, 4  # a texel's flags: blue's, green's and red's lowest bit
# How each style draws each kind of damage texel: (ramp, tone, flags). Ramp "" is the texel's own material, "blood"
# its bone's blood, "under" what its bone's plating covers. A later kind wins a texel: fringe, lip, drip, spall, core.
LOOKS: dict[str, dict[str, tuple[str, float, int]]] = {
    "split": {"fringe": ("", 0.18, QUIET), "lip": ("", 1.0, 0), "spall": ("", 0.08, 0), "core": ("", 0.0, 0)},
    "glass": {"fringe": ("", 0.35, QUIET), "spall": ("", 0.15, 0), "core": ("", 1.0, 0)},
    "molten": {"fringe": ("", 0.12, QUIET), "lip": ("ember", 0.0, 0), "spall": ("ember", 0.45, GLOW),
               "core": ("ember", 0.6, GLOW)},
    "resonant": {"fringe": ("", 0.05, QUIET), "lip": ("resonance", 0.1, 0), "spall": ("resonance", 0.55, GLOW),
                 "core": ("resonance", 0.75, GLOW)},
    "wound": {"fringe": ("", 0.05, QUIET), "lip": ("blood", 0.75, WET), "drip": ("blood", 0.45, WET),
              "spall": ("blood", 0.35, WET), "core": ("blood", 0.2, WET)},
    "breach": {"fringe": ("", 0.15, QUIET), "lip": ("", 1.0, 0), "drip": ("blood", 0.45, WET),
               "spall": ("under", 0.4, 0), "core": ("blood", 0.25, WET)},
}
KINDS = ("fringe", "lip", "drip", "spall", "core")
NEAR = [(dy, dx) for dy in (-1, 0, 1) for dx in (-1, 0, 1) if dy or dx]

def style(material: str, spec: dict, molten: bool) -> str:
    if "cracks" in spec:
        return spec["cracks"]
    if material in NO_CRACKS:
        return "none"
    if material == "glass":
        return "glass"
    if material in ORGANIC:
        return "wound"
    return "molten" if molten else "split"


def surface(geo: dict, k: int, height: int, width: int) -> tuple[np.ndarray, ...]:
    """Per texel of the sheet: its point in model space at rest (pixels), its bone's index (-1 off every face), its
    face's index (neighbours count only within a face), whether its face stands upright (down the texture is down
    the model, so blood runs down the sheet), and its face's outward normal."""
    mats = transforms(geo, {})
    point = np.zeros((height, width, 3))
    bone_of = np.full((height, width), -1, dtype=np.int32)
    face_of = np.full((height, width), -1, dtype=np.int32)
    upright = np.zeros((height, width), dtype=bool)
    normal = np.zeros((height, width, 3))
    n = 0
    for b, bone in enumerate(geo["bones"]):
        m = mats[bone["name"]]
        for cube in bone.get("cubes", []):
            cm = m @ affine(cube.get("pivot", [0, 0, 0]), rot(*cube["rotation"])) if "rotation" in cube else m
            for side, ((fx, fy, fw, fh), o, s, t) in enumerate(faces(cube)):
                w, h = int(round(fw * k)), int(round(fh * k))
                if w <= 0 or h <= 0:
                    continue
                x0, y0 = int(round(fx * k)), int(round(fy * k))
                jj, ii = np.mgrid[0:h, 0:w]
                local = o + ((ii + 0.5) / w)[..., None] * s + ((jj + 0.5) / h)[..., None] * t
                point[y0:y0 + h, x0:x0 + w] = local @ cm[:3, :3].T + cm[:3, 3]
                bone_of[y0:y0 + h, x0:x0 + w] = b
                face_of[y0:y0 + h, x0:x0 + w] = n
                upright[y0:y0 + h, x0:x0 + w] = side < 4 and "rotation" not in cube  # north, south, east, west
                out = cm[:3, :3] @ np.cross(s, t)
                normal[y0:y0 + h, x0:x0 + w] = out / max(np.linalg.norm(out), 1e-9)
                n += 1
    return point, bone_of, face_of, upright, normal


def mix(*parts: np.ndarray) -> np.ndarray:
    """A 64-bit hash of integer arrays (splitmix64 over each in turn)."""
    h = np.full(np.broadcast(*parts).shape, 0x9E3779B97F4A7C15, dtype=np.uint64)
    with np.errstate(over="ignore"):
        for p in parts:
            h = h ^ (np.asarray(p).astype(np.int64).astype(np.uint64) + np.uint64(0x9E3779B97F4A7C15))
            h = (h ^ (h >> np.uint64(30))) * np.uint64(0xBF58476D1CE4E5B9)
            h = (h ^ (h >> np.uint64(27))) * np.uint64(0x94D049BB133111EB)
            h = h ^ (h >> np.uint64(31))
    return h


def unit(h: np.ndarray, shift: int = 0) -> np.ndarray:
    return ((h >> np.uint64(shift)) & np.uint64(0xFFFFF)).astype(np.float64) / float(0x100000)


def worley(p: np.ndarray, cell: float, salt: int) -> tuple[np.ndarray, np.ndarray, np.ndarray, np.ndarray]:
    """F2 - F1 of a jittered grid of feature points (one a cell), the wall's two cells (low hash, high), and the
    nearest cell's hash."""
    g = np.floor(p / cell).astype(np.int64)
    f1 = np.full(len(p), np.inf)
    f2 = np.full(len(p), np.inf)
    c1 = np.zeros(len(p), dtype=np.uint64)
    c2 = np.zeros(len(p), dtype=np.uint64)
    for d in itertools.product((-1, 0, 1), repeat=3):
        c = g + np.array(d)
        h = mix(c[:, 0], c[:, 1], c[:, 2], np.full(len(p), salt))
        jitter = np.stack([unit(h, 0), unit(h, 21), unit(h, 42)], axis=1)
        dist = np.linalg.norm(p - (c + jitter) * cell, axis=1)
        nearer = dist < f1
        second = ~nearer & (dist < f2)
        f2 = np.where(nearer, f1, np.where(second, dist, f2))
        c2 = np.where(nearer, c1, np.where(second, h, c2))
        f1 = np.where(nearer, dist, f1)
        c1 = np.where(nearer, h, c1)
    return f2 - f1, np.minimum(c1, c2), np.maximum(c1, c2), c1


def warp(p: np.ndarray, salt: int) -> np.ndarray:
    """Points nudged by a few crossing waves, so walls wander instead of running dead straight."""
    rng = np.random.default_rng(salt)
    out = p.copy()
    for axis in range(3):
        for _ in range(3):
            f = rng.normal(size=3)
            f *= (2 * np.pi / rng.uniform(2.5, 6.0)) / np.linalg.norm(f)
            out[:, axis] += WARP / 2 * np.sin(p @ f + rng.uniform(0, 2 * np.pi))
    return out


def network(p: np.ndarray, reach: np.ndarray, salt: int) -> tuple[np.ndarray, np.ndarray, np.ndarray]:
    """Which points lie on a crack, each one's own lag, and which lie in a cell that gouges out. ``reach`` is each
    point's distance from its start over the start's reach (0 at the start, 1 at the edge)."""
    q = warp(p, salt)
    fine, a1, b1, cell = worley(q, FINE, salt)
    coarse, a2, b2, _ = worley(q, COARSE, salt + 1)
    wall1, wall2 = mix(a1, b1), mix(a2, b2)
    # Close to the start everything shatters; farther out more and more of the coarse walls hold.
    on_fine = (fine < WIDTH * 0.8) & (reach < 0.07 + 0.05 * unit(wall1, 3)) & (unit(wall1, 9) < 0.6)
    holds = unit(wall2, 7) < np.clip(HOLD + reach * 0.4, 0, 0.85)
    on_coarse = (coarse < WIDTH) & ~holds
    lag = np.where(on_fine, unit(wall1, 11), unit(wall2, 11))
    gouge = (unit(mix(cell), 13) < SPALL) & (reach < SPALL_REACH)
    return (on_fine | on_coarse) & (reach < 1), lag, gouge


def slashes(p: np.ndarray, normal: np.ndarray, value: np.ndarray, salt: int) -> np.ndarray:
    """Living tissue is cut, not cracked: slashes laid along the skin (a lens, widest at its middle, wrapping round a
    limb's edge), one for about every ``SLASH_AREA`` square pixels, some of them claw rakes of three. Each opens at its
    middle's place in the spread, so the first blows land near the start and the hide is torn all over near death;
    the later the slash, the wider it gapes. Returns the damage each point is cut at (inf: never)."""
    rng = np.random.default_rng(salt)
    out = np.full(len(p), np.inf)
    tree = cKDTree(p)
    count = max(1, int(len(p) / 4 / SLASH_AREA))  # two texels a pixel: four texels a square pixel
    for c in rng.choice(len(p), size=min(count, len(p)), replace=False):
        n = normal[c]
        d = rng.normal(size=3)
        d -= n * (d @ n)
        if np.linalg.norm(d) < 1e-6:
            continue
        d /= np.linalg.norm(d)
        at = float(np.clip(value[c] + rng.normal(0, 0.03), 0, 1)) ** EARLY
        half = rng.uniform(*SLASH_LONG)
        wide = rng.uniform(*SLASH_WIDE) * (0.7 + 0.6 * at)
        across = np.cross(n, d)
        for off in ((-RAKE_GAP, 0.0, RAKE_GAP) if rng.random() < RAKE else (0.0,)):
            mid = p[c] + across * off
            near = np.asarray(tree.query_ball_point(mid, half + wide + 0.01), dtype=np.int64)
            if not len(near):
                continue
            v = p[near] - mid
            t = v @ d
            rest = v - np.outer(t, d)
            cut = (np.linalg.norm(rest, axis=1) < wide * (1 - (t / half) ** 2)) & (np.abs(v @ n) < 0.7)
            out[near[cut]] = np.minimum(out[near[cut]], at)
    return out


def shifted(a: np.ndarray, dy: int, dx: int, fill) -> np.ndarray:
    """``a`` moved by (dy, dx) texels: each texel takes the value from dy above and dx left of it."""
    h, w = a.shape[:2]
    out = np.full_like(a, fill)
    out[max(dy, 0):h + min(dy, 0), max(dx, 0):w + min(dx, 0)] = a[max(-dy, 0):h + min(-dy, 0), max(-dx, 0):w + min(-dx, 0)]
    return out


def edge(src: np.ndarray, face_of: np.ndarray, free: np.ndarray, offsets) -> np.ndarray:
    """When each free texel beside ``src`` (by ``offsets``, on the same face) shows: as soon as its neighbour does."""
    out = np.full(src.shape, np.inf)
    for dy, dx in offsets:
        same = shifted(face_of, dy, dx, -2) == face_of
        out = np.where(same & free, np.minimum(out, shifted(src, dy, dx, np.inf)), out)
    return out


def drips(core: np.ndarray, face_of: np.ndarray, can: np.ndarray, salt: int) -> np.ndarray:
    """Blood running down an upright face from a wound: from some of its texels, a drop runs a few texels down (each
    step on its own odds), a little after the gash opens."""
    ys, xs = np.mgrid[0:core.shape[0], 0:core.shape[1]]
    out = np.full(core.shape, np.inf)
    run = np.where(can & (unit(mix(ys, xs, np.full(core.shape, salt))) < DRIP), core, np.inf)
    for step in range(1, DRIP_LONG + 1):
        run = shifted(run, 1, 0, np.inf) + 0.03
        on = (shifted(face_of, 1, 0, -2) == face_of) & can & ~np.isfinite(core)
        on &= unit(mix(ys, xs, np.full(core.shape, salt + step)), 5) < DRIP_ON
        run = np.where(on, run, np.inf)
        out = np.minimum(out, run)
    return np.where(np.isfinite(out), np.minimum(out, 1.0), np.inf)


def cracks(geo: dict, materials: dict, k: int, zones: list[str], origins: list[str], molten: bool = False,
           salt: int = 7) -> np.ndarray:
    desc = geo["description"]
    height, width = desc["texture_height"] * k, desc["texture_width"] * k
    point, bone_of, face_of, upright, normal = surface(geo, k, height, width)
    bones = [b["name"] for b in geo["bones"]]
    parents = {b["name"]: b.get("parent") for b in geo["bones"]}

    def group(name: str | None) -> str:
        while name is not None:
            if name in zones:
                return name
            name = parents.get(name)
        return "body"

    # Only bones with cubes need a look (a bare pivot like ``root`` has none).
    specs = [look(b["name"], parents, materials) if b.get("cubes") else {"material": "ink"} for b in geo["bones"]]
    styles = np.array([style(s["material"], s, molten) for s in specs] + ["none"])
    groups = np.array([group(b) for b in bones] + ["-"])
    tex_style = styles[bone_of]  # bone -1 reads the trailing "none"
    tex_group = groups[bone_of]
    live = tex_style != "none"

    core = np.full((height, width), np.inf)  # the damage each crack texel shows at
    spall = np.full((height, width), np.inf)  # and each gouged one
    rng = np.random.default_rng(salt)
    for name in sorted(set(groups[:-1])):
        mask = live & (tex_group == name)
        if not mask.any():
            continue
        pts = point[mask]
        if name == "body":
            starts = [b for b in origins if b in bones] or [max(bones, key=lambda b: (bone_of == bones.index(b)).sum())]
            lead = [i / max(1, len(starts)) * 0.6 for i in range(len(starts))]  # each start breaks out in turn
        else:
            starts, lead = [name], [0.0]
        best = np.full(len(pts), np.inf)
        reach_best = np.full(len(pts), np.inf)
        for b, at in zip(starts, lead):
            own = mask & (bone_of == bones.index(b))
            if not own.any():  # a start bone with no crackable texels of its own: its descendants'
                own = mask
            ys, xs = np.nonzero(own)
            pick = rng.integers(len(ys))
            origin = point[ys[pick], xs[pick]]
            dist = np.linalg.norm(pts - origin, axis=1)
            reach = dist / (dist.max() * (0.62 if name == "body" else 0.95) + 1e-9)
            value = at + (1 - at) * reach
            better = value < best
            best = np.where(better, value, best)
            reach_best = np.where(better, reach, reach_best)
        on, lag, gouge = network(pts, reach_best, salt + seed(name))
        c = np.full(len(pts), np.inf)
        c[on] = (np.clip(best + (lag - 0.5) * SPREAD, 0, 1) ** EARLY)[on]
        wounded = tex_style[mask] == "wound"
        if wounded.any():
            c[wounded] = slashes(pts[wounded], normal[mask][wounded], best[wounded], salt + seed(name) + 3)
            gouge &= ~wounded  # a late slash gapes instead
        core[mask] = c
        s = np.full(len(pts), np.inf)
        s[gouge] = np.clip(SPALL_FROM + (1 - SPALL_FROM) * best, 0, 1)[gouge]
        spall[mask] = s

    def having(kind: str) -> np.ndarray:
        return np.isin(tex_style, [s for s, kinds in LOOKS.items() if kind in kinds])

    spall = np.where(np.isfinite(core), np.inf, spall)  # a crack through a gouge stays a crack
    hollow = np.minimum(core, spall)
    # The lip sits below and to the right of the crack, on the same face, as vanilla's light from the top left would
    # show the far wall of a groove; the fringe darkens all round (a wound's bruise), so the damage reads from afar.
    # A wound's raw edge runs all round it.
    open_ = live & ~np.isfinite(hollow) & having("lip")
    wound = tex_style == "wound"
    lip = np.minimum(edge(hollow, face_of, open_ & ~wound, ((0, 1), (1, 0))),
                     edge(hollow, face_of, open_ & wound, ((0, 1), (1, 0), (0, -1), (-1, 0))))
    groove = np.minimum(hollow, lip)
    fringe = edge(groove, face_of, live & ~np.isfinite(groove) & having("fringe"), NEAR)
    drip = drips(core, face_of, live & upright & having("drip"), salt)
    shows = {"fringe": fringe, "lip": lip, "drip": drip, "spall": spall, "core": core}

    skin = Skin(desc["texture_width"], desc["texture_height"], k)
    mat_of = np.array([s["material"] for s in specs] + ["slag"])[bone_of]
    blood_of = np.array([s.get("blood", "blood") for s in specs] + ["blood"])[bone_of]
    under_of = np.array([s.get("under", "hide") for s in specs] + ["hide"])[bone_of]
    out = np.zeros((height, width, 4), dtype=np.uint8)
    for kind in KINDS:  # later kinds win the texel
        at = shows[kind]
        for name, kinds in LOOKS.items():
            if kind not in kinds:
                continue
            m = np.isfinite(at) & (tex_style == name)
            if not m.any():
                continue
            ramp, tone, flags = kinds[kind]
            ramps = (mat_of if ramp == "" else blood_of if ramp == "blood" else under_of if ramp == "under"
                     else np.full(mat_of.shape, ramp))
            for r in set(ramps[m]):
                mm = m & (ramps == r)
                out[mm, :3] = skin.colour(r, np.full(int(mm.sum()), tone)).astype(np.uint8)
            for channel, flag in ((0, QUIET), (1, WET), (2, GLOW)):
                out[m, channel] = (out[m, channel] & 0xFE) | (1 if flags & flag else 0)
            out[m, 3] = (254 - np.rint(np.clip(at[m], 0, 1) * 253)).astype(np.uint8)
    return out


def shown(base: np.ndarray, crack: np.ndarray, damage: np.ndarray) -> np.ndarray:
    """The skin with the cracks a damage (per texel, 0..1) reveals, as the game draws them (for previews)."""
    out = base.copy()
    a = crack[..., 3].astype(np.float64)
    on = a >= np.clip(np.rint((1 - damage) * 255), 1, 255)  # as BossCracks.colour and the shader test it
    out[on, :3] = crack[on, :3]
    out[on, 3] = 255
    return out


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("model")
    ap.add_argument("materials")
    ap.add_argument("skin")
    ap.add_argument("out")
    ap.add_argument("--zones", nargs="*", default=[])
    ap.add_argument("--origins", nargs="*", default=[])
    ap.add_argument("--molten", action="store_true")
    ap.add_argument("--preview", metavar="GIF", help="also draw the cracks growing, body and zones together")
    args = ap.parse_args()
    with open(args.model) as f:
        geo = json.load(f)["minecraft:geometry"][0]
    with open(args.materials) as f:
        materials = json.load(f)
    base = np.asarray(Image.open(args.skin).convert("RGBA"))
    k = base.shape[1] // geo["description"]["texture_width"]
    crack = cracks(geo, materials, k, args.zones, args.origins, args.molten)
    Image.fromarray(crack, "RGBA").save(args.out, optimize=True)
    print("wrote", args.out, f"({int((crack[..., 3] > 0).sum())} crack texels)")
    if args.preview:
        glow_path = args.skin[:-4] + "_glowmask.png"
        glow = np.asarray(Image.open(glow_path).convert("RGBA")) if os.path.exists(glow_path) else None
        frames = []
        for d in np.linspace(0, 1, 11):
            tex = shown(base, crack, np.full(base.shape[:2], d))
            lit = np.zeros_like(base) if glow is None else glow.copy()
            lit[(tex[..., 3] > 0) & ((crack[..., 2] & 1) == 1) & (tex[..., :3] == crack[..., :3]).all(-1), 3] = 255
            views = [render(geo, tex, lit, yaw, 4, {}) for yaw in (35, 215)]
            sheet = Image.new("RGB", (sum(v.width for v in views), max(v.height for v in views)), (28, 26, 34))
            x = 0
            for v in views:
                sheet.paste(v, (x, 0))
                x += v.width
            frames.append(sheet)
        frames[0].save(args.preview, save_all=True, append_images=frames[1:] + [frames[-1]] * 4, duration=350, loop=0)
        print("wrote", args.preview)
    return 0


if __name__ == "__main__":
    sys.exit(main())
