"""Oritech's material items redrawn by the pack's item rules (#585): our own shapes, one per kind, per material ramp.

Dusts are a heap of grains (Mystical Agriculture's heap, so every dust in the pack is one shape); small dusts the
small heap; ingots the Frontier ingot; and clumps, small clumps, gems, nuggets, raw chunks and pellets are drawn
here. Each shape is shaded once and coloured through the material's palette.json ramp, so two items of one material
share a ramp and two materials of one kind share a silhouette. Every fluid's bucket is one iron pail drawn here,
filled with that fluid's ramp (#799). The 23 shown components are drawn as shape families in
oritech_components.py (#1065). Every item drawn here is one still frame, so an upstream `.png.mcmeta` beside it is
removed (and `--check` reports one left behind). Machines' model atlases are out of this slice; its tools, armour
and paints are hidden by the gear rule.

    python3 tools/textures/oritech_items.py                      # write the textures
    python3 tools/textures/oritech_items.py --sheet review.png   # plus before/after at 8x and a hotbar
    python3 tools/textures/oritech_items.py --check              # exit 1 if any output is stale
"""
from __future__ import annotations

import argparse
import io
import json
import subprocess
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from frontier_items import INGOT  # noqa: E402
from mystical_agriculture_items import HEAP, SMALL_HEAP, heap  # noqa: E402
from oritech_components import COMPONENTS  # noqa: E402
from item_drafts import drawn  # noqa: E402
from pixel_style import Canvas  # noqa: E402
from sprite_kit import dome_shade, hotbar, mask_of, review_sheet, speckle, stack  # noqa: E402

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
REL = "mods/oritech/common/src/main/resources/assets/oritech/textures/item"
RAMPS: dict[str, list[str]] = json.load(open(HERE / "palette.json"))["ramps"]

# Clumps are fused nodules, (x, y, radius) back to front, each shaded as its own lump.
CLUMP = [(5.0, 8.5, 3.2), (11.0, 7.5, 3.3), (8.0, 10.5, 3.9)]
SMALL_CLUMP = [(6.5, 10.0, 2.4), (9.5, 10.5, 2.6)]
NUGGET = ["." * 16] * 5 + [
    "................", "........##......", "......#####.....", ".....#######....", "....########....",
    "....#########...", ".....#######....", "......####......", "................", "................",
    "................"]
RAW = [  # a broken chunk: flat fracture faces, one notch
    "................", "................", "................", "......####......", "....########....",
    "...##########...", "..############..", "..#############.", ".##############.", ".#######.######.",
    ".##############.", "..##############", "..############..", "....#########...", "................",
    "................"]
# A cut gem: digits are semantic shades (0 rim, 1-2 shadowed facets, 3-4 faces, 5-6 the lit table and crest).
GEM = [
    "................", "................", "................", ".....0000000....", "....055566650...",
    "...05556666650..", "..0555566665540.", "..0444455544330.", "...04443443330..", "....044433330...",
    ".....0443330....", "......04330.....", ".......030......", "........0.......", "................",
    "................"]
PELLET = [  # an upright fuel pellet: a lit end face over a turned body (digits as GEM)
    "................", "................", "................", "......0000......", ".....055550.....",
    "....05666650....", "....04555540....", "....03444430....", "....03444320....", "....03444320....",
    "....03443320....", "....03433220....", "....03333220....", "....02332210....", ".....022110.....",
    "......0000......"]

# A bucket: our own iron pail (digits are iron shades; a-d the fluid, dark to glint), one drawing for every fluid.
BUCKET = [
    "................", "................", ".....443221.....", "....4......1....", "...4........1...",
    "..3..........0..", ".00111111111100.", ".015bbcdbbbbb40.", ".015abbbbbbaa40.", ".01555555555430.",
    "..043332221110..", "..054443332210..", "...0332221110...", "...0322211100...", "....00000000....",
    "................"]
FLUID_SHADES = {"a": 1, "b": 2, "c": 4, "d": 5}
# bucket -> the fluid's ramp: Oritech's materials and the pack's glow ramps, or its process fluid's own ramp
BUCKETS: dict[str, str] = {
    **{f"still_{f}_bucket": f for f in ("biofuel", "diesel", "fuel", "heavy_oil", "mineral_slurry", "naphtha", "steam",
                                        "sulfuric_acid", "silicon_wash")},
    "still_oil_bucket": "crude_oil", "still_sheol_fire_bucket": "ember", "still_strange_matter_bucket": "strange_matter",
    **{f"still_molten_{m}_bucket": m for m in ("adamant", "biosteel", "duratium", "energite", "fluxite")},
}

