#!/usr/bin/env python3
"""Build the Sapper Leviathan's drafts from its plan (docs/bosses/13-sapper-leviathan.md, Model and Animations).

    python3 tools/textures/boss_drafts/sapper_leviathan_rig.py && python3 tools/textures/bosses.py --only sapper_leviathan

Writes ``sapper_leviathan.geo.json``, ``.materials.json``, an empty ``.animation.json`` (every clip is choreographed:
``sapper_leviathan_moves.py``), ``.choreo.json`` and ``.effects.json`` beside this file, which ``bosses.py`` paints and
bakes into the mod. Safe to run again. Model pixels, y up, belly at 0, front -z (the maw). 48 blocks long.

An armoured living worm, the first of the Act 9 trio in bell bronze over oxblood flesh (its own material: the Crane
Foreman is blued steel and enamel, the Iron Harrier dark iron and sailcloth):

- ``root`` (no cubes, the collar joint, y 40) > ``collar``: the tarred hide harness (``collar_buckles`` brass), its
  ``shackle`` low on the right flank, from which the chain hangs (``chain_0..11``, two links a bone, placed by code
  along the catenary in game; laid back along the floor here).
- ``goad_seat``: the brass chair on the collar's back, ``goad_coil_l`` / ``_r`` (copper windings round a glowing
  Resonance core) and ``goad_lamp``, the hooded lamp on its post that turns to its target (``goad_lens`` glows).
- ``head`` (pivot the collar joint, front -z): the eyeless skull of oxblood flesh, ``head_cap`` its bronze brow plates,
  ``scar`` the cream rings where the order cut its eyes out, ``throat`` the dark gullet at the back of the maw, and
  three jaws closed into a three-sided bud: ``maw_top`` / ``maw_l`` / ``maw_r`` (rest-turned 0 / +120 / -120 about the
  maw's axis), each carrying ``jaw_<n>`` hinged at the skull's rim (-x opens it outward, a flower) and its carbide
  ``teeth_<n>`` (breakable clusters).
- ``seg_00 .. seg_13`` (no cubes, the joints, each a child of the one before): ``flesh_NN`` the flesh core and
  ``plate_NN`` the bronze ring plate over it (both leaves, so a swell or a fallen plate touches one ring), and
  ``seam_NN`` (00..12, a child of the segment behind it): the raw seam sunk in the band between two plates. A stretch
  slides each segment back 10 px on its joint and swells the seams out into the gap (they glow while open, by code).
- ``tail`` on ``seg_13``: the tapering end, its sewn mouth ``tail_lip_l`` / ``_r`` under ``tail_wire`` (bursts in
  Dissonant).

The segments taper from ``seg_10`` back, their bellies kept on the floor. The full-girth ones wear two skins between
them (even and odd, ``"same"`` in the materials), so fourteen rings fit one sheet.
"""
from __future__ import annotations

import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from geo_build import cube, ring  # noqa: E402
from geo_rig import bone, geometry, write  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
AXIS = 40.0  # the body's axis above the floor, model pixels
SEGS = 14
PITCH = 40.0  # a segment's length
COLLAR = 40.0  # the collar's length; seg_00 starts behind it
PLATE = 32.0  # a plate's depth: the 8 px between two plates is the shut seam
SLIDE = 10.0  # how far a stretch slides each segment back on its joint
SKULL = 44.0  # the skull's length; the jaws hinge at its front rim
JAW = 64.0  # a jaw's length
JAW_SHUT = 17.0  # degrees each jaw leans in at rest, so the three meet in a bud
MAWS = {"top": 0.0, "l": 120.0, "r": -120.0}
TAIL = 64.0
CHAIN = 12
CHAIN_LINK = 34.0  # one chain bone: two links
SHACKLE = (-30.0, 10.0, 20.0)


def taper(i: int) -> float:
    """A segment's girth against the front's: full to seg_09, then down to 0.68 at seg_13."""
    return 1.0 if i < 10 else 1.0 - 0.08 * (i - 9)


