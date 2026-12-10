#!/usr/bin/env python3
"""Build the Foundry Keeper's drafts from its plan (docs/bosses/06-foundry-keeper.md, Model and Animations).

    python3 tools/textures/boss_drafts/foundry_keeper_rig.py && python3 tools/textures/bosses.py --only foundry_keeper

Writes ``foundry_keeper.geo.json``, ``foundry_keeper.materials.json``, an empty ``foundry_keeper.animation.json``
(every clip is choreographed) and ``foundry_keeper.choreo.json`` beside this file, which ``bosses.py`` paints and
bakes into the mod. Safe to run again. In model pixels, y up from the soles, the front at -z, its left at +x. The body's boxes are
ChatGPT's draft (``drafted``, 2026-12-09); this file keeps the bones' contract and the clips.

The Keeper is the caster, not a furnace (06 § Not the Regent: the Regent is the fire, the Keeper the hand): a tall,
upright, lean figure of grey sand-cast iron with copper fittings, carrying an open fireclay crucible at its chest. It
wears its own casting, a parting line over its crown and down its sides, and a snapped sprue on its head. Its heat
shows on its iron: every iron bone is painted with the ``heat`` finish on its glow sheet, which
``FoundryKeeperGeoModel`` fades in with the heat meter. So that the crucible and eyes keep their own glow, the bones
that carry them (``body``, ``torso``, ``head``) hold no boxes, and the iron sits in bones of its own:

- ``left_leg`` / ``right_leg``: the long thigh from the hip (y 30), a copper ``*_knee`` collar, the ``*_shin`` that bends
  and breaks at it (#2093) and its ``*_boot``.
- ``body`` (the hip pivot): ``hips`` (iron) and the copper ``belt``; ``torso`` (upright) carries ``shell`` (waist,
  chest, shoulder yoke; the cobalt ``maker_plate`` on its back), ``crucible``, ``head`` and the arms.
- ``crucible``: a fireclay pot at the chest, its molten surface (``crucible_molten``), the pour off its lip
  (``spout_glow``) and the Dissonant crack (``crucible_seam``); ``cradle``, the copper hoops that hold it, is the
  breakable zone that bares the pot.
- ``head`` (the neck pivot): ``mask``, the cast face with its sprue (never heats), and ``eyes``.
- ``left_arm`` / ``right_arm``: shoulder cap and upper arm, a copper ``*_elbow``, ``*_forearm`` and copper
  ``*_cuff``, ``*_tongs`` with two jaws (``*_jaw_in``, ``*_jaw_out``) that hang to its shins.
- ``right_nozzle``: the Mould Torch, a cast tube sheathed inside the right forearm at rest, with its pilot flame
  (``right_pilot``). The flame_arm clip peels the right jaws open sideways and slides it 10 px out through the hub.

The clips' impact frames are the server's (FoundryKeeperEntity): the tong clap shuts at 0.8 s, the pour lands at
1.2 s (POUR_TELEGRAPH 24), the cast throw lets go at 1.0 s, the torch lights at 1.0 s and burns to 3.5 s (TORCH_IGNITE 20, TORCH_JET
50), the whirligigs leave the crucible at 0.8 s (WHIRL_RELEASE 16), the blowout's jets at 2.0 s (ThermalShock.BLOWOUT_TELL
40), the quench staggers for 1.5 s (STAGGER_TICKS 30), and the summon is 16 beats of B06 at 140 bpm, its crucible
rung on beat 4 with the reveal scene.
"""
from __future__ import annotations

import json
import math
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from kneel import apply as kneeling  # noqa: E402
import boss_finishers  # noqa: E402  (beside this file: the finisher clips, #2056)

HERE = os.path.dirname(os.path.abspath(__file__))
SIDES = {"left": 1, "right": -1}
SUMMON_BPM = 140.0  # its reveal scene's clock (B06), 16 beats


DRAFT = "foundry_keeper_chatgpt"  # ChatGPT's body (foundry_keeper_chatgpt_build.py, briefed by the _model prompts)


