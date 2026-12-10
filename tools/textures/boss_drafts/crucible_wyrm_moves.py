#!/usr/bin/env python3
"""The Crucible Wyrm's clips and effects (docs/bosses/17-crucible-wyrm.md § Animations, #3104).

    python3 tools/textures/boss_drafts/crucible_wyrm_moves.py   # writes crucible_wyrm.choreo.json and .effects.json

A sea serpent of glass beads on iron collars, swimming in molten glass. The beads chain from ``bead_01`` back, so each
bead's key is its bend from the bead before: a sine of bends down the chain is a travelling wave of the body (the
plan's 0.35 rad a bead). The head rides on the root, ahead of the chain. It never stands, so nothing is grounded: the
glass surface is its floor, and the server carries the head.

Signs (``geo_preview.rot``): ``+x`` tips a front (``-z``) down, so the head rears with ``-x`` and the jaw drops open
with ``+x``; a bead bends the chain behind it sideways with ``y`` and up or down with ``x``. The fins stand on the
beads' backs and sway with ``z``.
"""
from __future__ import annotations

import json
import finisher_chain as fin  # noqa: E402  (boss_drafts/finisher_chain.py)
import math
import os

HERE = os.path.dirname(os.path.abspath(__file__))
MODEL = "crucible_wyrm"
P = "exile_frontier:crucible_wyrm/"
BEADS = [f"bead_{i:02d}" for i in range(1, 19)]
FINS = [b + "_fin" for b in BEADS]
TAIL = ("tail_a", "tail_b", "fluke")
K = 0.35  # the wave's step down the chain, radians a bead (the plan's)


def s(ticks: float) -> float:
    return round(ticks / 20.0, 4)


def r(x: float = 0.0, y: float = 0.0, z: float = 0.0) -> list[float]:
    return [round(x, 3), round(y, 3), round(z, 3)]


def merge(*poses: dict) -> dict:
    out: dict = {}
    for p in poses:
        for name, v in p.items():
            v = v if isinstance(v, dict) else {"rotation": v}
            have = out.setdefault(name, {})
            for k, val in v.items():
                have[k] = [round(a + b, 3) for a, b in zip(have[k], val)] if k in have else val
    return out


def key(t: float, pose: dict, ease: str = "in_out") -> dict:
    return {"t": t, "ease": ease, "pose": pose}


# -- pose pieces -----------------------------------------------------------------------------------------------------

def wave(phase: float, side: float = 8.0, lift: float = 0.0, fins: float = 8.0) -> dict:
    """The body's S at ``phase`` radians: each bead bent ``side`` degrees by the cosine of its place down the chain
    (and ``lift`` up and down out of phase), its fin swaying with it."""
    pose = {}
    for i, b in enumerate(BEADS):
        a = phase - K * i
        pose[b] = r(lift * math.sin(a), side * math.cos(a), 0)
        pose[FINS[i]] = r(0, 0, fins * math.sin(a))
    for j, t in enumerate(TAIL):
        a = phase - K * (len(BEADS) + j)
        pose[t] = r(lift * math.sin(a), side * 1.2 * math.cos(a), 0)
    return pose


