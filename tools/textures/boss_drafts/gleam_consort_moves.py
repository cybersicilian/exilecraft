#!/usr/bin/env python3
"""The Gleam Consort's clips and effects (docs/bosses/12-gleam-consort.md § Animations; #3025).

    python3 tools/textures/boss_drafts/gleam_consort_moves.py   # writes gleam_consort.choreo.json and .effects.json

Every clip is the plan's ticks over 20 (``ConsortRig`` keys the same beats). It hovers, so no clip is grounded: the
gel's floor stands 1.5 blocks up at rest and the server's leaps carry it. The idle loop is the draft's (a 1 px bob,
the core turning 6 degrees a tick, the top plates breathing); ``glide`` is the same drift leaning into its way.

Signs, from ``geo_preview.rot`` (GeckoLib turns the file's x and z the other way): a side plate hinged at its top
folds its foot in with ``+z`` (``plate_l``; ``-z`` for ``plate_r``), the back plate with ``-x``. A door hinged at its
outer edge swings out with ``-y`` (``door_l``) / ``+y`` (``door_r``). A top plate, pivoted at the veil's centre,
lifts its outer corner with ``(-x, -z)`` for ``plate_ne`` (front left), the signs flipping by quarter. A corner spike
leans out with ``(+x, +z)`` for ``spike_ne``, likewise. Moves are the file's axes: the front is ``-z``.
"""
from __future__ import annotations

import json
import finisher_chain as fin  # noqa: E402  (boss_drafts/finisher_chain.py)
import os

HERE = os.path.dirname(os.path.abspath(__file__))
MODEL = "gleam_consort"
P = "exile_frontier:gleam_consort/"

TOPS = {"plate_ne": (-1, -1), "plate_nw": (-1, 1), "plate_se": (1, -1), "plate_sw": (1, 1)}
"""Each top plate's (x, z) signs that lift its outer corner."""
TOP_OUT = {"plate_ne": (1, -1), "plate_nw": (-1, -1), "plate_se": (1, 1), "plate_sw": (-1, 1)}
"""Each top plate's outward direction in the file's (x, z)."""
SIDES = {"plate_l": ("z", 1, (1, 0)), "plate_r": ("z", -1, (-1, 0)), "plate_back": ("x", -1, (0, 1))}
"""Each hanging side plate: its fold axis, the sign that folds its foot in, and its outward (x, z)."""
DOORS = {"door_l": 1, "door_r": -1}
"""Each door's side: +1 the left (+x). It swings out by -side x degrees about y."""
SPIKES = {"spike_ne": (1, 1), "spike_nw": (1, -1), "spike_se": (-1, 1), "spike_sw": (-1, -1)}
"""Each corner spike's (x, z) signs that lean it out."""
DRIPS = [f"drip_{n}" for n in range(1, 5)]


def s(ticks: float) -> float:
    return round(ticks / 20.0, 4)


def r(x: float = 0.0, y: float = 0.0, z: float = 0.0) -> list[float]:
    return [round(x, 3), round(y, 3), round(z, 3)]


def bone(rot=None, pos=None, scale=None) -> dict:
    out: dict = {}
    if rot is not None:
        out["rotation"] = rot
    if pos is not None:
        out["position"] = pos
    if scale is not None:
        out["scale"] = scale
    return out


def merge(*poses: dict) -> dict:
    out: dict = {}
    for p in poses:
        for name, v in p.items():
            have = out.setdefault(name, {})
            v = v if isinstance(v, dict) else {"rotation": v}
            for k, val in v.items():
                if k in have and k != "scale":
                    have[k] = [round(a + b, 3) for a, b in zip(have[k], val)]
                elif k in have:
                    have[k] = [round(a * b, 3) for a, b in zip(have[k], val)]
                else:
                    have[k] = val
    return out


def key(t: float, pose: dict, ease: str = "in_out") -> dict:
    return {"t": t, "ease": ease, "pose": pose}


# -- pose pieces -----------------------------------------------------------------------------------------------------

def tops(deg: float, lift: float = 0.0, only=None) -> dict:
    """The top plates' outer corners lifted ``deg`` (and the plates raised ``lift`` px)."""
    out = {}
    for name, (sx, sz) in TOPS.items():
        if only and name not in only:
            continue
        out[name] = bone(r(sx * deg, 0, sz * deg), r(0, lift, 0) if lift else None)
    return out


