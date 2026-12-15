#!/usr/bin/env python3
"""The Escapement's clips and effects (docs/bosses/16-escapement.md, #3103 § Animations).

    python3 tools/textures/boss_drafts/escapement_moves.py   # writes escapement.choreo.json and .effects.json

Every clip is the plan's ticks over 20 (``EscapementRig`` keys the same beats). It is a walking longcase clock: its
weight is in the case and hood, its arms are long pendulum-rods ending in anchors, and nothing it does is fluid: each
move goes in clicks, eased in and snapped home, as a train of gears does.

The idle is six seconds, not the plan's two: the wheel steps 30 degrees every second, and only after six steps (180
degrees, a multiple of both the 30-degree teeth and the 45-degree spokes) does it look as it began, so a shorter loop
would visibly rewind. The pendulum swings three times in it, so it still beats once a second.

Signs, from ``geo_preview.rot``: the trunk's ``+x`` tips its front (``-z``) down; a hanging arm swings forward and up
with ``-x``, out to its side with ``-z`` on the left (``+z`` on the right); a thigh swings forward with ``-x`` and a
shin bends its knee back with ``+x``. The wheel, on the back in the xy plane, turns with ``z``; the pendulum swings with
``z``. Every standing clip grounds on the feet.
"""
from __future__ import annotations

import json
import finisher_chain as fin  # noqa: E402  (boss_drafts/finisher_chain.py)
import sys
import math
import os

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
import kneel  # noqa: E402
MODEL = "escapement"
P = "exile_frontier:escapement/"
FEET = {"on": ["left_foot", "right_foot"]}
SIDES = ("left", "right")


def s(ticks: float) -> float:
    return round(ticks / 20.0, 4)


def r(x: float = 0.0, y: float = 0.0, z: float = 0.0) -> list[float]:
    return [round(x, 3), round(y, 3), round(z, 3)]


def bone(rot=None, pos=None) -> dict:
    out: dict = {}
    if rot is not None:
        out["rotation"] = rot
    if pos is not None:
        out["position"] = pos
    return out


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

def arm(side: str, lift: float = 0.0, out: float = 0.0, elbow: float = 0.0, anchor: float = 0.0, twist: float = 0.0) -> dict:
    """One arm: ``lift`` forward and up (degrees), ``out`` away from the body, ``elbow`` bent forward, the anchor
    turned ``anchor`` in its own plane. An arm swung back (``lift`` below 0) swings out too, so its pallets pass beside
    the thigh rather than through it; one raised past 140 swings out as well, so the anchor clears the hood."""
    sign = 1 if side == "left" else -1
    out += 0.6 * max(0.0, -lift) + 0.6 * max(0.0, lift - 140.0)
    return {f"{side}_upper_arm": r(-lift, twist * sign, -out * sign), f"{side}_forearm": r(-elbow),
            f"{side}_anchor": r(0, 0, anchor * sign)}


def legs(left: float = 0.0, right: float = 0.0, knee_l: float = 0.0, knee_r: float = 0.0) -> dict:
    """Thighs forward by ``left`` / ``right`` degrees, knees bent by ``knee_*`` (the feet kept level)."""
    pose = {}
    for side, thigh, knee in (("left", left, knee_l), ("right", right, knee_r)):
        pose[f"{side}_thigh"] = r(-thigh)
        pose[f"{side}_shin"] = r(knee)
        pose[f"{side}_foot"] = r(thigh - knee)
    return pose


def crouch(depth: float) -> dict:
    """Both knees bent ``depth`` degrees: the thighs forward, the shins back (grounding sets the height)."""
    return merge(legs(depth * 0.6, depth * 0.6, depth * 1.2, depth * 1.2), {"trunk": r(depth * 0.25)})


def trunk(lean: float = 0.0, twist: float = 0.0, sway: float = 0.0) -> dict:
    """The case turned on its hip pivot, and lifted a little as it turns (a fifth of a pixel a degree), as a case on a
    hinge rides up off its seat, so its frame and wheel never grind into the pelvis below."""
    return {"trunk": bone(r(lean, twist, sway), r(0, 0.2 * (abs(lean) + abs(sway)) + 0.08 * abs(twist), 0))}


