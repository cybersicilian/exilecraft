#!/usr/bin/env python3
"""Pelts and pelt rugs (#1236): our own drawings, by vanilla's item rules, on palette.json ramps.

A rug is a whole skin laid flat, seen from above: head to the north (the block turns it to face away from whoever
laid it), forelegs and hind legs splayed to the corners, the tail to the south. Light from the top-left, a dome of
shade over the body (the skin lies over a slight hump), clumpy fur noise, rims in the material's own dark shades.

- The tinted rug and the pelt item are drawn in three layers, as a spawn egg is: `base` (grey fur, tinted with the
  species' egg background), `markings` (grey, tinted with the egg's spots: a dorsal saddle and blotches) and
  `details` (untinted: eyes, nose, claws; on the pelt, the rolled leather underside). One drawing serves every
  species, coloured by HuntBanners' method. The pelt item's layers come from a draft (layered_drafts.py) while its
  table names them.
- The big five (Ian's call) have rugs of their own, each told apart by what a hunter knows it by, not by colour
  alone: the tiger's transverse black stripes and white muzzle; the snow leopard's open rosettes and long thick tail;
  the gorilla's long arms, black hair and silver saddle; the elephant's flared ears, trunk, tusks and wrinkled grey
  skin; the rhinoceros's horn, plated folds at shoulder and hip, and stubby legs.

    python3 tools/textures/pelts.py                  # write the textures
    python3 tools/textures/pelts.py --sheet <png>    # also a review sheet (8x, plus tinted samples)
    python3 tools/textures/pelts.py --check          # exit 1 if any output is stale
"""
from __future__ import annotations

import argparse
import io
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
from pixel_style import N, Canvas, clumps  # noqa: E402
from item_drafts import drawn  # noqa: E402
from sprite_kit import ascii_canvas, dome_shade, mask_of, review_sheet  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures"
RAMPS: dict[str, list[str]] = json.loads((Path(__file__).parent / "palette.json").read_text())["ramps"]

# ---------------------------------------------------------------- silhouettes
# f fur, m marking, e eye, n nose, c claw, w white fur, t tusk or horn, k dark skin fold, s silver, x ear skin

TINTED = [
    "................",
    ".....ff..ff.....",
    ".....ffffff.....",
    ".....feffef.....",
    ".....ffffff.....",
    "......fnnf......",
    "..c...ffff...c..",
    "..fff.mmmm.fff..",
    "...fffmmmmfff...",
    "....ffmmmmff....",
    "....ffmmmmff....",
    "...fffmmmmfff...",
    "..fff.ffff.fff..",
    "..c...ffff...c..",
    "......ffff......",
    ".......ff.......",
]

TIGER = [
    "................",
    ".....ff..ff.....",
    ".....fmffmf.....",
    ".....wewwew.....",
    ".....mwwwwm.....",
    "......wnnw......",
    ".c....fmmf....c.",
    ".fmf.ffffff.fmf.",
    "..fmmmmffmmmmf..",
    "....ffffffff....",
    "...mmmmffmmmm...",
    "..fffffffffff...",
    ".fmf.mmmmmm.fmf.",
    ".c....ffff....c.",
    ".......mf.......",
    ".......fm.......",
]

SNOW_LEOPARD = [
    "................",
    "......f..f......",
    ".....ffffff.....",
    ".....feffef.....",
    ".....fwwwwf.....",
    "......wnnw......",
    ".c....ffff....c.",
    ".fff.fmfmff.fff.",
    "..fmffffffmff...",
    "....fmfffmff....",
    "....fffmffff....",
    "..ffmfffffmfff..",
    ".fff.ffmfff.fff.",
    ".c....ffff....c.",
    "......mfmf......",
    "......ffff......",
]

GORILLA = [
    "................",
    "......ffff......",
    ".....fkkkkf.....",
    ".....kekkek.....",
    ".....kknnkk.....",
    "c.....ffff.....c",
    "ff...ffffff...ff",
    ".fffffsssssffff.",
    "...ffsssssssf...",
    "....fssssssf....",
    "....ffssssff....",
    "...ffffffffff...",
    "..ff..ffff..ff..",
    "..c...ffff...c..",
    "................",
    "................",
]

