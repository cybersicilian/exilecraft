#!/usr/bin/env python3
"""The eight keystone herbs (#1310; stormbloom, sky life #2701): each plant in bud and in bloom (block/herb/<herb>_bud, _bloom, on vanilla's
cross model) and its picked bloom (item/herb/<herb>_bloom, a cut sprig), drawn by pixel_style's rules on palette.json
ramps. The plant's own item shows it in bud, as vanilla's flower items show their block.

Each herb is told apart by its habit, not by colour alone:
- sunwort: upright stems with paired leaves under a flat head of golden five-petal stars (St John's wort).
- nightlace: thin twining stems under domed umbels of pale lilac lace.
- flickerroot: a low rosette on moss, pale roots showing, with round glowing orbs.
- rainleaf: broad cupped grey-teal leaves (they catch the rain) under small blue cups.
- frostspine: a spiny stalk, its spines frost-tipped, under a violet thistle head.
- gravebell: an arched stem hung with dusky violet bells.
- cinderbloom: a charred stem with few blade leaves under flame-shaped red-orange petals.
- stormbloom: a slate stalk bent by the wind, forked blade leaves, under a jagged forked burst of electric blue.

A picked bloom that item_drafts.py fits from a ChatGPT draft is that script's, so it is skipped here.

    python3 tools/textures/keystone_herbs.py                 # write textures and models
    python3 tools/textures/keystone_herbs.py --sheet <png>   # also a review sheet at 8x
    python3 tools/textures/keystone_herbs.py --check         # exit 1 if any output is stale
"""
from __future__ import annotations

import argparse
import io
import json
import sys
from dataclasses import dataclass
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
from pixel_style import N, Canvas  # noqa: E402
from designs_wild import stem  # noqa: E402
from item_drafts import drawn  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "mods/exile-core/src/main/resources/assets/exile_core"
RAMPS: dict[str, list[str]] = json.loads((Path(__file__).parent / "palette.json").read_text())["ramps"]
Art = list[str]

# ---------------------------------------------------------------- shapes
# Digits 0-5 are the stem material's shades, A-F the petal's, x y z the accent's dark, mid and light; '.' is clear.

LEAF = {"r": ["34..", "4543", ".321"], "l": ["..43", "3454", "123."]}  # a small pointed leaf, lit top-left
BLADE = {"r": ["..4", ".3.", "2.."], "l": ["4..", ".3.", "..2"]}  # a narrow leaf held up
CUP = {"r": ["4..4", "3543", ".32."], "l": ["4..4", "3453", ".23."]}  # a broad leaf cupped upward
ROOT_ = {"r": ["z..", ".y."], "l": ["..z", ".y."]}  # a pale root showing above the moss
SPINE = {"r": ["z.", ".2"], "l": [".z", "2."]}  # a frost-tipped spine

HEADS: dict[str, dict[str, Art]] = {  # herb -> {"bud", "open"}
    "sunwort": {"bud": [".E.", "3D2", ".2."],
                "open": [".F.E.", "FEzEC", ".DyC.", "..C.."]},
    "nightlace": {"bud": [".D.", "CDC", ".2."],
                  "open": ["..F.E..", ".EDFDE.", "F.EyE.D", ".C.2.C."]},
    "flickerroot": {"bud": [".B.", "2C2"],
                    "open": [".E.", "EFD", ".C."]},
    "rainleaf": {"bud": [".D.", ".C.", "2.2"],
                 "open": ["E..E", "DFED", ".CB."]},
    "frostspine": {"bud": ["z.z", "343", ".2."],
                   "open": ["E.F.E", ".DED.", "CDEDC", ".343.", "..2.."]},
    "gravebell": {"bud": [".2.", "ED.", ".C."],
                  "open": [".2.", "EFD", "DFC", "D.C"]},
    "cinderbloom": {"bud": [".D.", "CDC", ".x."],
                    "open": ["E.F.E", "DEFED", "CDEDC", ".CxC."]},
    "stormbloom": {"bud": [".z.", "BCB", ".3."],
                   "open": ["E.F.E", ".DzD.", "CEDEC", "B.C.B", "..3.."]},
}


