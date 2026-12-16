#!/usr/bin/env python3
"""Build the Iron Harrier's drafts from its plan (docs/bosses/15-iron-harrier.md, Model and Animations).

    python3 tools/textures/boss_drafts/iron_harrier_rig.py && python3 tools/textures/bosses.py --only iron_harrier

Writes ``iron_harrier.geo.json``, ``.materials.json``, an empty ``.animation.json`` (every clip is choreographed:
``iron_harrier_moves.py``), ``.choreo.json`` and ``.effects.json`` beside this file. Safe to run again. Model pixels,
y up, front -z, the hull's axis ``KEEL`` above the entity's feet. l is +x in the file (GeckoLib mirrors it).

An iron raptor the size of a barn on four sail-wings, in dark riveted iron, brass and pale sailcloth (the Sapper
Leviathan is bronze over flesh, the Crane Foreman blued steel and enamel):

- ``root`` > ``hull`` (the fuselage, pivot on its axis at the centre of lift: its x pitches the nose, z rolls it),
  ``vents`` glowing blue at the flanks, ``bay_l`` / ``bay_r`` the bomb doors hinged at the belly (-z opens the l, +z
  the r), ``horn`` (the brass stall horn on its back; ``horn_bell`` flares) and ``afterburner`` (Dissonant's burn,
  hidden by the renderer until it lights).
- ``prow`` with the hooked ram ``beak`` and the glass ``eye`` (``eye_core`` glows inside; the eye turns to what it
  hunts), under the brass ``eye_shutter`` that covers it in flight and lifts (-x) once it is floored.
- four wings, ``wing_fl`` / ``wing_fr`` (fore) and ``wing_bl`` / ``wing_br`` (hind), each a brass spar tapering to a
  hooked wrist with five ribs off it (+z lowers the l wing's tip, -z the r's: the beat), and ``sail_<wing>_0..3`` the
  sailcloth panels between the ribs, scalloped like a bat's (each its own breakable part). The r wings wear the l
  wings' skins.
- ``tail`` with five rudder vanes ``tail_vane_0..4`` fanned from the stern (y spreads them to brake).
- ``talon_l`` / ``talon_r``: the legs, folded back under the hull at rest (-x throws them forward), each with
  ``_claws`` (three hooked claws; +x clenches them).
- ``grapnel`` (phase two, hidden by the renderer until it drops): the housing, ``grapnel_line`` (its y scale pays the
  line out) and ``grapnel_hook`` (a child of the housing, moved down as the line pays out, so it keeps its size).
"""
from __future__ import annotations

import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from geo_build import cube, ring, rod  # noqa: E402
from geo_rig import bone, geometry, write  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
KEEL = 54.0  # the hull's axis: the folded talons just clear the ground
HULL = (-64.0, 64.0)  # its front and stern, z
WINGS = {"fl": (1, -40.0, 104.0, 1.0, 0.0), "fr": (-1, -40.0, 104.0, 1.0, 0.0),
         "bl": (1, 30.0, 84.0, 0.8, -4.0), "br": (-1, 30.0, 84.0, 0.8, -4.0)}  # side, shoulder z, span, chord, drop
CHORD = (72.0, 70.0, 62.0, 50.0, 32.0)  # the ribs' lengths, root to tip (fore wing)
SHOULDER_X, SHOULDER_Y = 20.0, KEEL + 18.0
SIDES = {"l": 1, "r": -1}
VANES = 5
LINE = 64.0
GRAPNEL_Z = -52.0


def hull() -> list[dict]:
    z0, z1 = HULL
    mid = (z0 + z1) / 2
    body = [cube((0, KEEL, mid), (48, 32, z1 - z0)), cube((0, KEEL, mid - 6), (32, 48, z1 - z0 - 12)),
            cube((0, KEEL, z1 + 8), (34, 24, 16)), cube((0, KEEL + 25, mid + 10), (16, 4, 70))]  # stern and spine
    body += [cube((sx * 24.5, KEEL + 8, mid), (1.5, 4, z1 - z0 - 8)) for sx in (-1, 1)]  # rivet strakes
    body += [cube((sx * 24.5, KEEL - 8, mid - 4), (1.5, 4, z1 - z0 - 24)) for sx in (-1, 1)]
    out = [bone("root", None, (0, 0, 0), []), bone("hull", "root", (0, KEEL, 0), body)]
    out.append(bone("vents", "hull", (0, KEEL, z1 - 16),
                    [cube((sx * 24.5, KEEL, z1 - 26 + 10 * k), (1.5, 6, 6)) for sx in (-1, 1) for k in range(3)]))
    for side, sx in SIDES.items():
        out.append(bone(f"bay_{side}", "hull", (sx * 16, KEEL - 24, 40), [cube((sx * 8, KEEL - 25, 40), (16, 2, 40))]))
    out.append(bone("afterburner", "hull", (0, KEEL - 4, z1 + 16), [cube((0, KEEL - 4, z1 + 17), (20, 12, 2)),
                                                                      cube((0, KEEL - 4, z1 + 24), (14, 8, 12))]))
    horn = [cube((0, KEEL + 34, 10), (10, 10, 40)), cube((0, KEEL + 29, 14), (16, 2, 12)),
            cube((0, KEEL + 34, -12), (6, 6, 4))]  # the tube on its saddle, the reed's mouth forward
    out.append(bone("horn", "hull", (0, KEEL + 28, 14), horn))
    bell = ring((0, KEEL + 34, 33), 8, 3, 6, "xy", 8, -22.5, 337.5, 1.1) + [cube((0, KEEL + 34, 31), (8, 8, 2))]
    out.append(bone("horn_bell", "horn", (0, KEEL + 34, 30), bell))
    return out


