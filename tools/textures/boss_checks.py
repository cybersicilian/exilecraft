#!/usr/bin/env python3
"""Check every boss model the way a fight will show it: whole, broken and moving.

    python3 tools/textures/boss_checks.py [--only MODEL ...] [--collide] [--parts] [--drops] [--tol PX] [--step S] [-v]

Three checks, all run unless some are named. The first two go over the models ``bosses.py`` writes (``BOSSES``), as
written to the mod; the third, **drops** (``boss_drops.py``, #2518), over every boss planned in ``docs/bosses/``: its
drop manifest in the ledger (trophy, painting, disc, dye, material and Artefact slots, each an id or ``todo #N``) and
the loot table that must drop what it names.

**Self-collision** (Ian, 2026-12-03: "don't collide into themselves in animations"). Every clip is posed every
``step`` seconds (``geo_collide.world``), every cube becomes an oriented box, and each pair of bones is tested by
separating axes. A bone and the nearest cube-carrying bone above it meet at their joint and are never tested. What a
model is built to overlap (a plate on a chest, a glow shell on an arm) overlaps at rest, so each pair is measured
against its rest pose: a pair is reported when a clip pushes it deeper than at rest by more than ``tol`` model pixels.
Two bones that meet at a joint without being parent and child (a leg's top at the hips, a forearm in its elbow ball:
one's pivot on or in the other's cubes at rest) may dig into each other as a box model's joints do, up to ``joint``
of the thicker cube's thickness; past that a limb is passing into the body.
Bones the fight hides at rest are left out: a zone's ``_stump``, ``_crack1`` and ``_crack2`` bones and anything
``bosses.HIDDEN`` names (the other looks of a model with several). So is what has no body to collide with
(``geo_unclip.SOFT``: light, glow and embers, cloud, gel, smoke, liquid, leaves and cloth, by the bone's material).
``bosses.py`` takes out what it can as it bakes (``geo_unclip.py``); this reports what is left.

**Destructible and limb loss** (Ian: "make sure all the bosses are destructible, respond to the loss of limbs").
Each boss model must name crack zones (``bosses.CRACKS``); every limb it has (a bone named as a leg, arm, claw, tail
or wing, ``geo_stumps.LIMB``) must be a zone or under one, unless ``NOT_LIMBS`` says why not; a breakable limb zone
must have a ``<zone>_stump`` beside it (not under it, which hides with it; ``bosses.py`` adds one) or be listed in
``NO_STUMP`` as falling whole. Where the boss's fight exists, the zones its Java spec names must match the crack zones,
and each limb zone must have its loss declared in its ``Limbs.builder()`` so the fight answers it.

A finding fails the check (exit 1) only for a boss whose fight exists (``FIGHTS``) and its adds. A boss still in drafts
is listed as ``todo``, as is a gap ``LATER`` holds open under an issue.
"""
from __future__ import annotations

import argparse
import json
import os
import re
import sys

import numpy as np

from bosses import ASSETS, BOSSES, CRACKS, UNCLIP_SKIP
from bosses import HIDDEN, bodiless  # noqa: F401
from boss_drops import report as drop_report
from geo_unclip import Body, pose_at, still
from geo_stumps import LIMB

HERE = os.path.dirname(os.path.abspath(__file__))
JAVA = os.path.join(HERE, "..", "..", "mods", "exile-frontier", "src", "main", "java", "com", "cybersicilian",
                    "exile_frontier", "boss")
