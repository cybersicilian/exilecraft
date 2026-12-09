#!/usr/bin/env python3
"""Build the Crane Foreman's drafts from its plan (docs/bosses/14-crane-foreman.md, Model and Animations).

    python3 tools/textures/boss_drafts/crane_foreman_rig.py && python3 tools/textures/bosses.py --only crane_foreman

Writes ``crane_foreman.geo.json``, ``.materials.json``, an empty ``.animation.json`` (every clip is choreographed:
``crane_foreman_moves.py``), ``.choreo.json`` and ``.effects.json`` beside this file. Safe to run again. Model pixels,
y up, feet at 0, front -z. l is +x in the file (GeckoLib mirrors it).

A squat crane of blued steel on four splayed outriggers, four booms rising off its slewing ring like the necks of a
beast, each ending in its own tool in its own enamel, and a brass mast in the middle with one amber lamp for an eye:

- ``root`` > ``chassis`` (the hull, rivet strips, the rear counterweight), ``furnace`` (the belly grate, glowing once
  ``furnace_shutter_l`` / ``_r`` swing open) and the four outriggers ``outrigger_<c>`` (fl, fr, bl, br): the beam,
  set out on the diagonal and up from the hull's corner; ``_jack`` the jack's cylinder at its knee, hanging plumb;
  ``_tube`` the tube that telescopes out of it and ``_ram`` the ram out of that (-y, two stages; phase two stands on
  them) and ``_pad`` its foot.
- ``slew`` (turns about y on the deck): the ring, the shoulder housings and ``mast`` (the brass lattice) with
  ``head_foreman`` on top: the helm, ``foreman_lamp`` (amber, glowing) and ``foreman_whistle``.
- four booms, ``boom_<h>_0`` from its shoulder (rest-turned up and out) and ``boom_<h>_1`` from the elbow (folded
  down, forward), each section with its chrome ram; ``hose_<h>`` loops over the elbow (the knot bares it). Heads:
  ``head_bucket`` (cadmium yellow; ``bucket_jaw_l`` / ``_r`` the clamshell, +z / -z opens them), ``head_torch``
  (signal red; ``torch_flame`` the blue pilot), ``head_hook`` (cobalt; ``hook_cable_0..3`` pay out, then
  ``hook_block`` and the forged ``hook``) and ``head_ball`` (``ball_chain`` hanging, the iron ``ball`` with its
  bone-white ``ball_band``). The bucket, cable and chain hang plumb at rest (their rest turn undoes the booms').
"""
from __future__ import annotations

import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from geo_build import cube, ring, rod  # noqa: E402
from geo_preview import rot  # noqa: E402
from geo_rig import bone, geometry, write  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
DECK = 104.0  # the deck's top, 6.5 blocks
BELLY = 44.0
SLEW_TOP = 120.0
MAST = 96.0
CORNERS = {"fl": (1, -1), "fr": (-1, -1), "bl": (1, 1), "br": (-1, 1)}
HIP = (56.0, 64.0, 64.0)
BEAM = 96.0
BEAM_UP = 25.0  # degrees the outrigger beams rise from the hull
JACK = (-30.0, 34.0)  # the jack's cylinder, below and above the knee
RAM = 80.0  # the inner ram's length: it runs out first, then the tube (crane_foreman_moves.RAM_OUT)
# head: shoulder (x, z) on the slew and the boom's rest yaw (+y turns its front toward -x).
# Fore and aft, so a hanging head clears the diagonal outriggers by its own half-width (the ball 26, the bucket 31).
HEADS = {"bucket": ((34.0, -30.0), 0.0), "torch": ((-34.0, -30.0), 0.0),
         "hook": ((34.0, 30.0), -165.0), "ball": ((-34.0, 30.0), 165.0)}
L0, L1 = 96.0, 80.0  # the boom sections
RAISE, FOLD = -58.0, 112.0  # boom_0's rest pitch (up) and boom_1's against it (folding forward and down)
HANG = RAISE + FOLD  # the forearm's pitch at rest: what a hanging head undoes
CABLE = 4
CABLE_LINK = 12.0  # the hook hangs a block clear of the ground, so the floor never kicks its swing
SIDES = {"l": 1, "r": -1}


def knee(c: str) -> np.ndarray:
    sx, sz = CORNERS[c]
    hip = np.array([sx * HIP[0], HIP[1], sz * HIP[2]])
    yaw = math.degrees(math.atan2(-sx, -sz))  # this beam's front (-z) toward the corner
    d = rot(-BEAM_UP, yaw, 0) @ np.array([0.0, 0.0, -BEAM])
    return hip + d


