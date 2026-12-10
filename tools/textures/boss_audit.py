#!/usr/bin/env python3
"""Audit every boss model against the pipeline in docs/bosses/README.md, the checks a script can make.

    python3 tools/textures/boss_audit.py [--json OUT] [--collide FILE] [--ground DIR] [--anim FILE] [--only MODEL ...]

For each boss with a model in the mod (``ROSTER``) it reads the files the README's steps leave behind and marks each
check ``✓``, ``partial`` or ``✗`` with a short note:

- **model**: geo, skin and ``_glowmask`` under Exile Frontier's assets.
- **clips**: the plan's ``## Animations`` table against the baked clips (names only), and a summon and a death.
- **effects**: every move clip (no loops, no wounded-gait clips) has baked particle or sound keyframes.
- **particles**: its own set (``boss_particles/<boss>.json``) and no vanilla particle left in its baked clips.
- **shots**: its own projectile models (``bosses.SHOTS``), where its plan throws something (``THROWS``).
- **cracks**: a ``bosses.CRACKS`` entry and a ``_cracks.png``.
- **parts**: fight code with a ``BossParts.Spec``; ``Limbs`` declared (and a kneel or fall gait for a biped).
- **omen**, **finisher**, **epithet**, **tag** (``#exile_core:boss_fights``), **relic** (``gen_gun_forms.RELICS``),
  **viewer** (an entry in the geo viewer's ``MODELS``).
- **coverage** (``boss_coverage.py``): rig depth, body parts, the clip set and wiring, the gaps by group.
- **anim** (``anim_audit.py --json``, ``--anim``): its motion findings (slides, pops, seams, weight, ground, joints,
  balance) and cohesion outliers.
- **ground** and **collide** read the saved output of ``anim.py --ground`` (one ``<model>.txt`` a model in DIR) and
  of ``boss_checks.py`` (FILE), since both take minutes; without them those columns say ``n/a``.

What no script can judge (the art against Ian's bar, the fight against its plan's slices) is written by hand in
``docs/bosses/audit-<date>.md``. The geo viewer's gallery (``geo_viewer/build_index.py``) shows this audit's marks.
Reads only; needs no numpy.
"""
from __future__ import annotations

import argparse
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TEX = ROOT / "tools/textures"
ASSETS = ROOT / "mods/exile-frontier/src/main/resources/assets/exile_frontier"
JAVA = ROOT / "mods/exile-frontier/src/main/java/com/cybersicilian/exile_frontier"
BOSS_JAVA = JAVA / "boss"
PLANS = ROOT / "docs/bosses"
TAG = ROOT / "mods/exile-frontier/src/main/resources/data/exile_core/tags/entity_type/boss_fights.json"
RELICS = ROOT / "mods/exile-tinkers/tools/gen_gun_forms.py"
VIEWER = TEX / "geo_viewer"
OK, PART, NO, NA = "✓", "partial", "✗", "n/a"

