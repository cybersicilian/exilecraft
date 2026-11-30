#!/usr/bin/env python3
"""Build the progression map's data from the repository's own sources.

Writes docs/progression/map/map-data.json (acts, bosses, classes, magic, materials, the subsystem matrix with its
links, the industry weave and ledger counts) and docs/progression/map/ledger.json (every ledger row, compact). The
page beside them (index.html, map.css, map.js) reads both. Nothing here is hand-kept except INFRA, the power,
storage and heat ladder, which README.md states only as prose.

Run: python3 tools/progression/progression_map.py [--check]
--check exits 1 when the written files are out of date.
"""
from __future__ import annotations

import csv
import glob
import json
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from acts import acts as declared_acts  # noqa: E402  (the Acts table, read once)

ROOT = Path(__file__).resolve().parents[2]
PROG = ROOT / "docs" / "progression"
OUT = PROG / "map"

# README.md "Acts", the paragraph under the table. Ladder rows by act: (power, storage, heat).
INFRA = {
    0: ("Create rotation", "Stockpiles", "Fire"),
    1: ("Create rotation", "Bigger stockpiles", "Hot (coke)"),
    3: ("First electricity (Crafts & Additions)", "Storehouses, Create vaults, Storage Drawers", ""),
    4: ("", "Create logistics", "Blazing (a blaze)"),
    7: ("One FE network on Oritech's cables", "AE2 (blocks in Resonium cells)", "Source in a sorcerer burner"),
    9: ("", "Quantum and dimensional storage", ""),
    10: ("", "", "Starfire"),
}


def clean(cell: str) -> str:
    cell = re.sub(r"\[([^\]]+)\]\([^)]*\)", r"\1", cell)
    cell = re.sub(r"\*([^*]+)\*", r"\1", cell.replace("**", ""))
    return cell.replace("&#91;", "[").strip()


def md_table(path: Path, header_start: str) -> list[dict[str, str]]:
    """The first Markdown table whose header row starts with header_start, as dicts."""
    lines = path.read_text(encoding="utf-8").splitlines()
    for i, line in enumerate(lines):
        if line.startswith("| " + header_start):
            head = [clean(c) for c in line.strip().strip("|").split("|")]
            rows = []
            for row in lines[i + 2:]:
                if not row.startswith("|"):
                    break
                cells = [clean(c) for c in row.strip().strip("|").split("|")]
                rows.append(dict(zip(head, cells)))
            return rows
    raise SystemExit(f"{path}: no table starting with {header_start!r}")


def act_of(cell: str) -> int | None:
    m = re.match(r"\s*(\d+)", cell)
    return int(m.group(1)) if m else None


def acts() -> list[dict]:
    design = {act_of(r["Act"]): r for r in md_table(ROOT / "tools/encyclopedia/src/design.md", "Act | Gate")}
    out = []
    for a in declared_acts():
        n, r, d = a.act, a.row, design.get(a.act, {})
        power, storage, heat = INFRA.get(n, ("", "", ""))
        out.append({
            "act": n, "name": a.name, "age": a.age, "opens": r["Opens with"], "materials": r["Materials"],
            "coin": r["Coin"], "skill": int(r["Default skill level"]), "band": d.get("Level band", ""),
            "tech": d.get("Tech that opens", ""), "world": d.get("World that opens", ""),
            "power": power, "storage": storage, "heat": heat,
        })
    return out


def bosses() -> list[dict]:
    out = []
    for r in md_table(PROG.parent / "bosses" / "README.md", "Rung | Boss"):
        rung = r["Rung"]
        out.append({"rung": rung, "act": act_of(rung), "side": "side" in rung or "Afterlight" in rung
                    or "Recurrence" in rung, "boss": r["Boss"], "status": r["Status"],
                    "verb": r["Signature verb"], "model": r["Model"]})
    return out


def by_act(path: Path, header_start: str, keep: list[str]) -> list[dict]:
    """Rows of an act-by-act table. A stale Act 11 row folds into Act 10 (eleven acts since 29 Nov 2026)."""
    out = []
    for r in md_table(path, header_start):
        act = act_of(r["Act"])
        out.append({"act": min(act, 10) if act is not None else None, "label": r["Act"],
                    **{k: r.get(k, "") for k in keep}})
    return out


def materials() -> list[dict]:
    out = []
    for r in md_table(PROG / "material-roles.md", "Material | Act"):
        out.append({"material": r["Material"], "act": act_of(r["Act"]), "acts": r["Act"],
                    "role": r["Signature role"], "where": r["Where"], "status": r["Status"]})
    return out


