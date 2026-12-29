#!/usr/bin/env python3
"""Build the bosses' GeckoLib assets from their drafts: paint, retime to the music, and write them into the mod.

    python3 tools/textures/bosses.py [--check] [--only BOSS ...] [--model MODEL ...]

Each boss's draft lives in ``boss_drafts/`` (ChatGPT models it from a concept sheet and a brief, both kept there:
``<boss>_model_prompt.txt``): ``<boss>.geo.json``, ``<boss>.animation.json`` and ``<boss>.materials.json``, and optionally
``<model>.choreo.json``, key poses that ``anim.py`` bakes into clips replacing the draft's of the same name, and
``<model>.effects.json``, the particles and sounds each clip throws off, which ``anim_fx.py`` bakes in. This
paints every model with ``geo_paint.paint`` (HD skin, ``skin.py``), retimes clips whose music was not the brief's
(``RETIME``: every keyframe time scaled, so a summon drafted on 0.5 s beats lands on the boss theme's own), splits a
draft's animations by model (``animation.<model>.<clip>`` goes to ``<model>.animation.json``), and writes
``geo/entity``, ``animations/entity`` and ``textures/entity`` under Exile Frontier's assets, where GeckoLib's
``DefaultedEntityGeoModel`` looks, with each parted boss's damage crack map (``CRACKS``, ``geo_cracks.py``) and a
stump for each limb that can break off (``geo_stumps.py``), and every clip turned so no part passes through another
(``geo_unclip.py``). Faces
that would fight for the depth buffer (flush sides at a joint) are stood apart by ``geo_zfight.py``.
"""
from __future__ import annotations

import copy
import fnmatch
import json
import os
import sys

import numpy as np

from anim import bake
from anim_fx import bake_effects
from anim_thin import thin_clips
from boss_hands import POSED_FIRST, posed as hands_posed
from entity_sheet import main
from geo_cracks import cracks
from geo_paint import look, paint
from geo_stumps import LIMB, stumps
from geo_toes import flexed, hinge
from geo_unclip import still, unclip
from geo_zfight import separate
from markings import paint_marks
from sheet_cap import cap, is_damage
import kneel

HERE = os.path.dirname(os.path.abspath(__file__))
DRAFTS = os.path.join(HERE, "boss_drafts")
ASSETS = os.path.join(HERE, "..", "..", "mods", "exile-frontier", "src", "main", "resources", "assets", "exile_frontier")
# boss: the models its draft holds (the boss's own first), sharing its materials and animation file.
BOSSES = {"slag_regent": ["slag_regent"], "gale_orrery": ["gale_orrery", "orrery_planet", "loose_storm"],
          "tolling_ring": ["tolling_ring", "tolling_bell"], "foundry_keeper": ["foundry_keeper"],
          "splinter_matriarch": ["splinter_matriarch", "splinterling", "egg_sac"], "mossback_engine": ["mossback_engine", "mossback_plate"]}
# The old Act 9 trio (siege_loom, cannon_walker, drill_abbot and its lay_brother) is retired: models, sheets and
# drafts removed (#3459; plans 13-15 keep their history).
BOSSES["ooze_regent"] = ["ooze_regent", "gel_cork"]
BOSSES["vohr_ym_terat"] = ["vohr_ym_terat"]
BOSSES["concord_engine"] = ["concord_engine"]  # the couplings of the three Act 9 hangar engines (plan 25)
BOSSES["selenarch"] = ["selenarch"]  # Act 9's own boss on the Moon (plan 26)
BOSSES["anu"] = ["anu"]  # Act 5's side boss, the Exhumed Pharaoh (plan 27)
BOSSES["dread_lich"] = ["dread_lich"]  # Act 6's side boss in the Sepulchre (plan 28)
BOSSES["dread_queen"] = ["dread_queen", "dread_rider"]  # Act 6's side boss on her throne, and her riders (plan 29)
BOSSES["hundredcar"] = ["hundredcar", "hundredcar_car"]  # Act 7's side boss: the boring head and its one shared car (plan 30)
BOSSES["thrummother"] = ["thrummother", "thrummother_drone"]  # Act 2's side boss, the hive queen (plan 04)
# model: its other skins, the same UVs painted with materials swapped (``<model>_<variant>.png`` and its glowmask), for a
# boss whose look follows where it rose: the Ooze Regent and its corks in earth slime on an earth slime island.
VARIANTS: dict[str, dict[str, dict[str, str]]] = {"ooze_regent": {"earth": {"sky_slime": "earth_slime"}},
                                                  "gel_cork": {"earth": {"sky_slime": "earth_slime"}}}
