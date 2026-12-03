#!/usr/bin/env python3
"""Rebuild the Gale Orrery's rings in its draft model: the gale ring, its gimbal, the orbit and the filigree.

    python3 tools/textures/boss_drafts/gale_orrery_rig.py

Ian, 2026-12-03: the Orrery "needs more gimbal, animation, and delicate filigree". The draft from ChatGPT stepped its
curves out of stacked cubes; this replaces them with ``geo_build`` rings and rods, in place, and is safe to run again.
The armillary, from the outside in:

- ``gale_ring`` turns about the upright axis, pinned on the stem above and the bob's axle below: the outer gimbal.
  Its eight cracked slabs (``segment_N``) carry engraved filigree, a rim, finials and a Resonance jewel each
  (``ring_jewels``); ``edge_N`` is the glowing lip a gust shows.
- ``gimbal``, a fine gilt hoop pinned to the gale ring at its sides, tips about that pin axis: the inner gimbal.
- ``orbit`` holds the planets' wire paths; ``orbit_spin`` and ``orbit_spin_b`` carry each planet round on its own
  arm (A rising from the lower cap, B hanging from the upper, with a ``moon``), inside the gimbal, clear of the glass.
- ``vane`` points the wind above a fixed ``compass`` cross.

Radii keep every part clear of the next however they turn: the glass reaches 13, the planets 13 to 25 (B's moon,
on a crank above it, 24), the gimbal 25.5 to 26.5, the gale ring 28.5 to 37.5 and its finials 40.
"""
from __future__ import annotations

import json
import math
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from geo_build import cube, ring, rod  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
CY = 36.0
RING_MID, RING_THICK, RING_DEPTH, HALF = 33.0, 9.0, 9.0, 10.0
GIMBAL_R = 26.0
PLANET_A, PLANET_B = (19.0, 29.0), (19.0, 45.0)  # each planet's orbit: radius, height (a planet is 6 round)


def bone(geo: dict, name: str, parent: str, pivot: list[float], cubes: list[dict], rotation=None) -> None:
    bones = geo["bones"]
    found = next((b for b in bones if b["name"] == name), None)
    if found is None:
        found = {"name": name}
        after = max(i for i, b in enumerate(bones) if b["name"] == parent)
        bones.insert(after + 1, found)
    found.update({"parent": parent, "pivot": pivot, "cubes": cubes})
    if rotation is not None:
        found["rotation"] = rotation
    else:
        found.pop("rotation", None)


def slab_cubes(th: float) -> tuple[list[dict], list[dict], list[dict]]:
    """One gale slab of two straight halves at angle th (radians): body, rim and finials; its glowing lip; its jewel."""
    body, lip = [], []
    for h in (-1, 1):
        ph = th + math.radians(8.5 * h)
        turn = math.degrees(ph) - 90.0
        at = lambda r, z=0.0: (r * math.cos(ph), CY + r * math.sin(ph), z)  # noqa: E731
        body.append(cube(at(RING_MID), (HALF, RING_THICK, RING_DEPTH), (0, 0, -turn)))
        body.append(cube(at(RING_MID + RING_THICK / 2 - 1), (HALF, 2, RING_DEPTH + 2), (0, 0, -turn)))
        body.append(cube(at(RING_MID - RING_THICK / 2 + 0.5), (HALF, 1, RING_DEPTH + 1), (0, 0, -turn)))
        tip = th + math.radians(15.5 * h)
        base = (37.5 * math.cos(tip), CY + 37.5 * math.sin(tip), 0.0)
        end = (40.0 * math.cos(tip), CY + 40.0 * math.sin(tip), 0.0)
        body.append(rod(base, end, 0.5))
        lip.append(cube(at(RING_MID - RING_THICK / 2 - 0.25), (HALF - 1, 0.5, RING_DEPTH + 1), (0, 0, -turn)))
    # A small crown of three wires on the slab's crest, the middle one tallest.
    for da, length in ((-3.0, 2.0), (0.0, 3.0), (3.0, 2.0)):
        a = th + math.radians(da)
        body.append(rod((37.5 * math.cos(a), CY + 37.5 * math.sin(a), 0), ((37.5 + length) * math.cos(a),
                                                                          CY + (37.5 + length) * math.sin(a), 0), 0.5))
    jewel = cube((RING_MID * math.cos(th), CY + RING_MID * math.sin(th), -RING_DEPTH / 2 - 0.5), (2, 2, 1),
                 (0, 0, -(math.degrees(th) - 90.0)))
    return body, lip, [jewel]


