#!/usr/bin/env python3
"""Foundry Keeper shape revision, approved foundry_keeper_raw.png (2026-12-09).

Done criteria: all original bone/pivot/heat/mirror/channel contracts pass; 220-320
cubes and sheet cost below 30000; the painted front silhouette has rod limbs,
open arm/body gaps, a large open pot under the chin and tongs down to the shins.

Plan: preserve the rig and validation structure; rebuild the thin silhouette;
paint and inspect round 1 beside the sheet; refine and inspect round 2; rerun
all checks and JSON validation. Preview tools write only under _preview/.
The generated JSON retains placeholder box UVs for the pack's painter.

The revised brief supersedes the old broad proportions, three hoops, dark apron
and oversized ledger. Required bones and pivots remain unchanged, including the
molten pivot although its single surface box now sits at the raised pot mouth.
Copper and the face remain cold. Both hubs retain a 2.5-square swept torch path.

Painted review: round 1 established the rod limbs and open silhouette but left a
bucket-like pot and an overly sooted apron top. Round 2 added graduated octagonal
pot courses, a dark foot, a rounder helmet outline and a pale canvas facing.
Round 3 connected the ladle mounts, exposed the stepped scorched hem and kept a
wide stitched canvas panel. The three-quarter, front/side/back and true front
comparisons are under _preview/keeper_slim_*. No game/build or git was run.
"""
from __future__ import annotations

import copy
import json
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent
PREFIX = "foundry_keeper_chatgpt"
REQUIRED: dict[str, tuple[str | None, list[float]]] = {
    "root": (None, [0, 0, 0]),
    "body": ("root", [0, 30, 0]),
    "hips": ("body", [0, 30, 0]),
    "belt": ("body", [0, 35, 0]),
    "torso": ("body", [0, 35, 0.5]),
    "shell": ("torso", [0, 35, 0.5]),
    "ladle": ("shell", [0, 47, 6.5]),
    "maker_plate": ("shell", [0, 47, 6.75]),
    "crucible": ("torso", [0, 41, -2]),
    "crucible_molten": ("crucible", [0, 53.05, -6]),
    "spout_glow": ("crucible", [0, 53.05, -11]),
    "crucible_seam": ("crucible", [3, 46.5, -10.15]),
    "cradle": ("crucible", [0, 47, -6]),
    "head": ("torso", [0, 55, 1.5]),
    "mask": ("head", [0, 55, 1.5]),
    "visor": ("mask", [0, 60, -4]),
    "eyes": ("head", [0, 61, -4.6]),
    "right_nozzle": ("right_forearm", [-12.5, 31, 1.5]),
    "right_pilot": ("right_nozzle", [-12.5, 26.1, 1.5]),
}
for side, sign in (("left", 1), ("right", -1)):
    for name, parent, pivot in (
        ("leg", "root", [5, 30, 0]),
        ("knee", "leg", [5, 18.5, 0]),
        ("shin", "leg", [5, 18.5, 0]),
        ("boot", "shin", [5, 7, 0]),
        ("arm", "torso", [11, 52, 1.5]),
        ("pauldron", "arm", [11, 52, 1.5]),
        ("elbow", "arm", [12.5, 38.5, 1.5]),
        ("forearm", "arm", [12.5, 38.5, 1.5]),
        ("cuff", "forearm", [12.5, 26, 1.5]),
        ("tongs", "forearm", [12.5, 24.5, 1.5]),
        ("jaw_in", "tongs", [10.5, 21, 1.5]),
        ("jaw_out", "tongs", [14.5, 21, 1.5]),
    ):
        full_parent = f"{side}_{parent}" if parent not in {"root", "torso"} else parent
        REQUIRED[f"{side}_{name}"] = (full_parent, [sign * pivot[0], *pivot[1:]])


def box(x: float, y: float, z: float, w: float, h: float, d: float) -> dict:
    """Minimum corner, absolute pixels; retain quarter-grid detail exactly."""
    return {"origin": [x, y, z], "size": [w, h, d], "uv": [0, 0]}


