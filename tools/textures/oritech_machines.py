#!/usr/bin/env python3
"""Oritech's GeckoLib machines repainted in the pack's Foundry look (#268): brass casings, cast-iron frames, steel
works, glass windows and amber lamps, on palette.json ramps. The models, their UVs and their animations stay as they are.

How a sheet is made. Upstream's sheet (read from git at UPSTREAM, so the result is reproducible after it is
overwritten) only says *which part* each texel belongs to: its colour sorts it into a part (casing, frame, works,
plate, glass, lamp, fitting) and a relief (raised, flat or sunken, by its shade among that part's colours on the
sheet). Upstream's colours, gradients and highlights are dropped. Every face of every cube is then painted afresh,
face by face in its own orientation, by vanilla's rules (pixel_style, skin): the part's material ramp, its side lit
or shaded (tops bright, undersides dark), light from the top left across the face, clumpy detail from the material's
swatch, a bevel where one part or relief meets another (lit top and left, shaded bottom and right), rivets in the
corners of every plate big enough to carry them, a glint across glass, and lamps lit. A bone may wear another
material for a part (``MACHINES``), so a tank can be copper.

Lamps go on a ``*_glowmask.png`` as well, the layer Oritech's MachineRenderer draws full bright when the machine is
registered glowing.

    python3 tools/textures/oritech_machines.py                 # write the sheets
    python3 tools/textures/oritech_machines.py --sheet DIR     # and before / after contact sheets, with working frames
    python3 tools/textures/oritech_machines.py --check         # exit 1 if any sheet is stale

Deterministic. Run from the repository root.
"""
from __future__ import annotations

import argparse
import colorsys
import io
import json
import os
import subprocess
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
from entity_sheet import seed  # noqa: E402
from geo_preview import face_rects, keyframe, render  # noqa: E402
from skin import BASE, Skin  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
ASSETS = Path("mods/oritech/common/src/main/resources/assets/oritech")
UPSTREAM = "2d05549d9f47df4728addd2a02f3b9e099923cf1"  # the fork before #268: upstream's machine sheets

# Parts, and the material each wears unless a bone says otherwise.
PARTS = ("casing", "frame", "works", "plate", "glass", "lamp", "fitting")
MATERIAL = {"casing": "brass", "frame": "cast_iron", "works": "steel", "plate": "iron", "glass": "glass",
            "lamp": "amber_lamp", "fitting": "copper"}
TONE = {"brass": 0.52, "cast_iron": 0.3, "steel": 0.5, "iron": 0.8, "glass": 0.5, "amber_lamp": 0.62, "copper": 0.5,
        "blackened_iron": 0.45, "gunmetal": 0.45}
LAMP = 16  # texels: a bigger unlit patch of lamp colour is paint, not a light
SPECK = 4  # texels: a smaller raised or sunken patch is shading
RELIEF = {-1: -0.2, 0: 0.0, 1: 0.14}
LIFT = {"up": 0.12, "down": -0.22, "north": 0.0, "east": -0.04, "west": -0.07, "south": -0.1}
CALM = {"steel": 0.3, "iron": 0.3, "cast_iron": 0.45}  # rolled plate is calm; brass and copper keep their hammering
UNLIT = {"glass", "lamp"}  # no bevel or rivets: windows and lamps are flat light

# The Act 7 machines, the ones players meet first, then the generators, and the materials their bones wear for a part.
MACHINES: dict[str, dict[str, dict[str, str]]] = {
    "pulverizer_block": {},
    "fragment_forge_block": {"goldElements": {"casing": "copper", "fitting": "copper"}},
    "foundry_block": {"tank": {"casing": "copper"}},
    "centrifuge_block": {"ringMid": {"casing": "copper"}, "ringBot": {"casing": "copper"}},
    "assembler_block": {},
    "refinery_block": {"allPipes": {"casing": "copper", "works": "copper"}, "longPipe": {"casing": "copper"},
                       "pipe": {"casing": "copper"}, "pipe2": {"casing": "copper"}},
    "refinery_module_block": {},
    # then the generators
    "basic_generator_block": {},
    "bio_generator_block": {},
    "fuel_generator_block": {},
    "lava_generator_block": {},
    "steam_engine_block": {},
}


# Machines whose renderer draws the glowmask (MachineRenderer's glowing flag, ModRenderers): their lamps light up.
# The refinery's own renderer has no glow layer.
GLOWING = {"pulverizer_block", "fragment_forge_block", "foundry_block", "centrifuge_block", "assembler_block",
           "basic_generator_block"}