# model: (plan file, the Java it fights with: a package under boss/ or file-name prefixes in boss/ itself)
ROSTER: dict[str, tuple[str, list[str]]] = {
    "tolling_ring": ("01-tolling-ring.md", ["TollingRing", "TollingBell"]),
    "ooze_regent": ("02-ooze-regent.md", ["ooze/"]),
    "splinter_matriarch": ("03-splinter-matriarch.md", ["matriarch/"]),
    "thrummother": ("04-thrummother.md", ["thrummother/"]),
    "mossback_engine": ("05-mossback-engine.md", ["mossback/"]),
    "foundry_keeper": ("06-foundry-keeper.md", ["FoundryKeeper", "Keeper", "Whirligigs", "CastCopy"]),
    "slag_regent": ("07-slag-regent.md", ["SlagRegent", "Regent", "MoltenGlob", "FlueJet"]),
    "gale_orrery": ("08-gale-orrery.md", ["GaleOrrery", "Orrery", "LooseStorm"]),
    "sapper_leviathan": ("13-sapper-leviathan.md", []),
    "siege_loom": ("13-siege-loom.md", []),
    "cannon_walker": ("14-cannon-walker.md", []),
    "crane_foreman": ("14-crane-foreman.md", []),
    "drill_abbot": ("15-drill-abbot.md", []),
    "iron_harrier": ("15-iron-harrier.md", []),
    "kaplan": ("23-kaplan.md", ["kaplan/"]),
    "vohr_ym_terat": ("24-vohr-ym-terat.md", ["vohr/"]),
    "concord_engine": ("25-concord-engine.md", []),
    "selenarch": ("26-selenarch.md", ["selenarch/"]),
}
# The three retired by Ian's card (2026-12-03) and the coupling built from them: kept, but not on the ladder.
RETIRED = {"siege_loom", "cannon_walker", "drill_abbot", "concord_engine"}
# model: what its plan has it throw, where that wants a projectile model of its own (README step 4, #2065).
THROWS: dict[str, str] = {
    "slag_regent": "globs, flue jets", "splinter_matriarch": "venom, web, shards", "ooze_regent": "gel spit",
    "mossback_engine": "cogs", "foundry_keeper": "the cast copy", "selenarch": "regolith slabs",
    "kaplan": "coal lobs, thrown cages, embers", "cannon_walker": "shells, mortars, star shells",
    "crane_foreman": "the wrecking ball, the bucket's spoil", "sapper_leviathan": "retched spoil",
    "drill_abbot": "spoil throws", "iron_harrier": "the grapnel", "gale_orrery": "planets, the loose storm",
    "concord_engine": "the Walker's shells, the Loom's shuttles",
}
# The overhaul list from the hand-judged audit (docs/bosses/audit-2026-12-09.md), worst first: (model, what to redo,
# its issue). The gallery shows each boss's place on it. Re-rank here when the doc is redone.
OVERHAUL: list[tuple[str, str, int | None]] = [
    ("foundry_keeper", "Reads as the Slag Regent: redraw its silhouette, ramps, glow, particles and props apart; "
     "103 cubes on a 256 sheet; the Great Casting unbuilt", None),
    ("kaplan", "Fight is slice 1 (Felling Stroke only); 21 plan moves unbaked; clips sink 21-30 px; grip clips "
     "unclipped (2458 pairs); no Limbs, omen or finisher", 2202),
    ("thrummother", "No effects on any clip, only the shard cracks (no leg zones or limbs), clips sink 11-24 px, "
     "no finisher; a flat, lumpy low-fidelity bee", 3093),
    ("selenarch", "Model is a box on four posts, not a colossal ram; not in #boss_fights", 3094),
    ("splinter_matriarch", "No Dissonant phase, Hollow, Pluck or Restring; no omen or summon clip; spindly 127-cube "
     "model on a 256 sheet", 2048),
    ("slag_regent", "358 self-collision pairs in the wounded gaits; pummel sinks 30 px; the cut slag wave still runs; "
     "dampers, Tapping and Bellows unbuilt", 3095),
    ("sapper_leviathan", "No fight; sweep, rear and coil sink 60-250 px; reads as a pipe at rest", 2999),
    ("mossback_engine", "790 self-collision pairs (plate bands); lock sinks 75 px; leg losses undeclared; no Rolled",
     3096),
    ("crane_foreman", "No fight; summon drives the chassis through the mast (51 px); heads sink 30-90 px", 3000),
    ("iron_harrier", "No fight; clips sink 22-38 px; talons and tail have no stumps; scaffold-like from below", 3001),
    ("vohr_ym_terat", "Shadow reap sinks 21 px; no Dissonant encore, Hollow counter or finisher", 2069),
    ("ooze_regent", "Subsume, expel and gape sink 22-28 px; finisher unwired; no relic", 3023),
    ("tolling_ring", "Fight spec lacks its 20 crack zones (boss_checks fails); Sympathy, Falter and Chords unbuilt",
     3097),
    ("gale_orrery", "Fight spec lacks its 29 crack zones (boss_checks fails); downdraft clip", 3098),
    ("concord_engine", "Retired trio's coupling: vanilla particles, 2329 collision pairs; re-plan or remove", 2074),
    ("cannon_walker", "Retired (2026-12-03): vanilla particles, 454 collision pairs; remove or rework", 2074),
    ("drill_abbot", "Retired (2026-12-03): vanilla particles, 170 collision pairs; remove or rework", 2074),
    ("siege_loom", "Retired (2026-12-03): vanilla particles, 711 collision pairs; remove or rework", 2074),
]
# Shots that are entities with a model but not in bosses.SHOTS (they are adds, or built another way).
OTHER_SHOTS = {"mossback_engine": ["mossback_cog"], "selenarch": ["selenarch_slab"],
               "gale_orrery": ["orrery_planet", "loose_storm"]}
