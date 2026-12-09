#!/usr/bin/env python3
"""Check the ages: each has one core material and one new process (Ian, 2026-12-05).

    python3 tools/progression/ages.py            (check, then write docs/progression/ages.md)
    python3 tools/progression/ages.py --check    (check, and fail when ages.md is stale)

check_ladder.py runs the same check, so CI holds it. Reads docs/progression/ages.json, the role table in
material-roles.md (check_ladder.load_roles), the matrix and the Acts table (acts.py). Fails on: a missing act or an
age name that differs from the Acts table; a core material that names no role row or two, is retired or open, or
opens in another act; one material or one process kind in two ages; an unknown or later `by` subsystem; an unbuilt
entry with no issue; from Act 6 (MULTIBLOCK_FROM) on, a process whose station is not a multiblock (Ian, 2026-12-05:
"especially at upper tiers I want larger multiblocks", GTNH the model).
"""
from __future__ import annotations

import json
import os
import re
import sys
from collections import defaultdict

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from acts import acts as declared_acts
from check_matrix import act as sub_act
from check_matrix import load_matrix, resolve
from world import ROOT

AGES = os.path.join(ROOT, "docs/progression/ages.json")
REPORT = os.path.join(ROOT, "docs/progression/ages.md")
ACTS = range(11)
STATUS = ("built", "wired", "designed", "hole")
MULTIBLOCK_FROM = 6
RETIRED = re.compile(r"^(cut|resolved|merged|open)", re.I)


def load() -> dict:
    return json.load(open(AGES, encoding="utf-8"))


def standing(row: dict) -> str:
    """exists (material and process built), partial (one built, or either wired), missing (neither)."""
    m, p = row.get("material_status"), row.get("process", {}).get("status")
    if m == "built" and p == "built":
        return "exists"
    if "built" in (m, p) or "wired" in (m, p):
        return "partial"
    return "missing"


def check(spec: dict, rows: list[dict], subs: dict, mods: dict) -> list[str]:
    problems: list[str] = []
    index = defaultdict(set)
    for i, r in enumerate(rows):
        for n in r["names"]:
            index[n].add(i)
    names = {a.act: a.age.removesuffix(" Age") for a in declared_acts()}
    seen_mat: dict[int, int] = {}
    seen_kind: dict[str, int] = {}
    acts = spec.get("acts", {})
    for k in acts:
        if not k.isdigit() or int(k) not in ACTS:
            problems.append(f"ages: act `{k}` is not 0 to 10")
    for a in ACTS:
        row, w = acts.get(str(a)), f"ages {a}"
        if not row:
            problems.append(f"{w}: no row")
            continue
        if row.get("age") != names.get(a):
            problems.append(f"{w}: age `{row.get('age')}` is not the Acts table's `{names.get(a)}`")
        for key in ("material", "verb", "material_status", "process"):
            if not row.get(key):
                problems.append(f"{w}: no {key}")
        hits = sorted(index.get(str(row.get("material", "")).lower(), ()))
        if len(hits) != 1:
            problems.append(f"{w}: material `{row.get('material')}` names {len(hits)} role rows")
        else:
            r = rows[hits[0]]
            if RETIRED.match(r["status"]):
                problems.append(f"{w}: material `{row['material']}` is `{r['status']}` in the role table: no verb to carry an age")
            if r["act"] != a:
                problems.append(f"{w}: material `{row['material']}` opens at Act {r['act']}: a core material is new in its age")
            if hits[0] in seen_mat:
                problems.append(f"{w}: material `{row['material']}` is already Act {seen_mat[hits[0]]}'s core")
            seen_mat[hits[0]] = a
        if row.get("material_status") not in STATUS:
            problems.append(f"{w}: material_status `{row.get('material_status')}` is not one of {', '.join(STATUS)}")
        elif row["material_status"] != "built" and not re.match(r"^#\d+", row.get("material_issue", "")):
            problems.append(f"{w}: an unbuilt material names its issue (material_issue)")
        p = row.get("process") or {}
        for key in ("kind", "what", "station", "status"):
            if not p.get(key):
                problems.append(f"{w}: process has no {key}")
        kind = str(p.get("kind", "")).lower()
        if kind in seen_kind:
            problems.append(f"{w}: process `{kind}` is already Act {seen_kind[kind]}'s: each age's process is new")
        seen_kind[kind] = a
        if p.get("status") not in STATUS:
            problems.append(f"{w}: process status `{p.get('status')}` is not one of {', '.join(STATUS)}")
        elif p["status"] != "built" and not re.match(r"^#\d+", p.get("issue", "")):
            problems.append(f"{w}: an unbuilt process names its issue")
        if not isinstance(p.get("multiblock"), bool):
            problems.append(f"{w}: process says whether its station is a multiblock (multiblock: true or false)")
        elif a >= MULTIBLOCK_FROM and not p["multiblock"]:
            problems.append(f"{w}: from Act {MULTIBLOCK_FROM} an age's process is brought by a multiblock")
        for ref in p.get("by", []):
            key, why = resolve(ref, subs, mods)
            if not key:
                problems.append(f"{w}: by {why}")
            elif (sub_act(subs[key]) or 0) > a:
                problems.append(f"{w}: `{key}` opens at Act {subs[key]['act']}, after this age")
    return problems