def joint(i: int) -> tuple[float, float, float]:
    """seg_i's pivot: its front end on the axis, lowered with its taper so the belly stays on the floor."""
    return (0.0, AXIS - 36.5 * (1 - taper(i)), COLLAR + PITCH * i)


def plus(c, across: float, arm: float, depth: float) -> list[dict]:
    """A rounded cross-section: two crossed slabs, ``across`` wide and ``arm`` thick, ``depth`` long on z."""
    return [cube(c, (across, arm, depth)), cube(c, (arm, across, depth))]


def octo(c, radius: float, thick: float, depth: float) -> list[dict]:
    """An eight-sided band about the z axis, flats to the floor and the sides."""
    return ring(c, radius, thick, depth, "xy", 8, -22.5, 337.5, 1.1)


def head() -> list[dict]:
    z0 = -SKULL
    skull = plus((0, AXIS, -SKULL / 2), 78, 46, SKULL) + plus((0, AXIS, -SKULL / 2), 64, 64, SKULL - 4)
    skull += [cube((0, AXIS, z0 - 1), (60, 60, 2))]  # the maw's rim
    out = [bone("head", "root", (0, AXIS, 0), skull)]
    cap = [cube((0, AXIS + 37, -20), (52, 4, 36)), cube((0, AXIS + 33, -38), (40, 4, 10))]
    cap += [cube((sx * 37, AXIS + 18, -22), (4, 30, 34)) for sx in (-1, 1)]
    out.append(bone("head_cap", "head", (0, AXIS + 37, -20), cap))
    scar = []
    for sx in (-1, 1):
        scar += ring((sx * 39.5, AXIS + 12, -26), 6, 2, 2, "yz", 8, 0, 360, 1.15)
        scar += [cube((sx * 39.75, AXIS + 12, -26), (1, 5, 5))]
    out.append(bone("scar", "head", (0, AXIS + 12, -26), scar))
    out.append(bone("throat", "head", (0, AXIS, z0), [cube((0, AXIS, z0 - 0.5), (34, 34, 1))]))
    for name, turn in MAWS.items():
        mount = f"maw_{name}"
        out.append(bone(mount, "head", (0, AXIS, z0), [], rotation=(0, 0, turn)))
        hinge = (0, AXIS + 22, z0)
        # Four steps narrowing to the tip, each no wider than the closed bud's face where it ends, so the three
        # jaws meet along their edges instead of crossing; a keel down the back and a hooked tip.
        petal = [cube((0, AXIS + 27, z0 - 16 * j - 8), (w, 10, 16)) for j, w in enumerate((60, 44, 28, 14))]
        petal += [cube((0, AXIS + 33, z0 - 28), (8, 4, 48)), cube((0, AXIS + 24, z0 - 66), (8, 10, 6))]
        out.append(bone(f"jaw_{name}", mount, hinge, petal, rotation=(JAW_SHUT, 0, 0)))
        teeth = [cube((sx * (26 - 8 * j), AXIS + 19, z0 - 16 * j - 8), (5, 7, 5)) for j in range(3) for sx in (-1, 1)]
        teeth += [cube((sx * (17 - 8 * j), AXIS + 19.5, z0 - 16 * j - 12), (4, 6, 4)) for j in range(2) for sx in (-1, 1)]
        teeth += [cube((0, AXIS + 18, z0 - 58), (6, 9, 6))]
        out.append(bone(f"teeth_{name}", f"jaw_{name}", hinge, teeth))
    return out


