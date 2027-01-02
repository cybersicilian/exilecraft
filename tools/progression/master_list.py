#!/usr/bin/env python3
"""The deep half of the master list: one page per mod, every part of it, from the progression data.

    python3 tools/progression/master_list.py           # write docs/master-list/mods/
    python3 tools/progression/master_list.py --check   # fail if the pages are stale

Reads every ledger row (docs/progression/ledger/*.csv), the matrix subsystems, the ladder cells and problem roads that
cite a mod (their `by` lists), the station ladders, the acts' default skill levels (map/map-data.json) and the GameTest
sources (which mod namespaces each test names). For each mod it writes the subsystems, the checks that cover it, the
balance flags, and every part grouped where act, gate, station, skill, change, mechanism and replacement agree, each
group with the test criterion its change word implies. mods/README.md indexes the mods. The hand-written system pages
are docs/master-list/systems/.
"""
from __future__ import annotations

import csv
import glob
import json
import os
import re
import sys
from collections import Counter, defaultdict

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
PROG = os.path.join(ROOT, "docs", "progression")
OUT = os.path.join(ROOT, "docs", "master-list", "mods")
LADDERS = "mods/exile-core/src/main/resources/data/exile_core/exile/station_ladders"
CHANGES = ["keep", "gate", "recipe", "retag", "config", "loot", "worldgen", "hook", "merge", "hide", "cut"]
ISSUE = re.compile(r"#\d+")


def _cell(s: str, cap: int = 160) -> str:
    s = " ".join(s.split()).replace("|", "\\|")
    return s if len(s) <= cap else s[: cap - 1] + "…"


def _act(v: str) -> int | None:
    return int(v) if v.strip().isdigit() else None


def load() -> dict:
    rows = []
    for f in sorted(glob.glob(os.path.join(PROG, "ledger", "*.csv"))):
        for r in csv.DictReader(open(f, encoding="utf-8")):
            r["_file"] = os.path.basename(f)
            rows.append(r)
    subs: dict[str, list[dict]] = defaultdict(list)
    names: dict[str, str] = {}
    for f in sorted(glob.glob(os.path.join(PROG, "matrix", "*.json"))):
        for mid, m in json.load(open(f, encoding="utf-8"))["mods"].items():
            names[mid] = m.get("name", mid)
            for sid, s in m["subsystems"].items():
                subs[mid].append({"id": sid, "family": os.path.basename(f)[:-5], **s})
    cites: dict[str, list[str]] = defaultdict(list)
    for f in sorted(glob.glob(os.path.join(PROG, "ladder", "*.json"))):
        lad = json.load(open(f, encoding="utf-8"))
        for act, cell in lad["acts"].items():
            for entry in [cell, *cell.get("also", [])]:
                for ref in entry.get("by", []):
                    cites[ref.split(":")[0]].append(f"Ladder {lad['pillar']} Act {act} ({entry.get('status', '?')}): "
                                                    f"{_cell(entry.get('verb', ''), 120)} [{ref}]")
    for p in json.load(open(os.path.join(PROG, "problems.json"), encoding="utf-8"))["problems"]:
        for road in p["roads"]:
            for ref in road.get("by", []):
                cites[ref.split(":")[0]].append(f"Problem {p['id']} Act {p['act']}, road {road['lens']} "
                                                f"({road.get('status', '?')}): {_cell(road['verb'], 80)} [{ref}]")
    station_act: dict[str, int] = {}
    for f in glob.glob(os.path.join(ROOT, LADDERS, "*.json")):
        for t in json.load(open(f, encoding="utf-8")).get("tiers", []):
            if "station" not in t or "act" not in t:
                continue
            sid = t["station"].replace("exile_core:", "exile:")
            station_act[sid] = min(station_act.get(sid, 99), t["act"])
    for r in rows:  # a station that is itself a ledger part arrives at that part's act
        a = _act(r["act"])
        if a is not None and r["item"] not in station_act:
            station_act.setdefault(r["item"], a)
    tests: dict[str, set[str]] = defaultdict(set)
    for f in glob.glob(os.path.join(ROOT, "mods", "**", "*GameTest*.java"), recursive=True):
        cls = os.path.basename(f)[:-5]
        own = os.path.relpath(f, os.path.join(ROOT, "mods")).split(os.sep)[0].replace("-", "_")
        tests[own].add(cls)  # a test in a mod's own tree counts for its namespace (exile-core -> exile_core)
        for ns in set(re.findall(r'"([a-z0-9_.-]+):[a-z0-9_/.*-]+"', open(f, encoding="utf-8").read())):
            tests[ns].add(cls)
    skill = {a["act"]: a["skill"] for a in json.load(open(os.path.join(PROG, "map", "map-data.json")))["acts"]}
    return {"rows": rows, "subs": subs, "names": names, "cites": cites, "station_act": station_act,
            "tests": tests, "skill": skill}


