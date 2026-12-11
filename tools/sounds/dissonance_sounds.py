#!/usr/bin/env python3
"""Synthesises the Dissonance's own sounds (the look pass of 2026-12-11; docs/music.md U02: detuned crystal bowls,
glass harmonica slightly out of tune, bell swells played backwards that cut off, a low sour drone).

    python3 tools/sounds/dissonance_sounds.py           # writes the .ogg files
    python3 tools/sounds/dissonance_sounds.py --json    # prints the sounds.json entries and lang subtitles

Needs numpy and soundfile, as discord_heart_sounds.py, whose sour bell it reuses. Writes mono 44.1 kHz Ogg Vorbis to
Exile Frontier's sounds/<group>/<name>_<n>.ogg; events ``exile_frontier:<event>`` (played by id, as the bosses', or
named inline in the biome's effects, so none is registered):

- ``ambient.dissonance.loop``: the biome's bed, a 24 s seamless loop: a low drone on two notes a hair apart that beat
  slowly, a glass-harmonica fifth above that drifts out of tune and back, and a thin wind.
- ``ambient.dissonance.chime``: the biome's additions: a sour bell far off, a crystal tinkle, a glass creak.
- ``ambient.dissonance.draw``: the mood cue in the dark: the Draw, a bell played backwards, swelling and cut dead.
- ``block.sour_shardglass.hum``: a cluster humming as you pass, two beating glass tones.
- ``block.swell_vent.draw`` / ``block.swell_vent.swell``: a vent inhaling (rising, filtered breath), then heaving
  (a low thump, a burst of air and a sour chord flung upward).
- ``block.sour_ground.ring``: sour ground ringing under a running foot, a short sour ping.
Fixed seeds.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np

from cryopod_sounds import RATE, band, smooth_noise
from discord_heart_sounds import sour_bell
from ooze_regent_sounds import at, burst, chime, clicks, shape, sweep, thud, tone, write

OUT = Path(__file__).resolve().parents[2] / "mods/exile-frontier/src/main/resources/assets/exile_frontier/sounds"
LOOP_SECONDS = 24.0


def loop_cue(rng):
    """The bed. Every partial completes a whole number of cycles in the loop and every wobble is periodic, so it
    loops without a seam."""
    n = int(LOOP_SECONDS * RATE)
    t = np.arange(n) / RATE

    def whole(f):  # nearest frequency with a whole number of cycles in the loop
        return round(f * LOOP_SECONDS) / LOOP_SECONDS

    out = np.zeros(n)
    # The drone: A1 and a twin 0.25 Hz off (one beat every 4 s), with a soft octave and fifth.
    for f, a in ((55.0, 1.0), (55.25, 0.8), (110.0, 0.35), (82.5, 0.25), (82.75, 0.2)):
        out += a * np.sin(2 * np.pi * whole(f) * t)
    # The glass: E5 and B5, each pulled out of tune and back over the loop (a periodic pitch wobble).
    for f, a, rate in ((659.25, 0.12, 2), (987.77, 0.08, 3)):
        wob = 0.012 * np.sin(2 * np.pi * rate * t / LOOP_SECONDS)  # up to ~1.2% sharp and flat
        phase = 2 * np.pi * whole(f) * t + 2 * np.pi * whole(f) * np.cumsum(wob) / RATE
        swell = 0.5 + 0.5 * np.sin(2 * np.pi * (rate + 1) * t / LOOP_SECONDS)
        out += a * swell * np.sin(phase)
    # Wind: noise banded low, its loudness breathing on the loop's period; made periodic by crossfading its ends.
    wind = band(rng.standard_normal(n + RATE), 120, 900)
    head, tail = wind[:RATE], wind[n:n + RATE]
    fade = np.linspace(0, 1, RATE)
    wind = wind[:n].copy()
    wind[:RATE] = head * fade + tail * (1 - fade)
    out += 0.18 * wind * (0.6 + 0.4 * np.sin(2 * np.pi * 2 * t / LOOP_SECONDS))
    return out


def far_bell(rng):
    n = int(3.2 * RATE)
    return band(sour_bell(n, 0.0, rng.uniform(380, 460), 0.024, 1.2), 150, 3500)


def tinkle(rng):
    n = int(2.0 * RATE)
    out = np.zeros(n)
    for k in range(rng.integers(4, 8)):
        f = rng.uniform(2200, 4200)
        out += chime(n, rng.uniform(0, 0.8), ((f, 0.6, 1.0), (f * 1.013, 0.5, 0.9), (f * 2.76, 0.2, 0.4)), 0.25)
    return band(out, 800, 9000) * 0.7


def creak(rng):
    """Glass under strain: a slow, gritty glide, as a glassed tree settles."""
    n = int(1.6 * RATE)
    out = at(n, 0.0, tone(1.4, rng.uniform(900, 1200), rng.uniform(600, 800), 0.6, 0.15, 0.4)) * 0.4
    grit = clicks(rng, n, 60, 0.0, 1.3, 1500, 7000) * 0.6
    return band(out + grit * shape(n, ((0, 0.2), (0.6, 1), (1.4, 0.3), (1.6, 0))), 300, 8000)


def the_draw(rng):
    """A bell played backwards: its partials swell from nothing to full and stop dead."""
    n = int(3.0 * RATE)
    bell = sour_bell(n, 0.0, rng.uniform(300, 340), 0.018, 1.0)
    rev = bell[::-1] * shape(n, ((0, 0), (2.7, 1), (2.75, 0), (3.0, 0)))
    return band(rev, 120, 5000)


def hum(rng):
    n = int(1.8 * RATE)
    f = rng.uniform(820, 980)
    out = at(n, 0, tone(1.8, f, f, 0.8, 0.35)) + at(n, 0, tone(1.8, f * 1.008, f * 1.008, 0.8, 0.35)) * 0.8
    return out * shape(n, ((0, 0), (0.4, 1), (1.8, 0)))


def vent_draw(rng):
    n = int(1.3 * RATE)
    breath = sweep(rng, 1.3, (300, 500, 900, 1600, 2400)) * shape(n, ((0, 0), (1.1, 1), (1.3, 0.2)))
    rise = at(n, 0, tone(1.3, 140, 280, 3.0, 0.9)) * 0.35 + at(n, 0, tone(1.3, 141.5, 283, 3.0, 0.9)) * 0.3
    return breath * 0.8 + rise


def vent_swell(rng):
    n = int(1.6 * RATE)
    out = at(n, 0, thud(80, 32, 0.18)) * 1.2
    out += at(n, 0.005, burst(rng, 0.9, 200, 5000, 0.004, 0.22)) * 0.9
    for f in (277.2, 330.0, 392.0):  # a diminished chord flung up a fourth, souring as it goes
        out += at(n, 0.02, tone(1.4, f, f * 1.33 * rng.uniform(0.985, 1.0), 0.35, 0.004)) * 0.25
    return out


def ring(rng):
    n = int(0.7 * RATE)
    f = rng.uniform(1300, 1600)
    out = chime(n, 0.0, ((f, 0.8, 1.0), (f * 1.021, 0.7, 1.0), (f * 2.41, 0.3, 0.5)), 0.12)
    return out + at(n, 0, burst(rng, 0.03, 300, 3000, 0.0005, 0.008)) * 0.5


# event -> (group folder, name, [cue functions], subtitle or None, volume)
CUES = {
    "ambient.dissonance.loop": ("ambient/dissonance", "loop", [loop_cue], None, 0.5),
    "ambient.dissonance.chime": ("ambient/dissonance", "chime", [far_bell, tinkle, far_bell, creak],
                                 "A sour chime, far off", 0.6),
    "ambient.dissonance.draw": ("ambient/dissonance", "draw", [the_draw], None, 0.7),
    "block.sour_shardglass.hum": ("block/sour_shardglass", "hum", [hum, hum], "Shardglass hums", 1.0),
    "block.swell_vent.draw": ("block/swell_vent", "draw", [vent_draw], "Swell vent draws in", 1.0),
    "block.swell_vent.swell": ("block/swell_vent", "swell", [vent_swell, vent_swell], "Swell vent heaves", 1.0),
    "block.sour_ground.ring": ("block/sour_ground", "ring", [ring, ring, ring], "Sour ground rings underfoot", 1.0),
}


def entries() -> tuple[dict, dict]:
    sounds, lang = {}, {}
    for key, (group, name, cues, subtitle, volume) in CUES.items():
        files = [f"exile_frontier:{group}/{name}_{i}" for i in range(1, len(cues) + 1)]
        entry: dict = {}
        if subtitle:
            entry["subtitle"] = f"subtitles.exile_frontier.{key}"
            lang[f"subtitles.exile_frontier.{key}"] = subtitle
        entry["sounds"] = [f if volume == 1.0 else {"name": f, "volume": volume} for f in files]
        sounds[key] = entry
    return sounds, lang


def write_loop(samples: np.ndarray, path: Path) -> None:
    """As ``write``, without the fade-out, so the loop's seam stays closed."""
    import soundfile as sf
    samples = samples - np.mean(samples)
    samples = samples / np.max(np.abs(samples)) * 0.8
    sf.write(str(path), samples.astype(np.float32), RATE, format="OGG", subtype="VORBIS")


def main() -> None:
    sounds, lang = entries()
    if "--json" in sys.argv:
        print(json.dumps({"sounds": sounds, "lang": lang}, indent=2))
        return
    for k, (key, (group, name, cues, _, _)) in enumerate(CUES.items()):
        folder = OUT / group
        folder.mkdir(parents=True, exist_ok=True)
        for i, cue in enumerate(cues, start=1):
            path = folder / f"{name}_{i}.ogg"
            samples = cue(np.random.default_rng(3400 + 31 * k + i))
            (write_loop if key.endswith(".loop") else write)(samples, path)
            print(path.relative_to(OUT), path.stat().st_size, "bytes")


if __name__ == "__main__":
    main()
