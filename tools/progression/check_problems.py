#!/usr/bin/env python3
"""Check the problem register: later-tier problems have several distinct roads (README § Principles, "Many roads").

    python3 tools/progression/check_problems.py            (check, then write docs/progression/problems.md)
    python3 tools/progression/check_problems.py --check    (check, and fail when problems.md is stale)

Reads docs/progression/problems.json and the matrix (check_matrix.load_matrix). Many roads is a principle, not a rule
(Ian, 2026-11-30), so it exits 1 only on a malformed entry or a stale problems.md; problems short of the aim and roads
that may not feel distinct are reported as notes. Needs no content index.

Schema, one entry of "problems":
    id       short slug, unique
    act      0 to 10, the act the problem first faces the player
    problem  the obstacle or goal, in a sentence (a hazard, a place to reach, a boss, a gate, a material or job)
    test     the condition the game checks, stated as a property (heat, dose, air, vibration, a quantity delivered),
             not as an item, so any system that changes the property is an answer: the test IS the problem
    roads are the known roads, examples that show the problem is open to several lenses, never the expected answers
    roads    [{lens, how, verb, by, status, issue}]: lens from LENSES; verb = what the player does on this road, in a
             few words (optional, but roads without one can't be judged distinct); by = matrix subsystems that open
             at or before the act; status built, wired, designed or hole; wired, designed and hole name an issue
    gap      optional "#N": the problem is short of the aim today and that issue owns the fix
    notes    optional

Aim (reported): distinct lenses >= 2 from Act 4 and >= 3 from Act 7 (min_lenses); within a problem, no two roads
share a lens and a verb.
"""
import json, os, re, sys
from collections import Counter
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from check_matrix import load_matrix, resolve, act as sub_act
from world import ROOT

REGISTER = os.path.join(ROOT, "docs/progression/problems.json")
REPORT = os.path.join(ROOT, "docs/progression/problems.md")
LENSES = {
    "fight": "melee and ranged combat, guns",
    "magic": "spells, rituals, Source, Resonance",
    "summon": "servants, drones, tamed fighters",
    "alchemy": "draughts, oils, curses, tonics",
    "tech": "machines, contraptions, power, artillery",
    "build": "blocks placed: walls, bridges, shielding, sealed rooms",
    "move": "vehicles and traversal",
    "gear": "what you wear or wield: Tinkers traits and modifiers, suits",
    "stealth": "not being noticed",
    "husbandry": "animals, crops, bees",
    "people": "towns, trade, residents",
    "knowledge": "scouting, instruments, maps",
}
STATUS = {"built": "●", "wired": "◐", "designed": "○", "hole": "✗"}
OPEN = {"wired", "designed", "hole"}
ISSUE = re.compile(r"^#\d+$")


def min_lenses(a):
    return 3 if a >= 7 else 2 if a >= 4 else 1


def check(spec, subs, mods):
    """Returns (errors, notes): errors are malformed entries; notes are shortfalls against the principle."""
    problems, notes, seen = [], [], set()
    for p in spec.get("problems", []):
        pid, a = p.get("id", "?"), p.get("act")
        if pid in seen:
            problems.append(f"`{pid}`: duplicate id")
        seen.add(pid)
        if not isinstance(a, int) or not 0 <= a <= 10:
            problems.append(f"`{pid}`: act `{a}` is not 0 to 10")
            continue
        for k in ("problem", "test", "roads"):
            if not p.get(k):
                problems.append(f"`{pid}`: no {k}")
        for i, r in enumerate(p.get("roads", []), 1):
            w = f"`{pid}` road {i}"
            if r.get("lens") not in LENSES:
                problems.append(f"{w}: lens `{r.get('lens')}` is not one of {', '.join(LENSES)}")
            if not r.get("how"):
                problems.append(f"{w}: no how")
            if r.get("status") not in STATUS:
                problems.append(f"{w}: status `{r.get('status')}` is not one of {', '.join(STATUS)}")
            if r.get("status") in OPEN and not ISSUE.match(r.get("issue", "")):
                problems.append(f"{w}: a {r.get('status')} road names its issue")
            for ref in r.get("by", []):
                key, why = resolve(ref, subs, mods)
                if not key:
                    problems.append(f"{w}: by {why}")
                elif (sub_act(subs[key]) or 0) > a:
                    problems.append(f"{w}: `{key}` opens at Act {subs[key]['act']}, after this problem")
        notes += distinct_notes(pid, p.get("roads", []))
        n = len({r.get("lens") for r in p.get("roads", [])})
        if n < min_lenses(a) and not ISSUE.match(p.get("gap", "")):
            notes.append(f"`{pid}` (Act {a}): {n} lens(es), the aim is {min_lenses(a)}")
        elif n >= min_lenses(a) and p.get("gap"):
            notes.append(f"`{pid}`: has {n} lenses, so its `gap` {p['gap']} can go")
    return problems, notes


