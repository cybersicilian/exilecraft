#!/usr/bin/env python3
"""Build the Foundry Keeper's drafts from its plan (docs/bosses/06-foundry-keeper.md, Model and Animations).

    python3 tools/textures/boss_drafts/foundry_keeper_rig.py && python3 tools/textures/bosses.py

Writes ``foundry_keeper.geo.json``, ``foundry_keeper.materials.json``, an empty ``foundry_keeper.animation.json``
(every clip is choreographed) and ``foundry_keeper.choreo.json`` beside this file, which ``bosses.py`` paints and
bakes into the mod. Safe to run again. In model pixels, y up from the soles, the front at -z, its left at +x:

- ``left_leg`` / ``right_leg``: stubby riveted thighs from the hip (y 16), ``*_boot`` a heavy toe-capped boot.
- ``body`` (the hip, pivot y 16): the belt, with five heat lamps ``heat_1..5`` along its front, one lit for every
  20 heat. ``torso`` rides it, hunched forward 10 degrees: the furnace shell (back plate, side plates, apron, the
  shoulder yoke), riveted straps and a coal hatch (``rear_hatch``) on its back.
- ``crucible``: the chest, an open bowl in a rim of four bars, its molten surface (``crucible_molten``) showing in
  front of the head and a spout over the belt (``spout_glow``). ``door_grate``, hinged at its right edge, bars the
  bowl's front over ``door_glow``; it swings open in a blowout. ``crucible_seam`` is the Dissonant crack.
- ``head``: the grate face (``face_grate``, molten behind its bars), a heavy brow, eye slits (``eyes``), and a
  ``chimney`` stack that trails the body's moves.
- ``left_arm`` / ``right_arm``: pauldrons (``*_pauldron``, banded in cobalt enamel, ``*_band``), upper arm and elbow,
  ``*_forearm`` with its cuff, ``*_tongs`` with two jaws (``*_jaw_in``, ``*_jaw_out``) that graze the floor.

The clips' impact frames are the server's (FoundryKeeperEntity): the tong slam lands at 0.8 s, the pour at 1.2 s
(POUR_TELEGRAPH 24), the cast throw lets go at 1.0 s, the blowout bursts at 2.0 s (ThermalShock.BLOWOUT_TELL 40),
the quench staggers for 1.5 s (STAGGER_TICKS 30), and the summon is 16 beats of B06 at 140 bpm, its crucible rung on
beat 4 with the reveal scene.
"""
from __future__ import annotations

import json
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from geo_build import cube  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
SIDES = {"left": 1, "right": -1}
SUMMON_BPM = 140.0  # its reveal scene's clock (B06), 16 beats


def bone(name: str, parent: str | None, pivot, cubes: list[dict], rotation=None) -> dict:
    out = {"name": name, "pivot": [round(float(v), 3) for v in pivot]}
    if parent:
        out["parent"] = parent
    if rotation is not None:
        out["rotation"] = [round(float(v), 3) for v in rotation]
    if cubes:
        out["cubes"] = cubes
    return out


def leg(name: str, s: int) -> list[dict]:
    x = 7.0 * s
    return [
        bone(f"{name}_leg", "root", (x, 16, 0), [
            cube((x, 11.5, 0.5), (10, 9, 10)), cube((x, 15, 0.5), (11, 2, 11)),
            cube((x, 10.5, -4.75), (7, 4, 1.5)), cube((x + 5.25 * s, 11, 0.5), (1, 3, 4))]),
        bone(f"{name}_boot", f"{name}_leg", (x, 7, 0), [
            cube((x, 4, 0), (12, 6, 13)), cube((x, 0.5, -1), (13, 1, 16)), cube((x, 3, -7.25), (10, 4, 1.5)),
            cube((x, 7.25, 0), (11, 0.5, 12)), cube((x - 3 * s, 2.5, -8.25), (2, 3, 0.5)),
            cube((x + 3 * s, 2.5, -8.25), (2, 3, 0.5))]),
    ]


