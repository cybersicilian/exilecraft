#!/usr/bin/env python3
"""Does every boss model have a body, parts, a rig and the clips its fight needs (Ian, 2026-12-09: "make sure that
these models have body parts and animations and rigs etc.")?

    python3 tools/textures/boss_coverage.py [--only MODEL ...] [--json OUT]

For every boss with a model in Exile Frontier (built or new: ``boss_audit.ROSTER`` and every ``bosses.BOSSES`` boss
whose geo is in the mod) it lists the gaps, by group:

- **rig**: a far limb bone (a forearm, hand, shin, foot, claw, jaw: ``DISTAL``) hung straight off the root or the body
  with no limb above it, so it swings from the wrong place; a limb (``PROXIMAL``: an arm, leg, thigh) of one bone, with
  no joint below it; a model of many bones nested no deeper than two.
- **parts**: a major bone (head, arm, leg, tail, wing, neck: ``MAJOR``, the top of each chain) with no ``BossParts``
  zone or hitbox on it or under it; a breakable limb zone with no ``<zone>_stump`` in the shipped geo; legs with no
  wounded gait (``boss_audit.GAIT`` clips, or a limp).
- **clips**: idle; a walk or other way of moving (unless its ``MOVEMENT_SPEED`` is 0); a summon; a death; a hurt or
  stagger; each move its plan's Animations table names; its own finisher clips (``finisher_mark``, ``_seize``,
  ``_kill``, ``_break``, ``boss_drafts/boss_finishers.py``).
- **wiring**: a ``MODELS`` entry in the geo viewer.

The zones are the fight's Java (``Zone.*("name"`` and ``Hitbox.of("bone"``) and ``bosses.CRACKS``. A boss's Java is
its ``boss_audit.ROSTER`` globs, else every class naming the model, with its package. Stdlib only; ``boss_audit.py``
shows the result as its **coverage** column and the gallery shows it with the other marks.
"""
from __future__ import annotations

import argparse
import json
import re
from pathlib import Path

import boss_audit as B

DISTAL = re.compile(r"(^|_)(forearm|fore|hand|fist|shin|foot|hoof|paw|tibia|claw|claws|talon|talons|jaw)(_|$|\d)")
PROXIMAL = re.compile(r"(^|_)(arm|leg|thigh|femur)(_|$|\d)")
MAJOR = re.compile(r"(^|_)(head|skull|mask|arm|arms|leg|legs|thigh|femur|tail|wing|neck)(_|$|\d)")
JAW, HEADS = re.compile(r"(^|_)jaw(_|$|\d)"), re.compile(r"(^|_)(head|skull)(_|$|\d)")
LEGGED = re.compile(r"(^|_)(leg|thigh|femur|shin|tibia|foot|hoof)(_|$|\d)")
SKIP = re.compile(r"_stump$|_crack\d*$|_glow|_glint|_flash|_patina|_rivets?|_band|fuzz|mesh|vein|_trim|_rim")
MOVE = {"walk", "run", "stride", "drift", "crawl", "roll", "fly", "flight", "hover", "swim", "glide", "slither",
        "march", "scuttle", "skitter", "creep", "stalk", "lope", "trot", "gallop", "advance", "surge", "rove", "float"}
HURT = {"hurt", "stagger", "staggered", "flinch", "stun", "stunned", "recoil", "reel", "knockback", "dazed", "struck",
        "hit", "wince", "jolt", "rock", "stagger_left", "stagger_right"}
SUMMON = {"summon", "rise", "arrive", "arrival", "wake", "descend", "emerge", "couple", "reveal", "intro", "awaken"}
FINISHER = ("finisher_mark", "finisher_seize", "finisher_kill", "finisher_break")
GROUPS = ("rig", "parts", "clips", "wiring")


# model: bones that are props, not body (a femur and a skull afloat in the Ooze Regent's gel).
PROPS = {"ooze_regent": {"femur", "skull", "pick_head"}}
_JAVA: dict[Path, str] = {}


