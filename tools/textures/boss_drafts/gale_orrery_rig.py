#!/usr/bin/env python3
"""Rebuild the Gale Orrery's rings in its draft model: the gale ring, its gimbal, the orbit and the filigree.

    python3 tools/textures/boss_drafts/gale_orrery_rig.py

Ian, 2026-12-03: the Orrery "needs more gimbal, animation, and delicate filigree". The draft from ChatGPT stepped its
curves out of stacked cubes; this replaces them with ``geo_build`` rings and rods, in place, and is safe to run again.
The armillary, from the outside in:

- ``gale_ring`` turns about the upright axis, pinned on the stem above and the bob's axle below: the outer gimbal.
  Its eight cracked slabs (``segment_N``) carry engraved filigree, a rim, finials and a Resonance jewel each
  (``ring_jewels``); ``edge_N`` is the glowing lip a gust shows.
- ``gimbal``, a fine gilt hoop pinned to the gale ring at its sides, tips about that pin axis: the inner gimbal. Its
  pins are the ``gimbal`` bone; the hoop is eight segments (``gimbal_N``, a bead in the middle of each).
- ``orbit`` holds the planets' wire tracks, each in four quarters (``orbit_a_N``, ``orbit_b_N``); ``orbit_spin`` and
  ``orbit_spin_b`` carry each planet round on its own arm (A rising from the lower cap, B hanging from the upper, with
  a ``moon``), inside the gimbal, clear of the glass.

Ian, 2026-12-03: "each individual ring segment should be individually destructible". Every gimbal segment and track
quarter is its own bone, so each is its own part hitbox in Exile Frontier's ``GaleOrreryEntity`` and hides once broken.
- ``vane`` points the wind above a fixed ``compass`` cross.
- ``storm``, the thundercloud in the glass, is drawn in to 80% of the draft's, and six stepped bolts (``bolt_N`` under
  ``bolts``) cross the clear glass round it; the crackle clip flicks them on and off (#2003).

It also writes ``loose_storm.geo.json``, the storm let out when the glass breaks (``loose_storm_model``).

Radii keep every part clear of the next however they turn (Ian, 2026-12-03: "The orrery's rotating rings shouldn't
cut through the planets"): the glass reaches 14.8 at its waist, the planets 15 to 30.4 from the centre (B's band
and its moon, on a short crank above it, inside that), the gimbal 31 to 33, the gale ring 33 to 42.5 and its finials
45. Each orbit's wire runs under its planet, a track it rides over.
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
# Ian, 2026-12-03: "The orrery's rotating rings shouldn't cut through the planets". A planet is 14 across corner to
# corner and the glass's waist reaches 14.8, so the planets ride out to 30.4 from the centre; the gimbal hoop sits at
# 32 (its beads 31 to 33) and the gale ring's inner lip at 33: neither passes through a planet however they turn.
RING_MID, RING_THICK, RING_DEPTH, HALF = 38.0, 9.0, 9.0, 10.0
OUT = RING_MID + RING_THICK / 2   # the gale ring's outer face; its finials and crown wires stand on it
INNER = RING_MID - RING_THICK / 2
GIMBAL_R = 32.0
# Each planet's orbit: radius, height (a planet is 6 round, 7 to its corners). A rides clear of the glass's waist
# (14.8) and B of its shoulder, and both inside the gimbal (31), through every turn of planet and orbit.
PLANET_A, PLANET_B = (21.75, 29.0), (19.0, 45.0)
TRACK_DROP = 7.5  # each orbit's wire runs this far under its planet's middle: a track it rides over, not through
# The rings' breakable segments, as GaleOrreryEntity names them: the gimbal hoop in eighths, each track in quarters.
GIMBAL_SEGMENTS, TRACK_SEGMENTS = 8, 4
TRACKS = (("a", PLANET_A), ("b", PLANET_B))
# The thundercloud in the glass, as the draft drew it: each puff (centre, long, short) three crossed boxes. It is built
# at CLOUD_SCALE about the glass's middle (#2003), so there is clear glass between it and the wall for the bolts.
STORM_PUFFS = [((-5, 37, 0), 10, 8), ((1, 40, 1), 12, 10), ((5, 36, -1), 10, 8), ((-3, 32, -2), 10, 8),
               ((3, 31, 1), 8, 6), ((-2, 43, 0), 8, 6)]
CLOUD_SCALE = 0.8
# Ian, 2026-12-03: "The glass vial in the orrery should have animated electricity" (#2003). Each bolt's corners
# (x, y, z) in a plane through the glass's axis, from the cloud out to the wall: it runs level to the next corner's x,
# jogs in depth to its z, then drops or climbs to its y, stepped like the loose storm's forks. The crackle clip
# (gale_orrery_choreo.py) flicks each on and off and turns it about the upright, so one bolt strikes many places.
BOLTS = [
    [(7, 37, 0), (8, 36, 1), (8, 34, 1), (10, 33, -1), (10, 31, 0)],                    # cloud to the waist
    [(7, 33, 0), (8, 34, -1), (8, 36, -1), (9, 37, 1), (9, 39, 0)],                      # cloud up the wall
    [(4, 29, 0), (6, 28, 1), (6, 25, 1), (7, 24, 0), (7, 22, 0), (5, 21, 0)],            # down to the collar
    [(-3, 29, 0), (-4, 27, -1), (-3, 25, -1), (-5, 23, 1), (-4, 21, 0)],                 # down, the other side
    [(3, 44, 0), (5, 46, -1), (5, 47, -1), (4, 49, 1), (3, 51, 0), (2, 54, 0)],          # up to the top collar
    [(5, 42, 0), (7, 43, 1), (7, 41, 1), (8.5, 40, -1), (8.5, 38, 0)],                   # over the cloud's shoulder
]
BOLT_THICK = 1.5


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
        base = (OUT * math.cos(tip), CY + OUT * math.sin(tip), 0.0)
        end = ((OUT + 2.5) * math.cos(tip), CY + (OUT + 2.5) * math.sin(tip), 0.0)
        body.append(rod(base, end, 0.5))
        lip.append(cube(at(RING_MID - RING_THICK / 2 - 0.25), (HALF - 1, 0.5, RING_DEPTH + 1), (0, 0, -turn)))
    # A small crown of three wires on the slab's crest, the middle one tallest.
    for da, length in ((-3.0, 2.0), (0.0, 3.0), (3.0, 2.0)):
        a = th + math.radians(da)
        body.append(rod((OUT * math.cos(a), CY + OUT * math.sin(a), 0), ((OUT + length) * math.cos(a),
                                                                      CY + (OUT + length) * math.sin(a), 0), 0.5))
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
    # The inner gimbal: a level gilt hoop pinned to the gale ring's inner face at its sides. The pins stay with the
    # ring; the hoop is eight segments, a bead in the middle of each, that break apart one by one.
    pins = [rod((s * (GIMBAL_R + 0.5), CY, 0), (s * (INNER + 0.1), CY, 0), 1.0) for s in (-1, 1)]
    bone(geo, "gimbal", "gale_ring", centre, pins)
    span = 360.0 / GIMBAL_SEGMENTS
    for i in reversed(range(GIMBAL_SEGMENTS)):  # each goes in after the gimbal, so in reverse they read in order
        a = span * i
        arc = ring((0, CY, 0), GIMBAL_R, 1.0, 1.5, "xz", 40 // GIMBAL_SEGMENTS, start=a - span / 2, end=a + span / 2)
        bead = cube((GIMBAL_R * math.cos(math.radians(a)), CY, GIMBAL_R * math.sin(math.radians(a))), (1.5, 2, 1.5))
        bone(geo, f"gimbal_{i}", "gimbal", centre, arc + [bead])
    # The gale ring's bearing: two collars on the stem where it passes through the ring's top gap.
    bone(geo, "ring_axle", "gale_ring", centre, [cube((0, CY + OUT + 0.25, 0), (3, 1.5, 3)),
                                                cube((0, CY + INNER + 0.75, 0), (3, 1.5, 3))])
    orbits(geo)
    vane(geo)
    planet_cracks(geo)
    glass_wear(geo)
    storm_glass(geo)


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
    orbit["cubes"] = []
    span = 360.0 / TRACK_SEGMENTS  # quarters from 0, so each one's box is as small as a quarter's can be
    for track, (r, y) in reversed(TRACKS):
        for j in reversed(range(TRACK_SEGMENTS)):
            bone(geo, f"orbit_{track}_{j}", "orbit", [0.0, CY, 0.0],
                 ring((0, y - TRACK_DROP, 0), r, 0.5, 0.5, "xz", 40 // TRACK_SEGMENTS, start=span * j,
                      end=span * (j + 1)))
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
    band = next(b for b in geo["bones"] if b["name"] == "planet_b_band")
    band["cubes"] = [cube((-rb, yb, 0.0), (12, 2, 8)), cube((-rb, yb, 0.0), (8, 2, 12))]  # trimmed clear of the gimbal
    moon(geo, (-rb, yb, 0.0), 6.0, arm=2.0, lift=1.5)  # short and low: it circles clear of the gimbal


def moon(geo: dict, at: tuple[float, float, float], radius: float, arm: float = 3.0, lift: float = 3.0) -> None:
    """B's moon on a crank, as an orrery carries one: a post up from the planet's pole and an arm out, so it circles
    above its planet as the planet turns and never swings out into the gimbal."""
    x, y, z = at
    top = y + radius + lift
    bone(geo, "moon", "planet_b", [x, y, z],
         [rod((x, y + radius - 0.5, z), (x, top + 0.25, z), 0.5), rod((x, top, z), (x, top, z - arm), 0.5),
          cube((x, top, z - arm - 0.5), (2.5, 2.5, 2.5))])


def vane(geo: dict) -> None:
    """The weathervane, raised clear of the ring: a long arrow built as a cross (a plate upright and a plate level) so
    it reads from every side, a stepped head and a fletched tail, the pearl at its hub; under it a compass cross that
    does not turn, each arm ending in a ball."""
    rose = CY + OUT + 6.5  # the compass, clear above the ring's finials as they turn past
    top = rose + 8.0
    stem = next(b for b in geo["bones"] if b["name"] == "stem")
    stem["cubes"] = [cube((0, (60.0 + top - 2.0) / 2, 0), (2, top - 62.0, 2)), cube((0, 66.0, 0), (4, 2, 4)),
                     cube((0, top - 3.5, 0), (3, 1.5, 3))]
    arms = []
    for ax, az in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        arms.append(rod((ax * 1.0, rose, az * 1.0), (ax * 10.0, rose, az * 10.0), 0.5))
        arms.append(cube((ax * 11.0, rose, az * 11.0), (2, 2, 2)))
    bone(geo, "compass", "core", [0.0, rose, 0.0], arms)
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


def profile(b: dict) -> dict[float, float]:
    """A stacked-slice body's radius about its pivot's upright axis, by slice height (its cubes are level slices)."""
    px, _, pz = b["pivot"]
    out: dict[float, float] = {}
    for c in b["cubes"]:
        (x, y, z), (w, h, d) = c["origin"], c["size"]
        r = max(abs(x - px), abs(x + w - px), abs(z - pz), abs(z + d - pz))
        for yy in (y, y + h):
            out[yy] = max(out.get(yy, 0.0), r)
    return out


def crack(b: dict, azimuth: float, y0: float, y1: float, step: float = 2.5, jag: float = 14.0) -> list[dict]:
    """A crack down a stacked-slice body's skin: rods just proud of the surface, zigzagging about one meridian."""
    px, _, pz = b["pivot"]
    prof = profile(b)
    ys = sorted(prof)
    radius = lambda y: max(prof[k] for k in ys if abs(k - y) <= 1.0) if any(abs(k - y) <= 1.0 for k in ys) else 0.0  # noqa: E731
    pts, y, i = [], y0, 0
    while (y <= y1) if y1 > y0 else (y >= y1):
        a = math.radians(azimuth + (jag if i % 2 else -jag) * (0.5 + 0.5 * ((i * 7) % 3) / 2))
        r = radius(y) + 0.3
        pts.append((px + r * math.cos(a), y, pz + r * math.sin(a)))
        y += step if y1 > y0 else -step
        i += 1
    return [rod(p, q, 0.5) for p, q in zip(pts, pts[1:])]