def wheel(turn: float, tilt: float = 0.0, out: float = 0.0) -> dict:
    """The escape wheel turned ``turn`` and tipped ``tilt``, stood ``out`` px off its arbor. Turning, it rides up 5 px
    and back 5 on its arbor, so its lowest teeth sweep clear of the pelvis below."""
    lift = 5.0 if turn or tilt else 0.0
    return {"escape_wheel": bone(r(tilt, 0, turn), r(0, lift, out + lift) if (out or lift) else None)}


# -- clips -----------------------------------------------------------------------------------------------------------

def idle() -> dict:
    """Six seconds: the pendulum swings +-12 three times, the anchors rocking 4 degrees on every beat and the case
    swaying with them, and the case rising 1.5 px on its springs and settling, a breath every 3 seconds (the other bosses' pace). The escape wheel's tooth a second is turned in code on the boss's own clock
    (``EscapementGeoModel``), so the loop never winds it back past a thrown tooth's gap."""
    tracks = {"pendulum": [], "left_anchor": [], "right_anchor": []}
    for i in range(7):
        side = 12.0 if i % 2 == 0 else -12.0
        tracks["pendulum"].append({"t": float(i), "ease": "in_out", "pose": {"rotation": r(0, 0, side)}})
        rock = 4.0 if i % 2 == 0 else -4.0
        tracks["left_anchor"].append({"t": float(i), "ease": "out_cubic", "pose": {"rotation": r(0, 0, rock)}})
        tracks["right_anchor"].append({"t": float(i), "ease": "out_cubic", "pose": {"rotation": r(0, 0, rock)}})
    return {"length": 6.0, "loop": True, "ground": FEET, "tracks": tracks,
            "keys": [key(float(i), merge(trunk(sway=0.8 if i % 2 == 0 else -0.8),
                                         {"trunk": bone(None, r(0, 0.75 * (1 + math.cos(2 * math.pi * i / 3)), 0))})) for i in range(7)]}


HIP = 60.0   # px from the hip pivots to the soles
STRIDE = 60.0  # px a planted foot travels back in a step: 3.75 blocks in 20 ticks, the server's WALK of 0.18 a tick


def walk() -> dict:
    """Two seconds a stride pair, sampled every 2.5 ticks so no foot slides: a planted foot goes back at the walk's
    own speed (the thigh at asin of the foot's offset over the leg), the other swings through with its knee lifting
    45; the case sways 3 over the planted foot, the arms swing against the legs, the pendulum with the step.

    The swinging leg leads (#3453): its thigh is through by four fifths of the step and its knee is straight again by
    then, so the foot hangs clear of the floor until it comes down at the step's end. With the knee still bent under a
    thigh already forward, the shin stood nearer upright than the planted leg's and the foot reached the floor early:
    it read as planted while it was still travelling forward, a skate."""
    reach = math.degrees(math.asin(STRIDE / 2 / HIP))
    through = 0.8

    def leg(u: float, planted: bool) -> tuple[float, float]:
        if planted:
            return math.degrees(math.asin((STRIDE / 2 - STRIDE * u) / HIP)), 4.0
        w = min(1.0, u / through)
        ease = w * w * (3 - 2 * w)
        return -reach + 2 * reach * ease, 45.0 * math.sin(math.pi * w)

    keys = []
    for k in range(17):
        tick = 2.5 * k
        half, u = divmod(tick, 20.0)
        u /= 20.0
        if k == 16:
            half, u = 0, 0.0
        left_planted = half == 0
        tl, kl = leg(u, left_planted)
        tr, kr = leg(u, not left_planted)
        side = 1.0 if left_planted else -1.0
        pose = merge(legs(tl, tr, kl, kr), arm("left", lift=14 * tr / reach, elbow=6), arm("right", lift=14 * tl / reach, elbow=6),
                     trunk(lean=2, sway=3 * side * math.sin(math.pi * u)), {"pendulum": r(0, 0, 8 * math.sin(math.pi * tick / 20))})
        keys.append(key(s(tick), pose, "linear"))
    return {"length": 2.0, "loop": True, "ground": FEET, "keys": keys}