def sides(deg: float, out_px: float = 0.0) -> dict:
    """The hanging side plates folded in by ``deg`` (negative splays them), moved out ``out_px``."""
    pose = {}
    for name, (axis, sign, (ox, oz)) in SIDES.items():
        rot = r(x=sign * deg) if axis == "x" else r(z=sign * deg)
        pose[name] = bone(rot, r(ox * out_px, 0, oz * out_px) if out_px else None)
    return pose


def doors(deg: float, lift: float = 0.0, tilt: float = 0.0) -> dict:
    """Both doors swung out ``deg`` on their hinges, raised ``lift`` px, their feet tipped out ``tilt``."""
    return {name: bone(r(tilt, -side * deg, 0), r(0, lift, 0) if lift else None) for name, side in DOORS.items()}


def spikes(deg: float, rise: float = 0.0) -> dict:
    pose = {name: r(sx * deg, 0, sz * deg) for name, (sx, sz) in SPIKES.items()}
    if rise:
        pose["spikes"] = bone(None, r(0, rise, 0))
    return pose


def body(dy: float = 0.0, dz: float = 0.0, pitch: float = 0.0, squash: float = 1.0) -> dict:
    sq = None if squash == 1.0 else [round(1 + (1 - squash) * 0.5, 3), round(squash, 3), round(1 + (1 - squash) * 0.5, 3)]
    return {"body": bone(r(pitch), r(0, dy, dz), None), **({"gel": bone(scale=sq)} if sq else {})}


def core(dy: float = 0.0, spin: float = 0.0, scale: float = 1.0) -> dict:
    return {"core": bone(r(0, spin, 0), r(0, dy, 0), [scale] * 3 if scale != 1.0 else None)}


def drips(deg: float) -> dict:
    """Drips swung: positive trails them back (the body rising), negative flicks them forward and up."""
    return {d: r(deg * (1 if i % 2 == 0 else 0.8), 0, (6 if i % 2 else -6) * deg / 30) for i, d in enumerate(DRIPS)}


def star(out_px: float, flat: float) -> dict:
    """The Veil: every plate slid out along its arm and turned flat into a star."""
    pose = {}
    for name, (ox, oz) in TOP_OUT.items():
        pose[name] = bone(None, r(ox * out_px * 0.7, 2, oz * out_px * 0.7))
    for name, (axis, sign, (ox, oz)) in SIDES.items():
        rot = r(x=-sign * flat) if axis == "x" else r(z=-sign * flat)
        pose[name] = bone(rot, r(ox * out_px, 0, oz * out_px))
    for name, side in DOORS.items():
        pose[name] = bone(r(flat, 0, 0), r(side * out_px * 0.5, 0, -out_px))
    return pose


# -- clips -----------------------------------------------------------------------------------------------------------

def glide() -> dict:
    """Drifting along: the drift's bob and spin, leaning 4 degrees into its way, drips trailing."""
    n, length = 4, 60
    keys = []
    for i in range(n + 1):
        t = length * i / n
        bob = 1.0 if i % 2 == 0 else -1.0
        keys.append(key(s(t), merge(body(dy=bob, pitch=4), core(spin=90 * i), drips(10 + 4 * bob),
                                    tops(0.0, lift=0.5 if i % 2 else 0.0))))
    return {"length": s(length), "loop": True, "keys": keys}


def summon() -> dict:
    """It rises out of the bed: sunk, plates folded tight and the core dark; the gel swells up through the floor,
    the doors and side plates spring out, the crown rises and the core lights."""
    tight = merge(sides(12), doors(0), tops(-4))
    return {"length": s(60), "loop": "hold", "keys": [
        key(0, merge(body(dy=-30, squash=0.4), core(dy=-8, scale=0.6), tight, spikes(0, rise=-6)), "linear"),
        key(s(30), merge(body(dy=-6, squash=0.8), core(dy=-3, scale=0.8, spin=90), tight, spikes(0, rise=-6)), "out_cubic"),
        key(s(42), merge(body(dy=3, squash=1.12), core(spin=180), sides(-18), doors(12, lift=2), tops(8, 1),
                         spikes(12, rise=4)), "out_back"),
        key(s(52), merge(body(dy=-1, squash=0.96), core(spin=240), sides(-4), doors(2), tops(2), spikes(2, rise=1)), "in_out"),
        key(s(60), merge(body(), core(spin=270)), "in_out")]}


