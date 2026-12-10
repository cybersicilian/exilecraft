#!/usr/bin/env python3
"""The Echoes' clips and what they throw off (docs/bosses/21-echoes.md § Animations), one choreography and effects
file per model beside this file (``<model>.choreo.json``, ``<model>.effects.json``; bosses.py bakes each on its own
model). Run after ``echoes_rig.py``:

    python3 tools/textures/boss_drafts/echoes_clips.py

The Java side (``boss/echoes/EchoesRig.Echo``) lists each Echo's clips in event order. Every Echo has ``idle``, ``rise``
(its summon: it climbs out of its shard) and ``death`` (set in the sky: the shell drifts off, the core rises). Signs,
in the model files' axes: the Fall's left shell opens by ``+y`` (the right by ``-y``), its tail lifts by ``+x``; the
Voice's arms come forward by ``-x``.
"""
from __future__ import annotations

import math
from functools import partial
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
sys.path.insert(0, HERE)
from geo_rig import blip, ramp, sampled, settled, turn, write  # noqa: E402
import finisher_chain as fin  # noqa: E402  (boss_drafts/finisher_chain.py)

STEP = 0.05
TAIL = 6
OWN = "exile_frontier:echoes/"
STARFIRE, SHARD, MOTE, RING, SPARK = (OWN + n for n in ("starfire", "shell_shard", "echo_mote", "voice_ring",
                                                        "note_spark"))
CHIME = "minecraft:block.amethyst_block.chime"


def wave(t: float, period: float, ph: float = 0.0) -> float:
    return math.sin(2 * math.pi * (t / period) + ph)


def s(length: float, fn, loop=False, rest=None, into: float = 0.25, out: float = 0.35, **extra) -> dict:
    """A clip sampled every STEP. An action clip (not a loop) eases out of its Echo's idle (``rest``, the idle's pose
    function) and back into it, or only out of it when it holds (``"hold"``) or hands on (``out=0``); a clip chained
    from a held one starts where that one stopped (``into=0``)."""
    if loop is not True and rest is not None:
        fn = settled(fn, rest(0.0), length, into, 0.0 if loop == "hold" else out)
    return sampled(length, STEP, fn, loop, **extra)


def set_in_sky(core: str, shells: list[str]):
    """The shared death: the shell plates drift off and fade, the core climbs and keeps climbing."""
    def pose(t: float) -> dict:
        out = {core: turn(move=[0, 120.0 * ramp(t, 1.0, 5.0) ** 1.5, 0], y=90.0 * t,
                          scale=1.0 - 0.5 * ramp(t, 3.0, 5.0))}
        for i, b in enumerate(shells):
            a = 2 * math.pi * i / max(1, len(shells))
            d = 20.0 * ramp(t, 0.3 + 0.1 * i, 3.0)
            out[b] = turn(move=[d * math.cos(a), -4.0 * ramp(t, 0.3, 3.0), d * math.sin(a)], x=25.0 * ramp(t, 0.3, 3.0),
                          scale=max(0.01, 1 - ramp(t, 2.2, 3.4)))
        return out
    return pose


def rise(core: str, lift: float = 48.0):
    def pose(t: float) -> dict:
        return {"root": turn(move=[0, -lift * (1 - ramp(t, 0.2, 3.2)) + 2.0 * blip(t, 3.4, 0.15), 0]),
                core: turn(scale=0.3 + 0.7 * ramp(t, 0.0, 2.0) + 0.15 * blip(t, 3.6, 0.2))}
    return pose


# ---- the Remembered Fall ----

FALL_SHELLS = ["fall_shell_top", "fall_shell_bottom", "fall_shell_left", "fall_shell_right"]


def tail(t: float, amp: float = 8.0, lift: float = 0.0, side: float = 0.0) -> dict:
    return {f"fall_tail_{i}": turn(x=lift / TAIL + amp * wave(t, 1.5, -0.7 * i), y=side / TAIL) for i in range(TAIL)}