def criterion(r: dict) -> str:
    """What a test must show for this row, from its change word."""
    at = f" at {r['station']}" if r["station"] else ""
    making = bool(r["station"]) or r["change"] == "recipe" or r.get("kind") == "recipe"
    # Machine processes and in-world recipes can also have an empty station column.
    # A rating alone never tells us that a part or activity is locked.
    lv = " at any skill level" if making else ""
    act = f"Act {r['act']}" if _act(r["act"]) is not None else "its act"
    mech = _cell(r["mechanism"], 90)
    return {
        "keep": f"Obtainable from {act}{at}{lv}; made of pack materials, no vanilla gear.",
        "gate": (f"Works{at} at level 1 with the listed requirements." if making else
                 f"Cannot be had before {_cell(r['gate'], 80) or act}{at}{lv}."),
        "recipe": f"Check the replacement ({mech or 'see row'}){at} at levels 1 and 99 with {act} stock.",
        "retag": f"Tags read as stated ({mech or 'see notes'}).",
        "config": f"Config holds {mech or 'the stated value'} after a boot.",
        "loot": f"Drops only as stated ({mech or 'see notes'}), not before {act}.",
        "worldgen": f"Generates as stated ({mech or 'see notes'}); ore and biome audits pass.",
        "hook": f"The hook ({mech or 'see notes'}) does what the row says{at}{lv}.",
        "merge": f"Every source yields {r['replaced_by']} instead; hidden from the Ledger.",
        "hide": "Absent from the Ledger and search; nothing yields it.",
        "cut": f"Nothing yields it (recipe, loot, worldgen, trade); {r['replaced_by'] or 'no replacement named'} fills its role.",
    }.get(r["change"], "Change word unknown: fix the row.")


def flags(r: dict, d: dict, first_sub_act: int | None) -> list[str]:
    out, act, lv = [], _act(r["act"]), _act(r["level"])
    live = r["change"] not in ("cut", "hide", "merge")
    if live and act is not None and lv is not None and act < 10 and lv > d["skill"][act + 1]:
        out.append(f"{r['skill']} rating {lv} exceeds the Act {act + 1} reference ({d['skill'][act + 1]}) for an Act {act} part")
    if live and r["level"].strip() and not r["skill"]:
        out.append("level with no skill")
    sa = d["station_act"].get(r["station"])
    if live and act is not None and sa is not None and sa > act:
        out.append(f"made at {r['station']} (Act {sa}) but placed in Act {act}")
    if live and act is not None and first_sub_act is not None and act < first_sub_act and r["change"] in ("keep", "gate", "recipe"):
        out.append(f"Act {act} is before the mod's first subsystem (Act {first_sub_act})")
    if r["change"] in ("keep", "gate", "recipe", "loot", "worldgen") and act is None:
        out.append("live part with no act")
    if r["change"] == "hook" and not ISSUE.search(r["mechanism"] + r["notes"] + r["gate"]):
        out.append("hook with no issue")
    if r["change"] in ("cut", "merge") and not r["replaced_by"].strip():
        out.append("cut with no replacement (rule 9)")
    if r["change"] not in CHANGES:
        out.append(f"unknown change word '{r['change']}'")
    return out