def distinct_notes(pid, roads):
    """Roads that may not feel distinct: two with the same lens and verb, or a road with no verb to judge by."""
    out, seen = [], {}
    for i, r in enumerate(roads, 1):
        verb = (r.get("verb") or "").strip().lower()
        if not verb:
            continue
        key = (r.get("lens"), verb)
        if key in seen:
            out.append(f"`{pid}` roads {seen[key]} and {i}: same lens and verb ({key[0]}: {verb}), so one road")
        seen.setdefault(key, i)
    unjudged = sum(1 for r in roads if not (r.get("verb") or "").strip())
    if unjudged and len(roads) > 1:
        out.append(f"`{pid}`: {unjudged} road(s) without a `verb`, so distinctness is unjudged")
    return out


def render(spec, problems, notes):
    rows = sorted(spec.get("problems", []), key=lambda p: (p.get("act", 0), p.get("id", "")))
    roads = [r for p in rows for r in p.get("roads", [])]
    n = Counter(r.get("status") for r in roads)
    L = ["# The problem register", "",
         "Generated by `tools/progression/check_problems.py` from `problems.json`. Do not edit. The many-roads",
         "principle (`README.md` § Principles): aim for roads from two lenses from Act 4 and three from Act 7, each road",
         "a distinct thing to do, and the game tests a condition, not a key item. The roads below are known examples,",
         "not the answers: anything that meets a problem's test solves it.", "",
         f"{len(rows)} problems, {len(roads)} roads: " + ", ".join(f"{n[s]} {s}" for s in STATUS) +
         f". {len(problems)} errors, {len(notes)} notes against the principle.", "",
         "## Summary", "", "| Act | Problem | Lenses (have/aim) | Built roads | Gap |", "| --- | --- | --- | --- | --- |"]
    for p in rows:
        lenses = sorted({r.get("lens") for r in p.get("roads", [])})
        built = sum(1 for r in p.get("roads", []) if r.get("status") == "built")
        L.append(f"| {p['act']} | {p['id']} | {', '.join(lenses)} ({len(lenses)}/{min_lenses(p['act'])}) | "
                 f"{built} of {len(p.get('roads', []))} | {p.get('gap', '')} |")
    if problems:
        L += ["", "## Errors", ""] + [f"- {x}" for x in problems]
    if notes:
        L += ["", "## Notes against the principle", ""] + [f"- {x}" for x in notes]
    L += ["", "## Lenses", "", "| Lens | Covers |", "| --- | --- |"] + [f"| {k} | {v} |" for k, v in LENSES.items()]
    for p in rows:
        L += ["", f"## Act {p['act']}: {p['id']}", "", p.get("problem", ""), "", f"**Test:** {p.get('test', '')}", ""]
        if p.get("notes"):
            L += [f"_{p['notes']}_", ""]
        L += ["| Lens | Verb | Road | Delivered by | Status |", "| --- | --- | --- | --- | --- |"]
        for r in p.get("roads", []):
            st = STATUS.get(r.get("status"), "✗") + " " + r.get("status", "hole") + (f" {r['issue']}" if r.get("issue") else "")
            L.append(f"| {r.get('lens')} | {r.get('verb', '')} | {r.get('how', '')} | "
                     f"{', '.join(f'`{b}`' for b in r.get('by', []))} | {st} |")
    return "\n".join(L) + "\n"


def main(argv):
    spec = json.load(open(REGISTER, encoding="utf-8"))
    _, subs, mods, _ = load_matrix()
    problems, notes = check(spec, subs, mods)
    text = render(spec, problems, notes)
    if "--check" in argv:
        old = open(REPORT, encoding="utf-8").read() if os.path.exists(REPORT) else ""
        if old != text:
            problems.append("docs/progression/problems.md is stale: run tools/progression/check_problems.py")
    else:
        open(REPORT, "w", encoding="utf-8").write(text)
    for x in problems:
        print(x)
    for x in notes:
        print(f"note: {x}")
    print(f"{len(problems)} errors, {len(notes)} notes", file=sys.stderr)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