def fan_charge() -> dict:
    """The fan's tell (25 ticks, aim locked at 15): doors and the front top plates lift 4 px and tilt 15 degrees at the
    target, the crown leans in, the body sets back."""
    aim = merge(doors(6, lift=4, tilt=-15), tops(15, lift=4, only=("plate_ne", "plate_nw")), spikes(-8),
                body(dz=1.5, pitch=-3), core(dy=2, spin=60))
    return {"length": s(25), "loop": "hold", "keys": [
        key(0, {}), key(s(15), aim, "out_cubic"),
        key(s(25), merge(aim, body(dz=0.5), core(spin=30)), "in_out")]}


def fan_release() -> dict:
    """The fan flies: the body recoils 2 px back, the front plates slap down."""
    return {"length": s(6), "loop": "hold", "keys": [
        key(0, merge(doors(6, lift=4, tilt=-15), tops(15, lift=4, only=("plate_ne", "plate_nw")), body(dz=1.5))),
        key(s(2), merge(doors(2, lift=1, tilt=-4), tops(3, only=("plate_ne", "plate_nw")), body(dz=3.5, pitch=4)), "out_cubic"),
        key(s(6), {}, "in_out")]}


def rise() -> dict:
    """Up for the plunge (20 ticks): the drips swing down and trail, the side plates fold 20 degrees in."""
    up = merge(drips(-25), sides(20), doors(0, tilt=12), tops(-3), body(squash=1.08), core(dy=-3))
    return {"length": s(20), "loop": "hold", "keys": [
        key(0, {}), key(s(6), merge(body(dy=-3, squash=0.88), drips(10), sides(-6)), "out"),
        key(s(20), up, "out_cubic")]}


def plunge_drop() -> dict:
    """The drop (6 ticks, then held till it lands): the plates lift a last 2 ticks as it tips over the top, fold flat
    and the drips flick up as it falls; past the 6 they shiver, so a late landing never finds it frozen."""
    top = merge(sides(20), doors(0, tilt=12), drips(-25))
    flat = merge(sides(30), doors(0, tilt=25), tops(-6), drips(-70), body(squash=1.15), core(dy=4))
    return {"length": s(12), "loop": "hold", "keys": [
        key(0, top), key(s(2), merge(sides(14), doors(0, tilt=6), tops(4), drips(-15), body(squash=0.96)), "out"),
        key(s(6), flat, "in_cubic"), key(s(9), merge(flat, sides(3), drips(-6)), "in_out"), key(s(12), flat, "in_out")]}


def land() -> dict:
    """It lands (12 ticks): the side plates splay 25 degrees and settle, the body drops 2 px and recovers."""
    return {"length": s(12), "loop": "hold", "keys": [
        key(0, merge(sides(30), doors(0, tilt=25), drips(-70), body(squash=1.15))),
        key(s(2), merge(sides(-25), doors(0, tilt=-20), tops(6), body(dy=-2, squash=0.82), drips(30), core(dy=-4)), "out_cubic"),
        key(s(7), merge(sides(-6), doors(0, tilt=-4), body(dy=0.5, squash=1.04), drips(-8), core(dy=1)), "in_out"),
        key(s(12), {}, "in_out")]}


def swallow_tell() -> dict:
    """The swallow's tell (30 ticks): the doors swing 70 degrees open, the mouth slides 4 px forward, the eyes rise."""
    open_ = merge(doors(70), {"mouth": bone(None, r(0, 0, -4), [1.2, 1.4, 1]), "eyes": bone(None, r(0, 2, 0))},
                  body(dz=-1, pitch=3), core(dy=-2, spin=45))
    return {"length": s(30), "loop": "hold", "keys": [
        key(0, {}), key(s(4), merge(doors(-3), body(dz=1)), "out"),
        key(s(22), open_, "in_out_cubic"), key(s(30), merge(open_, doors(4)), "in_out")]}


