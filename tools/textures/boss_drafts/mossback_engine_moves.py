#!/usr/bin/env python3
"""The Mossback Engine's clips, one function each (the toolkit, signs and clip list are in mossback_engine_clips.py).

Server timings each clip is built on are its ``marks`` (the plan's ticks): what the server does on that frame.
"""
from __future__ import annotations

import math

from mossback_engine_clips import (FACE, STACK_DROP, TAIL_UP, all_legs, buried, curled, folded, grounded, keyed,
                                   leg_pose, lit, low_point, r3, sampled, smooth, spine, stacks_in)
from mossback_engine_rig import LIFT

BPM = 132  # B05, The Mossback Engine: 6/8 at 132
SHELLS = [f"plate{n}_shell" for n in range(1, 6)]
TRIPODS = (("l2", "r3", "l4"), ("r2", "l3", "r4"))
BURN = (("moss3",), ("moss2", "moss4"), ("moss1", "moss5"), ("moss_head", "moss_tail"))  # the middle out
TUFT_SINK = 3.3  # moss tufts on the rim press this far into the ground when it is curled
SHOWING = 9.0  # buried, the whistles and the tops of their pipes stand this far out of the floor
MOUND = 24.0  # asleep, this much of the mossy ball stands out of its mound
RISE = 4.0  # the lock pushes the whistles this much further out


def blip(t: float, at: float, width: float) -> float:
    return math.exp(-(((t - at) / width) ** 2))


def wave(t: float, period: float, phase: float = 0.0) -> float:
    return math.sin(2 * math.pi * t / period + phase)


def ramp(t: float, a: float, b: float) -> float:
    return smooth((t - a) / (b - a))


def merge(*poses: dict) -> dict:
    out: dict = {}
    for p in poses:
        out.update(p)
    return out


def springs() -> dict:
    trail = {"except": ["gyre"]}  # a spin wraps 360 at the loop: no lag from that
    out = {}
    for side in ("l", "r"):
        out[f"antenna_{side}"] = {"driver": "head", "stiffness": 70, "damping": 6, "gain": 0.1, "limit": 18, **trail}
        out[f"antenna_{side}_tip"] = {"driver": f"antenna_{side}", "stiffness": 50, "damping": 5, "gain": 0.12,
                                      "limit": 24, **trail}
        out[f"cap_{side}"] = {"driver": "tail", "stiffness": 160, "damping": 9, "gain": 0.05, "limit": 14,
                              "axes": [1, 0, 0], "except": ["exhaust", "death", "dock", "gyre", "lock", "tunnel"]}
    return out


# -- standing --------------------------------------------------------------------------------------------------------

def idle(t: float) -> dict:
    """2 s: antennae sway, the plates rise half a pixel in turn front to back, the dials pulse and their needles
    twitch, a whistle lid ticks."""
    pose = {"body": {"rotation": r3([0, 0, 0.6 * wave(t, 2.0)]), "position": r3([0, 0.3 * wave(t, 1.0), 0])},
            "head": r3([1.2 * wave(t, 2.0, 0.8), 2.5 * wave(t, 2.0, 1.6), 0]),
            "antenna_l": r3([4 * wave(t, 2.0), 10 * wave(t, 2.0, 0.4), 0]),
            "antenna_r": r3([4 * wave(t, 2.0, 1.1), -10 * wave(t, 2.0, 1.7), 0]),
            "lamps": {"scale": r3([1 + 0.05 * (0.5 + 0.5 * wave(t, 1.0))] * 3)},
            "needle_l": r3([0, 0, 6 * wave(t, 0.7) + 10 * blip(t, 1.1, 0.06)]),
            "needle_r": r3([0, 0, -5 * wave(t, 0.9, 1) - 10 * blip(t, 0.4, 0.06)]),
            "cap_l": r3([-12 * blip(t, 0.5, 0.05), 0, 0]), "cap_r": r3([-12 * blip(t, 1.5, 0.05), 0, 0])}
    for i, shell in enumerate(SHELLS):
        pose[shell] = {"position": r3([0, 0.5 * blip((t - 0.25 * i) % 2.0, 0.4, 0.18), 0])}
    pose.update(leg_pose(lambda leg, s, n: (6 * blip(t, 0.7 if leg == "l3" else 1.7, 0.12) if leg in ("l3", "r2") else 0,
                                            0, 4 * blip(t, 0.7, 0.12) if leg == "l3" else 0, 0)))
    return pose


STEP = 0.2  # a leg's whole cycle, seconds: it patters, five cycles to the clip
WALK = 5 * STEP  # the walk loop's length
STANCE = 0.6  # the share of a cycle a foot is planted
REACH = 7.0  # the hip's swing either way. The foot is 19 px out, so a stance carries it 4.6 px back in 0.12 s:
# 38 px/s as posed (some 30 once the pass that turns it clear of itself has run) against the 40.6 px/s the body covers
# (MOVEMENT_SPEED 0.24), where the old 1 s cycle gave 14 px/s and skated. A wider swing puts each thigh through the cog
# beside it (8 px out, 1 px to spare), and that pass then lifts the planted feet; so the step is short and quick.


