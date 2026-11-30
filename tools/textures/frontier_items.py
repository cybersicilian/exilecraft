"""Exile Frontier item sprites, original designs drawn by vanilla's item rules (cohesion pass, 2026-11-29).

The Core items' sibling (core_items.py): hand-drawn ASCII on palette.json ramps, lit from the top-left, rimmed in the
darkest shade of each sprite's own material, never black.
- Ingots: one drawing (the shipped Scorchsteel ingot's silhouette, an ingot lying corner-on) for Bellbronze
  (the `bellbronze` ramp, the Tolling Ring's warm golden bell metal) and Scorchsteel (blackened iron with an
  ember crack). Scorchsteel's 4 frames pulse the crack; its `_glow` layer is the crack alone, pixel for pixel.
- Bell shard: a broken piece of a Tolling bell's lip, bellbronze with a verdigris bloom.
- Keeper's Crucible: an iron crucible with a brass band (the Foundry Keeper's iron and brass), molten ember in
  the mouth; 5 frames of bubbles and sparks.
- Tuned Core: a Resonance sphere, a tone ring pulsing out from its heart over 5 frames.
- Ledger: Housing: a leather ledger with a parchment label (a house in ink) and a brass strap.
- Cast Key: an iron key with a brass bow, the brass of the Cast Lock's cross.
- The boss summons and drops (tuning fork, storm lens, orrery gimbal, Regent's ember, cinderite ingot, kindled
  crucible) are in frontier_relics.py (#250).
Animation strips keep their shipped frame counts (the .png.mcmeta files are not touched).

    python3 tools/textures/frontier_items.py                      # write the textures
    python3 tools/textures/frontier_items.py --sheet review.png   # plus a vanilla / before / after review sheet
"""
from __future__ import annotations

import argparse
import io
import json
import subprocess
import sys
from pathlib import Path
from typing import Callable

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from core_items_art import DIGITS, Legend, pal  # noqa: E402
from pixel_style import N, Canvas  # noqa: E402
from sprite_kit import ascii_canvas, hotbar, review_sheet, rims, stack  # noqa: E402

import frontier_relics as relics  # noqa: E402

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
REL = "mods/exile-frontier/src/main/resources/assets/exile_frontier/textures/item"
OUT = ROOT / REL
CORE = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/item"
RAMPS: dict[str, list[str]] = json.loads((HERE / "palette.json").read_text())["ramps"]

Frames = list[Canvas]
Pixel = tuple[int, int]

# ---------------------------------------------------------------- ingots

# Digits are semantic shades: 0 rim, 1-2 the shadowed end and underside, 3 the front face, 5 the top face,
# 6 the lit crest and the top face's lit corner.
INGOT = [
    "................",
    "................",
    "..........00....",
    ".......000550...",
    "....0005555440..",
    ".00065555544620.",
    "0655555556663220",
    "0555556663333210",
    "0556663333332210",
    "0663333333222110",
    "033333322222110.",
    ".023322110000...",
    "..0221100.......",
    "...0000.........",
    "................",
    "................",
]
# Blackened iron's darkest shade reads as black, so Scorchsteel's rim is its shade 1.
SCORCH_SHADES = (1, 2, 2, 3, 4, 4, 5)
CRACK: list[Pixel] = [(6, 7), (6, 8), (7, 8), (7, 9), (8, 10)]
CRACK_CORE: Pixel = (6, 8)
CRACK_PULSE = [(0, 2), (1, 3), (2, 4), (1, 3)]  # (edge, core) ember shades per frame


# Bellbronze keeps its top face to the golden middle of the ramp, its front face to the coppery shadow.
BELL_SHADES = (0, 1, 2, 2, 3, 4, 5)


def ingot(material: str, shades: tuple[int, ...]) -> Canvas:
    return ascii_canvas(INGOT, {d: (material, shades[i]) for i, d in enumerate(DIGITS)})


def bellbronze_ingot() -> Canvas:
    return ingot("bellbronze", BELL_SHADES)


def crack_layer(c: Canvas, edge: int, core: int) -> None:
    for x, y in CRACK:
        c.mat[y, x], c.idx[y, x], c.alpha[y, x] = "ember", core if (x, y) == CRACK_CORE else edge, 255


def scorchsteel() -> tuple[Frames, Frames]:
    base, glow = [], []
    for edge, core in CRACK_PULSE:
        c = ingot("blackened_iron", SCORCH_SHADES)
        crack_layer(c, edge, core)
        g = blank()
        crack_layer(g, edge, core)
        base.append(c)
        glow.append(g)
    return base, glow


# ---------------------------------------------------------------- bell shard

SHARD = [
    "................",
    "................",
    ".....000000000..",
    "....06666666550.",
    "...05444444330..",
    "..0433cdc3320...",
    "..043bccb3220...",
    "..0433bb33330...",
    "..04333322210...",
    "..03332210......",
    "..033220........",
    "..03210.........",
    "...020..........",
    "....0...........",
    "................",
    "................",
]