def wear_bones(geo: dict, name: str, first: list[tuple], second: list[tuple]) -> None:
    """``<name>_crack1`` and ``_crack2`` (BossWear shows them as the zone wears), each a few cracks down its skin."""
    b = next(b for b in geo["bones"] if b["name"] == name)
    for level, cracks in (("crack1", first), ("crack2", second)):
        bone(geo, f"{name}_{level}", name, list(b["pivot"]), [r for c in cracks for r in crack(b, *c)])


def planet_cracks(geo: dict) -> None:
    for name in ("planet_a", "planet_b"):
        b = next(b for b in geo["bones"] if b["name"] == name)
        ys = sorted(profile(b))
        lo, hi = ys[0] + 1.0, ys[-1] - 1.0
        wear_bones(geo, name, [(20, hi, lo), (140, hi - 2, lo + 3)], [(250, hi, lo + 2), (320, lo, hi - 3)])


def glass_wear(geo: dict) -> None:
    """The storm glass cracks as it wears, light from the storm leaking through (glowing), and once it shatters only
    jagged teeth stand at its two collars (``glass_stump``)."""
    wear_bones(geo, "glass", [(30, 52, 22), (200, 48, 28)], [(110, 54, 18), (290, 50, 20), (160, 34, 22)])
    b = next(b for b in geo["bones"] if b["name"] == "glass")
    prof = profile(b)
    teeth = []
    for i in range(14):
        a = math.radians(i * 360 / 14 + 7)
        for base, sign, r in ((17.0, 1, prof[18]), (55.0, -1, prof[54])):
            h = 2.0 + (i * 5) % 4
            teeth.append(cube((r * math.cos(a), base + sign * h / 2, r * math.sin(a)), (1.5, h, 1.5), (0, -math.degrees(a), 0)))
    bone(geo, "glass_stump", "core", [0.0, CY, 0.0], teeth)


