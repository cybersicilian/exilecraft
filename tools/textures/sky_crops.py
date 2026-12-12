#!/usr/bin/env python3
"""The sky crops' block art (docs/sky-life.md, #2701), drawn by pixel_style's rules on palette.json ramps like the
keystone herbs and the dye plants: cloudcotton's and sunmelon's eight growth stages (vanilla's crop model) and starmoss
(a hanging tuft on the cross model). Their item icons are ChatGPT drafts fitted by item_drafts.py (sheet `sky_life`);
stormbloom, the eighth keystone herb, is keystone_herbs.py's.

Each is told apart by its habit:
- cloudcotton: three upright grey-green stalks; their bolls close green, split, and open as white puffs shaded sky-blue
  underneath, little clouds on stalks.
- sunmelon: a low sprawling vine of broad leaves; yellow flowers, then a green-gold fruit that ripens to a round gold
  melon with sunburst stripes, sitting on the ground in the middle of the vine.
- starmoss: pale sage strands hanging from the block above, with gold star specks.
- starheath (#3393): a low domed cushion of tiny dark leaves on the summits; shut by day, buds tight; open by night,
  pale star-flowers with gold eyes across its top.

    python3 tools/textures/sky_crops.py                 # write textures and models
    python3 tools/textures/sky_crops.py --sheet <png>   # also a review sheet at 8x
    python3 tools/textures/sky_crops.py --check         # exit 1 if any output is stale
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
from pixel_style import N, Canvas  # noqa: E402
from designs_wild import blot, stem  # noqa: E402
from keystone_herbs import png  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "mods/exile-wilderness/src/main/resources/assets/exile_wilderness"
RAMPS: dict[str, list[str]] = json.loads((Path(__file__).parent / "palette.json").read_text())["ramps"]
STAGES = 8

# ---------------------------------------------------------------- cloudcotton

COTTON_STALKS = [(4, 3), (8, 8), (12, 13)]  # (x at base, x at tip)
COTTON_HEIGHT = [3, 5, 7, 9, 10, 11, 12, 12]  # tallest stalk's height a stage; the side stalks stand 2 lower
BOLL_CLOSED = ["23", "34"]  # foliage: a closed green boll
BOLL_SPLIT = [".4.", "3W3", ".2."]  # W: a glimpse of white
PUFF = [".ab.", "abbc", "bccd", ".dd."]  # wraith_white, lit top-left; its underside goes sky-blue (sky_slime)
PUFF_SHADES = {"a": ("wraith_white", 6), "b": ("wraith_white", 5), "c": ("wraith_white", 4), "d": ("sky_slime", 4),
               "W": ("wraith_white", 5)}


def pblot(c: Canvas, filled: np.ndarray, x: int, y: int, art: list[str], mat: str):
    """Like blot, with letters looked up in PUFF_SHADES."""
    for dy, row in enumerate(art):
        for dx, ch in enumerate(row):
            yy, xx = y + dy, x + dx
            if ch == "." or not (0 <= yy < N and 0 <= xx < N):
                continue
            m, i = PUFF_SHADES[ch] if ch in PUFF_SHADES else (mat, int(ch))
            c.mat[yy, xx], c.idx[yy, xx] = m, i
            filled[yy, xx] = True


def cloudcotton(stage: int) -> Canvas:
    c = Canvas("foliage", 0)
    filled = np.zeros((N, N), bool)
    tall = COTTON_HEIGHT[stage]
    for i, (x0, x1) in enumerate(COTTON_STALKS):
        h = tall - (0 if i == 1 else 2)
        if h < 2:
            continue
        top = N - 1 - h
        stem(c, filled, x0, x1 if stage >= 2 else x0, top, [0, 1, 2, 2, 3, 3])
        for ly in range(N - 3, top + 2, -3):  # small leaves up the stalk, alternate sides
            side = -1 if (ly + i) % 2 else 1
            lx = x0 + round((x1 - x0) * (N - 1 - ly) / max(h, 1)) if stage >= 2 else x0
            blot(c, filled, lx + side if side > 0 else lx - 2, ly, ["34" if side > 0 else "43"], "foliage")
        if stage <= 1:
            blot(c, filled, x0 - 1, top, ["4.4"], "foliage")
        elif stage <= 4:
            if stage >= 3:
                blot(c, filled, x1 - 1 if x1 > x0 else x1, top - 1, BOLL_CLOSED, "foliage")
        elif stage == 5:
            pblot(c, filled, x1 - 1, top - 2, BOLL_SPLIT, "foliage")
        elif stage == 6:
            pblot(c, filled, x1 - 1, top - 2, BOLL_SPLIT if i != 1 else PUFF[1:], "foliage")
        else:
            pblot(c, filled, x1 - 2, top - 3, PUFF, "foliage")
    c.clear(~filled)
    return c


# ---------------------------------------------------------------- sunmelon

VINE = ["..45..", ".3454.", "234432", ".1221."]  # a broad leaf, lit top-left
FLOWER = [".E.", "EzE", ".E."]  # banana petals round a gold eye
FRUIT = {6: [".CD.", "BCDC", ".BB."],  # the young fruit, still green-gold (banana's dark end)
         7: ["..EF..", ".DEFE.", "CDFEDC", "BCDEDB", ".BCCB."]}  # ripe: round gold with a sunburst highlight  # the ripe sunmelon: banana with sunburst light stripes


def sunmelon(stage: int) -> Canvas:
    c = Canvas("foliage", 0)
    filled = np.zeros((N, N), bool)
    leaves = [(5, 0), (9, 0), (2, 1), (12, 1), (6, 3), (0, 3), (10, 3), (13, 4)][: 2 + stage]
    reach = [2, 3, 4, 5, 6, 6, 6, 6][stage]
    for dx in range(-reach, reach + 1):  # the runner along the ground
        x = 8 + dx
        if 0 <= x < N:
            c.idx[N - 1, x], filled[N - 1, x] = 1 + (dx % 2), True
    for i, (x, lift) in enumerate(leaves):
        if abs(x + 3 - 8) > reach + 2:
            continue
        y = N - 4 - lift - (1 if stage >= 3 else 0)
        blot(c, filled, x, y, VINE if stage >= 2 else ["34", "23"], "foliage")
        stem(c, filled, x + 2, x + 2, y + 3, [1, 2]) if y + 3 < N - 1 else None
    if 4 <= stage <= 5:
        for fx, fy in ((4, 7), (11, 8)) if stage == 5 else ((7, 8),):
            herbish(c, filled, fx, fy, FLOWER)
    if stage == 6:
        herbish(c, filled, 6, N - 4, FRUIT[6])
    if stage == 7:
        herbish(c, filled, 5, N - 6, FRUIT[7])
    c.clear(~filled)
    return c


def herbish(c: Canvas, filled: np.ndarray, x: int, y: int, art: list[str]):
    """Letters A-F on the banana ramp (the fruit and its petals), x y z on gold, digits on foliage."""
    for dy, row in enumerate(art):
        for dx, ch in enumerate(row):
            yy, xx = y + dy, x + dx
            if ch == "." or not (0 <= yy < N and 0 <= xx < N):
                continue
            if ch.isdigit():
                m, i = "foliage", int(ch)
            elif ch in "xyz":
                m, i = "gold", 2 + "xyz".index(ch)
            else:
                m, i = "banana", 1 + "ABCDEF".index(ch)
            c.mat[yy, xx], c.idx[yy, xx] = m, i
            filled[yy, xx] = True


# ---------------------------------------------------------------- starmoss

STRANDS = [(1, 9), (3, 13), (4, 6), (6, 15), (8, 11), (9, 7), (11, 14), (13, 9), (14, 12)]  # (x, length)
SPECKS = [(3, 11), (6, 9), (9, 5), (11, 12), (14, 8)]


def starmoss() -> Canvas:
    c = Canvas("salt", 0)
    filled = np.zeros((N, N), bool)
    for x, length in STRANDS:
        for y in range(length):
            t = y / max(length - 1, 1)
            sway = 1 if (y > length * 0.6 and x % 3 == 0) else 0
            xx = min(N - 1, x + sway)
            if y < 2:  # rooted in the block above
                c.mat[y, xx], c.idx[y, xx] = "foliage", 2 + (y % 2)
            elif (y + x) % 3:  # sage: pale green strands with silver ones among them
                c.mat[y, xx], c.idx[y, xx] = "foliage", 5 - int(t * 2)
            else:
                c.mat[y, xx], c.idx[y, xx] = "salt", 4 - int(t * 2)
            filled[y, xx] = True
    for x, y in SPECKS:
        c.mat[y, x], c.idx[y, x] = "gold", 6
        filled[y, x] = True
    c.clear(~filled)
    return c


# ---------------------------------------------------------------- starheath

CUSHION = [  # rows from the ground up: (first x, last x)
    (2, 13), (1, 14), (1, 14), (2, 13), (3, 12), (5, 10)]
STARS = [(3, 12), (6, 11), (9, 12), (12, 13), (5, 14), (8, 14), (11, 11), (7, 10)]  # (x, y) of each flower


def starheath(open_: bool) -> Canvas:
    c = Canvas("salt", 0)
    filled = np.zeros((N, N), bool)
    for i, (x0, x1) in enumerate(CUSHION):
        y = N - 1 - i
        for x in range(x0, x1 + 1):
            edge = x in (x0, x1) or i == len(CUSHION) - 1
            c.mat[y, x], c.idx[y, x] = "foliage", (2 if edge else 3) + ((x * 7 + y) % 3 == 0)
            filled[y, x] = True
    for x, y in STARS:
        if open_:
            for dx, dy in ((0, 0), (-1, 0), (1, 0), (0, -1), (0, 1)):
                xx, yy = x + dx, y + dy
                if 0 <= xx < N and 0 <= yy < N:
                    c.mat[yy, xx], c.idx[yy, xx] = ("gold", 6) if (dx, dy) == (0, 0) else ("salt", 6)
                    filled[yy, xx] = True
        else:
            c.mat[y, x], c.idx[y, x] = "sky_slime", 2
            filled[y, x] = True
    c.clear(~filled)
    return c


# ---------------------------------------------------------------- outputs


def textures() -> dict[str, Image.Image]:
    out = {}
    for s in range(STAGES):
        out[f"block/cloudcotton_stage{s}"] = cloudcotton(s).render(RAMPS)
        out[f"block/sunmelon_stage{s}"] = sunmelon(s).render(RAMPS)
    out["block/starmoss"] = starmoss().render(RAMPS)
    out["block/starheath"] = starheath(False).render(RAMPS)
    out["block/starheath_open"] = starheath(True).render(RAMPS)
    return out


def models() -> dict[str, dict]:
    out = {}
    for crop in ("cloudcotton", "sunmelon"):
        for s in range(STAGES):
            out[f"block/{crop}_stage{s}"] = {"parent": "minecraft:block/crop", "render_type": "minecraft:cutout",
                                             "textures": {"crop": f"exile_wilderness:block/{crop}_stage{s}"}}
    out["block/starmoss"] = {"parent": "minecraft:block/cross", "render_type": "minecraft:cutout",
                             "textures": {"cross": "exile_wilderness:block/starmoss"}}
    for k in ("starheath", "starheath_open"):
        out[f"block/{k}"] = {"parent": "minecraft:block/cross", "render_type": "minecraft:cutout",
                             "textures": {"cross": f"exile_wilderness:block/{k}"}}
    return out


def outputs() -> dict[Path, bytes]:
    files = {ASSETS / "textures" / f"{k}.png": png(v) for k, v in textures().items()}
    files.update({ASSETS / "models" / f"{k}.json": (json.dumps(v, indent=2) + "\n").encode() for k, v in models().items()})
    return files


def sheet(path: Path) -> None:
    """Cloudcotton's stages, sunmelon's, then starmoss, at 8x on a grass-dark ground."""
    imgs = textures()
    rows = [[f"block/cloudcotton_stage{s}" for s in range(STAGES)], [f"block/sunmelon_stage{s}" for s in range(STAGES)],
            ["block/starmoss", "block/starheath", "block/starheath_open"]]
    out = Image.new("RGBA", (STAGES * 136 + 8, len(rows) * 136 + 8), (52, 58, 44, 255))
    for j, row in enumerate(rows):
        for i, k in enumerate(row):
            im = imgs[k].resize((128, 128), Image.NEAREST)
            out.paste(im, (8 + i * 136, 8 + j * 136), im)
    out.save(path)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet", type=Path)
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    files = outputs()
    stale = [p for p, b in files.items() if not p.exists() or p.read_bytes() != b]
    if not args.check:
        for p, b in files.items():
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_bytes(b)
    if args.sheet:
        sheet(args.sheet)
    if args.check and stale:
        sys.exit(f"{len(stale)} stale, e.g. {stale[0].relative_to(ROOT)}")
    print("sky crops up to date" if args.check else f"wrote {len(files)} sky crop files")


if __name__ == "__main__":
    main()