def bell_shard() -> Canvas:
    return ascii_canvas(SHARD, {**pal("bellbronze", DIGITS), **pal("verdigris", "abcde")})


# ---------------------------------------------------------------- Keeper's Crucible

# Digits iron, P-U brass (the band), a-f ember (the melt). Rows 3-4 x4-11 are the mouth, rows 0-1 sparks.
CRUCIBLE = [
    "................",
    "................",
    "...0000000000...",
    "..05dddddddd30..",
    "..04cccccccc20..",
    ".04555555444320.",
    "0311111111111120",
    ".00233322211100.",
    "..PTUUTTSSRRQP..",
    "..PRSSRRRQQQPP..",
    "..023332221110..",
    "...0233221110...",
    "....00000000....",
    "....00.00.00....",
    "................",
    "................",
]
# Per frame: bright melt pixels (shade 4), white-hot bubbles (5), sparks above the mouth.
MELT: list[tuple[list[Pixel], list[Pixel], list[tuple[int, int, int]]]] = [
    ([(5, 3), (6, 3), (7, 3), (9, 3)], [(8, 4)], [(7, 1, 4)]),
    ([(6, 3), (7, 3), (8, 3), (10, 3)], [(6, 4)], [(7, 0, 3), (10, 1, 4)]),
    ([(5, 3), (7, 3), (8, 3), (9, 3)], [(10, 4), (6, 3)], [(10, 0, 3)]),
    ([(6, 3), (8, 3), (9, 3), (10, 3)], [(5, 4)], [(5, 1, 4)]),
    ([(5, 3), (6, 3), (8, 3), (9, 3)], [(9, 4)], [(5, 0, 3), (8, 1, 4)]),
]


def keepers_crucible() -> Frames:
    legend: Legend = {**pal("iron", DIGITS), **pal("brass", "PQRSTU"), **pal("ember", "abcdef")}
    frames = []
    for bright, hot, sparks in MELT:
        c = ascii_canvas(CRUCIBLE, legend)
        for x, y in bright:
            c.idx[y, x] = 4
        for x, y in hot:
            c.idx[y, x] = 5
        for x, y, s in sparks:
            c.mat[y, x], c.idx[y, x], c.alpha[y, x] = "ember", s, 255
        frames.append(c)
    return frames


# ---------------------------------------------------------------- Tuned Core

CORE_C, CORE_R = 7.5, 6.3
LIGHT = np.array([-0.55, -0.62, 0.56]) / np.linalg.norm([-0.55, -0.62, 0.56])
TONE_RING = [1.2, 2.4, 3.6, 4.8, 0.0]  # radius of the pulse per frame (0: resting)


def tuned_core() -> Frames:
    yy, xx = np.mgrid[0:N, 0:N]
    nx, ny = (xx - CORE_C) / CORE_R, (yy - CORE_C) / CORE_R
    rr = nx ** 2 + ny ** 2
    mask = rr <= 1.0
    nz = np.sqrt(np.clip(1 - rr, 0, 1))
    lit = nx * LIGHT[0] + ny * LIGHT[1] + nz * LIGHT[2]
    # It glows from within (brightest at the heart, dark at the limb) and is lit from the top-left.
    base = np.clip(np.round(4.2 - 3.4 * np.sqrt(rr) + 1.2 * (lit - 0.5)), 1, 4).astype(int)
    t, l, b, r = rims(mask)
    dist = np.hypot(xx - CORE_C, yy - CORE_C)
    frames = []
    for ring in TONE_RING:
        idx = base.copy()
        if ring > 0:
            idx = np.where(np.abs(dist - ring) < 0.62, np.minimum(idx + 2, 5), idx)
        idx = np.where(dist < 1.3, 5, idx)                       # the heart
        idx = np.where(t | l | b | r, 0, idx)
        c = blank("resonance")
        c.idx[mask], c.alpha[mask] = idx[mask], 255
        c.idx[4, 5] = c.idx[4, 6] = c.idx[5, 4] = 6                # the glint
        frames.append(c)
    return frames


# ---------------------------------------------------------------- Ledger: Housing

# Digits leather (cover), p-v parchment (label, page edges), y ink (the house), P-U brass (the strap).
LEDGER = [
    "................",
    "................",
    "..00000000000...",
    "..03155555540q..",
    "..03143333320rq.",
    "..0314uuuuu20rq.",
    "..0314uuyuu20rq.",
    "..0314uyyyu20rq.",
    "..0314uyuyt20rq.",
    "..0314ttttPPPPP.",
    "..03143333SSRQP.",
    "..0314333QPPPPP.",
    "..03122222220rq.",
    "..00000000000rq.",
    "...qrrrrrrrrrq..",
    "....qqqqqqqqqq..",
]


def housing_ledger() -> Canvas:
    return ascii_canvas(LEDGER, {**pal("leather", DIGITS), **pal("parchment", "pqrstuv"), "y": ("ink", 2),
                                 **pal("brass", "PQRSTU")})