def bosses() -> list[str]:
    """Every boss with a model in the mod: the audited roster, then the rest of bosses.BOSSES and the README ladder."""
    import sys
    sys.path.insert(0, str(B.VIEWER))
    from build_index import ladder
    out = list(B.ROSTER)
    out += [b for b in list(B.BOSS_DATA["BOSSES"]) + list(ladder())
            if b not in out and (B.ASSETS / f"geo/entity/{b}.geo.json").exists()]
    return list(dict.fromkeys(out))


def sources() -> dict[Path, str]:
    if not _JAVA:
        _JAVA.update({f: f.read_text() for f in B.JAVA.rglob("*.java") if not f.name.endswith("GameTest.java")})
    return _JAVA


def java_for(model: str) -> str:
    if model in B.ROSTER and B.ROSTER[model][1]:
        return B.java_text(B.ROSTER[model][1])
    src, files = sources(), set()
    for f, text in src.items():
        if f'"{model}"' in text:
            files |= ({g for g in src if g.parent == f.parent} if f.parent.parent == B.BOSS_JAVA else {f})
    return "\n".join(src[f] for f in sorted(files))


def plan_of(model: str) -> Path | None:
    if model in B.ROSTER:
        return B.PLANS / B.ROSTER[model][0]
    hits = sorted(B.PLANS.glob(f"[0-9][0-9]-{model.replace('_', '-')}.md"))
    return hits[0] if hits else None


def speed_of(java: str) -> float | None:
    hit = re.search(r"MOVEMENT_SPEED,\s*([\w.]+)\)", java)
    if not hit:
        return None
    v = hit.group(1)
    if not re.match(r"[\d.]+$", v):
        c = re.search(rf"\b{re.escape(v)}\s*=\s*([\d.]+)F?", java)
        v = c.group(1) if c else ""
    return float(v) if v else None