ELEPHANT = [
    ".......kk.......",
    ".......kk.......",
    "......tkkt......",
    "..xxx.kffk.xxx..",
    ".xxxxxfeefxxxxx.",
    ".xxxxxffffxxxxx.",
    "..xxxffffffxxx..",
    "...fffffffffff..",
    "..ffffffffffff..",
    "..fffffffffff...",
    "..ffffffffffff..",
    "..fffffffffff...",
    "..fff.ffff.fff..",
    "..ccc.ffff.ccc..",
    ".......ff.......",
    ".......kk.......",
]

RHINOCEROS = [
    ".......tt.......",
    ".......tt.......",
    "......ftff......",
    ".....xfeefx.....",
    "......ffff......",
    "...c.kkkkkk.c...",
    "...ffffffffff...",
    "....ffffffff....",
    "....ffffffff....",
    "....ffffffff....",
    "....ffffffff....",
    "...fkkkkkkkkf...",
    "...ffffffffff...",
    "...c..ffff..c...",
    ".......ff.......",
    ".......kk.......",
]

PELT_ITEM = [
    "................",
    "....ff..ff......",
    "....ffffff......",
    "....feffef......",
    "....ffnnff......",
    "...c.ffff.c.....",
    "..fffmmmmfff....",
    "...ffmmmmmff....",
    "...fffmmmmfff...",
    "...ffmmmmmfff...",
    "..fffffmmffff...",
    "..fffffffffff.c.",
    ".cfLLLLLLLLLLff.",
    "..LLlllllllllL..",
    "...LLLLLLLLLL...",
    "................",
]

ALL = "fmewnctksxLl"


def ramp(name: str) -> list[str]:
    return RAMPS[name]


def fur(art: list[str], fur_mat: str, mark_mat: str | None, seed: int, flat: float = 0.55,
        mark_shift: int = 0) -> Canvas:
    """The skin: a dome of shade over the whole silhouette with clumpy fur noise; markings drawn on top of it in
    their own ramp at the same shade (so they keep the light), shifted by `mark_shift`."""
    body = mask_of(art, "fmwkxs")
    c = ascii_canvas(["." * N] * N, {"f": (fur_mat, 0)})
    dome_shade(c, body, fur_mat, seed, shades=(0, len(ramp(fur_mat)) - 1), grain=1.0, noise=0.5, height=0.35, flat=flat)
    if mark_mat:
        m = mask_of(art, "m")
        c.mat[m] = mark_mat
        c.idx[m] = np.clip(c.idx[m] + mark_shift - 2, 0, len(ramp(mark_mat)) - 1)
    return c


def put(c: Canvas, art: list[str], ch: str, mat: str, shade: int) -> None:
    m = mask_of(art, ch)
    c.mat[m], c.idx[m], c.alpha[m] = mat, shade, 255


def render(c: Canvas) -> Image.Image:
    return c.render(RAMPS)


# ---------------------------------------------------------------- the tinted rug and the pelt item (three layers)

def layers(art: list[str], seed: int, item: bool = False) -> dict[str, Image.Image]:
    base = fur(art, "fur_tint", None, seed)
    # The base layer leaves the marking pixels' fur in place, so the markings sit on fur, never on a hole.
    marks = ascii_canvas(["." * N] * N, {"m": ("fur_tint", 0)})
    m = mask_of(art, "m")
    marks.mat[m], marks.idx[m], marks.alpha[m] = "fur_tint", base.idx[m], 255
    marks.shift(m & (clumps(seed + 1, [0, 1], [3, 1], grain=1) == 1), -1, 0)
    details = ascii_canvas(["." * N] * N, {"e": ("ink", 0)})
    put(details, art, "e", "ink", 0)
    put(details, art, "n", "ink", 1)
    put(details, art, "c", "bone", 4)
    if item:  # the rolled underside: leather, lit along its top edge
        put(details, art, "L", "leather", 3)
        put(details, art, "l", "leather", 5)
        under = mask_of(art, "L")
        details.idx[under & (np.arange(N)[:, None] == 14)] = 2
    return {"base": render(base), "markings": render(marks), "details": render(details)}


