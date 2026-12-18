#!/usr/bin/env python3
"""Synthesises the wild's voices (Exile Wilderness, #1777, #1778, #1779): no recordings, every note is drawn here.

    python3 tools/sounds/wild_voices.py

Needs numpy and soundfile (a venv will do; Homebrew's ffmpeg no longer has libvorbis). Writes mono 44.1 kHz Ogg Vorbis files to Exile Wilderness's
sounds/entity/<creature>/call_<n>.ogg, and the sounds.json that lists them. A song is a row of notes: (start s, length s,
from Hz, to Hz, loudness), each a sine gliding between two pitches with a soft edge and a little of its octave.
Fixed seeds, so re-running gives the same samples.
"""
import json
from pathlib import Path

import numpy as np
import soundfile as sf

RATE = 44100
RES = Path(__file__).resolve().parents[2] / "mods/exile-wilderness/src/main/resources/assets/exile_wilderness"


def note(length, f0, f1, loud=1.0, vibrato=0.0, rate=30.0, rough=0.0, rng=None):
    n = int(length * RATE)
    t = np.arange(n) / RATE
    f = f0 + (f1 - f0) * t / length + vibrato * np.sin(2 * np.pi * rate * t)
    phase = 2 * np.pi * np.cumsum(f) / RATE
    s = np.sin(phase) + 0.18 * np.sin(2 * phase)
    if rough:
        s *= 1 - rough + rough * np.sign(np.sin(2 * np.pi * rate * t))
        s += rough * 0.4 * rng.normal(size=n)
    edge = np.minimum(1, np.minimum(t, length - t) / min(0.012, length / 3))
    return loud * s * edge


def song(total, notes):
    out = np.zeros(int(total * RATE))
    for start, s in notes:
        i = int(start * RATE)
        s = s[:len(out) - i]
        out[i:i + len(s)] += s
    return out


def thrush(rng):  # short phrases, each said twice or three times
    notes, at = [], 0.05
    for _ in range(3):
        phrase = [(rng.uniform(2200, 3800), rng.uniform(2200, 3800), rng.uniform(.08, .16)) for _ in range(2)]
        for _ in range(rng.integers(2, 4)):
            for a, b, length in phrase:
                notes.append((at, note(length, a, b, vibrato=60)))
                at += length + .03
            at += .07
        at += .18
    return song(at + .1, notes)


def wren(rng):  # a long fast trill, loud for its size
    notes, at = [], 0.04
    for block in range(4):
        hz, n = rng.uniform(4200, 6000), int(rng.integers(7, 16))
        for _ in range(n):
            notes.append((at, note(.035, hz, hz - 900, .8)))
            at += .052 if block % 2 else .07
        at += .05
    return song(at + .1, notes)


def finch(rng):  # a falling run and a flourish
    notes, at, hz = [], 0.04, rng.uniform(4300, 4800)
    for i in range(11):
        notes.append((at, note(.07, hz, hz - 300, .5 + .05 * i)))
        at += .1 - .003 * i
        hz -= 150
    notes += [(at, note(.12, 2600, 3900)), (at + .13, note(.2, 4200, 2700, 1.0))]
    return song(at + .5, notes)


def woodpecker(rng):  # a drum on dead wood
    out = np.zeros(int(.95 * RATE))
    for k in range(13):
        n = int(.04 * RATE)
        t = np.arange(n) / RATE
        hit = (np.sin(2 * np.pi * rng.uniform(680, 740) * t) + .5 * rng.normal(size=n)) * np.exp(-t * 150)
        i = int((.02 + k * (.058 - .0008 * k)) * RATE)
        out[i:i + n] += hit * (1 - .04 * k)
    return out


def kingfisher(rng):  # thin high whistles
    return song(.8, [(.05 + .2 * k, note(.13, 5600 + 200 * k, 5200, .8)) for k in range(3)])


def heron(rng):  # a harsh frank
    return song(.7, [(.05, note(.5, 420, 300, rough=.55, rate=85, rng=rng))])


def crane(rng):  # two bugled rolls
    return song(1.5, [(.05, note(.5, 720, 880, vibrato=30, rate=24, rough=.25, rng=rng)),
                      (.65, note(.65, 900, 760, vibrato=40, rate=22, rough=.25, rng=rng))])


def quail(rng):  # wet my lips
    return song(.9, [(.05, note(.07, 1900, 2100)), (.27, note(.06, 2000, 2200)), (.38, note(.1, 2300, 2000))])


def cricket(rng):  # one chirp: three pulses of one clear pitch
    hz = 4500 + rng.uniform(-60, 60)
    return song(.14, [(.008 + .032 * k, note(.024, hz, hz - 60, .8)) for k in range(3)])


def cicada(rng):  # a buzz that swells and dies
    s = note(2.4, 5200, 5000, rough=.5, rate=190, rng=rng)
    return s * np.sin(np.pi * np.arange(len(s)) / len(s))


def grasshopper(rng):  # six dry rasps
    return song(.75, [(.02 + .11 * k, note(.07, 6800, 6500, .4, rough=.8, rate=140, rng=rng)) for k in range(6)])


def tree_frog(rng):  # two quick barks
    return song(.42, [(.02 + .18 * k, note(.12, 1150, 1500, rough=.35, rate=95, rng=rng)) for k in range(2)])


def driftlark(rng):  # a long climbing run of quick liquid notes, sung on the wing
    notes, at = [], 0.04
    for k in range(int(rng.integers(14, 20))):
        hz = 3000 + 90 * k + rng.uniform(-150, 150)
        length = rng.uniform(.045, .075)
        notes.append((at, note(length, hz, hz + rng.uniform(200, 500), .8, vibrato=40)))
        at += length + rng.uniform(.015, .04)
    return song(at + .08, notes)


def gale_swift(rng):  # a thin screaming trill, falling
    return song(.75, [(.04, note(.6, 6400, 5200, .8, vibrato=260, rate=38, rough=.2, rng=rng))])


VOICES = {"thrush": thrush, "wren": wren, "finch": finch, "woodpecker": woodpecker, "kingfisher": kingfisher,
          "heron": heron, "crane": crane, "quail": quail, "cricket": cricket, "cicada": cicada,
          "grasshopper": grasshopper, "tree_frog": tree_frog,
          # The Welkin's two birds (docs/sky-life.md). New voices go at the end: a voice's seed is its place here.
          "driftlark": driftlark, "gale_swift": gale_swift}


def write(path, s):
    s = s / np.abs(s).max() * .7
    path.parent.mkdir(parents=True, exist_ok=True)
    sf.write(path, s.astype("float32"), RATE, format="OGG", subtype="VORBIS")


def main():
    table = {}
    for i, (name, voice) in enumerate(VOICES.items()):
        takes = 1 if name in ("heron", "quail", "kingfisher", "gale_swift") else 2
        for n in range(1, takes + 1):
            write(RES / f"sounds/entity/{name}/call_{n}.ogg", voice(np.random.default_rng(1777 + 10 * i + n)))
        table[f"entity.{name}.call"] = {"subtitle": f"subtitles.exile_wilderness.entity.{name}.call",
                                        "sounds": [f"exile_wilderness:entity/{name}/call_{n}" for n in range(1, takes + 1)]}
    (RES / "sounds.json").write_text(json.dumps(table, indent=2) + "\n")


if __name__ == "__main__":
    main()