def puff_centre(c: tuple) -> list[float]:
    """A draft puff's centre, drawn in to CLOUD_SCALE about the glass's middle (gale_orrery_choreo.py keys from it)."""
    return [round(m + (v - m) * CLOUD_SCALE, 3) for v, m in zip(c, (0.0, CY, 0.0))]


def bolt_cubes(points: list[tuple]) -> list[dict]:
    out = []
    for (x0, y0, z0), (x1, y1, z1) in zip(points, points[1:]):
        if x1 != x0:
            out.append(cube(((x0 + x1) / 2, y0, z0), (abs(x1 - x0) + BOLT_THICK, BOLT_THICK, BOLT_THICK)))
        if z1 != z0:
            out.append(cube((x1, y0, (z0 + z1) / 2), (BOLT_THICK, BOLT_THICK, abs(z1 - z0) + BOLT_THICK)))
        if y1 != y0:
            out.append(cube((x1, (y0 + y1) / 2, z1), (BOLT_THICK, abs(y1 - y0) + BOLT_THICK, BOLT_THICK)))
    return out


def storm_glass(geo: dict) -> None:
    """The thundercloud in the glass, drawn in (``puff_N``), and its crackling bolts (``bolt_N`` under ``bolts``, turning
    with the storm). Every bolt must stay inside the glass whichever way it turns: its farthest corner within the
    glass's slice radius at each height it spans, less the stepped octagon's notch (93%) and half a pixel."""
    for i, (c, long, short) in enumerate(STORM_PUFFS):
        at, a, b = puff_centre(c), long * CLOUD_SCALE, short * CLOUD_SCALE
        bone(geo, f"puff_{i}", "storm", at, [cube(at, (a, b, b)), cube(at, (b, a, b)), cube(at, (b, b, a))])
    pivot = list(next(b for b in geo["bones"] if b["name"] == "storm")["pivot"])
    bone(geo, "bolts", "storm", pivot, [])
    for i in reversed(range(len(BOLTS))):  # each goes in after ``bolts``, so in reverse they read in order
        bone(geo, f"bolt_{i}", "bolts", pivot, bolt_cubes(BOLTS[i]))
    reach: dict[int, float] = {}
    for c in next(b for b in geo["bones"] if b["name"] == "glass")["cubes"]:
        (x, y, z), (w, h, d) = c["origin"], c["size"]
        for yy in range(int(y), int(y + h)):
            reach[yy] = max(reach.get(yy, 0.0), abs(x), abs(x + w), abs(z), abs(z + d))
    out = []
    for i, points in enumerate(BOLTS):
        for c in bolt_cubes(points):
            (x, y, z), (w, h, d) = c["origin"], c["size"]
            r = max(math.hypot(px, pz) for px in (x, x + w) for pz in (z, z + d))
            out += [(i, yy) for yy in range(math.floor(y), math.ceil(y + h)) if r > 0.93 * reach.get(yy, 0.0) - 0.5]
    if out:
        raise SystemExit(f"bolts through the storm glass (bolt, height): {sorted(set(out))}")