def ring(x: float, y: float, z: float, w: float, h: float, d: float,
         t: float = 0.75) -> list[dict]:
    """Four nonoverlapping walls, genuinely open through the middle."""
    return [box(x, y, z, w, h, t), box(x, y, z + d - t, w, h, t),
            box(x, y, z + t, t, h, d - 2 * t),
            box(x + w - t, y, z + t, t, h, d - 2 * t)]


def mirror_cube(cube: dict) -> dict:
    c = copy.deepcopy(cube)
    c["origin"][0] = -c["origin"][0] - c["size"][0]
    if "pivot" in c:
        c["pivot"][0] *= -1
        c["rotation"][1] *= -1
        c["rotation"][2] *= -1
    return c


def stepped_ring(x: float, y: float, z: float, w: float, h: float,
                 d: float, t: float = 0.75) -> list[dict]:
    """Eight axis-aligned segments around a mouth with stepped-off corners."""
    c = round(min(w, d) * 0.2 * 2) / 2
    walls = [box(x + c, y, z, w - 2 * c, h, t),
             box(x + c, y, z + d - t, w - 2 * c, h, t),
             box(x, y, z + c, t, h, d - 2 * c),
             box(x + w - t, y, z + c, t, h, d - 2 * c)]
    return walls + [box(cx, y, cz, c, h, c)
                    for cx in (x + t, x + w - c - t)
                    for cz in (z + t, z + d - c - t)]


class Model:
    def __init__(self) -> None:
        self.bones: dict[str, dict] = {}
        self.materials: dict[str, dict] = {}
        for name, (parent, pivot) in REQUIRED.items():
            self.add(name, parent, pivot)

    def add(self, name: str, parent: str | None, pivot: list[float],
            cubes: list[dict] | None = None, material: str | None = None,
            finish: tuple[str, ...] = ()) -> None:
        b: dict = {"name": name, "pivot": pivot}
        if parent is not None:
            b["parent"] = parent
        if cubes:
            b["cubes"] = cubes
        self.bones[name] = b
        if material is not None:
            self.materials[name] = {"material": material, "finish": list(finish)}

    def fill(self, name: str, cubes: list[dict], material: str,
             *finish: str) -> None:
        self.bones[name]["cubes"] = cubes
        self.materials[name] = {"material": material, "finish": list(finish)}

    def detail(self, name: str, parent: str, cubes: list[dict], material: str,
               *finish: str) -> None:
        self.add(name, parent, self.bones[parent]["pivot"].copy(), cubes, material, finish)

    def reflect(self) -> None:
        for name, b in list(self.bones.items()):
            if not name.startswith("left_"):
                continue
            right = "right_" + name[5:]
            parent = b["parent"]
            if parent.startswith("left_"):
                parent = "right_" + parent[5:]
            self.add(right, parent, [-b["pivot"][0], *b["pivot"][1:]],
                     [mirror_cube(c) for c in b.get("cubes", [])])
            if name in self.materials:
                self.materials[right] = copy.deepcopy(self.materials[name])


def legs(m: Model) -> None:
    m.fill("left_leg", [box(3.5, 18.5, -1.5, 3, 11.5, 3),
                       box(4.25, 20, -1.75, 1.5, 8, 0.5),
                       box(3.75, 28.5, -1.75, 2.5, 1.5, 3.5)],
           "cast_iron", "heat", "seams")
    m.detail("left_thigh_flash", "left_leg", [box(6.5, 20, -0.25, 0.5, 9, 0.5)],
             "cast_iron", "heat")
    m.fill("left_knee", ring(3.25, 17.75, -1.75, 3.5, 2, 3.5, 0.5),
           "copper", "rivets")
    m.detail("left_knee_patina", "left_knee", [box(3.5, 17.75, -2, 1, 0.5, 0.25)],
             "verdigris")
    m.fill("left_shin", [box(3.75, 7, -1.25, 2.5, 11.5, 2.5),
                        box(4.75, 8, -1.5, 0.5, 9, 0.5),
                        box(6.25, 8, -0.25, 0.5, 9, 0.5)],
           "cast_iron", "heat", "seams")
    m.fill("left_boot", [box(2.75, 0, -5, 4.5, 1, 7),
                        box(3, 1, -4.75, 4, 2, 6.5),
                        box(3.25, 3, -1.75, 3.5, 4, 3.5),
                        box(3, 2.5, -5, 4, 1, 3),
                        box(3.5, 3.5, -4.5, 3, 0.5, 2)],
           "cast_iron", "heat", "soot")
    m.detail("left_boot_collar", "left_boot", ring(3, 6, -2, 4, 1.25, 4, 0.5),
             "iron", "heat", "rivets")