def pallet_strike() -> dict:
    """The right anchor raised over the hood (24), the trunk leaning back; slammed forward and down into the floor
    (8); left in the floor 12; then pulled out (12). Impact at tick 32."""
    up = merge(arm("right", lift=175, out=8, elbow=20, anchor=-20), trunk(lean=-10, twist=-12),
               arm("left", lift=-10, out=10), crouch(6), wheel(30))
    down = merge(arm("right", lift=60, out=4, elbow=-10, anchor=10), trunk(lean=18, twist=8),
                 arm("left", lift=-20, out=14), crouch(18), wheel(30))
    return {"length": s(56), "loop": "hold", "ground": FEET, "keys": [
        key(0, {}), key(s(6), merge(crouch(4), arm("right", lift=-12)), "in_out"),
        key(s(24), up, "out_cubic"), key(s(32), down, "in_cubic"),
        key(s(35), merge(down, trunk(lean=2), crouch(2)), "out"), key(s(44), down, "in_out"),
        key(s(56), {}, "in_out_cubic")]}


def tooth_fan() -> dict:
    """The wheel whirs back 90 degrees (30), the trunk twisting 30, the left arm sweeping across as the teeth leave
    (6); then it settles (10)."""
    wind = merge(wheel(90), trunk(twist=30, sway=-3), arm("left", lift=40, out=50, elbow=10), arm("right", out=10))
    sweep = merge(wheel(80), trunk(twist=-25, sway=3), arm("left", lift=50, out=-30, elbow=20, anchor=-15),
                  arm("right", out=14))
    return {"length": s(46), "loop": "hold", "ground": FEET, "keys": [
        key(0, {}), key(s(30), wind, "in_out_cubic"), key(s(36), sweep, "out_cubic"), key(s(46), {}, "in_out")]}


def winding_step() -> dict:
    """It crouches 6 px and coils its shins (30, clicking), lunges forward (10), straightens (10). The server carries
    the body along the line; the clip leans it into the lunge."""
    coil = merge(crouch(34), trunk(lean=10), arm("left", lift=-30, out=8), arm("right", lift=-30, out=8), wheel(-60))
    lunge = merge(legs(-30, 40, 0, 30), trunk(lean=22), arm("left", lift=60, out=6), arm("right", lift=60, out=6),
                  wheel(-90))
    return {"length": s(50), "loop": "hold", "ground": FEET, "keys": [
        key(0, {}), *[key(s(5 * i), merge(crouch(34 * i / 6), wheel(-10 * i)), "out_back") for i in range(1, 7)],
        key(s(30), coil, "in_out"), key(s(40), lunge, "out_cubic"), key(s(50), {}, "in_out")]}


def hands(spin: float) -> dict:
    """The face's hands turned to 12 and on by ``spin`` degrees (the hour hand rests at -50, the minute at 55)."""
    return {"hand_hour": r(0, 0, 50 + spin / 12), "hand_minute": r(0, 0, -55 + spin)}


def lock_windup() -> dict:
    """Both arms rise to vertical and cross their anchors behind the hood into the wheel; the face's hands spin to 12;
    the pendulum swings faster. 40 ticks."""
    up = merge(arm("left", lift=180, out=-14, elbow=10, anchor=25), arm("right", lift=180, out=-14, elbow=10, anchor=25),
               trunk(lean=-4), hands(360))
    tracks = {"pendulum": [{"t": round(i * 0.25, 3), "ease": "in_out", "pose": {"rotation": r(0, 0, 14 if i % 2 else -14)}}
                           for i in range(9)]}
    return {"length": s(40), "loop": "hold", "ground": FEET, "tracks": tracks, "keys": [
        key(0, {}), key(s(30), merge(up, hands(300)), "in_out_cubic"), key(s(40), up, "out")]}


