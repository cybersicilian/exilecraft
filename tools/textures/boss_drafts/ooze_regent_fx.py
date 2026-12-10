#!/usr/bin/env python3
"""The Ooze Regent's and its gel corks' clip effects (written by ``ooze_regent_rig.py`` as ``*.effects.json``, baked by
``anim_fx.py``): its own particles (``boss_particles/ooze_regent.json``, sprites in ``ooze_regent.particles.txt``) and
its own sounds (``tools/sounds/ooze_regent_sounds.py``, #3024) on each clip's clock, at a bone. Nothing in it clanks: the Regent is all slime, so its foley is
splashes, squelches, a heartbeat and stretching goo.
"""
from __future__ import annotations

import math

from ooze_regent_clips import BEADS
from ooze_regent_rig import RIND_H

CUE = "exile_frontier:entity.ooze_regent."  # its own sounds (tools/sounds/ooze_regent_sounds.py, #3024)
SQUISH, SLAP = CUE + "squelch", CUE + "slap"
OWN = "exile_frontier:ooze_regent/"  # its particle set
SPLASH, DRIP, POP, SPRAY = OWN + "glob", OWN + "drip", OWN + "bubble", OWN + "spray"
HEART = CUE + "heartbeat"
GOO = CUE + "stretch"  # gel stretching and sucking
CREAK = CUE + "creak"  # the rind's rubbery creak


def sound(t, sid: str, volume: float = 1.0, pitch: float = 1.0) -> dict:
    return {"t": t, "sound": sid, "volume": volume, "pitch": pitch}


def fx(t, particle: str, **kw) -> dict:
    return {"t": t, "particle": particle, **kw}


def face_fx(t, sign: int, count: int = 24, speed: float = 0.5) -> dict:
    """A gush out of the front (sign -1) or back (+1) face."""
    return fx(t, SPLASH, **{"from": "front" if sign < 0 else "back"}, count=count, spread=1.2, speed=speed,
              dir=[0, 0.15, sign])


def splat(t, volume: float = 2.0, ring: float = 2.4, count: int = 40) -> list[dict]:
    """A heavy wet landing round its foot."""
    return [sound(t, SQUISH, volume + 0.5, 0.45), sound(t, CUE + "land", volume, 0.6),
            fx(t, SPLASH, bone="root", ground=1, ring=ring, count=count, speed=0.35, up=0.1),
            fx(t, SPRAY, bone="root", ground=1, ring=ring + 0.2, count=14, speed=0.15)]