# ---------------------------------------------------------------- Cast Key

# Digits iron (shaft and bit), P-U brass (the bow).
CAST_KEY = [
    "...........PPPP.",
    "..........PUUTSP",
    "..........PT..RP",
    "..........PS..QP",
    "..........PRQQQP",
    ".........04PPPP.",
    "........0420....",
    ".......0420.....",
    "......0420......",
    ".....0420.......",
    "....0420........",
    "...0420.........",
    "..042330........",
    ".0421020........",
    ".0000.00........",
    "................",
]


def cast_key() -> Canvas:
    return ascii_canvas(CAST_KEY, {**pal("iron", DIGITS), **pal("brass", "PQRSTU")})


# ---------------------------------------------------------------- the set

def blank(material: str = "iron") -> Canvas:
    c = Canvas(material, 0)
    c.alpha[:] = 0
    return c


def strip(frames: Frames) -> Image.Image:
    out = Image.new("RGBA", (N, N * len(frames)), (0, 0, 0, 0))
    for k, c in enumerate(frames):
        out.paste(c.render(RAMPS), (0, k * N))
    return out


def sprites() -> dict[str, Image.Image]:
    scorch, glow = scorchsteel()
    singles: dict[str, Callable[[], Canvas]] = {
        "bellbronze_ingot": bellbronze_ingot, "bell_shard": bell_shard, "housing_ledger": housing_ledger,
        "cast_key": cast_key, "cracked_tuning_fork": relics.cracked_tuning_fork, "storm_lens": relics.storm_lens,
        "orrery_gimbal": relics.orrery_gimbal, "regents_ember": relics.regents_ember,
        "cinderite_ingot": lambda: relics.cinderite_ingot(ingot("cinderite", BELL_SHADES)),
    }
    out = {name: fn().render(RAMPS) for name, fn in singles.items()}
    out.update(scorchsteel_ingot=strip(scorch), scorchsteel_ingot_glow=strip(glow),
               keepers_crucible=strip(keepers_crucible()), tuned_core=strip(tuned_core()),
               kindled_crucible=strip(relics.kindle(keepers_crucible())))
    return out


COMPARE = {
    "bellbronze_ingot": ["gold_ingot", "copper_ingot"], "scorchsteel_ingot": ["netherite_ingot", "iron_ingot"],
    "bell_shard": ["prismarine_shard"], "keepers_crucible": ["lava_bucket"], "tuned_core": ["heart_of_the_sea"],
    "housing_ledger": ["book"], "cast_key": ["trial_key"], "cracked_tuning_fork": ["brush"],
    "storm_lens": ["spyglass"], "orrery_gimbal": ["clock_00"], "regents_ember": ["blaze_powder"],
    "cinderite_ingot": ["brick", "copper_ingot"], "kindled_crucible": ["lava_bucket"],
}


def frames_of(im: Image.Image) -> list[Image.Image]:
    return [im.crop((0, k * N, N, (k + 1) * N)) for k in range(im.height // N)]


def before(name: str) -> Image.Image | None:
    r = subprocess.run(["git", "-C", str(ROOT), "show", f"HEAD:{REL}/{name}.png"], capture_output=True)
    return Image.open(io.BytesIO(r.stdout)).convert("RGBA") if r.returncode == 0 else None


def build_sheet(imgs: dict[str, Image.Image], path: Path) -> None:
    try:
        from vanilla_kit import VanillaJar
        jar = VanillaJar.find()
        ref: Callable[[str], Image.Image | None] = lambda n: jar.texture(f"item/{n}").convert("RGBA")  # noqa: E731
    except (FileNotFoundError, ImportError):
        ref = lambda n: None  # noqa: E731
    shipped = {p.stem: Image.open(p).convert("RGBA") for p in OUT.glob("*.png")}
    current = {**shipped, **imgs}
    rows = []
    for name in sorted(current):
        refs = [("vanilla " + v, ref(v)) for v in COMPARE.get(name, [])]
        rows.append((name, refs + [("before", before(name)), ("after", current[name])]))
        if current[name].height > N:
            rows.append((name + " frames", [(f"f{k}", f) for k, f in enumerate(frames_of(current[name]))]))
    items = [current[n] for n in sorted(current) if not n.endswith("_glow")]
    core = [Image.open(CORE / f"{n}.png").convert("RGBA") for n in (
        "crock", "rock_salt", "bellows", "ladle", "recipe_card", "mortar_and_pestle", "ingot_mould", "flask_vessel",
        "splint")]
    stack([review_sheet(rows, cols=2), hotbar(items), hotbar(core)]).save(path)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet", type=Path)
    args = ap.parse_args()
    imgs = sprites()
    for name, im in imgs.items():
        im.save(OUT / f"{name}.png")
    relics.block_maps(OUT.parent / "block", RAMPS)
    if args.sheet:
        build_sheet(imgs, args.sheet)
    print(f"{len(imgs)} sprites -> {OUT}")


if __name__ == "__main__":
    main()