def plates(open_: float = 0.0, breathe: float = 0.0) -> dict:
    return {"fall_shell_top": turn(move=[0, breathe, 0]), "fall_shell_bottom": turn(move=[0, -breathe, 0]),
            "fall_shell_left": turn(y=open_), "fall_shell_right": turn(y=-open_)}


def fall_idle(t: float) -> dict:
    out = {**plates(0, 2.0 * max(0.0, wave(t, 3.0))), **tail(t)}
    for n in range(4):
        out[f"fall_ray_{n}"] = turn(z=120.0 * t)
    return out


def dive_rise(t: float) -> dict:
    u = ramp(t, 0.0, 1.0)
    return {**plates(-3 * u), **tail(t, 8 * (1 - u), 60 * u), "root": turn(x=-40 * u, move=[0, 16 * u, 0])}


def dive(t: float) -> dict:
    land = ramp(t, 0.3, 0.52)
    splay = 20.0 * blip(t, 0.6, 0.2) + 12.0 * ramp(t, 0.8, 1.2) * (1 - ramp(t, 1.8, 2.0))
    return {**plates(splay), **tail(t, 2.0 + 6 * land, 60 * (1 - land)),
            "root": turn(x=-40 + 40 * land, move=[0, 16 * (1 - land) - 2.0 * blip(t, 0.55, 0.06), 0])}


def tail_coil(t: float) -> dict:
    return {**plates(), **tail(t, 2.0, 0, 90.0 * ramp(t, 0.0, 1.0))}


def tail_spin(t: float) -> dict:
    """From the coil (the tail wound 90 degrees round, tail_coil's end): a whole turn, fastest as the tail passes at
    0.55 s, unwinding the coil as it goes, and a little sway as it stops."""
    spin = ramp(t, 0.15, 1.0)
    return {**plates(), **tail(t, 1.0, 0, 90.0 * (1 - spin) - 15.0 * blip(t, 1.0, 0.12)), "root": turn(y=360.0 * spin)}


def shell_open(t: float) -> dict:
    o = 40.0 * ramp(t, 0.0, 0.5) * (1 - ramp(t, 0.72, 1.0))
    return {**plates(o), **tail(t), "fall_core": turn(scale=1.0 + 0.15 * blip(t, 0.6, 0.15))}


def fall_stagger(t: float) -> dict:
    """Hurt: a plate cracks off; the cage lurches back from the blow, the shell flinching open, the tail whipping."""
    hit = ramp(t, 0.0, 0.12) * (1 - ramp(t, 0.25, 0.8))
    return {**plates(14 * hit), **tail(t, 8.0 + 6.0 * hit, -20 * hit),
            "root": turn(x=-14 * hit, z=6 * hit, move=[0, 3 * hit, 0]), "fall_core": turn(scale=1.0 + 0.15 * hit)}


def trail(t: float) -> dict:  # a 3 s loop: two of the tail's 1.5 s waves
    return {**plates(), **tail(t, 4.0), "root": turn(x=15.0)}


def fly(t: float) -> dict:
    """Its way of moving (a 3 s loop): nose down 10 degrees into the flight, the tail streaming out behind on two of its
    1.5 s waves, the cage banking a little side to side, the shell plates trimmed shut."""
    return {**plates(0, 0.5 * max(0.0, wave(t, 3.0))), **tail(t, 3.0),
            "root": turn(x=10.0, z=3.0 * math.sin(2 * math.pi * t / 3.0))}


def wedge_slam(t: float) -> dict:
    up = ramp(t, 0.0, 0.9) * (1 - ramp(t, 0.96, 1.1))
    return {**plates(10 * blip(t, 1.1, 0.15)), **tail(t, 2.0, -50 * ramp(t, 0.0, 0.9)),
            "root": turn(move=[0, 4.0 * up - 2.0 * blip(t, 1.08, 0.05), 0], x=-10 * up)}


def fall_climb(t: float) -> dict:
    return {**plates(), **tail(t, 3.0, -60 * ramp(t, 0.0, 1.0)), "root": turn(move=[0, 128.0 * ramp(t, 0.0, 3.0), 0])}


