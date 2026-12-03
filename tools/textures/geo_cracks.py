#!/usr/bin/env python3
"""Damage cracks for a GeckoLib model: a crack map beside its skin that the game reveals as the model is hurt.

    python3 tools/textures/geo_cracks.py MODEL.geo.json MATERIALS.json SKIN.png OUT.png [--zones A B ..]
        [--origins BONE ..] [--molten] [--preview OUT.gif]

Used by ``bosses.py`` for every parted boss (``CRACKS``). Each texel of the map is empty (alpha 0) or a crack's: its
colour is the crack's, from its bone's material, and its alpha says how much damage shows it: 254 at the first blow,
1 only at the very end (alpha = 254 - 253 x the damage, 0..1). Exile Frontier's ``BossCracks`` draws a texel once
its bone's damage reaches it (``alpha >= 255 x (1 - damage)``), so the cracks spider outward from where they start
as the boss weakens. A texel whose blue is odd glows (a molten fissure); an even blue takes the world's light.

The cracks are cut in 3D and read back onto the faces, so a crack runs on across a cube's edge onto the next face and
from one cube onto the one beside it. They are the walls of a cellular (Worley) fracture network in model space: fine
cells close to where a crack starts (a shatter), coarse ones away from it, warped so the lines run jagged, and the
farther from the start the more walls stay whole, so far off a few long cracks run out alone. A texel's damage is its
distance from the nearest start over that start's reach, so the network is uncovered from the start outward.

Groups: every breakable zone (``--zones``: its bone and the bones under it, as ``BossParts`` wears it) cracks from a
start of its own, as its wear rises; the rest of the body from the ``--origins`` bones', one after another as the
boss's health falls. Styles, by material (a bone's ``"cracks"`` in MATERIALS overrides): ``split`` a dark crack with
a lit lip (metals, stone); ``molten`` a glowing fissure with a hot halo, as ``skin.forks`` paints (``--molten``: a
furnace's metal splits this way); ``glass`` a pale fracture; ``none`` for light, cloud and cloth.
"""
from __future__ import annotations

import argparse
import itertools
import json
import os
import sys

import numpy as np
from PIL import Image

from geo_paint import look
from geo_preview import affine, faces, render, rot, transforms
from entity_sheet import seed
from skin import GLOWING, Skin

NO_CRACKS = GLOWING | {"storm_cloud", "linen", "ink"}
FINE, COARSE = 2.5, 7.0  # cell sizes, model pixels: the shatter right at a start, the long cracks away from it
WARP = 0.55  # how far the lines wander, model pixels
WIDTH = 0.26  # a wall's width in (F2 - F1), model pixels: about one texel at two texels a pixel
SPREAD = 0.05  # each wall's own lag, as damage, so cracks don't advance as one front


def style(material: str, spec: dict, molten: bool) -> str:
    if "cracks" in spec:
        return spec["cracks"]
    if material in NO_CRACKS:
        return "none"
    if material == "glass":
        return "glass"
    return "molten" if molten else "split"


def surface(geo: dict, k: int, height: int, width: int) -> tuple[np.ndarray, np.ndarray, np.ndarray]:
    """Per texel of the sheet: its point in model space at rest (pixels), its bone's index (-1 off every face), and
    its face's index (neighbours count only within a face)."""
    mats = transforms(geo, {})
    point = np.zeros((height, width, 3))
    bone_of = np.full((height, width), -1, dtype=np.int32)
    face_of = np.full((height, width), -1, dtype=np.int32)
    n = 0
    for b, bone in enumerate(geo["bones"]):
        m = mats[bone["name"]]
        for cube in bone.get("cubes", []):
            cm = m @ affine(cube.get("pivot", [0, 0, 0]), rot(*cube["rotation"])) if "rotation" in cube else m
            for (fx, fy, fw, fh), o, s, t in faces(cube):
                w, h = int(round(fw * k)), int(round(fh * k))
                if w <= 0 or h <= 0:
                    continue
                x0, y0 = int(round(fx * k)), int(round(fy * k))
                jj, ii = np.mgrid[0:h, 0:w]
                local = o + ((ii + 0.5) / w)[..., None] * s + ((jj + 0.5) / h)[..., None] * t
                point[y0:y0 + h, x0:x0 + w] = local @ cm[:3, :3].T + cm[:3, 3]
                bone_of[y0:y0 + h, x0:x0 + w] = b
                face_of[y0:y0 + h, x0:x0 + w] = n
                n += 1
    return point, bone_of, face_of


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


