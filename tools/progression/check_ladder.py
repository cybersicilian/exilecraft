#!/usr/bin/env python3
"""Check the tier ladder: every pillar has a verb at every act, and every material has a job on it.

    python3 tools/progression/check_ladder.py            (check, then write docs/progression/ladder.md)
    python3 tools/progression/check_ladder.py --check    (check, and fail when ladder.md is stale)

Reads docs/progression/ladder/<pillar>.json (schema in docs/progression/ladder/README.md), the matrix
(check_matrix.load_matrix) and the role table in docs/progression/material-roles.md. Exits 1 on any problem:
a missing act, an unknown or later subsystem, a material that names no role row or two, a live material that no
cell uses, a duplicate name in the role table, an open cell with no issue, or a Fight cell whose `gear` sorting is wrong (an act over the gear target only warns, GEAR_RULE). Also runs the ages check (ages.py:
each age's core material and new process, written to docs/progression/ages.md). Needs no content index.
"""
import glob, json, os, re, sys
from collections import Counter, defaultdict
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from check_matrix import PILLARS, load_matrix, resolve, act as sub_act
from world import ROOT
from acts import acts as declared_acts
import ages
import split_report

LADDER = os.path.join(ROOT, "docs/progression/ladder")
ROLES = os.path.join(ROOT, "docs/progression/material-roles.md")
REPORT = os.path.join(ROOT, "docs/progression/ladder.md")
ACTS = range(11)
STATUS = {"built": "●", "wired": "◐", "designed": "○", "hole": "✗"}
OPEN = {"wired", "designed", "hole"}
RETIRED = re.compile(r"^(cut|resolved|merged)", re.I)

# The gear cap (Ian, 2026-12-11, #2482): "up to 5 materials per act - 3 different sidegrades (at a maximum) and a
# progression of 3 types of materials". A target, not a hard rule (Ian, 2026-12-12: "You can stay over the material
# limit"): an act over it is a warning, printed and shown in ladder.md, never a failure. Each Fight cell sorts every material it names (its own and its `also`
# entries') into `gear`: `climb`, at most one per kind (the three climbing types), `sidegrades` (same tier, another
# verb) and `parts`, materials that go on gear without being one, each with its reason.
GEAR_PILLAR = "fight"
CLIMB_KINDS = ("head", "plate", "handle")
MAX_GEAR, MAX_SIDEGRADES = 5, 3
PART_REASONS = ("socket", "trim", "ingredient", "upgrade", "reagent", "folded", "not gear")
GEAR_RULE = (f"Target: at most {MAX_GEAR} gear materials per act: a climb of at most one material per type "
             f"({', '.join(CLIMB_KINDS)}) and at most {MAX_SIDEGRADES} sidegrades (same tier, another verb). Parts "
             f"(a {', '.join(PART_REASONS)}) go on gear without being a gear material and are not counted. An act may "
             "stay over the target (Ian, 2026-12-12); a material past it whose verb is not a blow or a guard belongs "
             "in its own pillar (material-roles.md: every material has its own role).")


def gear_over(a, c):
    """Warnings, not failures: one Fight cell over the gear target (Ian, 2026-12-12)."""
    g, where = c.get("gear"), f"{GEAR_PILLAR} {a}"
    if not isinstance(g, dict):
        return []
    climb, side = g.get("climb", {}), g.get("sidegrades", [])
    out = []
    if len(side) > MAX_SIDEGRADES:
        out.append(f"{where}: {len(side)} sidegrades ({', '.join(side)}), over the target of {MAX_SIDEGRADES} (#2482)")
    if len(climb) + len(side) > MAX_GEAR:
        out.append(f"{where}: {len(climb) + len(side)} gear materials, over the target of {MAX_GEAR} (#2482)")
    return out


def gear_problems(a, c):
    """The gear sorting for one Fight cell (the cap itself is gear_over's warning)."""
    g, where = c.get("gear"), f"{GEAR_PILLAR} {a}"
    if not isinstance(g, dict):
        return [f"{where}: no `gear` (climb, sidegrades, parts): {GEAR_RULE}"]
    climb, side, parts = g.get("climb", {}), g.get("sidegrades", []), g.get("parts", {})
    out = [f"{where}: climb type `{k}` is not one of {', '.join(CLIMB_KINDS)}" for k in climb if k not in CLIMB_KINDS]
    out += [f"{where}: part `{m}` gives no reason starting {', '.join(PART_REASONS)}"
            for m, why in parts.items() if not str(why).startswith(PART_REASONS)]
    sorted_ = list(climb.values()) + list(side) + list(parts)
    named = c.get("materials", []) + [m for e in c.get("also", []) for m in e.get("materials", [])]
    out += [f"{where}: `{m}` is sorted twice in `gear`" for m, n in Counter(sorted_).items() if n > 1]
    out += [f"{where}: `{m}` is named but not sorted into climb, sidegrades or parts" for m in named if m not in sorted_]
    out += [f"{where}: `gear` sorts `{m}`, which the cell does not name" for m in sorted_ if m not in named]
    return out


