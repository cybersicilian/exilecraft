#!/usr/bin/env python3
"""Build the Concord Engine's drafts from its plan (docs/bosses/25-concord-engine.md, Model and Animations): the
Cannon Walker, the Drill Abbot and the Siege Loom coupled into one, built from their own rigs, not redrawn.

    python3 tools/textures/boss_drafts/concord_engine_rig.py && python3 tools/textures/bosses.py --only concord_engine

Writes ``concord_engine.geo.json``, ``concord_engine.materials.json`` (the three engines' own, under their prefixes),
an empty ``concord_engine.animation.json`` (``concord_engine_moves.py`` choreographs every clip),
``concord_engine.choreo.json`` and ``concord_engine.effects.json`` beside this file. Safe to run again.

- ``w_*``: the Walker whole, less its mortar wells and mantlet; its turret group is sunk ``SINK`` px into its race,
  so the Abbot rides over it and the barrel is the Concord's hip gun. ``w_kingpin`` (with ``w_kingpin_glow``) hangs
  1.5 blocks under the keel: the Walker's coupling, struck from the dead zone.
- ``abbot`` (on ``w_hull``) carries ``a_*``, the Abbot whole less its hopper, its chassis set on the deck ``SEAT`` px
  up with its treads straddling the sunk turret. ``a_collar`` (with ``a_collar_glow``): the Abbot's coupling, its
  clamps gripping the deck's edges. ``heart``: the coupling ring under the Abbot's hull, seen between its treads.
- ``l_mast`` (on ``w_hull``): two struts from the deck's rear carrying ``l_*``, the Loom's jacquard (head, drum, loop,
  reader, needles, chute, card with its holes and plugs) set ``JACQUARD`` back and up so the card hangs behind the rear
  feet, in reach of the floor; ``l_clamp_l`` / ``l_clamp_r`` (with ``_glow``): the Loom's coupling on the Abbot's
  mantle; ``l_sponson_l`` / ``_r`` (on ``w_hull``, with ``_lid``): the Loom's shuttle boxes on the
  hull's flanks between the hips, mouths outward, so its shuttles fly across the yard to either side.
- ``l_hoist_0..3`` (on ``root``): the gantry's hoist chains, hung from far above; the game shows them only in
  ``couple`` and ``split``, where they lift the Abbot and lower the jacquard.

Prefixes stand for the engine each part came from, so its skin and every clip written for it carry over (``renamed``).
"""
from __future__ import annotations

import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from geo_build import cube, rod  # noqa: E402
from geo_rig import bone, geometry, graft, subtree, write  # noqa: E402

import cannon_walker_rig as walker  # noqa: E402
import drill_abbot_rig as abbot  # noqa: E402
import siege_loom_rig as loom  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
SINK = 26.0  # how far the Walker's turret sinks into its race when coupled
SEAT = 100.0  # the Abbot's chassis on the Walker's deck
JACQUARD = (0.0, 0.0, 40.0)  # the Loom's jacquard, moved from its trolley onto the mast
HOIST_TOP = 300.0  # where the gantry's hoist chains hang from
HOIST_LEN = 140.0
SPONSON = (42.0, 88.0, -10.0)  # the shuttle boxes' centres on the hull's flanks (x is the left one's)
HOISTS = ((-14.0, -10.0), (14.0, -10.0), (-14.0, 6.0), (14.0, 6.0))  # their hooks on the Abbot's mantle (x, z)
WALKER_SKIP = {"mortar_l", "mortar_r", "mortar_l_stump", "mortar_r_stump", "mantlet",
               "bolt_0", "bolt_1", "bolt_2", "bolt_3"}
ABBOT_SKIP = {"hopper"}


def bones_of(rig) -> list[dict]:
    return rig.model()["minecraft:geometry"][0]["bones"]


def walker_part() -> list[dict]:
    src = [b for b in bones_of(walker) if b["name"] != "root"]
    src = subtree([{"name": "root"}] + src, "root", WALKER_SKIP)[1:]
    turret = {b["name"] for b in subtree(src, "turret")}
    out = []
    for b in src:  # the turret and everything on it sink into the race; the rest stays where it was built
        out += graft([b], "w_", "root" if b.get("parent") == "root" else "w_" + b["parent"],
                     (0.0, -SINK, 0.0) if b["name"] in turret else (0.0, 0.0, 0.0))
    keel = walker.CLEARANCE
    out.append(bone("w_kingpin", "w_hull", (0, keel, 0),
                    [cube((0, keel - 12, 0), (4, 24, 4)), cube((0, keel - 2, 0), (9, 4, 9)),
                     cube((0, keel - 23, 0), (7, 3, 7))]))  # the pin, its collar in the keel, its head
    out.append(bone("w_kingpin_glow", "w_kingpin", (0, keel - 18, 0), [cube((0, keel - 18, 0), (5.5, 1.5, 5.5)),
                                                                        cube((0, keel - 8, 0), (5.5, 1.5, 5.5))]))
    return out