# Wounded-gait clips (kneel.py, gait.py): poses, not moves, so they need no effects of their own.
GAIT = re.compile(r"^(kneel|hobble|brace|crutch)(_left|_right)?$|^(topple|downed|push_up|prone|crawl|lie|trail|drag)$")


def literal_dicts(path: Path, names: set[str]) -> dict[str, dict]:
    """``NAME = {...}`` and ``NAME["key"] = value`` statements of a module, evaluated as literals only (no import,
    so no numpy or scipy), for ``bosses.py``'s BOSSES, CRACKS and SHOTS."""
    import ast
    out: dict[str, dict] = {n: {} for n in names}
    for node in ast.parse(path.read_text()).body:
        if not isinstance(node, (ast.Assign, ast.AnnAssign)):
            continue
        target = node.targets[0] if isinstance(node, ast.Assign) else node.target
        try:
            value = ast.literal_eval(node.value) if node.value is not None else None
        except ValueError:
            value = _soft_eval(node.value)
        if isinstance(target, ast.Name) and target.id in names and isinstance(value, dict):
            out[target.id].update(value)
        elif isinstance(target, ast.Subscript) and isinstance(target.value, ast.Name) and target.value.id in names:
            key = target.slice
            if isinstance(key, ast.Constant) and value is not None:
                out[target.value.id][key.value] = value
    return out


def _soft_eval(node):
    """A literal with list sums and simple comprehensions in it (CRACKS' zone lists): evaluated with no names bound."""
    import ast
    try:
        return eval(compile(ast.Expression(node), "<bosses>", "eval"), {"__builtins__": {"range": range}}, {})
    except Exception:  # noqa: BLE001 - anything it can't evaluate is simply skipped
        return None


BOSS_DATA = literal_dicts(TEX / "bosses.py", {"BOSSES", "CRACKS", "SHOTS"})


def plan_clips(plan: Path) -> list[str]:
    """Clip names in the first column of the plan's ``## Animations`` table."""
    text = plan.read_text()
    m = re.search(r"^## Animations\n(.*?)(?=^## )", text, re.S | re.M)
    names: list[str] = []
    for line in (m.group(1) if m else "").splitlines():
        if not line.startswith("|") or line.startswith("| ---"):
            continue
        cell = line.split("|")[1].strip()
        if cell.lower() in {"name", "clip", "animation"}:
            continue
        cell = re.sub(r"\(.*?\)", "", cell).replace("`", "")
        for piece in re.split(r"[,/]|\band\b", cell):
            tok = "_".join(w.split(".")[-1] for w in piece.lower().split())
            if re.fullmatch(r"[a-z][a-z0-9_]*", tok) and tok not in {"hurt", "animation"}:
                names.append(tok)
    return list(dict.fromkeys(names))


def load_anim(model: str) -> dict[str, dict]:
    path = ASSETS / f"animations/entity/{model}.animation.json"
    if not path.exists():
        return {}
    return {k.split(".")[-1]: v for k, v in json.loads(path.read_text())["animations"].items()}


def java_text(globs: list[str]) -> str:
    parts = []
    for g in globs:
        files = (BOSS_JAVA / g).glob("*.java") if g.endswith("/") else BOSS_JAVA.glob(f"{g}*.java")
        parts += [f.read_text() for f in sorted(files) if not f.name.endswith("GameTest.java")]
    return "\n".join(parts)


def viewer_models() -> set[str]:
    keys: set[str] = set()
    for js in VIEWER.glob("*.js"):
        text = js.read_text()
        keys |= set(re.findall(r"^\s*MODELS\.(\w+)\s*=", text, re.M))
        keys |= set(re.findall(r"^\s{2}(\w+):\s*\{\s*(?:\.\.\.PLAIN|transition)", text, re.M))
        if js.name == "models.js":  # EXTRA's entries, merged into MODELS
            keys |= set(re.findall(r"^\s{2}(\w+):\s*\{", text, re.M))
    return keys