def lock_clunk() -> dict:
    """The anchors snap shut on the wheel; everything stops dead (4)."""
    shut = merge(arm("left", lift=180, out=-18, elbow=12, anchor=35), arm("right", lift=180, out=-18, elbow=12, anchor=35),
                 trunk(lean=-4), hands(360))
    return {"length": s(4), "loop": "hold", "ground": FEET, "keys": [
        key(0, merge(arm("left", lift=180, out=-14, elbow=10, anchor=25), arm("right", lift=180, out=-14, elbow=10, anchor=25),
                     trunk(lean=-4), hands(360))), key(s(2), merge(shut, trunk(lean=-2)), "in_cubic"), key(s(4), shut, "out")]}


def lock_release() -> dict:
    """The anchors open, the arms drop, the pendulum takes up its swing, and the minute hand gives back its turn (6)."""
    return {"length": s(6), "loop": "hold", "ground": FEET, "keys": [
        key(0, merge(arm("left", lift=180, out=-18, elbow=12, anchor=35), arm("right", lift=180, out=-18, elbow=12, anchor=35),
                     trunk(lean=-4), hands(360))),
        key(s(4), merge(arm("left", lift=-8, out=6), arm("right", lift=-8, out=6), {"pendulum": r(0, 0, 12)}, hands(100)), "in_out"),
        key(s(6), {}, "out")]}


def set_strike() -> dict:
    """One arm swings a full strike in silence, from over the hood to the floor (15); the afterimage stays there."""
    return {"length": s(20), "loop": "hold", "ground": FEET, "keys": [
        key(0, {}), key(s(9), merge(arm("right", lift=170, out=6, elbow=15), trunk(lean=-6)), "in_out"),
        key(s(15), merge(arm("right", lift=55, elbow=-8, anchor=10), trunk(lean=12), crouch(10)), "in_cubic"),
        key(s(20), {}, "in_out")]}


def mount_arbor() -> dict:
    """It climbs onto the arbor and folds its legs under, the plinth locking down (80; the walk there is the walk)."""
    folded = merge(legs(80, 80, 150, 150), {"pelvis": bone(None, r(0, -26, 0))}, arm("left", out=12), arm("right", out=12))
    return {"length": s(80), "loop": "hold", "keys": [
        key(0, {}), key(s(20), merge(legs(50, 0, 60, 10), {"pelvis": bone(None, r(0, 6, 0))}, trunk(lean=6)), "in_out"),
        key(s(40), merge(legs(50, 50, 60, 60), {"pelvis": bone(None, r(0, 8, 0))}), "in_out"),
        key(s(70), folded, "in_out_cubic"), key(s(80), merge(folded, {"pelvis": bone(None, r(0, -27, 0))}), "out")]}


TOOTH_LIFT = 64.0  # px the wheel rides up its arbor, its axle over the hood's top
TOOTH_TILT = 90.0  # lying flat, its back rim rising (its front would dip into the hood on the way)
TOOTH_BACK = 6.0  # px back off the case as it rides up, so its rim clears the hood's back


def tooth_rain() -> dict:
    """The wheel rides up its arbor clear over the hood (5), lies flat there (9), whirls a third of a turn on its axle
    as it throws its teeth straight up (18) and recoils as a recoil escapement's wheel does (20), back to its mark
    (25), stands up again over the hood (27) and sinks home (30): it ends where it began, so whatever plays next does
    not wind it back a whole turn. Up there its teeth sweep the air above the hood, never the case it stands on."""
    def up(lift: float, tilt: float = 0.0, spin: float = 0.0) -> dict:
        return {"escape_wheel": bone(r(tilt, spin, 0), r(0, lift, TOOTH_BACK))}
    return {"length": s(30), "loop": "hold", "ground": FEET, "keys": [
        key(0, {}), key(s(5), merge(up(40), trunk(lean=-3)), "in_out"),
        key(s(9), merge(up(TOOTH_LIFT, TOOTH_TILT), trunk(lean=-6)), "out"),
        key(s(18), merge(up(TOOTH_LIFT, TOOTH_TILT, -120), trunk(lean=-8), arm("left", out=24), arm("right", out=24)),
            "in_cubic"),
        key(s(20), merge(up(TOOTH_LIFT, TOOTH_TILT, -130), trunk(lean=-4), arm("left", out=20), arm("right", out=20)),
            "out"),
        key(s(25), merge(up(TOOTH_LIFT, TOOTH_TILT, -10), trunk(lean=-2)), "in_out"),
        key(s(27), merge(up(40), trunk(lean=-1)), "in_out"), key(s(30), {}, "in_out")]}


