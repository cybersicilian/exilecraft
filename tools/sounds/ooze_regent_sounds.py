#!/usr/bin/env python3
"""Synthesises the Ooze Regent's own sounds (docs/bosses/02-ooze-regent.md § Sounds, #3024): no recordings and no
vanilla stand-ins. Everything it is, is slime, so its foley is bubbles, squelches, slaps, a heartbeat, stretching goo,
the rind's rubbery creak and its crown's crystal.

    python3 tools/sounds/ooze_regent_sounds.py            # writes the .ogg files
    python3 tools/sounds/ooze_regent_sounds.py --json     # prints the sounds.json entries and lang subtitles

Needs numpy and soundfile (a venv will do, as for wild_voices.py). Writes mono 44.1 kHz Ogg Vorbis files to Exile
Frontier's sounds/entity/ooze_regent/<cue>_<n>.ogg: two seeded variants of a short cue, one of a long one. The events
are ``exile_frontier:entity.ooze_regent.<cue>``; the server plays them by name (``OozeRig.sound``) and the clips'
sound keyframes name them (``boss_drafts/ooze_regent_fx.py``). Cues are drawn a little bright, since the clips and
the server mostly play them pitched down (0.5 to 0.9) for weight. Fixed seeds: re-running gives the same samples.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np

from cryopod_sounds import RATE, band, env, smooth_noise, t_axis

OUT = Path(__file__).resolve().parents[2] / "mods/exile-frontier/src/main/resources/assets/exile_frontier/sounds/entity/ooze_regent"
LONG = 1.0  # a cue this long or longer gets one variant


# ---- building blocks: each returns samples on the cue's own axis (n long), placed at t0 seconds ----

def at(n: int, t0: float, sig: np.ndarray) -> np.ndarray:
    out = np.zeros(n)
    i = int(t0 * RATE)
    if i >= n:
        return out
    k = min(len(sig), n - i)
    out[i:i + k] = sig[:k]
    return out


def tone(length: float, f0: float, f1: float, tau: float, attack: float = 0.002, harm: float = 0.0) -> np.ndarray:
    """A sine gliding f0 to f1 (exponentially), with a decay of tau seconds and a little of its octave."""
    t = t_axis(length)
    f = f0 * (f1 / f0) ** (t / length)
    phase = 2 * np.pi * np.cumsum(f) / RATE
    return (np.sin(phase) + harm * np.sin(2 * phase)) * env(t, attack, tau, length)


def bubble(f0: float, tau: float = 0.04, rise: float = 0.6) -> np.ndarray:
    """A bubble's ring: a damped sine whose pitch climbs as it nears the surface (Minnaert, roughly)."""
    length = tau * 6
    return tone(length, f0, f0 * (1 + rise), tau, 0.0008)


def thud(f0: float = 90.0, f1: float = 38.0, tau: float = 0.14) -> np.ndarray:
    return tone(tau * 5, f0, f1, tau, 0.002, 0.3)


def burst(rng, length: float, lo: float, hi: float, attack: float, tau: float) -> np.ndarray:
    t = t_axis(length)
    return band(rng.standard_normal(len(t)), lo, hi) * env(t, attack, tau, length)


def bubbles(rng, n: int, count: int, start: float, end: float, lo: float, hi: float, tau=(0.02, 0.06), loud=1.0):
    out = np.zeros(n)
    for _ in range(count):
        b = bubble(rng.uniform(lo, hi), rng.uniform(*tau), rng.uniform(0.3, 0.9))
        out += at(n, rng.uniform(start, end), b * rng.uniform(0.4, 1.0) * loud)
    return out


