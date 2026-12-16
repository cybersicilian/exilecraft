#!/usr/bin/env python3
"""The Iron Harrier's clips and effects (written by ``iron_harrier_rig.py``; the plan's Animations table).

Ticks are the plan's (a clip is ticks / 20 seconds); ``marks`` are the server's timings on the clip's frames. Signs
(``geo_preview.rot``): the hull's +x drops its nose, its +z rolls the l (+x) wing down; a wing's ``flap`` is + for
the tip down (the stroke), - for it up, its ``sweep`` + folds it back along the hull, its ``twist`` + drops its leading
edge; a sail's +x lifts its trailing edge (the cloth filling); a talon's -x throws it forward from its fold.

``beat`` is the wing loop on its own controller, its speed set by the entity from the synced airspeed (a climb running
out slows it). The action clips key the wings too, with their own beat at cruise, so they override the loop while they
play and a move never freezes the wings. The entity moves the Harrier through the air (a stoop's dive, a stall's
fall, death's long fall); the clips pose it. ``floored`` and ``tumble``'s end lie it on its back, its horn on the
floor (``FLOOR``).
"""
from __future__ import annotations

import math

from iron_harrier_rig import HULL, KEEL, LINE, SIDES, SHOULDER_X, VANES, WINGS, CHORD
from geo_rig import blip, ramp, sampled, smooth, turn, wave
from geo_spine import layer

STEP = 0.05
CRUISE = 0.6  # a beat at cruise, 12 ticks
FLOOR = -(KEEL - 44.0)  # the root's drop that sets it on its back, the horn's bell on the floor
FORE = ("fl", "fr")


def stroke(u: float) -> tuple[float, float]:
    """A wing's place in its beat, -1 tips up to +1 tips down, with a quick downstroke (40% of the beat) and a slower
    recovery, and its speed (+ on the way down)."""
    u %= 1.0
    if u < 0.4:
        w, k = 0.5 * u / 0.4, 1.0
    else:
        w, k = 0.5 + 0.5 * (u - 0.4) / 0.6, 0.67
    return -math.cos(2 * math.pi * w), k * math.sin(2 * math.pi * w)


def wing(name: str, flap: float = 0.0, sweep: float = 0.0, twist: float = 0.0, fill: float = 0.0) -> dict:
    sx = WINGS[name][0]
    out = {f"wing_{name}": turn(twist, -sx * sweep, sx * flap)}
    out.update({f"sail_{name}_{k}": turn(fill * (0.6 + 0.2 * k)) for k in range(4)})
    return out


def wings(flap: float = 0.0, sweep: float = 0.0, twist: float = 0.0, fill: float = 0.0) -> dict:
    """All four wings held alike."""
    return layer(*(wing(n, flap, sweep, twist, fill) for n in WINGS))


def beat(phase: float, amp: float = 34.0, bias: float = 0.0, sweep: float = 0.0, lag: float = 0.5) -> dict:
    """The four wings beating, ``phase`` in beats; the hind pair ``lag`` of a beat behind the fore, as a dragonfly's."""
    out = []
    for n in WINGS:
        pos, vel = stroke(phase + (0.0 if n in FORE else lag))
        a = amp * (1.0 if n in FORE else 0.85)
        out.append(wing(n, bias + a * pos, sweep, 7 * vel, 12 * vel))
    return layer(*out)


def bob(phase: float, lift: float = 3.0) -> dict:
    """The hull rides each downstroke up."""
    return {"hull": turn(move=(0, lift * stroke(phase)[0], 0))}


def body(pitch: float = 0.0, roll: float = 0.0, yaw: float = 0.0, move=(0.0, 0.0, 0.0)) -> dict:
    return {"hull": turn(pitch, yaw, roll, move=move)}


def tail(trim: float = 0.0, spread: float = 0.0) -> dict:
    """The tail pitched by ``trim`` (+ down) and its vanes fanned wider (+) or closed (-)."""
    out = {"tail": turn(trim)}
    out.update({f"tail_vane_{k}": turn(0, spread * (k - (VANES - 1) / 2) / 2) for k in range(VANES)})
    return out