def worley(p: np.ndarray, cell: float, salt: int) -> tuple[np.ndarray, np.ndarray, np.ndarray]:
    """F2 - F1 of a jittered grid of feature points (one a cell), and a hash of the wall's two cells."""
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
    return f2 - f1, np.minimum(c1, c2), np.maximum(c1, c2)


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


def network(p: np.ndarray, reach: np.ndarray, salt: int) -> tuple[np.ndarray, np.ndarray]:
    """Which points lie on a crack, and each one's own lag. ``reach`` is each point's distance from its start over
    the start's reach (0 at the start, 1 at the edge)."""
    q = warp(p, salt)
    fine, a1, b1 = worley(q, FINE, salt)
    coarse, a2, b2 = worley(q, COARSE, salt + 1)
    # Close to the start everything shatters; farther out more and more of the coarse walls hold.
    on_fine = (fine < WIDTH * 0.8) & (reach < 0.07 + 0.05 * unit(mix(a1, b1), 3)) & (unit(mix(a1, b1), 9) < 0.6)
    holds = unit(mix(a2, b2), 7) < np.clip(0.45 + reach * 0.4, 0, 0.85)
    on_coarse = (coarse < WIDTH) & ~holds
    lag = np.where(on_fine, unit(mix(a1, b1), 11), unit(mix(a2, b2), 11))
    return (on_fine | on_coarse) & (reach < 1), lag


def cracks(geo: dict, materials: dict, k: int, zones: list[str], origins: list[str], molten: bool = False,
           salt: int = 7) -> np.ndarray:
    desc = geo["description"]
    height, width = desc["texture_height"] * k, desc["texture_width"] * k
    point, bone_of, face_of = surface(geo, k, height, width)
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

    appear = np.full((height, width), np.inf)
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
        on, lag = network(pts, reach_best, salt + seed(name))
        value = np.clip(best + (lag - 0.5) * SPREAD, 0, 1)
        out = np.full(len(pts), np.inf)
        out[on] = value[on]
        appear[mask] = out

    core = np.isfinite(appear)
    # A crack's second texel (a lip, a halo) sits below and to the right of its core, on the same face, as vanilla's
    # light from the top left would show the far wall of a groove.
    side = np.zeros_like(core)
    side_appear = np.full((height, width), np.inf)
    for dy, dx in ((0, 1), (1, 0)):
        shifted = np.zeros_like(core)
        shifted[dy:, dx:] = core[:height - dy, :width - dx]
        same = np.zeros_like(core)
        same[dy:, dx:] = face_of[dy:, dx:] == face_of[:height - dy, :width - dx]
        got = shifted & same & ~core & live
        src = np.full((height, width), np.inf)
        src[dy:, dx:] = appear[:height - dy, :width - dx]
        side_appear = np.where(got, np.minimum(side_appear, src), side_appear)
        side |= got

    skin = Skin(desc["texture_width"], desc["texture_height"], k)
    mat_of = np.array([s["material"] for s in specs] + ["slag"])[bone_of]
    out = np.zeros((height, width, 4), dtype=np.uint8)
    for kind, tone_core, tone_side in (("split", 0.0, 1.0), ("glass", 1.0, 0.8), ("molten", 0.6, 0.0)):
        for is_core, mask_all, tone in ((True, core, tone_core), (False, side, tone_side)):
            m = mask_all & (tex_style == kind)
            if kind == "glass" and not is_core:
                continue
            for material in set(mat_of[m]):
                mm = m & (mat_of == material)
                ramp = "ember" if kind == "molten" else material
                out[mm, :3] = skin.colour(ramp, np.full(int(mm.sum()), tone)).astype(np.uint8)
            src = appear if is_core else side_appear
            out[m, 3] = (254 - np.rint(np.clip(src[m], 0, 1) * 253)).astype(np.uint8)
            glows = 1 if kind == "molten" else 0  # the glow flag: blue's lowest bit
            out[m, 2] = (out[m, 2] & 0xFE) | glows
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