def aliases(name):
    """The names a role-table row answers to: the whole name and each comma- or 'and'-separated part."""
    base = re.sub(r"\([^)]*\)", "", name).strip().lower()
    parts = [p.strip() for chunk in base.split(",") for p in re.split(r"\s+and\s+", chunk)]
    return {base} | {p for p in parts if p}


def load_roles():
    """Role-table rows: [{name, act, status, where, names}] from the first table after '## Role table'."""
    rows, inside = [], False
    for line in open(ROLES, encoding="utf-8"):
        if line.startswith("## "):
            inside = line.strip() == "## Role table"
            continue
        if not inside or not line.startswith("|") or line.startswith("| ---") or line.startswith("| Material"):
            continue
        cells = [c.strip() for c in line.strip().strip("|").split("|")]
        if len(cells) < 5:
            continue
        m = re.search(r"\d+", cells[1])
        rows.append({"name": cells[0], "act": int(m.group()) if m else 0, "where": cells[3], "status": cells[4],
                     "names": aliases(cells[0])})
    return rows


def load_ladder():
    out = {}
    for p in sorted(glob.glob(os.path.join(LADDER, "*.json"))):
        spec = json.load(open(p, encoding="utf-8"))
        out[spec.get("pillar", os.path.basename(p)[:-5])] = spec
    return out


def check(ladder, rows, subs, mods):
    problems, used = [], defaultdict(list)   # used: role row index -> [(pillar, act)]
    index = defaultdict(list)
    for i, r in enumerate(rows):
        for n in r["names"]:
            index[n].append(i)
    for n, idx in sorted(index.items()):
        if len(set(idx)) > 1:
            problems.append(f"role table: `{n}` names {len(set(idx))} rows ({'; '.join(rows[i]['name'] for i in sorted(set(idx)))}): a material has one role")
    for p in PILLARS:
        if p not in ladder:
            problems.append(f"`{p}`: no ladder file")
    for p, spec in ladder.items():
        if p not in PILLARS:
            problems.append(f"`{p}`: not a pillar ({', '.join(PILLARS)})")
            continue
        acts = spec.get("acts", {})
        for a in ACTS:
            c = acts.get(str(a))
            where = f"{p} {a}"
            if not c:
                problems.append(f"{where}: no cell")
                continue
            entries = [(where, c)] + [(f"{where} also {i + 1}", e) for i, e in enumerate(c.get("also", []))]
            for w, e in entries:
                for k in ("verb", "gate", "status") if e is c else ("verb", "status"):
                    if not e.get(k):
                        problems.append(f"{w}: no {k}")
                if e.get("status") not in STATUS:
                    problems.append(f"{w}: status `{e.get('status')}` is not one of {', '.join(STATUS)}")
                if e.get("status") in OPEN and not re.match(r"^#\d+", e.get("issue", "")):
                    problems.append(f"{w}: a {e.get('status')} entry names its issue")
                for ref in e.get("by", []):
                    key, why = resolve(ref, subs, mods)
                    if not key:
                        problems.append(f"{w}: by {why}")
                    elif (sub_act(subs[key]) or 0) > a:
                        problems.append(f"{w}: `{key}` opens at Act {subs[key]['act']}, after this cell")
                for m in e.get("materials", []):
                    hits = sorted(set(index.get(m.lower(), [])))
                    if len(hits) != 1:
                        problems.append(f"{w}: material `{m}` names {len(hits)} role rows")
                        continue
                    if rows[hits[0]]["act"] > a:
                        problems.append(f"{w}: material `{m}` is Act {rows[hits[0]]['act']}, after this cell")
                    used[hits[0]].append((p, a))
        if p == GEAR_PILLAR:
            for a in ACTS:
                if acts.get(str(a)):
                    problems += gear_problems(a, acts[str(a)])
        for k in acts:
            if not k.isdigit() or int(k) not in ACTS:
                problems.append(f"{p}: act `{k}` is not 0 to 10")
    for i, r in enumerate(rows):
        if not used.get(i) and not RETIRED.match(r["status"]) and r["where"] not in ("-", "none"):
            problems.append(f"material `{r['name']}` (Act {r['act']}) is in no ladder cell: give it a job")
    return problems, used


def gear_warnings(ladder):
    acts = ladder.get(GEAR_PILLAR, {}).get("acts", {})
    return [w for a in ACTS if acts.get(str(a)) for w in gear_over(a, acts[str(a)])]