def sweep(rng, length: float, centres: tuple[float, ...], width: float = 0.6, frames: int = 24) -> np.ndarray:
    """Noise through a band whose centre moves through ``centres`` (overlap-added frames)."""
    n = int(length * RATE)
    noise = rng.standard_normal(n + 1)
    hop = max(1, n // frames)
    win = np.hanning(2 * hop)
    out = np.zeros(n + 2 * hop)
    for k in range(frames + 1):
        c = np.interp(k / frames, np.linspace(0, 1, len(centres)), centres)
        seg = np.zeros(2 * hop)
        part = noise[k * hop:k * hop + 2 * hop]
        seg[:len(part)] = part
        out[k * hop:k * hop + 2 * hop] += band(seg, c * (1 - width / 2), c * (1 + width / 2)) * win
    return out[:n]


def clicks(rng, n: int, count: int, start: float, end: float, lo: float, hi: float) -> np.ndarray:
    """A crackle: tiny sharp grains (sticky gel parting, clods, rope fibres)."""
    out = np.zeros(n)
    for _ in range(count):
        out += at(n, rng.uniform(start, end), burst(rng, 0.01, lo, hi, 0.0003, 0.002) * rng.uniform(0.3, 1.0))
    return out


def chime(n: int, t0: float, partials, tau: float) -> np.ndarray:
    """Crystal: inharmonic partials, each its own decay (the crown's slime crystals)."""
    out = np.zeros(n)
    for f, a, k in partials:
        out += at(n, t0, tone(min(tau * k * 6, n / RATE), f, f * 1.002, tau * k, 0.001) * a)
    return out


def shape(n: int, points) -> np.ndarray:
    """An envelope through (time, level) points."""
    ts, ls = zip(*points)
    return np.interp(np.arange(n) / RATE, ts, ls)


# ---- the cues ----

def squelch(rng, length=0.45, f=1.0):
    n = int(length * RATE)
    return (bubbles(rng, n, 6, 0.0, 0.12, 300 * f, 850 * f)
            + at(n, 0, burst(rng, 0.3, 250 * f, 2000 * f, 0.003, 0.06)) * 0.8
            + at(n, 0.01, tone(0.25, 230 * f, 85 * f, 0.07)) * 0.9)


def slap(rng):
    n = int(0.35 * RATE)
    return at(n, 0, burst(rng, 0.2, 200, 6500, 0.0008, 0.02)) * 1.4 + at(n, 0, thud(130, 55, 0.07)) * 0.8 \
        + squelch(rng, 0.35, 1.3) * 0.4


def heartbeat(rng):
    n = int(0.75 * RATE)
    m = int(0.55 * RATE)
    lub = at(m, 0, thud(62, 34, 0.11)) + at(m, 0, burst(rng, 0.3, 60, 320, 0.004, 0.05)) * 0.3
    return at(n, 0, lub) + at(n, 0.23, lub * 0.7) + bubbles(rng, n, 2, 0.05, 0.3, 140, 220, loud=0.25)


def stretch(rng):
    n = int(1.2 * RATE)
    body = sweep(rng, 1.2, (260, 420, 600, 380)) * shape(n, ((0, 0), (0.25, 1), (0.9, 0.8), (1.2, 0)))
    taffy = tone(1.2, 90, 165, 2.0, 0.2) * shape(n, ((0, 0), (0.3, 0.3), (1.0, 0.25), (1.2, 0)))
    return body + taffy + clicks(rng, n, 90, 0.1, 1.1, 1000, 4500) * 0.5


def creak(rng):
    length = 0.9
    n = int(length * RATE)
    out, t = np.zeros(n), 0.03
    while t < length - 0.05:  # stick-slip: each slip rings the rind, faster as it strains
        rate = 24 + 40 * t / length + rng.uniform(-6, 6)
        out += at(n, t, tone(0.05, 380, 360, 0.009, 0.0005) * rng.uniform(0.6, 1.0))
        t += 1 / rate
    out = band(out, 150, 1600)
    return out * shape(n, ((0, 0), (0.1, 1), (0.7, 1), (0.9, 0))) + sweep(rng, length, (300, 500)) * 0.15


def land(rng):
    n = int(0.8 * RATE)
    return at(n, 0, thud(85, 33, 0.24)) * 1.3 + squelch(rng, 0.8, 0.8) * 0.8 \
        + at(n, 0, burst(rng, 0.6, 40, 600, 0.002, 0.12)) * 0.6


def splash(rng):
    n = int(0.9 * RATE)
    return (at(n, 0, burst(rng, 0.8, 400, 5000, 0.003, 0.18))
            + bubbles(rng, n, 14, 0.08, 0.6, 1000, 3000, (0.008, 0.025), 0.6)
            + at(n, 0, thud(110, 50, 0.08)) * 0.5)


def suck(rng):
    n = int(0.8 * RATE)
    draw = sweep(rng, 0.8, (300, 700, 1100)) * shape(n, ((0, 0), (0.55, 1), (0.62, 0.2), (0.8, 0)))
    return draw + at(n, 0.58, tone(0.2, 520, 180, 0.04)) * 0.9 + bubbles(rng, n, 8, 0.2, 0.6, 250, 600, loud=0.5)


def slosh(rng):
    n = int(1.0 * RATE)
    wash = band(rng.standard_normal(n), 60, 900) * shape(n, ((0, 0), (0.2, 1), (0.45, 0.4), (0.65, 0.9), (1.0, 0)))
    return wash * (1 + 0.3 * smooth_noise(rng, n, 8)) + bubbles(rng, n, 10, 0.1, 0.9, 150, 380, loud=0.7)


def gurgle(rng):
    n = int(1.4 * RATE)
    rumble = band(rng.standard_normal(n), 30, 280) * shape(n, ((0, 0), (0.2, 0.5), (1.1, 0.5), (1.4, 0)))
    return bubbles(rng, n, 20, 0.0, 1.25, 110, 420, (0.03, 0.08)) + rumble


def bounce(rng, f=1.0):
    length = 0.6 / f
    n = int(length * RATE)
    t = t_axis(length)
    wob = 140 * f * (1 + 0.25 * np.sin(2 * np.pi * 9 * t) * np.exp(-t / 0.15))
    spring = np.sin(2 * np.pi * np.cumsum(wob) / RATE) * env(t, 0.003, 0.12, length)
    return spring + squelch(rng, length, 1.2 * f) * 0.4


def gulp(rng):
    n = int(0.6 * RATE)
    return (at(n, 0, burst(rng, 0.05, 600, 2500, 0.0005, 0.006)) * 0.6
            + at(n, 0.03, bubble(rng.uniform(170, 200), 0.09, 0.5)) * 1.2
            + at(n, 0.22, bubble(rng.uniform(260, 320), 0.05)) * 0.5)


def spit(rng):
    n = int(0.5 * RATE)
    return at(n, 0, burst(rng, 0.3, 800, 5500, 0.002, 0.05)) + squelch(rng, 0.5, 1.4) * 0.5 \
        + sweep(rng, 0.5, (1500, 700)) * shape(n, ((0, 0), (0.05, 0.5), (0.3, 0)))


def cork_pop(rng):
    n = int(0.35 * RATE)
    return at(n, 0, burst(rng, 0.03, 500, 3000, 0.0003, 0.006)) * 1.5 + at(n, 0, tone(0.2, 920, 700, 0.03)) \
        + bubbles(rng, n, 2, 0.04, 0.12, 700, 1100, loud=0.4)


def inhale(rng):
    n = int(2.0 * RATE)
    draw = sweep(rng, 2.0, (350, 600, 1100, 1600)) * shape(n, ((0, 0), (1.5, 1), (1.75, 0.3), (2.0, 0)))
    return draw + bubbles(rng, n, 16, 0.9, 1.8, 180, 450, loud=0.6)


def whoosh(rng):
    n = int(0.8 * RATE)
    return sweep(rng, 0.8, (300, 1500, 400), 0.8) * shape(n, ((0, 0), (0.35, 1), (0.8, 0)))


def erupt(rng):
    n = int(1.2 * RATE)
    return (at(n, 0, thud(62, 28, 0.4)) * 1.4 + at(n, 0, burst(rng, 1.0, 40, 1500, 0.002, 0.25))
            + clicks(rng, n, 40, 0.1, 0.9, 200, 2200) * 0.8 + squelch(rng, 1.2, 0.7) * 0.5)


def swell(rng):
    n = int(0.9 * RATE)
    rise = tone(0.9, 80, 210, 3.0, 0.3, 0.4) * shape(n, ((0, 0), (0.7, 1), (0.9, 0)))
    return rise + sweep(rng, 0.9, (200, 600)) * shape(n, ((0, 0), (0.8, 0.5), (0.9, 0))) \
        + clicks(rng, n, 30, 0.2, 0.85, 1200, 4000) * 0.3


def hiss(rng):
    n = int(1.0 * RATE)
    gas = band(rng.standard_normal(n), 2000, 8000) * env(t_axis(1.0), 0.02, 0.35, 1.0)
    return gas * (1 + 0.3 * smooth_noise(rng, n, 25)) + bubbles(rng, n, 6, 0.0, 0.5, 160, 300, loud=0.4)


def pulse_hum(rng):
    n = int(2.0 * RATE)
    t = np.arange(n) / RATE
    hum = sum(a * np.sin(2 * np.pi * f * t) for f, a in ((220, 1.0), (221.7, 0.8), (331, 0.5), (442.5, 0.3), (664, 0.12)))
    return hum * shape(n, ((0, 0), (0.4, 1), (1.5, 0.8), (2.0, 0)))


def pulse(rng):
    n = int(1.2 * RATE)
    return chime(n, 0, ((660, 1.0, 1.0), (1043, 0.6, 0.7), (1580, 0.4, 0.5), (2210, 0.25, 0.3)), 0.45) \
        + at(n, 0, thud(75, 40, 0.18)) * 0.8 + at(n, 0, burst(rng, 0.02, 2000, 9000, 0.0003, 0.003)) * 0.5


def wake(rng):
    n = int(1.8 * RATE)
    rise = at(n, 0, tone(1.6, 110, 440, 4.0, 0.4, 0.5)) * shape(n, ((0, 0), (1.4, 1), (1.6, 0)))
    return rise + chime(n, 1.55, ((880, 1.0, 1.0), (1320, 0.5, 0.6), (1975, 0.3, 0.4)), 0.25) \
        + bubbles(rng, n, 10, 0.2, 1.4, 200, 500, loud=0.4)


def death(rng):
    n = int(3.0 * RATE)
    t = np.arange(n) / RATE
    f = 120 * (45 / 120) ** np.clip(t / 2.4, 0, 1)
    phase = 2 * np.pi * np.cumsum(f) / RATE
    moan = band(sum(np.sin(k * phase) / k for k in range(1, 7)), 30, 900) * shape(n, ((0, 0), (0.15, 1), (2.2, 0.6), (2.6, 0)))
    out = moan + bubbles(rng, n, 24, 0.3, 2.6, 120, 500, (0.03, 0.09), 0.8) + at(n, 2.7, land(rng)) * 0.9
    for t0 in (0.4, 0.9, 1.5):
        out += at(n, t0, squelch(rng, 0.45, 0.8)) * 0.7
    return out


def crack(rng):
    n = int(0.6 * RATE)
    return at(n, 0, burst(rng, 0.02, 3000, 12000, 0.0002, 0.003)) * 1.5 \
        + chime(n, 0, ((2410, 1.0, 1.0), (3720, 0.6, 0.6), (5130, 0.4, 0.4)), 0.08) + clicks(rng, n, 6, 0.0, 0.08, 2500, 9000)


def shatter(rng):
    n = int(1.2 * RATE)
    out = np.zeros(n)
    for t0 in (0.0, 0.07, 0.16, 0.3):
        out += at(n, t0, crack(rng)) * rng.uniform(0.6, 1.0)
    for _ in range(12):  # shards tinkling down
        f = rng.uniform(2500, 6000)
        out += chime(n, rng.uniform(0.3, 1.0), ((f, 0.3, 1.0),), 0.05)
    return out


def rise(rng):
    n = int(2.2 * RATE)
    return at(n, 0, gurgle(rng)) * 0.8 + at(n, 1.1, splash(rng)) + at(n, 1.35, stretch(rng)) * 0.6


def geyser(rng):
    n = int(1.5 * RATE)
    jet = band(rng.standard_normal(n), 300, 4000) * shape(n, ((0, 0), (0.08, 1), (1.1, 0.8), (1.5, 0)))
    return jet * (1 + 0.4 * smooth_noise(rng, n, 18)) + band(rng.standard_normal(n), 30, 200) * 0.6 \
        + bubbles(rng, n, 20, 0.1, 1.4, 900, 2500, (0.008, 0.02), 0.5)


def drink(rng):
    n = int(2.0 * RATE)
    whirl = band(rng.standard_normal(n), 180, 800) * (0.6 + 0.4 * np.sin(2 * np.pi * 3 * np.arange(n) / RATE))
    out = whirl * shape(n, ((0, 0), (0.3, 0.6), (1.7, 0.6), (2.0, 0)))
    for i, t0 in enumerate((0.2, 0.65, 1.1, 1.55)):
        out += at(n, t0, gulp(rng)) * (1.2 - 0.15 * i)
    return out


def spray(rng):
    n = int(0.7 * RATE)
    return sum(at(n, t0, spit(rng)) * a for t0, a in ((0.0, 1.0), (0.08, 0.8), (0.17, 0.7)))


def splat(rng):
    n = int(0.4 * RATE)
    return squelch(rng, 0.4, 0.7) + at(n, 0, burst(rng, 0.3, 80, 1500, 0.001, 0.04)) * 0.9


def cork_seat(rng):
    n = int(0.5 * RATE)
    return squelch(rng, 0.5, 1.4) * 0.7 + chime(n, 0.02, ((1800, 1.0, 1.0), (2900, 0.4, 0.5)), 0.04)


def cork_death(rng):
    n = int(0.6 * RATE)
    return at(n, 0, cork_pop(rng)) + at(n, 0.1, crack(rng)) * 0.5 + squelch(rng, 0.6, 1.5) * 0.6


def line(rng):
    n = int(0.6 * RATE)
    rope = band(rng.standard_normal(n), 600, 3000) * (0.4 + 0.6 * np.abs(smooth_noise(rng, n, 40)))
    return rope * shape(n, ((0, 0), (0.05, 0.6), (0.5, 0.6), (0.6, 0))) + clicks(rng, n, 25, 0.0, 0.55, 800, 3000)


def tug(rng):
    n = int(0.6 * RATE)
    return tone(0.6, 98, 96, 0.2, 0.002, 0.6) + tone(0.6, 196, 193, 0.12, 0.002) * 0.4 + line(rng) * 0.3


def drip(rng):
    n = int(0.3 * RATE)
    return at(n, 0, bubble(rng.uniform(1100, 1400), 0.02, 0.5)) + at(n, 0, burst(rng, 0.05, 1500, 6000, 0.0005, 0.008)) * 0.3


def melt(rng):
    n = int(1.0 * RATE)
    return clicks(rng, n, 120, 0.0, 0.9, 2500, 8000) * 0.5 + stretch(rng)[:n] * 0.6 \
        + band(rng.standard_normal(n), 3000, 9000) * shape(n, ((0, 0), (0.1, 0.15), (0.8, 0.1), (1.0, 0)))


def curtain(rng):
    n = int(2.0 * RATE)
    sheet = band(rng.standard_normal(n), 80, 1400) * shape(n, ((0, 0), (0.3, 1), (1.6, 0.8), (2.0, 0)))
    return sheet * (1 + 0.25 * smooth_noise(rng, n, 6)) + at(n, 0.1, stretch(rng)) * 0.5 \
        + band(rng.standard_normal(n), 25, 120) * 0.6 * shape(n, ((0, 0), (0.3, 1), (2.0, 0)))


def clench(rng):
    n = int(1.0 * RATE)
    return at(n, 0, creak(rng)) * 0.7 + at(n, 0.55, squelch(rng, 0.45, 0.6)) * 1.4 + at(n, 0.55, thud(90, 40, 0.15)) \
        + band(rng.standard_normal(n), 1500, 6000) * shape(n, ((0, 0), (0.5, 0.2), (0.6, 0.0), (1.0, 0)))


def gape(rng):
    n = int(0.9 * RATE)
    return at(n, 0, suck(rng)) * 0.8 + at(n, 0.05, creak(rng)[:int(0.5 * RATE)]) * 0.5 + at(n, 0.55, squelch(rng)) * 0.8


def cork_squish(rng):
    return squelch(rng, 0.3, 1.6)


def cork_hop(rng):
    return bounce(rng, 2.2)


# cue: (voice, subtitle)
CUES = {
    "squelch": (squelch, "Ooze Regent squelches"), "slap": (slap, "Ooze Regent slaps"),
    "heartbeat": (heartbeat, "Ooze Regent's nucleus beats"), "stretch": (stretch, "Gel stretches"),
    "creak": (creak, "Ooze Regent's rind creaks"), "land": (land, "Ooze Regent lands"),
    "splash": (splash, "Gel splashes"), "suck": (suck, "Ooze Regent sucks in"), "slosh": (slosh, "Ooze Regent sloshes"),
    "gurgle": (gurgle, "Ooze Regent gurgles"), "bounce": (bounce, "Ooze Regent bounces"),
    "gulp": (gulp, "Ooze Regent gulps"), "spit": (spit, "Ooze Regent spits"), "cork_pop": (cork_pop, "Gel cork pops"),
    "inhale": (inhale, "Ooze Regent draws in"), "whoosh": (whoosh, "Pseudopod swings"),
    "erupt": (erupt, "Ooze Regent erupts"), "swell": (swell, "Ooze Regent swells"), "hiss": (hiss, "Ooze Regent hisses"),
    "pulse_hum": (pulse_hum, "Nucleus hums"), "pulse": (pulse, "Nucleus pulses"), "wake": (wake, "Nucleus wakes"),
    "death": (death, "Ooze Regent collapses"), "crack": (crack, "Slime crystal cracks"),
    "shatter": (shatter, "Ooze Regent's crown shatters"), "rise": (rise, "Ooze Regent rises"),
    "geyser": (geyser, "Gel geyser gushes"), "drink": (drink, "Ooze Regent drinks the pool"),
    "spray": (spray, "Ooze Regent sprays"), "splat": (splat, "Gel splats"), "cork_seat": (cork_seat, "Gel cork seats"),
    "cork_squish": (cork_squish, "Gel cork squishes"), "cork_hop": (cork_hop, "Gel cork hops"),
    "cork_death": (cork_death, "Gel cork bursts"), "line": (line, "Sounding line pays out"),
    "tug": (tug, "Sounding line tugs"), "drip": (drip, "Gel drips"), "melt": (melt, "Block softens to gel"),
    "curtain": (curtain, "Gel curtain falls"), "clench": (clench, "Ooze Regent clenches"),
    "gape": (gape, "Ooze Regent's face gapes"),
}


def variants(cue: str) -> int:
    voice = CUES[cue][0]
    return 1 if len(voice(np.random.default_rng(0))) / RATE >= LONG else 2


def entries() -> tuple[dict, dict]:
    """The sounds.json entries and the lang subtitles, by cue."""
    sounds, lang = {}, {}
    for cue, (_, subtitle) in CUES.items():
        key = f"entity.ooze_regent.{cue}"
        sounds[key] = {"subtitle": f"subtitles.exile_frontier.{key}",
                       "sounds": [f"exile_frontier:entity/ooze_regent/{cue}_{i}" for i in range(1, variants(cue) + 1)]}
        lang[f"subtitles.exile_frontier.{key}"] = subtitle
    return sounds, lang


def write(samples: np.ndarray, path: Path) -> None:
    import soundfile as sf
    samples = samples - np.mean(samples)
    samples = samples / np.max(np.abs(samples)) * 0.85
    fade = min(len(samples), int(0.01 * RATE))
    samples[-fade:] *= np.linspace(1, 0, fade)
    sf.write(str(path), samples.astype(np.float32), RATE, format="OGG", subtype="VORBIS")


def main() -> None:
    if "--json" in sys.argv:
        print(json.dumps(dict(zip(("sounds", "lang"), entries())), indent=2))
        return
    OUT.mkdir(parents=True, exist_ok=True)
    for k, cue in enumerate(CUES):
        for i in range(1, variants(cue) + 1):
            path = OUT / f"{cue}_{i}.ogg"
            write(CUES[cue][0](np.random.default_rng(3024 + 97 * k + i)), path)
            print(path.name, path.stat().st_size, "bytes")


if __name__ == "__main__":
    main()