def walk(t: float) -> dict:
    """1 s, five leg cycles: a ripple from the front legs back on each side, the sides half a step apart; the body
    bobs a third of a pixel."""
    start = {2: 0.0, 3: 1 / 3, 4: 2 / 3}

    def leg(name, s, n):
        phase = (t / STEP - start[n] - (0.5 if s < 0 else 0.0)) % 1.0
        if phase < 1 - STANCE:  # swing: up and forward
            u = phase / (1 - STANCE)
            # the foot comes up at the hip and the knee together: more than 6 at the hip lifts its housing into the
            # band and cogs over it, more than 12 at the knee folds the pole onto the animal's own knee under it
            return (6 * math.sin(math.pi * u), -REACH + 2 * REACH * smooth(u), 12 * math.sin(math.pi * u),
                    10 * math.sin(math.pi * u))
        return 0.0, REACH - 2 * REACH * (phase - (1 - STANCE)) / STANCE, 0.0, 0.0  # stance: planted, sweeping back

    # the body's bob and roll are small: the legs hang from it, and more lifts the planted feet off the floor
    pose = {"body": {"rotation": r3([0.3 * wave(t, STEP), 0, 0.4 * wave(t, WALK)]),
                     "position": r3([0, 0.15 + 0.15 * wave(t, STEP), 0])},
            "head": r3([1.0 * wave(t, STEP, 0.6), 1.5 * wave(t, WALK, 0.5), 0])}
    for i, shell in enumerate(SHELLS):
        pose[shell] = {"position": r3([0, 0.35 * (0.5 + 0.5 * wave(t, STEP, -0.7 * i)), 0])}
    pose.update(leg_pose(leg))
    return pose


# -- the burrow ------------------------------------------------------------------------------------------------------

def underground(geo: dict, rise: float = 0.0, lean: float = 0.0) -> dict:
    """Curled with its tail up, under the floor: the whistles out (``rise`` more for the lock), leaning ``lean``."""
    base = buried(geo, merge(curled(1.0, TAIL_UP), {"stacks": {"rotation": [0, 0, 0], "position": [0, 0, 0]}}), SHOWING)
    return merge(base, {"stacks": {"rotation": r3([-lean, 0, 0]), "position": r3([0, rise, 0])}})


def depth(geo: dict) -> float:
    return underground(geo)["root"]["position"][1]


def dig(geo: dict, t: float) -> dict:
    """1 s (the plan's curl, 20 ticks): it rears as the drill spins up (0.22 s), plunges nose first and screws itself
    into the floor, curling and turning over as it goes, until only its whistles show."""
    rear = ramp(t, 0.0, 0.22) * (1 - ramp(t, 0.22, 0.4))
    plunge = ramp(t, 0.22, 0.5)
    u = ramp(t, 0.3, 0.85)
    pose = curled(u, TAIL_UP * ramp(t, 0.4, 0.9))
    pose["body"]["rotation"] = r3([-16 * rear + 45 * plunge * (1 - u), 0, 0])
    pose["drill"] = {"rotation": r3([0, 0, 1080 * t * t]), "position": [0, 0, 0]}
    pose["stacks"] = stacks_in(u * (1 - ramp(t, 0.8, 1.0)))
    pose["needle_l"] = pose["needle_r"] = r3([0, 0, 50 * rear])
    pose["root"] = {"rotation": [0, 0, 0], "position": r3([0, depth(geo) * ramp(t, 0.28, 1.0) + 3 * rear, 0])}
    return pose


def lock(geo: dict, t: float) -> dict:
    """1 s, held: under the floor the whistles push up (0.3 s) and shriek with the lock (0.5 s): the lane is fixed."""
    pose = underground(geo, RISE * ramp(t, 0.1, 0.3))
    pose["root"]["position"][1] = round(depth(geo), 3)
    shriek = ramp(t, 0.47, 0.52)
    for i, side in enumerate(("l", "r")):
        pose[f"cap_{side}"] = r3([-55 * shriek + 8 * shriek * wave(t, 0.06, i * 2), 0, 0])
        pose[f"whistle_{side}"] = r3([1.5 * shriek * wave(t, 0.05, i), 0, 1.5 * shriek * wave(t, 0.07, i)])
    return pose


def tunnel(geo: dict, t: float) -> dict:
    """0.5 s loop: the whistles plough through the floor, leaning back, lids fluttering (the server moves it)."""
    pose = underground(geo, RISE, 15 + 3 * wave(t, 0.25))
    pose["root"]["position"][1] = round(depth(geo) + 0.5 * wave(t, 0.125), 3)
    for i, side in enumerate(("l", "r")):
        pose[f"cap_{side}"] = r3([-40 + 10 * wave(t, 0.1, i * 2), 0, 0])
    return pose