def gulp() -> dict:
    """The gulp (10 ticks): the doors slam, the body lurches 3 px forward and swallows."""
    return {"length": s(10), "loop": "hold", "keys": [
        key(0, merge(doors(74), {"mouth": bone(None, r(0, 0, -4), [1.2, 1.4, 1])}, body(dz=-1, pitch=3))),
        key(s(3), merge(doors(-4), body(dz=-3, pitch=6, squash=0.9)), "in_cubic"),
        key(s(6), merge(doors(1), body(dz=-1, squash=1.08), core(dy=-3)), "out"),
        key(s(10), merge(doors(35), body(squash=1.04)), "in_out")]}


def burdened() -> dict:
    """Holding someone (40 ticks, looped): the doors stand 35 degrees open as a cradle, the gel heaves with the
    captive's breath."""
    hold = doors(35)
    return {"length": s(40), "loop": True, "keys": [
        key(0, merge(hold, body(squash=1.04), core(dy=-3))),
        key(s(20), merge(doors(31), body(dy=1, squash=0.97), core(dy=-2, spin=180)), "in_out"),
        key(s(40), merge(hold, body(squash=1.04), core(dy=-3, spin=360)), "in_out")]}  # a whole turn: the loop meets itself


def shatter() -> dict:
    """The veil cracks open (60 ticks): every plate swings 45 to 80 degrees open, the crown droops, the core drops 4 px
    and stutters."""
    wide = merge(tops(45, lift=6), sides(-70), doors(80), spikes(-10), core(dy=-4, scale=0.85),
                 body(dy=-1, squash=0.94))
    return {"length": s(60), "loop": "hold", "keys": [
        key(0, {}), key(s(4), merge(tops(-4), sides(8), body(squash=1.06)), "in"),
        key(s(12), merge(wide, tops(10, lift=2)), "out_back"),
        key(s(24), merge(wide, core(dy=1, scale=1.1)), "in_out"),
        key(s(30), merge(wide, core(dy=-1)), "step"),
        key(s(60), wide, "in_out")]}


def spit() -> dict:
    """It spits out who it held (16 ticks): the doors clench and the body draws in and back (6), then they burst open
    95 degrees, gathering speed, and slam to a stop as it heaves 4 px back (9), and swing to and settle."""
    return {"length": s(16), "loop": "hold", "keys": [
        key(0, merge(doors(35), body(squash=1.04))),
        key(s(6), merge(doors(-4), body(dz=-2, squash=0.86), core(dy=-2)), "in_out"),
        key(s(9), merge(doors(95), body(dz=4, pitch=-6, squash=1.1), {"mouth": bone(None, r(0, 0, -3), [1.3, 1.6, 1])}), "in_quad"),
        key(s(12), merge(doors(60), body(dz=2, pitch=-2)), "in_out"),
        key(s(16), merge(doors(10), body(dz=1)), "in_out")]}


def blink_out() -> dict:
    """Gone (15 ticks): the plates fold tight, the crown ducks, the gel draws in."""
    tight = merge(sides(14), doors(0, tilt=10), tops(-5), spikes(0, rise=-3), body(squash=0.8), core(scale=0.7))
    return {"length": s(15), "loop": "hold", "keys": [key(0, {}), key(s(15), tight, "in_cubic")]}


def blink_in() -> dict:
    """Back (8 ticks): the plates spring out past rest and settle."""
    return {"length": s(8), "loop": "hold", "keys": [
        key(0, merge(sides(14), doors(0, tilt=10), tops(-5), spikes(0, rise=-3), body(squash=0.8), core(scale=0.7))),
        key(s(3), merge(sides(-16), doors(6, tilt=-8), tops(10, lift=2), spikes(14, rise=3), body(squash=1.12), core(scale=1.15)), "out_cubic"),
        key(s(8), {}, "in_out")]}


def lance_charge() -> dict:
    """The lance's tell (35 ticks): the corner spikes swing 30 degrees out, the core rises 6 px toward the top crack,
    the top plates part along it."""
    set_ = merge(spikes(30, rise=3), core(dy=6, spin=180), tops(10, lift=2), body(squash=1.05))
    return {"length": s(35), "loop": "hold", "keys": [
        key(0, {}), key(s(8), merge(core(dy=-2), body(squash=0.95)), "out"),
        key(s(30), set_, "in_out_cubic"), key(s(35), merge(set_, core(dy=1, spin=60)), "in_out")]}