def collar() -> list[dict]:
    c = (0, AXIS + 2, COLLAR / 2)
    band = octo(c, 41, 7, COLLAR - 4) + plus(c, 76, 48, COLLAR)
    out = [bone("collar", "root", (0, AXIS, 0), band)]
    buckles = [cube((sx * 44, AXIS + 2 + dy, COLLAR / 2), (3, 8, 10)) for sx in (-1, 1) for dy in (-14, 14)]
    buckles += [cube((0, AXIS + 46, z), (12, 3, 6)) for z in (6, 34)]
    out.append(bone("collar_buckles", "collar", c, buckles))
    sx, sy, sz = SHACKLE
    out.append(bone("shackle", "collar", SHACKLE,
                    ring((sx - 2, sy, sz), 6, 3, 3, "yz", 8, 0, 360, 1.15) + [cube((sx + 3, sy + 4, sz), (8, 8, 10))]))
    seat_y = AXIS + 46
    seat = [cube((0, seat_y + 3, 22), (30, 6, 26)), cube((0, seat_y + 18, 34), (30, 28, 5)),
            cube((0, seat_y + 33, 34), (22, 4, 6))]
    seat += [cube((sx * 15, seat_y + 10, 20), (3, 8, 22)) for sx in (-1, 1)]  # the arms
    seat += [cube((0, seat_y + 1, 8), (8, 4, 12)), cube((0, seat_y + 8, -2), (4, 14, 4))]  # the lamp's post
    out.append(bone("goad_seat", "collar", (0, seat_y, 22), seat))
    for side, sx in (("l", 1), ("r", -1)):
        x = sx * 21
        core = [cube((x, seat_y + 16, 34), (3, 26, 3))]
        wind = [cube((x, seat_y + 6 + 4 * k, 34), (7, 2, 7)) for k in range(6)]
        out.append(bone(f"goad_coil_{side}", "goad_seat", (x, seat_y + 4, 34), wind))
        out.append(bone(f"goad_core_{side}", f"goad_coil_{side}", (x, seat_y + 4, 34), core))
    lamp_at = (0, seat_y + 16, -2)
    hood = [cube((0, seat_y + 19, -2), (12, 3, 12)), cube((0, seat_y + 14, 2), (12, 9, 4))]
    hood += [cube((sx * 5.5, seat_y + 15, -3), (1, 7, 10)) for sx in (-1, 1)]
    out.append(bone("goad_lamp", "goad_seat", lamp_at, hood))
    out.append(bone("goad_lens", "goad_lamp", lamp_at, [cube((0, seat_y + 15, -5), (9, 7, 4))]))
    return out


def chain() -> list[dict]:
    out, parent = [], "shackle"
    x, y, z = SHACKLE[0] - 10, 5.0, SHACKLE[2]
    for i in range(CHAIN):
        z0 = z + CHAIN_LINK * i
        flat = [cube((x, y, z0 + 9.5), (11, 3, 3)), cube((x, y, z0 + 1.5), (11, 3, 3)),
                cube((x - 4, y, z0 + 5.5), (3, 3, 11)), cube((x + 4, y, z0 + 5.5), (3, 3, 11))]
        zb = z0 + 17
        up = [cube((x, y + 4, zb + 5.5), (3, 3, 11)), cube((x, y - 4, zb + 5.5), (3, 3, 11)),
              cube((x, y, zb + 1.5), (3, 11, 3)), cube((x, y, zb + 9.5), (3, 11, 3))]
        out.append(bone(f"chain_{i}", parent, (x, y, z0), flat + up))
        parent = f"chain_{i}"
    return out


def segments() -> list[dict]:
    out, parent = [], "collar"
    for i in range(SEGS):
        k = taper(i)
        p = joint(i)
        n = f"{i:02d}"
        c = (0, p[1], p[2] + PITCH / 2)
        out.append(bone(f"seg_{n}", parent, p, []))
        out.append(bone(f"flesh_{n}", f"seg_{n}", p, plus(c, 60 * k, 30 * k, PITCH)))
        plate = octo(c, 34 * k, 5 * k, PLATE)
        plate += [cube((0, p[1] + 34 * k, p[2] + PITCH / 2 + d), (14 * k, 2, 3)) for d in (-12, 0, 12)]  # the bolts
        out.append(bone(f"plate_{n}", f"seg_{n}", p, plate))
        if i > 0:  # the seam ahead of this segment, sunk in the band between its plate and the one before
            out.append(bone(f"seam_{i - 1:02d}", f"seg_{n}", p, octo(p, 28.5 * k, 6 * k, 10)))
        parent = f"seg_{n}"
    return out


