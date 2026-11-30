#!/usr/bin/env python3
"""Alchemy wave 2 art (#719): the brine, milk and gravewater chart washes and the brews' effect icons.

The chart set (textures/alchemy/, c2e57938) is ink on parchment. An effect icon is its kind's frame
(frame_draught/flask/coating.png, kept as drawn) with a 7x6 pictogram inked in the middle, one per effect, saying
what it does (a stair for goatstep, an anchor for the anchor draught). A wash is the base's liquid soaked into the
paper: a translucent disc (alpha 33, as the four first washes) that darkens toward its tide line, mottled, never
an outline. Gravewater's stain gathers in the north, where its curdles sit.

    python3 tools/textures/alchemy_chart.py                   # write what is missing or ours
    python3 tools/textures/alchemy_chart.py --sheet <png>     # also a sheet of every icon at 5x and the washes
    python3 tools/textures/alchemy_chart.py --check           # exit 1 if any output is stale
"""
from __future__ import annotations

import argparse
import io
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
ALC = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/alchemy"
ROSTER = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/alchemy_effects/roster.json"
INK = (79, 49, 34, 255)
AT = (4, 4)  # the pictogram's top-left: inside every frame's interior

# 7 wide x 6 tall, '#' ink. Rows joined by '/'.
GLYPHS: dict[str, str] = {
    # draughts
    "turnabout_draught": ".####../#....#./#....#./#...###/#....#./#......",   # a U-turn
    "ruddle": ".....##/....###/...###./..###../.###.../#.#....",              # a marking crayon
    "purging_draught": ".#####./#....##/#...#.#/#..#..#/#.#...#/.#####.",     # a circle struck through
    "vigil_draught": "......./.#####./#..#..#/#.###.#/.#####./.......",       # an open eye
    "clearbreath_draught": "####.../....#../#####.#/......#/###..#./...##..",  # breath on the air
    "earthing_draught": "...#.../...#.../#######/.#####./..###../...#...",    # the earth mark
    "springheel_draught": "...#.../..###../.#.#.#./...#.../...#.../#######",  # up off the ground
    "goatstep_draught": ".....##/.....##/...####/...####/.######/.######",    # a stair
    "surefoot_draught": ".##..../.##..../.##..../.#####./#######/.......",    # a boot
    "prowlers_draught": ".#.#.#./......./..###../.#####./.#####./..#.#..",    # a paw
    "moonstep_draught": "...###./..##.../.##..../.##..../..##.../...###.",    # a crescent moon
    "shrinking_draught": "#.....#/.#...#./..###../..###../.#...#./#.....#",   # drawn inward
    "growing_draught": "##...##/#.....#/..###../..###../#.....#/##...##",     # corners pushed out
    "stillwing_draught": "...#.../..###../.#.#.#./.#.#.#./..###../...#...",   # a folded feather
    "dowsing_draught": "#.....#/.#...#./..#.#../...#.../...#.../...#...",     # a dowsing rod
    "weatherglass_draught": "..###../...#.../..#.#../.#.#.#./.##.##./.#####.",  # a storm glass
    "lodestar_draught": "...#.../...#.../#######/..###../.##.##./.#...#.",    # the guiding star
    "mothlight_draught": ".#...#./..#.#../#.###.#/#######/#.###.#/...#...",   # a moth
    "hive_draught": "..###../.#####./#.....#/#######/#.....#/#######",        # a skep
    "quench": "...#.../..###../.#####./#######/.#####./..###..",              # a drop of water
    "bats_draught": "#.....#/##.#.##/#######/#.###.#/...#.../.......",        # a bat
    "empath_draught": ".##.##./#######/#######/.#####./..###../...#...",      # a heart
    "starwatch_draught": "......#/.....##/...###./.###.../##.#.../..#.#..",   # a telescope
    "bloodhound_draught": "#....#./##..##./######./#.##.##/.#####./..###..",  # a hound's head
    "coaxing_draught": ".....#./....###/...##.#/..##.../.##..../#......",     # a carrot held out
    "silvertongue_draught": ".#####./#.....#/#.#.#.#/#.....#/.####../.#.....",  # speech
    "scholars_draught": ".##.##./#..#..#/#..#..#/#..#..#/#######/...#...",    # an open book
    "stainwash_draught": "....##./...#..#/##..##./#.#..../.#..##./...#..#",   # suds
    "saltblood_draught": "...#.../..###../..###.#/#.###.#/#.###.#/#######",   # salt crystals
    "chum": "...###./#.#####/#######/#.#####/...###./.......",                # a fish
    "tailwind_draught": "#####../......#/#######/......#/#####../.......",    # wind at your back
    "coral_bloom": ".#.#.#./.#.#.#./..###../...#.../...#.../.#####.",         # a coral fan
    "inkcloud": "..###../.#####./#######/.#.#.#./#.#.#.#/.......",            # a squid
    "divers_draught": "..###../.#...#./#.###.#/#.#.#.#/#.###.#/.#####.",      # a diving helmet
    "broody_tonic": "..###../.#...#./#.....#/#.....#/#.....#/.#####.",        # an egg
    "fattening_tonic": "..#.#../.#.#.#./#######/#.....#/.#...#./..###..",     # a feed bowl
    "placid_tonic": ".#####./#.....#/#.#.#.#/#.....#/#.###.#/.#####.",        # a content face
    "molting_tonic": "...##../..####./.####../####.../#.#..../.......",       # a shed feather
    "bellwether_tonic": "...#.../..###../.#####./.#####./#######/...#...",    # a bell
    "mire_curse": "..##.../..##.../..###../......./#######/.#.#.#.",          # a boot in mud
    "gloom_curse": "..###../.###.#./####..#/####..#/.###.#./..###..",         # an eclipse
    "ooze_curse": "#######/###.###/.#..##./.#...#./......./.#...#.",          # slime dripping
    "web_curse": "#..#..#/.#.#.#./#######/.#.#.#./#..#..#/.......",           # a web
    "swarm_curse": "#...#../..#...#/#...#../..#...#/#...#../.......",         # a swarm
    "gust_curse": "######./#....#./#.##.#./#.#..#./#.####./#......",          # a whirl
    "levity_curse": "..###../.#####./.#####./..###../...#.../...#...",        # a balloon
    "binding_curse": "###..../#.#..../#####../..#.#../..#####/....#.#",       # chain links
    "lichs_draught": ".#####./#######/#..#..#/#######/.#.#.#./.......",       # a skull
    "soulsight_draught": ".#####./#.#.#.#/#######/#######/#.#.#.#/.......",   # a ghost
    "rainmaker": "..###../.#####./#######/......./#..#..#/#..#..#",           # a raincloud
    "stormproof_draught": "..###../.#####./#######/...#.../...#.../..##...",  # an umbrella
    "clearsight_draught": ".###.../#...#../#...#../.###.../....#../.....##",  # a lens
    "mirage_draught": ".#...#./###.###/.#...#./#.#.#.#/......./.......",      # a figure and its double
    "kindle_draught": "...#.../..##.../.####../.#####./##.####/.#####.",      # a flame
    "stride_draught": "##...../##...../....##./....##./##...../##.....",      # long strides
    "anchor_draught": "...#.../..#.#../...#.../#######/#..#..#/.#####.",      # an anchor
    "attune_draught": ".#...#./.#...#./.#...#./..###../...#.../...#...",      # a tuning fork
    # flasks
    "quickhand": "......#/.....#./#...#../.#.#.../..#..../.#.#...",           # a quick blade
    "lunge": "....#../.....#./#######/.....#./....#../.......",               # reach forward
    "bulwark": "#######/#.....#/#..#..#/#.###.#/.#...#./..###..",             # a shield
    "draw": "#.#..../#..#.../#######/#..#.../#.#..../##.....",                # a drawn bow
    "second_wind": "..###../.#...#./#.....#/#...###/.#...#./..#....",         # breath coming round
    "adrenal": "....##./...##../..####./...##../..##.../.#.....",             # a jolt
    "bloodrage": "..#..#./.#..#../#..#..#/..#..#./.#..#../#..#..#",           # claw marks
    "bark": "..###../.#####./..###../...#.../...#.../..###..",                # a tree
    "ward": "..###../.#.#.#./#.###.#/.#.#.#./..###../.......",                # a ward rune
    "focus": "...#.../..#.#../##...##/..#.#../...#.../.......",               # sights
    "ashen": "#...#../...#.../.#...#./..###../.#####./#######",               # falling ash, a heap
    "starfire": "...#.../..###../#######/..###../...#.../.......",            # a flare
    "recoil": "..#..../.#...../#######/.#...../..#..../.......",              # thrown back
    "overflow": ".#.#.#./......./#.....#/#.....#/.#...#./..###..",            # a brimming cup
    # coatings
    "rime_oil": "#..#..#/.#.#.#./..###../.#.#.#./#..#..#/.......",            # a snowflake
    "numbing_oil": "#.#.#.#/#.#.#.#/......./#######/#.....#/#######",         # pins in a cushion
    "sapping_oil": "...#.../...#.../.#.#.#./..###../#..#..#/.#####.",         # drained into a bowl
    "hooked_oil": "...#.../...#.../...#.../#..#.../#..#.../.##....",          # a hook
    "shatter_oil": "#..#..#/.#...#./...#.../##.#.##/...#.../.#...#.",         # a shatter
    "tracer_oil": "#....../......./..#..../......./....###/....###",          # a dotted trail to its mark
    "silver_oil": "......./..###../.#####./#######/......./.......",          # a silver bar
    "sleep_oil": "....###/.....#./....###/###..../.#...../###....",           # zz
}


