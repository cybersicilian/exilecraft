#!/usr/bin/env python3
"""Build the Siege Loom's drafts from its plan (docs/bosses/13-siege-loom.md, Model and Animations).

    python3 tools/textures/boss_drafts/siege_loom_rig.py && python3 tools/textures/bosses.py --only siege_loom

Writes ``siege_loom.geo.json``, ``siege_loom.materials.json``, an empty ``siege_loom.animation.json`` (every clip is
choreographed: ``siege_loom_moves.py``), ``siege_loom.choreo.json`` and ``siege_loom.effects.json`` beside this file,
which ``bosses.py`` paints and bakes into the mod. Safe to run again. Model pixels, y up, feet at 0, front -z (west,
the reed's side). Model x is the hangar's width (the beam's length), z its length (the gantry rolls on z).

A bridge crane that is a loom, in Acts 8-9's chipped white enamel, chrome and deep-space violet, 25 blocks across:

- ``beam`` (no cubes) > ``girder_l`` / ``girder_r``: the box girder's two halves (enamel web; ``_trim`` the engine-
  bronze flanges and stiffeners), each hinged at its end truck, so the death sags the middle. l is its left, +x in
  the file (GeckoLib mirrors it).
- ``truck_l`` / ``truck_r``: the end trucks riding the runway at y 6 blocks, each on ``_wheel_f`` / ``_wheel_b``
  (chrome, they roll about x), with a ``shuttle_box_l`` / ``_r`` hung at the reed's end: ``shuttle_lid_*`` hinged at
  its outboard edge (z turns it open), ``picker_*`` the picking stick that draws back and snaps.
- ``reed``: the full-width comb hung off the beam's west face on two swords (header, race), ``reed_teeth`` its 21
  chrome dents. It turns about x on the swords' pivot: +x tips it back under the beam, -x swings it forward (the beat).
- ``trolley`` (slides along x: CARRIAGE_Z) rides the girder's top flange: the saddle, rollers, four fairleads, the
  hoist ``chain_0..3`` (drawn up inside the housing and head; they pay out for the drop), and ``jacquard``, the card
  head on top: ``jacquard_lamps`` (its two Resonance eyes, facing west), ``card_drum`` with the twelve-card
  ``card_loop``, the ``reader`` bar across its east face with ``needles`` under it, and the ``chute`` rails down which
  the ``card`` hangs, 6 x 3 blocks, 1.5 east of the harness: ``card_rims`` (brass), ``hole_0..25`` (glowing, shown when
  punched: 0-10 the thread holes, odd threads in the top row, 11-25 the cell holes, row by row from the west) and
  ``plug_0..25`` (brass slugs, shown when plugged).
- ``carriage`` hangs from the trolley under the beam (it drops 48 px for the drop box): the housing, ``carriage_trim``
  and ``carriage_panels``, and ``harness``, whose foot is in melee reach at y 3, with ``heddle_0..10`` (one a warp
  thread; a chosen heddle rises) and their glowing ``heddle_*_eye``.
- ``twin_trolley``: Dissonant phase 3's second carriage, the same build without the jacquard head, latched over the
  first; the game hides it until the split.
"""
from __future__ import annotations

import math
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from geo_build import cube, ring, rod  # noqa: E402
from geo_rig import bone, geometry, write  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
HALF = 200.0  # the beam's half-length: 25 blocks across
TRUCK_X = 192.0
BEAM = (127.0, 141.0)  # the girder's underside and top
RUNWAY = 96.0  # the runway rails' top, y 6 blocks
WHEEL_R = 6.0
REED_PIVOT = (0.0, 124.0, -18.0)
REED_X = 168.0  # the swords
TEETH = 21
HOUSING = (100.0, 126.0)
HARNESS_FOOT = 48.0
HEDDLES = 11
HEDDLE_X = [-30.0 + 6.0 * i for i in range(HEDDLES)]
CARD_Z = 24.0
CARD_TOP = 72.0
READER_Y = 150.0  # the reader bar's underside; the card slides up the chute to it
CARD_RISE = READER_Y - CARD_TOP  # how far the card travels between hanging and the reader
DRUM_Y = 187.0
DRUM_R = 6.0
LOOP_R = 10.0
CHAIN_X, CHAIN_Z = 20.0, 12.0
SIDES = {"l": 1, "r": -1}


def holes() -> list[tuple[float, float]]:
    """The card's 26 hole centres (x, y): threads 0-10 (even in the top row of six, odd in the staggered row of
    five), then the 5 x 3 cells, top row first, west to east as the card faces."""
    out = [(-40.0 + 8.0 * i, 64.0 if i % 2 == 0 else 56.0) for i in range(HEDDLES)]
    out += [(-32.0 + 16.0 * c, y) for y in (44.0, 36.0, 28.0) for c in range(5)]
    return out