def fall(t: float) -> dict:
    drop = ramp(t, 0.0, 4.6) ** 2
    land = blip(t, 4.7, 0.2)
    return {**plates(25 * abs(wave(t, 1.0)) * (1 - ramp(t, 4.5, 4.6)) + 20 * land), **tail(t, 6.0),
            "root": turn(x=720.0 * ramp(t, 0.0, 4.5), move=[0, 128.0 * (1 - drop) - 2.0 * land, 0])}


def crater_dive(t: float) -> dict:
    up = ramp(t, 0.0, 1.5)
    down = ramp(t, 1.5, 2.3) ** 2
    land = blip(t, 2.35, 0.15)
    return {**plates(20 * ramp(t, 2.3, 2.4) * (1 - ramp(t, 2.0 + 0.9, 2.5 + 0.9))), **tail(t, 3.0, -60 * up * (1 - down)),
            "root": turn(x=360.0 * ramp(t, 1.5, 2.3), move=[0, 128.0 * up * (1 - down) - 2 * land, 0])}


# ---- the Broken Chord ----

CHORD_PLATES = ["chord_plate_n", "chord_plate_s", "chord_plate_e", "chord_plate_w", "chord_plate_up",
                "chord_plate_down"]
OUT = {"chord_plate_n": (0, 0, -1), "chord_plate_s": (0, 0, 1), "chord_plate_e": (1, 0, 0), "chord_plate_w": (-1, 0, 0),
       "chord_plate_up": (0, 1, 0), "chord_plate_down": (0, -1, 0)}


def chord_plates(d: float) -> dict:
    return {p: turn(move=[c * d for c in OUT[p]]) for p in CHORD_PLATES}


CHORD_IDLE = 10.0  # one slow turn of the heart a loop, so it has no seam


def chord_idle(t: float) -> dict:
    return {**chord_plates(0.5 + 0.5 * wave(t, 2.0)),
            "chord_heart": turn(y=360.0 * t / CHORD_IDLE, move=[0, wave(t, 2.0), 0])}


def drift(t: float) -> dict:
    """Its way of moving (one slow turn of the heart, as the idle, so the two blend): the cube leans 8 degrees into its
    drift and its plates trail half a pixel looser on the back, humming as they go."""
    return {**chord_plates(1.0 + 0.5 * wave(t, 2.0)),
            "chord_heart": turn(y=360.0 * t / CHORD_IDLE, x=8.0, move=[0, wave(t, 2.0), 0])}


def call(t: float) -> dict:
    return {**chord_plates(3.0 * ramp(t, 0.0, 0.3) * (1 - ramp(t, 0.7, 1.0))),
            "chord_heart": turn(scale=1.0 + 0.1 * blip(t, 0.4, 0.12))}


def arpeggio(t: float) -> dict:
    return {**chord_plates(1.5), "chord_heart": turn(move=[0, 6.0 * ramp(t, 0.0, 1.2), 0], y=90.0 * ramp(t, 0.0, 2.4))}


def chord_sweep(t: float) -> dict:
    return {**chord_plates(2.0), "chord_heart": turn(y=1080.0 * ramp(t, 0.0, 6.0), move=[0, 4.0 * ramp(t, 0.0, 1.5) * (1 - ramp(t, 5.0, 6.0)), 0])}


def stagger(t: float) -> dict:
    return {**chord_plates(6.0 * ramp(t, 0.0, 0.4)),
            "chord_heart": turn(move=[0, -16.0 * ramp(t, 0.1, 0.5) + 2 * blip(t, 0.55, 0.08), 0], x=8 * ramp(t, 0.1, 0.5),
                                scale=1.0 - 0.15 * ramp(t, 0.0, 0.5))}


def hold_the_chord(t: float) -> dict:
    return {**chord_plates(6.0 * ramp(t, 0.0, 1.0)),
            "chord_heart": turn(move=[0, 96.0 * ramp(t, 0.0, 2.5) + 2 * wave(t, 2.0), 0], y=30.0 * t,
                                scale=1.0 + 0.05 * wave(t, 1.0))}


def note_spin(t: float) -> dict:
    return {"note_shaft": turn(y=180.0 * t, move=[0, 1.5 * wave(t, 2.0), 0]), "note_pip": turn(scale=1.0 + 0.1 * wave(t, 0.5))}