# (model, clip): factor every keyframe time is scaled by, for a drafted clip whose music was not the brief's. Clips
# authored in a choreography (below) are written on their own beat and need none.
RETIME: dict[tuple[str, str], float] = {}
# model: how its damage cracks (``geo_cracks.py``) grow, written beside its skin as ``<model>_cracks.png`` for Exile
# Frontier's BossCracks. ``zones`` are every zone the boss's BossParts.Spec names, weak spots too (each cracks from its
# own start by its own hits); ``origins`` the bones the rest of the body cracks from, in the order they break out.
CRACKS = {
    # Its shins break at the knee and bring it to its knees (#2093, kneel.py), as they do the Keeper and Vohr.
    "slag_regent": {"zones": ["head", "core", "plate_chest", "plate_back", "plate_left", "plate_right", "maul", "ladle",
                              "left_shin", "right_shin"],
                    "origins": ["torso", "left_leg", "right_arm", "left_arm"], "molten": True},
    "gale_orrery": {"zones": ["glass", "bob", "vane"] + [f"segment_{i}" for i in range(8)] + ["planet_a", "planet_b"]
                    + [f"gimbal_{i}" for i in range(8)] + [f"orbit_{t}_{j}" for t in "ab" for j in range(4)],
                    "origins": ["cap_bottom", "cap_top", "ring_axle", "stem"]},
    # The bells and the frame (#2038) crack by their own hits; the hub, chain and tenor are the Ring's own box.
    "tolling_ring": {"zones": [f"bell_{i}" for i in range(8)] + [f"hoop_{i}" for i in range(8)]
                     + [f"spoke_{i}" for i in range(4)],
                     "origins": ["hub", "tenor_bell", "chain_1"]},
    "foundry_keeper": {"zones": ["head", "cradle", "left_tongs", "right_forearm", "left_shin", "right_shin"],
                       "origins": ["shell", "crucible", "right_arm", "left_leg"], "molten": True},
    # The Splinter Core, the five spires and her eight legs crack by their own hits (a leg snaps off at the hip, leaving
    # its stump); her chitin splits along glowing Resonance lines.
    "splinter_matriarch": {"zones": ["core", "spire_a", "spire_b1", "spire_b2", "spire_c1", "spire_c2"]
                           + [f"leg_{s}{i}_femur" for s in "lr" for i in range(1, 5)]
                           + ["fang_l", "fang_r", "spinneret_l", "spinneret_r"],  # her tools break too (#2059)
                           "origins": ["thorax", "abdomen", "head", "leg_l2_femur", "leg_r3_femur"]},
    # Her brood (a PartedMob): the back crystal and every leg crack by their own hits, as SplinterlingParts names them.
    "splinterling": {"zones": ["crystal"] + [f"leg_{s}{i}" for s in "lr" for i in range(1, 5)], "origins": ["body", "head"]},
    # The heart gear cracks by its own hits (x2 while flipped); the shell from the middle plate out; moss never does.
    # Each piston leg snaps off at the hip, leaving its stump; the tail's whistle stacks shear off and its shriek ends.
    "mossback_engine": {"zones": ["heart", "stacks"] + [f"leg_{s}{i}" for s in "lr" for i in range(2, 5)], "origins": ["plate3_shell", "head", "tail", "plate1_shell", "plate5_shell"]},
}
# The nucleus (the weak point) cracks by its own hits, the crown's crystals as the body is hurt; gel never cracks.
CRACKS["ooze_regent"] = {"zones": ["nucleus"], "origins": ["crown"]}
# The mask (her weak spot), the spike, the blade and her left forearm (it throws the spike, #2095) crack by their own
# hits; her motley from the chest down.
CRACKS["vohr_ym_terat"] = {"zones": ["mask", "spike", "blade", "left_forearm", "left_shin", "right_shin"], "origins": ["bodice", "waist", "right_arm", "left_leg"]}
# The Selenarch's eight fleece plates (a fall breaks one) and two horns crack by their own hits; its hide, wounded.
CRACKS["selenarch"] = {"zones": ["plate_1", "plate_2", "plate_3", "plate_4", "plate_5", "plate_6", "plate_7", "plate_8", "horn_l", "horn_r"], "origins": ["body", "neck", "leg_fl", "leg_br"]}
# The Thrummother's comb shard breaks by its own hits (ThrumRig.PARTS), and each of her six legs breaks off at the knee
# (the tibia and tarsus fall, the femur keeps a stump; ThrumRig.LIMBS, #3093); her body and abdomen, weak zones of no
# bone of their own, wound from the bones their hitboxes ride (boss_coverage.py, 2026-12-09).
CRACKS["thrummother"] = {"zones": ["shard"] + [f"tibia_{k}_{s}" for k in ("front", "mid", "hind") for s in "lr"],
                         "origins": ["thorax", "abdomen_2", "head", "abdomen_3"]}