def arm(name: str, s: int) -> list[dict]:
    x = 16.0 * s
    jaw_in, jaw_out = x - 2.5 * s, x + 2.5 * s
    return [
        # The arm hangs plumb from a hunched torso: its rest turns the hunch back out.
        bone(f"{name}_arm", "torso", (15.0 * s, 43, 1), [
            cube((x, 35.5, 1), (6, 13, 6)), cube((x, 29, 1), (7, 3, 7)), cube((x, 41.5, 1), (7, 3, 7))],
             rotation=(-10, 0, 0)),
        bone(f"{name}_pauldron", f"{name}_arm", (16.5 * s, 44, 1), [
            cube((16.5 * s, 44.5, 1), (9, 7, 13)), cube((16.5 * s, 48.5, 1), (7, 1, 11)),
            cube((21.25 * s, 44, 1), (0.5, 5, 9))]),
        bone(f"{name}_band", f"{name}_pauldron", (16.5 * s, 41.25, 1), [cube((16.5 * s, 41.75, 1), (9.5, 1.5, 13.5))]),
        bone(f"{name}_forearm", f"{name}_arm", (x, 28, 1), [
            cube((x, 21.5, 1), (6, 13, 6)), cube((x, 16, 1), (8, 4, 8)), cube((x, 24, 1), (6.5, 1, 6.5))]),
        bone(f"{name}_tongs", f"{name}_forearm", (x, 14, 1), [
            cube((x, 12.5, 1), (8, 3, 8)), cube((x, 10.5, 1), (9, 1, 2))]),
        bone(f"{name}_jaw_in", f"{name}_tongs", (jaw_in, 10.5, 1), [
            cube((jaw_in, 5.5, 1), (3, 10, 3)), cube((jaw_in + 1.0 * s, 1.25, 1), (2, 1.5, 3))]),
        bone(f"{name}_jaw_out", f"{name}_tongs", (jaw_out, 10.5, 1), [
            cube((jaw_out, 5.5, 1), (3, 10, 3)), cube((jaw_out - 1.0 * s, 1.25, 1), (2, 1.5, 3))]),
    ]


def keeper_model() -> dict:
    bones = [bone("root", None, (0, 0, 0), [])]
    for name, s in SIDES.items():
        bones += leg(name, s)
    bones.append(bone("body", "root", (0, 16, 0), [
        cube((0, 18, 0.5), (22, 4, 16)), cube((0, 15.5, 0.5), (18, 1, 13))]))
    for i, x in enumerate((-8, -4, 0, 4, 8), start=1):
        bones.append(bone(f"heat_{i}", "body", (x, 18, -7.75), [cube((x, 18, -7.75), (2, 2, 1))]))
    bones.append(bone("torso", "body", (0, 20, 2), [
        cube((0, 33, 6), (24, 26, 5)),                                   # back plate
        cube((10.5, 32, -1), (5, 24, 10)), cube((-10.5, 32, -1), (5, 24, 10)),  # side plates
        cube((0, 22.5, -5), (16, 5, 3)),                                 # apron
        cube((0, 44, 3.5), (30, 4, 10)),                                 # shoulder yoke
        cube((0, 30, 8.75), (25, 2, 1)), cube((0, 40, 8.75), (25, 2, 1)),  # straps
        cube((12.75, 32, -1), (0.5, 20, 8)), cube((-12.75, 32, -1), (0.5, 20, 8))], rotation=(10, 0, 0)))
    bones.append(bone("rear_hatch", "torso", (0, 35, 9), [
        cube((0, 35, 9.25), (10, 8, 1)), cube((0, 35, 9.9), (2, 2, 0.5))]))
    bones.append(bone("crucible", "torso", (0, 33, -2), [
        cube((0, 33, -2), (16, 14, 10)), cube((0, 37, -2), (17, 2, 11)), cube((0, 27.5, -2), (12, 2, 8)),
        cube((0, 41, -8.25), (18, 2, 1.5)), cube((0, 41, 3.25), (18, 2, 1.5)),
        cube((8.25, 41, -2.5), (1.5, 2, 10)), cube((-8.25, 41, -2.5), (1.5, 2, 10)),
        cube((0, 41, -10.5), (4, 2.5, 4))]))
    bones.append(bone("crucible_molten", "crucible", (0, 40.75, -2.5), [cube((0, 40.75, -2.5), (15, 1.5, 10))]))
    bones.append(bone("spout_glow", "crucible", (0, 41.75, -11), [cube((0, 41.75, -11), (2, 0.5, 3))]))
    bones.append(bone("door_glow", "crucible", (0, 31, -7.1), [cube((0, 31, -7.1), (9, 7, 0.5))]))
    bones.append(bone("crucible_seam", "crucible", (5.5, 33, -7.3), [cube((5.5, 33, -7.3), (1.5, 10, 0.5))]))
    bones.append(bone("door_grate", "crucible", (-5, 31, -7.5), [
        cube((0, 31, -7.75), (10, 8, 1)), cube((-5.5, 33.5, -7.75), (1, 2, 1.5)),
        cube((-5.5, 28.5, -7.75), (1, 2, 1.5)), cube((5.25, 31, -8), (1, 3, 1.5))]))
    bones.append(bone("head", "torso", (0, 46, 3), [
        cube((0, 50.5, 3), (12, 9, 10)), cube((0, 54, -2.75), (12, 1.5, 2)), cube((0, 46.75, -2.75), (12, 1.5, 2)),
        cube((6.5, 50, 3), (1, 5, 6)), cube((-6.5, 50, 3), (1, 5, 6)), cube((0, 55.5, 3), (10, 1, 8))]))
    bones.append(bone("face_grate", "head", (0, 50, -2.5), [cube((0, 50, -2.5), (10, 5.5, 1))]))
    bones.append(bone("eyes", "head", (0, 52, -3.25), [
        cube((2.5, 51.75, -3.25), (2.5, 1, 0.5)), cube((-2.5, 51.75, -3.25), (2.5, 1, 0.5))]))
    bones.append(bone("chimney", "head", (0, 56, 5), [
        cube((0, 58.5, 5), (4, 5, 4)), cube((0, 61.5, 5), (6, 1, 6)), cube((0, 57, 5), (5, 1, 5))]))
    for name, s in SIDES.items():
        bones += arm(name, s)
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.exile_frontier.foundry_keeper", "texture_width": 128,
                        "texture_height": 128, "visible_bounds_width": 5, "visible_bounds_height": 5,
                        "visible_bounds_offset": [0, 2, 0]},
        "bones": bones}]}