def part_of(r: int, g: int, b: int) -> str:
    """Which part upstream's colour paints: orange casing, dark frame, mid works, light plate, cyan glass, bright
    lamps, gold and warm-grey fittings."""
    h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
    h *= 360
    if v >= 0.9 and ((40 <= h <= 160 and s >= 0.35) or (h <= 10 and 0.3 <= s <= 0.5)):
        return "lamp"  # yellow, green and pink lights
    if (h <= 36 or h >= 350) and s >= 0.55:
        return "casing"
    if 36 < h <= 60 and s >= 0.5:
        return "fitting"
    if 150 <= h <= 215 and s >= 0.3 and v >= 0.6:
        return "glass"
    if 150 <= h <= 200 and s >= 0.2 and v >= 0.95:
        return "glass"  # pale cyan panes; paler still is white plate
    if 10 <= h <= 45 and 0.15 <= s < 0.55:
        return "fitting"
    if v < 0.38:
        return "frame"
    if v >= 0.75:
        return "plate"
    return "works"


def classify(src: np.ndarray, lit: np.ndarray | None = None) -> tuple[np.ndarray, np.ndarray]:
    """Each texel's part index and relief (-1 sunken, 0 flat, +1 raised). A part's flat shade is its commonest colour
    on the sheet; shades clearly lighter or darker are raised or sunken. Texels upstream's glowmask lights (``lit``)
    are lamps; a lamp-coloured patch bigger than LAMP texels that it does not light is a painted plate."""
    h, w = src.shape[:2]
    part = np.full((h, w), -1, dtype=int)
    relief = np.zeros((h, w), dtype=int)
    colours: dict[tuple[int, int, int], tuple[int, int]] = {}
    flat = src[..., 3] > 0
    keys, counts = np.unique(src[flat][:, :3], axis=0, return_counts=True)
    lum = {tuple(int(x) for x in k): (0.299 * k[0] + 0.587 * k[1] + 0.114 * k[2]) / 255 for k in keys}
    by_part: dict[str, list[tuple[int, tuple[int, int, int]]]] = {}
    for k, n in zip(keys, counts):
        kk = tuple(int(x) for x in k)
        by_part.setdefault(part_of(*kk), []).append((int(n), kk))
    for p, cols in by_part.items():
        base = lum[max(cols)[1]]
        for _, c in cols:
            d = lum[c] - base
            colours[c] = (PARTS.index(p), 1 if d > 0.07 else -1 if d < -0.07 else 0)
    for y, x in zip(*np.nonzero(flat)):
        part[y, x], relief[y, x] = colours[tuple(int(c) for c in src[y, x, :3])]
    from scipy.ndimage import label

    lab, n = label(part == PARTS.index("lamp"))
    if n:
        big = np.bincount(lab.ravel()) > LAMP
        part[(lab > 0) & big[lab]] = PARTS.index("plate")
    if lit is not None:
        part[lit[..., 3] > 0] = PARTS.index("lamp")
    return part, despeckle(part, relief)


def despeckle(part: np.ndarray, relief: np.ndarray, least: int = SPECK) -> np.ndarray:
    """Raised or sunken patches smaller than ``least`` texels are upstream's shading, not a shape: flatten them, so
    a face reads as plates and grooves, never as mottle."""
    from scipy.ndimage import label

    out = relief.copy()
    for r in (-1, 1):
        lab, n = label((relief == r) & (part >= 0))
        if n:
            sizes = np.bincount(lab.ravel())
            out[(lab > 0) & (sizes[lab] < least)] = 0
    return out


def window(rect: tuple[float, float, float, float], k: float) -> tuple[slice, slice, bool, bool]:
    """A signed face rect as array slices plus whether to read it backwards in x and y."""
    x, y, w, h = (int(round(c * k)) for c in rect)
    return slice(min(y, y + h), max(y, y + h)), slice(min(x, x + w), max(x, x + w)), w < 0, h < 0


def oriented(a: np.ndarray, fx: bool, fy: bool) -> np.ndarray:
    return a[::-1 if fy else 1, ::-1 if fx else 1]


