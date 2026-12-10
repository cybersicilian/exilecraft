#!/usr/bin/env python3
"""Alchemy art: every effect's icon (#719, #1066). The chart washes it once drew are gone with the old chart paper:
the Ledger's brew charts draw the scheme's own sheet (#2108, alchemy/client/SchemeSheet).

The chart set (textures/alchemy/, c2e57938) is ink on parchment. An effect icon is its kind's frame
(frame_draught/flask/coating.png, kept as drawn) with a 7x6 pictogram inked in the middle, one per effect, saying
what it does (a stair for goatstep, an anchor for the anchor draught). A tiered effect (life and mana flasks, the
fortune draught) shares its pictogram across tiers and counts its tier in pips beneath it. Every roster effect has
an icon from here, and no two effects share one (the script exits 1 otherwise).

    python3 tools/textures/alchemy_chart.py                   # write what is missing or ours
    python3 tools/textures/alchemy_chart.py --sheet <png>     # also a sheet of every icon at 5x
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
    "sidestep_draught": "##...##/.#...#./.#####./#######/.#####./#.#.#.#",   # a crab, walking sideways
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
    # the first 64 (c2e57938's sigils, redrawn as pictograms, #1066); flasks
    # flasks
    "life_flask": "..###../..###../#######/#######/..###../..###..",       # a healing cross (tiers by pips)
    "mana_flask": "...#.../..#.#../.#...#./#.....#/.#...#./..###..",       # a cut crystal (tiers by pips)
    "twin_flask": "......./.#...#./###.#.#/.#...#./......./.......",       # a cross and a crystal
    "fury": ".#.#.#./#######/#######/#.#####/#######/.#####.",             # a clenched fist
    "keen": "#....../###..../#####../#######/#####../###....",             # a honed point
    "iron": "##.#.##/#######/#######/.#####./.#####./..###..",             # a breastplate
    "steadfast": "#######/######./..###../..###../.#####./#######",        # an anvil
    "mending": "....##./...####/..##.#./.#.##../####.../.##....",          # a bandage laid on
    "vigor": ".##.##./#..#..#/#.....#/.#...#./..#.#../...#...",            # a heart drawn large
    "arcane": "....#.#/.....#./....#.#/...#.../..#..../.#.....",           # a wand's spark
    "flow": "......./.##...#/#..#.#./....#../.##...#/#..#.#.",             # ripples
    "fletch": "#.#..../.##..../###..../...#.../....#.#/.....##",           # a fletched arrow
    "thrift": "..#.#../...#.../.#####./#######/#######/.#####.",           # a tied purse
    "legion": "#####../#.#.#../#####../#....../#....../#......",           # a war banner
    "heft": ".#####./.#####./...#.../...#.../...#.../...#...",             # a maul
    "bramble": "...#.../#..#.../#..#..#/####..#/...####/...#...",          # a thorny stem
    "smolder": "..#.#../.#.#.../..#.#../......./#######/.#.#.#.",          # smoke off a log
    # draughts
    "hares_draught": "..#.#../..#.#../..###../.#####./.##.##./..###..",    # a hare
    "thistledown_draught": ".#.#.#./#.#.#.#/.#####./...#.../...#.../..#....",  # a thistle's down
    "owl_eye_draught": "#.....#/###.###/#.#.#.#/###.###/...#.../.......",  # an owl's eyes
    "lantern_draught": "...#.../..#.#../.#####./.#.#.#./.#####./..###..",  # a lantern
    "prospectors_draught": ".#####./#..#..#/...#.../...#.../...#.../...#...",  # a pick
    "trackers_draught": "..###../.#####./.#####./..###../......./..###..",  # a footprint
    "wary_draught": "...#.../..#.#../.#.#.#./.#...#./#..#..#/#######",   # a warning
    "quarry_draught": ".#####./##.####/#..####/##.#.##/###..##/.#####.",  # a split stone
    "masons_draught": "##.####/......./####.##/......./##.####/.......",  # courses of brick
    "kelp_draught": ".#...#./#...#../.#...#./#...#../.#...#./#...#..",    # kelp fronds
    "otter_draught": "..###../.#...#./#.....#/......./.#.#.#./#.#.#.#",   # a leap over the waves
    "striders_draught": "..##.../..##.../.####../......./.#.#.#./#.#.#.#",  # a foot on the water
    "ember_hide_draught": "...#.../..#.#../.#...#./#######/#.#.#.#/#######",  # flame on a hide
    "hearthblood_draught": "#######/#.....#/#..#..#/#.###.#/#######/#.....#",  # a hearth
    "tensile_draught": ".#.#.#./#######/##...##/##...##/#######/.#.#.#.",  # a cog
    "veil_draught": "..#.#../.#...#./..#.#../#.....#/......./#.#.#.#",    # a figure, dotted out
    "anglers_draught": ".....##/....#.#/...#..#/..#...#/.#...##/#....##",  # a rod and bobber
    "sounding_draught": "....#../..#..#./#..#..#/#..#..#/..#..#./....#..",  # soundings
    "wreckers_draught": "#######/#.....#/###.###/#..#..#/#.....#/#######",  # a sea chest
    "lure_draught": "...##../..####./..####./.###.../.#...../##.....",     # a drumstick
    "hush_draught": "..#..../.##.#.#/###..#./###.#.#/.##..../..#....",     # a muted horn
    "magnet_draught": "##...##/##...##/#.....#/#.....#/.#...#./..###..",   # a horseshoe magnet
    "fortune_draught": ".##.##./###.###/...#.../###.###/.##.##./...#...",  # a four-leaf clover (tiers by pips)
    "survey_draught": "..###../..###../...#.../..#.#../.#...#./#.....#",   # a surveyor's tripod
    "homing_draught": "...#.../..###../.#####./.#...#./.#.#.#./.#.#.#.",   # home
    "scatter_draught": "#..#..#/......./#.###.#/..###../......./#..#..#",  # flung apart
    "tether_draught": "##...../##...../..#..../...#.../....###/....###",   # two ends held
    "round_trip_draught": ".####../#....#./#...###/###...#/.#....#/..####.",  # there and back
    "fondness_draught": ".#.#.../#####../.###.../..#.#.#/....###/.....#.",  # two hearts
    "musk_draught": ".#.#.../#.#.#../.#.#.#./..###../..###../.#####.",    # a scent rising
    "sludge": "....#../.#.#.#./....#../.#####./#######/#.##.##",          # a bubbling sludge
    # coatings
    "fire_oil": ".#...#./##.#.##/##.#.##/#######/.#####./.......",       # a blaze
    "bane_oil": ".####../#....#./.###.../....##./#....#./.####.#",       # a serpent
    "black_bane": "...#.../..###../.#####./##.#.##/#######/.#####.",     # a black drop with a skull's eyes
    "dissonant_pitch": "#.....#/##...##/#.#.#.#/#..#..#/#.....#/.......",  # a jarring note
    "rot_oil": "##...../###..../.###.../......./....###/.....##",        # a snapped bone
    "gilt_oil": "#..#..#/##.#.##/#######/#.#.#.#/#######/.......",       # a crown
    "static_oil": "##...##/##...##/..#.#../...#.../..#.#../##...##",     # a spark across a gap
    "festival_oil": "#.#...#/.#..#../..##.../.####../######./.......",   # a popper's confetti
}
# effect -> (its pictogram, tier): the tier is inked as that many pips under the pictogram.
TIERS = {**{f"life_flask_{n}": ("life_flask", n) for n in range(1, 5)},
         **{f"mana_flask_{n}": ("mana_flask", n) for n in range(1, 5)},
         **{f"fortune_draught_{n}": ("fortune_draught", n) for n in range(1, 4)}}
PIP_ROW = 11


def glyph(rows: str) -> np.ndarray:
    g = [r for r in rows.split("/")]
    assert len(g) == 6 and all(len(r) == 7 for r in g), rows
    return np.array([[ch == "#" for ch in r] for r in g])


def icon(kind: str, rows: str, pips: int = 0) -> Image.Image:
    im = Image.open(ALC / f"frame_{kind}.png").convert("RGBA")
    a = np.asarray(im).copy()
    g = glyph(rows)
    x0, y0 = AT
    a[y0:y0 + 6, x0:x0 + 7][g] = INK
    for i in range(pips):  # centred under the pictogram, one pixel apart, inside the frame
        x = x0 + 3 + 2 * i - (pips - 1)
        assert a[PIP_ROW, x, 3] == 0, f"a pip falls on the {kind} frame"
        a[PIP_ROW, x] = INK
    return Image.fromarray(a, "RGBA")


def effect_icons(roster: dict) -> dict[str, Image.Image]:
    out = {k: icon(roster[k]["kind"], g) for k, g in GLYPHS.items() if k in roster}
    out.update({k: icon(roster[k]["kind"], GLYPHS[base], n) for k, (base, n) in TIERS.items()})
    return out


# ---------------------------------------------------------------- build

def outputs() -> dict[str, Image.Image]:
    roster = json.loads(ROSTER.read_text())["effects"]
    return {f"effect/{k}.png": im for k, im in effect_icons(roster).items()}


def png(im: Image.Image) -> bytes:
    buf = io.BytesIO()
    im.save(buf, "PNG")
    return buf.getvalue()


def sheet(imgs: dict[str, Image.Image], path: Path) -> None:
    icons = [(n, im) for n, im in imgs.items() if n.startswith("effect/")]
    cell, cols = 16 * 5 + 6, 12
    rows = (len(icons) + cols - 1) // cols
    out = Image.new("RGBA", (cols * cell, rows * (cell + 10)), (244, 227, 180, 255))
    d = ImageDraw.Draw(out)
    for i, (n, im) in enumerate(icons):
        x, y = (i % cols) * cell, (i // cols) * (cell + 10)
        out.alpha_composite(im.resize((80, 80), Image.NEAREST), (x + 3, y + 3))
        d.text((x + 2, y + cell - 1), n[7:-4][:14], fill=(79, 49, 34, 255))
    out.save(path)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet", type=Path)
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    roster = json.loads(ROSTER.read_text())["effects"]
    unknown = sorted(set(GLYPHS) - set(roster) - {b for b, _ in TIERS.values()} | set(TIERS) - set(roster))
    if unknown:
        sys.exit(f"glyphs for effects not in the roster: {unknown}")
    imgs = outputs()
    seen: dict[bytes, str] = {}
    for n, im in imgs.items():
        if n.startswith("effect/") and seen.setdefault(im.tobytes(), n) != n:
            sys.exit(f"{n} and {seen[im.tobytes()]} share an icon")
    if args.check:
        stale = [n for n, im in imgs.items() if not (ALC / n).exists() or (ALC / n).read_bytes() != png(im)]
        if stale:
            sys.exit(f"{len(stale)} stale, e.g. {stale[0]}")
    else:
        for n, im in imgs.items():
            (ALC / n).write_bytes(png(im))
    if args.sheet:
        sheet(imgs, args.sheet)
    missing = sorted(k for k in roster if f"effect/{k}.png" not in imgs)  # every icon must be drawn here
    print(f"{len(imgs)} alchemy textures {'up to date' if args.check else 'written'}; effects without an icon: "
          f"{len(missing)}{' ' + ', '.join(missing[:8]) if missing else ''}")
    if missing:
        sys.exit(1)


if __name__ == "__main__":
    main()