# Anu's gold mask and tusks crack by their own hits, his arms tear at the shoulder; his wrappings with his health.
CRACKS["anu"] = {"zones": ["mask", "tusk_l", "tusk_r", "arm_l", "arm_r"], "origins": ["body", "shroud", "neck"]}
# The Dread Lich's iron ribs crack off in phase 2, his staff and lantern break by their own hits, his arms tear (the
# right breaks to a stump in phase 3); his linen tears with his health, tier by tier.
CRACKS["dread_lich"] = {"zones": ["ribs", "staff", "lantern", "arm_l", "arm_r"], "origins": ["body", "robe", "robe_mid", "hood"]}
# The Dread Queen's crown cracks in phase 2; in phase 3 her throne breaks up and her sword arm breaks to a stump;
# her left arm wounds. Each rider's horse has legs that break (a broken foreleg throws the knight), and the knight
# cracks.
CRACKS["dread_queen"] = {"zones": ["crown", "arm_r", "arm_l", "throne"], "origins": ["body", "gown", "gown_mid"]}
CRACKS["dread_rider"] = {"zones": ["rider_knight", "rider_cloth", "rider_leg_fl", "rider_leg_fr", "rider_leg_bl",
                                   "rider_leg_br"],
                         "origins": ["rider_horse", "rider_neck"]}
# The Hundredcar's six crown petals and its eye crack by their own hits; each car's lenses and drawbar crack, its
# plating with its health.
CRACKS["hundredcar"] = {"zones": [f"petal_{i}" for i in range(6)] + ["lens_eye"], "origins": ["head", "crown"]}
CRACKS["hundredcar_car"] = {"zones": ["car_lens_l", "car_lens_r", "car_drawbar"], "origins": ["car_body"]}
# The Concord's model is the coupling hardware between its three engines, which are their own models (#2074): the
# three couplings are its zones, and the bedplate (its bolts take the blows) is where its cracks start.
CRACKS["concord_engine"] = {"zones": ["bedplate", "reins", "perch"], "origins": ["bedplate"]}
# The new Act 9 trio (#2079). The Sapper Leviathan's fourteen ring plates, three tooth clusters and goad-seat crack by
# their own hits (a plate that breaks falls away and bares the flesh under it); its flesh is wounded, never cracked.
BOSSES["sapper_leviathan"] = ["sapper_leviathan"]
CRACKS["sapper_leviathan"] = {"zones": [f"plate_{i:02d}" for i in range(14)]
                              + ["teeth_top", "teeth_l", "teeth_r", "goad_seat"],
                              "origins": ["head", "collar", "flesh_06", "tail"]}