def talons(reach: float = 0.0, grip: float = 0.0, kick: float = 0.0, t: float = 0.0) -> dict:
    """The talons thrown forward by ``reach`` degrees from their fold, the claws clenched by ``grip`` (- opens)."""
    out = {}
    for k, s in enumerate(SIDES):
        out[f"talon_{s}"] = turn(-reach + kick * wave(t, 0.5, math.pi * k))
        # The ankle takes some of it, and the toes the rest: the two in front and the one behind shut on each other.
        out[f"talon_{s}_claws"] = turn(0.4 * grip)
        for i, way in enumerate((1, 1, -1)):
            out[f"talon_{s}_toe_{i}"] = turn(0.9 * grip * way)
            out[f"talon_{s}_toe_{i}_tip"] = turn((1.1 if grip > 0 else 0.5) * grip * way)
    return out


def eye(pitch: float = 0.0, yaw: float = 0.0, glow: float = 1.0, open_: float = 0.0) -> dict:
    return {"eye": turn(pitch, yaw), "eye_core": turn(scale=glow), "eye_shutter": turn(-110 * open_)}


def horn(flare: float = 0.0, t: float = 0.0) -> dict:
    """The bell flared as it sounds, the reed shaking the tube."""
    return {"horn_bell": turn(scale=1 + 0.35 * flare), "horn": turn(1.5 * flare * wave(t, 0.07))}


def bays(u: float) -> dict:
    return {"bay_l": turn(0, 0, -100 * u), "bay_r": turn(0, 0, 100 * u)}


# -- flight ---------------------------------------------------------------------------------------------------------

def beat_loop(t):
    p = t / CRUISE
    return layer(beat(p), bob(p), tail(2 * wave(t, CRUISE, 1.0)))


def glide(t):
    return layer(wings(-10 + 2 * wave(t, 1.5), 0, 0, 3 * wave(t, 0.5)), body(0, 6 * wave(t, 3.0)),
                 tail(3 * wave(t, 3.0, 0.8), 1 + wave(t, 3.0)))


def climb(t):
    """A tight spiral after the quarry: the nose up, a hard bank, the beats quickening from 12 ticks to 7."""
    p = t / CRUISE + 0.278 * t * t
    up = ramp(t, 0.0, 0.5)
    return layer(beat(p, 38), bob(p, 4), body(-40 * up, 28 * up), tail(-10 * up, -4 * up), talons(-10 * up),
                 eye(-28 * up))


def stall(t):
    """Past the line: the horn wails, the beats falter into a flutter, the nose drops."""
    p = 2.0 / CRUISE + 0.278 * 4 + 2.78 * t - 1.4 * t * t  # going on from the climb's last beat, slowing to a stop
    fade = 1 - ramp(t, 0.0, 0.6)
    flutter = ramp(t, 0.35, 0.6)
    flaps = layer(beat(p, 38 * fade), wings(-22 * flutter, 0, 0, 0),
                  *(wing(n, 7 * flutter * wave(t, 0.11, k * 1.3), 0, 0, 14 * flutter * wave(t, 0.09, k))
                    for k, n in enumerate(WINGS)))
    nose = -40 + 95 * ramp(t, 0.25, 1.0)
    return layer(flaps, body(nose, 28 * (1 - ramp(t, 0.1, 0.6)) - 10 * ramp(t, 0.6, 1.0)),
                 tail(-10 + 18 * ramp(t, 0.2, 0.8), 8 * ramp(t, 0.1, 0.4)), horn(ramp(t, 0.0, 0.08), t), talons(-10),
                 eye(-28 + 50 * ramp(t, 0.3, 0.9)))