def collide_counts(path: Path | None) -> dict[str, tuple[int, int, float, str]]:
    """model: (pairs, clips, deepest px, the deepest line) from saved boss_checks.py output."""
    if not path or not path.exists():
        return {}
    rows: dict[str, list[tuple[str, float, str]]] = {}
    for line in path.read_text().splitlines():
        m = re.match(r"(?:todo: )?(\w+) (\w+): .* ([\d.]+) px too deep", line)
        if m:
            rows.setdefault(m.group(1), []).append((m.group(2), float(m.group(3)), line.replace("todo: ", "")))
    return {k: (len(v), len({c for c, _, _ in v}), max(d for _, d, _ in v), max(v, key=lambda r: r[1])[2])
            for k, v in rows.items()}


# Clips meant to go below the floor: a summon rising out of it, a burrow, a dive, a fall through a cut bay.
UNDER = re.compile(r"summon|dive|burrow|tunnel|dig|descent|surface|erupt|fall|low_|haul_|climb|rise|drop|death|breach")
SINK = 4.0
"""Model pixels below the rest pose's lowest corner past which a clip on the floor is sinking into it (a quarter
block); floating is left alone, since flyers and hangers leave the floor on purpose."""


def parts_findings(path: Path | None) -> dict[str, list[str]]:
    """model: what boss_checks.py's destructible check found (a limb that isn't a zone, a zone with no stump, a spec
    that lacks crack zones), from its saved output."""
    out: dict[str, list[str]] = {}
    if not path or not path.exists():
        return out
    for line in path.read_text().splitlines():
        m = re.match(r"(?:todo: )?(\w+): (limb .*|crack zones .*|no crack zones.*|.*spec.*)$", line)
        if m and "too deep" not in line:
            out.setdefault(m.group(1), []).append(m.group(2))
    return out


def ground_counts(folder: Path | None, model: str) -> tuple[int, list[tuple[str, float]]] | None:
    """(clips, [(clip, px it sinks)] for each clip past SINK that is not meant to go under) from anim.py --ground."""
    if not folder or not (folder / f"{model}.txt").exists():
        return None
    rows = []
    for line in (folder / f"{model}.txt").read_text().splitlines():
        m = re.match(r"(\w+)\s+sinks\s+(-?[\d.]+)", line)
        if m:
            rows.append((m.group(1), -float(m.group(2))))
    deep = sorted(((c, d) for c, d in rows if d > SINK and not UNDER.search(c)), key=lambda r: -r[1])
    return len(rows), deep


def anim_mark(model: str, anim: dict | None) -> tuple[str, str]:
    """The motion audit's counts (``anim_audit.py --json``) as a mark: clean, a few findings, or many."""
    r = (anim or {}).get(model)
    if r is None:
        return NA, "not run"
    counts = {k: v for k, v in r["counts"].items() if k != "start" and v}
    n = sum(counts.values()) + len(r["cohesion"].get("flags", []))
    worst = max(r["clips"].items(), key=lambda kv: kv[1]["score"], default=(None, None))
    note = ", ".join(f"{v} {k}" for k, v in counts.items()) or "clean"
    if r["cohesion"].get("flags"):
        note += "; " + "; ".join(r["cohesion"]["flags"])
    if worst[0] and worst[1]["score"] > 0:
        note += f"; worst {worst[0]} ({worst[1]['score']:.0f})"
    return (OK if n == 0 else PART if n <= 12 else NO), note