def build(geo: dict) -> None:
    centre = [0.0, CY, 0.0]
    jewels = []
    for i in range(8):
        th = math.radians(22.5 + 45 * i)
        pivot = [round(RING_MID * math.cos(th), 3), round(CY + RING_MID * math.sin(th), 3), 0.0]
        body, lip, jewel = slab_cubes(th)
        bone(geo, f"segment_{i}", "gale_spin", pivot, body)
        bone(geo, f"edge_{i}", "gale_edges", pivot, lip)
        jewels += jewel
    bone(geo, "ring_jewels", "gale_spin", centre, jewels)
    # The inner gimbal: a level gilt hoop with eight beads, pinned to the gale ring's inner face at its sides.
    hoop = ring((0, CY, 0), GIMBAL_R, 1.0, 1.5, "xz", 40)
    beads = [cube((GIMBAL_R * math.cos(math.radians(a)), CY, GIMBAL_R * math.sin(math.radians(a))), (1.5, 2, 1.5))
             for a in range(0, 360, 45)]
    pins = [rod((s * (GIMBAL_R + 0.5), CY, 0), (s * 28.6, CY, 0), 1.0) for s in (-1, 1)]
    bone(geo, "gimbal", "gale_ring", centre, hoop + beads + pins)
    # The gale ring's bearing: two collars on the stem where it passes through the ring's top gap.
    bone(geo, "ring_axle", "gale_ring", centre, [cube((0, CY + 37.75, 0), (3, 1.5, 3)), cube((0, CY + 29.25, 0), (3, 1.5, 3))])
    orbits(geo)
    vane(geo)


def move_bones(geo: dict, names: tuple[str, ...], to: tuple[float, float, float]) -> None:
    """Moves bones (with their cubes) so the first one's pivot lands on ``to``."""
    moved = [b for b in geo["bones"] if b["name"] in names]
    first = next(b for b in moved if b["name"] == names[0])
    d = [t - p for t, p in zip(to, first["pivot"])]
    for b in moved:
        b["pivot"] = [round(p + q, 3) for p, q in zip(b["pivot"], d)]
        for c in b.get("cubes", []):
            c["origin"] = [round(p + q, 3) for p, q in zip(c["origin"], d)]
            if "pivot" in c:
                c["pivot"] = [round(p + q, 3) for p, q in zip(c["pivot"], d)]


def orbits(geo: dict) -> None:
    """A true orrery's orbits: each planet rides its own arm round the column at its own height, A rising from the
    lower cap, B hanging from the upper one with a moon of its own; a fine wire marks each path."""
    geo["bones"] = [b for b in geo["bones"] if not b["name"].startswith("orbit_arc_")]
    orbit = next(b for b in geo["bones"] if b["name"] == "orbit")
    orbit.pop("rotation", None)
    orbit["cubes"] = (ring((0, PLANET_A[1], 0), PLANET_A[0], 0.5, 0.5, "xz", 36)
                      + ring((0, PLANET_B[1], 0), PLANET_B[0], 0.5, 0.5, "xz", 40))
    for b in geo["bones"]:
        if b["name"] == "planet_a":
            b["parent"] = "orbit_spin"
        if b["name"] == "planet_b":
            b["parent"] = "orbit_spin_b"
    ra, ya = PLANET_A
    rb, yb = PLANET_B
    bone(geo, "orbit_spin", "orbit", [0.0, CY, 0.0],
         [rod((7.5, 17.5, 0), (ra - 4.5, ya - 2.5, 0), 1.0), cube((ra - 4.5, ya - 2.5, 0), (2, 2, 2)),
          cube((0, 17.0, 0), (4, 1.5, 4))])
    bone(geo, "orbit_spin_b", "orbit", [0.0, CY, 0.0],
         [rod((-6.5, 56.5, 0), (-(rb - 4.5), yb + 3.0, 0), 1.0), cube((-(rb - 4.5), yb + 3.0, 0), (2, 2, 2)),
          cube((0, 56.0, 0), (4, 1.5, 4))])
    move_bones(geo, ("planet_a",), (ra, ya, 0.0))
    move_bones(geo, ("planet_b", "planet_b_band"), (-rb, yb, 0.0))
    moon(geo, (-rb, yb, 0.0), 6.0)


def moon(geo: dict, at: tuple[float, float, float], radius: float) -> None:
    """B's moon on a crank, as an orrery carries one: a post up from the planet's pole and an arm out, so it circles
    above its planet as the planet turns and never swings out into the gimbal."""
    x, y, z = at
    top = y + radius + 3.0
    bone(geo, "moon", "planet_b", [x, y, z],
         [rod((x, y + radius - 0.5, z), (x, top + 0.25, z), 0.5), rod((x, top, z), (x, top, z - 3.0), 0.5),
          cube((x, top, z - 3.5), (2.5, 2.5, 2.5))])