def tumble(t):
    """It falls in a slow spin (the entity turns it; the clip swings it 70 degrees and back), wings flailing, and lands
    on its back."""
    land = ramp(t, 1.2, 1.5)
    roll = 180 * ramp(t, 0.0, 1.45) ** 1.2
    out = [body(55 * (1 - ramp(t, 0.5, 1.4)), -10 - roll + 10 * ramp(t, 0.0, 0.3)),
           {"root": turn(0, -70 * math.sin(math.pi * t / 1.5), 0, move=(0, FLOOR * land + 4 * blip(t, 1.55, 0.06), 0))},
           tail(10 * wave(t, 0.4), 10), talons(25 * (1 - land), 0, 20 * (1 - land), t), horn(0.6 * (1 - land), t)]
    for k, n in enumerate(WINGS):
        a = (1 - land) * 40 * wave(t, 0.55 + 0.07 * k, k * 1.7) - 14 * land
        out.append(wing(n, a, 15 * (1 - land) * wave(t, 0.8, k), 0, 18 * wave(t, 0.2, k)))
    return layer(*out)


def on_back(t: float, rock: float = 8.0) -> dict:
    return layer({"root": turn(move=(0, FLOOR, 0))}, body(0, -180 + rock * wave(t, 2.0)))


def floored(t):
    """On its back, rocking on its horn: talons kicking, wings beating at the floor, the horn wheezing, its eye
    bared."""
    p = t / 0.5
    out = [on_back(t), talons(30, -20 + 35 * max(0.0, wave(t, 0.5)), 30, t), tail(6 * wave(t, 0.7), 10),
           horn(0.15 * (1 + wave(t, 1.0)), t), eye(10 * wave(t, 2.0, 1.0), 30 * wave(t, 2.0), 1.0, 1.0)]
    for n in WINGS:
        pos, vel = stroke(p + (0.0 if n in FORE else 0.5))
        out.append(wing(n, 5 - 19 * pos, 0, 0, -10 * vel))
    return layer(*out)


def right(t):
    """It heaves over and beats down once."""
    over = ramp(t, 0.1, 0.65)
    lift = ramp(t, 0.15, 0.55) * (1 - ramp(t, 0.7, 1.0))
    up, down = ramp(t, 0.0, 0.5), ramp(t, 0.6, 0.72)
    return layer({"root": turn(move=(0, FLOOR * (1 - over) + 16 * lift, 0))}, body(-8 * down * (1 - ramp(t, 0.8, 1.0)),
                                                                                  -180 * (1 - over)),
                 wings(-50 * up * (1 - down) + 35 * down * (1 - ramp(t, 0.75, 1.0)), 0, 0, 18 * down),
                 talons(30 * (1 - over)), eye(0, 0, 1.0, 1 - ramp(t, 0.6, 0.9)), tail(0, 10 * (1 - ramp(t, 0.6, 1.0))))


# -- attacks --------------------------------------------------------------------------------------------------------

def stoop(t):
    """Wings fold back with a rising whistle (24 ticks), a straight dive, a pull-out (10 ticks)."""
    fold = ramp(t, 0.1, 0.7) * (1 - ramp(t, 1.38, 1.55))
    dive = ramp(t, 0.4, 1.1)
    pull = ramp(t, 1.35, 1.6)
    p = t / CRUISE
    strike = ramp(t, 1.4, 1.48) * (1 - ramp(t, 1.55, 1.7))
    flap = beat(p, 30 * (1 - ramp(t, 0.0, 0.4)), 0)
    return layer(flap, wings(-12 * fold + 40 * strike - 30 * ramp(t, 1.3, 1.4) * (1 - strike), 75 * fold, 0, 8 * fold),
                 body(70 * dive * (1 - pull) - 22 * pull * (1 - ramp(t, 1.6, 1.7))), tail(8 * dive, -10 * fold),
                 talons(-12 * fold + 80 * ramp(t, 1.3, 1.42) * (1 - ramp(t, 1.55, 1.7)), -30 * ramp(t, 1.25, 1.35)
                        + 55 * ramp(t, 1.42, 1.48)), eye(30 * dive * (1 - pull)))