def audit(model: str, collide: dict, ground: Path | None,
          findings: dict[str, list[str]] | None = None, anim: dict | None = None) -> dict[str, tuple[str, str]]:
    plan_file, globs = ROSTER[model]
    plan = PLANS / plan_file
    tex = ASSETS / "textures/entity"
    r: dict[str, tuple[str, str]] = {}
    have = [(ASSETS / f"geo/entity/{model}.geo.json").exists(), (tex / f"{model}.png").exists(),
            (tex / f"{model}_glowmask.png").exists()]
    r["model"] = (OK if all(have) else PART if have[0] else NO,
                  "geo, skin, glowmask" if all(have) else "missing " + ", ".join(
                      n for n, h in zip(("geo", "skin", "glowmask"), have) if not h))
    clips = load_anim(model)
    want = plan_clips(plan)
    missing = [c for c in want if c not in clips]
    ends = [c for c, alias in (("summon", {"summon", "rise", "arrive", "arrival"}), ("death", {"death"}))
            if not alias & clips.keys()]
    mark = OK if not missing and not ends else PART if clips else NO
    note = f"{len(clips)} clips; plan names {len(want)}"
    if missing:
        note += f"; not baked: {', '.join(missing[:8])}{' …' if len(missing) > 8 else ''}"
    if ends:
        note += f"; no {' or '.join(ends)}"
    r["clips"] = (mark, note)
    moves = [n for n, c in clips.items() if c.get("loop") is not True and not GAIT.match(n)]
    bare = [n for n in moves if not c_has_fx(clips[n])]
    r["effects"] = (OK if moves and not bare else PART if len(bare) < len(moves) else NO,
                    f"{len(moves) - len(bare)}/{len(moves)} moves" + (f"; none on {', '.join(bare[:6])}" if bare else ""))
    vanilla = sorted({e["effect"].split("{")[0] for c in clips.values()
                      for e in _effects(c) if not e.get("effect", "").startswith("exile_frontier:")})
    own = (ASSETS / f"boss_particles/{model}.json").exists()
    r["particles"] = (OK if own and not vanilla else PART if own else NO,
                      ("own set" if own else "no set") + (f"; vanilla left: {', '.join(vanilla[:5])}" if vanilla else ""))
    shots = BOSS_DATA["SHOTS"].get(model, []) + OTHER_SHOTS.get(model, [])
    if model in THROWS:
        r["shots"] = (OK if shots else NO, (", ".join(shots) or "none") + f" (plan throws {THROWS[model]})")
    else:
        r["shots"] = (NA, "throws nothing")
    zones = BOSS_DATA["CRACKS"].get(model, {}).get("zones", [])
    crk = (tex / f"{model}_cracks.png").exists()
    r["cracks"] = (OK if zones and crk else PART if zones or crk else NO,
                   f"{len(zones)} zones" + ("" if crk else ", no crack map"))
    java = java_text(globs)
    spec = "BossParts.Spec" in java or "partSpec()" in java
    limbs = "Limbs.declare" in java or "Limbs.builder" in java
    gait = ".kneels(" in java or ".falls(" in java
    found = (findings or {}).get(model, [])
    limbed = any(re.search(r"leg|arm|shin|claw|tail|wing|talon|thigh", z) for z in zones)
    if not java:
        r["parts"] = (NO, "no fight code" + (f"; {len(found)} parts findings" if found else ""))
    else:
        whole = spec and (limbs or not limbed) and not found
        r["parts"] = (OK if whole else PART if spec else NO,
                      ("spec" if spec else "no spec") + (", Limbs" if limbs else ", no Limbs" if limbed else "")
                      + (", kneel/fall gait" if gait else "")
                      + (f"; boss_checks: {found[0][:80]}" + (f" (+{len(found) - 1})" if len(found) > 1 else "")
                         if found else ""))
    omen_list = _omen_list()
    summon = re.search(r"boolean playSummon\(", java) is not None
    r["omen"] = (OK if summon and model in omen_list else PART if summon or model in omen_list else NO,
                 ("playSummon" if summon else "no playSummon") + (", in omen tab" if model in omen_list else ""))
    fin = (BOSS_JAVA / "BossFinishers.java").read_text()
    fin_code = f'"{model}"' in fin or model.upper() in fin or "Finisher" in java and "BossFinisher.Spec" in java
    fin_doc = _finisher_row(model)
    r["finisher"] = (OK if fin_code else PART if fin_doc else NO,
                     ("built" if fin_code else "planned only") + (f": {fin_doc}" if fin_doc else ""))
    ep = _epithet(model)
    r["epithet"] = (OK if ep else NO, ep or "none")
    tagged = f"exile_frontier:{model}" in TAG.read_text()
    r["tag"] = (OK if tagged else NA if not java else NO, "listed" if tagged else "not listed")
    relic = re.search(rf'\("(\w+)", "\w+", "exile_frontier:{model}"', RELICS.read_text())
    r["relic"] = (OK if relic else NO, relic.group(1) if relic else "none")
    r["viewer"] = (OK if model in viewer_models() else NO, "MODELS entry" if model in viewer_models() else "none")
    import boss_coverage  # it reads this module's tables, so it is loaded once they are
    r["coverage"] = boss_coverage.mark(boss_coverage.coverage(model, java))
    r["anim"] = anim_mark(model, anim)
    g = ground_counts(ground, model)
    r["ground"] = (NA, "not run") if g is None else (
        OK if not g[1] else PART if g[1][0][1] < 12 else NO,
        f"{len(g[1])}/{g[0]} clips sink past {SINK:g} px" + (
            ": " + ", ".join(f"{c} {d:.0f}" for c, d in g[1][:5]) if g[1] else ""))
    if collide:
        c = collide.get(model)
        r["collide"] = (OK, "clean") if not c else (
            PART if c[2] < 6 else NO, f"{c[0]} pairs in {c[1]} clips, worst {c[2]:.1f} px")
    else:
        r["collide"] = (NA, "not run")
    return r