def effects() -> dict:
    race = (0.0, 0.5, 0.9, 1.2, 1.45, 1.62, 1.76, 1.88)  # the clench tell's heartbeats, as the nucleus races
    clench_fx = [sound(t, HEART, 1.6, 0.8 + 0.06 * i) for i, t in enumerate(race)]
    clench_fx += [sound(t, CREAK, 1.2, 0.5 + 0.1 * i) for i, t in enumerate((0.0, 0.4, 0.8, 1.2, 1.6))]
    clench_fx += [sound(2.0, SQUISH, 2.5, 0.35), sound(2.0, CUE + "splash", 1.5, 0.6), face_fx(2.0, -1),
                  fx([1.0, 1.8], POP, every=0.2, **{"from": "front"}, count=3, spread=1.0)]
    gape_fx = [sound(t, SQUISH, 1.2, 0.9 + 0.1 * i) for i, t in enumerate((0.1, 0.3, 0.5))]
    gape_fx += [sound(0.65, GOO, 1.5, 0.5), sound(0.7, CUE + "suck", 1.5, 0.5),
                fx([0.3, 1.5], DRIP, every=0.15, bone="rind_front", at=[0, RIND_H, -1], count=3, spread=1.2),
                fx(1.2, POP, **{"from": "front"}, count=8, spread=1.4)]
    half = lambda sign: [sound(t, CREAK, 1.1, p) for t, p in ((0.2, 0.6), (0.7, 0.75), (1.2, 0.9))] + [  # noqa: E731
        fx([0.5, 1.4], POP, every=0.1, bone="gel", at=[0, 14, sign * 15], count=3, spread=1.0),
        sound(1.5, SQUISH, 2.0, 0.5), face_fx(1.5, sign, 16, 0.4)]
    clips = {
        "summon": [fx([0.0, 0.8], POP, every=0.2, bone="root", ground=1, ring=2.0, count=6, speed=0.05),
                   sound(0.3, CUE + "gurgle", 1.5, 0.6), sound(0.8, GOO, 1.5, 0.6),
                   sound(1.2, CUE + "splash", 1.5, 0.6),
                   fx(1.2, SPLASH, bone="root", ground=1, ring=2.2, count=30, speed=0.3, up=0.1),
                   fx([1.0, 1.9], DRIP, every=0.15, **{"from": "top"}, count=4, spread=1.5)]
                  + splat(2.2, 1.8, 2.5, 24),
        "settle": [fx([0.0, 1.2], POP, every=0.3, bone="base", at=[0, 14, 0], count=3, spread=2.0),
                   sound(0.6, SQUISH, 1.5, 0.5), sound(1.2, CUE + "bounce", 2.0, 0.5),
                   fx(1.2, SPLASH, bone="root", ground=1, ring=2.0, count=16, speed=0.2)] + splat(2.0),
        "spit": [sound(0.45, CUE + "gulp", 1.5, 0.5), sound(0.75, CUE + "spit", 2.0, 0.5),
                 fx(0.75, SPLASH, **{"from": "top"}, count=10, spread=0.3, speed=0.4, dir=[0, 0.3, -1])],
        "spray": [sound(t, SQUISH, 1.2, 0.8) for t in (0.45, 0.75)]
                 + [sound(1.0, CUE + "spit", 2.0, 0.6), sound(1.0, CUE + "spit", 1.5, 0.75)]
                 + [fx(1.0, SPLASH, **{"from": "top"}, count=6, spread=0.2, speed=0.45,
                       dir=[round(math.sin(math.radians(a)), 3), 0.25, round(-math.cos(math.radians(a)), 3)])
                    for a in (-24, -12, 0, 12, 24)],
        "corks": [s for t in (0.5, 0.66) for s in (sound(t, CUE + "cork_pop", 1.5, 0.5),
                                                   fx(t, SPRAY, **{"from": "top"}, count=4, spread=0.3),
                                                   fx(t, SPLASH, **{"from": "top"}, count=6, spread=0.3, up=0.15))],
        "inhale": [sound(0.0, CUE + "inhale", 2.0, 0.5)]
                  + [sound(t, CUE + "gurgle", 1.5, 0.5) for t in (1.0, 2.0, 3.0)]
                  + [fx([1.0, 4.0], OWN + "mist", every=0.25, bone="root", ground=1, ring=5.0, count=10, speed=-0.35),
                     fx([1.0, 4.0], POP, every=0.5, **{"from": "front"}, count=3, spread=1.0)],
        "buffet": [sound(0.4, SLAP, 2.0, 0.5), face_fx(0.4, -1, 12, 0.3)],
        "drink": [sound(t, CUE + "gulp", 1.5, 0.5) for t in (0.3, 0.9, 1.5, 2.1)]
                 + [sound(0.5, CUE + "gurgle", 1.5, 0.5),
                    fx([0.3, 2.7], POP, every=0.2, bone="root", ground=1, ring=2.5, count=8, speed=-0.15)],
        "erupt": [sound(0.0, CUE + "erupt", 2.0, 0.5), sound(0.1, CUE + "erupt", 0.6, 1.4),
                  fx(0.1, OWN + "clod", bone="root", ground=1, ring=2.5, count=30,
                     speed=0.3, up=0.2),
                  fx(0.3, SPLASH, bone="root", ground=1, ring=2.0, count=30, speed=0.3, up=0.2), sound(0.6, SQUISH, 2.0, 0.5)],
        # Surge: the slosh builds (three sloshes, each bigger), the rush, the crash down the lane, the pull back.
        "surge": [sound(t, CUE + "slosh", v, p) for t, v, p in ((0.35, 1.0, 0.7), (0.7, 1.2, 0.6),
                                                                              (1.15, 1.6, 0.5))]
                 + [sound(1.5, CUE + "splash", 2.0, 0.5),
                    sound(1.5, CUE + "slosh", 2.0, 0.6),
                    fx([1.5, 1.95], SPLASH, every=0.1, **{"from": "front"}, count=12, spread=1.6, speed=0.3, up=0.1),
                    sound(1.9, SQUISH, 2.5, 0.4), sound(1.9, CUE + "land", 2.0, 0.5),
                    fx(1.9, SPLASH, **{"from": "front"}, count=40, spread=2.0, speed=0.45, dir=[0, 0.4, -1]),
                    fx(1.9, SPRAY, **{"from": "front"}, count=12, spread=1.8, speed=0.1),
                    sound(2.2, GOO, 2.0, 0.5), sound(2.4, SQUISH, 1.5, 0.6)],
        # Sky Slam: goo stretching as it rises, drips falling off the column, the slam, the snap back.
        "sky_slam": [sound(0.35, SQUISH, 1.5, 0.5), sound(0.5, GOO, 2.0, 0.45), sound(0.9, GOO, 2.0, 0.55),
                     sound(1.25, CUE + "bounce", 2.0, 0.4),
                     fx([0.6, 1.9], DRIP, every=0.1, **{"from": "bulb"}, count=4, spread=0.8),
                     sound(1.8, CUE + "whoosh", 1.5, 0.5),
                     sound(2.0, SQUISH, 3.0, 0.35), sound(2.0, CUE + "splash", 2.0, 0.5),
                     sound(2.0, CUE + "land", 2.5, 0.5),
                     fx(2.0, SPLASH, **{"from": "bulb"}, count=50, spread=1.6, speed=0.4, up=0.2),
                     fx(2.0, SPRAY, **{"from": "bulb"}, count=16, spread=1.6, speed=0.12),
                     sound(2.75, GOO, 2.0, 0.6), sound(3.0, SQUISH, 1.5, 0.6)],
        # Subsume (the finisher): rearing back with a wet suck, the lunge, the gulp as it closes, the swallow.
        "subsume": [sound(0.3, GOO, 2.0, 0.5), sound(0.8, CUE + "suck", 2.0, 0.4),
                    sound(1.2, CUE + "splash", 2.0, 0.6),
                    fx(1.2, SPLASH, **{"from": "front"}, count=30, spread=1.5, speed=0.35, dir=[0, 0.2, -1]),
                    sound(1.4, CUE + "gulp", 2.5, 0.35), sound(1.4, SQUISH, 2.5, 0.4),
                    sound(1.95, CUE + "gulp", 2.0, 0.45),
                    fx([1.4, 2.4], POP, every=0.2, **{"from": "nucleus"}, count=3, spread=0.8)],
        "subsume_kill": [sound(0.0, HEART, 2.0, 1.2), sound(0.6, GOO, 2.0, 0.4), sound(1.0, SQUISH, 3.0, 0.3),
                         sound(1.0, CUE + "gurgle", 1.5, 0.7),
                         fx(1.0, POP, **{"from": "nucleus"}, count=16, spread=1.2)],
        "expel": [sound(0.25, CUE + "swell", 1.5, 0.5),
                  sound(0.4, CUE + "spit", 2.0, 0.4), face_fx(0.4, -1, 30, 0.55)],
        "wake": [sound(0.0, CUE + "pulse_hum", 2.0, 0.5), sound(0.3, SQUISH, 2.0, 0.4)]
                + [sound(t, HEART, 2.0, 1.0 + 0.1 * i) for i, t in enumerate((0.3, 0.6, 0.9, 1.15, 1.45))]
                + [fx([0.2, 1.7], OWN + "spark", every=0.15, **{"from": "nucleus"}, count=3, spread=0.4),
                   fx(1.0, OWN + "mote", **{"from": "nucleus"}, count=12, speed=0.12),
                   sound(1.7, CUE + "wake", 1.5, 1.2)],
        "death": [sound(0.0, CUE + "death", 2.0, 0.4), sound(0.5, SQUISH, 2.0, 0.4),
                  sound(0.8, CUE + "hiss", 2.0, 0.5),
                  sound(1.4, CUE + "hiss", 1.5, 0.4),
                  fx([0.8, 2.0], POP, every=0.3, **{"from": "top"}, count=4, spread=1.5),
                  sound(1.6, CUE + "crack", 1.5, 0.7),
                  sound(2.0, GOO, 1.5, 0.5), sound(2.8, CUE + "land", 1.5, 0.6),
                  fx(2.8, SPLASH, bone="nucleus", count=10, spread=0.5, up=0.1)],
        "gape_open": gape_fx,
        "gape_two": gape_fx + [fx([0.3, 1.5], DRIP, every=0.15, bone="rind_back", at=[0, RIND_H, 1], count=3, spread=1.2),
                               fx(1.2, POP, **{"from": "back"}, count=8, spread=1.4)],
        "clench": clench_fx,
        "clench_two": clench_fx + [face_fx(2.0, 1)],
        "half_clench_front": half(-1),
        "half_clench_back": half(1),
        # The ambient loop: each bead lands with a small splash; a bubble breaks at the top now and then.
        "gel": [fx(round(((offset + 0.84 * p) % p) + k * p, 3), SPLASH, bone=f"drip_{name}_bead", count=3, spread=0.15)
                for name, (p, offset) in BEADS.items() for k in range(int(6.0 / p))]
               + [fx(t, POP, **{"from": "top"}, count=1, spread=0.8) for t in (0.7, 2.6, 4.4)],
    }
    points = {"front": {"base": [0, 13, -32]}, "back": {"base": [0, 13, 32]}, "top": {"top": [0, 8, 0]},
              "nucleus": {"nucleus": [0, 0, 0]}, "bulb": {"pod_bulb": [0, 14, 0]}}
    return {"_doc": "Written by ooze_regent_rig.py from ooze_regent_fx.py; edit that, not this.",
            "points": points, "clips": clips}


def cork_effects() -> dict:
    return {"clips": {"walk": [sound(0.25, CUE + "cork_hop", 0.6, 1.2),
                               sound(0.5, CUE + "cork_squish", 0.6, 1.2)],
                      "pop": [sound(0.0, CUE + "cork_pop", 1.0, 0.6),
                              sound(1.1, CUE + "cork_squish", 1.0, 1.0)],
                      "seat": [sound(0.3, CUE + "cork_seat", 1.0, 0.8),
                               sound(0.3, CUE + "cork_squish", 1.0, 0.8)],
                      "bite": [sound(0.25, SLAP, 1.0, 1.6)],
                      "death": [sound(0.0, CUE + "cork_death", 1.0, 1.0),
                                sound(0.45, CUE + "crack", 0.8, 1.4),
                                fx(0.45, POP, bone="body", at=[0, 4, 0], count=6, spread=0.3),
                                fx(0.45, SPLASH, bone="body", at=[0, 3, 0], count=8, spread=0.3)]}}