def rake(t):
    """It banks along a gallery and throws its talons forward (16 ticks), then skims the lane raking (8)."""
    p = t / CRUISE
    tell, skim, tuck = ramp(t, 0.1, 0.75), ramp(t, 0.8, 1.0), ramp(t, 1.0, 1.2)
    return layer(beat(p, 30 + 10 * tell), bob(p), body(-14 * tell * (1 - tuck), 24 * tell * (1 - tuck)),
                 talons(95 * tell - 70 * skim * (1 - tuck) - 25 * tuck * tell, -35 * tell + 60 * skim),
                 tail(-6 * tell, 6 * tell * (1 - tuck)), eye(18 * tell * (1 - tuck), 14 * tell * (1 - tuck)))


BOMBS = [1.0 + 0.5 * k for k in range(6)]


def bomb_run(t):
    """The bay doors clatter open (20 ticks), six bombs drop 10 ticks apart, the doors shut."""
    p = t / CRUISE
    doors = ramp(t, 0.2, 0.5) + 0.12 * blip(t, 0.55, 0.05) - ramp(t, 3.9, 4.3)
    jolt = sum(blip(t, b + 0.03, 0.04) for b in BOMBS)
    return layer(beat(p, 26), bob(p), body(6 * ramp(t, 0.0, 0.5) * (1 - ramp(t, 3.9, 4.4)), 0, 0, (0, 2 * jolt, 0)),
                 bays(max(0.0, doors)), tail(4, 4))


def downbeat(t):
    """It hovers, all four wings raised high (20 ticks), then one huge beat down (6)."""
    raise_, down, back = ramp(t, 0.1, 0.95), ramp(t, 1.0, 1.1), ramp(t, 1.12, 1.3)
    return layer(wings(-72 * raise_ * (1 - down) + 46 * down * (1 - back), -10 * raise_ * (1 - down), 0,
                       -10 * raise_ * (1 - down) + 30 * down * (1 - back)),
                 body(-16 * raise_ * (1 - back), 0, 0, (0, -8 * blip(t, 1.0, 0.05) + 5 * down * (1 - back), 0)),
                 talons(40 * raise_ * (1 - back), -20 * raise_ * (1 - down)),
                 tail(-8 * raise_, 12 * raise_ * (1 - back)))


def ram_cycle(t: float, k: int) -> dict:
    """The iris's ram ``k`` of three (40 ticks): up the shaft nose-high, wings folded at the top, the hit, falling back
    nose-down to climb again; the third bursts through the torn iris with its horn screaming and levels out."""
    start = 0.0 if k == 0 else -40.0
    climb_, hit = ramp(t, 0.0, 0.5), ramp(t, 1.28, 1.34)
    fold = ramp(t, 1.05, 1.25) * (1 - ramp(t, 1.34, 1.5))
    p = t / 0.4  # beating hard: five beats a cycle, so each cycle meets the next in step
    pitch = start + (-80 - start) * climb_
    if k == 2:
        burst, level = ramp(t, 1.34, 1.7), ramp(t, 1.7, 2.0)
        return layer(beat(p, 40 * (1 - fold) + 6 * burst * (1 - level), 0, 60 * fold),
                     body(pitch + 50 * burst + 30 * level), horn(burst * (1 - level) + 0.3 * level, t),
                     tail(-10 * (1 - level), 10 * burst * (1 - level)), eye(-30 * climb_ * (1 - burst)), talons(-10))
    fall, recoil = ramp(t, 1.34, 1.8), blip(t, 1.33, 0.05)
    return layer(beat(p, 40 * (1 - fold) - 16 * fall * (1 - ramp(t, 1.8, 2.0)), 0, 60 * fold),
                 body(pitch + 30 * recoil + 40 * fall, 18 * fall * wave(t, 0.67) * (1 - ramp(t, 1.8, 2.0)), 0,
                      (0, -6 * recoil, 0)),
                 tail(-10, 8 * fall), eye(-30 * climb_), talons(-10))