def note_strike(t: float) -> dict:
    return {"note_shaft": turn(x=-30.0 * ramp(t, 0.0, 0.32) + 30.0 * ramp(t, 0.32, 0.5), y=360.0 * ramp(t, 0.0, 0.85)),
            "note_pip": turn(scale=1.0 + 0.6 * blip(t, 0.45, 0.1))}


# ---- the First Voice ----

def arms(l_x: float = 0.0, r_x: float = 0.0, l_z: float = 0.0, r_z: float = 0.0) -> dict:
    return {"voice_left_arm": turn(x=l_x, z=l_z), "voice_right_arm": turn(x=r_x, z=r_z)}


def rods(t: float, swing: float = 3.0, back: float = 0.0) -> dict:
    return {f"voice_rod_{i}": turn(x=back + swing * wave(t, 3.0, 0.6 * i)) for i in range(6)}


VOICE_IDLE = 12.0  # one turn of the head a loop, four breaths


def voice_idle(t: float) -> dict:
    return {**rods(t), **arms(2 * wave(t, 3.0), 2 * wave(t, 3.0, 1.0)), "voice_head": turn(y=360.0 * t / VOICE_IDLE),
            "root": turn(move=[0, 2.0 * wave(t, 3.0), 0])}


def voice_stagger(t: float) -> dict:
    """Hurt: a plate cracks; the robe reels back, the arms thrown out, the star of its head dimming and flaring."""
    hit = ramp(t, 0.0, 0.12) * (1 - ramp(t, 0.25, 0.8))
    return {**rods(t, 3.0, -25 * hit), **arms(30 * hit, 30 * hit, 35 * hit, -35 * hit),
            "voice_body": turn(x=-12 * hit), "voice_head": turn(scale=1.0 - 0.2 * hit + 0.3 * blip(t, 0.5, 0.1))}


def voice(t: float) -> dict:
    return {**rods(t), "voice_head": turn(scale=1.0 + 0.3 * blip(t, 0.08, 0.08))}


def clap(t: float) -> dict:
    back_ = ramp(t, 0.0, 0.9) * (1 - ramp(t, 0.86, 1.08))
    shut = ramp(t, 0.86, 1.08) * (1 - ramp(t, 1.3, 1.8))
    # The hands meet before the chest, clear of the mantle (closer, they would press into its trim).
    return {**rods(t), **arms(50 * back_ - 66 * shut, 50 * back_ - 66 * shut, 30 * shut, -30 * shut)}


def rod_fling(t: float) -> dict:
    return {**rods(t, 0, 50 * ramp(t, 0.0, 0.45) - 110 * ramp(t, 0.42, 0.64) + 60 * ramp(t, 0.7, 1.0)), "voice_body": turn(x=-6 * blip(t, 0.55, 0.1))}


def sing_line(t: float) -> dict:
    up = ramp(t, 0.0, 1.0) * (1 - ramp(t, 1.5, 1.75))
    return {**rods(t), **arms(0, -80 * up, 0, 30 * up), "voice_head": turn(scale=1.0 + 0.2 * blip(t, 1.25, 0.1))}


def fold(t: float) -> dict:
    u = ramp(t, 0.0, 1.0)
    return {**rods(t, 1.0, 20 * u), **arms(-40 * u, -40 * u, 30 * u, -30 * u),
            "root": turn(move=[0, -20 * u, 0], scale=[1.0 - 0.6 * u, 1.0 + 0.2 * u, 1.0 - 0.6 * u])}


def glide(t: float) -> dict:
    return {**rods(t, 2.0, 25.0), **arms(30, 30), "root": turn(x=-20.0, move=[0, 2 * wave(t, 1.5), 0])}


VOICE_SHELLS = ["voice_left_plate", "voice_right_plate", "voice_hem_front_0", "voice_hem_front_1", "voice_hem_front_2",
                "voice_hem_back_0", "voice_hem_back_1", "voice_hem_back_2"]