def render(spec: dict, problems: list[str]) -> str:
    L = ["# Ages: core material and new process", "",
         "Generated by `tools/progression/ages.py` from `ages.json`. Do not edit: change the data. Calls:",
         "[design-calls-ages.md](design-calls-ages.md).", "",
         "Ian, 2026-12-05: \"each age has a new process and core material.\" Each age's core material is a role-table row",
         "new in that act ([material-roles.md](material-roles.md)), named for the one verb no other material has. Its new",
         "process is a way of working matter no earlier age had: a new verb on matter, never a stronger machine for an",
         "old one or more of an old resource. No material and no process repeats. From the Echo Age (Act 6) on, the",
         "station that brings the process is a multiblock, larger as the ages rise (Ian, 2026-12-05: \"especially at upper",
         "tiers I want larger multiblocks\"; GTNH is the model).", "",
         "| Act | Age | Core material | Its one verb | New process | What is new | Introduced by | Multiblock | Status |",
         "|---|---|---|---|---|---|---|---|---|"]
    acts = spec.get("acts", {})
    for a in ACTS:
        r = acts.get(str(a), {})
        p = r.get("process", {})
        issues = sorted({x for x in (r.get("material_issue"), p.get("issue")) if x}, key=lambda s: int(s[1:]))
        st = f"**{standing(r)}**" + (f" ({', '.join(issues)})" if issues else "")
        L.append(f"| {a} | {r.get('age', '')} | {r.get('material', '').capitalize()} | {r.get('verb', '')} | "
                 f"{p.get('kind', '')} | {p.get('what', '')} | {p.get('station', '')} | {'yes' if p.get('multiblock') else 'no'} | {st} |")
    L += ["", "Status: **exists** = the material and the process are both in the pack; **partial** = one is; **missing** =",
          "neither is built yet (each names its issue)."]
    notes = [(a, acts[str(a)]["process"]["notes"]) for a in ACTS if acts.get(str(a), {}).get("process", {}).get("notes")]
    if notes:
        L += ["", "## Notes", ""] + [f"- **Act {a}.** {n}" for a, n in notes]
    if problems:
        L += ["", "## Problems", ""] + [f"- {x}" for x in problems]
    return "\n".join(L) + "\n"


def run(rows: list[dict], subs: dict, mods: dict, stale_check: bool) -> list[str]:
    """Check the ages and write (or, with stale_check, compare) ages.md. Returns the problems."""
    spec = load()
    problems = check(spec, rows, subs, mods)
    text = render(spec, problems)
    if stale_check:
        old = open(REPORT, encoding="utf-8").read() if os.path.exists(REPORT) else ""
        if old != text:
            problems.append("docs/progression/ages.md is stale: run tools/progression/ages.py")
    else:
        open(REPORT, "w", encoding="utf-8").write(text)
    return problems


def main(argv: list[str]) -> int:
    from check_ladder import load_roles
    _, subs, mods, _ = load_matrix()
    problems = run(load_roles(), subs, mods, "--check" in argv)
    for x in problems:
        print(x)
    print(f"{len(problems)} problems in the ages", file=sys.stderr)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