def erupt(geo: dict, t: float, flip: bool) -> dict:
    """It bursts up out of the floor (0.25 s), uncurls in the air and lands at 0.45 s: on its feet and dazed, or
    tumbled sideways onto its back (``flip``: a pier's footing stopped it)."""
    up = ramp(t, 0.0, 0.25)
    u = ramp(t, 0.12, 0.42)
    pose = curled(1 - u, TAIL_UP * (1 - ramp(t, 0.05, 0.35)))
    pose["stacks"] = stacks_in(up * (1 - u), RISE * (1 - up))
    pose["drill"] = {"rotation": r3([0, 0, 900 * t * (1 - u)]), "position": [0, 0, 0]}
    if flip:
        pose["root"] = {"rotation": r3([0, 0, 180 * ramp(t, 0.12, 0.45)])}
    land = grounded(geo, pose)["root"]["position"][1]
    hop = 12 * math.sin(math.pi * min(1.0, t / 0.45)) if t < 0.45 else -1.5 * math.sin(math.pi * min(1.0, (t - 0.45) / 0.12))
    pose["root"] = {"rotation": r3([0, 0, 180 * ramp(t, 0.12, 0.45) if flip else 0]),
                    "position": r3([0, depth(geo) * (1 - up) + (land + hop) * up, 0])}
    if flip and t > 0.3:
        drawn = {k: v["scale"] for k, v in pose.items() if k.startswith("leg_") and isinstance(v, dict) and "scale" in v}
        pose.update(kicking(t, ramp(t, 0.3, 0.5)))
        for k, scale in drawn.items():  # still coming out of the ring: kicking, at the size they have grown to
            pose[k] = {"rotation": pose[k], "scale": scale}
    if not flip and t > 0.5:
        daze = math.exp(-(t - 0.5) * 2.5)
        # a nod and a small shake: the head is as wide as the plate behind it, and a wide shake put its band through that
        pose["head"] = r3([6 * daze + 4 * daze * wave(t - 0.5, 0.45), 5 * daze * wave(t - 0.5, 0.3), 2 * daze * wave(t - 0.5, 0.45)])
        pose["needle_l"] = r3([0, 0, 40 * daze * wave(t, 0.2)])
        pose["needle_r"] = r3([0, 0, -40 * daze * wave(t, 0.23)])
    return pose


def gyre(t: float) -> dict:
    """0.5 s: curled, spinning in place against the wall, leaning and juddering (Dissonant)."""
    pose = lit(curled(1.0, FACE - 10 + 720 * t))
    pose["root"] = {"rotation": r3([0, 0, 5 * wave(t, 0.5)]), "position": r3([0, 0.6 * abs(wave(t, 0.25)), 0])}
    return pose


# -- on its back -----------------------------------------------------------------------------------------------------

def kicking(t: float, amount: float = 1.0, rate: float = 2.0) -> dict:
    """Legs kicking at the sky in pairs, front to back (it lies on its back: lift < 0 reaches skyward)."""
    def leg(name, s, n):
        ph = 2 * math.pi * rate * t - (n - 2) * 2.1 + (math.pi if s < 0 else 0.0)
        # kept short of the bands and cogs its hips sit between (#3096)
        # the knee folds no further than 8, where the pole meets the animal's own knee under it: the kick is the
        # shin thrown out and drawn back
        return (amount * (-6 + 6 * math.sin(ph)), amount * 4 * math.sin(ph + 1.2),
                amount * (-8 + 16 * math.sin(ph + 0.6)), 0.0)
    return leg_pose(leg)


def on_back(geo: dict, t: float, rock: float = 4.0) -> dict:
    """1 s loop: on its back, legs kicking in pairs, the heart to the sky, the needles thrashing."""
    pose = merge(kicking(t), {"root": {"rotation": r3([0, 0, 180 + rock * wave(t, 1.0)])},
                              "head": r3([-3 + 3 * wave(t, 0.5), 3 * wave(t, 1.0, 0.4), 0]),
                              "antenna_l": r3([20 * wave(t, 0.35), 15 * wave(t, 0.5), 0]),
                              "antenna_r": r3([20 * wave(t, 0.35, 1.3), -15 * wave(t, 0.5, 0.8), 0]),
                              "needle_l": r3([0, 0, 50 * wave(t, 0.25)]), "needle_r": r3([0, 0, -50 * wave(t, 0.3, 1)])})
    return grounded(geo, pose)


def right_itself(geo: dict, t: float) -> dict:
    """0.7 s: it heaves onto its side (0.35 s), then over onto its feet (0.6 s), and settles."""
    turn = 180 - 90 * smooth(t / 0.35) - 90 * ramp(t, 0.35, 0.6)
    pose = merge(kicking(0.0, 1 - smooth(t / 0.55)), {"root": {"rotation": r3([0, 0, turn])}})
    if 0.2 < t < 0.6:  # the legs on the side it rolls onto push out to catch it
        push = math.sin(math.pi * (t - 0.2) / 0.4)
        pose.update(leg_pose(lambda leg, s, n: (-15 * push if s > 0 else 6 * push, 0, -15 * push, 0)))
    pose = grounded(geo, pose)
    if t > 0.6:
        pose["body"] = {"rotation": [0, 0, 0], "position": r3([0, -1.5 * math.sin(math.pi * (t - 0.6) / 0.1), 0])}
    return pose


# -- blows -----------------------------------------------------------------------------------------------------------