# item -> (kind, ramp)
ITEMS: dict[str, tuple[str, str]] = {
    **{f"{m}_dust": ("dust", m) for m in ("adamant", "biosteel", "copper", "duratium", "electrum", "energite", "gold",
                                         "nickel", "platinum", "plutonium", "steel", "uranium")},
    "coal_dust": ("dust", "blackened_iron"), "quartz_dust": ("dust", "salt"),
    **{f"small_{m}_dust": ("small_dust", m) for m in ("nickel", "platinum", "uranium")},
    **{f"{m}_clump": ("clump", m) for m in ("gold", "nickel", "platinum")},
    **{f"small_{m}_clump": ("small_clump", m) for m in ("gold", "nickel", "platinum")},
    **{f"{m}_gem": ("gem", m) for m in ("gold", "iron", "platinum", "uranium")},
    **{f"{m}_ingot": ("ingot", m) for m in ("biosteel", "duratium", "electrum", "platinum")},
    "prometheum_ingot": ("ingot", "prometheum"),
    "prometheum_nugget": ("nugget", "prometheum"),
    **{f"{m}_nugget": ("nugget", m) for m in ("nickel", "platinum")},
    **{f"raw_{m}": ("raw", m) for m in ("nickel", "platinum", "silicon", "uranium")},
    "plutonium_pellet": ("pellet", "plutonium"), "uranium_pellet": ("pellet", "uranium"),
}


def digits(art: list[str], mat: str) -> Canvas:
    c = Canvas(mat, 0)
    c.alpha[:] = 0
    for y, row in enumerate(art):
        for x, ch in enumerate(row):
            if ch.isdigit():
                c.idx[y, x], c.alpha[y, x] = int(ch), 255
    return c


def lump(art: list[str], mat: str, seed: int, **kw) -> Canvas:
    c = Canvas(mat, 0)
    c.alpha[:] = 0
    dome_shade(c, mask_of(art, "#"), mat, seed, (0, 6), **kw)
    return c


def draw(kind: str, mat: str, seed: int) -> Canvas:
    if kind in ("dust", "small_dust"):
        c = Canvas(mat, 0)
        c.alpha[:] = 0
        m = heap(c, HEAP["smooth"] if kind == "dust" else SMALL_HEAP, mat, seed, (0, 6))
        speckle(c, m & (c.idx > 1), mat, seed + 3, 0.12, (2, 5))  # grains catching the light or in shadow
        return c
    if kind in ("ingot", "gem", "pellet"):
        return digits({"ingot": INGOT, "gem": GEM, "pellet": PELLET}[kind], mat)
    if kind in ("clump", "small_clump"):
        return nodules(CLUMP if kind == "clump" else SMALL_CLUMP, mat, seed)
    return lump(NUGGET if kind == "nugget" else RAW, mat, seed, grain=1.0, noise=0.5 if kind == "raw" else 0.3)


def bucket(fluid: str) -> Canvas:
    c = digits(BUCKET, "iron")
    for y, row in enumerate(BUCKET):
        for x, ch in enumerate(row):
            if ch in FLUID_SHADES:
                c.mat[y, x], c.idx[y, x], c.alpha[y, x] = fluid, FLUID_SHADES[ch], 255
    return c


def nodules(spec: list[tuple[float, float, float]], mat: str, seed: int) -> Canvas:
    c = Canvas(mat, 0)
    c.alpha[:] = 0
    y, x = np.mgrid[0:16, 0:16] + 0.5
    for i, (cx, cy, r) in enumerate(spec):
        dome_shade(c, (x - cx) ** 2 + (y - cy) ** 2 <= r * r, mat, seed + i, (0, 6), grain=1.0, noise=0.3)
    return c


def images() -> dict[str, Image.Image]:
    out = {name: draw(kind, mat, 500 + i).render(RAMPS) for i, (name, (kind, mat)) in enumerate(sorted(ITEMS.items()))}
    out.update({name: bucket(fluid).render(RAMPS) for name, fluid in BUCKETS.items()})
    out.update({name: draw_component().render(RAMPS) for name, draw_component in COMPONENTS.items()})
    return out


def before(name: str) -> Image.Image | None:
    try:
        data = subprocess.run(["git", "show", f"HEAD:{REL}/{name}.png"], cwd=ROOT, capture_output=True,
                              check=True).stdout
        return Image.open(io.BytesIO(data)).convert("RGBA")
    except (subprocess.CalledProcessError, OSError):
        return None


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--sheet")
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    ours = drawn()  # redrawn from a draft (item_drafts.py)
    imgs, stale = {n: i for n, i in images().items() if f"oritech:item/{n}" not in ours}, []
    for name, img in imgs.items():
        path = ROOT / REL / f"{name}.png"
        meta = path.with_name(path.name + ".mcmeta")  # upstream animation strips; ours are one frame
        buf = io.BytesIO()
        img.save(buf, "PNG")
        if args.check:
            if not path.exists() or path.read_bytes() != buf.getvalue() or meta.exists():
                stale.append(name)
        else:
            path.write_bytes(buf.getvalue())
            meta.unlink(missing_ok=True)
    if args.sheet:
        rows = [(n, [("before", before(n)), ("after", imgs[n])]) for n in imgs]
        bars = [hotbar([imgs[n] for n in list(imgs)[i:i + 9]]) for i in range(0, len(imgs), 9)]
        stack([review_sheet(rows, cols=4)] + bars).save(args.sheet)
    if stale:
        print(f"{len(stale)} stale, e.g. {stale[0]}")
        sys.exit(1)
    print(f"{'checked' if args.check else 'wrote'} {len(imgs)} items")


if __name__ == "__main__":
    main()