def striking_hour() -> dict:
    """Arms spread wide, the hood tolls forward twelve times, 5 ticks each (60)."""
    wide = merge(arm("left", lift=20, out=80, anchor=-10), arm("right", lift=20, out=80, anchor=-10), trunk(lean=-4))
    keys = [key(0, {}), key(s(4), wide, "out_cubic")]
    for i in range(12):
        t = 5 * i + 4
        keys.append(key(s(t + 2), merge(wide, {"hood": r(16)}, trunk(lean=2)), "in_cubic"))
        keys.append(key(s(t + 5), wide, "out"))
    keys[-1]["t"] = s(60)
    return {"length": s(60), "loop": "hold", "ground": FEET, "keys": keys}


def split_second() -> dict:
    """Dissonant: the wheel stands off 8 px and turns the other way (40)."""
    return {"length": s(40), "loop": "hold", "ground": FEET, "keys": [
        key(0, {}), key(s(8), wheel(0, out=8), "out_back"), key(s(40), wheel(120, out=8), "in_out")]}


def stop() -> dict:
    """Stopped, the finisher's seize: it points the right anchor at the spent player and the clunk locks them alone
    (impact at 10)."""
    point = merge(arm("right", lift=85, elbow=-6, anchor=20), trunk(twist=-10), hands(360))
    return {"length": s(20), "loop": "hold", "ground": FEET, "keys": [
        key(0, {}), key(s(8), point, "out_cubic"), key(s(10), merge(point, arm("right", anchor=12), trunk(lean=-3)), "in_cubic"),
        key(s(20), point, "out")]}


POINT = arm("right", lift=85, elbow=-6, anchor=20)


def swing_through() -> dict:
    """Stopped, the kill: the pendulum winds back and swings out through the case's window, through the held player,
    as the lock lets go (impact at 12)."""
    return {"length": s(30), "loop": "hold", "ground": FEET, "keys": [
        key(0, merge(arm("right", lift=85, elbow=-6, anchor=20), trunk(twist=-10))),
        key(s(8), merge(POINT, {"pendulum": bone(r(-30, 0, 40), r(0, 0, -4))}, trunk(lean=-6, twist=-10)), "in_out"),
        key(s(12), merge(POINT, {"pendulum": bone(r(70, 0, -10), r(0, 0, -10))}, trunk(lean=14, twist=-10)), "in_cubic"),
        key(s(18), merge(POINT, {"pendulum": bone(r(40, 0, 0), r(0, 0, -6))}, trunk(lean=6, twist=-10)), "out"),
        key(s(30), {}, "in_out")]}


def reach(side: str, lift: float, out: float = 0.0, elbow: float = 0.0) -> dict:
    """An arm raised ``lift`` degrees with its shoulder shrugged out and down off the hood's corner (up to 7 px out and
    3 down by 60 degrees of lift), as a raised arm's shoulder rides up and out. Past straight out, a raised arm leans
    away from the hood with ``out`` below 0: ``arm``'s ``out`` turns the arm on its shoulder in the body's plane, so
    an arm pointing up leans the other way from one hanging down."""
    k = min(1.0, abs(lift) / 60.0)
    sign = 1 if side == "left" else -1
    return merge(arm(side, lift=lift, out=out, elbow=elbow), {f"{side}_upper_arm": bone(None, r(7 * k * sign, -3 * k, 0))})