def paint_face(skin: Skin, side: str, part: np.ndarray, relief: np.ndarray, mats: dict[str, str],
               rng: np.random.Generator) -> tuple[np.ndarray, np.ndarray]:
    """One face, in its own orientation (row 0 at its top): returns its RGB and lamp mask."""
    h, w = part.shape
    rgb = np.zeros((h, w, 3))
    lamp = np.zeros((h, w), dtype=bool)
    yy, xx = np.mgrid[0:h, 0:w]
    u, v = (xx + 0.5) / max(w, 1), (yy + 0.5) / max(h, 1)
    key = part * 3 + relief  # a region: one part at one relief
    pad = np.pad(key, 1, constant_values=-99)
    above, left = pad[:-2, 1:-1] != key, pad[1:-1, :-2] != key
    below, right = pad[2:, 1:-1] != key, pad[1:-1, 2:] != key
    for pi, name in enumerate(PARTS):
        here = part == pi
        if not here.any():
            continue
        mat = mats.get(name, MATERIAL[name])
        tone = np.full((h, w), TONE.get(mat, BASE.get(mat, 0.5)) + LIFT[side])
        if name == "lamp":
            tone = np.full((h, w), 0.55) + 0.3 * (1 - np.hypot(u - 0.5, v - 0.5) * 2)
            lamp |= here
        elif name == "glass":
            tone = tone + 0.06 * (0.5 - v) + np.where(((xx + yy) % 7) < 2, 0.28, 0.0)  # a glint across the pane
        else:
            tone = tone + 0.08 * (0.5 - v) + 0.05 * (0.5 - u)
            tone = tone + skin.detail(mat, h, w, rng) * CALM.get(mat, 0.6)
            tone = tone + np.vectorize(RELIEF.get)(relief)
            tone = tone + 0.1 * (above | left) - 0.12 * (below | right)
        rgb[here] = skin.colour(mat, np.clip(tone, 0, 1))[here]
    rivets(skin, rgb, key, part, mats)
    return rgb, lamp


def rivets(skin: Skin, rgb: np.ndarray, key: np.ndarray, part: np.ndarray, mats: dict[str, str]) -> None:
    """A rivet a texel in from each corner of every flat metal plate at least 6 x 6 (a run of rows and columns of one
    region, found by its bounding box where the region fills it)."""
    from scipy.ndimage import find_objects, label  # local: only this step needs scipy

    for pi, name in enumerate(PARTS):
        if name in UNLIT:
            continue
        lab, _ = label(key == pi * 3)
        for i, sl in enumerate(find_objects(lab), start=1):
            if sl is None:
                continue
            ys, xs = sl
            hh, ww = ys.stop - ys.start, xs.stop - xs.start
            if hh < 6 or ww < 6 or (lab[sl] == i).mean() < 0.9:
                continue
            ramp = skin.ramps[mats.get(name, MATERIAL[name])]
            for y, x in ((ys.start + 1, xs.start + 1), (ys.start + 1, xs.stop - 2), (ys.stop - 2, xs.start + 1),
                         (ys.stop - 2, xs.stop - 2)):
                rgb[y, x] = ramp[-2]
                if y + 1 < rgb.shape[0] and lab[y + 1, x] == i:
                    rgb[y + 1, x] = ramp[1]


def had(rel: Path) -> bool:
    """Whether upstream's fork had this file."""
    return subprocess.run(["git", "-C", str(ROOT), "cat-file", "-e", f"{UPSTREAM}:{rel.as_posix()}"],
                          capture_output=True).returncode == 0


def upstream(rel: Path) -> Image.Image:
    got = subprocess.run(["git", "-C", str(ROOT), "show", f"{UPSTREAM}:{rel.as_posix()}"], capture_output=True,
                         check=True)
    return Image.open(io.BytesIO(got.stdout)).convert("RGBA")


def geo_of(name: str) -> dict:
    return json.load(open(ROOT / ASSETS / "geo/block/models" / f"{name}.geo.json"))["minecraft:geometry"][0]


def repaint(name: str) -> tuple[Image.Image, Image.Image]:
    """The machine's new sheet and its glowmask."""
    src = np.asarray(upstream(ASSETS / "textures/block/models" / f"{name}.png"))
    geo = geo_of(name)
    k = src.shape[1] / geo["description"]["texture_width"]
    gl = ASSETS / "textures/block/models" / f"{name}_glowmask.png"
    part, relief = classify(src, np.asarray(upstream(gl)) if had(gl) else None)
    skin = Skin(src.shape[1], src.shape[0], k=1)
    out = np.zeros(src.shape, dtype=np.uint8)
    glow = np.zeros(src.shape, dtype=np.uint8)
    over = MACHINES[name]
    parents = {b["name"]: b.get("parent") for b in geo["bones"]}

    def mats_of(bone: str | None) -> dict[str, str]:
        chain = []
        while bone is not None:
            chain.append(bone)
            bone = parents.get(bone)
        merged: dict[str, str] = {}
        for b in reversed(chain):
            merged.update(over.get(b, {}))
        return merged

    for bone in geo["bones"]:
        mats = mats_of(bone["name"])
        for ci, cube in enumerate(bone.get("cubes", [])):
            for side, rect in face_rects(cube).items():
                ys, xs, fx, fy = window(rect, k)
                if ys.stop <= ys.start or xs.stop <= xs.start:
                    continue
                p, r = oriented(part[ys, xs], fx, fy), oriented(relief[ys, xs], fx, fy)
                rgb, lamp = paint_face(skin, side, p, r, mats, np.random.default_rng(seed(f"{bone['name']}{ci}{side}")))
                rgb, lamp = oriented(rgb, fx, fy), oriented(lamp, fx, fy)
                region = out[ys, xs]
                region[..., :3] = rgb.astype(np.uint8)
                region[..., 3] = src[ys, xs, 3]
                g = glow[ys, xs]
                g[lamp] = region[lamp]
                g[~lamp] = 0
    loose = (src[..., 3] > 0) & (out[..., 3] == 0)  # texels no face reads: their part's flat shade, for mipmaps
    for pi, nm in enumerate(PARTS):
        sel = loose & (part == pi)
        out[sel, :3] = skin.colour(MATERIAL[nm], np.array(TONE[MATERIAL[nm]]))
        out[sel, 3] = src[sel, 3]
    glow[out[..., 3] == 0] = 0
    return Image.fromarray(out, "RGBA"), Image.fromarray(glow, "RGBA")