# The Crane Foreman's four heads, their hoses, the belly furnace and the foreman's helm crack by their own hits (a head
# whose pool runs out goes limp on its boom rather than falling away); its booms and chassis crack as its body.
BOSSES["crane_foreman"] = ["crane_foreman"]
CRACKS["crane_foreman"] = {"zones": [f"head_{h}" for h in ("bucket", "torch", "hook", "ball")]
                           + [f"hose_{h}" for h in ("bucket", "torch", "hook", "ball")] + ["furnace", "head_foreman"],
                           "origins": ["chassis", "slew", "boom_bucket_0", "boom_ball_0"]}
# The Iron Harrier's sixteen sail panels and its glass eye crack by their own hits (a rent panel tears away and bares
# the ribs; four rent on a wing lower its stall line); its hull cracks as its body. Each talon's claws break off (its
# rakes end with both), and the tail's vanes shear away, so it can no longer brake a dive.
BOSSES["iron_harrier"] = ["iron_harrier"]
CRACKS["iron_harrier"] = {"zones": [f"sail_{w}_{k}" for w in ("fl", "fr", "bl", "br") for k in range(4)]
                          + ["eye", "talon_l_claws", "talon_r_claws", "tail"],
                          "origins": ["hull", "prow", "tail", "horn"]}
# Kaplan (docs/bosses/23-kaplan.md, #2067): the clamp's earth, its three hoops, the mask, the axe's beard and the fire
# (phase 4) crack by their own hits; his cloth from the torso, hips and legs; his legs and hands wound, weeping embers.
BOSSES["kaplan"] = ["kaplan"]
CRACKS["kaplan"] = {"zones": ["clamp", "hoop_0", "hoop_1", "hoop_2", "mask", "axe_beard", "fire"],
                    "origins": ["torso", "hips", "left_thigh", "right_upper_arm", "hood"]}
# model: bones its renderer hides at rest (another look, a state drawn in one move), with their children, which the
# self-collision pass (``geo_unclip.py``) and check (``boss_checks.py``) leave out.
HIDDEN: dict[str, list[str]] = {}
HIDDEN["iron_harrier"] = ["afterburner", "grapnel"]  # Dissonant's burn; phase two's line, dropped in its own clips
# The Regent's lazy tongs are one linkage keyed every frame with the maul at its end (slag_regent_arm.py), folded inside
# the forearm by design: turning any of it clear (unclip turned ``tongs`` 40 degrees through the pummel) parts the
# tongs from the fist, so they never collide.
HIDDEN["slag_regent"] = ["tongs"]
# model: bones that hang as cloth, with their children: drawn, but with no body to collide with. The self-collision
# pass and check leave them out as they do ``HIDDEN``'s, so a coat tail brushing a calf turns no leg off its planted
# foot (#3151). A whole material that is cloth goes in ``geo_unclip.SOFT`` instead; this is for cloth cut from a
# material the body wears too.
CLOTH: dict[str, list[str]] = {}
# Kaplan's sleeve, sling, tunic and hood rags fold where his arm crosses them, the cage on its chain is knocked aside,
# and a fist's talon tips close into the palm: none of it is worth turning an arm for (2026-12-16).
CLOTH["kaplan"] = ["left_elbow_cuff", "right_elbow_cuff", "sling_strap", "tunic_chest", "cage"] + [
    f"{s}_claw_{i}_horn" for s in ("left", "right") for i in range(4)]


def bodiless(model: str) -> list[str]:
    """The bones of ``model`` the self-collision pass and check leave out by name: hidden at rest, or cloth."""
    return HIDDEN.get(model, []) + CLOTH.get(model, [])