def arms(m: Model) -> None:
    # A rod hangs in the outer half of the small cap; pivot hooks stay original.
    m.fill("left_arm", [box(11.25, 39, 0.25, 2.5, 13, 2.5),
                       box(12.25, 40, 0, 0.5, 10, 0.5),
                       box(13.75, 40, 1.25, 0.5, 11, 0.5)],
           "cast_iron", "heat", "seams")
    m.fill("left_pauldron", [box(9.75, 50.5, -0.5, 4, 1.5, 4),
                            box(10.25, 52, 0, 3, 1, 3),
                            box(10.75, 53, 0.5, 2, 0.5, 2)],
           "cast_iron", "heat", "chipped")
    m.fill("left_elbow", ring(10.25, 37.75, -0.75, 4.5, 1.75, 4.5, 0.75),
           "copper", "rivets")
    m.fill("left_forearm", [box(11, 26, 0, 3, 12.5, 3),
                           box(12, 28, -0.25, 1, 8.5, 0.5)],
           "cast_iron", "heat", "seams")
    m.detail("left_forearm_flash", "left_forearm",
             [box(14, 27.5, 1.25, 0.5, 9, 0.5)], "cast_iron", "heat")
    m.fill("left_cuff", ring(9.75, 25.5, -1.25, 5.5, 1.5, 5.5, 1.25), "copper")
    m.detail("left_cuff_rivets", "left_cuff",
             [box(x, 26, -1.5, 0.5, 0.5, 0.25) for x in (10.5, 14)], "iron")
    m.detail("left_cuff_patina", "left_cuff",
             [box(10.25, 25.5, -1.5, 1, 0.5, 0.25)], "verdigris")
    # A stepped round front/back pivot cheek around the open vertical bore.
    # The bore, not a solid disc, lets the right nozzle slide through the hub.
    cheeks = [box(x, y, z, w, h, 0.5)
              for z in (-0.25, 2.75)
              for x, y, w, h in ((11.5, 22.75, 2, 3.5),
                                  (10.75, 23.25, 0.75, 2.5),
                                  (13.5, 23.25, 0.75, 2.5))]
    m.fill("left_tongs", cheeks
           + [box(x, 23.25, 0.25, 0.5, 2.5, 2.5) for x in (10.75, 13.75)]
           + [box(x, 21, -0.75, 1, 2.5, 1) for x in (10.75, 13.25)]
           + [box(12, 24, -0.75, 1, 1, 0.5)], "iron", "heat", "rivets")
    for name, inner in (("in", True), ("out", False)):
        def jaw_x(x: float, w: float) -> float:
            return x if inner else 25 - x - w
        m.fill(f"left_jaw_{name}",
               [box(jaw_x(x, w), y, -1, w, h, 1.25) for x, y, w, h in (
                   (10.75, 17, 1, 5), (10.25, 13, 1, 4), (10, 9.5, 1, 3.5),
                   (10, 9, 2, 1), (11.5, 10, 0.5, 0.75))],
               "blackened_iron", "heat", "chipped")