def coverage(model: str, java: str | None = None) -> dict[str, list[str]]:
    """Each group's gaps, plain words; empty lists where it is whole."""
    gaps: dict[str, list[str]] = {g: [] for g in GROUPS}
    geo_path = B.ASSETS / f"geo/entity/{model}.geo.json"
    if not geo_path.exists():
        return {**gaps, "rig": ["no model in the mod"]}
    geo = json.loads(geo_path.read_text())["minecraft:geometry"][0]
    bones = {b["name"]: b for b in geo["bones"]}
    parents = {n: b.get("parent") for n, b in bones.items()}
    kids: dict[str, list[str]] = {}
    for n, p in parents.items():
        kids.setdefault(p, []).append(n)

    def up(n):
        out = []
        while parents.get(n) is not None:
            n = parents[n]
            out.append(n)
        return out

    def under(n):
        out, todo = [], [n]
        while todo:
            x = todo.pop()
            out.append(x)
            todo += kids.get(x, [])
        return out

    live = [n for n in bones if not SKIP.search(n) and n not in PROPS.get(model, ())]
    roots = {n for n in bones if parents[n] is None}
    flat = [n for n in live if DISTAL.search(n) and not any(PROXIMAL.search(a) or DISTAL.search(a) for a in up(n))
            and len(up(n)) <= 2 and not (JAW.search(n) and up(n) and HEADS.search(up(n)[0]))]  # a jaw hangs off its head
    if flat:
        gaps["rig"].append(f"{len(flat)} far limb bones hung off the body: {', '.join(sorted(flat)[:5])}")
    single = [n for n in live if PROXIMAL.search(n) and not DISTAL.search(n)
              and not any(b.get("cubes") for k in kids.get(n, []) for b in [bones[k]] if not SKIP.search(k))
              and not any(PROXIMAL.search(a) for a in up(n))]
    if single:
        gaps["rig"].append(f"{len(single)} limbs of one bone, no joint: {', '.join(sorted(single)[:5])}")
    depth = max((len(up(n)) for n in bones), default=0)
    if len(bones) > 20 and depth < 2:
        gaps["rig"].append(f"{len(bones)} bones nested only {depth} deep")
    del roots

    java = java_for(model) if java is None else java
    cracks = B.BOSS_DATA["CRACKS"].get(model, {}).get("zones", [])
    consts = dict(re.findall(r"\b([A-Z][A-Z_0-9]*)\s*=\s*\"(\w+)\"", java))  # THORAX = "thorax"
    named = lambda pat: {consts.get(v, v) for v in re.findall(pat, java)}
    zones = named(r"Zone\.\w+\(\s*\"?(\w+)") | set(cracks)
    hitboxes = named(r"Hitbox\.of\(\s*\"?(\w+)")
    marked = zones | hitboxes
    if "BossParts.Spec" not in java and "partSpec()" not in java:
        gaps["parts"].append("no BossParts.Spec in its fight")
    majors = [n for n in live if MAJOR.search(n) and not any(MAJOR.search(a) for a in up(n))]
    bare = [n for n in majors if not marked & set(under(n))]
    if bare:
        gaps["parts"].append(f"{len(bare)} major bones with no zone: {', '.join(sorted(bare)[:6])}")
    limb_re = re.compile(r"(^|_)(leg|legs|arm|arms|claw|claws|hand|foot|tail|wing|femur|forearm|fore|thigh|shin|tibia)(_|$|\d)")
    nostump = [z for z in sorted(zones) if limb_re.search(z) and z in bones and f"{z}_stump" not in bones]
    if nostump:
        gaps["parts"].append(f"breakable limbs with no stump: {', '.join(nostump[:6])}")
    clips = B.load_anim(model)
    names = set(clips)
    if any(LEGGED.search(n) for n in live) and not any(B.GAIT.match(c) or re.search(r"limp|lame", c) for c in names):
        gaps["parts"].append("legs, but no wounded gait (kneel, hobble, limp)")

    if not clips:
        gaps["clips"].append("no clips")
    else:
        if not any(c.startswith(("idle", "glide", "hover", "float", "bob")) for c in names):
            gaps["clips"].append("no idle")
        speed = speed_of(java)
        if speed != 0.0 and not names & MOVE and not any(c.startswith(tuple(MOVE)) for c in names):
            gaps["clips"].append("no walk or other way of moving")
        if not names & SUMMON:
            gaps["clips"].append("no summon")
        if "death" not in names and not any(c.startswith("death") for c in names):
            gaps["clips"].append("no death")
        if not names & HURT and not any(c.startswith(("hurt", "stagger", "flinch", "stun")) for c in names):
            gaps["clips"].append("no hurt or stagger")
        plan = plan_of(model)
        if plan and plan.exists():
            missing = [c for c in B.plan_clips(plan) if c not in names]
            if missing:
                gaps["clips"].append(f"{len(missing)} plan moves unbaked: {', '.join(missing[:6])}")
        if not all(f in names for f in FINISHER):
            gaps["clips"].append("no finisher clips of its own")
    if model not in B.viewer_models():
        gaps["wiring"].append("no viewer MODELS entry")
    return gaps


def mark(gaps: dict[str, list[str]]) -> tuple[str, str]:
    """boss_audit's mark for the coverage column: whole, a group or two short, or worse."""
    short = [g for g in GROUPS if gaps[g]]
    note = "; ".join(f"{g}: " + ", ".join(gaps[g]) for g in short) or "body, parts, clips and wiring whole"
    return (B.OK if not short else B.PART if len(short) <= 2 and not gaps["rig"] else B.NO), note


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--only", nargs="*", default=[])
    ap.add_argument("--json", type=Path)
    ap.add_argument("--md", action="store_true", help="print the audit doc's coverage table")
    args = ap.parse_args()
    out = {m: coverage(m) for m in bosses() if not args.only or m in args.only}
    if args.json:
        args.json.write_text(json.dumps(out, indent=1) + "\n")
    if args.md:
        print("| Boss | " + " | ".join(GROUPS) + " |\n|---|" + "---|" * len(GROUPS))
        for m, g in out.items():
            print(f"| {m} | " + " | ".join("; ".join(g[k]) or "✓" for k in GROUPS) + " |")
        return
    for m, g in out.items():
        mk, note = mark(g)
        print(f"{m:20s} {mk:8s} {note}")


if __name__ == "__main__":
    main()