def chassis() -> list[dict]:
    hull = [cube((0, 72, 0), (112, 56, 144)), cube((0, 102, 0), (104, 4, 136)),  # the hull and deck
            cube((0, 72, -74), (96, 40, 6)), cube((0, 68, 80), (100, 48, 18))]  # the bumper and counterweight
    hull += [cube((sx * 56.5, 72, 0), (1.5, 6, 140)) for sx in (-1, 1)]  # rivet strips
    out = [bone("root", None, (0, 0, 0), []), bone("chassis", "root", (0, DECK, 0), hull)]
    out.append(bone("furnace", "chassis", (0, BELLY, 0), [cube((0, BELLY - 3, 0), (48, 6, 48))]))
    for side, sx in SIDES.items():
        out.append(bone(f"furnace_shutter_{side}", "chassis", (sx * 24, BELLY - 6, 0),
                        [cube((sx * 12, BELLY - 7, 0), (24, 2, 50))]))
    for c, (sx, sz) in CORNERS.items():
        hip = (sx * HIP[0], HIP[1], sz * HIP[2])
        yaw = math.degrees(math.atan2(-sx, -sz))
        beam = [cube((hip[0], hip[1], hip[2] - BEAM / 2), (19, 19, BEAM)),
                cube((hip[0], hip[1] + 11, hip[2] - BEAM / 2 - 6), (12, 3, BEAM - 24)),
                cube((hip[0], hip[1], hip[2] - 4), (26, 26, 12))]  # the hip's housing
        out.append(bone(f"outrigger_{c}", "chassis", hip, beam, rotation=(-BEAM_UP, yaw, 0)))
        k = (hip[0], hip[1], hip[2] - BEAM)  # the knee, in the beam's own (unturned) frame
        lo, hi = JACK
        sleeve = [cube((k[0], k[1] + (lo + hi) / 2, k[2]), (24, hi - lo, 24)), cube((k[0], k[1] + hi + 2, k[2]), (28, 4, 28))]
        out.append(bone(f"outrigger_{c}_jack", f"outrigger_{c}", k, sleeve, rotation=(BEAM_UP, 0, 0)))
        drop = knee(c)[1] - 10.0  # the knee's height over the pad's top at rest
        # The tube fills the cylinder at rest and reaches to just over the pad; the ram sits inside it. Each stays
        # 8 px inside the one above at full reach (the moves' RAM_OUT and STAND - RAM_OUT).
        tube = [cube((k[0], k[1] + (hi - drop + 6) / 2, k[2]), (18, hi + drop - 6, 18))]
        out.append(bone(f"outrigger_{c}_tube", f"outrigger_{c}_jack", k, tube))
        ram = [cube((k[0], k[1] - drop + RAM / 2, k[2]), (12, RAM, 12))]
        out.append(bone(f"outrigger_{c}_ram", f"outrigger_{c}_tube", k, ram))
        foot = (k[0], k[1] - drop, k[2])
        pad = [cube((foot[0], foot[1] - 5, foot[2]), (40, 10, 40)), cube((foot[0], foot[1] + 1, foot[2]), (20, 4, 20))]
        out.append(bone(f"outrigger_{c}_pad", f"outrigger_{c}_ram", foot, pad))
    return out


def slew() -> list[dict]:
    body = ring((0, DECK + 8, 0), 44, 8, 16, "xz", 16, 0, 360, 1.1) + [cube((0, DECK + 13, 0), (72, 6, 72))]
    for (x, z), _ in HEADS.values():
        body += [cube((x, SLEW_TOP + 2, z), (28, 24, 28)), cube((x, SLEW_TOP + 2, z), (32, 6, 32))]
    out = [bone("slew", "chassis", (0, DECK, 0), body)]
    lattice = [cube((sx * 8, SLEW_TOP + MAST / 2, sz * 8), (3, MAST, 3)) for sx in (-1, 1) for sz in (-1, 1)]
    for j in range(4):  # the cross-braces, a pair a bay
        y0, y1 = SLEW_TOP + 24 * j, SLEW_TOP + 24 * (j + 1)
        lattice += [rod((-8, y0, -8.5), (8, y1, -8.5), 2), rod((8, y0, 8.5), (-8, y1, 8.5), 2),
                    rod((-8.5, y0, 8), (-8.5, y1, -8), 2), rod((8.5, y0, -8), (8.5, y1, 8), 2)]
    out.append(bone("mast", "slew", (0, SLEW_TOP, 0), lattice))
    top = SLEW_TOP + MAST
    helm = [cube((0, top + 16, 0), (40, 32, 32)), cube((0, top + 33, 0), (30, 4, 26)), cube((0, top + 2, 0), (24, 6, 24)),
            cube((0, top + 22, -16.5), (34, 4, 2))]  # the helm, its crown, neck and brow
    out.append(bone("head_foreman", "mast", (0, top, 0), helm))
    out.append(bone("foreman_lamp", "head_foreman", (0, top + 14, -16), [cube((0, top + 14, -17), (16, 16, 3))]))
    whistle = [cube((14, top + 40, 4), (5, 12, 5)), cube((14, top + 48, 4), (9, 4, 9)), cube((14, top + 51, 4), (12, 2, 12))]
    out.append(bone("foreman_whistle", "head_foreman", (14, top + 34, 4), whistle))
    return out