DRAFTS = os.path.join(HERE, "boss_drafts")
# model: limb bones (and their children) the parts check leaves out, and why: a limb that is not one (a cable), or
# one that should not break (it is the boss's verb, or its body). Keep each reason a line.
NOT_LIMBS: dict[str, dict[str, str]] = {
    "ooze_regent": {"femur": "a bone adrift in its gel, flotsam it carries, not a limb of its own"},
    "sapper_leviathan": {"tail_wire": "the bronze wire sewing its tail's mouth shut, which bursts in Dissonant (unseam)"},
    "vohr_ym_terat": {"right_claws": "the scythe hand's grip on the haft: the blade breaks, the hand holding it does not"},
    "selenarch": {"leg_fl": "its legs wound and limp but never break: a stump on a quadruped this size would end the charge, the verb's window", "leg_fr": "its legs wound and limp but never break: a stump on a quadruped this size would end the charge, the verb's window", "leg_bl": "its legs wound and limp but never break: a stump on a quadruped this size would end the charge, the verb's window", "leg_br": "its legs wound and limp but never break: a stump on a quadruped this size would end the charge, the verb's window", "tail": "a stub of fleece, not a limb the fight breaks"},
    "arc_tyrant": {"left_arm_bolts": "trim on the upper arm, which stays when the forearm breaks off at the elbow", "left_arm_patina": "trim on the upper arm, which stays when the forearm breaks off at the elbow", "right_arm_bolts": "trim on the upper arm, which stays when the forearm breaks off at the elbow",
                   "right_arm_patina": "trim on the upper arm, which stays when the forearm breaks off at the elbow",
                   "tail_collar": "a copper collar on its tail of lightning, which no blade cuts"},
    "mossback_engine": {"tail_shell": "the brass over its tail, part of the shell zone: it carries the whistles its burrow shows by, and no move could lose it",
                        # #2062: the woodlouse's own last segment under that brass, back and underside
                        "tail_carapace": "the animal's last segment under the tail's brass: body, not a limb; it wounds where the casing cracks",
                        "tail_belly": "the soft underside of the animal's last segment: body, not a limb"},
    "escapement": {"left_thigh_train": "a gear train on the thigh, which stays when the shin breaks off at the knee", "right_thigh_train": "a gear train on the thigh, which stays when the shin breaks off at the knee"},
    # #2094: what the check named as limbs on the built models, each read against its plan.
    "foundry_keeper": {"crucible_foot": "the foot ring of the crucible it carries, a pot's foot and no limb of its own",
                       "left_forearm_flash": "casting flash on the forearm, which stays when the tongs break off below it",
                       "left_thigh_flash": "casting flash on the thigh, which stays when the shin breaks off at the knee",
                       "right_thigh_flash": "casting flash on the thigh, which stays when the shin breaks off at the knee"},
    "dread_rider": {"rider_tail": "the horse's tail: hair, which no blow breaks off; its legs are what break and throw the knight"},
    "hundredcar": {"cutter_arms": "the cutter's arms inside the maw, the works of its weak spot: the maw is struck through the open crown, and the six petals round it are what break"},
    # Plan 23 § Model: "He is flesh under the soot, so his legs and hands wound rather than crack, and his wounds weep
    # embers." His fight takes his ground away (the Span's bays), not his limbs: a leg through the floor brings him low.
    "kaplan": {**{f"{s}_{limb}": "flesh under the soot: it wounds and weeps embers, and never breaks off (plan 23)"
                  for s in ("left", "right") for limb in ("thigh", "upper_arm", "thumb_claw", "thumb_tip")},
               **{f"{s}_claw_{i}": "flesh under the soot: it wounds and weeps embers, and never breaks off (plan 23)"
                  for s in ("left", "right") for i in range(4)}},
}
# model: limb gaps held open under an issue: listed as todo, not failed. The issue says what is wanted.
LATER: dict[str, dict[str, str]] = {}
# model: limb zones that fall whole, with no stump left (a tentacle of gel, a strand), and why.
NO_STUMP: dict[str, dict[str, str]] = {}
# model: the Java sources holding its BossParts.Spec and its Limbs, for a boss whose fight exists.
FIGHTS = {
    "slag_regent": ["SlagRegentEntity.java"], "gale_orrery": ["GaleOrreryEntity.java", "OrreryRings.java", "OrreryBody.java"],
    "tolling_ring": ["TollingRingEntity.java", "TollingRingFrame.java"], "foundry_keeper": ["FoundryKeeperEntity.java"],
    "splinter_matriarch": ["matriarch/MatriarchBody.java", "matriarch/SplinterMatriarchEntity.java"],
    "splinterling": ["matriarch/SplinterlingParts.java"], "vohr_ym_terat": ["vohr/VohrBody.java"],
    "gleam_consort": ["consort/ConsortRig.java"], "escapement": ["escapement/EscapementRig.java"],
    "crucible_wyrm": ["wyrm/WyrmRig.java"], "arc_tyrant": ["tyrant/TyrantRig.java"],
    "mossback_engine": ["mossback/MossbackRig.java"], "thrummother": ["thrummother/ThrumRig.java"],
    # #2094: built fights whose model passes both checks. The others built since (Anu, the Dread Lich, Queen and Rider,
    # the Hundredcar, the Sapper Leviathan, the Crane Foreman, Kaplan) pass the parts check and join when their clips
    # are clear of themselves; the Iron Harrier joined with its rebake (talon and tail stumps, #3483).
    "ooze_regent": ["ooze/OozeRig.java", "ooze/OozeRegentEntity.java"],
    "concord_engine": ["concord/ConcordRig.java", "concord/ConcordEngineEntity.java"],
    "iron_harrier": ["harrier/HarrierRig.java", "harrier/IronHarrierEntity.java"],
    "selenarch": ["selenarch/SelenarchRig.java", "selenarch/SelenarchEntity.java"],
}
# A projectile, an add or a summoned piece, not a boss with a body to break: only checked for collisions.
ADDS = {"orrery_planet", "loose_storm", "tolling_bell", "egg_sac", "gel_cork"}
# The Act 9 trio's adds (#2101): one hit kills or downs each, so nothing on them breaks first.
ADDS |= {"plate_louse", "goad_hand", "rigger", "merlin"}
# The Thrummother's guard drones: small adds that die whole, with nothing to break off first (#3093).
ADDS |= {"thrummother_drone"}
# The Mossback's shed plate: a slab that lies where it fell, with nothing on it to break (#3096).
ADDS |= {"mossback_plate"}
# The Gleam Consort's gleamlets: small slimes with a prism in them that die whole and merge back into her (#3147).
ADDS |= {"gleamlet"}
# Overlap past what is allowed that still counts as none (a tenth of a pixel, unseen at any size): rounding, a graze.
EPS = 0.1