def lance() -> dict:
    """The lance (40 ticks, looped while the server sweeps the yaw): the tell's pose held, the core thrumming."""
    held = merge(spikes(30, rise=3), tops(10, lift=2), body(squash=1.05))
    return {"length": s(40), "loop": True, "keys": [
        key(0, merge(held, core(dy=6))),
        key(s(10), merge(held, core(dy=7, spin=90, scale=1.06)), "in_out"),
        key(s(20), merge(held, core(dy=6, spin=180)), "in_out"),
        key(s(30), merge(held, core(dy=7, spin=270, scale=1.06)), "in_out"),
        key(s(40), merge(held, core(dy=6, spin=360)), "in_out")]}


def veil() -> dict:
    """The Veil (160 ticks): the plates slide out 40 px along their arms and turn flat into a star 9.5 blocks across;
    the crown rises 8 px; it turns slowly, then folds back."""
    open_ = merge(star(40, 90), spikes(-6, rise=8), body(dy=4), core(dy=4))
    keys = [key(0, {}), key(s(8), merge(sides(10), body(squash=0.9)), "in"),
            key(s(28), merge(open_, star(4, 0)), "out_back"), key(s(36), open_, "in_out")]
    for i, t in enumerate(range(56, 140, 20)):
        keys.append(key(s(t), merge(open_, {"veil": r(0, 22 * (i + 1), 0)}, core(spin=60 * (i + 1))), "in_out"))
    keys += [key(s(152), merge(sides(6), body(squash=0.95), {"veil": r(0, 90, 0)}), "in_out_cubic"),
             key(s(160), {"veil": r(0, 90, 0)}, "in_out")]
    return {"length": s(160), "loop": "hold", "keys": keys}


def split() -> dict:
    """Dissonant (100 ticks): the cross crack opens, the left and right halves part 8 px, shuddering; the server then
    puts two halves in its place."""
    def halves(px: float, shake: float = 0.0) -> dict:
        left = bone(r(z=-shake), r(px, 0, 0))
        right = bone(r(z=shake), r(-px, 0, 0))
        return {"plate_l": left, "door_l": left, "plate_ne": left, "plate_se": left, "spike_ne": left, "spike_se": left,
                "plate_r": right, "door_r": right, "plate_nw": right, "plate_sw": right, "spike_nw": right,
                "spike_sw": right, "gel": bone(scale=[1 + px / 60, 1, 1])}
    keys = [key(0, {})]
    for i, t in enumerate(range(10, 70, 10)):
        keys.append(key(s(t), merge(halves(1.2 * (i + 1), 3 if i % 2 else -3), core(scale=1 + 0.04 * i)), "in_out"))
    keys += [key(s(85), merge(halves(8), core(scale=1.3), body(squash=0.92)), "out_cubic"),
             key(s(100), merge(halves(9), core(scale=0.6)), "in")]
    return {"length": s(100), "loop": "hold", "keys": keys}


def digest() -> dict:
    """Digested, the finisher (40 ticks): the swallow's tell at twice its pace, the doors slam at tick 14, then the
    gel heaves twice round its catch and settles closed."""
    open_ = merge(doors(75), {"mouth": bone(None, r(0, 0, -5), [1.3, 1.5, 1])}, body(dz=-2, pitch=4))
    return {"length": s(40), "loop": "hold", "keys": [
        key(0, {}), key(s(10), open_, "out_cubic"),
        key(s(14), merge(doors(-4), body(dz=-3, pitch=7, squash=0.88)), "in_cubic"),
        key(s(20), merge(body(squash=1.12), core(dy=-4, scale=1.15)), "out"),
        key(s(27), merge(body(dy=-1, squash=0.92), core(dy=-2)), "in_out"),
        key(s(34), merge(body(squash=1.08), core(dy=-4, scale=1.1)), "in_out"),
        key(s(40), merge(doors(2), core(dy=-3)), "in_out")]}