def abbot_part() -> list[dict]:
    src = [b for b in bones_of(abbot) if b["name"] != "root"]
    src = subtree([{"name": "root"}] + src, "root", ABBOT_SKIP)[1:]
    out = [bone("abbot", "w_hull", (0, SEAT, 0), [])]
    out += graft(src, "a_", "abbot", (0.0, SEAT, 0.0))
    y = SEAT - 1.0
    clamps = [cube((sx * 21.5, y, z), (5, 4, 7)) for sx in (-1, 1) for z in (-22.0, 0.0, 22.0)]
    out.append(bone("a_collar", "a_chassis", (0, y, 0), clamps))
    out.append(bone("a_collar_glow", "a_collar", (0, y, 0),
                    [cube((sx * 21.5, y + 2.25, z), (3, 0.5, 5)) for sx in (-1, 1) for z in (-22.0, 0.0, 22.0)]))
    out.append(bone("heart", "a_chassis", (0, SEAT + 6, 0),
                    [cube((0, SEAT + 6, 0), (10, 6, 10)), cube((0, SEAT + 6, 0), (10, 6, 10), (0, 45, 0))]))
    return out


def loom_part() -> list[dict]:
    src = bones_of(loom)
    head = subtree(src, "jacquard")
    out = [bone("l_mast", "w_hull", (0, 98, 34),
                [rod((sx * 20, 96, 32), (sx * 20, 147, 40), 5) for sx in (-1, 1)]
                + [cube((0, 120, 36), (40, 4, 4)), cube((0, 99, 32), (46, 3, 8))])]
    out += graft(head, "l_", "l_mast", JACQUARD)
    # The clamps reach from the jacquard's plinth forward onto the Abbot's mantle (the Abbot sits SEAT up).
    for side, sx in abbot.SIDES.items():
        a, b = (sx * 20, 148, 30), (sx * 15, SEAT + 54, 2)
        out.append(bone(f"l_clamp_{side}", "l_jacquard", a, [rod(a, b, 4), cube(b, (6, 4, 6))]))
        out.append(bone(f"l_clamp_{side}_glow", f"l_clamp_{side}", b, [cube((b[0], b[1] + 2.25, b[2]), (4, 0.5, 4))]))
    # The shuttle boxes as sponsons on the hull's flanks between the hips: each box goes to the other side, so its
    # mouth faces out; a bracket holds it to the hull's bands. Its picker is left behind (it would stand inboard, in
    # the hull): the sponson kicks back on its bracket instead when it throws.
    for side, sx in abbot.SIDES.items():
        other = "r" if side == "l" else "l"
        box = subtree(src, f"shuttle_box_{other}", {f"picker_{other}"})
        move = (sx * SPONSON[0] + sx * 184.0, SPONSON[1] - 80.0, SPONSON[2] + 20.0)
        grafted = graft(box, "l_", "w_hull", move, drop_turned={f"shuttle_box_{other}"})
        names = {f"l_shuttle_box_{other}": f"l_sponson_{side}", f"l_shuttle_lid_{other}": f"l_sponson_{side}_lid"}
        for b in grafted:
            b["name"] = names[b["name"]]
            b["parent"] = names.get(b["parent"], b["parent"])
        grafted[0]["cubes"] += [cube((sx * 27.0, SPONSON[1] + dy, SPONSON[2]), (4, 4, 12)) for dy in (-5.0, 5.0)]
        out += grafted
    for i, (x, z) in enumerate(HOISTS):
        out.append(bone(f"l_hoist_{i}", "root", (x, HOIST_TOP, z),
                        [cube((x, HOIST_TOP - HOIST_LEN / 2, z), (2, HOIST_LEN, 2)),
                         cube((x, HOIST_TOP - HOIST_LEN + 1, z), (4, 3, 2))]))  # the chain and its hook
    return out


def model() -> dict:
    bones = [bone("root", None, (0, 0, 0), [])] + walker_part() + abbot_part() + loom_part()
    return geometry("concord_engine", bones, 12, 15, 6.5)


def materials() -> dict:
    out = {"root": {"material": "enamel", "finish": ["chipped"]}}
    for prefix, rig in (("w_", walker), ("a_", abbot), ("l_", loom)):
        out.update({prefix + k: v for k, v in rig.materials().items() if k != "root"})
    glow = {"material": "resonance", "finish": ["glow"]}
    out.update({"w_kingpin": {"material": "chrome"}, "w_kingpin_glow": glow,
                "a_collar": {"material": "engine_bronze", "finish": ["rivets"]}, "a_collar_glow": glow,
                "heart": glow, "l_mast": {"material": "engine_bronze", "finish": ["rivets"]}})
    for side in abbot.SIDES:
        other = "r" if side == "l" else "l"
        out[f"l_clamp_{side}"] = {"material": "chrome"}
        out[f"l_clamp_{side}_glow"] = glow
        out[f"l_sponson_{side}"] = loom.materials()[f"shuttle_box_{other}"]
        out[f"l_sponson_{side}_lid"] = loom.materials()[f"shuttle_lid_{other}"]
    for i in range(len(HOISTS)):
        out[f"l_hoist_{i}"] = {"material": "steel"}
    known = {b["name"] for b in model()["minecraft:geometry"][0]["bones"]}
    return {k: v for k, v in out.items() if k in known}


def main() -> None:
    from concord_engine_moves import choreo, effects
    geo = model()
    write(HERE, {"concord_engine.geo.json": geo, "concord_engine.materials.json": materials(),
                 "concord_engine.animation.json": {"format_version": "1.8.0", "animations": {}},
                 "concord_engine.choreo.json": choreo(geo["minecraft:geometry"][0]),
                 "concord_engine.effects.json": effects()})


if __name__ == "__main__":
    main()