def glyph(rows: str) -> np.ndarray:
    g = [r for r in rows.split("/")]
    assert len(g) == 6 and all(len(r) == 7 for r in g), rows
    return np.array([[ch == "#" for ch in r] for r in g])


def icon(kind: str, rows: str) -> Image.Image:
    im = Image.open(ALC / f"frame_{kind}.png").convert("RGBA")
    a = np.asarray(im).copy()
    g = glyph(rows)
    x0, y0 = AT
    a[y0:y0 + 6, x0:x0 + 7][g] = INK
    return Image.fromarray(a, "RGBA")


# ---------------------------------------------------------------- washes

WASHES: dict[str, dict] = {
    "brine": {"centre": (206, 226, 220), "rim": (104, 138, 132), "seed": 7191, "salt": True},
    "milk": {"centre": (255, 252, 238), "rim": (222, 210, 182), "seed": 7192},
    "gravewater": {"centre": (204, 208, 192), "rim": (92, 98, 84), "seed": 7193, "north": True},
}
SIZE, RADIUS, ALPHA = 128, 58.0, 33


def blur(f: np.ndarray, passes: int) -> np.ndarray:
    for _ in range(passes):
        f = (f * 2 + np.roll(f, 1, 0) + np.roll(f, -1, 0) + np.roll(f, 1, 1) + np.roll(f, -1, 1)) / 6
    return f