# model: clips the self-collision pass leaves as drafted, where parts are meant to pass through (say why on the line).
UNCLIP_SKIP: dict[str, set[str]] = {}
# Kaplan's fists are solved onto his axe each frame (geo_grip): turning an arm clear would pull a fist off the haft.
UNCLIP_SKIP["kaplan"] = {"idle", "walk", "plant", "fell", "axe_stuck", "axe_wrench", "kneel", "rise", "low_left",
                         "low_right", "haul_left", "haul_right", "fall", "climb", "death", "swath", "swath_one",
                         "fell_one", "hook", "stamp", "felling_run", "cleave",
                         "charcoal_rain"}  # the rain: his fire's billets leap up through the open clamp
# The wounded gaits (kneel.py, gait.py, #2735) solve every planted hand and foot onto the floor: a limb turned clear
# would lift a crutch hand or slide a hauling one, so their clips stay as solved.
for _model in ("slag_regent", "foundry_keeper", "vohr_ym_terat"):
    UNCLIP_SKIP.setdefault(_model, set()).update(
        f"{c}_{s}" for c in ("kneel", "hobble", "brace", "crutch") for s in ("left", "right"))
# Vohr's fallen clips hold both fists on the scythe's haft every frame (hook_haul.py, #2736): the same holds.
for _model in ("slag_regent", "foundry_keeper", "vohr_ym_terat"):
    UNCLIP_SKIP[_model].update({"topple", "downed", "push_up", "prone", "crawl", "lie", "trail", "prone_strike"})
# model: clip: the bones it plants on the floor, pinned by the self-collision pass (``geo_unclip`` ``pins``, #2961). The
# wounded gaits are turned clear after all, but only by limbs that carry no planted hand or foot (a coat's tail, a
# pauldron, a cuff), so the skips above no longer hold for them.
PINS: dict[str, dict[str, set[str]]] = {}
for _model in ("slag_regent", "foundry_keeper", "vohr_ym_terat"):
    PINS[_model] = {c: kneel.planted(_model) for c in kneel.clip_names(_model)}
    UNCLIP_SKIP[_model] -= set(PINS[_model])
# ``--only BOSS``: write just these bosses, so one boss's session never writes another's half-done drafts.
ONLY: list[str] = []
# ``--model NAME``: write just these models (a boss's projectile), leaving the rest of their boss's outputs alone.
MODELS: list[str] = []
# boss: its own projectiles (Ian, 2026-12-03: "every boss that fires projectiles needs its own projectiles"), flown by
# Exile Frontier's BossShot and drawn by BossShotRenderer. Each is drafted by ``<model>_rig.py`` (``shot_rig.py``),
# painted from its boss's materials plus its own ``<model>.materials.json``, with one looping ``flight`` clip.
SHOTS = {"slag_regent": ["molten_glob", "flue_jet"], "splinter_matriarch": ["matriarch_glob", "matriarch_shard"],
         "ooze_regent": ["gel_glob"]}
SHOTS["dread_lich"] = ["cold_skull"]  # the Dread Lich's Cold Skull, homing and swatted out of the air (plan 28)
SHOTS["dread_queen"] = ["crown_bolt"]  # her Crown Bolt (crown_bolt_rig.py)
SHOTS["vohr_ym_terat"] = ["vohr_spike"]  # the gold spike she throws in Pierce (vohr_spike_rig.py, #2065)
# The Gleam Consort (docs/bosses/12-gleam-consort.md, #3025) and its gleamlet: its eight veil plates, two doors and
# crown spike crack by their own hits (a plate cracked through falls and bares the gel); its gel never cracks.
BOSSES["gleam_consort"] = ["gleam_consort", "gleamlet"]
CRACKS["gleam_consort"] = {"zones": ["door_l", "door_r", "plate_l", "plate_r", "plate_back", "plate_ne", "plate_nw",
                                     "plate_se", "plate_sw", "spike_c"], "origins": ["veil", "spikes", "core"]}