def planet_model(geo: dict) -> None:
    """The loose planets (``orrery_planet``) match the ones on the arms: B keeps its moon when it breaks free, and
    both crack as they are hurt (the model shows the cracks by health)."""
    b = next(b for b in geo["bones"] if b["name"] == "planet_b")
    x, y, z = b["pivot"]
    moon(geo, (x, y, z), 8.0, arm=2.5, lift=2.0)  # the arm planet's short crank, at the loose planet's size
    band = next(c for c in geo["bones"] if c["name"] == "planet_b_band")
    band["cubes"] = [cube((x, y, z), (16, 2, 11)), cube((x, y, z), (11, 2, 16))]  # trimmed as on the arm
    planet_cracks(geo)


# The loose storm's puffs: (centre, base size); each is three crossed boxes, as the storm in the glass is.
LOOSE_PUFFS = [((0, 27, 0), 18), ((-15, 25, 4), 14), ((15, 26, -3), 14), ((-5, 32, -9), 12), ((6, 33, 8), 12),
               ((-24, 21, -5), 9), ((24, 22, 6), 9), ((3, 19, -13), 10), ((-4, 19, 12), 10)]
# Its forks of lightning, stepped: (x, z) and the heights each run drops through, jogging sideways between them.
LOOSE_FORKS = [((-8, 2), [(-8, 12, 7), (-11, 7, 2), (-7, 2, -4), (-10, -4, -9)]),
               ((9, -3), [(9, 12, 8), (12, 8, 3), (8, 3, -4)])]


