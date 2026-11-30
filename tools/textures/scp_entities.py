#!/usr/bin/env python3
"""Exile: SCP's entity and item textures, drawn from scratch in vanilla's style.

Run: python3 tools/textures/scp_entities.py   (writes into mods/exile-scp/src/main/resources/assets/exile_scp/textures)

Our own designs (no art from the game the creatures come from): clumpy three-to-five-shade faces lit from the top
left, top faces lighter and bottom faces darker, as Mojang shades mobs. Each box of a model is painted through its
box-UV regions (top, bottom, east, north, west, south), so a texture matches its model's `texOffs` exactly.

EX-002 Composer (ComposerModel, 64 x 64): legs at (0,0) and (12,0) 3x22x3, arms at (24,0) and (36,0) 3x26x3,
hands at (48,0) and (48,5) 3x3x2, torso at (0,29) 10x16x6, pelvis at (32,29) 8x3x4, head at (32,36) 5x5x5,
horns at (52,36) and (56,36) 1x5x1: a cracked porcelain shell over red flesh, with holes through the chest.

The breach (block, 16 x 16): a torn dark hole with pale edges. Items: porcelain shard, composer organ.

EX-001 Carbuncle (CarbuncleModel, 64 x 32): base disc at (0,0) 10x1x10, body at (0,11) 8x7x8, mouth ring at
(32,11) 6x2x6, tentacle segment at (40,0) 2x2x2, tip at (48,0) 3x3x3. Three skins: plain, fungal, tainted.
"""
from __future__ import annotations

import os

import numpy as np
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "..", "mods", "exile-scp", "src", "main", "resources",
                    "assets", "exile_scp", "textures")


def hexes(*cs: str) -> list[tuple[int, int, int, int]]:
    return [(int(c[1:3], 16), int(c[3:5], 16), int(c[5:7], 16), 255) for c in cs]


SKINS = {
    # wet red flesh, dark to light
    "carbuncle": dict(ramp=hexes("#2e0a0f", "#4f141a", "#6c1d22", "#8a2b2c", "#a83f3b", "#c45e52", "#dd8a7a"),
                      spot=hexes("#e9b3a3", "#f3d2c4"), spot_rate=0.025, mouth=hexes("#12040a", "#2a0a10", "#e8c9b0")),
    # flesh gone dull brown-pink, with cream and tan caps and spore dust
    "carbuncle_fungal": dict(ramp=hexes("#2a1714", "#43261f", "#5c3529", "#764736", "#8f5d46", "#a9775d", "#c49a7c"),
                             spot=hexes("#d8c7a4", "#efe4c8"), spot_rate=0.05, mouth=hexes("#140a08", "#2b1810", "#e6dcc0"),
                             caps=hexes("#7a4a2a", "#a46a3c", "#d6b98a")),
    # bruised grey-violet flesh with yellow-green pustules
    "carbuncle_tainted": dict(ramp=hexes("#17121b", "#271e2c", "#382b3c", "#4b394d", "#5f4a5e", "#775f72", "#93808d"),
                              spot=hexes("#9fb43c", "#d2e06a"), spot_rate=0.04, mouth=hexes("#0a080c", "#1b1420", "#c9d48a")),
}


def box_regions(u: int, v: int, w: int, h: int, d: int) -> dict[str, tuple[int, int, int, int]]:
    """Minecraft's box UV: each face's (x, y, width, height) on the sheet."""
    return {
        "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d),
        "east": (u, v + d, d, h), "north": (u + d, v + d, w, h),
        "west": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h),
    }


def clumps(rng: np.random.Generator, w: int, h: int, lo: int, hi: int) -> np.ndarray:
    """Clumpy shade indices in [lo, hi]: coarse noise, smoothed once, so shades sit in patches, not salt."""
    coarse = rng.integers(lo, hi + 1, size=(h + 2, w + 2)).astype(float)
    smooth = (coarse[:-2, 1:-1] + coarse[2:, 1:-1] + coarse[1:-1, :-2] + coarse[1:-1, 2:] + 2 * coarse[1:-1, 1:-1]) / 6
    jitter = rng.choice([-1, 0, 0, 0, 1], size=(h, w))
    return np.clip(np.rint(smooth + jitter * 0.6), lo, hi).astype(int)