def materials_of(model: str) -> dict:
    """The model's materials: its boss's, with its own on top (a shot's, an add's)."""
    boss = next((b for b, ms in BOSSES.items() if model in ms), model)
    out: dict = {}
    for name in (boss, model):
        path = os.path.join(DRAFTS, name + ".materials.json")
        if os.path.exists(path):
            with open(path) as f:
                out.update(json.load(f))
    return out


def collisions(geo: dict, clips: dict, hide: set[str], tol: float, joint: float, step: float):
    """Yields (clip, bone a, bone b, worst depth past what is allowed, at, frames) for each pair a clip drives in."""
    body = Body(geo, hide, tol, joint)
    if not body.ok:
        return
    for name, clip in clips.items():
        hits: dict[tuple[int, int], list[tuple[float, float]]] = {}
        for t in np.arange(0.0, float(clip.get("animation_length", 0.0)) + 1e-6, step):
            ex = body.excess(body.matrices(pose_at(clip, float(t))))
            for p in np.nonzero(ex > EPS)[0]:
                a, b = sorted((int(body.owner[body.ii[p]]), int(body.owner[body.jj[p]])))
                hits.setdefault((a, b), []).append((float(t), float(ex[p])))
        for (a, b), seen in hits.items():
            t, worst = max(seen, key=lambda s: s[1])
            yield name.split(".")[-1], body.names[a], body.names[b], worst, t, len({s[0] for s in seen})


def java_zones(model: str) -> tuple[list[str] | None, dict[str, str]] | None:
    """The zones the boss's Java spec names (None when some are built in a loop, so can't be read here) and its
    declared limb losses (zone: kind, from its ``Limbs.builder()``), or None when it has no fight yet."""
    files = FIGHTS.get(model)
    if not files:
        return None
    text = "".join(open(os.path.join(JAVA, f)).read() for f in files if os.path.exists(os.path.join(JAVA, f)))
    calls = re.findall(r'Zone\.(weak|breaks)\(\s*([^,]+),\s*([^,)]+)(?:,\s*([^,)]+))?', text)
    zones = None
    if all(name.startswith('"') for _, name, _, _ in calls):  # a zone with no share of health never breaks: left out
        zones = [name.strip('"') for kind, name, _, share in calls
                 if kind == "weak" or share.strip().rstrip("F") not in ("0", "0.0")]
    losses: dict[str, str] = {}
    consts = dict(re.findall(r'\b([A-Z][A-Z0-9_]*)\s*=\s*"([^"]+)"', text))  # a zone named by a String constant
    for kind, args in re.findall(r'\.(legs|kneels|arm|held|tail)\(([^)]*)\)', text):
        # kneels: the two legs, then the moves it can't make on its knees
        names = [m[0] or consts[m[1]] for m in re.findall(r'"([^"]+)"|\b([A-Z][A-Z0-9_]*)\b', args) if m[0] or m[1] in consts]
        for zone in names if kind == "legs" else names[:2] if kind == "kneels" else names[:1]:
            losses[zone] = kind
    return zones, losses