def wheel(c, r: float, thick: float) -> list[dict]:
    """A disc turning about x: two squares a quarter-turn apart, a flange on its inner side, a hub."""
    x, y, z = c
    return [cube(c, (thick, 2 * r, 2 * r)), cube(c, (thick, 2 * r, 2 * r), (45, 0, 0)),
            cube((x - math.copysign(thick / 2 + 0.5, x), y, z), (1, 2 * r + 2, 2 * r + 2)),
            cube((x + math.copysign(thick / 2 + 0.75, x), y, z), (1.5, 4, 4))]


def girder(side: str) -> list[dict]:
    sx = SIDES[side]
    web, trim = [], []
    for i in range(4):
        xc = sx * (25.0 + 50.0 * i)
        web.append(cube((xc, 134, 0), (50, 10, 12)))
        trim += [cube((xc, 140, 0), (50, 2, 18)), cube((xc, 128, 0), (50, 2, 18))]
    trim += [cube((sx * (12.5 + 25.0 * i), 134, 0), (2, 10, 17)) for i in range(8)]
    web.append(cube((sx * 196, 130, 0), (8, 24, 20)))  # the end gusset over the truck
    name = f"girder_{side}"
    return [bone(name, "beam", (sx * 196, 134, 0), web), bone(name + "_trim", name, (sx * 196, 134, 0), trim)]


def truck(side: str) -> list[dict]:
    sx = SIDES[side]
    x = sx * TRUCK_X
    name = f"truck_{side}"
    cab = [cube((x, 117, 0), (18, 18, 44)), cube((x - sx * 6, 131, 16), (10, 10, 14)),
           cube((x - sx * 6, 131, 16), (11, 4, 15))]  # the cab and its travel motor
    cab += [cube((x, 114, zz), (4, 4, 4)) for zz in (-24.0, 24.0)]  # buffers
    out = [bone(name, "beam", (x, 116, 0), cab)]
    for tag, zz in (("f", -15.0), ("b", 15.0)):
        c = (x, RUNWAY + WHEEL_R, zz)
        out.append(bone(f"{name}_wheel_{tag}", name, c, wheel(c, WHEEL_R, 4)))
    bx = sx * 184.0  # the shuttle box, hung at the reed's end, its mouth inboard
    box = [cube((bx, 80, -20), (20, 18, 18)), rod((x, 108, -12), (bx + sx * 4, 89, -16), 3),
           rod((x, 108, -28), (bx + sx * 4, 89, -24), 3),
           cube((bx - sx * 10.25, 78, -20), (0.5, 9, 11)),  # the dark mouth
           cube((bx - sx * 11, 78, -20), (3, 3, 6)), cube((bx - sx * 13, 78, -20), (2, 2, 3))]  # a shuttle's nose
    out.append(bone(f"shuttle_box_{side}", name, (bx, 80, -20), box))
    out.append(bone(f"shuttle_lid_{side}", f"shuttle_box_{side}", (bx + sx * 10, 89, -20),
                    [cube((bx, 90, -20), (21, 2, 19)), cube((bx - sx * 9, 91.5, -20), (2, 1, 8))]))
    px, py = bx + sx * 12, 73.0
    out.append(bone(f"picker_{side}", f"shuttle_box_{side}", (px, py, -20),
                    [cube((px, py + 12, -20), (3, 26, 3)), cube((px, py + 25, -20), (4, 4, 5)),
                     cube((px, py, -20), (5, 5, 5))], rotation=(0, 0, sx * 15)))
    return out


def reed() -> list[dict]:
    px, py, pz = REED_PIVOT
    frame = [cube((sx * REED_X, 105, pz), (6, 38, 6)) for sx in (-1, 1)]
    frame += [cube((-144 + 48 * i, 87, pz), (48, 6, 7)) for i in range(7)]  # the header
    frame += [cube((-144 + 48 * i, 60, pz - 1), (48, 4, 9)) for i in range(7)]  # the race the shuttle runs on
    frame += [cube((sx * REED_X, 124, pz), (8, 8, 8)) for sx in (-1, 1)]  # the swords' rocking shaft bosses
    pitch = 2 * 160.0 / (TEETH - 1)
    teeth = [cube((-160 + pitch * i, 73, pz), (2, 22, 1.5)) for i in range(TEETH)]
    return [bone("reed", "beam", REED_PIVOT, frame), bone("reed_teeth", "reed", REED_PIVOT, teeth)]