def summon() -> dict:
    """It climbs out of the arbor's shaft (80): hood first, hand over hand on the shaft's lip with its arms spread
    wide either side of the hood, a knee on the lip, then upright."""
    return {"length": s(80), "loop": "hold", "keys": [
        key(0, merge({"root": bone(None, r(0, -150, 0))}, reach("left", 165, -45), reach("right", 165, -45))),
        key(s(20), merge({"root": bone(None, r(0, -110, 0))}, reach("left", 125, -30, 40), reach("right", 170, -50)),
            "in_out"),
        key(s(40), merge({"root": bone(None, r(0, -60, 0))}, reach("left", 170, -50), reach("right", 125, -30, 40),
                         trunk(lean=20)), "in_out"),
        key(s(58), merge({"root": bone(None, r(0, -8, 0))}, legs(45, 0, 90, 0), reach("left", 60, elbow=60),
                         reach("right", 60, elbow=60), trunk(lean=25)), "in_out"),
        key(s(70), merge(crouch(10), trunk(lean=4)), "in_out"),
        key(s(80), {}, "out_back")]}


def death() -> dict:
    """The wheel spins backward freely and slows; the pendulum stops; the trunk sags; the hood tips forward and it
    kneels (100)."""
    slump = merge(crouch(40), trunk(lean=18, sway=4), {"hood": r(35)}, arm("left", lift=-6, out=-4, elbow=10),
                  arm("right", lift=-6, out=-4, elbow=10), hands(-180))
    return {"length": s(100), "loop": "hold", "ground": FEET, "keys": [
        key(0, {}), key(s(10), merge(wheel(240), trunk(lean=-6), {"pendulum": r(0, 0, 25)}), "out"),
        key(s(40), merge(wheel(600), crouch(18), trunk(lean=8), {"pendulum": r(0, 0, -8)}), "linear"),
        key(s(80), merge(slump, wheel(780), {"pendulum": r(0, 0, 3)}), "out_cubic"),
        key(s(100), merge(slump, wheel(800)), "out")]}


def stagger() -> dict:
    """A part broken or a heavy blow (16): the case rocks back 8 degrees on its heels, the arms fly out and the hood
    snaps back, the pendulum swinging wild; it catches itself and settles."""
    return {"length": s(16), "loop": "hold", "ground": FEET, "keys": [
        key(0, {}), key(s(3), merge(trunk(lean=-8, sway=3), arm("left", lift=20, out=30), arm("right", lift=20, out=30),
                                    {"hood": r(-12)}, {"pendulum": r(0, 0, 22)}, crouch(4)), "out_cubic"),
        key(s(8), merge(trunk(lean=3, sway=-1), arm("left", out=8), arm("right", out=8), {"pendulum": r(0, 0, -14)}, crouch(6)), "in_out"),
        key(s(16), {}, "in_out")]}


CLIPS = {"idle": idle, "walk": walk, "summon": summon, "pallet_strike": pallet_strike, "tooth_fan": tooth_fan,
         "winding_step": winding_step, "lock_windup": lock_windup, "lock_clunk": lock_clunk,
         "lock_release": lock_release, "set_strike": set_strike, "mount_arbor": mount_arbor, "tooth_rain": tooth_rain,
         "striking_hour": striking_hour, "split_second": split_second, "stop": stop, "swing_through": swing_through,
         "death": death, "stagger": stagger}


def springs() -> dict:
    """The pendulum lags the case; the anchors lag the forearms."""
    out = {"pendulum": {"driver": "trunk", "stiffness": 40, "damping": 3, "gain": 0.15, "limit": 20, "axes": [1, 0, 1],
                        "except": ["idle", "lock_windup", "swing_through", "death"]}}
    for side in SIDES:
        out[f"{side}_anchor"] = {"driver": f"{side}_forearm", "stiffness": 90, "damping": 6, "gain": 0.08, "limit": 14,
                                 "except": ["idle"]}
    return out