def arc(rise: float, over: int = 8) -> dict:
    """The chain bent up behind the head and back down: the first ``over`` beads lift, the next ones fall."""
    pose = {}
    for i, b in enumerate(BEADS):
        if i < over:
            pose[b] = r(-rise / over * (1.0 if i < over // 2 else -1.0))
        elif i < 2 * over:
            pose[b] = r(rise / over * (1.0 if i < over + over // 2 else -1.0) * 0.5)
    return pose


def jaw(open_: float) -> dict:
    return {"jaw": r(open_)}


def head(pitch: float = 0.0, turn: float = 0.0, dz: float = 0.0, dy: float = 0.0) -> dict:
    out = {"rotation": r(pitch, turn, 0)}
    if dz or dy:
        out["position"] = r(0, dy, dz)
    return {"head": out}


def fins(angle: float, lean: float = 0.0) -> dict:
    return {f: r(0, 0, angle + lean) for f in FINS}


# -- clips -----------------------------------------------------------------------------------------------------------

def looped(fn, length: float, n: int = 16) -> dict:
    """A loop of ``fn(phase)`` once round in ``length`` seconds."""
    return {"length": length, "loop": True,
            "keys": [key(length * i / n, fn(2 * math.pi * i / n), "linear") for i in range(n + 1)]}


def swim() -> dict:
    return looped(lambda p: merge(wave(p), head(turn=4 * math.cos(p + 0.6), pitch=2 * math.sin(2 * p))), 2.0)


def ride() -> dict:
    """Ridden: the same wave at a quarter the bend so the back stays walkable; fins flat."""
    return looped(lambda p: merge(wave(p, side=2.0, fins=0.0), fins(0.0)), 2.0)


def coil() -> dict:
    """Coiled (positions are the server's ring): fins flat, a slow breathing of the beads' glow on a small wave."""
    return looped(lambda p: merge(wave(p, side=1.0, lift=1.0, fins=0.0), jaw(3 + 3 * math.sin(p))), 3.0)


def breach() -> dict:
    """The breach (40 tell + 20): it sinks back, then the head pitches up 60 degrees, jaw shut, and the chain follows
    up the arc."""
    up = merge(head(pitch=-60, dy=6), arc(70), jaw(-2), fins(-10))
    return {"length": s(60), "loop": "hold", "keys": [
        key(0, {}), key(s(30), merge(head(pitch=12, dy=-8), arc(-20), wave(0.0, side=4)), "in_out"),
        key(s(40), merge(head(pitch=-20), arc(10)), "in"), key(s(52), up, "out_cubic"),
        key(s(60), merge(up, head(pitch=6)), "in_out")]}


def spit() -> dict:
    """The spit (20 tell + 6): the jaw opens 35 degrees as the throat lights in three steps; the head recoils 4 px on
    the glob."""
    open_ = merge(jaw(35), head(pitch=-8))
    return {"length": s(26), "loop": "hold", "keys": [
        key(0, {}), key(s(7), merge(jaw(12), head(pitch=-3)), "out"), key(s(14), merge(jaw(24), head(pitch=-6)), "out"),
        key(s(20), open_, "out"), key(s(22), merge(open_, head(dz=4, pitch=-12)), "out_cubic"),
        key(s(26), merge(jaw(10), head(pitch=-2)), "in_out")]}


def blow() -> dict:
    """The blow (30 tell): jaw shut, the crest flares and shivers +-4 degrees, the spout tips up 20."""
    keys = [key(0, {})]
    for i in range(1, 7):
        keys.append(key(s(5 * i), merge(head(pitch=-20 * min(1.0, i / 3)), jaw(-2),
                                        {"crest": r(0, 0, 4 if i % 2 else -4)}), "in_out"))
    return {"length": s(30), "loop": "hold", "keys": keys}


def dive_tell() -> dict:
    """Before the dive (15): the lugs rattle +-10, the crest goes dark (the server's glow), the head dips."""
    keys = [key(0, {})]
    for i in range(1, 6):
        rattle = (10 if i % 2 else -10) if i < 5 else 0  # it ends still, so the dive starts from rest
        lugs = {f"{b}_lug_l": r(0, 0, rattle) for b in BEADS}
        lugs.update({f"{b}_lug_r": r(0, 0, -rattle) for b in BEADS})
        keys.append(key(s(3 * i), merge(lugs, head(pitch=6)), "linear"))
    return {"length": s(15), "loop": "hold", "keys": keys}


def dive() -> dict:
    """The dive (20): the head goes under, then each bead pitches down 30 degrees one after another and sinks."""
    keys = [key(0, merge(head(pitch=6)))]
    for step in range(1, 6):
        n = min(len(BEADS), step * 4)
        bend = {b: r(30 if i == n - 1 else 0) for i, b in enumerate(BEADS[:n])}
        keys.append(key(s(4 * step), merge(head(pitch=40, dy=-10 * step), bend,
                                           {"root": {"position": r(0, -8 * step, 0)}}), "in"))
    return {"length": s(20), "loop": "hold", "keys": keys}


def tail_lash() -> dict:
    """The tail lash (30 tell + 10): tail_a, tail_b and the fluke rise 60 degrees and slam to +20."""
    up = {"tail_a": r(-25), "tail_b": r(-20), "fluke": r(-15)}
    down = {"tail_a": r(10), "tail_b": r(6), "fluke": r(4)}
    return {"length": s(46), "loop": "hold", "keys": [
        key(0, {}), key(s(30), merge(up, {BEADS[-1]: r(-10), BEADS[-2]: r(-6)}), "out_cubic"),
        key(s(34), merge(down, {BEADS[-1]: r(4)}), "in_cubic"), key(s(40), down, "out"), key(s(46), {}, "in_out")]}


def shatter() -> dict:
    """A bead breaks (10): the chain flinches round it. Which bead is the server's (the part hides its shell)."""
    return {"length": s(10), "loop": "hold", "keys": [
        key(0, {}), key(s(2), merge(wave(1.0, side=6), head(pitch=-8)), "out_cubic"), key(s(10), {}, "in_out")]}


def kiln_breath() -> dict:
    """Its kiln breath (30 inhale + 40): the head rears and draws, then the jaw opens 45 and the throat pulses every 5
    ticks while it sweeps."""
    keys = [key(0, {}), key(s(30), merge(head(pitch=-18, dz=3), jaw(6), arc(12)), "in_out_cubic"),
            key(s(34), merge(jaw(45), head(pitch=-4, dz=-2)), "out_cubic")]
    for i in range(1, 8):
        keys.append(key(s(34 + 5 * i), merge(jaw(45 + (3 if i % 2 else -3)), head(pitch=-4, turn=12 * math.sin(i * 0.8))), "in_out"))
    keys.append(key(s(74), {}, "in_out"))
    return {"length": s(74), "loop": "hold", "keys": keys}


def beach_lunge() -> dict:
    """The beach lunge (40 tell + 20): head low and forward, jaw open 20; it drives in and the jaw snaps shut
    on the bite (46), the chain kinking after it as it slides along the lane (the server's)."""
    low = merge(head(pitch=14, dy=-4, dz=-3), jaw(20), arc(-10))
    return {"length": s(60), "loop": "hold", "keys": [
        key(0, {}), key(s(40), merge(low, head(dz=6)), "in_out"), key(s(46), merge(low, head(dz=-8), jaw(-22)), "in_cubic"),
        key(s(52), merge(low, head(dz=-6), jaw(-20), wave(0.4, side=4)), "in_out"),
        key(s(60), merge(low, jaw(-20)), "in_out")]}


def flinch() -> dict:
    """A flinch (8): the head snaps back 15 degrees and the jaw shuts."""
    return {"length": s(8), "loop": "hold", "keys": [
        key(0, {}), key(s(2), merge(head(pitch=-15, dz=3), jaw(-4)), "out_cubic"), key(s(8), {}, "in_out")]}


def shrug() -> dict:
    """The shrug (6): the fins dip, snap up 40 degrees under a stranded rider and settle (the catch; riding is slice 2)."""
    return {"length": s(6), "loop": "hold", "keys": [
        key(0, {}), key(s(1), fins(-6), "out"), key(s(2), fins(40), "out_cubic"), key(s(6), {}, "in_out")]}


def final_set() -> dict:
    """The final set (60): the glow drains (the server's), the jaw falls open on the key, the chain stops dead."""
    return {"length": s(60), "loop": "hold", "keys": [
        key(0, {}), key(s(20), merge(head(pitch=8), jaw(10)), "in_out"),
        key(s(60), merge(head(pitch=14, dy=-4), jaw(40), fins(-12)), "out_cubic")]}


def roll() -> dict:
    """The roll (20 tell + 20): the fins rise and lean 30 to one side; then the beads roll 90 that way and back."""
    lean = fins(0, 30)
    rolled = {b: r(0, 0, 90 if i == 0 else 0) for i, b in enumerate(BEADS)}
    return {"length": s(40), "loop": "hold", "keys": [
        key(0, {}), key(s(20), lean, "out_cubic"), key(s(28), merge(lean, rolled, {"head": r(0, 0, 60)}), "in_out"),
        key(s(40), {}, "in_out")]}


def gate_ram() -> dict:
    """The gate ram (30 tell + 10): the head lowers 20, jaw shut, and drives 2 blocks in."""
    return {"length": s(40), "loop": "hold", "keys": [
        key(0, {}), key(s(30), merge(head(pitch=20, dz=6), jaw(-2), arc(-12)), "in_out_cubic"),
        key(s(34), merge(head(pitch=20, dz=-32), jaw(-2), arc(-12)), "in_cubic"),
        key(s(40), merge(head(pitch=14, dz=-29, dy=2), jaw(3), arc(-6)), "in_out")]}


def summon() -> dict:
    """It rises out of the glass (80): the head breaks the surface first, jaw shut, the crest glowing; the beads come
    up one by one behind it."""
    return {"length": s(80), "loop": "hold", "keys": [
        key(0, merge({"root": {"position": r(0, -60, 0)}}, head(pitch=-40))),
        key(s(30), merge({"root": {"position": r(0, -24, 0)}}, head(pitch=-50, dy=10), arc(60)), "out_cubic"),
        key(s(55), merge({"root": {"position": r(0, -4, 0)}}, head(pitch=-20), arc(30), jaw(20)), "in_out"),
        key(s(65), merge(head(pitch=-8), jaw(35)), "out"), key(s(80), {}, "in_out")]}


def death() -> dict:
    """It dies (100): the chain thrashes, slows and goes still, head sinking with the jaw open on the key."""
    keys = [key(0, {})]
    for i in range(1, 6):
        keys.append(key(s(10 * i), merge(wave(i * 1.3, side=14 - 2 * i, lift=4), head(pitch=-10 + 4 * i, turn=10 * math.sin(i))), "in_out"))
    keys.append(key(s(100), merge(head(pitch=25, dy=-10), jaw(40), fins(-14), {"root": {"position": r(0, -10, 0)}}), "out_cubic"))
    return {"length": s(100), "loop": "hold", "keys": keys}


def stagger() -> dict:
    """A bead broken or a heavy blow (16): the head rears back 20 with the jaw clenched, the chain kinks behind it in
    a wave that runs down to the fluke, and settles. The kink is sideways: a lift down eighteen chained beads adds up,
    and even 6 degrees a bead sent the fluke six blocks under."""
    return {"length": s(16), "loop": "hold", "keys": [
        key(0, {}), key(s(3), merge(head(pitch=-20, dz=4), jaw(-3), wave(0.5, side=10, lift=1.5)), "out_cubic"),
        key(s(8), merge(head(pitch=6), jaw(8), wave(2.0, side=6, lift=0.8)), "in_out"),
        key(s(12), merge(wave(3.4, side=3)), "in_out"), key(s(16), {}, "in_out")]}


def ring(curl: float) -> dict:
    """The chain bent round into a coil: every bead turned ``curl`` degrees the same way, so eighteen of them close a
    ring (20 each closes it) behind the head."""
    return {b: r(0, curl, 0) for b in BEADS}


def coil_seize() -> dict:
    """Fired, the seize (30, impact 14): the head lunges past the player, jaw shut, and the chain sweeps round after it,
    closing a ring of beads about them; the lugs clench."""
    wrap = merge(ring(19), head(pitch=6, turn=-30), jaw(-3))
    return {"length": s(30), "loop": "hold", "keys": [
        key(0, {}), key(s(8), merge(ring(-3), head(pitch=-12, turn=20, dz=4), jaw(10)), "in_out"),
        key(s(14), merge(ring(17), head(pitch=8, turn=-36, dz=-6), jaw(-3)), "in_cubic"),
        key(s(20), merge(ring(19.5), head(pitch=7, turn=-37, dz=-5), jaw(-3)), "out"), key(s(30), wrap, "in_out")]}


def fire() -> dict:
    """Fired, the kill (40, impact 24): the coil tightens bead by bead, the head rears over it and the throat lights
    (the glow's), then every bead clenches in at once as the coil fires white."""
    wrap = merge(ring(19), head(pitch=6, turn=-30))
    return {"length": s(40), "loop": "hold", "keys": [
        key(0, wrap), key(s(18), merge(ring(19.5), head(pitch=-24, turn=-20, dy=6), jaw(20)), "in_out"),
        key(s(24), merge(ring(21), head(pitch=10, turn=-30, dy=-2), jaw(-3), {"root": {"scale": [0.96, 1.0, 0.96]}}), "in_cubic"),
        key(s(28), merge(ring(21.2), head(pitch=11, turn=-30, dy=-2.5), jaw(-3)), "out"),
        key(s(40), wrap, "in_out")]}


CLIPS = {"idle": swim, "swim": swim,  # idle: the swim, replacing the model draft's still pose
         "ride": ride, "coil": coil, "summon": summon, "breach": breach, "spit": spit, "blow": blow,
         "dive_tell": dive_tell, "dive": dive, "tail_lash": tail_lash, "shatter": shatter, "kiln_breath": kiln_breath,
         "beach_lunge": beach_lunge, "flinch": flinch, "final_set": final_set, "stagger": stagger,
         "coil_seize": coil_seize, "fire": fire, "shrug": shrug, "roll": roll, "gate_ram": gate_ram,
         "death": death}


def springs() -> dict:
    """The crest lags the head; each fin lags its bead."""
    out = {"crest": {"driver": "head", "stiffness": 80, "damping": 6, "gain": 0.08, "limit": 12}}
    for b in BEADS:
        out[b + "_fin"] = {"driver": b, "stiffness": 70, "damping": 6, "gain": 0.06, "limit": 10, "except": ["roll"]}
    return out


# -- effects ---------------------------------------------------------------------------------------------------------

POINTS = {"throat": {"throat": [0, 0, -4]}, "spout": {"spout": [0, 2, -4]}, "crest": {"crest": [0, 8, 0]},
          "fluke": {"fluke": [0, 0, 6]}, "head": {"head": [0, 0, -10]},
          "spine": {b: [0, 14, 0] for b in BEADS[::3]}}


def fx(t, particle: str, where: str, **kw) -> dict:
    entry = {"t": t, "particle": P + particle}
    entry["from" if where in POINTS else "bone"] = where
    entry.update(kw)
    return entry


def snd(t, sound: str, volume: float = 1.5, pitch: float = 1.0) -> dict:
    return {"t": t, "sound": sound, "volume": volume, "pitch": pitch}


def effects() -> dict:
    t = s
    lava = "minecraft:block.lava.pop"
    return {"_doc": "Written by crucible_wyrm_moves.py; edit that, not this.", "points": POINTS, "clips": {
        "swim": [fx([0, 1.5], "glass_ember", "spine", every=0.5, count=1, spread=0.6, up=0.03)],
        "idle": [fx([0, 1.5], "glass_ember", "spine", every=0.5, count=1, spread=0.6, up=0.03)],
        "ride": [fx([0, 1.0], "glass_ember", "spine", every=0.25, count=1, spread=0.6, up=0.05)],
        "coil": [snd(0, "minecraft:block.chain.place", 2.0, 0.6),
                 fx([0, 1.0], "glass_ember", "spine", every=0.25, count=2, spread=0.6, up=0.05)],
        "shrug": [snd(t(2), "minecraft:block.glass.hit", 2.0, 0.9), fx(t(2), "glass_ember", "spine", count=8, spread=0.8, up=0.1)],
        "stagger": [snd(0, "minecraft:block.glass.hit", 2.5, 0.5), fx(t(2), "glass_shard", "spine", count=6, spread=0.6, speed=0.2)],
        "coil_seize": [snd(t(8), "minecraft:block.chain.hit", 2.0, 0.6), snd(t(14), "minecraft:block.chain.place", 3.0, 0.4),
                       fx(t(14), "kiln_spark", "spine", count=24, spread=0.8, speed=0.25)],
        "fire": [snd(0, "minecraft:block.furnace.fire_crackle", 3.0, 0.5),
                 fx([t(10), t(24)], "kiln_spark", "spine", every=0.1, count=3, spread=0.6, up=0.1),
                 snd(t(24), "minecraft:item.firecharge.use", 3.0, 0.5), fx(t(24), "kiln_spark", "spine", count=40, spread=0.9, speed=0.35),
                 fx([t(24), t(40)], "glass_ember", "spine", every=0.1, count=3, spread=0.8, up=0.08)],
        "summon": [snd(0, "minecraft:block.lava.ambient", 3.0, 0.5),
                   fx([0, t(60)], "molten_splash", "head", every=0.2, ground=1, ring=2.0, count=6, speed=0.2, up=0.15),
                   snd(t(65), "minecraft:entity.ender_dragon.growl", 2.0, 1.6)],
        "breach": [snd(t(40), "minecraft:entity.generic.splash", 3.0, 0.5),
                   fx(t(42), "molten_splash", "head", ground=1, ring=3.0, count=40, speed=0.3, up=0.25)],
        "spit": [fx([0, t(20)], "glass_ember", "throat", every=0.15, count=2, spread=0.3),
                 snd(t(20), "minecraft:entity.blaze.shoot", 2.5, 0.5), fx(t(20), "kiln_spark", "throat", count=12, spread=0.3, speed=0.2)],
        "blow": [snd(0, "minecraft:block.furnace.fire_crackle", 3.0, 0.6),
                 fx([0, t(30)], "kiln_spark", "spout", every=0.1, count=3, spread=0.3, up=0.2)],
        "dive_tell": [snd(0, "minecraft:block.chain.hit", 2.0, 0.6)],
        "dive": [fx([0, t(20)], "molten_splash", "spine", every=0.1, count=3, spread=0.8, up=0.15),
                 snd(t(4), "minecraft:entity.generic.splash", 3.0, 0.4)],
        "tail_lash": [snd(t(30), "minecraft:entity.player.attack.sweep", 3.0, 0.4),
                      fx(t(34), "molten_splash", "fluke", ground=1, ring=2.5, count=30, speed=0.25, up=0.2)],
        "shatter": [snd(0, "minecraft:block.glass.break", 3.0, 0.6), fx(0, "glass_shard", "spine", count=6, spread=0.6, speed=0.25)],
        "kiln_breath": [snd(0, "minecraft:entity.ender_dragon.flap", 2.0, 0.5),
                        snd([t(34), t(70)], "minecraft:block.fire.ambient", 3.0, 0.6) | {"every": 0.25},
                        fx([t(34), t(72)], "kiln_spark", "throat", every=0.05, count=4, spread=0.2, dir=[0, 0, -1], speed=0.6)],
        "beach_lunge": [snd(t(40), "minecraft:entity.ravager.roar", 2.5, 1.4),
                        fx([t(40), t(58)], "molten_splash", "head", every=0.1, ground=1, count=4, spread=0.8, up=0.1)],
        "flinch": [snd(0, "minecraft:block.glass.hit", 2.0, 0.6)],
        "final_set": [snd(0, "minecraft:block.fire.extinguish", 3.0, 0.5),
                      fx([0, t(50)], "glass_ember", "spine", every=0.25, count=2, spread=0.6, up=0.05)],
        "roll": [snd(t(20), "minecraft:block.chain.place", 2.5, 0.5)],
        "gate_ram": [snd(t(34), "minecraft:block.anvil.land", 3.0, 0.5), fx(t(34), "kiln_spark", "head", count=20, spread=0.6, speed=0.3)],
        "death": [snd(0, "minecraft:entity.ender_dragon.hurt", 3.0, 0.5),
                  fx([0, t(90)], "glass_shard", "spine", every=0.4, count=2, spread=0.8, speed=0.1),
                  snd(t(95), "minecraft:block.fire.extinguish", 3.0, 0.4)]}}


def finishers(clips: dict) -> tuple[dict, dict]:
    """Fired, its finisher (WyrmFinisher: seize 14, kill 24): it rears out of the glass (the mark), coils round the
    player (the seize), and fires them in its kiln heat (the kill); broken, it flinches as in the stagger."""
    return fin.chain(clips, mark=("breach", 0.0, s(30)), seize=("coil_seize", 0.0, s(14)),
                     kill=("fire", 0.0, s(40)), kill_impact=s(24), release=fin.at(clips["stagger"], s(3)),
                     broken=("stagger", 0.0, s(16)), labels=("the coil closes", "the kiln fires"))


def main() -> None:
    choreo = {"_doc": "Written by crucible_wyrm_moves.py; edit that, not this.", "model": MODEL, "fps": 20,
              "springs": springs(), "clips": {name: fn() for name, fn in CLIPS.items()}}
    made, windows = finishers(choreo["clips"])
    choreo["clips"].update(made)
    fx = effects()
    fx["clips"] = fin.with_windows(fx["clips"], windows)
    for data, path in ((choreo, MODEL + ".choreo.json"), (fx, MODEL + ".effects.json")):
        with open(os.path.join(HERE, path), "w") as f:
            json.dump(data, f, indent=1)
            f.write("\n")
    print(f"{MODEL}: {len(choreo['clips'])} clips, effects for {len(fx['clips'])}")


if __name__ == "__main__":
    main()
