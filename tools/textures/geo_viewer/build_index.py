#!/usr/bin/env python3
"""Write the geo viewer gallery's index: every boss, shot, add and creature model in the mods, grouped and marked.

    python3 tools/textures/geo_viewer/build_index.py [--collide FILE] [--ground DIR] [--anim FILE]

Walks every ``mods/*/src/main/resources/assets/<ns>/geo/entity`` folder Exilecraft writes its own models to
(``ROOTS``) and writes ``geo_viewer/index.json``, which ``gallery.html`` reads. Nothing here names a boss: a model is
a **boss** when ``bosses.py``'s ``BOSSES`` has it first or ``docs/bosses/README.md``'s ladder links a plan of its name
(its rung comes from that table; a plan the ladder no longer links is *retired*); a **shot** when ``SHOTS`` lists it
or ``boss_audit.OTHER_SHOTS`` does; an **add** when a boss's ``BOSSES`` list carries it; anything else is a
**creature**. Each boss carries its audit marks (``boss_audit.py``; ``--collide`` and ``--ground`` hand it the saved
output of ``boss_checks.py`` and ``anim.py --ground``, ``--anim`` that of ``anim_audit.py --json``) and its place on the
overhaul list; a boss still being built, its coverage gaps (``boss_coverage.py``); every other model, its motion marks.

The gallery also lists the folders itself, so a model that lands before this is run again still shows (as new). Run
it after a boss lands to give it its group, clip count and marks. Stdlib only.
"""
from __future__ import annotations

import argparse
import datetime
import json
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE.parent))
import boss_audit  # noqa: E402  (tools/textures, beside this folder)

OUT = HERE / "index.json"
# (namespace folder under mods/*/src/main/resources/assets, geo subfolder): where our own models live.
ROOTS = [("exile_frontier", "geo/entity"), ("exile_core", "geo/entity/remodel")]
# model: its skin when the texture is named for the entity, not the model (one model drawing several mobs).
SKINS = {"moon_ram": "moonram", "regolith_skipper": "dustskipper", "vacuum_drifter": "airleech"}


def assets_of(ns: str) -> Path | None:
    for d in sorted(ROOT.glob(f"mods/*/src/main/resources/assets/{ns}")):
        return d
    return None


def ladder() -> dict[str, tuple[str, int, str, str]]:
    """model: (rung as written, rung number for order, the boss's name, plan file) from the README's ladder."""
    out: dict[str, tuple[str, int, str, str]] = {}
    text = (ROOT / "docs/bosses/README.md").read_text()
    section = text.split("## The ladder", 1)[1].split("\n## ", 1)[0]
    for line in section.splitlines():
        cells = [c.strip() for c in line.split("|")]
        if len(cells) < 7 or not re.match(r"\d", cells[1]):
            continue
        plan = re.search(r"\((\d\d-[\w-]+\.md)\)", cells[6])
        if not plan:
            continue
        model = plan.group(1)[3:-3].replace("-", "_")
        rung = re.sub(r"\*", "", cells[1]).strip()
        out[model] = (rung, int(re.match(r"\d+", rung).group(0)), re.sub(r"\*", "", cells[2]), plan.group(1))
    return out


def plan_files() -> dict[str, str]:
    return {p.name[3:-3].replace("-", "_"): p.name for p in (ROOT / "docs/bosses").glob("[0-9][0-9]-*.md")}


def skin_of(tex: Path, name: str, siblings: set[str]) -> str | None:
    """The model's skin: its own name, a SKINS hint, or for a remodel its first variant (``rat_brown``), skipping a
    longer sibling's (``lizard_tail_brown`` is not the lizard's)."""
    stem = name.rsplit("/", 1)[-1]
    folder = tex / name.rsplit("/", 1)[0] if "/" in name else tex
    prefix = name.rsplit("/", 1)[0] + "/" if "/" in name else ""
    if (folder / f"{stem}.png").exists():
        return name
    if stem in SKINS and (folder / f"{SKINS[stem]}.png").exists():
        return prefix + SKINS[stem]
    longer = [s for s in siblings if s != stem and s.startswith(stem + "_")]
    for png in sorted(folder.glob(f"{stem}_*.png")):
        if png.stem.endswith(("_glowmask", "_cracks", "_heat")) or any(png.stem.startswith(s + "_") for s in longer):
            continue
        return prefix + png.stem
    return None


def viewer_cfg() -> dict[str, dict[str, list[str]]]:
    """model: its ambient loops and its revealed bones (shown only in some clips), read from the viewer's own MODELS
    entries (main.js, models.js), so a thumbnail poses and hides what the viewer does."""
    out: dict[str, dict[str, list[str]]] = {}
    for js in ("main.js", "models.js"):
        text = (HERE / js).read_text()
        heads = list(re.finditer(r"^(?:MODELS\.(\w+)\s*=|\s{2}(\w+):\s*\{)", text, re.M))
        for i, h in enumerate(heads):
            body = text[h.end(): heads[i + 1].start() if i + 1 < len(heads) else len(text)]
            name = h.group(1) or h.group(2)
            amb = re.search(r"ambient:\s*\[([^\]]*)\]", body)
            rev = re.search(r"reveal:\s*\{([^}]*)\}", body)
            cfg = out.setdefault(name, {"ambient": [], "reveal": []})
            if amb and not cfg["ambient"]:
                cfg["ambient"] = re.findall(r"'(\w+)'", amb.group(1))
            if rev and not cfg["reveal"]:
                cfg["reveal"] = re.findall(r"(\w+):\s*\[", rev.group(1))
    return out