def head() -> list[dict]:
    z0 = HULL[0]
    prow = [cube((0, KEEL + 2, z0 - 12), (40, 36, 24)), cube((0, KEEL + 2, z0 - 10), (30, 44, 20))]
    out = [bone("prow", "hull", (0, KEEL, z0), prow)]
    beak = [cube((0, KEEL - 4, z0 - 34), (24, 20, 20)), cube((0, KEEL - 5, z0 - 51), (18, 16, 16)),
            cube((0, KEEL - 8, z0 - 64), (14, 12, 12)), cube((0, KEEL - 16, z0 - 72), (10, 12, 10)),
            cube((0, KEEL - 25, z0 - 70), (7, 8, 7)), cube((0, KEEL - 30, z0 - 66), (4, 5, 4)),
            cube((0, KEEL + 7, z0 - 40), (8, 4, 26))]  # the hooked ram and its crest
    out.append(bone("beak", "prow", (0, KEEL - 4, z0 - 24), beak))
    c = (0, KEEL + 14, z0 - 24)
    out.append(bone("eye", "prow", c, [cube(c, (24, 16, 16)), cube(c, (16, 24, 16)), cube(c, (16, 16, 24))]))
    out.append(bone("eye_core", "eye", c, [cube(c, (10, 10, 10))]))
    lid = [cube((0, KEEL + 28, z0 - 24), (30, 4, 22)), cube((0, KEEL + 22, z0 - 38), (30, 12, 4)),
           cube((0, KEEL + 9, z0 - 38), (30, 6, 4))]  # a visor: the eye glows through its slit
    lid += [cube((sx * 15.5, KEEL + 18, z0 - 26), (2, 16, 22)) for sx in (-1, 1)]
    out.append(bone("eye_shutter", "prow", (0, KEEL + 30, z0 - 12), lid))
    return out


def wing(name: str) -> list[dict]:
    """A brass spar tapering to a hooked wrist, five ribs off it, and between them sail panels whose trailing edges
    scallop like a bat's membrane between its fingers."""
    sx, sz, span, chord, drop = WINGS[name]
    y, x0 = SHOULDER_Y + drop, SHOULDER_X
    spar = [cube((sx * (x0 + span * 0.25), y, sz), (span * 0.5, 10, 10)),
            cube((sx * (x0 + span * 0.7), y, sz), (span * 0.4 + 2, 8, 8)),
            cube((sx * (x0 + span * 0.95), y, sz), (span * 0.1 + 2, 6, 6)),
            cube((sx * (x0 + 6), y, sz), (16, 16, 16)),  # the shoulder joint
            rod((sx * (x0 + span), y, sz), (sx * (x0 + span + 4), y - 3, sz - 10), 5)]  # the hook at the wrist
    edges = [x0 + 2] + [x0 + span * (k + 1) / 4 for k in range(4)]
    lengths = [chord * n for n in CHORD]
    ribs = []
    for x, L in zip(edges, lengths):
        ribs += [cube((sx * x, y - 1, sz + L / 2), (4, 4, L)), cube((sx * x, y - 1, sz + L + 3), (2, 2, 6))]
    out = [bone(f"wing_{name}", "hull", (sx * x0, y, sz), spar + ribs)]
    for k in range(4):
        a, b = edges[k] + 2, edges[k + 1] - 2
        w = b - a
        la, lb = lengths[k] - 8, lengths[k + 1] - 8
        dip = min(la, lb) * 0.72
        z = sz + 5
        cubes = [cube((sx * (a + w / 2), y - 1, z + dip / 2), (w, 3, dip)),  # the membrane, then its two points
                 cube((sx * (a + w / 8), y - 1, z + dip + (la - dip) / 2), (w / 4, 3, la - dip)),
                 cube((sx * (b - w / 8), y - 1, z + dip + (lb - dip) / 2), (w / 4, 3, lb - dip))]
        out.append(bone(f"sail_{name}_{k}", f"wing_{name}", (sx * a, y, z), cubes))
    return out


def tail() -> list[dict]:
    z1 = HULL[1]
    root = (0, KEEL + 10, z1 + 10)
    out = [bone("tail", "hull", root, [cube((0, KEEL + 10, z1 + 14), (24, 10, 12))])]
    for k in range(VANES):
        p = (0, KEEL + 10 + (k - 2) * 1.0, z1 + 18)
        vane = [cube((0, p[1], z1 + 38), (6, 3, 40)), cube((0, p[1], z1 + 70), (22, 3, 32))]
        out.append(bone(f"tail_vane_{k}", "tail", p, vane, rotation=(0, -36 + 18 * k, 0)))
    return out


