#!/usr/bin/env python3
"""Synthesises the Discord Heart's sounds (docs/bosses/03-splinter-matriarch.md § Sound, #3004).

    python3 tools/sounds/discord_heart_sounds.py           # writes the .ogg files
    python3 tools/sounds/discord_heart_sounds.py --json    # prints the sounds.json entries and lang subtitles

Needs numpy and soundfile, as ooze_regent_sounds.py, whose building blocks it reuses. Writes mono 44.1 kHz Ogg Vorbis
files to Exile Frontier's sounds/block/discord_heart/<cue>_<n>.ogg, events ``exile_frontier:block.discord_heart.<cue>``:
``chime`` (a sour bell at a distance: a bell's partials, each doubled a little out of tune so they beat), ``break``
(a chord struck and breaking: its notes sag apart under a glass crack) and ``call`` (the third heart: a chord rising
a fifth, then cut off). Fixed seeds.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np

from cryopod_sounds import RATE, band
from ooze_regent_sounds import at, burst, chime, clicks, shape, tone, write

OUT = Path(__file__).resolve().parents[2] / "mods/exile-frontier/src/main/resources/assets/exile_frontier/sounds/block/discord_heart"
BELL = ((0.5, 0.5, 2.0), (1.0, 1.0, 1.4), (1.19, 0.6, 1.0), (1.5, 0.45, 0.8), (2.0, 0.35, 0.6), (2.51, 0.2, 0.4))
"""A bell's partials (ratio, loudness, decay share), the minor third where a bell has it."""


def sour_bell(n: int, t0: float, f: float, sour: float, tau: float) -> np.ndarray:
    """A bell on ``f`` whose every partial has a twin ``sour`` out of tune, so it beats."""
    out = np.zeros(n)
    for ratio, a, k in BELL:
        out += chime(n, t0, ((f * ratio, a, k), (f * ratio * (1 + sour), a * 0.8, k)), tau)
    return out


def chime_cue(rng):
    n = int(2.4 * RATE)
    return band(sour_bell(n, 0.0, rng.uniform(520, 560), 0.021, 0.9), 150, 4000)  # far off: no sparkle


def break_cue(rng):
    n = int(2.0 * RATE)
    out = np.zeros(n)
    for f in (330.0, 392.0, 466.0):  # a diminished chord, each note sagging flat as it breaks
        out += at(n, 0.0, tone(1.8, f, f * rng.uniform(0.86, 0.9), 0.5, 0.002, 0.3)) * 0.6
    out += at(n, 0.0, burst(rng, 0.05, 2500, 12000, 0.0003, 0.006)) * 1.4
    out += chime(n, 0.04, ((2410, 0.7, 1.0), (3570, 0.5, 0.6), (5230, 0.3, 0.4)), 0.12)
    return out + clicks(rng, n, 30, 0.05, 0.9, 3000, 10000) * 0.5  # glass skittering off


def call_cue(rng):
    n = int(3.0 * RATE)
    out = np.zeros(n)
    for f in (196.0, 233.1, 293.7):  # a minor chord gliding up a fifth, swelling, cut at its top
        out += at(n, 0.0, tone(2.6, f, f * 1.5, 6.0, 0.8, 0.4))
        out += at(n, 0.0, tone(2.6, f * 1.006, f * 1.5 * 1.006, 6.0, 0.8)) * 0.5
    out *= shape(n, ((0, 0), (2.4, 1), (2.6, 0), (3.0, 0)))
    return out + sour_bell(n, 2.6, 392.0, 0.02, 0.4) * 0.6


CUES = {"chime": (chime_cue, "Discord Heart chimes"), "break": (break_cue, "Discord Heart breaks"),
        "call": (call_cue, "A chord rises from the hollow")}


def entries() -> tuple[dict, dict]:
    sounds, lang = {}, {}
    for cue, (_, subtitle) in CUES.items():
        key = f"block.discord_heart.{cue}"
        count = 2 if cue == "chime" else 1
        sounds[key] = {"subtitle": f"subtitles.exile_frontier.{key}",
                       "sounds": [f"exile_frontier:block/discord_heart/{cue}_{i}" for i in range(1, count + 1)]}
        lang[f"subtitles.exile_frontier.{key}"] = subtitle
    return sounds, lang


def main() -> None:
    sounds, lang = entries()
    if "--json" in sys.argv:
        print(json.dumps({"sounds": sounds, "lang": lang}, indent=2))
        return
    OUT.mkdir(parents=True, exist_ok=True)
    for k, cue in enumerate(CUES):
        for i in range(1, len(sounds[f"block.discord_heart.{cue}"]["sounds"]) + 1):
            path = OUT / f"{cue}_{i}.ogg"
            write(CUES[cue][0](np.random.default_rng(3004 + 31 * k + i)), path)
            print(path.name, path.stat().st_size, "bytes")


if __name__ == "__main__":
    main()