def summary(marks: dict[str, tuple[str, str]]) -> dict:
    counts = {"ok": 0, "partial": 0, "no": 0}
    failing = []
    for key, (mark, note) in marks.items():
        if mark == boss_audit.OK:
            counts["ok"] += 1
        elif mark == boss_audit.PART:
            counts["partial"] += 1
            failing.append(f"{key}: {note}")
        elif mark == boss_audit.NO:
            counts["no"] += 1
            failing.append(f"{key}: {note}")
    return {**counts, "failing": failing}


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--collide", type=Path)
    ap.add_argument("--ground", type=Path)
    ap.add_argument("--anim", type=Path, help="anim_audit.py --json output: every model's motion marks")
    args = ap.parse_args()
    motion = json.loads(args.anim.read_text()) if args.anim and args.anim.exists() else {}
    import boss_coverage  # noqa: E402  (after boss_audit, whose tables it reads)
    data = boss_audit.BOSS_DATA
    rungs, plans = ladder(), plan_files()
    owner = {m: b for b, ms in data["BOSSES"].items() for m in ms[1:]}
    shots = {m: b for b, ms in {**data["SHOTS"], **boss_audit.OTHER_SHOTS}.items() for m in ms}
    collide = boss_audit.collide_counts(args.collide)
    viewer = viewer_cfg()
    hidden = boss_audit.literal_dicts(HERE.parent / "bosses.py", {"HIDDEN"})["HIDDEN"]
    ranks = {m: (i + 1, redo, issue) for i, (m, redo, issue) in enumerate(boss_audit.OVERHAUL)}
    models = []
    for ns, sub in ROOTS:
        assets = assets_of(ns)
        if not assets or not (assets / sub).is_dir():
            continue
        lead = sub.removeprefix("geo/entity").strip("/")
        files = sorted((assets / sub).glob("*.geo.json"))
        stems = {f.name[: -len(".geo.json")] for f in files}
        for f in files:
            stem = f.name[: -len(".geo.json")]
            name = f"{lead}/{stem}" if lead else stem
            geo = json.loads(f.read_text())["minecraft:geometry"][0]
            anim = assets / f"animations/entity/{name}.animation.json"
            clips = json.loads(anim.read_text()).get("animations", {}) if anim.exists() else {}
            entry = {"id": f"{ns}:{name}", "model": name, "assets": "/" + str(assets.relative_to(ROOT)),
                     "skin": skin_of(assets / "textures/entity", name, stems),
                     "ambient": viewer.get(stem, {}).get("ambient", []),
                     "hidden": sorted(set(viewer.get(stem, {}).get("reveal", [])) | set(hidden.get(stem, []))),
                     "clips": len(clips), "loops": sum(1 for c in clips.values() if c.get("loop") is True),
                     "bones": len(geo.get("bones", [])),
                     "cubes": sum(len(b.get("cubes", [])) for b in geo.get("bones", []))}
            if ns == "exile_frontier" and (stem in rungs or stem in data["BOSSES"] or stem in boss_audit.ROSTER):
                rung, order, title, plan = rungs.get(stem, ("retired", 99, stem.replace("_", " ").title(),
                                                           plans.get(stem, "")))
                entry.update(kind="boss", group=f"Rung {order}" if order < 99 else "Retired Act 9 engines",
                             order=order, rung=rung, title=title, plan=f"docs/bosses/{plan}" if plan else "")
                if stem in boss_audit.ROSTER:
                    marks = boss_audit.audit(stem, collide, args.ground, anim=motion or None)
                    entry["epithet"] = marks["epithet"][1] if marks["epithet"][0] == boss_audit.OK else ""
                    entry["status"] = summary(marks)
                else:  # a boss still being built: what it lacks, and how it moves
                    marks = {"coverage": boss_coverage.mark(boss_coverage.coverage(stem))}
                    if stem in motion:
                        marks["anim"] = boss_audit.anim_mark(stem, motion)
                    entry["status"] = summary(marks)
                if stem in ranks:
                    entry["overhaul"] = {"rank": ranks[stem][0], "redo": ranks[stem][1], "issue": ranks[stem][2]}
            elif stem in shots:
                entry.update(kind="shot", group="Shots", owner=shots[stem], order=200)
            elif stem in owner:
                entry.update(kind="add", group="Adds", owner=owner[stem], order=300)
            else:
                entry.update(kind="creature", group="Creatures: Exile Core remodels" if lead else "Creatures: Exile Frontier",
                             order=400 if lead else 410)
            if "status" not in entry and stem in motion:  # shots, adds and creatures: their motion marks alone
                entry["status"] = summary({"anim": boss_audit.anim_mark(stem, motion)})
            entry.setdefault("title", stem.replace("_", " ").title())
            models.append(entry)
    models.sort(key=lambda e: (e["order"], e["group"], e.get("owner", ""), e["title"]))
    index = {"_doc": "Written by build_index.py; gallery.html reads it. Do not edit by hand.",
             "generated": datetime.date.today().isoformat(),
             "roots": [{"assets": "/" + str(assets_of(ns).relative_to(ROOT)), "dir": sub}
                       for ns, sub in ROOTS if assets_of(ns)],
             "models": models}
    OUT.write_text(json.dumps(index, indent=1, ensure_ascii=False) + "\n")
    print(f"wrote {OUT.relative_to(ROOT)}: {len(models)} models")


if __name__ == "__main__":
    main()