def fork_cubes(z: float, runs: list[tuple[float, float, float]]) -> list[dict]:
    out = []
    for i, (x, top, bottom) in enumerate(runs):
        out.append(cube((x, (top + bottom) / 2, z), (1.5, top - bottom + 1.5, 1.5)))
        if i + 1 < len(runs):
            nx = runs[i + 1][0]
            out.append(cube(((x + nx) / 2, bottom, z), (abs(nx - x) + 1.5, 1.5, 1.5)))
    return out


def loose_storm_model() -> dict:
    """The storm out of the broken glass (``loose_storm``, Ian, 2026-12-03: "The storm should run loose when the glass
    is broken"): the glass's thundercloud grown wider than a cart, about 4 blocks across, its puffs churning
    (``storm``), two stepped forks of lightning hanging under it (``lightning``, shown as it strikes) and two sheets of
    rain streaks (``rain_a``, ``rain_b``) falling half a beat apart. The entity's feet are at y 0; the cloud hangs
    12 to 40 px up."""
    import random
    geo = {"description": {"identifier": "geometry.exile_frontier.loose_storm", "texture_width": 16,
                           "texture_height": 16, "visible_bounds_width": 5, "visible_bounds_height": 4,
                           "visible_bounds_offset": [0, 1.5, 0]},
           "bones": [{"name": "root", "pivot": [0, 0, 0]}]}
    bone(geo, "storm", "root", [0.0, 26.0, 0.0], [])
    for i, (c, b) in enumerate(LOOSE_PUFFS):
        e = max(2, round(b / 4))
        bone(geo, f"puff_{i}", "storm", list(map(float, c)),
             [cube(c, (b + e, b, b)), cube(c, (b, b + e, b)), cube(c, (b, b, b + e))])
    forks = []
    for (_, z), runs in LOOSE_FORKS:
        forks += fork_cubes(z, runs)
    bone(geo, "lightning", "storm", [0.0, 12.0, 0.0], forks)
    rng = random.Random(8)
    streaks: list[list[dict]] = [[], []]
    for n in range(24):
        a, r = rng.uniform(0, 2 * math.pi), 24 * math.sqrt(rng.random())
        x, z, top = r * math.cos(a), 0.7 * r * math.sin(a), rng.choice((8, 10, 12))
        streaks[n % 2].append(cube((x, top - 3, z), (0.5, 6, 0.5)))
    bone(geo, "rain_a", "root", [0.0, 6.0, 0.0], streaks[0])
    bone(geo, "rain_b", "root", [0.0, 6.0, 0.0], streaks[1])
    return {"format_version": "1.12.0", "minecraft:geometry": [geo]}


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
    with open(os.path.join(HERE, "loose_storm.geo.json"), "w") as f:
        json.dump(loose_storm_model(), f, indent=1)
    mats_path = os.path.join(HERE, "gale_orrery.materials.json")
    with open(mats_path) as f:
        mats = json.load(f)
    for i in range(8):
        mats[f"segment_{i}"] = {"material": "brass", "finish": ["verdigris", "filigree"]}
    mats["ring_jewels"] = {"material": "resonance", "finish": ["glow"]}
    mats["gimbal"] = {"material": "gold", "finish": ["ticks"]}
    for i in range(GIMBAL_SEGMENTS):
        mats[f"gimbal_{i}"] = {"material": "gold", "finish": ["ticks"]}
    for track, _ in TRACKS:
        for j in range(TRACK_SEGMENTS):
            mats[f"orbit_{track}_{j}"] = {"material": "brass", "finish": []}
    mats["ring_axle"] = {"material": "brass", "finish": []}
    mats["orbit"] = {"material": "brass", "finish": []}
    mats["orbit_spin"] = {"material": "brass", "finish": []}
    mats["orbit_spin_b"] = {"material": "brass", "finish": []}
    mats["moon"] = {"material": "silver", "finish": []}
    for name in ("planet_a", "planet_b"):
        for level in ("crack1", "crack2"):
            mats[f"{name}_{level}"] = {"material": "blackened_iron", "finish": []}
    for level in ("crack1", "crack2"):
        mats[f"glass_{level}"] = {"material": "resonance", "finish": ["glow"]}
    mats["glass_stump"] = {"material": "glass", "finish": ["clear"]}
    mats["bolts"] = {"material": "resonance", "finish": ["glow"]}  # the crackling bolts, as the strike's lightning
    for name in ("rain_a", "rain_b"):  # the loose storm's rain
        mats[name] = {"material": "glass", "finish": ["clear"]}
    mats["compass"] = {"material": "gold", "finish": []}
    mats["stem"] = {"material": "brass", "finish": []}
    for name in ("cap_top", "cap_bottom", "vane"):  # the vane is gilt plate now, not a cloth flag
        mats[name] = {"material": "brass", "finish": ["verdigris", "filigree"]}
    with open(mats_path, "w") as f:
        f.write(json.dumps(mats, indent=1) + "\n")
    print("rebuilt", path)


if __name__ == "__main__":
    main()