def body(m: Model) -> None:
    m.fill("hips", [box(-4.5, 30, -1.75, 9, 4.5, 4),
                    box(-3.5, 29, -2, 7, 2, 4),
                    box(-0.5, 30, -2.25, 1, 4, 0.5)],
           "cast_iron", "heat", "seams")
    m.fill("belt", ring(-5, 34, -2.5, 10, 2.5, 5.5, 0.75)
           + [box(-1.5, 34, -3.25, 3, 0.5, 0.75),
              box(-1.5, 36, -3.25, 3, 0.5, 0.75),
              box(-1.5, 34.5, -3.25, 0.5, 1.5, 0.75),
              box(1, 34.5, -3.25, 0.5, 1.5, 0.75)], "copper", "rivets")
    m.detail("belt_buckle_stamp", "belt", [box(-1, 34.5, -3, 2, 1.5, 0.5)], "iron", "soot")
    m.detail("belt_patina", "belt", [box(3, 34, -2.75, 1.5, 0.5, 0.25)], "verdigris")
    m.detail("apron", "belt", [box(-4.5, 21, -3.25, 9, 13, 0.5)],
             "linen", "soot", "stitching")
    # The general soot finish blackens a face's TOP. Keep it on the under-panel,
    # but let the outer canvas stay pale; explicit soot boxes form the lower hem.
    m.detail("apron_canvas", "apron", [box(-3.75, 23, -3.75, 7.5, 10.5, 0.5),
             box(-2.5, 20, -3.75, 5, 3, 0.5),
             box(-3.75, 21, -3.75, 1.25, 2, 0.5),
             box(2.5, 20.5, -3.75, 1.25, 2.5, 0.5)], "linen", "stitching")
    m.detail("apron_hem", "apron", [box(x, y, -4, w, h, 0.5)
             for x, y, w, h in ((-4.5, 21, 1.5, 1), (-2.5, 20, 1, 0.5),
                                (-1.5, 20, 2, 1), (1.5, 20, 1, 1.5), (3, 20.5, 1.5, 1))],
             "soot_cloth", "soot")
    m.detail("apron_ties", "belt", [box(-4.5, 33, 2.5, 9, 1, 0.5),
             box(-1, 32.5, 3, 2, 1.5, 0.5), box(-1.5, 28, 3, 0.75, 4.5, 0.5),
             box(0.75, 29.5, 3, 0.75, 3, 0.5)], "linen", "soot", "stitching")
    # Three actual open chain links, alternating their planes.
    chain = []
    for y, edge_on in ((32.5, False), (31, True), (29.5, False)):
        chain += ring(5.25, y, -2, 1, 1.5, 1, 0.25) if edge_on else [
            box(5.25, y, -2, 0.25, 1.5, 0.5), box(6, y, -2, 0.25, 1.5, 0.5),
            box(5.5, y, -2, 0.5, 0.25, 0.5), box(5.5, y + 1.25, -2, 0.5, 0.25, 0.5)]
    m.detail("ledger_chain", "belt", chain, "iron")
    m.detail("ledger", "belt", [box(4.5, 26, -2.25, 2.5, 3.5, 0.25),
             box(4.5, 26, -1.5, 2.5, 3.5, 0.25),
             box(4.5, 26, -2, 0.25, 3.5, 0.5)], "leather", "stitching")
    m.detail("ledger_pages", "ledger", [box(4.75, 26.25, -2, 2, 3, 0.5)], "parchment")
    m.detail("ledger_clasps", "ledger", [box(6.5, y, -2.5, 0.5, 0.5, 1.5)
             for y in (26.5, 28.5)], "copper")
    m.fill("shell", [box(-2.5, 35, -1.5, 5, 6, 4),
                     box(-4.5, 41, -2, 9, 4, 5.5),
                     box(-5.5, 45, -2, 11, 6, 6),
                     box(-4.5, 51, -1, 9, 1, 4),
                     box(-10, 51.5, 0.5, 20, 1, 2),
                     box(-1, 52, 0.5, 2, 3.5, 2),
                     box(-0.5, 36, 2.5, 1, 5, 0.5),
                     box(-0.5, 41, 3.5, 1, 4, 0.5),
                     box(-0.5, 45, 4, 1, 7, 0.5)], "cast_iron", "heat", "seams")
    m.detail("chest_ribs", "shell", [box(x, y, -1.5, 0.75, 0.75, 5)
             for x in (-5.75, 5) for y in (43, 46.5, 49.5)], "cast_iron", "heat")
    m.detail("hoop_brackets", "shell", [box(x, 50.5, -3, 1, 1, 4)
             for x in (-5.5, 4.5)], "iron", "heat", "rivets")
    m.fill("maker_plate", [box(-1.75, 46, 4.75, 3.5, 1.5, 0.25),
                          box(-1.25, 45.5, 4.75, 2.5, 2.5, 0.25)], "cobalt")
    m.detail("maker_plate_frame", "maker_plate", [box(-2.25, 45.75, 4.5, 4.5, 2, 0.25),
             box(-1.75, 45.25, 4.5, 3.5, 3, 0.25)], "copper")
    m.detail("maker_plate_rivets", "maker_plate", [box(x, 46.5, 5, 0.5, 0.5, 0.25)
             for x in (-1.5, 1)], "copper")