def drafted() -> tuple[list[dict], dict]:
    """ChatGPT's draft of the Keeper from its concept sheet (``foundry_keeper_raw.png``, 2026-12-09; Ian: "needs a lot
    of love and visual distinction from the slag regent"): a gaunt, rod-limbed caster in cool sand-cast iron, the round
    fireclay crucible under its chin, long tongs to its shins, a pale canvas apron, the ladle and a chained ledger.
    ``foundry_keeper_chatgpt_build.py`` writes it and its checks hold every bone, parent and pivot the game code and the
    clips key, the heat rule (``body``, ``torso`` and ``head`` hold no cubes) and the torch's channel."""
    with open(os.path.join(HERE, f"{DRAFT}.geo.json")) as f:
        bones = json.load(f)["minecraft:geometry"][0]["bones"]
    for b in bones:
        for c in b.get("cubes", []):
            snap_half(c)
    with open(os.path.join(HERE, f"{DRAFT}.materials.json")) as f:
        return bones, json.load(f)


def snap_half(c: dict) -> None:
    """Round a draft cube's size to the half pixel the 2x skin paints (geo_paint: whole texels at 2 a pixel), about its
    centre: the draft's quarter-pixel trims (rivets, patina, the molten film) come out half a pixel, a hair prouder."""
    for k, v in enumerate(c["size"]):
        snapped = max(0.5, round(v * 2) / 2)
        c["origin"][k] = round(c["origin"][k] + (v - snapped) / 2, 4)
        c["size"][k] = snapped


def keeper_model() -> dict:
    bones, _ = drafted()
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.exile_frontier.foundry_keeper", "texture_width": 128,
                        "texture_height": 128, "visible_bounds_width": 5, "visible_bounds_height": 5,
                        "visible_bounds_offset": [0, 2, 0]},
        "bones": bones}]}


# The sheet's sand-cast iron is cool blue-grey; the draft's ``cast_iron`` ramp paints warm near-black, too near the
# Slag Regent's blackened and rusted iron, so the Keeper's body wears ``steel`` (its jaws keep ``blackened_iron``).
RAMP_SWAP = {"cast_iron": "steel"}


def materials() -> dict:
    return {bone: {**entry, "material": RAMP_SWAP.get(entry["material"], entry["material"])}
            for bone, entry in drafted()[1].items()}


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


# The walk, solved rather than keyed (2026-12-09, the animation audit: the hand-keyed walk skated its planted feet and
# beat twice the ladder's median for its height). A 1.5 s cycle; each planted ankle travels STEP px back in half of
# it, 37 px/s: near the floor speed of its MOVEMENT_SPEED 0.26 (47 px/s) without a stride its 23 px legs can't make.
# Two-bone IK (thigh and shin, 11.5 px each, the ankle 7 px over the sole) puts the ankles on their paths: the planted
# one on the floor, the swinging one lifted at once into an arc LIFT px high. The hips ride as high as the planted leg
# reaches, so they are lowest at heel strike and highest over the planted foot, as a walker's are; the clip is grounded
# on its legs, so the root carries that bob. The apron and the hip ledger swing out of the forward thigh's way, the
# boots stay level to the floor, each arm swings back as its own side's foot comes forward, and the torso twists
# against the hips.
THIGH, SHIN, ANKLE, STEP, LIFT, CYCLE, SAMPLES = 11.5, 11.5, 7.0, 28.0, 5.0, 1.5, 12


def leg_ik(z: float, y: float, hip: float) -> tuple[float, float]:
    """Thigh and shin pitch (GeckoLib degrees, +X back) that put the ankle ``z`` back of the hip and ``y`` up."""
    d = min(THIGH + SHIN - 1e-3, math.hypot(z, hip - y))
    line = math.atan2(z, hip - y)
    at_hip = math.acos((THIGH ** 2 + d ** 2 - SHIN ** 2) / (2 * THIGH * d))
    at_knee = math.acos((THIGH ** 2 + SHIN ** 2 - d ** 2) / (2 * THIGH * SHIN))
    return math.degrees(line - at_hip), math.degrees(math.pi - at_knee)