# The rear is the whole body's pitch: a plate bends back on the next only as far as their shells leave room (4, 5),
# and the hips turn no further than the bands and cogs they sit between (4).
REAR = merge({"body": {"rotation": [-22, 0, 0], "position": [0, 4.5, 2]}, "plate2": [-5, 0, 0], "plate1": [-4, 0, 0],
              "head": [-6, 0, 0], "plate5": [4, 0, 0], "tail": [6, 0, 0], "scoop": [-3, 0, 0],
              "needle_l": [0, 0, 40], "needle_r": [0, 0, -40]},
             leg_pose(lambda leg, s, n: {2: (4, 4, -24, 10), 3: (4, 3, 8, 0), 4: (-5, -4, -5, 0)}[n]))
GRIND = merge(REAR, {"body": {"rotation": [-23, 0, 0.8], "position": [0, 4.8, 2.2]},
                     "drill": {"rotation": [0, 0, 120], "position": [0, 0, 0]}})
SLAM = merge({"body": {"rotation": [6, 0, 0], "position": [0, -2, -3]}, "plate2": [5, 0, 0], "plate1": [4, 0, 0],
              "head": [12, 0, 0], "scoop": [4, 0, 0], "needle_l": [0, 0, 70], "needle_r": [0, 0, -70],
              "drill": {"rotation": [0, 0, 300], "position": [0, 0, 0]}},
             leg_pose(lambda leg, s, n: (-5, 8, 8, 0) if n == 2 else (0, 0, 0, 0)))
SETTLE = merge(SLAM, {"body": {"rotation": [4, 0, 0], "position": [0, -1.2, -2.5]}, "head": [8, 0, 0],
                      "drill": {"rotation": [0, 0, 360], "position": [0, 0, 0]}})
CROUCH = {"body": {"rotation": [3, 0, 0], "position": [0, -1.5, -1]}, "head": [5, 0, 0]}
SLAM_MARK = "The front comes down (SLAM 30): 3.5 wide, from its middle to 2 past its head"


def slam(geo: dict) -> dict:
    """2 s: it rears (26 ticks; the heart shows), grinds, and slams (tick 30), then recovers. Every pose rests on
    the floor (#3096: the rear and the slam sank 15 px)."""
    def g(pose: dict) -> dict:
        return grounded(geo, pose)
    return keyed(2.0, [(0.0, "linear", {}), (0.25, "in_out", g(CROUCH)), (1.05, "in_out", g(REAR)),
                       (1.3, "in_out", g(GRIND)), (1.5, "in_cubic", g(SLAM)), (1.62, "out", g(SETTLE)),
                       (2.0, "in_out", {})],
                 marks=[{"t": 1.5, "label": SLAM_MARK, "ring": [2.5, 2.5]}])


def double_slam(geo: dict, turn: float) -> dict:
    """3 s: a slam (tick 30), a 90 degree turn on shuffling feet with a grind (16), a second slam (tick 50). Every
    pose rests on the floor (#3096)."""
    def turned(pose: dict, a: float) -> dict:
        return grounded(geo, {**pose, "root": {"rotation": [0, a, 0], "position": [0, 0, 0]}}) if pose else \
            {"root": {"rotation": [0, a, 0], "position": [0, 0, 0]}}
    half = merge(REAR, {"body": {"rotation": [-10, 0, 0], "position": [0, 2.5, 1]}, "plate2": [-5, 0, 0],
                        "head": [-8, 0, 0]}, leg_pose(lambda leg, s, n: (4, 4, -14, 5) if n == 2 else (0, 0, 0, 0)))
    step_a = merge(SETTLE, all_legs(6, 0, 12, 0, only=TRIPODS[0]))
    step_b = merge(SETTLE, all_legs(6, 0, 12, 0, only=TRIPODS[1]))
    return keyed(3.0, [(0.0, "linear", {}), (0.25, "in_out", turned(CROUCH, 0.0)), (1.05, "in_out", turned(REAR, 0.0)),
                       (1.3, "in_out", turned(GRIND, 0.0)), (1.5, "in_cubic", turned(SLAM, 0.0)),
                       (1.62, "out", turned(SETTLE, 0.0)), (1.8, "in_out", turned(step_a, turn * 0.4)),
                       (2.02, "in_out", turned(step_b, turn * 0.85)), (2.3, "in_out", turned(half, turn)),
                       (2.5, "in_cubic", turned(SLAM, turn)), (2.62, "out", turned(SETTLE, turn)),
                       (3.0, "in_out", turned({}, turn))],
                 marks=[{"t": 1.5, "label": SLAM_MARK, "ring": [2.5, 2.5]},
                        {"t": 2.5, "label": "The second slam, on its new front (SLAM 50); its impact sows a ring of "
                                            "sprouts"},
                        {"t": 3.0, "label": "The server turns its yaw 90 degrees as the clip ends (_r turns toward "
                                            "file -x, its right)"}])


def stamp() -> dict:
    """0.5 s: all six feet lift 3 px and stamp at once (tick 7)."""
    up = merge(all_legs(10, 0, 12, 4), {"body": {"rotation": [0, 0, 0], "position": [0, 1.5, 0]}})
    down = merge(all_legs(-3, 0, -2, 0), {"body": {"rotation": [0, 0, 0], "position": [0, -1.5, 0]}},
                 {s: {"position": [0, -0.6, 0]} for s in SHELLS})
    return keyed(0.5, [(0.0, "linear", {}), (0.25, "out", up), (0.31, "linear", up), (0.36, "in_cubic", down),
                       (0.5, "out", {})],
                 marks=[{"t": 0.35, "label": "The six feet come down (STAMP 7); sprouts appear 30 ticks later",
                         "ring": [0.0, 9.0]}])