def card(prefix: str, parent: str, z: float) -> list[dict]:
    top = (0.0, CARD_TOP, z)
    plate = [cube((0, 48, z), (96, 48, 2)), cube((0, 73.5, z), (100, 3, 3)), cube((0, 50, z), (92, 1, 2.5))]
    out = [bone(f"{prefix}card", parent, top, plate),
           bone(f"{prefix}card_rims", f"{prefix}card", top, [cube((x, y, z), (7, 7, 2.5)) for x, y in holes()])]
    for i, (x, y) in enumerate(holes()):
        out.append(bone(f"{prefix}hole_{i}", f"{prefix}card", (x, y, z), [cube((x, y, z), (5, 5, 3))]))
        out.append(bone(f"{prefix}plug_{i}", f"{prefix}card", (x, y, z),
                        [cube((x, y, z), (6, 6, 4)), cube((x, y, z - 2.25), (3, 3, 0.5))]))
    return out


def carriage(prefix: str, parent: str) -> list[dict]:
    hy = (HOUSING[0] + HOUSING[1]) / 2
    name = prefix + "carriage"
    out = [bone(name, parent, (0, hy, 0), [cube((0, hy, 0), (64, 26, 32))]),
           bone(name + "_trim", name, (0, hy, 0),
                [cube((0, HOUSING[0] + 1.5, 0), (66, 3, 34)), cube((0, HOUSING[1] - 1, 0), (66, 2, 34))]
                + [cube((sx * 32, hy, sz * 16), (3, 26, 3)) for sx in (-1, 1) for sz in (-1, 1)]),
           bone(name + "_panels", name, (0, hy, 0), [cube((0, hy, sz * 16.25), (52, 16, 0.5)) for sz in (-1, 1)])]
    h = prefix + "harness"
    top, foot = HOUSING[0], HARNESS_FOOT
    out.append(bone(h, name, (0, top, 0),
                    [cube((0, top - 2.5, 0), (72, 5, 8)), cube((0, foot + 2.5, 0), (72, 5, 8))]
                    + [cube((sx * 34, (top + foot) / 2, 0), (4, top - foot - 10, 4)) for sx in (-1, 1)]
                    + [cube((sx * 37, foot + 2.5, 0), (3, 7, 10)) for sx in (-1, 1)]))
    mid = (top + foot) / 2
    if prefix:  # the twin's heddles are one piece: it never sheds on its own
        out.append(bone(prefix + "heddles", h, (0, top, 0), [cube((x, mid, 0), (1, 40, 1)) for x in HEDDLE_X]))
        out.append(bone(prefix + "heddle_eyes", prefix + "heddles", (0, mid, 0),
                        [cube((x, mid, 0), (3, 4, 2)) for x in HEDDLE_X]))
    else:
        for i, x in enumerate(HEDDLE_X):
            out.append(bone(f"heddle_{i}", h, (x, top - 5, 0), [cube((x, mid, 0), (1, 40, 1))]))
            out.append(bone(f"heddle_{i}_eye", f"heddle_{i}", (x, mid, 0), [cube((x, mid, 0), (3, 4, 2))]))
    return out


def trolley(prefix: str) -> list[dict]:
    name = prefix + "trolley"
    saddle = [cube((0, 143.5, 0), (60, 5, 26))]
    saddle += [cube((sx * CHAIN_X, 132, sz * CHAIN_Z), (6, 20, 5)) for sx in (-1, 1) for sz in (-1, 1)]
    saddle += [cube((sx * 22, 141, sz * 13.5), (6, 6, 1)) for sx in (-1, 1) for sz in (-1, 1)]  # rollers
    out = [bone(name, "beam", (0, BEAM[1], 0), saddle)]
    for i, (sx, sz) in enumerate(((-1, -1), (1, -1), (-1, 1), (1, 1))):
        c = (sx * CHAIN_X, 139, sz * CHAIN_Z)
        out.append(bone(f"{prefix}chain_{i}", name, c, [cube((c[0], 139, c[2]), (2, 70, 2))]))
    head = prefix + "jacquard"
    if prefix:  # the twin carries only its reader, on a short post
        out.append(bone(head, name, (0, 146, 0), [cube((0, 154, 8), (24, 16, 20))]))
    else:
        body = [cube((0, 160, 0), (48, 28, 28)), cube((0, 175.5, 0), (52, 3, 32)), cube((0, 147.5, 0), (52, 3, 32)),
                cube((0, 169, -14.75), (44, 2, 1.5))]  # the head, cornice, plinth and brow
        body += [cube((sx * 26, 180, 0), (4, 20, 18)) for sx in (-1, 1)]  # the drum's cheeks
        out.append(bone(head, name, (0, 146, 0), body))
        out.append(bone("jacquard_panel", head, (0, 160, -14), [cube((0, 158, -14.25), (40, 18, 0.5))]))
        out.append(bone("jacquard_lamps", head, (0, 162, -14.5),
                        [cube((sx * 10, 162, -14.75), (6, 6, 1)) for sx in (-1, 1)]))
        drum = [cube((0, DRUM_Y, 0), (56, 3, 3))]  # the axle, then a twelve-sided drum
        drum += [cube((0, DRUM_Y, 0), (46, 2 * DRUM_R, 2 * DRUM_R * math.tan(math.pi / 12) + 0.4), (a, 0, 0))
                 for a in range(0, 180, 30)]
        out.append(bone("card_drum", head, (0, DRUM_Y, 0), drum))
        out.append(bone("card_loop", "card_drum", (0, DRUM_Y, 0),
                        ring((0, DRUM_Y, 0), LOOP_R, 1, 44, "yz", 12, 15, 375, 0.9)))
    reader = [cube((0, READER_Y + 4, CARD_Z - 2), (104, 8, 12))]
    reader += [rod((sx * 20, 152, 12), (sx * 50, READER_Y + 4, CARD_Z - 2), 3) for sx in (-1, 1)]
    out.append(bone(prefix + "reader", head, (0, READER_Y, CARD_Z), reader))
    out.append(bone(prefix + "needles", prefix + "reader", (0, READER_Y, CARD_Z),
                    [cube((-45 + 6 * i, READER_Y - 5, CARD_Z), (1, 10, 1)) for i in range(16)]))
    rails = [cube((sx * 50, (CARD_TOP + READER_Y) / 2 - 2, CARD_Z), (3, READER_Y - CARD_TOP + 4, 3)) for sx in (-1, 1)]
    out.append(bone(prefix + "chute", head, (0, READER_Y, CARD_Z), rails))
    out += card(prefix, prefix + "chute", CARD_Z)
    out += carriage(prefix, name)
    return out