def ankle(u: float) -> tuple[float, float]:
    """A foot ``u`` of the way round its cycle: planted for the first half, travelling back; swinging for the second."""
    if u < 0.5:
        return -STEP / 2 + STEP * u * 2, ANKLE
    v = (u - 0.5) * 2
    eased = v * v * (3 - 2 * v)
    return STEP / 2 - STEP * eased, ANKLE + LIFT * math.sin(math.pi * v) ** 0.6  # off the floor at once


def stride() -> dict:
    reach = (THIGH + SHIN) * 0.995
    keys = []
    for k in range(SAMPLES + 1):
        t = CYCLE * k / SAMPLES
        u = (k % SAMPLES) / SAMPLES
        feet = {"left": ankle(u), "right": ankle((u + 0.5) % 1.0)}
        planted = min(feet.values(), key=lambda f: f[1])
        hip = ANKLE + math.sqrt(max(0.0, reach ** 2 - planted[0] ** 2))
        pose: dict = {}
        for side, (z, y) in feet.items():
            thigh, knee = leg_ik(z, y, hip)
            pose[f"{side}_leg"] = [round(thigh, 2), 0, 0]
            pose[f"{side}_shin"] = [round(knee, 2), 0, 0]
            pose[f"{side}_boot"] = [round(-thigh - knee, 2), 0, 0]
        # The apron is pushed out by whichever thigh is forward, and the ledger hung over the left hip rides that thigh.
        lead = min(pose["left_leg"][0], pose["right_leg"][0])
        pose["apron"] = [round(min(0.0, lead) * 0.85, 2), 0, 0]
        pose["ledger"] = [round(min(0.0, pose["left_leg"][0]) * 0.9, 2), 0, 0]
        swing = math.cos(2 * math.pi * u)  # +1 with the left foot forward at heel strike
        pose["left_arm"], pose["right_arm"] = [round(16 * swing, 2), 0, 0], [round(-16 * swing, 2), 0, 0]
        pose["torso"] = [0, round(4 * swing, 2), 0]
        keys.append({"t": round(t, 4), "ease": "linear", "pose": pose})
    return {"length": CYCLE, "loop": True, "ground": {"on": ["left_leg", "right_leg"]}, "keys": keys}