def death() -> dict:
    """It falls apart (60 ticks): the plates drop one at a time, the gel sinks to the floor and spreads, the core
    hangs in the air and shrinks dark."""
    order = ["spike_c", "plate_ne", "door_l", "plate_sw", "plate_r", "plate_nw", "door_r", "plate_back", "plate_se",
             "plate_l"]
    fall = {}
    for i, name in enumerate(order):
        spin = 35 if "door" in name or "plate_" in name else 70
        fall[name] = bone(r(spin * 0.6, 0, spin * (1 if i % 2 else -1) * 0.4), r(0, -64, 0))
    keys = [key(0, {}), key(s(6), merge(body(squash=1.08), core(dy=3, scale=1.2)), "out")]
    dropped: dict = {}
    for i, name in enumerate(order):
        dropped = {**dropped, name: fall[name]}
        sink = min(1.0, (i + 1) / len(order))
        keys.append(key(s(8 + 4 * (i + 1)), merge(dropped, {"gel": bone(None, r(0, -24 * sink, 0),
                                                                        [1 + 0.4 * sink, 1 - 0.75 * sink, 1 + 0.4 * sink])},
                                                    core(dy=4, scale=1.1 - 0.3 * sink)), "in_quad"))
    keys.append(key(s(60), merge(dropped, {"gel": bone(None, r(0, -26, 0), [1.45, 0.2, 1.45])}, core(dy=4, scale=0.5),
                                 {"eyes": bone(None, r(0, -30, 0)), "mouth": bone(None, r(0, -20, 0))}), "in_out"))
    return {"length": s(60), "loop": "hold", "keys": keys}


def stagger() -> dict:
    """A plate broken or a heavy blow (16): the body jolts 3 px back and squashes, the plates clap in and spring out,
    the drips swing; it wobbles twice and settles, as a struck jelly does."""
    return {"length": s(16), "loop": "hold", "keys": [
        key(0, {}), key(s(3), merge(body(dz=3, pitch=-6, squash=0.86), sides(-14), doors(-4), tops(-5), drips(25),
                                    core(dy=-2)), "out_cubic"),
        key(s(7), merge(body(dz=-1, pitch=3, squash=1.08), sides(6), doors(4), tops(3), drips(-12)), "in_out"),
        key(s(11), merge(body(squash=0.97), sides(-2), drips(5)), "in_out"), key(s(16), {}, "in_out")]}


CLIPS = {"glide": glide, "summon": summon, "fan_charge": fan_charge, "fan_release": fan_release, "rise": rise,
         "plunge_drop": plunge_drop, "land": land, "swallow_tell": swallow_tell, "gulp": gulp, "burdened": burdened,
         "shatter": shatter, "spit": spit, "blink_out": blink_out, "blink_in": blink_in, "lance_charge": lance_charge,
         "lance": lance, "veil": veil, "split": split, "digest": digest, "death": death, "stagger": stagger}
"""Every clip ConsortRig plays but the draft's idle."""


def springs() -> dict:
    """The crown's spikes trail the veil; the drips trail the body."""
    out = {name: {"driver": "veil", "stiffness": 120, "damping": 8, "gain": 0.06, "limit": 10} for name in SPIKES}
    out.update({d: {"driver": "body", "stiffness": 60, "damping": 5, "gain": 0.12, "limit": 25} for d in DRIPS})
    return out


# -- effects ---------------------------------------------------------------------------------------------------------

def fx(t, particle: str, where: str, **kw) -> dict:
    entry = {"t": t, "particle": P + particle}
    entry["from" if where in POINTS else "bone"] = where
    entry.update(kw)
    return entry


def snd(t, sound: str, volume: float = 1.5, pitch: float = 1.0) -> dict:
    return {"t": t, "sound": sound, "volume": volume, "pitch": pitch}


POINTS = {"core": {"core": [0, 0, 0]}, "crown": {"spike_c": [0, 12, 0]},
          "corners": {"spike_ne": [0, 6, 0], "spike_nw": [0, 6, 0], "spike_se": [0, 6, 0], "spike_sw": [0, 6, 0]},
          "doors": {"door_l": [-13, -20, -3], "door_r": [13, -20, -3]}, "mouth": {"mouth": [0, 0, -2]},
          "underside": {"body": [0, 0, 0]}, "plates": {"plate_ne": [16, 3, -16], "plate_sw": [-16, 3, 16],
                                                       "plate_l": [3, -18, 0], "plate_r": [-3, -18, 0]}}
CHIME = "minecraft:block.amethyst_block.chime"
RESONATE = "minecraft:block.amethyst_block.resonate"