def materials() -> dict:
    out = {"body": {"material": "cast_iron", "finish": ["rivets", "soot"]},
           "torso": {"material": "cast_iron", "finish": ["rivets", "soot", "rust"]},
           "rear_hatch": {"material": "blackened_iron", "finish": ["rivets"]},
           "crucible": {"material": "blackened_iron", "finish": ["seams", "soot"]},
           "crucible_molten": {"material": "ember"}, "spout_glow": {"material": "ember"},
           "door_glow": {"material": "ember"}, "crucible_seam": {"material": "ember"},
           "door_grate": {"material": "blackened_iron", "finish": ["grille", "rivets"]},
           "head": {"material": "cast_iron", "finish": ["rivets", "soot"]},
           "face_grate": {"material": "blackened_iron", "finish": ["grille"]},
           "eyes": {"material": "ember"},
           "chimney": {"material": "blackened_iron", "finish": ["soot", "rust"]}}
    for i in range(1, 6):
        out[f"heat_{i}"] = {"material": "ember"}
    for name in SIDES:
        out.update({
            f"{name}_leg": {"material": "blackened_iron", "finish": ["seams", "rust"]},
            f"{name}_boot": {"material": "cast_iron", "finish": ["rivets", "soot"]},
            f"{name}_arm": {"material": "cast_iron", "finish": ["seams", "rust"]},
            f"{name}_pauldron": {"material": "blackened_iron", "finish": ["rivets", "soot"]},
            f"{name}_band": {"material": "cobalt"},
            f"{name}_forearm": {"material": "cast_iron", "finish": ["rust"]},
            f"{name}_tongs": {"material": "blackened_iron", "finish": ["rivets"]},
            f"{name}_jaw_in": {"material": "iron", "finish": ["rust"]},
            f"{name}_jaw_out": {"material": "iron", "finish": ["rust"]}})
    return out


# Pose helpers, in GeckoLib's degrees (tools/textures/geo_preview.rot): +X swings a hanging limb back, -X forward and
# up; a left limb swings out with -Z, a right one with +Z; +Y turns the front toward the model's right (-x).
def arms(x: float, out: float = 0.0, y: float = 0.0) -> dict:
    return {"left_arm": [x, y, -out], "right_arm": [x, -y, out]}