def vessel(m: Model) -> None:
    # Four stepped octagonal courses, a 9 px soot-dark foot and a 12 px mouth.
    # Every course has eight wall boxes, never a solid chest-sized pot slab.
    pot = [box(-3.5, 43, -9, 7, 0.75, 7)]
    pot += stepped_ring(-5, 44.5, -10.5, 10, 2.5, 10, 0.75)
    pot += stepped_ring(-5.5, 47, -11, 11, 3.5, 11, 0.75)
    pot += stepped_ring(-5.75, 50.5, -11.25, 11.5, 2.5, 11.5, 0.75)
    m.fill("crucible", pot, "raw_clay", "soot")
    m.detail("crucible_rim", "crucible", stepped_ring(-6, 53, -11.5, 12, 1, 12, 1)
             + [box(-1.5, 53, -12.5, 3, 0.5, 1.5),
                box(-1.5, 53.5, -12.5, 1, 0.5, 1.5),
                box(0.5, 53.5, -12.5, 1, 0.5, 1.5)], "raw_clay", "chipped")
    m.detail("crucible_foot", "crucible", stepped_ring(-4.5, 43, -10, 9, 1.5, 9, 1),
             "blackened_iron", "soot")
    m.fill("crucible_molten", [box(-4.75, 53.5, -10.25, 9.5, 0.25, 9.5)], "ember", "glow")
    m.fill("spout_glow", [box(-0.5, 53.5, -12.25, 1, 0.25, 1.5),
                           box(-0.5, 53, -12.5, 1, 0.75, 0.25)], "ember", "glow")
    m.fill("crucible_seam", [box(2.75, 45.5, -10.75, 0.25, 1.5, 0.25),
                             box(3, 47, -11.25, 0.25, 2, 0.25),
                             box(3.25, 49, -11.25, 0.25, 1.5, 0.25),
                             box(3, 50.5, -11.5, 0.25, 1, 0.25)], "ember", "glow")
    hoops = []
    for x, y, z, w in ((-5.25, 44, -10.75, 10.5), (-5.75, 49, -11.25, 11.5)):
        hoops += stepped_ring(x, y, z, w, 1, w, 0.75)
        hoops += [box(rx, y + 0.25, z - 0.25, 0.5, 0.5, 0.5)
                  for rx in (x + 2, -x - 2.5)]
    m.fill("cradle", hoops, "copper", "rivets")
    m.detail("cradle_patina", "cradle", [box(-3.5, 44, -11, 1, 0.5, 0.25),
             box(3, 49, -11.5, 1, 0.5, 0.25)], "verdigris")


def face_and_ladle(m: Model) -> None:
    m.fill("mask", [box(-2.5, 55, -2, 5, 1.5, 4.5),
                    box(-3.5, 56.5, -3, 7, 1, 6),
                    box(-3.75, 57.5, -3.25, 7.5, 1, 6.5),
                    box(-4, 58.5, -3.5, 8, 3, 7),
                    box(-3.75, 61.5, -3.25, 7.5, 1.5, 6.75),
                    box(-3.5, 63, -3, 7, 1, 6.5),
                    box(-2.5, 64, -2.5, 5, 1, 5.5),
                    box(-0.5, 55.5, -2.5, 1, 1, 0.5),
                    box(-0.5, 56.5, -3.5, 1, 1.5, 0.5),
                    box(-0.5, 58, -4.25, 1, 4, 0.5),
                    box(-0.5, 62, -3.5, 1, 2, 0.5),
                    box(-0.5, 64, -3, 1, 1, 0.5),
                    box(-0.5, 65, -2.5, 1, 0.5, 5.5),
                    box(-0.5, 56.5, 3, 1, 1.5, 0.5),
                    box(-0.5, 58, 3.5, 1, 4, 0.5),
                    box(-0.5, 62, 3.5, 1, 2, 0.5),
                    box(-0.5, 64, 3, 1, 1.5, 0.5),
                    box(-1, 65.5, 0, 2, 1.5, 2),
                    box(-1, 67, 0, 1.5, 0.5, 2),
                    box(-1, 67.5, 0.5, 1, 0.5, 1.5)], "cast_iron", "seams")
    m.fill("visor", [box(-3.5, 58, -3.75, 7, 4, 0.5),
                     box(-3, 62, -3.5, 6, 1, 0.5),
                     box(-2.5, 56.5, -3.25, 5, 1.5, 0.5)], "cast_iron", "soot")
    m.fill("eyes", [box(x + dx, y, -4, w, h, 0.25)
                    for x in (-2, 2)
                    for dx, y, w, h in ((-0.5, 60, 1, 2),
                                        (-1, 60.5, 0.5, 1), (0.5, 60.5, 0.5, 1))], "ember", "glow")
    handle = box(-5, 34, 4.25, 1, 26, 1)
    handle.update({"pivot": [-4.5, 34, 4.75], "rotation": [0, 0, 33]})
    m.fill("ladle", [handle, box(8, 54.75, 4, 3, 0.75, 3)]
           + stepped_ring(7.5, 55.5, 3.5, 4, 2, 4, 0.75), "iron", "heat", "soot")
    m.detail("ladle_straps", "shell", [box(-4.25, 35.5, 2.5, 2.5, 1, 3),
             box(4.25, 49.5, 4, 2, 1, 1.5)], "leather", "stitching")