@dataclass
class Herb:
    stem_mat: str
    petal: str
    accent: str
    stems: list[tuple[int, int, int]]  # (x at base, x at tip, tip y); a head sits on every tip
    leaves: list[tuple[int, int, str, str]]  # (x, y, side, kind)
    hang: bool = False  # heads hang below the tip (bells)
    base: int = N - 1
    accent_shades: tuple[int, int, int] = (1, 3, 5)


HERBS: dict[str, Herb] = {
    "sunwort": Herb("foliage", "sunwort", "gold", [(8, 8, 5), (6, 4, 7), (10, 12, 7)],
                    [(7, 11, "l", "leaf"), (8, 11, "r", "leaf"), (5, 9, "l", "leaf"), (11, 9, "r", "leaf")]),
    "nightlace": Herb("foliage", "nightlace", "nightlace", [(7, 4, 7), (8, 9, 4), (9, 12, 8)],
                      [(6, 12, "l", "leaf"), (9, 10, "r", "leaf"), (4, 10, "l", "blade")], accent_shades=(0, 2, 4)),
    "flickerroot": Herb("foliage", "flickerroot", "bone", [(6, 4, 10), (8, 8, 9), (10, 12, 11)],
                        [(3, 13, "l", "leaf"), (9, 13, "r", "leaf"), (2, 14, "l", "root"), (11, 14, "r", "root")]),
    "rainleaf": Herb("rainleaf_leaf", "rainleaf", "rainleaf", [(7, 6, 5), (9, 10, 6)],
                     [(2, 11, "l", "cup"), (9, 10, "r", "cup"), (3, 7, "l", "cup")]),
    "frostspine": Herb("foliage", "frostspine", "salt", [(8, 8, 5)],
                       [(5, 12, "l", "spine"), (9, 10, "r", "spine"), (6, 8, "l", "spine"), (9, 13, "r", "spine"),
                        (6, 10, "l", "blade")]),
    "gravebell": Herb("foliage", "gravebell", "gravebell", [(5, 7, 3), (5, 11, 4)],
                      [(3, 11, "l", "leaf"), (6, 13, "r", "leaf")], hang=True),
    "cinderbloom": Herb("cinderite", "cinderbloom", "ember", [(8, 7, 5), (6, 4, 8), (10, 12, 8)],
                        [(4, 11, "l", "blade"), (10, 11, "r", "blade"), (7, 13, "l", "blade")], accent_shades=(2, 3, 4)),
    "stormbloom": Herb("steel", "resonance", "wraith_white", [(7, 9, 5), (9, 12, 8)],
                       [(6, 12, "l", "blade"), (10, 10, "r", "blade"), (8, 9, "l", "blade"), (11, 13, "r", "blade")],
                       accent_shades=(4, 5, 6)),
}
KINDS = {"leaf": LEAF, "blade": BLADE, "cup": CUP, "root": ROOT_, "spine": SPINE}


def put(c: Canvas, filled: np.ndarray, x: int, y: int, art: Art, h: Herb):
    """Stamp `art` with its top-left at (x, y): digits on the stem material, letters on the petal, xyz the accent."""
    for dy, row in enumerate(art):
        for dx, ch in enumerate(row):
            yy, xx = y + dy, x + dx
            if ch == "." or not (0 <= yy < N and 0 <= xx < N):
                continue
            if ch.isdigit():
                mat, shade = h.stem_mat, int(ch)
            elif ch in "xyz":
                mat, shade = h.accent, h.accent_shades["xyz".index(ch)]
            else:
                mat, shade = h.petal, "ABCDEF".index(ch)
            c.mat[yy, xx], c.idx[yy, xx] = mat, shade
            filled[yy, xx] = True


def leaf(c: Canvas, filled: np.ndarray, x: int, y: int, side: str, kind: str, h: Herb):
    art = KINDS[kind][side]
    put(c, filled, x if side == "r" else x - len(art[0]) + 1, y, art, h)