def c_has_fx(clip: dict) -> bool:
    return bool(clip.get("particle_effects") or clip.get("sound_effects"))


def _effects(clip: dict) -> list[dict]:
    out = []
    for v in (clip.get("particle_effects") or {}).values():
        out += v if isinstance(v, list) else [v]
    return out


def _omen_list() -> set[str]:
    text = (JAVA / "registry/FrontierRegistries.java").read_text()
    m = re.search(r"An omen for each boss.*?List\.of\((.*?)\)", text, re.S)
    return {n.strip().lower() for n in m.group(1).split(",")} if m else set()


def _name_words(model: str) -> str:
    return {"vohr_ym_terat": "Vohr Ym Terat", "kaplan": "Kaplan"}.get(model, model.replace("_", " ").title())


def _finisher_row(model: str) -> str:
    for line in (PLANS / "finishers.md").read_text().splitlines():
        if line.startswith("|") and _name_words(model).lower() in line.lower():
            m = re.search(r"\*\*([^*]+)\*\*", line.split("|")[2] if line.count("|") > 2 else "")
            return m.group(1) if m else ""
    return ""


def _epithet(model: str) -> str:
    for line in (PLANS / "epithets.md").read_text().splitlines():
        cells = line.split("|")
        if len(cells) > 3 and _name_words(model).lower() in cells[2].lower():
            m = re.search(r"\*\*([^*]+)\*\*", cells[3])
            return m.group(1) if m else ""
    return ""


COLUMNS = ["model", "clips", "ground", "collide", "effects", "particles", "shots", "cracks", "parts", "omen",
           "finisher", "epithet", "tag", "relic", "viewer", "coverage", "anim"]


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--json", type=Path, help="write the marks as JSON here")
    ap.add_argument("--collide", type=Path, help="saved boss_checks.py output (self-collision and parts findings)")
    ap.add_argument("--ground", type=Path, help="folder of saved anim.py --ground output, <model>.txt each")
    ap.add_argument("--anim", type=Path, help="anim_audit.py --json output (the anim column)")
    ap.add_argument("--only", nargs="*", default=[])
    args = ap.parse_args()
    collide = collide_counts(args.collide)
    findings = parts_findings(args.collide)
    anim = json.loads(args.anim.read_text()) if args.anim else None
    marks = {m: audit(m, collide, args.ground, findings, anim) for m in ROSTER if not args.only or m in args.only}
    if args.json:
        args.json.write_text(json.dumps({m: {k: list(v) for k, v in r.items()} for m, r in marks.items()},
                                        indent=1, ensure_ascii=False) + "\n")
    for model, r in marks.items():
        print(f"{model}: " + "  ".join(f"{k} {r[k][0]}" for k in COLUMNS))
        for k in COLUMNS:
            if r[k][0] != OK:
                print(f"    {k:9s} {r[k][0]:8s} {r[k][1]}")


if __name__ == "__main__":
    main()