def subsystems() -> tuple[list[dict], dict]:
    subs: dict[str, dict] = {}
    mod_subs: dict[str, list[str]] = defaultdict(list)
    for f in sorted(glob.glob(str(PROG / "matrix" / "*.json"))):
        doc = json.loads(Path(f).read_text(encoding="utf-8"))
        family = doc.get("family", Path(f).stem)
        for mod, mv in doc.get("mods", {}).items():
            for sid, sv in mv.get("subsystems", {}).items():
                key = f"{mod}:{sid}"
                mod_subs[mod].append(key)
                subs[key] = {"id": key, "family": family, "mod": mod, "modName": mv.get("name", mod),
                             "name": sv.get("name", sid), "pillar": sv.get("pillar"), "act": sv.get("act"),
                             "role": sv.get("role", ""), "gap": sv.get("gap", ""),
                             "takes": [], "feeds": []}
    links = 0
    for f in sorted(glob.glob(str(PROG / "matrix" / "*.json"))):
        doc = json.loads(Path(f).read_text(encoding="utf-8"))
        for mod, mv in doc.get("mods", {}).items():
            for sid, sv in mv.get("subsystems", {}).items():
                me = subs[f"{mod}:{sid}"]
                for t in sv.get("takes", []):
                    src = t.get("from", "")
                    if src not in subs and len(mod_subs.get(src, [])) == 1:
                        src = mod_subs[src][0]
                    known = src in subs
                    me["takes"].append({"from": src, "via": t.get("via", ""), "what": t.get("what", ""),
                                        "known": known, "optional": bool(t.get("optional"))})
                    if known:
                        subs[src]["feeds"].append({"to": me["id"], "via": t.get("via", ""), "what": t.get("what", "")})
                        links += 1
    return sorted(subs.values(), key=lambda s: (s["act"] if s["act"] is not None else 99, s["id"])), {
        "subsystems": len(subs), "links": links, "mods": len(mod_subs)}


def ledger() -> tuple[list[list], dict]:
    rows, by_change, by_act_change, by_family_act = [], Counter(), defaultdict(Counter), defaultdict(Counter)
    for f in sorted(glob.glob(str(PROG / "ledger" / "*.csv"))):
        family = Path(f).stem
        with open(f, encoding="utf-8", newline="") as fh:
            for r in csv.DictReader(fh):
                act = r.get("act", "").strip()
                act_v = int(act) if act.isdigit() else None
                change = (r.get("change") or "").strip()
                rows.append([family, r.get("item", ""), r.get("name", ""), r.get("kind", ""), act_v,
                             r.get("gate", ""), change, r.get("skill", ""), r.get("level", ""),
                             r.get("station", ""), r.get("replaced_by", "")])
                by_change[change] += 1
                by_act_change["cut" if act_v is None else str(act_v)][change] += 1
                if act_v is not None:
                    by_family_act[family][str(act_v)] += 1
    stats = {"rows": len(rows), "byChange": dict(by_change),
             "byActChange": {k: dict(v) for k, v in by_act_change.items()},
             "byFamilyAct": {k: dict(v) for k, v in sorted(by_family_act.items())}}
    return rows, stats


def tiers() -> dict[str, dict]:
    """The tier ladder (ladder/<pillar>.json): pillar -> act -> {verb, materials, gate, status, issue}."""
    out = {}
    for f in sorted(glob.glob(str(PROG / "ladder" / "*.json"))):
        doc = json.loads(Path(f).read_text(encoding="utf-8"))
        out[doc.get("pillar", Path(f).stem)] = {k: {x: c.get(x) for x in ("verb", "materials", "gate", "status", "issue", "also")}
                                                for k, c in doc.get("acts", {}).items()}
    return out


def build() -> dict[str, str]:
    subs, matrix_stats = subsystems()
    rows, ledger_stats = ledger()
    weave = json.loads((PROG / "weave.json").read_text(encoding="utf-8"))
    data = {
        "acts": acts(),
        "bosses": bosses(),
        "combat": by_act(PROG / "combat-classes.md", "Act | Melee",
                         ["Melee (and Sentinel)", "Ranged (and Trapper, Rogue)", "Magic (and Healer)",
                          "Summoning (and Bard)"]),
        "magic": by_act(PROG / "magic-by-act.md", "Act | School",
                        ["School opens", "Foci (Magic tab)", "Tome and ink", "Summoning", "Accessory", "Built today"]),
        "materials": materials(),
        "subsystems": subs,
        "tiers": tiers(),
        "weave": {"industry": weave.get("industry", {}), "handoffs": weave.get("handoffs", [])},
        "stats": {"matrix": matrix_stats, "ledger": ledger_stats},
    }
    dump = lambda v: json.dumps(v, ensure_ascii=False, separators=(",", ":"))
    ledger_text = "[\n" + ",\n".join(dump(r) for r in rows) + "\n]\n"
    return {"map-data.json": json.dumps(data, ensure_ascii=False, indent=1) + "\n", "ledger.json": ledger_text}


def main() -> int:
    check = "--check" in sys.argv
    stale = []
    OUT.mkdir(parents=True, exist_ok=True)
    for name, text in build().items():
        path = OUT / name
        if path.exists() and path.read_text(encoding="utf-8") == text:
            continue
        stale.append(name)
        if not check:
            path.write_text(text, encoding="utf-8")
    if check and stale:
        print("progression map out of date:", ", ".join(stale), "(run tools/progression/progression_map.py)")
        return 1
    print(("stale: " if check else "wrote: ") + (", ".join(stale) or "nothing, up to date"))
    return 0


if __name__ == "__main__":
    sys.exit(main())