def torch(m: Model) -> None:
    m.fill("right_forearm", ring(-14.25, 26, -0.25, 3.5, 12.5, 3.5, 0.5),
           "cast_iron", "heat", "seams")
    m.fill("right_nozzle", ring(-13.5, 27.25, 0.5, 2, 8.25, 2, 0.5)
           + ring(-13.75, 26.25, 0.25, 2.5, 1, 2.5, 0.5), "cast_iron", "heat", "soot")
    m.fill("right_pilot", [box(-12.75, 26, 1.25, 0.5, 0.5, 0.5)], "ember", "glow")


def material_for(m: Model, name: str) -> dict:
    while name not in m.materials:
        name = m.bones[name].get("parent")
        assert name is not None, "Missing material"
    return m.materials[name]


def corners(c: dict) -> list[tuple[float, float, float]]:
    xyz = c["origin"]
    result = []
    for i in range(8):
        p = [xyz[j] + (c["size"][j] if i & (1 << j) else 0) for j in range(3)]
        if "rotation" in c:
            assert c["rotation"][:2] == [0, 0]
            # Bedrock's positive Z maps to negative Z in the preview/game.
            a = math.radians(-c["rotation"][2])
            cx, cy, _ = c["pivot"]
            px, py = p[0] - cx, p[1] - cy
            p[:2] = [cx + px * math.cos(a) - py * math.sin(a),
                     cy + px * math.sin(a) + py * math.cos(a)]
        result.append(tuple(p))
    return result