def render(ladder, rows, used, problems):
    L = ["# The tier ladder", "",
         "Generated by `tools/progression/check_ladder.py` from `docs/progression/ladder/*.json` and the role table in",
         "`material-roles.md`. Do not edit: change the pillar files (schema in `ladder/README.md`).", ""]
    cells = [(p, a, ladder[p]["acts"].get(str(a), {})) for p in PILLARS if p in ladder for a in ACTS]
    n = Counter(c.get("status", "hole") for _, _, c in cells)
    L += [f"{len(cells)} cells: " + ", ".join(f"{n[s]} {s}" for s in STATUS) + f". {len(problems)} problems.", "",
          "## The grid", "", "Acts: " + "; ".join(f"{a.act} {a.name}, the {a.age}" for a in declared_acts()) + ".", "",
          "● built · ◐ wired, code or art owed · ○ designed · ✗ hole", "",
          "| Pillar | " + " | ".join(str(a) for a in ACTS) + " |", "|---|" + "---|" * len(ACTS)]
    for p in PILLARS:
        if p in ladder:
            L.append(f"| {PILLARS[p]} | " + " | ".join(STATUS.get(ladder[p]['acts'].get(str(a), {}).get('status'), '✗') for a in ACTS) + " |")
    if GEAR_PILLAR in ladder:
        L += ["", "## Gear per act", "", "Ian, 2026-12-11 (#2482): \"I'm thinking up to 5 materials per act - 3 different "
              "\"sidegrades\" (at a maximum) and a progression of 3 types of materials\".", "", GEAR_RULE, "",
              "| Act | Climb | Sidegrades | Count | Parts (not counted) |", "| --- | --- | --- | --- | --- |"]
        for a in ACTS:
            g = ladder[GEAR_PILLAR]["acts"].get(str(a), {}).get("gear", {})
            climb, side = g.get("climb", {}), g.get("sidegrades", [])
            cl = ", ".join(f"{climb[k]} ({k})" for k in CLIMB_KINDS if k in climb)
            parts = "; ".join(f"{m} ({why})" for m, why in g.get("parts", {}).items())
            n = len(climb) + len(side)
            count = f"{n} (over)" if n > MAX_GEAR or len(side) > MAX_SIDEGRADES else str(n)
            L.append(f"| {a} | {cl} | {', '.join(side)} | {count} | {parts} |")
    if problems:
        L += ["", "## Problems", ""] + [f"- {x}" for x in problems]
    L += ["", "## Materials by act", "", "Each live row of the role table and the cells that use it.", "",
          "| Act | Material | Role | Used in |", "| --- | --- | --- | --- |"]
    for i, r in sorted(enumerate(rows), key=lambda x: (x[1]["act"], x[1]["name"].lower())):
        if RETIRED.match(r["status"]) or r["where"] in ("-", "none"):
            continue
        u = ", ".join(f"{PILLARS[p]} {a}" for p, a in sorted(used.get(i, []), key=lambda x: (x[1], x[0]))) or "**none**"
        L.append(f"| {r['act']} | {r['name']} | {r['where']} | {u} |")
    for p in PILLARS:
        if p not in ladder:
            continue
        L += ["", f"## {PILLARS[p]}", "", "| Act | Verb | Materials | Gate | Delivered by | Status |",
              "| --- | --- | --- | --- | --- | --- |"]
        for a in ACTS:
            c = ladder[p]["acts"].get(str(a), {})
            st = STATUS.get(c.get("status"), "✗") + " " + c.get("status", "hole") + (f" {c['issue']}" if c.get("issue") else "")
            verb = c.get("verb", "") + (f" _{c['notes']}_" if c.get("notes") else "")
            by = ", ".join(f"`{b}`" for b in c.get("by", []))
            L.append(f"| {a} | {verb} | {', '.join(c.get('materials', []))} | {c.get('gate', '')} | {by} | {st} |")
            for e in c.get("also", []):
                est = STATUS.get(e.get("status"), "✗") + " " + e.get("status", "hole") + (f" {e['issue']}" if e.get("issue") else "")
                eby = ", ".join(f"`{b}`" for b in e.get("by", []))
                L.append(f"| {a} also | {e.get('verb', '')} | {', '.join(e.get('materials', []))} | {e.get('gate', '')} | {eby} | {est} |")
    return "\n".join(L) + "\n"


def main(argv):
    rows, ladder = load_roles(), load_ladder()
    _, subs, mods, _ = load_matrix()
    problems, used = check(ladder, rows, subs, mods)
    text = render(ladder, rows, used, problems)
    problems += ages.run(rows, subs, mods, "--check" in argv)
    # split into parts past the size limit, as the committed report is (split_report.py, #1069); the parts sit in
    # ladder/ beside the pillar files, and only files marked as parts are ever replaced or removed there (#3459)
    if "--check" in argv:
        if split_report.check(REPORT, text):
            problems.append("docs/progression/ladder.md is stale: run tools/progression/check_ladder.py")
    else:
        split_report.write(REPORT, text)
    for x in problems:
        print(x)
    for x in gear_warnings(ladder):
        print(f"warning: {x}")
    open_cells = sum(1 for s in ladder.values() for c in s.get("acts", {}).values() if c.get("status") != "built")
    print(f"{len(problems)} problems; {open_cells} cells not yet built", file=sys.stderr)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