# ---------------------------------------------------------------- the big five

def tiger() -> Image.Image:
    c = fur(TIGER, "tiger_fur", "ink", 9101, mark_shift=1)
    put(c, TIGER, "w", "salt", 4)
    put(c, TIGER, "e", "ink", 0)
    put(c, TIGER, "n", "fired_clay", 1)
    put(c, TIGER, "c", "bone", 4)
    return render(c)


def snow_leopard() -> Image.Image:
    c = fur(SNOW_LEOPARD, "salt", "ash", 9201, flat=0.4, mark_shift=1)
    put(c, SNOW_LEOPARD, "w", "salt", 5)
    put(c, SNOW_LEOPARD, "e", "verdigris", 3)
    put(c, SNOW_LEOPARD, "n", "ash", 1)
    put(c, SNOW_LEOPARD, "c", "bone", 4)
    # Rosettes: each spot ringed, light at the centre (open rosettes, not the tinted rug's blotches).
    m = mask_of(SNOW_LEOPARD, "m")
    c.idx[m] = 1
    return render(c)


def gorilla() -> Image.Image:
    c = fur(GORILLA, "ape_fur", None, 9301, flat=0.45)
    s = mask_of(GORILLA, "s")
    c.mat[s] = "salt"
    c.idx[s] = np.clip(c.idx[s] - 1, 1, 4)
    c.shift(s & (clumps(9302, [0, 1], [2, 1], grain=1) == 1), -1, 0)
    k = mask_of(GORILLA, "k")  # the bare face, a little lighter than the hair around it
    c.mat[k], c.idx[k] = "ape_fur", 4
    put(c, GORILLA, "e", "fired_clay", 1)
    put(c, GORILLA, "n", "ink", 0)
    put(c, GORILLA, "c", "ink", 2)
    return render(c)