def elbow_hose(name: str, x: float, z: float) -> dict:
    """Three hoses looping over the elbow: from the upper arm's top, over the joint, onto the forearm's top."""
    e = np.array([x, SLEW_TOP + 4, z - L0])
    fold = rot(FOLD, 0, 0)
    cubes = []
    for dx in (-6.0, 0.0, 6.0):
        a = e + np.array([dx, 12, 22])
        b = e + np.array([dx, 22, 0])
        c = e + fold @ np.array([dx, 12, -22])
        cubes += [rod(tuple(a), tuple(b), 5), rod(tuple(b), tuple(c), 5)]
    return bone(f"hose_{name}", f"boom_{name}_0", tuple(e), cubes)


def booms() -> list[dict]:
    out = []
    for name, ((x, z), yaw) in HEADS.items():
        s = (x, SLEW_TOP + 4, z)
        upper = [cube((x, s[1], z - L0 / 2), (22, 22, L0)), cube((x, s[1], z - L0), (26, 26, 10))]
        out.append(bone(f"boom_{name}_0", "slew", s, upper, rotation=(RAISE, yaw, 0)))
        out.append(bone(f"ram_{name}_0", f"boom_{name}_0", s, [cube((x, s[1] - 15, z - L0 / 2 - 4), (6, 6, L0 - 28)),
                                                               cube((x, s[1] - 15, z - 10), (10, 10, 10))]))
        e = (x, s[1], z - L0)
        fore = [cube((x, s[1], e[2] - L1 / 2), (18, 18, L1)), cube((x, s[1], e[2] - L1 + 3), (22, 22, 6))]
        out.append(bone(f"boom_{name}_1", f"boom_{name}_0", e, fore, rotation=(FOLD, 0, 0)))
        out.append(bone(f"ram_{name}_1", f"boom_{name}_1", e, [cube((x, s[1] + 12, e[2] - L1 / 2 - 4), (5, 5, L1 - 24))]))
        out.append(elbow_hose(name, x, z))
        tip = (x, s[1], e[2] - L1)
        out += globals()[f"head_{name}"](tip)
    return out


def head_bucket(tip) -> list[dict]:
    x, y, z = tip
    hub = [cube((x, y - 7, z), (26, 14, 26)), cube((x, y - 17, z), (62, 7, 16))]
    out = [bone("head_bucket", "boom_bucket_1", tip, hub, rotation=(-HANG, 0, 0))]
    for side, sx in SIDES.items():
        shell = [cube((x + sx * 16, y - 38, z), (28, 36, 60)), cube((x + sx * 5, y - 58, z), (12, 12, 60)),
                 cube((x + sx * 29, y - 28, z), (5, 18, 60))]
        shell += [cube((x + sx * 1.5, y - 66, z - 25 + 10 * i), (5, 6, 5)) for i in range(6)]  # the teeth
        out.append(bone(f"bucket_jaw_{side}", "head_bucket", (x + sx * 5, y - 18, z), shell))
    return out


def head_torch(tip) -> list[dict]:
    x, y, z = tip
    body = [cube((x, y, z - 22), (32, 32, 44)), cube((x, y, z - 2), (36, 36, 4)), cube((x, y + 19, z - 24), (12, 8, 28))]
    body += [cube((x + dx, y + dy, z - 52), (9, 9, 18)) for dx, dy in ((-8, -8), (8, -8), (-8, 8), (8, 8))]
    out = [bone("head_torch", "boom_torch_1", tip, body)]
    out.append(bone("torch_flame", "head_torch", (x, y, z - 62),
                    [cube((x + dx, y + dy, z - 63), (5, 5, 4)) for dx, dy in ((-8, -8), (8, -8), (-8, 8), (8, 8))]))
    return out