SHOTS["gleam_consort"] = ["gleam_shard"]
# Its death drops the veil plates through the soft gel by design: turning one clear jolts it a frame (anim_audit).
UNCLIP_SKIP.setdefault("gleam_consort", set()).add("death")
# The Escapement (docs/bosses/16-escapement.md): its anchor arms break to stumps at the elbow, its hood and escape
# wheel crack by their own hits (the plan's part hitboxes); it throws its own wheel teeth.
BOSSES["escapement"] = ["escapement"]
CRACKS["escapement"] = {"zones": ["left_forearm", "right_forearm", "hood", "escape_wheel", "left_shin", "right_shin"],
                        "origins": ["trunk", "pelvis"]}
# Its knee clips are solved onto the floor (kneel.py), as the other bipeds' are.
UNCLIP_SKIP.setdefault("escapement", set()).update(
    f"{c}_{s}" for c in ("kneel", "hobble", "brace", "crutch") for s in ("left", "right"))
# Its lock crosses both anchors behind the hood into the wheel by design: turning them clear undoes the lock's pose.
UNCLIP_SKIP["escapement"].update({"lock_windup", "lock_clunk", "lock_release"})
# Standing, both its feet are planted: the self-collision pass turns an arm or the case clear, never a leg, which
# slid the planted feet under it (anim_audit's shin drift, #3453).
PINS["escapement"] = {c: {"left_foot", "right_foot"} for c in (
    "idle", "pallet_strike", "tooth_fan", "tooth_rain", "set_strike", "striking_hour", "split_second", "stop",
    "swing_through", "stagger", "finisher_mark", "finisher_seize", "finisher_kill", "finisher_break")}
SHOTS["escapement"] = ["escapement_tooth"]
SHOTS["mossback_engine"] = ["mossback_cog"]  # its tossed cogwheel (mossback_cog_rig.py, #2648)
# The Crucible Wyrm (docs/bosses/17-crucible-wyrm.md, #3104): each of its eighteen bead shells cracks and shatters by
# its own hits (glass, the core left spent); its head and collars never break; it spits its own kiln glass.
BOSSES["crucible_wyrm"] = ["crucible_wyrm"]
CRACKS["crucible_wyrm"] = {"zones": [f"bead_{i:02d}_shell" for i in range(1, 19)] + ["tail_a"], "origins": ["head", "root"]}
SHOTS["crucible_wyrm"] = ["kiln_glob"]
# Its ram and its kill coil the chain tight, bead on bead by design: turning a collar clear jolts it a frame (anim_audit).
UNCLIP_SKIP.setdefault("crucible_wyrm", set()).update({"gate_ram", "finisher_kill"})
# The Act 9 trio's adds and shots (#2101), each drafted by its own ``<model>_rig.py`` in its boss's palette: the
# Leviathan's plate louse and goad-hand (the hangar's muster) and its retched gorge clod; the Foreman's rigger and the
# girder its hook drops; the Harrier's merlin and its finned bomb.
BOSSES["sapper_leviathan"] += ["plate_louse", "goad_hand"]
SHOTS["sapper_leviathan"] = ["gorge_clod"]
BOSSES["crane_foreman"] += ["rigger"]
SHOTS["crane_foreman"] = ["girder"]
BOSSES["iron_harrier"] += ["merlin"]
SHOTS["iron_harrier"] = ["harrier_bomb"]
# The Arc Tyrant (docs/bosses/18-arc-tyrant.md, #3105): its forearms break to stumps, its coil and its crown's eight
# segments crack by their own hits; its arcs are drawn lines, not shots.
BOSSES["arc_tyrant"] = ["arc_tyrant"]
CRACKS["arc_tyrant"] = {"zones": ["left_forearm", "right_forearm", "coil"] + [f"crown_seg_{i}" for i in range(8)],
                        "origins": ["chest", "crown"]}