def effects() -> dict:
    t = s
    return {"_doc": "Written by gleam_consort_moves.py; edit that, not this.", "points": POINTS, "clips": {
        "idle": [fx([0, 2.5], "gleam_mote", "underside", every=0.5, count=1, spread=1.5, up=0.01)],
        "glide": [fx([0, 2.5], "gleam_mote", "underside", every=0.5, count=1, spread=1.5),
                  fx([0, 2.5], "glaze_drop", "underside", every=1.25, count=1, spread=1.2)],
        "summon": [snd(0, "minecraft:block.honey_block.slide", 2.0, 0.5),
                   fx([0, t(30)], "glaze_drop", "underside", every=0.2, ground=1, ring=2.4, count=5, speed=0.05),
                   fx([0.4, t(40)], "gleam_mote", "underside", every=0.2, count=4, spread=2.0, up=0.06),
                   snd(t(30), RESONATE, 2.5, 0.7), snd(t(42), CHIME, 3.0, 0.8),
                   fx(t(42), "chime_ring", "crown", count=1), fx(t(42), "shard_glint", "corners", count=3, spread=0.3),
                   fx(t(42), "glaze_drop", "underside", ground=1, ring=2.6, count=24, speed=0.2, up=0.08)],
        "fan_charge": [snd(0, CHIME, 2.0, 1.2), fx([0, t(15)], "shard_glint", "corners", every=0.15, count=1, spread=0.2),
                       fx(t(15), "chime_ring", "crown", count=1)],
        "fan_release": [snd(0, "minecraft:block.amethyst_cluster.break", 2.0, 1.3),
                        fx(0, "shard_glint", "doors", count=4, spread=0.3, speed=0.15)],
        "rise": [fx([0, 0.9], "glaze_drop", "underside", every=0.15, count=3, spread=1.5),
                 fx([0, 0.9], "star_trail", "underside", every=0.1, count=2, spread=1.8)],
        "plunge_drop": [fx([0, 0.25], "star_trail", "crown", every=0.05, count=3, spread=1.5, up=0.2)],
        "land": [snd(0, "minecraft:entity.slime.squish", 3.0, 0.4), snd(0, "minecraft:block.glass.break", 1.5, 0.6),
                 fx(0, "glaze_drop", "underside", ground=1, ring=3.5, count=40, speed=0.3, up=0.1),
                 fx(0, "enamel_chip", "plates", count=2, spread=0.4, speed=0.15)],
        "swallow_tell": [snd(0, CHIME, 2.0, 0.9), snd(t(6), "minecraft:block.iron_door.open", 1.5, 0.6),
                         fx([t(6), t(28)], "glaze_drop", "mouth", every=0.2, count=2, spread=0.6),
                         fx(t(22), "chime_ring", "crown", count=1)],
        "gulp": [snd(t(3), "minecraft:block.iron_door.close", 2.0, 0.5), snd(t(4), "minecraft:entity.slime.squish", 2.5, 0.5),
                 fx(t(3), "glaze_drop", "doors", count=8, spread=0.4, speed=0.1)],
        "burdened": [fx([0, 1.8], "glaze_drop", "doors", every=0.4, count=1, spread=0.4)],
        "shatter": [snd(0, "minecraft:block.glass.break", 3.0, 0.7), snd(t(4), "minecraft:block.amethyst_block.break", 3.0, 0.6),
                    fx(t(4), "enamel_chip", "plates", count=6, spread=0.6, speed=0.25, up=0.1),
                    fx(t(4), "shard_glint", "corners", count=4, spread=0.4, speed=0.2),
                    fx([t(12), t(56)], "gleam_mote", "core", every=0.3, count=2, spread=0.8)],
        "spit": [snd(t(7), "minecraft:block.iron_door.open", 2.0, 0.8), snd(t(8), "minecraft:entity.slime.jump", 2.5, 0.5),
                 fx(t(8), "glaze_drop", "mouth", count=20, spread=0.4, speed=0.35)],
        "blink_out": [snd(0, "minecraft:entity.enderman.teleport", 1.5, 1.4),
                      fx([0, t(14)], "gleam_mote", "core", every=0.1, count=3, spread=1.2, speed=0.05)],
        "blink_in": [snd(0, "minecraft:entity.enderman.teleport", 1.5, 1.6), snd(0, CHIME, 2.0, 1.5),
                     fx(0, "gleam_mote", "core", count=20, spread=1.6, speed=0.2), fx(0, "chime_ring", "crown", count=1)],
        "lance_charge": [snd(0, RESONATE, 2.5, 0.8), fx([0, t(30)], "star_trail", "core", every=0.15, count=2, spread=0.5, up=0.1),
                         fx([t(10), t(34)], "shard_glint", "corners", every=0.2, count=1, spread=0.2),
                         fx(t(30), "chime_ring", "crown", count=1)],
        "lance": [fx([0, 1.9], "star_trail", "crown", every=0.1, count=2, spread=0.3, up=0.3)],
        "veil": [snd(0, RESONATE, 3.0, 0.6), snd(t(26), CHIME, 3.0, 0.7),
                 fx([t(28), t(150)], "gleam_mote", "plates", every=0.25, count=1, spread=0.6, up=0.02),
                 fx([t(28), t(150)], "star_trail", "crown", every=0.5, count=1, spread=0.4, up=0.1)],
        "split": [snd(0, "minecraft:block.glass.break", 2.0, 0.5),
                  fx([0, t(84)], "shard_glint", "core", every=0.25, count=2, spread=1.0, speed=0.05),
                  snd(t(85), "minecraft:block.amethyst_block.break", 3.0, 0.5),
                  fx(t(85), "glaze_drop", "underside", ground=1, ring=2.4, count=30, speed=0.25)],
        "stagger": [snd(0, "minecraft:entity.slime.squish", 2.0, 0.6), snd(0, CHIME, 1.5, 0.6),
                    fx(t(2), "enamel_chip", "plates", count=6, spread=0.6, speed=0.2)],
        "digest": [snd(0, CHIME, 2.0, 0.7), snd(t(14), "minecraft:block.iron_door.close", 2.5, 0.4),
                   snd(t(14), "minecraft:entity.slime.squish", 3.0, 0.4),
                   fx(t(14), "glaze_drop", "doors", count=16, spread=0.4, speed=0.2),
                   fx([t(20), t(38)], "glaze_drop", "underside", every=0.3, count=2, spread=1.2)],
        "death": [snd(0, "minecraft:block.amethyst_block.break", 3.0, 0.5), snd(t(10), CHIME, 3.0, 0.5),
                  fx([t(8), t(48)], "enamel_chip", "plates", every=0.2, count=2, spread=0.6, speed=0.1),
                  fx([t(8), t(56)], "glaze_drop", "underside", every=0.25, ground=1, ring=2.0, count=4, speed=0.1),
                  fx([t(40), t(58)], "gleam_mote", "core", every=0.15, count=2, spread=0.3, up=0.05),
                  snd(t(58), "minecraft:block.amethyst_cluster.break", 2.0, 0.4)]}}