def talons() -> list[dict]:
    out = []
    for side, sx in SIDES.items():
        hip = (sx * 14, KEEL - 18, -36)
        leg = [cube((sx * 14, KEEL - 42, -36), (13, 48, 13)), cube((sx * 14, KEEL - 20, -36), (18, 10, 18))]
        out.append(bone(f"talon_{side}", "hull", hip, leg, rotation=(58, 0, 0)))
        foot = (sx * 14, KEEL - 66, -36)
        claws = [cube((sx * 14, KEEL - 69, -36), (16, 6, 16))]
        toes = []
        for i, (dx, dz) in enumerate(((-6, -1), (6, -1), (0, 1))):  # two forward, one back, each of two joints
            a = (sx * 14 + dx, KEEL - 71, -36 + 4 * dz)
            b = (sx * 14 + dx, KEEL - 76, -36 + 13 * dz)
            c = (sx * 14 + dx, KEEL - 81, -36 + 9 * dz)
            toe = f"talon_{side}_toe_{i}"
            toes += [bone(toe, f"talon_{side}_claws", a, [rod(a, b, 5)]), bone(f"{toe}_tip", toe, b, [rod(b, c, 4)])]
        out += [bone(f"talon_{side}_claws", f"talon_{side}", foot, claws), *toes]
    return out


def grapnel() -> list[dict]:
    top = (0, KEEL - 24, GRAPNEL_Z)
    out = [bone("grapnel", "hull", top, [cube((0, KEEL - 27, GRAPNEL_Z), (14, 6, 14))])]
    out.append(bone("grapnel_line", "grapnel", top, [cube((0, KEEL - 30 - LINE / 2, GRAPNEL_Z), (3, LINE, 3))]))
    y = KEEL - 30 - LINE
    hook = [cube((0, y - 4, GRAPNEL_Z), (8, 8, 8))]
    for ax, az in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        hook += [rod((ax * 3, y - 6, GRAPNEL_Z + az * 3), (ax * 12, y - 14, GRAPNEL_Z + az * 12), 4),
                 rod((ax * 12, y - 14, GRAPNEL_Z + az * 12), (ax * 13, y - 4, GRAPNEL_Z + az * 13), 3)]
    out.append(bone("grapnel_hook", "grapnel", (0, y, GRAPNEL_Z), hook))
    return out


def model() -> dict:
    bones = hull() + head()
    for name in WINGS:
        bones += wing(name)
    bones += tail() + talons() + grapnel()
    return geometry("iron_harrier", bones, 16, 10, 2)


def materials() -> dict:
    iron = {"material": "cast_iron", "finish": ["rivets", "soot"]}
    brass = {"material": "brass", "finish": ["worn"]}
    sail = {"material": "linen", "finish": ["stitching"]}
    out = {"root": iron, "hull": iron, "vents": {"material": "resonance", "finish": ["glow"]},
           "afterburner": {"material": "resonance", "finish": ["glow", "hot"]}, "horn": brass, "horn_bell": brass,
           "prow": iron, "beak": {"material": "steel", "finish": ["worn"]},
           "eye": {"material": "glass", "finish": ["clear"]}, "eye_core": {"material": "resonance", "finish": ["glow"]},
           "eye_shutter": {"material": "brass", "finish": ["rivets"]}, "tail": iron,
           "grapnel": iron, "grapnel_line": {"material": "rope"},
           "grapnel_hook": {"material": "steel", "finish": ["worn"]}}
    for side in SIDES:
        out[f"bay_{side}"] = iron
        out[f"talon_{side}"] = {"material": "steel", "finish": ["worn"]}
        out[f"talon_{side}_claws"] = {"material": "blackened_iron", "finish": ["worn"]}
        for i in range(3):
            out[f"talon_{side}_toe_{i}"] = out[f"talon_{side}_toe_{i}_tip"] = out[f"talon_{side}_claws"]
    for k in range(VANES):
        out[f"tail_vane_{k}"] = sail if k == 0 else {**sail, "same": "tail_vane_0"}
    for name in WINGS:
        mirror = {"fr": "fl", "br": "bl"}.get(name)
        out[f"wing_{name}"] = {**brass, "same": f"wing_{mirror}"} if mirror else brass
        for k in range(4):
            out[f"sail_{name}_{k}"] = {**sail, "same": f"sail_{mirror}_{k}"} if mirror else sail
    return out


def main() -> None:
    from iron_harrier_moves import choreo, effects
    geo = model()
    write(HERE, {"iron_harrier.geo.json": geo, "iron_harrier.materials.json": materials(),
                 "iron_harrier.animation.json": {"format_version": "1.8.0", "animations": {}},
                 "iron_harrier.choreo.json": choreo(geo["minecraft:geometry"][0]),
                 "iron_harrier.effects.json": effects()})


if __name__ == "__main__":
    sys.path.insert(0, HERE)
    main()