def paint_face(px, skin, rng, x, y, w, h, face: str):
    ramp = skin["ramp"]
    top = len(ramp) - 1
    lo, hi = {"top": (3, top), "bottom": (0, 2), "north": (2, top - 1), "south": (1, top - 2),
              "east": (2, top - 1), "west": (1, top - 2)}[face]
    idx = clumps(rng, w, h, lo, hi)
    if face in ("north", "south", "east", "west") and h > 2:
        idx[0, :] = np.minimum(idx[0, :] + 1, top)       # lit top edge
        idx[-1, :] = np.maximum(idx[-1, :] - 1, 0)        # shaded bottom edge
        idx[:, 0] = np.minimum(idx[:, 0] + (1 if face in ("north", "east") else 0), top)
    for j in range(h):
        for i in range(w):
            px[x + i, y + j] = ramp[idx[j, i]]
    # suckers, spores or pustules: a pale dot with a darker rim below it
    for j in range(1, h - 1):
        for i in range(w):
            if rng.random() < skin["spot_rate"]:
                px[x + i, y + j] = skin["spot"][rng.integers(0, 2)]
                if j + 1 < h:
                    px[x + i, y + j + 1] = ramp[max(0, idx[min(j + 1, h - 1), i] - 2)]


def veins(px, skin, rng, x, y, w, h, n: int):
    """Dark veins running down a side: short wandering lines."""
    dark = skin["ramp"][1]
    for _ in range(n):
        cx, cy = x + int(rng.integers(0, w)), y + int(rng.integers(0, max(1, h // 3)))
        for _ in range(int(rng.integers(3, h + 1))):
            if x <= cx < x + w and y <= cy < y + h:
                px[cx, cy] = dark
            cy += 1
            cx += int(rng.choice([-1, 0, 0, 1]))


def paint_box(px, skin, rng, u, v, w, h, d, faces=("top", "bottom", "north", "south", "east", "west")):
    regions = box_regions(u, v, w, h, d)
    for f in faces:
        paint_face(px, skin, rng, *regions[f], f)
    return regions


def carbuncle(name: str, seed: int) -> Image.Image:
    skin = SKINS[name]
    rng = np.random.default_rng(seed)
    img = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    px = img.load()
    ramp = skin["ramp"]
    # base disc: the grip against the ceiling; its underside shows as a ridged rim round the body
    base = paint_box(px, skin, rng, 0, 0, 10, 1, 10)
    bx, by, bw, bh = base["bottom"]
    for j in range(bh):
        for i in range(bw):
            if i in (0, bw - 1) or j in (0, bh - 1):
                px[bx + i, by + j] = ramp[2]
            elif (i + j) % 3 == 0 and (i in (1, bw - 2) or j in (1, bh - 2)):
                px[bx + i, by + j] = ramp[4]
    # the body: a hanging sack with veins down its sides
    body = paint_box(px, skin, rng, 0, 11, 8, 7, 8)
    for f in ("north", "south", "east", "west"):
        veins(px, skin, rng, *body[f], n=2)
    if "caps" in skin:  # fungal: small caps sprouting from the sides
        caps = skin["caps"]
        for f in ("north", "south", "east", "west"):
            fx, fy, fw, fh = body[f]
            for _ in range(2):
                cx, cy = fx + int(rng.integers(1, fw - 2)), fy + int(rng.integers(1, fh - 2))
                px[cx, cy], px[cx + 1, cy] = caps[2], caps[1]
                px[cx, cy + 1], px[cx + 1, cy + 1] = caps[0], caps[0]
    # the mouth ring: lips on the sides; its underside is the mouth, dark in the middle with pale teeth round it
    mouth = paint_box(px, skin, rng, 32, 11, 6, 2, 6)
    mx, my, mw, mh = mouth["bottom"]
    gullet, throat, tooth = skin["mouth"]
    for j in range(mh):
        for i in range(mw):
            edge = i in (0, mw - 1) or j in (0, mh - 1)
            px[mx + i, my + j] = (tooth if (i + j) % 2 == 0 else ramp[3]) if edge else (gullet if 1 < i < mw - 2 and 1 < j < mh - 2 else throat)
    # tentacle: banded segments with suckers, and a swollen sticky tip with a wet highlight
    seg = paint_box(px, skin, rng, 40, 0, 2, 2, 2)
    for f in ("north", "south", "east", "west"):
        sx, sy, _, _ = seg[f]
        px[sx, sy + 1] = skin["spot"][0]
    tip = paint_box(px, skin, rng, 48, 0, 3, 3, 3)
    for f in ("north", "east", "top"):
        tx, ty, _, _ = tip[f]
        px[tx, ty] = skin["spot"][1]
    return img


PORCELAIN = dict(ramp=hexes("#5f5a55", "#8a857c", "#aaa399", "#c4bdb1", "#d8d2c6", "#e8e3d8", "#f6f3ec"),
                 spot=hexes("#b9b2a6", "#ffffff"), spot_rate=0.015)
FLESH = SKINS["carbuncle"]
BONE = dict(ramp=hexes("#1b1716", "#2c2624", "#3d3532", "#4f4541", "#62574f", "#7a6d62", "#94867a"),
            spot=hexes("#a89a8c", "#c2b4a4"), spot_rate=0.0)


def crack(px, rng, x, y, w, h, n: int, dark):
    """Hairline cracks across porcelain: short jagged runs of the darkest shade."""
    for _ in range(n):
        cx, cy = x + int(rng.integers(0, w)), y + int(rng.integers(0, h))
        for _ in range(int(rng.integers(2, 6))):
            if x <= cx < x + w and y <= cy < y + h:
                px[cx, cy] = dark
            cx += int(rng.choice([-1, 0, 1]))
            cy += int(rng.choice([0, 1, 1]))


def hole(px, x, y, rim, deep):
    """A hole through the shell: a 2x2 dark pit with a flesh rim below and to the right."""
    for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
        px[x + dx, y + dy] = deep
    px[x + 2, y + 1] = rim
    px[x, y + 2] = rim
    px[x + 1, y + 2] = rim


def composer(seed: int) -> Image.Image:
    rng = np.random.default_rng(seed)
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    px = img.load()
    dark = PORCELAIN["ramp"][0]
    # legs and arms: porcelain with the flesh showing through at the joints
    for u in (0, 12):
        r = paint_box(px, PORCELAIN, rng, u, 0, 3, 22, 3)
        for f in ("north", "south", "east", "west"):
            fx, fy, fw, fh = r[f]
            crack(px, rng, fx, fy, fw, fh, 3, dark)
            for i in range(fw):
                px[fx + i, fy + 10] = FLESH["ramp"][3]
                px[fx + i, fy + 11] = FLESH["ramp"][2]
    for u in (24, 36):
        r = paint_box(px, PORCELAIN, rng, u, 0, 3, 26, 3)
        for f in ("north", "south", "east", "west"):
            fx, fy, fw, fh = r[f]
            crack(px, rng, fx, fy, fw, fh, 3, dark)
            for i in range(fw):  # the elbow, and raw flesh from the wrist down
                px[fx + i, fy + 12] = FLESH["ramp"][3]
                for j in range(22, fh):
                    px[fx + i, fy + j] = FLESH["ramp"][2 + (i + j) % 2]
    for v in (0, 5):  # hooked fingers: dark bone
        paint_box(px, BONE, rng, 48, v, 3, 3, 2)
    # torso: holes through the chest, with ribbons of flesh hanging from the lowest ones
    r = paint_box(px, PORCELAIN, rng, 0, 29, 10, 16, 6)
    deep, rim = hexes("#0b0405")[0], FLESH["ramp"][4]
    for f in ("north", "south", "east", "west"):
        fx, fy, fw, fh = r[f]
        crack(px, rng, fx, fy, fw, fh, 5, dark)
    nx, ny, nw, nh = r["north"]
    for hx, hy in ((2, 3), (6, 2), (4, 7), (1, 10), (7, 9)):
        hole(px, nx + hx, ny + hy, rim, deep)
    for i in (2, 7):  # flesh ribbons
        for j in range(12, 16):
            px[nx + i, ny + j] = FLESH["ramp"][2 + j % 2]
    sx, sy, sw, sh = r["south"]
    for hx, hy in ((3, 4), (5, 9)):
        hole(px, sx + hx, sy + hy, rim, deep)
    paint_box(px, PORCELAIN, rng, 32, 29, 8, 3, 4)
    # head: a smooth blank face with one long dark slit
    h = paint_box(px, PORCELAIN, rng, 32, 36, 5, 5, 5)
    fx, fy, fw, fh = h["north"]
    for j in range(1, 5):
        px[fx + 2, fy + j] = deep
    px[fx + 2, fy + 4] = rim
    for u in (52, 56):
        paint_box(px, BONE, rng, u, 36, 1, 5, 1)
    return img


def shard() -> Image.Image:
    art = ["................", "................", ".........#......", "........#o#.....", ".......#oo+#....",
           "......#ooo++#...", ".....#oooo++#...", "....#ooxoo+-#...", "...#oooxo++-#...", "...#ooooxx+-#...",
           "....#ooo++--#...", ".....##o+--#....", ".......##-#.....", ".........#......", "................", "................"]
    ramp = PORCELAIN["ramp"]
    return draw(art, {"#": ramp[0], "o": ramp[5], "+": ramp[3], "-": ramp[2], "x": ramp[1]})


def organ() -> Image.Image:
    art = ["................", "....##....##....", "...#oo#..#oo#...", "...#o+####+o#...", "....#++++++#....",
           "....#+xx+x+#....", "...#++x++++-#...", "...#+++x+x+-#...", "...#++++++--#...", "....#+x++x-#....",
           "....#+++++-#....", ".....#+--+#.....", "......#--#......", ".......##.......", "................", "................"]
    f = FLESH["ramp"]
    return draw(art, {"#": f[0], "o": f[5], "+": f[3], "-": f[1], "x": hexes("#1a0508")[0]})


def breach() -> Image.Image:
    rng = np.random.default_rng(5)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    edge = hexes("#3b3346", "#6d6280", "#b9b0c8", "#e6e0ef")
    for y in range(16):
        for x in range(16):
            d = abs(x - 7.5) / 3.2 + abs(y - 7.5) / 7.5 + rng.random() * 0.25
            if d < 0.7:
                px[x, y] = (6, 4, 10, 235)
            elif d < 0.95:
                px[x, y] = edge[0] if rng.random() < 0.6 else (14, 10, 20, 235)
            elif d < 1.15:
                px[x, y] = edge[1 + int(rng.random() * 3 * (1.15 - d) / 0.2)] if rng.random() < 0.8 else edge[1]
            elif d < 1.3 and rng.random() < 0.35:
                px[x, y] = (*edge[2][:3], 120)
    return img


def draw(art: list[str], colours: dict) -> Image.Image:
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y, row in enumerate(art):
        for x, ch in enumerate(row):
            if ch in colours:
                px[x, y] = colours[ch]
    return img


def item(cooked: bool) -> Image.Image:
    """A lumpy chunk of carbuncle with suckers; cooked, it is browned and the suckers are scorched."""
    flesh = hexes("#3a0c12", "#6c1d22", "#a83f3b", "#c45e52", "#dd8a7a") if not cooked else \
        hexes("#2a160c", "#5a3018", "#8a5226", "#b07436", "#cf9a58")
    sucker = hexes("#f3d2c4")[0] if not cooked else hexes("#e9cf9e")[0]
    art = [
        "................",
        "................",
        "......####......",
        "....##++++##....",
        "...#++oo+++o#...",
        "..#++o++++++##..",
        "..#+++++o++++#..",
        ".#++o+++++o++#..",
        ".#+++++o+++++-#.",
        ".#++o++++++o+-#.",
        "..#++++o++++--#.",
        "..#-+++++++---#.",
        "...#---+-----#..",
        "....##-----##...",
        "......#####.....",
        "................",
    ]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    rng = np.random.default_rng(7 if cooked else 3)
    for y, row in enumerate(art):
        for x, ch in enumerate(row):
            if ch == "#":
                px[x, y] = flesh[0]
            elif ch == "+":
                light = 4 if (x + y < 12 and rng.random() < 0.5) else 3 if x + y < 16 else 2
                px[x, y] = flesh[light - (1 if rng.random() < 0.2 else 0)]
            elif ch == "-":
                px[x, y] = flesh[1]
            elif ch == "o":
                px[x, y] = sucker
    return img


def main() -> None:
    os.makedirs(os.path.join(ROOT, "entity"), exist_ok=True)
    os.makedirs(os.path.join(ROOT, "item"), exist_ok=True)
    for seed, name in enumerate(SKINS):
        carbuncle(name, 11 + seed).save(os.path.join(ROOT, "entity", f"{name}.png"))
    item(False).save(os.path.join(ROOT, "item", "raw_carbuncle.png"))
    item(True).save(os.path.join(ROOT, "item", "cooked_carbuncle.png"))
    composer(23).save(os.path.join(ROOT, "entity", "composer.png"))
    shard().save(os.path.join(ROOT, "item", "porcelain_shard.png"))
    organ().save(os.path.join(ROOT, "item", "composer_organ.png"))
    os.makedirs(os.path.join(ROOT, "block"), exist_ok=True)
    breach().save(os.path.join(ROOT, "block", "breach.png"))
    print("wrote", len(SKINS), "carbuncle skins, the composer, the breach and 4 items")


if __name__ == "__main__":
    main()