def tail() -> list[dict]:
    k = taper(SEGS)
    p = (0.0, joint(SEGS - 1)[1] - 2, COLLAR + PITCH * SEGS)
    body = plus((0, p[1] - 2, p[2] + 20), 48, 28, 40) + plus((0, p[1] - 4, p[2] + 50), 36, 20, 22)
    body += octo((0, p[1] - 2, p[2] + 14), 25 * k / 0.7, 4, 24)
    out = [bone("tail", f"seg_{SEGS - 1:02d}", p, body)]
    end = p[2] + 61
    for side, sx in (("l", 1), ("r", -1)):
        out.append(bone(f"tail_lip_{side}", "tail", (sx * 9, p[1] - 4, end - 4),
                        [cube((sx * 5, p[1] - 4, end - 1), (9, 22, 6))]))
    wire = [cube((0, p[1] - 4 + dy, end + 2.5), (16, 1.5, 1.5)) for dy in (-8, -4, 0, 4, 8)]
    out.append(bone("tail_wire", "tail", (0, p[1] - 4, end + 2), wire))
    return out


def model() -> dict:
    bones = [bone("root", None, (0, AXIS, 0), [])]
    bones += collar() + head() + chain() + segments() + tail()
    return geometry("sapper_leviathan", bones, 52, 8, 2)


def materials() -> dict:
    flesh = {"material": "blood", "cracks": "wound"}
    bronze = {"material": "bellbronze", "finish": ["verdigris", "rivets"]}
    out = {"root": flesh, "collar": {"material": "crude_oil", "finish": ["stitching"], "cracks": "wound"},
           "collar_buckles": {"material": "brass"}, "shackle": {"material": "iron", "finish": ["rust"]},
           "goad_seat": {"material": "brass", "finish": ["filigree"]}, "goad_lamp": {"material": "brass"},
           "goad_lens": {"material": "resonance", "finish": ["glow"]},
           "head": flesh, "head_cap": bronze, "scar": {"material": "bone"}, "throat": {"material": "ink"},
           "tail": flesh, "tail_lip_l": {"material": "blood", "finish": ["hot"]},
           "tail_lip_r": {"material": "blood", "finish": ["hot"]}, "tail_wire": {"material": "bellbronze"}}
    for side in "lr":
        out[f"goad_coil_{side}"] = {"material": "copper"}
        out[f"goad_core_{side}"] = {"material": "resonance", "finish": ["glow"]}
    for name in MAWS:
        out[f"jaw_{name}"] = bronze
        out[f"teeth_{name}"] = {"material": "steel"}
    for i in range(CHAIN):
        out[f"chain_{i}"] = {"material": "iron", "finish": ["rust"]}
    seam = {"material": "blood", "finish": ["hot", "glow"], "cracks": "wound"}
    for i in range(SEGS):
        n, first = f"{i:02d}", f"{i % 2:02d}"
        alike = taper(i) == 1.0 and i > 1  # a full-girth ring wears the skin of seg_00 or seg_01
        out[f"flesh_{n}"] = {**flesh, "same": f"flesh_{first}"} if alike else flesh
        out[f"plate_{n}"] = {**bronze, "same": f"plate_{first}"} if alike else bronze
        if i < SEGS - 1:  # seam_NN rides seg_(NN+1), so it is full girth while that segment is
            out[f"seam_{n}"] = {**seam, "same": f"seam_{i % 2:02d}"} if taper(i + 1) == 1.0 and i > 1 else seam
    return out


def main() -> None:
    from sapper_leviathan_moves import choreo, effects
    geo = model()
    write(HERE, {"sapper_leviathan.geo.json": geo, "sapper_leviathan.materials.json": materials(),
                 "sapper_leviathan.animation.json": {"format_version": "1.8.0", "animations": {}},
                 "sapper_leviathan.choreo.json": choreo(geo["minecraft:geometry"][0]),
                 "sapper_leviathan.effects.json": effects()})


if __name__ == "__main__":
    sys.path.insert(0, HERE)
    main()