def clips() -> dict:
    idle = {"length": 4.0, "loop": True, "keys": [
        key(0.0, None),
        key(1.0, "in_out", jaws(5), arms(-2, 1), head=[0, -5, 0]),
        key(1.25, "in_cubic", arms(-2, 1), head=[0, -5, 0]),
        key(2.0, "in_out", arms(2, 0), torso=[-2.5, 0, 0], body={"position": [0, 0.5, 0]},
            crucible={"scale": [1.025, 1.0, 1.025]}, head=[-3, 0, 0]),
        key(3.0, "in_out", head=[0, 5, 0], torso=[-1, 0, 0]),
        key(4.0, "in_out")]}
    walk = stride()
    # The clap: both arms come up half way and swing out wide and back, jaws open, then sweep in and shut across its
    # front at a player's head and chest. Raised arms turn about the vertical: +y (arms()) sweeps both inward, -y out.
    wide = pose(arms(-55, 0, -100), jaws(32), torso=[-6, 0, 0], head=[-8, 0, 0], body={"position": [0, -0.5, 0]},
                **legs(-6, 6, 6))
    tong_clap = {"length": 1.5, "loop": False, "keys": [
        key(0.0, None),
        key(0.55, "out", wide),
        key(0.72, "in_out", wide, arms(-58, 0, -112), torso=[-8, 0, 0]),
        key(0.8, "in_cubic", arms(-50, 0, 18), jaws(0), torso=[14, 0, 0], head=[2, 0, 0],
            body={"position": [0, -1.5, 0]}, **legs(-10, 8, 6)),
        key(0.95, "out_quad", arms(-46, 0, 14), jaws(0), torso=[11, 0, 0], head=[2, 0, 0],
            body={"position": [0, -1, 0]}, **legs(-8, 6, 6)),
        key(1.5, "in_out")],
        "marks": [{"t": 0.8, "label": "The jaws clap shut: everyone in the marked arc, 2 to 3.5 blocks ahead and 80 "
                                      "degrees either side, is hit (SLAM_IMPACT 16)"}]}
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
    # The Mould Torch: the right arm comes up level, a little down so the jet meets the floor at its far end; the
    # right jaws peel open sideways and the nozzle slides out between them; the left hand braces on the crucible.
    aim = pose(right_arm=[-72, 0, 0], right_forearm=[-3, 0, 0], right_jaw_in=[0, 0, -95], right_jaw_out=[0, 0, 95],
               right_nozzle={"position": [0, -10, 0]}, left_arm=[-40, 0, 12], left_forearm=[-45, 0, 0],
               torso=[-4, 0, 0], head=[4, 0, 0], body={"position": [0, -1, 0]}, **legs(-10, 8, 4))
    shake = [key(1.5 + 0.5 * i, "in_out", aim, torso=[-4, 1.5 * (-1) ** i, 0],
                 right_arm=[-72 + 2 * (-1) ** i, 0, 0]) for i in range(4)]
    flame_arm = {"length": 4.1, "loop": False, "keys": [
        key(0.0, None),
        key(0.6, "in_out", aim, right_arm=[-60, 0, 0], right_jaw_in=[0, 0, -60], right_jaw_out=[0, 0, 60],
            right_nozzle={"position": [0, -6, 0]}),
        key(0.95, "out", aim),
        key(1.0, "in_cubic", aim, right_arm=[-68, 0, 0], torso=[-7, 0, 0]),
        key(1.2, "out", aim), *shake,
        key(3.5, "in_out", aim),
        key(3.8, "in_out", right_arm=[-40, 0, 0], right_jaw_in=[0, 0, -40], right_jaw_out=[0, 0, 40],
            right_nozzle={"position": [0, -2, 0]}, torso=[-2, 0, 0]),
        key(4.1, "in_out")],
        "marks": [{"t": 1.0, "label": "The jet lights (TORCH_IGNITE 20): a 9-block flame from the nozzle"},
                  {"t": 3.5, "label": "The jet goes out (TORCH_JET 50)"}]}
    dip = pose(right_arm=[-70, 0, -25], right_forearm=[-60, 0, 0], right_jaw_in=[0, 0, -20],
               right_jaw_out=[0, 0, 20], torso=[10, -15, 0], head=[8, -10, 0])
    whirligig = {"length": 1.6, "loop": False, "keys": [
        key(0.0, None),
        key(0.45, "in_out", dip),
        key(0.55, "linear", dip),
        key(0.8, "in_cubic", right_arm=[-165, 0, 10], right_forearm=[-15, 0, 0], right_jaw_in=[0, 0, -35],
            right_jaw_out=[0, 0, 35], torso=[-12, 8, 0], head=[-22, 0, 0], crucible=[-10, 0, 0], **legs(-6, 4)),
        key(1.0, "out", right_arm=[-150, 0, 10], right_forearm=[-10, 0, 0], torso=[-8, 4, 0], head=[-18, 0, 0]),
        key(1.6, "in_out")],
        "marks": [{"t": 0.8, "label": "The rotors leave the crucible whirling (WHIRL_RELEASE 16)"}]}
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
        key(1.0, "in_out", plant, arms(10, 40), torso=[-11, 0, 1], head=[-8, 0, 0]),
        key(1.6, "in_out", plant, arms(25, 50), torso=[-15, 0, -1], head=[-14, 0, 0]),
        key(1.9, "in_cubic", plant, arms(30, 58), torso=[-17, 0, 1], head=[-18, 0, 0]),
        key(2.0, "in_cubic", legs(0, 0, 12), arms(-45, 75), jaws(30), torso=[-22, 0, 0], head=[-24, 0, 0],
            body={"position": [0, 0.5, 0]}),
        key(2.4, "out", legs(0, 0, 8), arms(0, 20), torso=[6, 0, 0]),
        key(3.0, "in_cubic")],
        "marks": [{"t": 2.0, "label": "Molten iron jets along the six spark lines, 7 blocks out from its feet "
                                      "(BLOWOUT_TELL 40)"}]}
    stamp = {"length": 1.5, "loop": False, "keys": [
        key(0.0, None),
        key(0.5, "out", legs(-35, 4), arms(-40, 20), torso=[-10, 0, 0], head=[-15, 0, 0]),
        key(0.7, "in_cubic", legs(0, 0), arms(10, 6), jaws(25), torso=[12, 0, 0], head=[-18, 0, 0],
            body={"position": [0, -1.5, 0]}),
        key(1.0, "out", arms(4, 4), torso=[6, 0, 0], head=[-12, 0, 0]),
        key(1.5, "in_out")],
        "marks": [{"t": 0.7, "label": "The foot comes down: the next phase starts"}]}
    # Seated on the floor, legs out: the legs hang from the root, not the body, so the whole figure comes down onto
    # the floor ("ground") rather than the body dropping off its hips (anim.py).
    seated = pose(legs(-80, -80), arms(25, 5), jaws(8), torso=[35, 0, 0], head=[30, 0, 0])
    summon = {"bpm": SUMMON_BPM, "beats": 16, "loop": False, "ground": True, "keys": [
        key(0, None, seated),
        key(3.0, "in_out", seated, torso=[33, 0, 2], head=[28, 0, 0]),
        key(3.6, "in_out", seated, right_arm=[-95, 0, -10], right_forearm=[-60, 0, 0], head=[20, 0, 0]),
        key(4, "in_cubic", seated, right_arm=[-60, 0, -25], right_forearm=[-75, 0, 0], head=[12, 0, 0],
            torso=[30, 0, 0]),
        key(6, "in_out", legs(-60, -60), arms(10, 10), torso=[20, 0, 0], head=[0, 0, 0]),
        key(8, "in_out", arms(-30, 35), jaws(30), torso=[-10, 0, 0], head=[-15, 0, 0]),
        key(10, "in_out", arms(-25, 30), jaws(15), torso=[-8, 0, 0], head=[-10, 0, 0]),
        key(11.5, "out", legs(-30, 4), arms(-20, 15), torso=[-6, 0, 0]),
        key(12, "in_cubic", legs(0, 0), arms(10, 6), torso=[8, 0, 0], body={"position": [0, -1.5, 0]}),
        key(14, "in_out", arms(-15, 8), torso=[6, 0, 0]),
        key(16, "in_out")],
        "marks": [{"t": 4, "label": "The crucible rings with the reveal scene (beat 4 of B06)"},
                  {"t": 8, "label": "It stands for its name card (beat 8)"},
                  {"t": 12, "label": "Its foot comes down with the scene's step (beat 12)"}]}
    # Its death is a quench (06 § Its end): the cold takes it rigid, it shudders, sags to its knees, the crucible tips
    # forward and pours, and it settles over its tongs as the iron dies; the server's deathBeat keeps the steam, the
    # pour and the last crack on the same clock (FoundryKeeperEntity, deathTicks 60).
    rigid = pose(arms(-30, 45), jaws(30), torso=[-20, 0, 0], head=[-26, 0, 0], body={"position": [0, 1, 0]})
    death = {"length": 3.0, "loop": "hold", "ground": True, "keys": [
        key(0.0, None),
        key(0.2, "out", rigid),
        *[key(0.3 + 0.1 * i, "in_out", rigid, torso=[-19 + i, 2 * (-1) ** i, (-1) ** i]) for i in range(4)],
        key(1.1, "in_out", legs(-60, -55), arms(10, 15), torso=[20, 0, 0], head=[10, 0, 0], crucible=[10, 0, 0]),
        key(1.7, "in_out", legs(-75, -70), arms(28, 20), jaws(20), torso=[36, 0, 0], head=[28, 0, 0],
            crucible=[46, 0, 0]),
        key(2.4, "in_cubic", legs(-80, -75), arms(-38, 10), jaws(26), torso=[48, 0, 0], head=[44, 0, 0],
            crucible=[52, 0, 0]),
        key(3.0, "out", legs(-80, -75), arms(-36, 10), jaws(28), torso=[50, 0, 0], head=[48, 0, 0],
            crucible=[54, 0, 0])],
        "marks": [{"t": 0.05, "label": "Quenched: its iron flares white and the steam bursts (deathBeat 1)"},
                  {"t": 1.7, "label": "The crucible tips and pours (deathBeat 34)"},
                  {"t": 3.0, "label": "The shell splits and falls (deathEnd at deathTicks 60)", "end": True}]}
    # The Crucible Slop, its answer to whoever hugs it inside the clap's arc: it rocks back and jerks the crucible
    # forward so the iron slops over the rim round its own feet, quick next to the clap's swing.
    slop = {"length": 1.3, "loop": False, "keys": [
        key(0.0, None),
        key(0.45, "in_out", arms(-12, 22), legs(-6, 6, 4), torso=[-12, 0, 0], head=[-6, 0, 0], crucible=[-16, 0, 0],
            body={"position": [0, -0.5, 0]}),
        key(0.7, "in_cubic", arms(-20, 26), legs(-8, 6, 4), torso=[16, 0, 0], head=[6, 0, 0], crucible=[30, 0, 0],
            body={"position": [0, -1.5, 0]}),
        key(0.8, "out", arms(-18, 24), legs(-8, 6, 4), torso=[14, 0, 0], head=[4, 0, 0], crucible=[38, 0, 0],
            body={"position": [0, -1.25, 0]}),
        key(1.3, "in_out")],
        "marks": [{"t": 0.8, "label": "Iron slops over the rim round its feet: everyone within 2.3 blocks (SLOP_IMPACT 16)",
                   "ring": [0.0, 2.3]}]}
    # The Tong Vault, its answer to whoever keeps off: it plants both tongs ahead, vaults on them, raises them in the
    # air and drives them into the floor where its mark said. The server flies the arc (KeeperVault).
    vault = {"length": 2.2, "loop": False, "ground": {"on": ["left_leg", "right_leg"]}, "keys": [
        key(0.0, None),
        key(0.5, "out", arms(-62, 6), jaws(18), legs(-30, -24), torso=[26, 0, 0], head=[-22, 0, 0],
            body={"position": [0, -2, 0]}),
        key(0.6, "in_cubic", arms(28, 8), jaws(6), legs(12, 16), torso=[12, 0, 0], head=[-10, 0, 0]),
        key(0.95, "out", arms(-150, 8), jaws(30), legs(-45, -35), torso=[-10, 0, 0], head=[-12, 0, 0]),
        key(1.35, "in_out", arms(-165, 6), jaws(34), legs(-20, -10), torso=[-14, 0, 0], head=[-14, 0, 0]),
        key(1.5, "in_cubic", arms(-48, 6), jaws(0), legs(-28, 22, 6), torso=[30, 0, 0], head=[-4, 0, 0],
            body={"position": [0, -2, 0]}),
        key(1.75, "out", arms(-44, 6), jaws(0), legs(-26, 20, 6), torso=[27, 0, 0], head=[-4, 0, 0],
            body={"position": [0, -1.5, 0]}),
        key(2.2, "in_out")],
        "marks": [{"t": 0.6, "label": "Its feet leave the floor (VAULT_TAKEOFF 12)"},
                  {"t": 1.5, "label": "It lands, tongs driven into the floor: everyone within 3 blocks (VAULT_LANDS 30)",
                   "ring": [1.5, 3.0]}]}
    return {"idle": idle, "walk": walk, "tong_clap": tong_clap, "pour": pour, "cast_throw": cast_throw,
            "flame_arm": flame_arm, "whirligig": whirligig, "quenched": quenched, "blowout": blowout, "stamp": stamp, "summon": summon, "death": death,
            "slop": slop, "vault": vault}


def choreo() -> dict:
    springs = {}
    for name in SIDES:
        springs[f"{name}_tongs"] = {"driver": f"{name}_forearm", "stiffness": 140, "damping": 11, "gain": 0.06,
                                    "limit": 20, "axes": [1, 0, 1]}
    out = {"_doc": "The Foundry Keeper's clips as key poses (tools/textures/anim.py), written by "
                    "foundry_keeper_rig.py. Impact frames match the server's tells (FoundryKeeperEntity); a clip's "
                    "marks are those timings for tools/textures/geo_viewer.",
            "model": "foundry_keeper", "fps": 20, "springs": springs,
            "clips": boss_finishers.add("foundry_keeper", clips())}  # Cast in Place's own clips (#2056)
    return kneeling(out, "foundry_keeper")  # its kneel, drag and kneel strike for broken legs (#2093)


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
