#!/usr/bin/env python3
"""Generates the cryopod's wake-cycle sounds procedurally (Exile Frontier).

    python3 tools/sounds/cryopod_sounds.py

Needs numpy and ffmpeg (with libvorbis). Writes mono 44.1 kHz Ogg Vorbis files to
mods/exile-frontier/src/main/resources/assets/exile_frontier/sounds/block/cryopod/:
hiss_1/2 (pressure release), vent_1/2 (cold air with a low hum) and unseal_1/2 (a mechanical clunk and the
door sliding). Each sound has two seeded variants so repeats don't sound identical. Re-running gives the same
samples (fixed seeds).
"""
import os
import subprocess
import tempfile
import wave

import numpy as np

RATE = 44100
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "mods/exile-frontier/src/main/resources/assets/exile_frontier/sounds/block/cryopod")


def t_axis(seconds):
    return np.arange(int(seconds * RATE)) / RATE


def band(signal, lo, hi, soft=0.15):
    """Band-limits a signal in the frequency domain with soft (linear) edges."""
    spec = np.fft.rfft(signal)
    f = np.fft.rfftfreq(len(signal), 1 / RATE)
    gain = np.ones_like(f)
    if lo > 0:
        w = lo * soft + 1
        gain *= np.clip((f - (lo - w)) / (2 * w), 0, 1)
    if hi < RATE / 2:
        w = hi * soft + 1
        gain *= np.clip(((hi + w) - f) / (2 * w), 0, 1)
    return np.fft.irfft(spec * gain, len(signal))


def env(t, attack, decay_tau, length=None):
    a = np.clip(t / max(attack, 1e-4), 0, 1)
    d = np.exp(-np.maximum(t - attack, 0) / decay_tau)
    e = a * d
    if length is not None:
        e *= np.clip((length - t) / 0.03, 0, 1)
    return e


def smooth_noise(rng, n, rate_hz):
    """Slow random wobble in about [-1, 1], for flutter and friction."""
    k = max(2, int(n / RATE * rate_hz) + 2)
    pts = rng.uniform(-1, 1, k)
    return np.interp(np.linspace(0, k - 1, n), np.arange(k), pts)


def hiss(seed):
    """Pressure letting go: a pop, then bright noise that dies away over about a second."""
    rng = np.random.default_rng(seed)
    t = t_axis(1.1)
    noise = rng.standard_normal(len(t))
    bright = band(noise, 2500, 9000)
    body = band(noise, 700, 2500) * 0.35
    s = (bright + body) * env(t, 0.008, 0.32, 1.1)
    s *= 1 + 0.15 * smooth_noise(rng, len(t), 30)
    pop = band(rng.standard_normal(len(t)), 60, 400) * env(t, 0.002, 0.03) * 1.6
    return s + pop


def vent(seed):
    """Cold air pushed out of the seams, fluttering, over a low machine hum."""
    rng = np.random.default_rng(seed)
    length = 2.4
    t = t_axis(length)
    noise = rng.standard_normal(len(t))
    air = band(noise, 250, 2600) + band(noise, 2600, 6000) * 0.25
    flutter = 1 + 0.35 * smooth_noise(rng, len(t), 7)
    shape = np.clip(t / 0.25, 0, 1) * np.clip((length - t) / 0.9, 0, 1)
    air *= flutter * shape
    detune = 1 + 0.004 * smooth_noise(rng, len(t), 2)
    phase = 2 * np.pi * np.cumsum(55.0 * detune) / RATE
    hum = (np.sin(phase) + 0.5 * np.sin(1.5 * phase + 0.3) + 0.25 * np.sin(2 * phase)) * shape
    return air / np.max(np.abs(air)) * 0.8 + hum * 0.35


def unseal(seed):
    """The door: a heavy clunk with a metal ring, the slide, and a soft stop."""
    rng = np.random.default_rng(seed)
    length = 1.5
    t = t_axis(length)
    f = 75 * np.exp(-t / 0.08) + 42
    thump = np.sin(2 * np.pi * np.cumsum(f) / RATE) * env(t, 0.003, 0.12)
    knock = band(rng.standard_normal(len(t)), 80, 900) * env(t, 0.001, 0.025) * 0.8
    ring = sum(a * np.sin(2 * np.pi * fr * t + rng.uniform(0, 6.28)) * env(t, 0.002, tau)
               for fr, a, tau in ((415, 0.25, 0.30), (1127, 0.15, 0.18), (1873, 0.08, 0.10), (2650, 0.04, 0.07)))
    clunk = thump * 1.2 + knock + ring
    start, stop = 0.18, 1.12
    slide_t = np.clip((t - start) / (stop - start), 0, 1)
    slide_env = np.sin(np.pi * slide_t) ** 0.8 * ((t > start) & (t < stop))
    friction = 1 + 0.5 * smooth_noise(rng, len(t), 25)
    slide = band(rng.standard_normal(len(t)), 300, 1600) * slide_env * friction * 0.45
    slide += np.sin(2 * np.pi * np.cumsum(90 + 40 * slide_t) / RATE) * slide_env * 0.12
    tail_t = np.maximum(t - stop, 0)
    stopper = (np.sin(2 * np.pi * 60 * tail_t) * env(tail_t, 0.002, 0.06) * 0.6
               + band(rng.standard_normal(len(t)), 100, 700) * env(tail_t, 0.001, 0.02) * 0.4) * (t >= stop)
    return clunk + slide + stopper


def write_ogg(samples, name):
    samples = samples - np.mean(samples)
    samples = samples / np.max(np.abs(samples)) * 0.85
    fade = min(len(samples), int(0.01 * RATE))
    samples[-fade:] *= np.linspace(1, 0, fade)
    pcm = (samples * 32767).astype(np.int16)
    os.makedirs(OUT, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        wav = os.path.join(tmp, name + ".wav")
        with wave.open(wav, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes(pcm.tobytes())
        out = os.path.join(OUT, name + ".ogg")
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-ac", "1", "-ar", str(RATE),
                        "-c:a", "libvorbis", "-q:a", "4", "-map_metadata", "-1", out], check=True)
        print(out, os.path.getsize(out), "bytes")


if __name__ == "__main__":
    for i, seed in enumerate((2027, 1127), start=1):
        write_ogg(hiss(seed), f"hiss_{i}")
        write_ogg(vent(seed + 1), f"vent_{i}")
        write_ogg(unseal(seed + 2), f"unseal_{i}")