# -- effects ---------------------------------------------------------------------------------------------------------

POINTS = {"anchor_r": {"right_anchor": [0, -6, 0]}, "anchors": {"left_anchor": [0, -6, 0], "right_anchor": [0, -6, 0]},
          "wheel": {"escape_wheel": [0, 0, 2]}, "bob": {"pendulum_bob": [0, 0, 0]}, "dial": {"dial": [0, 0, -1]},
          "feet": {"left_foot": [0, 0, 0], "right_foot": [0, 0, 0]}, "hood": {"hood": [0, 22, 0]}}
TICK = "minecraft:block.note_block.hat"
CLUNK = "minecraft:block.iron_door.close"


def fx(t, particle: str, where: str, **kw) -> dict:
    entry = {"t": t, "particle": P + particle}
    entry["from" if where in POINTS else "bone"] = where
    entry.update(kw)
    return entry


def snd(t, sound: str, volume: float = 1.5, pitch: float = 1.0) -> dict:
    return {"t": t, "sound": sound, "volume": volume, "pitch": pitch}


def effects() -> dict:
    t = s
    return {"_doc": "Written by escapement_moves.py; edit that, not this.", "points": POINTS, "clips": {
        "idle": [snd([0, 5], TICK, 1.0, 0.6) | {"every": 1}],
        "walk": [snd([0, 1.5], "minecraft:block.chain.step", 1.5, 0.6) | {"every": 0.5},
                 fx([0, 1.5], "brass_dust", "feet", every=0.5, ground=1, count=3, spread=0.3)],
        "summon": [snd([0, t(60)], "minecraft:block.chain.place", 1.5, 0.5) | {"every": 0.5},
                   fx([0, t(70)], "brass_dust", "hood", every=0.25, count=3, spread=1.0, up=0.04),
                   snd(t(70), CLUNK, 2.5, 0.5), fx(t(70), "brass_dust", "feet", ground=1, ring=2.0, count=16, speed=0.15)],
        "pallet_strike": [snd([0, t(22)], "minecraft:block.chain.hit", 1.2, 1.2) | {"every": 0.2},
                          snd(t(32), "minecraft:block.anvil.land", 2.5, 0.6),
                          fx(t(32), "pallet_spark", "anchor_r", count=14, spread=0.4, speed=0.25, up=0.08),
                          fx(t(32), "brass_dust", "anchor_r", ground=1, ring=1.4, count=18, speed=0.2)],
        "tooth_fan": [snd(0, "minecraft:block.grindstone.use", 2.0, 1.4),
                      fx([0, t(28)], "pallet_spark", "wheel", every=0.25, count=2, spread=1.5),
                      snd(t(30), "minecraft:block.chain.break", 2.0, 0.9)],
        "winding_step": [snd([0, t(28)], TICK, 1.5, 1.3) | {"every": 0.25},
                         snd(t(30), "minecraft:entity.iron_golem.attack", 2.0, 0.6),
                         fx([t(30), t(40)], "brass_dust", "feet", every=0.1, ground=1, count=4, spread=0.4, speed=0.1)],
        "lock_windup": [snd([0, t(38)], TICK, 1.5, 1.5) | {"every": 0.25},
                        fx([t(10), t(38)], "amber_trace", "dial", every=0.2, count=2, spread=0.4)],
        "lock_clunk": [snd(0, CLUNK, 3.0, 0.4), fx(0, "stopped_ring", "hood", count=1),
                       fx(0, "pallet_spark", "anchors", count=8, spread=0.3, speed=0.2)],
        "lock_release": [snd(0, "minecraft:block.iron_door.open", 2.0, 0.7), fx(0, "amber_trace", "bob", count=6, spread=0.3)],
        "set_strike": [fx([0, t(15)], "amber_trace", "anchor_r", every=0.05, count=2, spread=0.2)],
        "mount_arbor": [snd(t(70), CLUNK, 3.0, 0.5), fx(t(70), "brass_dust", "feet", ground=1, ring=2.4, count=24, speed=0.2)],
        "tooth_rain": [snd(t(8), "minecraft:block.grindstone.use", 2.0, 1.6),
                       fx(t(18), "pallet_spark", "wheel", count=16, spread=2.0, up=0.3)],
        "striking_hour": [snd([t(6), t(58)], "minecraft:block.bell.use", 3.0, 0.5) | {"every": 0.25},
                          fx([t(6), t(58)], "stopped_ring", "hood", every=0.25, count=1)],
        "split_second": [snd(0, "minecraft:block.chain.break", 2.5, 0.5), fx(t(8), "pallet_spark", "wheel", count=12, spread=1.0)],
        "stagger": [snd(0, CLUNK, 2.0, 0.6), fx(t(2), "pallet_spark", "bob", count=8, spread=0.3, speed=0.2)],
        "stop": [snd(t(10), CLUNK, 3.0, 0.35), fx(t(10), "stopped_ring", "anchor_r", count=1)],
        "swing_through": [snd(t(10), "minecraft:entity.player.attack.sweep", 2.0, 0.4), fx(t(12), "pallet_spark", "bob", count=16, spread=0.4, speed=0.25)],
        "death": [snd(0, "minecraft:block.grindstone.use", 3.0, 0.5), snd(t(40), "minecraft:block.chain.break", 2.5, 0.4),
                  fx([0, t(80)], "pallet_spark", "wheel", every=0.3, count=2, spread=1.5),
                  fx([t(60), t(98)], "brass_dust", "hood", every=0.25, count=2, spread=1.0),
                  snd(t(90), "minecraft:block.bell.resonate", 2.0, 0.5)]}}