def page(mod: str, rows: list[dict], d: dict) -> tuple[str, dict]:
    subs = sorted(d["subs"].get(mod, []), key=lambda s: (s["act"], s["id"]))
    first = min((s["act"] for s in subs), default=None)
    name = d["names"].get(mod) or next((r["name"] for r in rows if r["item"] == f"{mod}:*"), mod)
    changes = Counter(r["change"] for r in rows)
    acts = sorted({a for a in (_act(r["act"]) for r in rows) if a is not None})
    flagged = [(r, f) for r in rows for f in flags(r, d, first)]
    tests = sorted(d["tests"].get(mod, []))
    L = [f"# {name} (`{mod}`)", "",
         f"Generated by `tools/progression/master_list.py` from the ledger ({', '.join(sorted({r['_file'] for r in rows}))}), "
         "the matrix, the ladder and problems.json; edit those, not this page. Legend in [README.md](README.md).", "",
         f"**{len(rows)} parts:** " + ", ".join(f"{c} {changes[c]}" for c in CHANGES if changes[c])
         + f". **Acts:** {', '.join(map(str, acts)) or 'none'}. **Flags:** {len(flagged)}.", ""]
    L += ["## Subsystems", ""]
    if subs:
        L += ["| Subsystem | Pillar | Act | Role | Takes from |", "|---|---|---|---|---|"]
        for s in subs:
            takes = "; ".join(f"{t['from']} ({t['via']})" for t in s.get("takes", []))
            gap = f" **Gap:** {_cell(str(s['gap']), 100)}" if s.get("gap") else ""
            L.append(f"| `{s['id']}` {_cell(s['name'], 60)} | {s['pillar']} | {s['act']} | {_cell(s['role'], 200)}{gap} | {_cell(takes, 160)} |")
    else:
        L.append("None in the matrix: this mod is parts only (or cut whole).")
    L += ["", "## Where progression cites it", ""]
    L += [f"- {c}" for c in d["cites"].get(mod, [])] or ["Not cited by the ladder or problems.json."]
    L += ["", "## Automated checks", "",
          "- CI: `build.py --check` (row format, the map), `check_ladder.py --check` (ladder `by` refs), "
          "`recipe_rules.py check` (cut and recipe rows), `packwiz_hash.py --check`.",
          f"- GameTests (own tree, or naming `{mod}:`): " + (", ".join(f"`{t}`" for t in tests) if tests else "**none**") + ".",
          "- Not in CI: `regen.sh --check` (pacing, holes, bench, duplicate recipes, roles), the boot test.", ""]
    L += ["## Balance flags", ""]
    if flagged:
        L += ["| Part | Flag |", "|---|---|"] + [f"| `{_cell(r['item'], 70)}` | {f} |" for r, f in flagged]
    else:
        L.append("None.")
    L += ["", "## Parts", "", "Grouped where act, gate, station, skill, change, mechanism and replacement agree.", ""]
    for change in [c for c in CHANGES if changes[c]] + sorted(set(changes) - set(CHANGES)):
        group: dict[tuple, list[dict]] = defaultdict(list)
        for r in rows:
            if r["change"] == change:
                key = (r["act"], r["gate"], r["station"], r["skill"], r["level"], r["mechanism"], r["replaced_by"])
                group[key].append(r)
        L += [f"### {change} ({changes[change]})", "",
              "| Parts | Kind | Act | Gate | Station, skill | Mechanism, replaced by, notes | Test criterion |",
              "|---|---|---|---|---|---|---|"]
        for key in sorted(group, key=lambda k: (_act(k[0]) if _act(k[0]) is not None else 99, k)):
            g = group[key]
            r = g[0]
            parts = ", ".join(f"`{x['item']}`" + (f" {_cell(x['name'], 40)}" if x["name"] and len(g) <= 12 else "") for x in g)
            kinds = ", ".join(sorted({x["kind"] for x in g if x["kind"]}))
            rating = " rating " if r["level"] and r["skill"] else " "
            sk = ", ".join(x for x in (r["station"], f"{r['skill']}{rating}{r['level']}".strip()) if x)
            notes = sorted({x["notes"] for x in g if x["notes"]})
            mech = "; ".join(x for x in (r["mechanism"], f"→ {r['replaced_by']}" if r["replaced_by"] else "",
                                         notes[0] if len(notes) == 1 else "") if x)
            L.append(f"| {_cell(parts, 2400)} | {kinds} | {r['act']} | {_cell(r['gate'], 120)} | {_cell(sk, 80)} "
                     f"| {_cell(mech, 220)} | {criterion(r)} |")
        L.append("")
    stats = {"mod": mod, "name": name, "parts": len(rows), "changes": changes, "acts": acts, "flags": len(flagged),
             "subs": len(subs), "tests": len(tests)}
    return "\n".join(L).rstrip() + "\n", stats