def png(img: Image.Image) -> bytes:
    buf = io.BytesIO()
    img.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def contact(name: str, before: Image.Image, after: Image.Image, glow: np.ndarray | None, out: Path,
            frames: int = 4) -> None:
    """Before and after from two sides, then the working clip in frames, on one sheet (lamps lit where they glow)."""
    geo = geo_of(name)
    tb, ta = np.asarray(before), np.asarray(after)
    rows = [[render(geo, t, g, yaw, 4, {}) for yaw in (150.0, -30.0)] for t, g in ((tb, None), (ta, glow))]
    anims = json.load(open(ROOT / ASSETS / "animations/block/models" / f"{name}.animation.json"))["animations"]
    clip = next((v for n, v in anims.items() if n.endswith("working")), None)
    if clip:
        length = float(clip.get("animation_length", 1.0))
        poses = [{b: {"rotation": keyframe(ch.get("rotation"), length * i / frames),
                      "position": keyframe(ch.get("position"), length * i / frames)}
                  for b, ch in clip.get("bones", {}).items()} for i in range(frames)]
        rows.append([render(geo, ta, glow, 150.0, 3, p) for p in poses])
    width = max(sum(v.width for v in r) for r in rows)
    sheet = Image.new("RGB", (width, sum(max(v.height for v in r) for r in rows)), (28, 26, 34))
    y = 0
    for r in rows:
        x = 0
        for v in r:
            sheet.paste(v, (x, y))
            x += v.width
        y += max(v.height for v in r)
    sheet.save(out / f"{name}.png")


def overview(folder: Path, names: list[str], cols: int = 3) -> None:
    """Every machine's contact sheet on one page, ``all.png``, a grid of ``cols`` across."""
    sheets = [Image.open(folder / f"{n}.png") for n in names]
    cw, ch = max(s.width for s in sheets), max(s.height for s in sheets)
    page = Image.new("RGB", (cw * cols, ch * -(-len(sheets) // cols)), (28, 26, 34))
    for i, s in enumerate(sheets):
        page.paste(s, ((i % cols) * cw, (i // cols) * ch))
    page.save(folder / "all.png", optimize=True)


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--sheet", type=Path, help="write a contact sheet per machine, and all.png, into this folder")
    ap.add_argument("only", nargs="*", help="machines to do (default: all)")
    args = ap.parse_args()
    stale = []
    for name in args.only or MACHINES:
        tex, glow = repaint(name)
        path = ROOT / ASSETS / "textures/block/models" / f"{name}.png"
        gpath = path.with_name(f"{name}_glowmask.png")
        for p, img in ((path, tex), (gpath, glow if name in GLOWING else None)):
            if img is None:
                continue
            if args.check:
                if not p.exists() or not np.array_equal(np.asarray(Image.open(p).convert("RGBA")), np.asarray(img)):
                    stale.append(str(p.relative_to(ROOT)))
            else:
                p.write_bytes(png(img))
        if args.sheet:
            args.sheet.mkdir(parents=True, exist_ok=True)
            contact(name, upstream(ASSETS / "textures/block/models" / f"{name}.png"), tex,
                    np.asarray(glow) if name in GLOWING else None, args.sheet)
    if args.sheet:
        overview(args.sheet, list(args.only or MACHINES))
    if args.check and stale:
        print("stale:", *stale, sep="\n  ")
        sys.exit(1)
    print("checked" if args.check else "wrote", len(args.only or MACHINES), "machines")


if __name__ == "__main__":
    main()