def wrinkles(c: Canvas, mask: np.ndarray, seed: int, every: int = 3) -> None:
    """Skin creases: broken horizontal lines a shade darker, staggered row to row."""
    yy, xx = np.mgrid[0:N, 0:N]
    gaps = clumps(seed, [0, 1], [3, 1], grain=0) == 1
    c.shift(mask & ((yy + (xx // 5)) % every == 0) & ~gaps, -1, 0)


def elephant() -> Image.Image:
    c = fur(ELEPHANT, "ash", None, 9401, flat=0.7)
    body = mask_of(ELEPHANT, "f")
    wrinkles(c, body, 9402)
    # The ears: broad flaps a shade under the body, veined, lit along the top and left rim, dark at the trailing edge.
    ears = mask_of(ELEPHANT, "x")
    c.idx[ears] = 2
    c.shift(ears & (clumps(9403, [0, 1], [3, 1], grain=1) == 1), -1, 0)
    up, left = np.roll(ears, 1, 0), np.roll(ears, 1, 1)
    c.idx[ears & (~up | ~left)] = 3
    c.idx[ears & ~np.roll(ears, -1, 0)] = 1
    trunk = mask_of(ELEPHANT, "k")
    c.mat[trunk] = "ash"
    c.idx[trunk] = np.where(np.mgrid[0:N, 0:N][0] % 2 == 0, 2, 3)[trunk]
    put(c, ELEPHANT, "t", "bone", 5)
    put(c, ELEPHANT, "e", "ink", 1)
    put(c, ELEPHANT, "c", "bone", 3)
    return render(c)


def rhinoceros() -> Image.Image:
    c = fur(RHINOCEROS, "stone", None, 9501, flat=0.4)
    body = mask_of(RHINOCEROS, "f")
    wrinkles(c, body, 9502, every=4)
    folds = mask_of(RHINOCEROS, "k")
    c.mat[folds], c.idx[folds] = "stone", 1
    put(c, RHINOCEROS, "t", "bone", 3)
    horn_tip = np.zeros((N, N), bool)
    horn_tip[0, 7:9] = True
    c.idx[horn_tip] = 4
    put(c, RHINOCEROS, "x", "stone", 2)
    put(c, RHINOCEROS, "e", "ink", 0)
    put(c, RHINOCEROS, "c", "stone", 1)
    return render(c)


# ---------------------------------------------------------------- outputs (named in full, so coverage.py finds them)

def outputs() -> dict[Path, Image.Image]:
    rug = layers(TINTED, 9001)
    pelt = layers(PELT_ITEM, 9011, item=True)
    blk, itm = ASSETS / "block", ASSETS / "item"
    drafts = drawn()  # the item's layers, while layered_drafts.py draws them
    out = {
        blk / "pelt_rug_base.png": rug["base"],
        blk / "pelt_rug_markings.png": rug["markings"],
        blk / "pelt_rug_details.png": rug["details"],
        blk / "pelt_rug_tiger.png": tiger(),
        blk / "pelt_rug_snow_leopard.png": snow_leopard(),
        blk / "pelt_rug_gorilla.png": gorilla(),
        blk / "pelt_rug_elephant.png": elephant(),
        blk / "pelt_rug_rhinoceros.png": rhinoceros(),
        itm / "pelt_base.png": pelt["base"],
        itm / "pelt_markings.png": pelt["markings"],
        itm / "pelt_details.png": pelt["details"],
    }
    return {p: im for p, im in out.items() if f"exile_core:{p.relative_to(ASSETS).with_suffix('')}" not in drafts}


def tinted(layers3: list[Image.Image], bg: int, spots: int) -> Image.Image:
    """A preview of the three layers as the game tints them (multiply by the egg colours)."""
    out = Image.new("RGBA", (N, N))
    for im, col in zip(layers3, (bg, spots, 0xFFFFFF)):
        a = np.array(im).astype(float)
        a[..., :3] *= np.array([(col >> 16) & 255, (col >> 8) & 255, col & 255]) / 255
        out.alpha_composite(Image.fromarray(a.astype(np.uint8), "RGBA"))
    return out


def png_bytes(im: Image.Image) -> bytes:
    b = io.BytesIO()
    im.save(b, "PNG")
    return b.getvalue()


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet")
    ap.add_argument("--check", action="store_true")
    a = ap.parse_args()
    out = outputs()
    if a.check:
        stale = [p for p, im in out.items() if not p.exists() or
                 not np.array_equal(np.array(Image.open(p).convert("RGBA")), np.array(im))]
        for p in stale:
            print("stale:", p.relative_to(ROOT))
        return 1 if stale else 0
    for p, im in out.items():
        p.parent.mkdir(parents=True, exist_ok=True)
        im.save(p)
    if a.sheet:
        blk, itm = ASSETS / "block", ASSETS / "item"
        rug = [out[blk / f"pelt_rug_{k}.png"] for k in ("base", "markings", "details")]
        pel = [Image.open(itm / f"pelt_{k}.png").convert("RGBA") for k in ("base", "markings", "details")]
        # Egg colours: a wolf-ish grey/brown, Alex's seal-ish, and a red/black.
        eggs = [(0xD7D3D3, 0xCEAF96), (0x5D5148, 0x9E8B7C), (0xB02E26, 0x1D1D21)]
        rows = [("tinted rug", [(f"egg{i}", tinted(rug, *e)) for i, e in enumerate(eggs)]),
                ("pelt item", [(f"egg{i}", tinted(pel, *e)) for i, e in enumerate(eggs)])]
        for k in ("tiger", "snow_leopard", "gorilla", "elephant", "rhinoceros"):
            rows.append((k, [("rug", out[blk / f"pelt_rug_{k}.png"])]))
        review_sheet(rows, cols=1).save(a.sheet)
        print("sheet:", a.sheet)
    print(f"wrote {len(out)} textures")
    return 0


if __name__ == "__main__":
    sys.exit(main())