def cog_toss(two: bool) -> dict:
    """1 s: the head dips, a cog (two) rises onto the scoop with a clank, and at 0.75 s (tick 15) it flicks."""
    cogs = {"cog_a": -8.0, "cog_b": 8.0} if two else {"cog_a": 0.0}

    def at(rise: float, spin: float, fly: float = 0.0, scale: float = 1.0) -> dict:
        return {n: {"rotation": r3([spin, yaw * fly, 0]), "position": r3([0, 14 * fly, -9 * rise - 26 * fly]),
                    "scale": r3([scale] * 3)} for n, yaw in cogs.items()}
    dip = {"head": [12, 0, 0], "plate1": [4, 0, 0], "plate2": [2, 0, 0], "scoop": [-6, 0, 0],
           "body": {"rotation": [3, 0, 0], "position": [0, -1, -1]}}
    wind = merge(dip, {"head": [16, 0, 0], "scoop": [-10, 0, 0]})
    flick = {"head": [-14, 0, 0], "scoop": [-35, 0, 0], "plate1": [-4, 0, 0],
             "body": {"rotation": [-3, 0, 0], "position": [0, 0.5, 0.5]}}
    return keyed(1.0, [(0.0, "linear", {}), (0.3, "in_out", merge(dip, at(0.5, 90, scale=0.25))),  # small through the head's front
                      
                       (0.5, "out_back", merge(dip, at(1.0, 180))), (0.72, "in_out", merge(wind, at(1.0, 200))),
                       (0.75, "out", merge(flick, at(1.0, 360, 0.6, 0.7))),
                       (0.8, "linear", merge(flick, at(1.0, 450, 1.0, 0.0))),
                       (0.95, "step", merge(flick, at(0.0, 0, 0.0, 0.0))), (1.0, "in_out", {})],
                 marks=[{"t": 0.75, "label": "The cog leaves the scoop (COG_TOSS 15): the server throws it"}])


def exhaust(t: float) -> dict:
    """2.25 s: the stacks swivel back 70 degrees (0.6 s) and the whistle lids chatter, the whistle rising; at 1.25 s
    (tick 25) they blow, for 20 ticks; then back."""
    back = smooth(t / 0.6) * (1 - ramp(t, 2.0, 2.25))
    pose = {"stacks": r3([-70 * back, 0, 0]),
            "body": {"rotation": r3([3 * back, 0, 0]), "position": r3([0, -0.5 * back, 0])}}
    blowing = 1.25 <= t < 2.05
    for i, side in enumerate(("l", "r")):
        chatter = -(8 + 14 * (0.5 + 0.5 * wave(t, 0.09, i * math.pi))) * ramp(t, 0.5, 0.7) if 0.5 < t < 1.25 else 0
        pose[f"cap_{side}"] = r3([-80 * ramp(t, 1.25, 1.3) * (1 - ramp(t, 2.0, 2.2)) if t >= 1.25 else chatter, 0, 0])
        if blowing:
            pose[f"whistle_{side}"] = r3([2.5 * wave(t, 0.06, i), 0, 2 * wave(t, 0.05, i + 1)])
    if blowing:
        pose["body"]["position"] = r3([0, -0.5 * back, -1.5 * math.exp(-(t - 1.25) * 6)])
    return pose


# -- set pieces ------------------------------------------------------------------------------------------------------

def dock(t: float) -> dict:
    """5 s: it settles astride the plinth (body up 4, legs pushed down to the floor), its heart in the frame; the gears
    whine and the moss burns off from the middle plate out; at 4.5 s it rises off. Drawn on the arena floor."""
    sit = smooth(t / 0.6) * (1 - ramp(t, 4.5, 5.0))
    pose = merge(all_legs(-12 * sit, 0, -3 * sit, 0),
                 {"body": {"rotation": r3([0, 0, 0.5 * math.sin(40 * t) * sit if t > 0.6 else 0]),
                           "position": r3([0, 4 * sit, 0])},
                  "needle_l": r3([0, 0, 80 * ramp(t, 0.6, 4.0) + 4 * math.sin(30 * t)]),
                  "needle_r": r3([0, 0, -80 * ramp(t, 0.6, 4.0) - 4 * math.sin(33 * t)])})
    for i, group in enumerate(BURN):
        start = 0.8 + 0.7 * i
        for name in group:
            u = ramp(t, start, start + 0.7)
            shake = 2.5 * math.sin(55 * t + i) if 0 < u < 1 else 0.0
            pose[name] = {"rotation": r3([shake, 0, shake * 0.5]), "scale": r3([1 - u] * 3)}
    pose["cap_l"] = r3([-35 * blip(t, 3.9, 0.12), 0, 0])
    pose["cap_r"] = r3([-35 * blip(t, 4.05, 0.12), 0, 0])
    return pose