def parts_report(model: str, geo: dict) -> list[str]:
    """What keeps the model from breaking apart in a fight, a line each (empty: nothing)."""
    out: list[str] = []
    spec = CRACKS.get(model)
    if spec is None:
        return [f"{model}: no crack zones (bosses.CRACKS): nothing on it can break"]
    names = {b["name"] for b in geo["bones"]}
    parents = {b["name"]: b.get("parent") for b in geo["bones"]}
    zones = spec["zones"]
    for z in zones:
        if z not in names:
            out.append(f"{model}: zone {z} has no bone")

    def under(bone: str, roots) -> str | None:
        b = bone
        while b is not None:
            if b in roots:
                return b
            b = parents.get(b)
        return None

    waived = {**NOT_LIMBS.get(model, {}), **LATER.get(model, {})}
    soft = still(geo, materials_of(model))  # stumps, crack slivers, and glow or gel shells over a limb
    limbs = [n for n in names if LIMB.search(n) and n not in soft]
    below = {parents.get(z) for z in zones}  # a limb breaks where a zone under it does (an arm at its tool)
    while None in below:
        below.discard(None)
    grown = set(below)
    for n in list(below):
        p = parents.get(n)
        while p is not None and p not in grown:
            grown.add(p)
            p = parents.get(p)
    bare = sorted({n for n in limbs if under(n, zones) is None and under(n, waived) is None and n not in grown})
    tops = [n for n in bare if parents.get(n) not in bare]
    for n in tops:
        out.append(f"{model}: limb {n} is not a crack zone, so it can't be broken off")
    limb_zones = [z for z in zones if z in names and LIMB.search(z)]
    for z in limb_zones:
        stump = z + "_stump"
        if z in NO_STUMP.get(model, {}):
            continue
        if stump not in names:
            out.append(f"{model}: limb zone {z} has no {stump}, so its loss leaves no wound")
        elif under(stump, [z]):
            out.append(f"{model}: {stump} sits under {z} and hides with it")
    fight = java_zones(model)
    if fight is not None:
        java, losses = fight
        if java is not None and sorted(set(java)) != sorted(set(zones)):
            missing = sorted(set(zones) - set(java))
            extra = sorted(set(java) - set(zones))
            if missing:
                out.append(f"{model}: crack zones the fight's spec lacks: {', '.join(missing)}")
            if extra:
                out.append(f"{model}: spec zones with no crack zone: {', '.join(extra)}")
        for z in limb_zones:
            if z not in losses:
                out.append(f"{model}: losing {z} costs the fight nothing (no Limbs.Loss)")
    return out


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--only", action="append", default=[], help="models to check (default every boss model)")
    ap.add_argument("--collide", action="store_true", help="only the self-collision check")
    ap.add_argument("--parts", action="store_true", help="only the destructible / limb-loss check")
    ap.add_argument("--drops", action="store_true", help="only the drop manifest check (boss_drops.py)")
    ap.add_argument("--tol", type=float, default=1.0, help="model pixels deeper than at rest to let pass")
    ap.add_argument("--joint", type=float, default=0.5, help="share of the thicker cube two bones at a joint may dig")
    ap.add_argument("--step", type=float, default=0.05)
    ap.add_argument("-v", "--verbose", action="store_true", help="every overlapping frame count too")
    args = ap.parse_args()
    both = not args.collide and not args.parts and not args.drops
    models = [m for ms in BOSSES.values() for m in ms if not args.only or m in args.only]
    if args.drops and not (args.collide or args.parts):
        models = []  # the drop check alone needs no model
    problems = 0
    fought = {m for boss, ms in BOSSES.items() if any(f in FIGHTS for f in ms) for m in ms}
    todo = 0
    for model in models:
        mark = "" if model in fought else "todo: "
        for bone, issue in LATER.get(model, {}).items():
            print(f"todo: {model}: limb {bone} can't be broken off yet ({issue})")
            todo += 1
        written = os.path.join(ASSETS, "geo", "entity", model + ".geo.json")
        if not os.path.exists(written):
            print(f"todo: {model}: not written to the mod yet (bosses.py --only {model})")
            todo += 1
            continue
        with open(written) as f:
            geo = json.load(f)["minecraft:geometry"][0]
        with open(os.path.join(ASSETS, "animations", "entity", model + ".animation.json")) as f:
            clips = json.load(f)["animations"]
        if (both or args.parts) and model not in ADDS:
            for line in parts_report(model, geo):
                print(mark + line)
                problems += not mark
                todo += bool(mark)
        if both or args.collide:
            hits = sorted(collisions(geo, clips, still(geo, materials_of(model), bodiless(model)), args.tol, args.joint, args.step),
                          key=lambda h: (h[0], -h[3]))
            for clip, a, b, worst, t, frames in hits:
                # Only the documented Escapement exceptions are deferred; other skipped clips still fail.
                mark = "todo: " if model == "escapement" and clip in UNCLIP_SKIP.get(model, set()) else ("" if model in fought else "todo: ")
                extra = f" ({frames} frames)" if args.verbose else ""
                print(f"{mark}{model} {clip}: {a} x {b} {worst:.1f} px too deep at {t:.2f}s{extra}")
                problems += not mark
                todo += bool(mark)
    if both or args.drops:
        lost, held = drop_report(args.only or None)
        for line in lost:
            print(line)
        for line in held:
            print("todo: " + line)
        problems += len(lost)
        todo += len(held)
    print(f"{problems} problems and {todo} todo in {len(models)} models" + (" and the drop manifests" if both or args.drops else ""))
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