def jaws(open_: float) -> dict:
    return {"left_jaw_in": [0, 0, open_], "left_jaw_out": [0, 0, -open_],
            "right_jaw_in": [0, 0, -open_], "right_jaw_out": [0, 0, open_]}


def legs(left: float, right: float, spread: float = 0.0) -> dict:
    return {"left_leg": [left, 0, -spread], "right_leg": [right, 0, spread],
            "left_boot": [-left * 0.6, 0, spread], "right_boot": [-right * 0.6, 0, -spread]}


def pose(*parts: dict, **bones) -> dict:
    out: dict = {}
    for p in parts:
        out.update(p)
    out.update(bones)
    return out


def key(t: float, ease: str | None, *parts: dict, **bones) -> dict:
    k = {"t": t, "pose": pose(*parts, **bones)}
    if ease:
        k["ease"] = ease
    return k


def clips() -> dict:
    idle = {"length": 4.0, "loop": True, "keys": [
        key(0.0, None),
        key(1.0, "in_out", jaws(5), arms(-2, 1), head=[0, -5, 0]),
        key(1.25, "in_cubic", arms(-2, 1), head=[0, -5, 0]),
        key(2.0, "in_out", arms(2, 0), torso=[-2.5, 0, 0], body={"position": [0, 0.5, 0]},
            crucible={"scale": [1.025, 1.0, 1.025]}, head=[-3, 0, 0]),
        key(3.0, "in_out", head=[0, 5, 0], torso=[-1, 0, 0]),
        key(4.0, "in_out")]}
    step = {"position": [0, -0.75, 0]}
    walk = {"length": 1.0, "loop": True, "keys": [
        key(0.0, None, legs(-22, 18), arms(14), torso=[0, 3, 0]),
        key(0.25, "in_out", legs(0, 0), arms(0), body=step),
        key(0.5, "in_out", legs(18, -22), arms(-14), torso=[0, -3, 0]),
        key(0.75, "in_out", legs(0, 0), arms(0), body=step),
        key(1.0, "in_out", legs(-22, 18), arms(14), torso=[0, 3, 0])]}
    raised = pose(arms(-165, 8), jaws(25), left_forearm=[-25, 0, 0], right_forearm=[-25, 0, 0], torso=[-14, 0, 0],
                  head=[-10, 0, 0], body={"position": [0, -0.5, 0]})
    tong_slam = {"length": 1.5, "loop": False, "keys": [
        key(0.0, None),
        key(0.55, "out", raised),
        key(0.72, "in_out", raised, arms(-172, 9), torso=[-17, 0, 0]),
        key(0.8, "in_cubic", arms(-58, 4), jaws(0), left_forearm=[-10, 0, 0], right_forearm=[-10, 0, 0],
            torso=[24, 0, 0], head=[12, 0, 0], body={"position": [0, -2.5, 0]}, **legs(-12, 8)),
        key(0.95, "out_quad", arms(-52, 4), torso=[20, 0, 0], head=[9, 0, 0], body={"position": [0, -2, 0]},
            **legs(-10, 7)),
        key(1.5, "in_out")],
        "marks": [{"t": 0.8, "label": "The tongs land: everyone in the marked ring 2.5 ahead is hit (SLAM_IMPACT 16)",
                   "ring": [2.5, 1.6]}]}
    tip = pose(torso=[22, 0, 0], crucible=[38, 0, 0], head=[-6, 0, 0], body={"position": [0, -1, 0]})
    pour = {"length": 2.0, "loop": False, "keys": [
        key(0.0, None),
        key(0.5, "in_out", arms(-20, 12), torso=[14, 0, 0], crucible=[8, 0, 0], head=[-4, 0, 0]),
        key(1.15, "in_out", arms(-25, 14), tip, **legs(-8, 6)),
        key(1.6, "linear", arms(-25, 14), tip, crucible=[42, 0, 0], **legs(-8, 6)),
        key(2.0, "in_out")],
        "marks": [{"t": 1.2, "label": "The metal lands along the glowing line (POUR_TELEGRAPH 24)"}]}
    cast_throw = {"length": 1.4, "loop": False, "keys": [
        key(0.0, None),
        key(0.5, "in_out", jaws(20), left_arm=[-70, 0, 25], left_forearm=[-60, 0, 0], torso=[10, 15, 0],
            head=[8, 10, 0]),
        key(0.6, "linear", left_arm=[-70, 0, 25], left_forearm=[-60, 0, 0], torso=[10, 15, 0], head=[8, 10, 0]),
        key(0.85, "in_out", left_arm=[40, 0, -15], left_forearm=[-50, 0, 0], torso=[-6, -25, 0],
            head=[-4, -10, 0], right_arm=[-15, 0, 8]),
        key(1.0, "in_cubic", left_arm=[-120, 0, -5], left_forearm=[-10, 0, 0], left_jaw_in=[0, 0, 30],
            left_jaw_out=[0, 0, -30], torso=[14, 20, 0], head=[6, 8, 0], **legs(-10, 6)),
        key(1.4, "in_out")],
        "marks": [{"t": 1.0, "label": "The cast copy leaves the tongs (THROW_RELEASE 20)"}]}
    recoil = pose(arms(-30, 45), jaws(30), torso=[-22, 0, 0], head=[-25, 0, 0], body={"position": [0, 1, 0]})
    shudder = [key(0.15, "out", recoil)]
    for i, (dy, dz) in enumerate(((3, 2), (-3, -2), (2, 1), (-2, -1), (1, 0))):
        shudder.append(key(0.3 + 0.12 * i, "in_out", recoil, torso=[-19 + i, dy, dz]))
    quenched = {"length": 1.5, "loop": False, "keys": [
        key(0.0, None), *shudder,
        key(1.1, "in_out", arms(10, 8), torso=[12, 0, 0], head=[15, 0, 0]),
        key(1.5, "in_out")]}
    plant = pose(legs(0, 0, 12), arms(-20, 30), torso=[-8, 0, 0], body={"position": [0, -2, 0]})
    blowout = {"length": 3.0, "loop": False, "keys": [
        key(0.0, None),
        key(0.5, "out", plant),
        key(1.0, "in_out", plant, door_grate=[0, 30, 0], torso=[-8, 0, 1]),
        key(1.6, "in_out", plant, door_grate=[0, 70, 0], torso=[-9, 0, -1]),
        key(1.9, "in_cubic", plant, door_grate=[0, 100, 0], torso=[-10, 0, 1]),
        key(2.0, "in_cubic", legs(0, 0, 12), arms(-60, 60), jaws(30), door_grate=[0, 110, 0], torso=[-18, 0, 0],
            head=[-20, 0, 0], body={"position": [0, 0.5, 0]}),
        key(2.4, "out", legs(0, 0, 8), arms(0, 10), door_grate=[0, 100, 0], torso=[6, 0, 0]),
        key(2.8, "in_out", door_grate=[0, 20, 0]),
        key(3.0, "in_cubic")],
        "marks": [{"t": 2.0, "label": "The blowout bursts over the spark ring (BLOWOUT_TELL 40; BLOWOUT_RADIUS 6)",
                   "ring": [0.0, 6.0]}]}
    stamp = {"length": 1.5, "loop": False, "keys": [
        key(0.0, None),
        key(0.5, "out", legs(-35, 4), arms(-40, 20), torso=[-10, 0, 0], head=[-15, 0, 0]),
        key(0.7, "in_cubic", legs(0, 0), arms(10, 6), jaws(25), torso=[12, 0, 0], head=[-18, 0, 0],
            body={"position": [0, -1.5, 0]}),
        key(1.0, "out", arms(4, 4), torso=[6, 0, 0], head=[-12, 0, 0]),
        key(1.5, "in_out")],
        "marks": [{"t": 0.7, "label": "The foot comes down: the next phase starts"}]}
    seated = pose(legs(-80, -80), arms(25, 5), jaws(8), torso=[35, 0, 0], head=[30, 0, 0],
                  body={"position": [0, -7, 0]})
    summon = {"bpm": SUMMON_BPM, "beats": 16, "loop": False, "keys": [
        key(0, None, seated),
        key(3.0, "in_out", seated, torso=[33, 0, 2], head=[28, 0, 0]),
        key(3.6, "in_out", seated, right_arm=[-95, 0, -10], right_forearm=[-60, 0, 0], head=[20, 0, 0]),
        key(4, "in_cubic", seated, right_arm=[-60, 0, -25], right_forearm=[-75, 0, 0], head=[12, 0, 0],
            torso=[30, 0, 0]),
        key(6, "in_out", legs(-60, -60), arms(10, 10), torso=[20, 0, 0], head=[0, 0, 0],
            body={"position": [0, -4.5, 0]}),
        key(8, "in_out", arms(-30, 35), jaws(30), torso=[-10, 0, 0], head=[-15, 0, 0]),
        key(10, "in_out", arms(-25, 30), jaws(15), torso=[-8, 0, 0], head=[-10, 0, 0]),
        key(11.5, "out", legs(-30, 4), arms(-20, 15), torso=[-6, 0, 0]),
        key(12, "in_cubic", legs(0, 0), arms(10, 6), torso=[8, 0, 0], body={"position": [0, -1.5, 0]}),
        key(14, "in_out", arms(-15, 8), torso=[6, 0, 0]),
        key(16, "in_out")],
        "marks": [{"t": 4, "label": "The crucible rings with the reveal scene (beat 4 of B06)"},
                  {"t": 8, "label": "It stands for its name card (beat 8)"},
                  {"t": 12, "label": "Its foot comes down with the scene's step (beat 12)"}]}
    death = {"length": 2.0, "loop": "hold", "keys": [
        key(0.0, None),
        key(0.3, "out", torso=[-12, 0, 0], head=[-18, 0, 0], **arms(-20, 15)),
        key(0.9, "in_out", legs(-50, -45), arms(20, 10), torso=[30, 0, 0], head=[10, 0, 0],
            body={"position": [0, -5, 0]}),
        key(1.4, "in_cubic", legs(-70, -65), arms(35, 20), jaws(25), torso=[48, 0, 0], head=[40, 0, 0],
            chimney=[25, 0, 10], door_grate=[0, 40, 0], body={"position": [0, -8, 0]}),
        key(2.0, "out", legs(-70, -65), arms(38, 22), jaws(28), torso=[46, 0, 0], head=[42, 0, 0],
            chimney=[30, 0, 12], door_grate=[0, 55, 0], body={"position": [0, -8, 0]})],
        "marks": [{"t": 2.0, "label": "The body is removed (deathTicks 40)", "end": True}]}
    return {"idle": idle, "walk": walk, "tong_slam": tong_slam, "pour": pour, "cast_throw": cast_throw,
            "quenched": quenched, "blowout": blowout, "stamp": stamp, "summon": summon, "death": death}