def finishers(clips: dict) -> tuple[dict, dict]:
    """Digested, its finisher (ConsortFinisher: seize 8, kill 6): the doors swing open (the mark), slam shut on the
    player (the seize), and the gel heaves round its catch with the doors pinned shut (the kill); broken, the doors burst
    open as in the spit and the body jolts back."""
    release = fin.merge(fin.at(clips["spit"], s(9), ["door_l", "door_r", "mouth"]), body(dz=2, pitch=-6))
    made, windows = fin.chain(clips, mark=("swallow_tell", 0.0, s(22)), seize=("digest", s(6), s(14)),
                              kill=("digest", s(14), s(40)), kill_impact=s(20), grip=("door_l", "door_r"),
                              release=release, broken=("spit", s(6), s(16)),
                              labels=("the doors slam on them", "the gel heaves round them"))
    drawn = made["finisher_seize"]["keys"][1]  # the doors flung wide before they slam, a draw the slam can read
    drawn["pose"] = fin.merge(drawn["pose"], doors(92))
    return made, windows


def main() -> None:
    choreo = {"_doc": "Written by gleam_consort_moves.py; edit that, not this.", "model": MODEL, "fps": 20,
              "springs": springs(), "clips": {name: fn() for name, fn in CLIPS.items()}}
    made, windows = finishers(choreo["clips"])
    choreo["clips"].update(made)
    fx = effects()
    fx["clips"] = fin.with_windows(fx["clips"], windows)
    for name, path in ((choreo, MODEL + ".choreo.json"), (fx, MODEL + ".effects.json")):
        with open(os.path.join(HERE, path), "w") as f:
            json.dump(name, f, indent=1)
            f.write("\n")
    print(f"{MODEL}: {len(choreo['clips'])} clips, effects for {len(fx['clips'])}")


if __name__ == "__main__":
    main()