SHOTS["dread_lich"] = ["cold_skull"]  # the Dread Lich's Cold Skull, homing and swatted out of the air (plan 28)
SHOTS["dread_queen"] = ["crown_bolt"]  # her Crown Bolt (crown_bolt_rig.py)


def retimed(clip: dict, factor: float) -> dict:
    out = copy.deepcopy(clip)
    out["animation_length"] = round(clip["animation_length"] * factor, 4)
    for channels in out.get("bones", {}).values():
        for name, frames in list(channels.items()):
            if isinstance(frames, dict) and "vector" not in frames:
                channels[name] = {f"{float(t) * factor:.4f}": v for t, v in frames.items()}
    return out


# ``--skins``: geometry, skins and toes only, keeping each model's shipped clips (a full bake can take an hour).
SKINS = "--skins" in sys.argv


def text(data: dict) -> str:
    return json.dumps(data, indent=1) + "\n"


def dressed(geo: dict, materials: dict, model: str) -> dict:
    """``materials`` with the model's colour blocks (``boss_drafts/looks.json``) laid over them."""
    with open(os.path.join(DRAFTS, "looks.json")) as f:
        blocks = json.load(f).get(model, {})
    if not blocks:
        return materials
    parents = {b["name"]: b.get("parent") for b in geo["bones"]}
    out = dict(materials)
    for pattern, part in blocks.items():
        for name in fnmatch.filter(parents, pattern):
            merged = {**look(name, parents, materials), **part}
            out[name] = {k: v for k, v in merged.items() if v is not None}  # "same": null: a sheet patch of its own
    return out