def shed_plates(t: float) -> dict:
    """1 s (Dissonant): plates 1 and 5 rattle, tear off and fall to either side; the server spawns them at 0.85 s."""
    rattle = 3 * math.sin(60 * t) * (1 - ramp(t, 0.35, 0.4))
    pose = {"body": {"rotation": r3([0, 0, 1.5 * math.sin(45 * t)]), "position": r3([0, -0.5 * smooth(t / 0.3), 0])}}
    for name, side in (("plate1_shell", 1), ("plate5_shell", -1)):
        u = ramp(t, 0.35, 0.85)
        # Up off the living back and over the cogs first (11 px), out past the legs, and only then over onto its edge; it
        # comes down to the floor and no further (the old arc took it 20 px under).
        pose[name] = {"rotation": r3([rattle, 0, -side * 110 * ramp(t, 0.66, 0.85)]),
                      "position": r3([side * 58 * ramp(t, 0.4, 0.68), 11 * smooth(t / 0.4) + 10 * u - 23 * u * u, 0]),
                      "scale": r3([1 - ramp(t, 0.85, 0.95)] * 3)}
    return pose


def death(geo: dict, t: float) -> dict:
    """2 s, held: it lurches, topples over onto its back, kicks weakly, and folds its legs as the heart runs down; the
    drill spins down and the needles fall to nothing."""
    lurch = smooth(t / 0.3)
    over = ramp(t, 0.3, 0.9)
    fold = ramp(t, 1.4, 2.0)
    weak = ramp(t, 0.9, 1.1) * (1 - ramp(t, 1.2, 1.8))
    pose = merge(kicking(t, weak, 1.2) if t > 0.9 else all_legs(-6 * lurch, 0, 10 * lurch, 0),
                 {"root": {"rotation": r3([4 * lurch * (1 - over), 0, -6 * lurch + 186 * over])},
                  "head": r3([8 * lurch + 4 * fold, 0, 0]), "stacks": r3([25 * fold, 0, 0]),
                  "antenna_l": r3([30 * fold + 10 * lurch, 0, 0]), "antenna_r": r3([30 * fold + 10 * lurch, 0, 0]),
                  "cap_l": r3([-40 * fold, 0, 0]), "cap_r": r3([-30 * fold, 0, 0]),
                  "drill": {"rotation": r3([0, 0, 540 * (1 - math.exp(-t * 1.5))]), "position": [0, 0, 0]},
                  "needle_l": r3([0, 0, 30 - 70 * ramp(t, 0.2, 1.6)]), "needle_r": r3([0, 0, -30 + 70 * ramp(t, 0.2, 1.6)])})
    if fold > 0:
        pose.update(all_legs(-20 * fold, 0, 12 * fold, 0))
    pose = grounded(geo, pose)
    if 0.9 < t < 1.3:
        bounce = 3 * math.exp(-(t - 0.9) * 8) * abs(math.sin((t - 0.9) * 16))
        pose["root"]["position"][1] = round(pose["root"]["position"][1] + bounce, 3)
    return pose


def summon(geo: dict, b: float) -> dict:
    """11 beats of B05 (5 s, the wake's 100 ticks), in beats. Asleep it is a mossy ball half sunk in its mound, tail
    up. It ticks (beats 1, 1.75), the whistles push up through the moss and shriek (2 to 3.4), it heaves out of the
    ground rolling back onto its belly (3.4 to 5), unrolls from its ends inward (5 to 7.6), unfolds its legs and
    stands (6 to 8), unfurls its antennae (8), and lifts its head as its gauges kick and its drill revs (9.5)."""
    out = ramp(b, 3.4, 5.0)
    roll_back = TAIL_UP * (1 - ramp(b, 3.6, 5.0))
    curl = {"head": 1 - ramp(b, 5.0, 6.4), "tail": 1 - ramp(b, 5.0, 6.4), "plate1": 1 - ramp(b, 5.6, 7.0),
            "plate5": 1 - ramp(b, 5.6, 7.0), "plate2": 1 - ramp(b, 6.2, 7.6), "plate4": 1 - ramp(b, 6.2, 7.6)}
    pose = spine(1.0)
    for name, c in curl.items():
        pose[name] = r3([v * c for v in pose[name]])
    mean = sum(curl.values()) / len(curl)
    pose.update(folded(1 - ramp(b, 6.0, 8.0)))
    fa = folded(1 - ramp(b, 8.0, 9.3))
    for k in ("antenna_l", "antenna_r", "antenna_l_tip", "antenna_r_tip", "scoop", "drill"):
        pose[k] = fa[k]
    whistles = ramp(b, 2.0, 3.0) * (1 - ramp(b, 3.6, 4.4))  # up through the moss, and drawn in as it rolls over
    stacks_out = whistles if b < 7 else ramp(b, 8.4, 9.2)
    pose["stacks"] = stacks_in(1 - stacks_out, 2 * blip(b, 3.0, 0.2) + 1.5 * blip(b, 9.2, 0.2))
    tick = 0.8 * (blip(b, 1.0, 0.08) + blip(b, 1.75, 0.08))
    stand = 2 * math.sin(math.pi * min(1.0, max(0.0, (b - 7.6) / 0.7))) if b > 7.6 else 0.0
    pose["body"] = {"rotation": [0, 0, 0], "position": r3([0, LIFT * smooth(mean) + tick + stand, 0])}
    pose["wheel"] = r3([roll_back, 0, 0])
    pose["head"] = r3([pose["head"][0] - 10 * math.sin(math.pi * min(1.0, max(0.0, (b - 9.5) / 1.2))), 0, 0])
    if b > 9.4:
        pose["drill"] = {"rotation": r3([0, 0, 720 * ramp(b, 9.5, 10.8)]), "position": [0, 0, 0]}
    for i, side in enumerate(("l", "r")):
        pose[f"cap_{side}"] = r3([-60 * blip(b, 2.9 + 0.15 * i, 0.25) - 50 * blip(b, 9.3 + 0.15 * i, 0.2), 0, 0])
        pose[f"needle_{side}"] = r3([0, 0, (1 if side == "l" else -1) * 70 * blip(b, 9.9 + 0.2 * i, 0.3)])
    pose["lamps"] = {"scale": r3([1 + 0.15 * blip(b, 10.2, 0.3)] * 3)}
    for cog in ("cog_a", "cog_b"):  # the cogs grow back in the head once the scoop is out
        pose[cog] = {"scale": r3([ramp(b, 9.3, 9.8)] * 3)}
    asleep = buried(geo, {**pose, "wheel": r3([TAIL_UP, 0, 0])}, MOUND)["root"]["position"][1]
    hop = 8 * math.sin(math.pi * out) if 0 < out < 1 else 0.0
    sink = -TUFT_SINK - low_point(geo, pose)
    pose["root"] = {"rotation": [0, 0, 0], "position": r3([0, asleep * (1 - out) + (max(0.0, sink) + hop) * out, 0])}
    return pose


