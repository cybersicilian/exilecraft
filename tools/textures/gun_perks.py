#!/usr/bin/env python3
"""Exile Tinkers GunPerk item sprites drawn by vanilla's item rules from palette.json's ramps.

Fills the five GunPerk items that had vanilla stand-ins (`brain_storm`, `cast_no_shadows`,
`one_two_punch`, `powerful_cooler`, `turbocharger`) using the shared pack material ramps,
top-left lighting, closed single-pixel per-material rims, and clean silhouettes at 16x16.

    python3 tools/textures/gun_perks.py [--check]
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from core_items_art import DIGITS, Legend, pal  # noqa: E402
from sprite_kit import ascii_canvas  # noqa: E402

HERE = Path(__file__).resolve().parent
OUT = HERE.parents[1] / "mods/exile-tinkers/src/main/resources/assets/exile_tinkers/textures/item"
RAMPS: dict[str, list[str]] = json.loads((HERE / "palette.json").read_text())["ramps"]

BRASS = pal("brass", DIGITS)

BRAIN_STORM = [
    ".........g......",
    "........ghf.....",
    ".......ghRf.....",
    "......fgRg......",
    "......aaRf......",
    ".....aedca......",
    ".....adcba......",
    ".....06530......",
    ".....06540......",
    ".....05430......",
    ".....05420......",
    ".....04320......",
    "....0643210.....",
    "....0432110.....",
    "....0000000.....",
    "................",
]
BRAIN_STORM_LEGEND: Legend = {
    **BRASS,
    "a": ("iron", 0), "b": ("iron", 2), "c": ("iron", 3), "d": ("iron", 4), "e": ("iron", 5),
    "f": ("fluxite", 2), "g": ("fluxite", 4), "h": ("fluxite", 6),
    "R": ("resonance", 5),
}

CAST_NO_SHADOWS = [
    "................",
    "............aaa.",
    "...........afda.",
    "..........afdca.",
    ".........afdcba.",
    "........afdcba..",
    ".......afdcba...",
    "......afdcba....",
    "...g0afdcba.....",
    "..gG0dcbca......",
    "..0GGcb00.......",
    "..ilkgG0........",
    ".iklkii.........",
    ".ilkii..........",
    ".iiii...........",
    "................",
]
BAYONET_LEGEND: Legend = {
    **BRASS,
    "g": ("brass", 2), "G": ("brass", 5),
    "a": ("steel", 1), "b": ("steel", 2), "c": ("steel", 3), "d": ("steel", 4), "f": ("steel", 6),
    "i": ("blackened_iron", 1), "k": ("blackened_iron", 2), "l": ("blackened_iron", 4),
}

ONE_TWO_PUNCH = [
    "................",
    "..aa........aaa.",
    ".aedaa.....afda.",
    ".adcb00...afdca.",
    "..aa6540.afdcba.",
    "...06543afdcba..",
    "....05430dcba...",
    ".....0430cba....",
    "....065430a.....",
    "...0G5430530....",
    "..0GGcb0.04200..",
    "..ilkgG0..0310..",
    ".iklkii....000..",
    ".ilkii..........",
    ".iiii...........",
    "................",
]
ONE_TWO_PUNCH_LEGEND: Legend = {
    **BAYONET_LEGEND,
    "e": ("iron", 5),
}

TURBOCHARGER = [
    "....aaaaaa......",
    "...aeeeeedaaaaaa",
    "..aeebiiibdeeeda",
    ".aedbi56i5ibccda",
    ".aecbi554iibbbba",
    ".aebii3553iabaaa",
    ".adbi64540ia....",
    ".acbi534i3ia....",
    ".acbi3i3i3ia....",
    ".abbi2i432ia....",
    "..abiiiiiiba....",
    "..abbbbbbbba....",
    "...aaaaaaaa.....",
    "................",
    "................",
    "................",
]
TURBOCHARGER_LEGEND: Legend = {
    **BRASS,
    "a": ("iron", 0), "b": ("iron", 2), "c": ("iron", 3), "d": ("iron", 4), "e": ("iron", 5),
    "i": ("blackened_iron", 1),
}

POWERFUL_COOLER = [
    "................",
    ".aaaa......aaaa.",
    ".aedaaaaaaaaeda.",
    ".adcbbbbbbbbdca.",
    ".ae0sT0sT0sT0da.",
    ".ad0RT0RT0RT0ca.",
    ".ad0Rs0Rs0Rs0ca.",
    ".ad0RT0RT0RT0ca.",
    ".ac0Rs0Rs0Rs0ba.",
    ".ac0sT0sT0sT0ba.",
    ".ac0000000000ba.",
    ".abbbbbbbbbbbba.",
    ".aaaaaaaaaaaaaa.",
    "................",
    "................",
    "................",
]
POWERFUL_COOLER_LEGEND: Legend = {
    "a": ("steel", 1), "b": ("steel", 2), "c": ("steel", 3), "d": ("steel", 4), "e": ("steel", 5),
    "0": ("blackened_iron", 1),
    "s": ("froststeel", 3), "T": ("froststeel", 5), "R": ("resonance", 6),
}

SPRITES: dict[str, tuple[list[str], Legend]] = {
    "brain_storm": (BRAIN_STORM, BRAIN_STORM_LEGEND),
    "cast_no_shadows": (CAST_NO_SHADOWS, BAYONET_LEGEND),
    "one_two_punch": (ONE_TWO_PUNCH, ONE_TWO_PUNCH_LEGEND),
    "turbocharger": (TURBOCHARGER, TURBOCHARGER_LEGEND),
    "powerful_cooler": (POWERFUL_COOLER, POWERFUL_COOLER_LEGEND),
}


def images() -> dict[str, "Image.Image"]:
    return {name: ascii_canvas([row.replace(" ", ".") for row in art], legend).render(RAMPS)
            for name, (art, legend) in SPRITES.items()}


def main() -> int:
    check = "--check" in sys.argv
    stale = []
    for name, img in images().items():
        path = OUT / f"{name}.png"
        if check:
            from PIL import Image, ImageChops
            if not path.exists() or ImageChops.difference(Image.open(path).convert("RGBA"), img).getbbox():
                stale.append(name)
        else:
            img.save(path)
    if stale:
        print("stale:", ", ".join(stale))
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main())