def vane(geo: dict) -> None:
    """The weathervane, raised clear of the ring: a long arrow built as a cross (a plate upright and a plate level) so
    it reads from every side, a stepped head and a fletched tail, the pearl at its hub; under it a compass cross that
    does not turn, each arm ending in a ball."""
    top = 86.0
    stem = next(b for b in geo["bones"] if b["name"] == "stem")
    stem["cubes"] = [cube((0, 73.0, 0), (2, 26, 2)), cube((0, 66.0, 0), (4, 2, 4)), cube((0, top - 3.5, 0), (3, 1.5, 3))]
    arms = []
    for ax, az in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        arms.append(rod((ax * 1.0, 78.0, az * 1.0), (ax * 10.0, 78.0, az * 10.0), 0.5))
        arms.append(cube((ax * 11.0, 78.0, az * 11.0), (2, 2, 2)))
    bone(geo, "compass", "core", [0.0, 78.0, 0.0], arms)
    geo["bones"] = [b for b in geo["bones"] if b["name"] != "vane_fin"]
    cubes = [cube((0, top, 0), (1.5, 1.5, 34))]                     # the shaft, nose to tail
    for i, half in enumerate((0.5, 1.5, 2.5, 3.5, 4.5)):             # the head, stepped wider toward the shaft
        z = -23.5 + i * 1.5
        cubes.append(cube((0, top, z), (half * 2, 0.5, 1.5)))          # level plate
        cubes.append(cube((0, top, z), (0.5, half * 2, 1.5)))          # upright plate
    for i, half in enumerate((2.0, 3.0, 4.0, 5.0)):                  # the fletching, cut in steps
        z = 11.0 + i * 2.0
        cubes.append(cube((0, top + half / 2, z), (0.5, half, 2)))
        cubes.append(cube((0, top - half / 2, z), (0.5, half, 2)))
        cubes.append(cube((half / 2, top, z), (half, 0.5, 2)))
        cubes.append(cube((-half / 2, top, z), (half, 0.5, 2)))
    for b in geo["bones"]:
        if b["name"] == "vane":
            b["pivot"], b["cubes"] = [0.0, top, 0.0], cubes
        if b["name"] == "pearl":
            b["pivot"], b["cubes"] = [0.0, top, 0.0], [cube((0, top, 0), (3, 3, 3))]


def planet_model(geo: dict) -> None:
    """The loose planets (``orrery_planet``) match the ones on the arms: B keeps its moon when it breaks free."""
    b = next(b for b in geo["bones"] if b["name"] == "planet_b")
    moon(geo, tuple(b["pivot"]), 8.0)


def rebuild(name: str, fn) -> str:
    path = os.path.join(HERE, name + ".geo.json")
    with open(path) as f:
        doc = json.load(f)
    fn(doc["minecraft:geometry"][0])
    with open(path, "w") as f:
        json.dump(doc, f, indent=1)
    return path


def main() -> None:
    path = rebuild("gale_orrery", build)
    rebuild("orrery_planet", planet_model)
    mats_path = os.path.join(HERE, "gale_orrery.materials.json")
    with open(mats_path) as f:
        mats = json.load(f)
    for i in range(8):
        mats[f"segment_{i}"] = {"material": "brass", "finish": ["verdigris", "filigree"]}
    mats["ring_jewels"] = {"material": "resonance", "finish": ["glow"]}
    mats["gimbal"] = {"material": "gold", "finish": ["ticks"]}
    mats["ring_axle"] = {"material": "brass", "finish": []}
    mats["orbit"] = {"material": "brass", "finish": []}
    mats["orbit_spin"] = {"material": "brass", "finish": []}
    mats["orbit_spin_b"] = {"material": "brass", "finish": []}
    mats["moon"] = {"material": "silver", "finish": []}
    mats["compass"] = {"material": "gold", "finish": []}
    mats["stem"] = {"material": "brass", "finish": []}
    for name in ("cap_top", "cap_bottom", "vane"):  # the vane is gilt plate now, not a cloth flag
        mats[name] = {"material": "brass", "finish": ["verdigris", "filigree"]}
    with open(mats_path, "w") as f:
        f.write(json.dumps(mats, indent=1) + "\n")
    print("rebuilt", path)


if __name__ == "__main__":
    main()