def whirr() -> dict:
    """The ambient loop on its own controller: the heart gear and the joint cogs turn, 3 s a turn (faster as it is
    hurt); neighbouring cogs turn opposite ways."""
    def at(f: float) -> dict:
        pose = {"heart": [0, 360 * f, 0]}
        for side in ("l", "r"):
            for i in range(1, 7):
                pose[f"cog_{side}{i}"] = [(1 if i % 2 else -1) * 360 * f, 0, 0]
        return pose
    return keyed(3.0, [(0.0, "linear", at(0.0)), (1.5, "linear", at(0.5)), (3.0, "linear", at(1.0))], True)


# -- Rolled, its finisher, and its flinch (#3096) --------------------------------------------------------------------

ROLL = FACE + 20  # curled round its catch, the gauges turned down on them


def rolled(geo: dict, u: float, face: float, extra: dict | None = None) -> dict:
    """Curled ``u`` of the way round what it holds, resting on the floor."""
    return grounded(geo, lit(curled(u, face, extra), u))


def mixed(a: dict, b: dict, w: float) -> dict:
    """Pose ``a`` carried ``w`` of the way to ``b``, channel by channel (a bone one of them lacks is at rest there)."""
    def channels(v) -> dict:
        return {"rotation": v} if isinstance(v, list) else v
    out = {}
    for bone in sorted(set(a) | set(b)):
        ca, cb = channels(a.get(bone, {})), channels(b.get(bone, {}))
        rest = {"scale": [1, 1, 1]}
        out[bone] = {k: r3([x + (y - x) * w for x, y in zip(ca.get(k, rest.get(k, [0, 0, 0])),
                                                            cb.get(k, rest.get(k, [0, 0, 0])))])
                     for k in sorted(set(ca) | set(cb))}
    return out


def finisher_mark(geo: dict) -> dict:
    """1 s, held: it rears over the marked player, its heart showing, the drill grinding (the crimson ring fills)."""
    return keyed(1.0, [(0.0, "linear", {}), (0.25, "in_out", grounded(geo, CROUCH)), (0.8, "in_out", grounded(geo, REAR)),
                       (1.0, "in_out", grounded(geo, GRIND))], "hold")


def finisher_seize(geo: dict, t: float) -> dict:
    """0.6 s, held: its front comes down over them and it rolls shut round them (SEIZE 12, the last frame)."""
    u = ramp(t, 0.0, 0.55)
    pose = lit(curled(u, ROLL * u), u)
    if t < 0.25:  # out of the rear the mark left it in
        pose = mixed(GRIND, pose, smooth(t / 0.25))
    return grounded(geo, pose)


def finisher_kill(geo: dict, t: float) -> dict:
    """1 s: rolled shut, it grinds: the wheel works back and forth, juddering, and bears down (KILL 14)."""
    work = 14 * wave(t, 0.2) * ramp(t, 0.0, 0.3) * (1 - ramp(t, 0.75, 1.0))
    pose = rolled(geo, 1.0, ROLL + work)
    bear = blip(t, 0.7, 0.06)
    pose["root"] = {"rotation": r3([0, 0, 2.5 * wave(t, 0.1)]), "position": pose["root"]["position"]}
    pose["drill"] = {"rotation": r3([0, 0, 720 * t]), "position": [0, 0, 0]}
    pose["needle_l"] = r3([0, 0, 40 + 30 * bear])
    pose["needle_r"] = r3([0, 0, -40 - 30 * bear])
    return pose