def choreo() -> dict:
    springs = {"chimney": {"driver": "torso", "stiffness": 70, "damping": 5, "gain": 0.12, "limit": 18,
                           "axes": [1, 0, 1]}}
    for name in SIDES:
        springs[f"{name}_tongs"] = {"driver": f"{name}_forearm", "stiffness": 140, "damping": 11, "gain": 0.06,
                                    "limit": 20, "axes": [1, 0, 1]}
        springs[f"{name}_pauldron"] = {"driver": f"{name}_arm", "stiffness": 220, "damping": 14, "gain": 0.04,
                                       "limit": 6, "axes": [1, 0, 1]}
    return {"_doc": "The Foundry Keeper's clips as key poses (tools/textures/anim.py), written by "
                    "foundry_keeper_rig.py. Impact frames match the server's tells (FoundryKeeperEntity); a clip's "
                    "marks are those timings for tools/textures/geo_viewer.",
            "model": "foundry_keeper", "fps": 20, "springs": springs, "clips": clips()}


def main() -> None:
    files = {"foundry_keeper.geo.json": keeper_model(), "foundry_keeper.materials.json": materials(),
             "foundry_keeper.animation.json": {"format_version": "1.8.0", "animations": {}},
             "foundry_keeper.choreo.json": choreo()}
    for name, data in files.items():
        with open(os.path.join(HERE, name), "w") as f:
            f.write(json.dumps(data, indent=1) + "\n")
        print("wrote", name)


if __name__ == "__main__":
    main()