def validate(m: Model) -> None:
    for name, (parent, pivot) in REQUIRED.items():
        b = m.bones[name]
        assert b.get("parent") == parent and b["pivot"] == pivot, name
        assert "rotation" not in b, name
    for name in ("root", "body", "torso", "head"):
        assert not m.bones[name].get("cubes"), name
    print(f"PASS 1: {len(REQUIRED)} required bone hooks, pivots and empty carrier bones")
    count, cost, differs = 0, 0.0, []
    points = []
    ramps = {"cast_iron", "iron", "blackened_iron", "copper", "verdigris", "raw_clay",
             "fired_clay", "linen", "tar_linen", "soot_cloth", "leather", "parchment", "cobalt", "ember"}
    finishes = {"seams", "heat", "soot", "rivets", "rust", "chipped", "stitching", "glow"}
    no_heat = {"cradle", "mask", "visor", "eyes", "spout_glow", "belt", "maker_plate"}
    for name, b in m.bones.items():
        assert b.get("parent") in m.bones or name == "root", name
        # Detect cycles, including under empty additional bones.
        chain, cursor = set(), name
        while cursor:
            assert cursor not in chain, name
            chain.add(cursor)
            cursor = m.bones[cursor].get("parent")
        cubes = b.get("cubes", [])
        count += len(cubes)
        free = False
        if name.startswith("right_"):
            twin = m.bones.get("left_" + name[6:])
            free = twin is not None and cubes == [mirror_cube(c) for c in twin.get("cubes", [])]
            if not free:
                differs.append(name)
            elif cubes:
                assert material_for(m, name) == material_for(m, twin["name"]), name
        if cubes:
            mat = material_for(m, name)
            assert mat["material"] in ramps and set(mat["finish"]) <= finishes, name
            if name.startswith("crucible") or chain & no_heat:
                assert "heat" not in mat["finish"], name
        for c in cubes:
            assert set(c) <= {"origin", "size", "uv", "rotation", "pivot"}, name
            assert c["uv"] == [0, 0] and len(c["origin"]) == len(c["size"]) == 3
            assert all(s > 0 and abs(s * 4 - round(s * 4)) < 1e-8 for s in c["size"]), name
            assert all(abs(v * 4 - round(v * 4)) < 1e-8 for v in c["origin"]), name
            assert all(math.isfinite(v) for v in c["origin"] + c["size"]), name
            w, h, d = c["size"]
            if not free:
                cost += 2 * w * d + 2 * h * (w + d)
            cp = corners(c)
            points += cp
            if name in {"left_leg", "right_leg"}:
                assert min(p[1] for p in cp) >= 18.5, name
            if "_jaw_" in name:
                assert max(p[1] for p in cp) <= b["pivot"][1] + 1, name
    assert 220 <= count <= 320, count
    assert cost < 30000, cost
    assert set(differs) == {"right_forearm", "right_nozzle", "right_pilot"}, differs
    print(f"PASS 2: {count} cubes; mirror-adjusted sheet cost {cost:.2f} < 30000")
    print("  Nonmirrors: " + ", ".join(differs))
    print("PASS 3: every cube has a legal material; protected parts never heat")
    lo = [min(p[i] for p in points) for i in range(3)]
    hi = [max(p[i] for p in points) for i in range(3)]
    assert lo[1] == 0 and hi[1] < 70 and max(abs(lo[0]), abs(hi[0])) < 19, (lo, hi)
    assert -12.5 <= lo[2] <= -11 and 7 <= hi[2] <= 9.5, (lo, hi)
    for side in ("left", "right"):
        assert min(c["origin"][1] for c in m.bones[side + "_boot"]["cubes"]) == 0
    print(f"PASS 4: bounds {lo} .. {hi}; both soles at y=0")
    print("PASS 5: thighs stop above breakable knees; jaws stay below clap pivots")
    # Clear nozzle path: all non-nozzle forearm descendants must leave an
    # axis-aligned 2.5-square swept channel from y=12.5 to y=35.5.
    for name, b in m.bones.items():
        cursor, descendants = name, set()
        while cursor:
            descendants.add(cursor)
            cursor = m.bones[cursor].get("parent")
        if "right_forearm" not in descendants or "right_nozzle" in descendants:
            continue
        for c in b.get("cubes", []):
            x, y, z = c["origin"]
            w, h, d = c["size"]
            overlaps = x < -11.25 and x + w > -13.75 and z < 2.75 and z + d > 0.25
            assert not (overlaps and y < 35.5 and y + h > 12.5), name
    print("PASS extra: quarter-grid boxes, tree, bilateral materials and swept torch channel")