def clips() -> dict[str, dict]:
    fell = partial(s, rest=fall_idle)
    chord = partial(s, rest=chord_idle)
    note = partial(s, rest=note_spin)
    voice_ = partial(s, rest=voice_idle)
    return {
        "remembered_fall": {
            "idle": fell(3.0, fall_idle, True), "rise": fell(4.0, rise("fall_core"), into=0.0),
            "dive_rise": fell(1.0, dive_rise, out=0.0,
                              marks=[{"t": 1.0, "note": "it dives (the ghost landed here 60 ticks ago)"}]),
            "dive": fell(2.0, dive, into=0.0, marks=[{"t": 0.5, "note": "it lands"}]),
            "tail_coil": fell(1.0, tail_coil, out=0.0),
            "tail_spin": fell(1.3, tail_spin, into=0.0, marks=[{"t": 0.58, "note": "the tail passes"}]),
            "shell_open": fell(1.25, shell_open, marks=[{"t": 0.6, "note": "the core is open for 10 ticks"}]),
            "trail": fell(3.0, trail, True), "fly": fell(3.0, fly, True), "stagger": fell(1.0, fall_stagger, into=0.08),
            "wedge_slam": fell(1.5, wedge_slam, marks=[{"t": 1.08, "note": "the slam"}]),
            "fall_climb": fell(3.0, fall_climb, "hold"),
            "fall": fell(5.0, fall, into=0.0, marks=[{"t": 4.7, "note": "it lands"}]),
            "crater_dive": fell(2.5, crater_dive, marks=[{"t": 2.35, "note": "the crater"}]),
            "death": fell(5.0, set_in_sky("fall_core", FALL_SHELLS), "hold"),
        },
        "broken_chord": {
            "idle": chord(CHORD_IDLE, chord_idle, True), "drift": chord(CHORD_IDLE, drift, True), "rise": chord(4.0, rise("chord_heart", 32.0), into=0.0),
            "call": chord(1.0, call, marks=[{"t": 0.4, "note": "a note snaps out of orbit"}]),
            "arpeggio": chord(2.45, arpeggio), "sweep": chord(6.0, chord_sweep), "stagger": chord(2.0, stagger),
            "hold_the_chord": chord(15.0, hold_the_chord, out=2.0,
                                    marks=[{"t": 15.0, "note": "the chord holds or breaks"}]),
            "death": chord(5.0, set_in_sky("chord_heart", CHORD_PLATES), "hold"),
        },
        "chord_note": {"idle": note(2.0, note_spin, True), "strike": note(1.0, note_strike)},
        "first_voice": {
            "idle": voice_(VOICE_IDLE, voice_idle, True), "rise": voice_(4.0, rise("voice_head"), into=0.0),
            "voice": voice_(0.6, voice, into=0.1, out=0.2),
            "clap": voice_(1.6, clap, marks=[{"t": 1.0, "note": "the clap"}]),
            "rod_fling": voice_(1.3, rod_fling, marks=[{"t": 0.55, "note": "the rods fly"}]),
            "sing_line": voice_(1.9, sing_line, marks=[{"t": 1.25, "note": "the line sounds"}]),
            "fold": voice_(1.0, fold, "hold"), "glide": voice_(3.0, glide, True),
            "stagger": voice_(1.0, voice_stagger, into=0.08),
            "death": voice_(5.0, set_in_sky("voice_head", VOICE_SHELLS), "hold"),
        },
    }


# ---- effects ----

def sound(t, sid: str, volume: float = 1.0, pitch: float = 1.0, note: str | None = None) -> dict:
    out = {"t": t, "sound": sid, "volume": volume, "pitch": pitch}
    if note:
        out["note"] = note
    return out


def fx(t, particle: str, src: str, **kw) -> dict:
    return {"t": t, "particle": particle, "from": src, **kw}