def index(stats: list[dict]) -> str:
    total = sum(s["parts"] for s in stats)
    L = ["# Master list: every part of every mod", "",
         "Generated by `tools/progression/master_list.py` (`--check` to see if stale). One page per mod in the ledger: its "
         "matrix subsystems, where the ladder and problems.json cite it, the GameTests that name it, its balance flags, and "
         "every part with the test criterion its change word implies. Systems that cut across mods are in "
         "the system pages listed in [../README.md](../README.md).", "",
         "## Legend", "",
         "- **Change words:** keep (stays as is, at its act), gate (locked behind the gate), recipe (recipe replaced), "
         "retag, config, loot, worldgen, hook (our code drives it), merge (folded into `replaced_by`), hide, cut.",
         "- **Test criterion:** what a GameTest, a check or a playthrough must show for the row.",
         "- **Skills:** Ratings describe the work. The Gate column lists requirements, including any limits on other activities. "
         "Make each recipe at level 1 with the specified tools and stock. Test high skill for its benefits.",
         "- **Balance flags:** a rating above the next Act's reference (Act 0–10 values are "
         "1, 5, 10, 15, 22, 30, 38, 46, 55, 65, 75), a level without a skill, a station that "
         "arrives later than the part it makes, a part placed before its mod's first subsystem, a live part with no Act, a "
         "hook with no issue, a cut with no replacement or an unknown change word.",
         "- **GameTests** count a test in the mod's own tree (`mods/exile-core` for `exile_core`) and any test whose string "
         "literals name the mod's namespace; a test that reaches a mod only through our own items is not counted.", "",
         f"**{len(stats)} mods, {total} parts, {sum(s['flags'] for s in stats)} flags.**", "",
         "| Mod | Parts | Live | Cut, hidden, merged | Acts | Subsystems | GameTests | Flags |",
         "|---|---|---|---|---|---|---|---|"]
    for s in sorted(stats, key=lambda s: -s["parts"]):
        gone = sum(s["changes"][c] for c in ("cut", "hide", "merge"))
        acts = f"{s['acts'][0]}-{s['acts'][-1]}" if s["acts"] else "-"
        L.append(f"| [{_cell(s['name'], 50)}]({s['mod']}.md) `{s['mod']}` | {s['parts']} | {s['parts'] - gone} | {gone} "
                 f"| {acts} | {s['subs']} | {s['tests']} | {s['flags']} |")
    return "\n".join(L) + "\n"


def build() -> dict[str, str]:
    d = load()
    by_mod: dict[str, list[dict]] = defaultdict(list)
    for r in d["rows"]:
        by_mod[r["mod"] or "unknown"].append(r)
    files, stats = {}, []
    for mod in sorted(by_mod):
        text, s = page(mod, by_mod[mod], d)
        files[f"{mod}.md"] = text
        stats.append(s)
    files["README.md"] = index(stats)
    return files


def main(argv: list[str]) -> int:
    files = build()
    if "--check" in argv:
        stale = [n for n, t in files.items()
                 if not os.path.exists(os.path.join(OUT, n)) or open(os.path.join(OUT, n), encoding="utf-8").read() != t]
        extra = [n for n in os.listdir(OUT) if n.endswith(".md") and n not in files] if os.path.isdir(OUT) else []
        for n in stale + extra:
            print(f"stale: docs/master-list/mods/{n}")
        print(f"{len(files)} page(s); {len(stale) + len(extra)} stale" + ("; run master_list.py" if stale or extra else ""))
        return 1 if stale or extra else 0
    os.makedirs(OUT, exist_ok=True)
    for n in os.listdir(OUT):
        if n.endswith(".md") and n not in files:
            os.remove(os.path.join(OUT, n))
    for n, t in files.items():
        with open(os.path.join(OUT, n), "w", encoding="utf-8") as f:
            f.write(t)
    print(f"wrote {len(files)} page(s) to docs/master-list/mods/")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