def plant(name: str, state: str) -> Canvas:
    """The herb rooted on its block: stems shaded dark at the root, leaves, and a head on every tip."""
    h = HERBS[name]
    c = Canvas(h.stem_mat, 0)
    filled = np.zeros((N, N), bool)
    for x0, x1, top in h.stems:
        if h.hang:  # an arched stem: up, then over to where the bell hangs
            stem(c, filled, x0, x0, top + 1, [0, 1, 2, 3, 3, 4])
            stem(c, filled, x0, x1, top, [3, 4], base=top + 1)
        else:
            stem(c, filled, x0, x1, top, [0, 1, 2, 2, 3, 3, 4])
    for x, y, side, kind in h.leaves:
        leaf(c, filled, x, y, side, kind, h)
    head = HEADS[name][state]
    for _, x1, top in h.stems:
        w = len(head[0])
        put(c, filled, x1 - w // 2, top + 1 if h.hang else top - len(head) + 1, head, h)
    c.clear(~filled)
    return c


def sprig(name: str) -> Canvas:
    """The picked bloom: a short cut stem leaning up-right, one leaf, the open head at its tip."""
    h = HERBS[name]
    c = Canvas(h.stem_mat, 0)
    filled = np.zeros((N, N), bool)
    head = HEADS[name]["open"]
    hw, hh = len(head[0]), len(head)
    tip_x, tip_y = 10, 4 + hh
    stem(c, filled, 4, tip_x, tip_y, [1, 2, 3, 3, 4], base=14)
    leaf(c, filled, 6, 10, "l", "blade" if name == "cinderbloom" else "leaf", h)
    if h.hang:
        put(c, filled, tip_x - hw // 2, tip_y + 1, head, h)
    else:
        put(c, filled, tip_x - hw // 2, tip_y - hh + 1, head, h)
    c.clear(~filled)
    return c


DRAFTED = drawn()


def textures() -> dict[str, Image.Image]:
    out = {}
    for name in HERBS:
        out[f"block/herb/{name}_bud"] = plant(name, "bud").render(RAMPS)
        out[f"block/herb/{name}_bloom"] = plant(name, "open").render(RAMPS)
        if f"exile_core:item/herb/{name}_bloom" not in DRAFTED:
            out[f"item/herb/{name}_bloom"] = sprig(name).render(RAMPS)
    return out


def models() -> dict[str, dict]:
    out = {}
    for name in HERBS:
        for state in ("bud", "bloom"):
            out[f"block/{name}_{state}"] = {"parent": "minecraft:block/cross", "render_type": "minecraft:cutout",
                                            "textures": {"cross": f"exile_core:block/herb/{name}_{state}"}}
        out[f"item/{name}"] = {"parent": "minecraft:item/generated",
                               "textures": {"layer0": f"exile_core:block/herb/{name}_bud"}}
        out[f"item/{name}_bloom"] = {"parent": "minecraft:item/generated",
                                     "textures": {"layer0": f"exile_core:item/herb/{name}_bloom"}}
    return out


def png(im: Image.Image) -> bytes:
    buf = io.BytesIO()
    im.save(buf, "PNG")
    return buf.getvalue()


def outputs() -> dict[Path, bytes]:
    files = {ASSETS / "textures" / f"{k}.png": png(v) for k, v in textures().items()}
    files.update({ASSETS / "models" / f"{k}.json": (json.dumps(v, indent=2) + "\n").encode() for k, v in models().items()})
    return files


def sheet(path: Path) -> None:
    """One row per herb: bud, bloom and the picked bloom at 8x, on a grass-dark ground."""
    imgs = textures()
    out = Image.new("RGBA", (3 * 136 + 8, len(HERBS) * 136 + 8), (52, 58, 44, 255))
    for j, name in enumerate(HERBS):
        for i, k in enumerate((f"block/herb/{name}_bud", f"block/herb/{name}_bloom", f"item/herb/{name}_bloom")):
            if k not in imgs:
                continue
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
    print("keystone herbs up to date" if args.check else f"wrote {len(files)} keystone herb files")


if __name__ == "__main__":
    main()