def effects() -> dict[str, dict]:
    death = [sound(0.0, "minecraft:block.beacon.deactivate", 3.0, 0.6, "it lets go"),
             fx([0.3, 3.0], SHARD, "shell", every=0.3, count=2, speed=0.05),
             fx([1.0, 5.0], STARFIRE, "core", every=0.2, count=2, speed=0.03, up=0.05),
             sound(4.0, CHIME, 3.0, 2.0, "a fixed star")]
    rise_ = [sound(0.2, "minecraft:block.respawn_anchor.charge", 3.0, 0.6, "it climbs out of its shard"),
             fx([0.2, 3.2], SHARD, "shell", every=0.3, count=2, speed=0.08, up=0.1),
             fx(3.4, RING, "core", ground=1, ring=1.0, count=16, speed=0.25)]
    return {
        "remembered_fall": {
            "points": {"core": {"fall_core": [0, 0, 0]}, "shell": {b: [0, 0, 0] for b in FALL_SHELLS},
                       "tail": {f"fall_tail_{i}": [0, 0, 12] for i in range(TAIL)}},
            "clips": {"idle": [fx([0.0, 3.0], STARFIRE, "tail", every=0.25, count=1, speed=0.02, up=0.02)],
                      "fly": [fx([0.0, 3.0], STARFIRE, "tail", every=0.1, count=1, speed=0.04, up=0.0)],
                      "rise": rise_, "death": death,
                      "dive_rise": [sound(0.0, "minecraft:entity.phantom.flap", 2.5, 0.5, "it rears up")],
                      "dive": [sound(0.5, "minecraft:entity.generic.explode", 2.5, 0.8, "it lands"),
                               fx(0.5, SHARD, "core", ground=1, ring=2.0, count=24, speed=0.25, up=0.15)],
                      "tail_spin": [sound(0.45, "minecraft:entity.player.attack.sweep", 2.5, 0.5),
                                    fx([0.3, 0.8], STARFIRE, "tail", every=0.05, count=1, speed=0.1)],
                      "stagger": [sound(0.0, "minecraft:block.amethyst_cluster.break", 2.5, 0.6, "it reels"),
                                  fx(0.05, STARFIRE, "core", count=8, speed=0.12)],
                      "shell_open": [sound(0.0, "minecraft:block.iron_trapdoor.open", 2.0, 0.6),
                                     fx(0.6, STARFIRE, "core", count=12, speed=0.15)],
                      "wedge_slam": [sound(1.08, "minecraft:block.anvil.land", 2.5, 0.5),
                                     fx(1.08, SHARD, "core", ground=1, ring=1.5, count=20, speed=0.2, up=0.1)],
                      "fall": [sound(0.0, "minecraft:entity.phantom.swoop", 3.0, 0.4, "it tumbles"),
                               sound(4.7, "minecraft:entity.generic.explode", 3.0, 0.6),
                               fx(4.7, SHARD, "core", ground=1, ring=3.0, count=40, speed=0.3, up=0.2)],
                      "crater_dive": [sound(2.35, "minecraft:entity.generic.explode", 3.0, 0.5),
                                      fx(2.35, STARFIRE, "core", ground=1, ring=4.0, count=48, speed=0.3, up=0.15)]}},
        "broken_chord": {
            "points": {"core": {"chord_heart": [0, 0, 0]}, "shell": {b: [0, 0, 0] for b in CHORD_PLATES}},
            "clips": {"idle": [fx([0.0, 2.0], MOTE, "core", every=0.5, count=1, speed=0.02)], "rise": rise_,
                      "death": death,
                      "call": [sound(0.0, CHIME, 2.0, 1.2, "a seam flares"), fx(0.4, SPARK, "core", count=8, speed=0.15)],
                      "stagger": [sound(0.0, "minecraft:block.amethyst_cluster.break", 2.5, 0.5, "it drops"),
                                  fx(0.5, SHARD, "core", ground=1, ring=1.0, count=16, speed=0.15)],
                      "hold_the_chord": [sound(0.0, "minecraft:block.beacon.power_select", 3.0, 0.8, "the chord held"),
                                         fx([1.0, 15.0], MOTE, "core", every=0.5, count=2, speed=0.05)]}},
        "chord_note": {
            "points": {"pip": {"note_pip": [0, 0, 0]}},
            "clips": {"strike": [sound(0.45, CHIME, 2.5, 1.5, "the note strikes"), fx(0.45, SPARK, "pip", count=10, speed=0.2)]}},
        "first_voice": {
            "points": {"core": {"voice_head": [0, 0, 0]}, "shell": {b: [0, 0, 0] for b in VOICE_SHELLS},
                       "feet": {"root": [0, 0, 0]}, "hands": {"voice_left_plate": [0, 0, 0], "voice_right_plate": [0, 0, 0]}},
            "clips": {"rise": rise_, "death": death,
                      "voice": [sound(0.0, CHIME, 2.0, 0.8, "it speaks"), fx(0.05, RING, "feet", ground=1, ring=1.0,
                                                                            count=20, speed=0.3)],
                      "clap": [sound(1.0, "minecraft:block.bell.use", 3.0, 1.4, "the clap"),
                               fx(1.0, STARFIRE, "hands", count=12, speed=0.2)],
                      "rod_fling": [sound(0.55, "minecraft:block.chain.break", 2.5, 1.2)],
                      "stagger": [sound(0.0, "minecraft:block.amethyst_block.break", 2.5, 1.4, "it reels"),
                                  fx(0.5, STARFIRE, "hands", count=6, speed=0.1)],
                      "sing_line": [sound(1.25, "minecraft:block.amethyst_block.resonate", 2.5, 1.0, "the line")],
                      "fold": [sound(0.0, "minecraft:block.beacon.deactivate", 2.0, 1.5)]}},
    }