# The anchors hang a hand's breadth from the legs: every clip carries the arms 8 degrees further out than the model's
# rest, so a stride or a crouch never brings a thigh into a hanging pallet (and the self-collision pass never turns a
# thigh to clear it, which slid the planted feet).
SPLAY = {b: v for b, v in merge(arm("left", out=8), arm("right", out=8)).items() if b.endswith("upper_arm")}


def splayed(clip: dict) -> dict:
    for k in clip.get("keys", []):
        k["pose"] = merge(k["pose"], SPLAY)
    return clip


def finishers(clips: dict) -> tuple[dict, dict]:
    """Stopped, its finisher (EscapementFinisher: seize 10, kill 12): the lock winds up (the mark), the anchor stops
    the player dead (the seize), and the pendulum swings through them (the kill); broken, the lock lets go."""
    return fin.chain(clips, mark=("lock_windup", 0.0, s(30)), seize=("stop", 0.0, s(10)),
                     kill=("swing_through", 0.0, s(30)), kill_impact=s(12), release=fin.at(clips["lock_release"], s(4)),
                     broken=("lock_release", 0.0, s(6)), labels=("the anchor stops them", "the pendulum swings through"))


def main() -> None:
    choreo = {"_doc": "Written by escapement_moves.py; edit that, not this.", "model": MODEL, "fps": 20,
              "springs": springs(), "clips": {name: splayed(fn()) for name, fn in CLIPS.items()}}
    made, windows = finishers(choreo["clips"])
    choreo["clips"].update(made)
    fx = effects()
    fx["clips"] = fin.with_windows(fx["clips"], windows)
    # Its shins break at the knee (EscapementRig's zones): down on a knee it hobbles and crutches on an anchor, both
    # gone it drags on its knees, and from the ground it brings both anchors down before it (kneel.py, #2093).
    kneel.apply(choreo, MODEL)
    for data, path in ((choreo, MODEL + ".choreo.json"), (fx, MODEL + ".effects.json")):
        with open(os.path.join(HERE, path), "w") as f:
            json.dump(data, f, indent=1)
            f.write("\n")
    print(f"{MODEL}: {len(choreo['clips'])} clips, effects for {len(fx['clips'])}")


if __name__ == "__main__":
    main()