def outputs() -> dict[str, np.ndarray | str]:
    out: dict[str, np.ndarray | str] = {}
    for boss, models in BOSSES.items():
        if ONLY and boss not in ONLY:
            continue
        with open(os.path.join(DRAFTS, boss + ".materials.json")) as f:
            materials = json.load(f)
        with open(os.path.join(DRAFTS, boss + ".animation.json")) as f:
            anims = json.load(f)

        for model in models + SHOTS.get(boss, []):
            if MODELS and model not in MODELS:
                continue
            own = os.path.join(DRAFTS, model + ".materials.json")  # a shot's bones, added to its boss's
            if os.path.exists(own):
                with open(own) as f:
                    materials = {**materials, **json.load(f)}
            with open(os.path.join(DRAFTS, model + ".geo.json")) as f:
                source = json.load(f)
            shot = model in SHOTS.get(boss, [])
            materials = dressed(source["minecraft:geometry"][0], materials, model)
            hinge(source["minecraft:geometry"][0], materials, model)  # toes on a joint of their own (geo_toes.py)
            if model in CRACKS:  # every limb that can break off leaves a stump in its place (geo_stumps.py)
                stumps(source["minecraft:geometry"][0], materials, [z for z in CRACKS[model]["zones"] if LIMB.search(z)])
            sheets: dict[str, np.ndarray] = {}
            _, base, glow = paint(source["minecraft:geometry"][0], materials, 2, 32 if shot else 256, sheets,
                                   hidden=set(HIDDEN.get(model, [])))
            paint_marks(model, source["minecraft:geometry"][0], base, glow)
            separate(source["minecraft:geometry"][0])  # flush faces at joints stand apart, so they don't flicker
            out[os.path.join(ASSETS, "geo", "entity", model + ".geo.json")] = text(source)
            out[os.path.join(ASSETS, "textures", "entity", model + ".png")] = base
            out[os.path.join(ASSETS, "textures", "entity", model + "_glowmask.png")] = glow
            if sheets["heat"][..., 3].any():  # iron that heats: drawn over the skin by client/HeatSheet (#2082)
                out[os.path.join(ASSETS, "textures", "entity", model + "_heat.png")] = sheets["heat"]
            for variant, swap in VARIANTS.get(model, {}).items():
                looks = {b: {**spec, "material": swap.get(spec.get("material", ""), spec.get("material"))}
                         for b, spec in materials.items()}
                _, vbase, vglow = paint(copy.deepcopy(source["minecraft:geometry"][0]), looks, 2,
                                         hidden=set(HIDDEN.get(model, [])))
                out[os.path.join(ASSETS, "textures", "entity", f"{model}_{variant}.png")] = vbase
                out[os.path.join(ASSETS, "textures", "entity", f"{model}_{variant}_glowmask.png")] = vglow
            if model in CRACKS:
                out[os.path.join(ASSETS, "textures", "entity", model + "_cracks.png")] = cracks(
                    source["minecraft:geometry"][0], materials, 2, **CRACKS[model])
            if SKINS:  # the shipped clips stay, but for the toes, which are read off them
                path = os.path.join(ASSETS, "animations", "entity", model + ".animation.json")
                with open(path) as f:
                    shipped = json.load(f)
                toed = flexed(source["minecraft:geometry"][0], shipped["animations"], model)
                out[path] = text({**shipped, "animations": toed})
                continue
            prefix = f"animation.{model}."
            clips = {}
            for name, clip in anims["animations"].items():
                if name.startswith(prefix):
                    factor = RETIME.get((model, name[len(prefix):]))
                    clips[name] = retimed(clip, factor) if factor else clip
            geo = source["minecraft:geometry"][0]
            choreo: dict = {}
            choreo_path = os.path.join(DRAFTS, model + ".choreo.json")
            if os.path.exists(choreo_path):
                with open(choreo_path) as f:
                    choreo = json.load(f)
                clips.update(bake(choreo, geo))  # key poses win over the draft
            effects_path = os.path.join(DRAFTS, model + ".effects.json")
            if os.path.exists(effects_path):
                with open(effects_path) as f:
                    clips = bake_effects(clips, json.load(f), model, {b["name"] for b in geo["bones"]},
                                         {n: c["bpm"] for n, c in choreo.get("clips", {}).items() if "bpm" in c})
            # No part passes through another (Ian, 2026-12-03): the lighter limb turns clear at its joint (geo_unclip.py).
            if model not in POSED_FIRST:
                clips, turned = unclip(geo, clips, still(geo, materials, bodiless(model)), UNCLIP_SKIP.get(model, set()),
                                       pins=PINS.get(model))
                for clip, frames in turned.items():
                    print(f"{model} {clip}: {frames} frames turned clear of itself", file=sys.stderr)
            # Fingers posed, fists closed on what they hold, then cleared again with the fists kept (boss_hands.py).
            clips = hands_posed(model, geo, clips, still(geo, materials, bodiless(model)),
                                UNCLIP_SKIP.get(model, set()), PINS.get(model))
            clips = flexed(geo, clips, model)
            # Baked keyframes a straight line already gives are dropped (#2725: the files load faster and weigh less).
            out[os.path.join(ASSETS, "animations", "entity", model + ".animation.json")] = text(
                {"format_version": anims.get("format_version", "1.8.0"), "animations": thin_clips(clips)})
    # No sheet over 1024 a side (Ian, 2026-12-11, #2725); damage maps keep their texels exact (sheet_cap.py).
    for path, value in out.items():
        if isinstance(value, np.ndarray):
            out[path] = cap(value, is_damage(path))
    return out


if __name__ == "__main__":
    while "--only" in sys.argv:
        at = sys.argv.index("--only")
        ONLY.append(sys.argv[at + 1])
        del sys.argv[at:at + 2]
    while "--model" in sys.argv:
        at = sys.argv.index("--model")
        MODELS.append(sys.argv[at + 1])
        del sys.argv[at:at + 2]
    if SKINS:
        sys.argv.remove("--skins")
    for sub in ("geo", "animations", "textures"):
        os.makedirs(os.path.join(ASSETS, sub, "entity"), exist_ok=True)
    sys.exit(main(__doc__, outputs))