def iris_ram(t):
    """The set piece: three rams of 40 ticks, the third bursting through the torn iris."""
    k = min(2, int(t // 2.0))
    return ram_cycle(t - 2.0 * k, k)


def grapnel_drop(u: float) -> dict:
    """The line paid out by ``u``: its scale grows down from the housing, the hook lowered with it, full-size."""
    return {"grapnel_line": turn(scale=[1, max(0.04, u), 1]), "grapnel_hook": turn(move=(0, LINE * (1 - u), 0))}


def grapnel(t):
    """Phase two: a hooked line drops from the belly (20 ticks) and starts to trail behind."""
    p = t / CRUISE
    u = ramp(t, 0.1, 0.9)
    return layer(beat(p, 30), bob(p), grapnel_drop(u), {"grapnel": turn(28 * ramp(t, 0.6, 1.0))},
                 body(10 * ramp(t, 0.0, 0.5)), tail(4, 4))


def grapnel_drag(t):
    p = t / CRUISE
    return layer(beat(p, 30), bob(p), grapnel_drop(1.0), body(10),
                 {"grapnel": turn(28 + 4 * wave(t, 0.3), 3 * wave(t, 0.6)), "grapnel_hook": turn(8 * wave(t, 0.2))})


def grapnel_reel(t):
    p = t / CRUISE
    u = 1 - ramp(t, 0.0, 0.7)
    return layer(beat(p, 30), bob(p), grapnel_drop(u), {"grapnel": turn(28 * u)}, body(10 * u))


def burn(t):
    """Dissonant's afterburner (its own controller): a roaring blue flicker."""
    return {"afterburner": turn(scale=[1 + 0.15 * wave(t, 0.1), 1 + 0.15 * wave(t, 0.1, 1.0), 1 + 0.4 * wave(t, 0.15)])}


def summon(t):
    """It drops from its roost, wings folded, snaps them open, swings round the lure in a hard bank, then levels and
    sounds its horn."""
    fall, snap = ramp(t, 0.0, 1.0), ramp(t, 0.85, 1.1)
    bank = ramp(t, 1.2, 1.6) * (1 - ramp(t, 3.6, 4.1))
    p = t / CRUISE
    flap = beat(p, 36 * snap, 0, 70 * (1 - snap))
    return layer(flap, bob(p, 4 * snap), {"root": turn(move=(0, 220 * (1 - fall) ** 1.6, 0))},
                 body(60 * (1 - snap) - 12 * blip(t, 1.15, 0.12), -38 * bank), tail(-6 * bank, 10 * (1 - snap)),
                 talons(-10 * (1 - snap)), eye(20 * bank, -30 * bank, 0.01 + 0.99 * ramp(t, 1.0, 1.2)),
                 horn(ramp(t, 4.2, 4.3) * (1 - ramp(t, 4.8, 5.0)), t))


def death(t):
    """A last climb, a stall with the horn's longest wail, a long fall (the entity's), on its back, still."""
    p = t / CRUISE + 0.25 * t * t * (1 - ramp(t, 1.5, 2.0))
    up = ramp(t, 0.0, 0.6) * (1 - ramp(t, 1.6, 2.4))
    falter = ramp(t, 1.5, 2.2)
    land = ramp(t, 4.4, 4.6)
    roll = 175 * ramp(t, 2.2, 4.5)
    out = [beat(p, 38 * (1 - falter) * (1 - land)), bob(p, 3 * (1 - falter)),
           body(-45 * up + 70 * ramp(t, 2.0, 3.0) * (1 - ramp(t, 3.8, 4.5)), -roll + 5 * blip(t, 4.7, 0.1)),
           {"root": turn(0, -200 * ramp(t, 2.2, 4.5), 0, move=(0, FLOOR * land + 6 * blip(t, 4.7, 0.08), 0))},
           horn(ramp(t, 1.5, 1.6) * (1 - ramp(t, 3.8, 4.4)) + 0.2 * blip(t, 5.3, 0.15), t),
           eye(-30 * up, 0, 1 - 0.99 * ramp(t, 5.2, 5.9), ramp(t, 4.8, 5.2)), talons(20 * land, -30 * land),
           tail(0, 10 * falter)]
    for k, n in enumerate(WINGS):
        out.append(wing(n, falter * (1 - land) * 30 * wave(t, 0.6 + 0.08 * k, k) - 14 * land * ramp(t, 4.6, 5.4), 0, 0,
                        16 * falter * (1 - land) * wave(t, 0.2, k)))
    return layer(*out)


CLIPS = {"beat": (CRUISE, True, beat_loop), "glide": (3.0, True, glide), "climb": (2.0, False, climb),
         "stall": (1.0, False, stall), "tumble": (1.5, "hold", tumble), "floored": (2.0, True, floored),
         "right": (1.0, False, right), "stoop": (1.7, False, stoop), "rake": (1.2, False, rake),
         "bomb_run": (4.5, False, bomb_run), "downbeat": (1.3, False, downbeat), "iris_ram": (6.0, False, iris_ram),
         "grapnel": (1.0, "hold", grapnel), "grapnel_drag": (CRUISE, True, grapnel_drag),
         "grapnel_reel": (CRUISE * 1.5, False, grapnel_reel), "burn": (0.6, True, burn),
         "summon": (5.0, False, summon), "death": (6.0, "hold", death)}
MARKS = {"climb": [(2.0, "the top: a talon rake if the quarry is within 4")],
         "stall": [(0.05, "the horn wails"), (1.0, "it tumbles")],
         "tumble": [(1.5, "it lands on its back: 25% in the shadow")], "right": [(0.66, "the beat that rights it")],
         "stoop": [(1.2, "the dive: the ring"), (1.45, "the strike and pull-out")],
         "rake": [(0.8, "the rake begins"), (1.0, "it ends")],
         "bomb_run": [(b, f"bomb {k + 1} drops") for k, b in enumerate(BOMBS)],
         "downbeat": [(1.05, "the beat lands: the ring of 5")],
         "iris_ram": [(1.3, "ram 1: debris"), (3.3, "ram 2: debris"), (5.3, "ram 3: the iris tears")],
         "grapnel": [(1.0, "the hook bites: the drag begins")], "summon": [(5.0, "awake")],
         "death": [(4.6, "it lands")]}


def clips(geo: dict) -> dict:
    out = {}
    for name, (length, loop, pose) in CLIPS.items():
        clip = sampled(length, STEP, pose, loop=loop)
        if name in MARKS:
            clip["marks"] = [{"t": t, "note": note} for t, note in MARKS[name]]
        out[name] = clip
    return out


def choreo(geo: dict) -> dict:
    return {"model": "iron_harrier", "fps": 20,
            "springs": {"horn_bell": {"driver": "hull", "stiffness": 80, "damping": 7, "gain": 0.1, "limit": 10,
                                      "axes": [1, 0, 1]},
                        "grapnel_hook": {"driver": "grapnel", "stiffness": 30, "damping": 3, "gain": 0.3, "limit": 25,
                                         "axes": [1, 0, 1], "only": ["grapnel", "grapnel_drag", "grapnel_reel"]}},
            "clips": clips(geo)}


# -- effects --------------------------------------------------------------------------------------------------------

P = "exile_frontier:iron_harrier/"


def fx(t, particle=None, sound=None, **kw) -> dict:
    out = {"t": t}
    if particle:
        out["particle"] = P + particle
    if sound:
        out["sound"] = "minecraft:" + sound
    out.update(kw)
    return out


def effects() -> dict:
    z1 = HULL[1]
    points = {
        "vents": {"vents": [sx * 25.5, 0, dz] for sx in (-1, 1) for dz in (-10, 0, 10)},
        "horn": {"horn_bell": [0, 0, 6]}, "beak": {"beak": [0, -26, -46]}, "eye": {"eye_core": [0, 0, -6]},
        "bay": {"hull": [0, -27, 40]}, "belly": {"hull": [0, -26, 0]}, "hook": {"grapnel_hook": [0, -12, 0]},
        "burner": {"afterburner": [0, 0, 14]}, "stern": {"hull": [0, 0, z1 + 16]},
        "claws": {f"talon_{s}_claws": [0, -14, -6] for s in SIDES},
        "tips": {f"wing_{n}": [WINGS[n][0] * WINGS[n][2], 0, 20] for n in WINGS},
        "sails": {f"sail_{n}_{k}": [WINGS[n][0] * WINGS[n][2] / 8, -1, CHORD[k + 1] * WINGS[n][3] / 2]
                  for n in WINGS for k in range(4)},
    }
    flap = lambda t, pitch=0.6: fx(t, sound="entity.ender_dragon.flap", volume=1.6, pitch=pitch, note="canvas on brass")
    soot = lambda span, every=0.3, n=1: fx(span, "soot", every=every, **{"from": "vents"}, count=n, speed=0.02, up=0.02)
    wail = lambda t, vol=3.0, span=0.8: [fx(t, sound="item.goat_horn.sound.3", volume=vol, pitch=0.55,
                                            note="the stall horn"),
                                         fx([t, t + span], "soot", every=0.1, **{"from": "horn"}, count=2, speed=0.12,
                                            dir=[0, 0, 1])]
    crash = lambda t: [fx(t, sound="entity.generic.explode", volume=1.8, pitch=0.5, note="iron on stone"),
                       fx(t, sound="block.anvil.land", volume=2.0, pitch=0.5),
                       fx(t, "dust", **{"from": "belly"}, ground=1, count=40, spread=3.0, speed=0.25, up=0.1),
                       fx(t, "spark", **{"from": "horn"}, count=10, speed=0.3)]
    clips = {
        "beat": [flap(0.0), soot([0.0, 0.55], 0.3)],
        "glide": [soot([0.0, 2.9], 0.5),
                  fx(0.0, sound="block.beacon.ambient", volume=1.2, pitch=0.6, note="the engine")],
        "climb": [flap(t, 0.6 + 0.1 * t) for t in (0.0, 0.55, 1.0, 1.4, 1.75)]
        + [soot([0.0, 1.95], 0.1, 2), fx(0.0, sound="block.beacon.power_select", volume=1.6, pitch=0.7)],
        "stall": wail(0.05) + [fx([0.3, 0.95], "thread", every=0.1, **{"from": "sails"}, count=1, speed=0.05)],
        "tumble": [fx(0.0, sound="item.elytra.flying", volume=2.0, pitch=0.6, note="wind past the hull"),
                   soot([0.0, 1.4], 0.05, 2), fx([0.0, 1.4], "thread", every=0.15, **{"from": "sails"}, count=1)]
        + crash(1.5),
        "floored": [fx([0.0, 1.9], "dust", every=0.25, **{"from": "tips"}, ground=1, count=2, spread=0.6, speed=0.1),
                    fx(0.0, sound="block.grindstone.use", volume=1.4, pitch=0.5, note="talons scraping"),
                    fx(0.5, sound="block.grindstone.use", volume=1.2, pitch=0.6),
                    fx([0.0, 1.9], "soot", every=0.5, **{"from": "horn"}, count=2, speed=0.05, note="the horn wheezes"),
                    fx(1.0, sound="item.goat_horn.sound.3", volume=0.6, pitch=0.4)],
        "right": [fx(0.15, sound="block.anvil.place", volume=1.4, pitch=0.5), flap(0.66, 0.4),
                  fx(0.66, "dust", **{"from": "belly"}, ground=1, count=30, spread=4.0, speed=0.3)],
        "stoop": [fx(0.1, sound="entity.phantom.swoop", volume=3.0, pitch=0.5, note="the whistle rising"),
                  fx([0.6, 1.4], "soot", every=0.05, **{"from": "vents"}, count=2, speed=0.2, dir=[0, 0, 1]),
                  fx(1.45, sound="entity.player.attack.sweep", volume=2.4, pitch=0.5), flap(1.5, 0.45),
                  fx(1.45, "dust", **{"from": "belly"}, ground=1, count=24, spread=2.5, speed=0.3)],
        "rake": [flap(0.0), fx(0.3, sound="block.chain.place", volume=1.6, pitch=0.6, note="talons out"),
                 fx([0.8, 1.0], "spark", every=0.05, **{"from": "claws"}, ground=1, count=3, speed=0.2),
                 fx(0.8, sound="block.grindstone.use", volume=2.4, pitch=0.7, note="iron on stone")],
        "bomb_run": [fx(0.2, sound="block.iron_trapdoor.open", volume=2.0, pitch=0.6, note="the bay doors clatter"),
                     fx(0.5, sound="block.iron_trapdoor.close", volume=1.2, pitch=0.8), flap(0.0), flap(1.8), flap(3.0),
                     fx(3.9, sound="block.iron_trapdoor.close", volume=2.0, pitch=0.6)]
        + [fx(b, "smoke", **{"from": "bay"}, count=6, speed=0.05, up=-0.05) for b in BOMBS]
        + [fx(b, sound="entity.arrow.shoot", volume=1.6, pitch=0.4) for b in BOMBS],
        "downbeat": [fx([0.2, 0.95], "dust", every=0.1, **{"from": "belly"}, ground=1, count=3, spread=5.0, up=0.05,
                        note="sand lifting in the ring"),
                     fx(1.02, sound="entity.ender_dragon.flap", volume=3.0, pitch=0.35, note="one huge beat"),
                     fx(1.05, "dust", **{"from": "belly"}, ground=1, count=60, spread=5.0, speed=0.4)],
        "iris_ram": [x for k in range(3) for x in (
            fx(2.0 * k + 1.3, sound="block.anvil.land", volume=3.0, pitch=0.4, note="the iris booms"),
            fx(2.0 * k + 1.3, "spark", **{"from": "beak"}, count=20, speed=0.4),
            flap(2.0 * k + 0.2, 0.7), flap(2.0 * k + 0.6, 0.75))]
        + wail(5.35, 4.0, 0.6)
        + [fx(5.3, sound="entity.zombie.break_wooden_door", volume=3.0, pitch=0.5, note="tearing")],
        "grapnel": [fx(0.1, sound="block.chain.fall", volume=1.8, pitch=0.6, note="the line pays out"), flap(0.0)],
        "grapnel_drag": [fx([0.0, 0.55], "dust", every=0.1, **{"from": "hook"}, ground=1, count=3, spread=0.4),
                         fx(0.0, sound="block.rooted_dirt.break", volume=1.6, pitch=0.5, note="the hook in the earth"),
                         flap(0.0)],
        "grapnel_reel": [fx(0.0, sound="block.chain.step", volume=1.6, pitch=0.7), flap(0.0)],
        "burn": [fx([0.0, 0.55], "flame", every=0.05, **{"from": "burner"}, count=3, speed=0.2, dir=[0, 0, 1]),
                 fx(0.0, sound="block.blastfurnace.fire_crackle", volume=2.0, pitch=0.5, note="a blue roar")],
        "summon": [fx(0.0, sound="block.iron_door.open", volume=2.4, pitch=0.5, note="the iris groans"),
                   flap(1.0, 0.45), soot([1.0, 4.9], 0.3)] + wail(4.2),
        "death": [flap(t, 0.6 + 0.1 * t) for t in (0.0, 0.5, 0.9, 1.25)] + wail(1.5, 4.0) + crash(4.6)
        + [fx([2.2, 4.5], "soot", every=0.05, **{"from": "vents"}, count=2, speed=0.1),
           fx([2.2, 4.5], "thread", every=0.2, **{"from": "sails"}, count=1),
           fx(5.3, sound="item.goat_horn.sound.3", volume=0.8, pitch=0.35, note="a last wheeze")],
    }
    return {"_doc": "What each Iron Harrier clip throws off, on the clip's own clock (anim_fx.py bakes it in; BossFx "
                    "plays it). The server keeps what lands: the stall, the crash, each strike, bomb and ram. Written "
                    "by iron_harrier_rig.py. Seconds; points are model pixels from each bone's pivot.",
            "points": points, "clips": clips}