def model() -> dict:
    bones = [bone("root", None, (0, 0, 0), []), bone("beam", "root", (0, 134, 0), [])]
    for side in SIDES:
        bones += girder(side) + truck(side)
    bones += reed() + trolley("") + trolley("twin_")
    return geometry("siege_loom", bones, 26, 13, 6)


def materials() -> dict:
    enamel = {"material": "enamel", "finish": ["chipped"]}
    bronze = {"material": "engine_bronze", "finish": ["rivets"]}
    chrome = {"material": "chrome"}
    out = {"root": enamel, "reed": {"material": "void_violet", "finish": ["rivets"]}, "reed_teeth": chrome}
    for side in SIDES:
        out.update({f"girder_{side}": enamel, f"girder_{side}_trim": bronze, f"truck_{side}": enamel,
                    f"truck_{side}_wheel_f": chrome, f"truck_{side}_wheel_b": chrome,
                    f"shuttle_box_{side}": {"material": "engine_bronze", "finish": ["chipped"]},
                    f"shuttle_lid_{side}": enamel, f"picker_{side}": {"material": "wood"}})
    for p in ("", "twin_"):
        out.update({p + "trolley": bronze, p + "jacquard": enamel, p + "reader": bronze, p + "needles": chrome,
                    p + "chute": chrome, p + "card": {"material": "void_violet"}, p + "card_rims": {"material": "brass"},
                    p + "carriage": enamel, p + "carriage_trim": bronze, p + "carriage_panels": {"material": "void_violet"},
                    p + "harness": {"material": "engine_bronze"}})
        for i in range(4):
            out[f"{p}chain_{i}"] = {"material": "steel", "finish": ["ticks"]}
        for i in range(len(holes())):
            out[f"{p}hole_{i}"] = {"material": "resonance", "finish": ["glow"], "cracks": "none"}
            out[f"{p}plug_{i}"] = {"material": "brass"}
    out.update({"jacquard_panel": {"material": "void_violet"}, "jacquard_lamps": {"material": "resonance", "finish": ["glow"]},
                "card_drum": {"material": "engine_bronze"}, "card_loop": {"material": "void_violet"},
                "twin_heddles": chrome, "twin_heddle_eyes": {"material": "resonance", "finish": ["glow"]}})
    for i in range(HEDDLES):
        out[f"heddle_{i}"] = chrome
        out[f"heddle_{i}_eye"] = {"material": "resonance", "finish": ["glow"]}
    return out


def main() -> None:
    from siege_loom_moves import choreo, effects
    geo = model()
    write(HERE, {"siege_loom.geo.json": geo, "siege_loom.materials.json": materials(),
                 "siege_loom.animation.json": {"format_version": "1.8.0", "animations": {}},
                 "siege_loom.choreo.json": choreo(geo["minecraft:geometry"][0]),
                 "siege_loom.effects.json": effects()})


if __name__ == "__main__":
    sys.path.insert(0, HERE)
    main()