def wash(centre: tuple[int, int, int], rim: tuple[int, int, int], seed: int, salt: bool = False,
         north: bool = False) -> Image.Image:
    yy, xx = np.mgrid[0:SIZE, 0:SIZE] + 0.5
    rng = np.random.default_rng(seed)
    wob = blur(rng.random((SIZE, SIZE)), 6) - 0.5
    r = np.hypot(xx - SIZE / 2, yy - SIZE / 2) + wob * 6
    t = np.clip((r - 28) / (RADIUS - 28), 0, 1) ** 2  # pale in the middle, darkening to the tide line
    if north:  # the stain gathers where the curdles sit
        t = np.clip(t + np.clip((SIZE / 2 - yy) / SIZE, 0, 1) * 0.5, 0, 1)
    t = np.clip(t + blur(rng.random((SIZE, SIZE)), 3) * 0.25 - 0.125, 0, 1)  # mottling
    rgb = np.array(centre)[None, None] * (1 - t[..., None]) + np.array(rim)[None, None] * t[..., None]
    alpha = np.where(r <= RADIUS, ALPHA, np.clip(ALPHA * (RADIUS + 3 - r) / 3, 0, ALPHA))
    if salt:  # salt crusted at the tide line, a few white grains
        grains = (rng.random((SIZE, SIZE)) < 0.05) & (r > RADIUS - 6) & (r <= RADIUS)
        rgb[grains] = (246, 244, 236)
    out = np.dstack([np.round(rgb), np.round(alpha)]).astype(np.uint8)
    return Image.fromarray(out, "RGBA")


# ---------------------------------------------------------------- build

def outputs() -> dict[str, Image.Image]:
    roster = json.loads(ROSTER.read_text())["effects"]
    out = {f"effect/{k}.png": icon(roster[k]["kind"], g) for k, g in GLYPHS.items()}
    out.update({f"chart_wash_{b}.png": wash(**spec) for b, spec in WASHES.items()})
    return out


def png(im: Image.Image) -> bytes:
    buf = io.BytesIO()
    im.save(buf, "PNG")
    return buf.getvalue()


def sheet(imgs: dict[str, Image.Image], path: Path) -> None:
    icons = [(n, im) for n, im in imgs.items() if n.startswith("effect/")]
    washes = [im for n, im in imgs.items() if n.startswith("chart_wash")]
    cell, cols = 16 * 5 + 6, 12
    rows = (len(icons) + cols - 1) // cols
    out = Image.new("RGBA", (cols * cell, rows * (cell + 10) + 140), (244, 227, 180, 255))
    d = ImageDraw.Draw(out)
    for i, (n, im) in enumerate(icons):
        x, y = (i % cols) * cell, (i // cols) * (cell + 10)
        out.alpha_composite(im.resize((80, 80), Image.NEAREST), (x + 3, y + 3))
        d.text((x + 2, y + cell - 1), n[7:-4][:14], fill=(79, 49, 34, 255))
    paper = Image.open(ALC / "chart_paper.png").convert("RGBA")
    for i, w in enumerate(washes):
        p = paper.copy()
        p.alpha_composite(w)
        out.paste(p, (8 + i * 136, rows * (cell + 10) + 6))
    out.save(path)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet", type=Path)
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    roster = json.loads(ROSTER.read_text())["effects"]
    unknown = sorted(set(GLYPHS) - set(roster))
    if unknown:
        sys.exit(f"glyphs for effects not in the roster: {unknown}")
    imgs = outputs()
    if args.check:
        stale = [n for n, im in imgs.items() if not (ALC / n).exists() or (ALC / n).read_bytes() != png(im)]
        if stale:
            sys.exit(f"{len(stale)} stale, e.g. {stale[0]}")
    else:
        for n, im in imgs.items():
            (ALC / n).write_bytes(png(im))
    if args.sheet:
        sheet(imgs, args.sheet)
    missing = sorted(k for k in roster if not (ALC / f"effect/{k}.png").exists())
    print(f"{len(imgs)} alchemy textures {'up to date' if args.check else 'written'}; effects without an icon: "
          f"{len(missing)}{' ' + ', '.join(missing[:8]) if missing else ''}")


if __name__ == "__main__":
    main()