def finisher_break(geo: dict, t: float) -> dict:
    """0.9 s: struck on its underside it springs open, drops what it held and shakes its head."""
    u = 1.0 - ramp(t, 0.0, 0.45)
    pose = rolled(geo, u, ROLL * u)
    daze = ramp(t, 0.4, 0.55) * (1 - ramp(t, 0.75, 0.9))
    pose["head"] = r3([pose["head"][0] + 5 * daze + 4 * daze * wave(t - 0.4, 0.25), 5 * daze * wave(t - 0.4, 0.25), 0])
    pose["needle_l"] = r3([0, 0, 45 * daze * wave(t, 0.2)])
    pose["needle_r"] = r3([0, 0, -45 * daze * wave(t, 0.23)])
    return pose


def stagger(geo: dict) -> dict:
    """0.6 s: a limb comes off and it flinches off that blow: the shell jolts back and its head ducks, then it steadies."""
    jolt = {"body": {"rotation": [-5, 0, 3], "position": [0, 0, 1.5]}, "head": [10, 12, 0], "plate1": [3, 0, 0],
            "tail": [4, 0, 0], "needle_l": [0, 0, 60], "needle_r": [0, 0, -60], "antenna_l": [-25, 0, 0],
            "antenna_r": [-25, 0, 0]}
    back = {"body": {"rotation": [2, 0, -1.5], "position": [0, 0, -0.5]}, "head": [-4, -6, 0],
            "needle_l": [0, 0, -20], "needle_r": [0, 0, 20]}
    return keyed(0.6, [(0.0, "linear", {}), (0.1, "out", grounded(geo, jolt)), (0.32, "in_out", grounded(geo, back)),
                       (0.6, "in_out", {})])


def clips(geo: dict) -> dict:
    s = 0.05
    summon_clip = sampled(11, 0.25, lambda b: summon(geo, b), False, bpm=BPM, beats=11,
                          marks=[{"t": 2, "label": "The whistles break the moss"},
                                 {"t": 3.4, "label": "It heaves out of its mound"},
                                 {"t": 7.6, "label": "It stands"},
                                 {"t": 11, "label": "The wake ends (WAKE 100): the group is counted, the fight starts"}])
    return {
        "idle": sampled(2.0, 0.1, idle, True), "walk": sampled(WALK, s / 2, walk, True), "summon": summon_clip,
        "dig": sampled(1.0, s, lambda t: dig(geo, t), "hold",
                       marks=[{"t": 1.0, "label": "Under the floor (DIG 20): only the whistles show"}]),
        "lock": sampled(1.0, s, lambda t: lock(geo, t), "hold",
                        marks=[{"t": 0.5, "label": "The whistles shriek (LOCK 20 in all): the lane is fixed"}]),
        "tunnel": sampled(0.5, s, lambda t: tunnel(geo, t), True),
        "erupt": sampled(1.0, s, lambda t: erupt(geo, t, False), False,
                         marks=[{"t": 0.1, "label": "It breaks the floor: the burst lands round its middle"},
                                {"t": 0.45, "label": "Lands, dazed for 20 ticks (a wall, or the lane's end)"}]),
        "erupt_flip": sampled(0.6, s, lambda t: erupt(geo, t, True), "hold",
                              marks=[{"t": 0.0, "label": "A pier's footing stops it (event 71): the pier cracks"},
                                     {"t": 0.45, "label": "On its back: FLIPPED from here"}]),
        "flipped": sampled(1.0, s, lambda t: on_back(geo, t), True),
        "right_itself": sampled(0.7, s, lambda t: right_itself(geo, t), False),
        "gyre": sampled(0.5, s, gyre, True),
        "slam": slam(geo), "double_slam_l": double_slam(geo, -90.0), "double_slam_r": double_slam(geo, 90.0),
        "stamp": stamp(), "cog_toss": cog_toss(False), "cog_toss_two": cog_toss(True),
        "exhaust": sampled(2.25, s, exhaust, False,
                           marks=[{"t": 1.25, "label": "The steam blows (EXHAUST 25): a cone 8 long, 60 degrees wide, "
                                                       "behind it for 20 ticks"}]),
        "dock": sampled(5.0, 0.1, dock, False,
                        marks=[{"t": 0.6, "label": "Docked on its heart: the floor gears spin up"},
                               {"t": 4.5, "label": "The fire front runs out along the vines (DOCK 90); it rises off"}]),
        "shed_plates": sampled(1.0, s, shed_plates, False,
                               marks=[{"t": 0.85, "label": "The plates land: the server spawns two rolling plates"}]),
        "death": sampled(2.0, s, lambda t: death(geo, t), "hold",
                         marks=[{"t": 2.0, "label": "The body is removed (deathTicks 40)", "end": True}]),
        "whirr": whirr(),
        "finisher_mark": finisher_mark(geo),
        "finisher_seize": sampled(0.6, s, lambda t: finisher_seize(geo, t), "hold",
                                  marks=[{"t": 0.6, "label": "Rolled shut round them (SEIZE 12): the hold begins"}]),
        "finisher_kill": sampled(1.0, s, lambda t: finisher_kill(geo, t), False,
                                 marks=[{"t": 0.7, "label": "It bears down (KILL 14)"}]),
        "finisher_break": sampled(0.9, s, lambda t: finisher_break(geo, t), False),
        "stagger": stagger(geo),
    }