def validate_refinement(m: Model) -> None:
    """Make the revised brief's measurable silhouette requirements repeatable."""
    def bounds(cubes: list[dict]) -> tuple[list[float], list[float]]:
        points = [p for c in cubes for p in corners(c)]
        return ([min(p[i] for p in points) for i in range(3)],
                [max(p[i] for p in points) for i in range(3)])

    def span(name: str) -> list[float]:
        lo, hi = bounds(m.bones[name]["cubes"])
        return [hi[i] - lo[i] for i in range(3)]

    for name, w, d in (("left_leg", 3, 3), ("left_shin", 2.5, 2.5),
                       ("left_arm", 2.5, 2.5), ("left_forearm", 3, 3)):
        size = m.bones[name]["cubes"][0]["size"]
        assert (size[0], size[2]) == (w, d), name
    assert span("left_knee") == [3.5, 2, 3.5]
    assert span("right_forearm") == [3.5, 12.5, 3.5]
    assert m.bones["left_boot"]["cubes"][0]["size"] == [4.5, 1, 7]
    assert span("left_pauldron") == [4, 3, 4]
    assert m.bones["shell"]["cubes"][0]["size"] == [5, 6, 4]

    # Continuous interval comparisons, rather than a few chosen sample heights.
    # The connecting yoke is deliberately excluded; caps and bands are included.
    core = [c for name in ("hips", "belt", "apron", "apron_canvas", "apron_hem",
                           "shell", "chest_ribs") for c in m.bones[name]["cubes"]
            if name != "shell" or c["size"][0] <= 11]
    gaps = []
    for name, bone in m.bones.items():
        chain, cursor = set(), name
        while cursor:
            chain.add(cursor)
            cursor = m.bones[cursor].get("parent")
        if not chain & {"left_arm", "right_arm"}:
            continue
        left = "left_arm" in chain
        for arm in bone.get("cubes", []):
            al, ah = bounds([arm])
            for body_cube in core:
                bl, bh = bounds([body_cube])
                if min(ah[1], bh[1]) <= max(al[1], bl[1]):
                    continue
                gap = al[0] - bh[0] if left else bl[0] - ah[0]
                assert gap >= 4, (name, gap)
                gaps.append(gap)
    print(f"PASS silhouette: rod dimensions and boots; arm/body gap >= {min(gaps):g} px")

    lo, hi = bounds(m.bones["mask"]["cubes"][:7])
    assert [hi[i] - lo[i] for i in range(3)] == [8, 10, 7]
    assert lo[1] == 55 and hi[1] == 65
    assert span("crucible_rim")[0] == 12
    assert span("crucible_foot")[0] == 9
    hoops = m.bones["cradle"]["cubes"]
    assert len(hoops) == 20 and {c["origin"][1] for c in hoops if c["size"][1] == 1} == {44, 49}
    assert bounds(m.bones["crucible_rim"]["cubes"])[1][1] == 54
    assert bounds(m.bones["crucible_foot"]["cubes"])[0][1] == 43
    molten = m.bones["crucible_molten"]["cubes"]
    assert len(molten) == 1 and molten[0]["size"][1] == 0.25
    assert 53.5 <= molten[0]["origin"][1] < 54
    inner = m.bones["left_jaw_in"]["cubes"]
    outer = m.bones["left_jaw_out"]["cubes"]
    assert outer[0]["origin"][0] - sum((inner[0]["origin"][0], inner[0]["size"][0])) == 1.5
    assert outer[2]["origin"][0] - sum((inner[2]["origin"][0], inner[2]["size"][0])) == 3
    assert bounds(inner)[0][1] == bounds(outer)[0][1] == 9
    apron = [c for n in ("apron", "apron_canvas", "apron_hem")
             for c in m.bones[n]["cubes"]]
    lo, hi = bounds(apron)
    assert hi[0] - lo[0] == 9 and lo[1] == 20
    assert 1 <= hi[2] - lo[2] <= 1.5 and hi[2] < 0
    assert m.materials["apron"] == {"material": "linen", "finish": ["soot", "stitching"]}
    assert span("ledger") == [2.5, 3.5, 1]
    assert len(m.bones["ledger_chain"]["cubes"]) == 12
    print("PASS details: 8x10x7 helmet, 12 px mouth, 11 px pot, raised molten surface")
    print("  Two hoops; tong gaps 1.5/3 px, tips y=9; thin linen apron; book and 3-link chain")


def main() -> None:
    m = Model()
    legs(m)
    arms(m)
    body(m)
    vessel(m)
    face_and_ladle(m)
    m.reflect()
    torch(m)
    validate(m)
    validate_refinement(m)
    description = {"identifier": "geometry.exile_frontier.foundry_keeper",
                   "texture_width": 128, "texture_height": 128,
                   "visible_bounds_width": 5, "visible_bounds_height": 5,
                   "visible_bounds_offset": [0, 2, 0]}
    geo = {"format_version": "1.12.0", "minecraft:geometry": [
        {"description": description, "bones": list(m.bones.values())}]}
    for suffix, payload in (("geo", geo), ("materials", m.materials)):
        (HERE / f"{PREFIX}.{suffix}.json").write_text(json.dumps(payload, indent=2) + "\n")
    print("Wrote shape geometry and materials; animation hooks preserved; no game/build run.")


if __name__ == "__main__":
    main()