def head_hook(tip) -> list[dict]:
    x, y, z = tip
    parent, top = "boom_hook_1", y
    out = [bone("head_hook", parent, tip, [cube((x, y - 3, z), (18, 6, 18))], rotation=(-HANG, 0, 0))]
    parent = "head_hook"
    for i in range(CABLE):
        y0 = top - 6 - CABLE_LINK * i
        out.append(bone(f"hook_cable_{i}", parent, (x, y0, z),
                        [cube((x - 4, y0 - CABLE_LINK / 2, z), (2.5, CABLE_LINK, 2.5)),
                         cube((x + 4, y0 - CABLE_LINK / 2, z), (2.5, CABLE_LINK, 2.5))]))
        parent = f"hook_cable_{i}"
    yb = top - 6 - CABLE_LINK * CABLE
    block = [cube((x, yb - 20, z), (30, 40, 30)), cube((x, yb - 2, z), (18, 4, 32)),
             cube((x + 15.5, yb - 20, z), (1, 26, 20)), cube((x - 15.5, yb - 20, z), (1, 26, 20))]
    out.append(bone("hook_block", parent, (x, yb, z), block))
    hy = yb - 40
    hook = [cube((x, hy - 7, z), (10, 14, 10)), rod((x, hy - 14, z), (x, hy - 36, z + 5), 9),
            rod((x, hy - 36, z + 5), (x, hy - 44, z + 20), 9), rod((x, hy - 44, z + 20), (x, hy - 34, z + 33), 8),
            rod((x, hy - 34, z + 33), (x, hy - 22, z + 33), 7)]
    out.append(bone("hook", "hook_block", (x, hy, z), hook))
    return out


def head_ball(tip) -> list[dict]:
    x, y, z = tip
    links = [cube((x, y - 4 - 8 * i, z), (3, 8, 8) if i % 2 else (8, 8, 3)) for i in range(8)]
    out = [bone("head_ball", "boom_ball_1", tip, [cube((x, y - 2, z), (16, 6, 16))], rotation=(-HANG, 0, 0)),
           bone("ball_chain", "head_ball", (x, y - 4, z), links)]
    c = (x, y - 68 - 26, z)
    ball = [cube(c, (52, 36, 36)), cube(c, (36, 52, 36)), cube(c, (36, 36, 52)), cube(c, (44, 44, 44)),
            cube((x, c[1] + 28, z), (12, 6, 12))]
    out.append(bone("ball", "ball_chain", (x, y - 68, z), ball))
    out.append(bone("ball_band", "ball", c, [cube(c, (54, 10, 54))]))
    return out


def model() -> dict:
    bones = chassis() + slew() + booms()
    return geometry("crane_foreman", bones, 34, 22, 8)


def materials() -> dict:
    steel = {"material": "carbon", "finish": ["rivets", "worn"]}
    chrome = {"material": "chrome"}
    out = {"root": steel, "chassis": steel, "slew": steel, "furnace": {"material": "ember", "finish": ["glow", "hot"]},
           "mast": {"material": "brass"}, "head_foreman": {"material": "brass", "finish": ["rivets"]},
           "foreman_lamp": {"material": "ember", "finish": ["glow"]}, "foreman_whistle": {"material": "brass"},
           "head_bucket": {"material": "sunwort", "finish": ["chipped", "rivets"]},
           "head_torch": {"material": "garnet", "finish": ["chipped", "soot"]},
           "torch_flame": {"material": "resonance", "finish": ["glow"]},
           "head_hook": {"material": "cobalt", "finish": ["chipped"]}, "hook_block": {"material": "cobalt", "finish": ["chipped", "rivets"]},
           "hook": {"material": "steel", "finish": ["worn"]},
           "head_ball": {"material": "cast_iron"}, "ball_chain": {"material": "iron", "finish": ["rust"]},
           "ball": {"material": "cast_iron", "finish": ["worn"]}, "ball_band": {"material": "enamel", "finish": ["chipped"]}}
    for side in SIDES:
        out[f"furnace_shutter_{side}"] = steel
        out[f"bucket_jaw_{side}"] = {"material": "sunwort", "finish": ["chipped"]}
    for i in range(CABLE):
        out[f"hook_cable_{i}"] = {"material": "steel"}
    def alike(name: str, look: dict, first: str) -> dict:
        """Parts built alike wear the first one's skin, so the sheet holds one of each."""
        return look if name == first else {**look, "same": first}

    for c in CORNERS:
        for part, look in (("", steel), ("_jack", steel), ("_tube", chrome), ("_ram", chrome), ("_pad", {"material": "cast_iron"})):
            out[f"outrigger_{c}{part}"] = alike(f"outrigger_{c}{part}", look, f"outrigger_fl{part}")
    for name in HEADS:
        for part, look in (("boom", steel), ("ram", chrome)):
            for k in "01":
                out[f"{part}_{name}_{k}"] = alike(f"{part}_{name}_{k}", look, f"{part}_bucket_{k}")
        out[f"hose_{name}"] = alike(f"hose_{name}", {"material": "crude_oil"}, "hose_bucket")
    return out


def main() -> None:
    from crane_foreman_moves import choreo, effects
    geo = model()
    write(HERE, {"crane_foreman.geo.json": geo, "crane_foreman.materials.json": materials(),
                 "crane_foreman.animation.json": {"format_version": "1.8.0", "animations": {}},
                 "crane_foreman.choreo.json": choreo(geo["minecraft:geometry"][0]),
                 "crane_foreman.effects.json": effects()})


if __name__ == "__main__":
    sys.path.insert(0, HERE)
    main()