# Model px each Echo's lowest point hovers over the floor at rest (slice 2's flight holds it; #3111): its slams, its
# stagger and the Voice's fold come down that far and meet the floor, never under it (anim_audit.py reads "aloft").
ALOFT = {"remembered_fall": 48.0, "broken_chord": 24.0, "first_voice": 24.0}


# Each Echo's finisher as its own four beats (EchoFinishers, #3148): (mark, seize, kill, kill impact, release at,
# labels). Foreseen: seize 10, kill 10; Unison: seize 10, kill 60; Last Word: seize 8, kill 25.
FINISHERS = {
    "remembered_fall": (("dive_rise", 0.0, 0.5), ("dive_rise", 0.5, 1.0), ("dive", 0.0, 2.0), 0.5, 0.3,
                        ("its ghost falls on them", "it lands where the ghost did")),
    "broken_chord": (("call", 0.0, 0.2), ("call", 0.2, 0.7), ("hold_the_chord", 0.0, 3.5), 3.0, 0.4,
                     ("their note joins its own", "the two notes cancel")),
    "first_voice": (("voice", 0.0, 0.2), ("voice", 0.2, 0.6), ("sing_line", 0.0, 1.9), 1.25, 0.3,
                    ("it speaks their name", "the word lands")),
}


def finishers(model: str, clip_set: dict) -> tuple[dict, dict]:
    mark, seize, kill, impact, release, labels = FINISHERS[model]
    stagger = clip_set["stagger"]
    return fin.chain(clip_set, mark=mark, seize=seize, kill=kill, kill_impact=impact,
                     release=fin.at(stagger, release), broken=("stagger", 0.0, min(1.0, stagger["length"])),
                     labels=labels)


def main() -> None:
    files = {}
    windows: dict[str, dict] = {}
    for model, clip_set in clips().items():
        if model in FINISHERS:
            made, windows[model] = finishers(model, clip_set)
            clip_set.update(made)
        files[f"{model}.choreo.json"] = {"_doc": f"The {model.replace('_', ' ')}'s clips as key poses (anim.py), "
                                                 "written by echoes_clips.py.", "model": model, "fps": 20,
                                         "clips": clip_set, **({"aloft": ALOFT[model]} if model in ALOFT else {})}
    for model, eff in effects().items():
        if model in windows:
            eff["clips"] = fin.with_windows(eff["clips"], windows[model])
        files[f"{model}.effects.json"] = {"_doc": f"What each {model.replace('_', ' ')} clip throws off, written by "
                                                  "echoes_clips.py. Its own particles, exile_frontier:echoes/<name>; "
                                                  "vanilla sounds stand in.", **eff}
    write(HERE, files)


if __name__ == "__main__":
    main()
