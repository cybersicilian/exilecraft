#!/usr/bin/env python3
"""Each act's signature technological challenge (Ian, 2026-12-05): one build per act that asks a new kind of problem.

Ian: "Each act should have a signature technological challenge", then: "Each act in the pacing should require a new
type of challenge as well, not just 'get more resources'." An act tab (tools/advancements/tabs/<tab>.json) names its
challenge in a `signature` block beside its nodes:

    "signature": {"node": "steam", "type": "balancing", "challenge": "one plain sentence", "keystones": ["create:steam_engine"]}

The rules, checked here and by gen.py (so CI runs them through `gen.py --check`):
  - every act 0-10 has exactly one signature, on a required node of its own tab, framed "challenge";
  - its `type` is one of TYPES below, and no two acts share a type: each act's challenge is a new kind of problem;
  - every keystone (the items that make the challenge) opens in the signature's act or the one before it (a step
    opened by the previous boss's drop sits in the next tab: docs/progression/acts/acts-4-7.md § Which tab a step
    sits in), never earlier, which would spend the challenge before its act, and never later, which leaves the act
    without it. A keystone's act is its ledger row's (an exact row, else the last glob that matches, as build.py reads).

    python3 tools/advancements/signatures.py           # check, and write docs/progression/signatures.md
    python3 tools/advancements/signatures.py --check   # write nothing; exit 1 on a problem or a stale page
"""
import csv
import fnmatch
import glob
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
TABS = os.path.join(ROOT, "tools", "advancements", "tabs")
LEDGER = os.path.join(ROOT, "docs", "progression", "ledger")
PAGE = os.path.join(ROOT, "docs", "progression", "signatures.md")
HIDDEN = {"cut", "hide", "merge"}

# The kinds of problem a challenge can pose, in the order the acts first pose them. A new kind goes here with the one
# question it makes the player answer; "more of the same" is never one.
TYPES = {
    "siting": "Where? The build works only in the right place in the world.",
    "combining": "Two systems at once: separate supplies must meet in one machine.",
    "balancing": "Ratios: size the parts to each other, or the line runs at its weakest part.",
    "transmission": "Distance: carry power away from where it is made.",
    "routing": "Addresses: the right thing reaches the right place without you.",
    "coordination": "Sharing: several machines use one line without colliding.",
    "prospecting": "The unseen: learn what is there before you commit to it.",
    "purity": "Contamination: the process fails unless its room is clean.",
    "recursion": "Teach, don't make: the system makes the parts of the parts.",
    "life_support": "A world that kills: the machine keeps you alive where you go.",
    "synthesis": "Everything at once: every earlier discipline in one build.",
}


def load_tabs():
    tabs = []
    for p in sorted(glob.glob(os.path.join(TABS, "*.json"))):
        t = json.load(open(p, encoding="utf-8"))
        t["_file"] = os.path.relpath(p, ROOT)
        tabs.append(t)
    return tabs


def ledger_acts():
    """item id -> act (int, or None when cut), and the glob rows in file order, for keystone lookups."""
    exact, globs = {}, []
    for f in sorted(glob.glob(os.path.join(LEDGER, "*.csv"))):
        for r in csv.DictReader(open(f, newline="", encoding="utf-8")):
            it, act = r.get("item", ""), r.get("act", "")
            value = int(act) if act.isdigit() and r.get("change") not in HIDDEN else None
            if "*" in it or "[" in it:
                globs.append((it, value))
            else:
                exact[it] = value
    return exact, globs


def keystone_act(item, exact, globs):
    if item in exact:
        return exact[item], True
    for pat, act in reversed(globs):
        if fnmatch.fnmatchcase(item, pat):
            return act, True
    return None, False


def problems(tabs, ledger=None):
    out = []
    exact, globs = ledger or ledger_acts()
    acts = {}
    for t in tabs:
        if "act" not in t:
            if "signature" in t:
                out.append(f"{t['_file']}: a trade tab has no signature challenge")
            continue
        sig, f = t.get("signature"), t["_file"]
        if not sig:
            out.append(f"{f}: act {t['act']} has no `signature` (its technological challenge)")
            continue
        acts[t["act"]] = t
        node = t.get("nodes", {}).get(sig.get("node"))
        if node is None:
            out.append(f"{f}: signature node {sig.get('node')!r} is not a node of this tab")
        else:
            if not node.get("required", True):
                out.append(f"{f}: signature node {sig['node']} must be required")
            if node.get("frame") != "challenge":
                out.append(f"{f}: signature node {sig['node']} must be framed \"challenge\"")
        if sig.get("type") not in TYPES:
            out.append(f"{f}: signature type {sig.get('type')!r} is not one of {', '.join(TYPES)}")
        if not (isinstance(sig.get("challenge"), str) and sig["challenge"].strip()):
            out.append(f"{f}: signature needs a `challenge` sentence")
        for k in sig.get("keystones", []):
            act, known = keystone_act(k, exact, globs)
            if not known:
                out.append(f"{f}: keystone {k} has no ledger row")
            elif act is None:
                out.append(f"{f}: keystone {k} is cut, hidden or merged in the ledger")
            elif act < t["act"] - 1:
                out.append(f"{f}: keystone {k} opens at Act {act}, before its challenge (Act {t['act']})")
            elif act > t["act"]:
                out.append(f"{f}: keystone {k} opens at Act {act}, after its challenge (Act {t['act']})")
    for a in range(11):
        if a not in acts and not any(p.endswith(f"act {a} has no `signature` (its technological challenge)") for p in out):
            out.append(f"act {a} has no tab with a signature challenge")
    seen = {}
    for a, t in sorted(acts.items()):
        ty = t["signature"].get("type")
        if ty in seen:
            out.append(f"{t['_file']}: type {ty!r} is already Act {seen[ty]}'s challenge; each act poses a new kind")
        seen.setdefault(ty, a)
    return out


def page(tabs):
    lines = [
        "# Signature challenges",
        "",
        "Generated by `tools/advancements/signatures.py` from the act tabs' `signature` blocks. Do not edit: change the tab.",
        "",
        "Ian, 2026-12-05: \"Each act should have a signature technological challenge\", and \"Each act in the pacing should",
        "require a new type of challenge as well, not just 'get more resources'.\" Each act's challenge is one required node",
        "of its tab, framed as a challenge (the purple frame, announced to the server like a boss), and it poses a kind of",
        "problem no earlier act posed. The boss waits on it like every required node.",
        "",
        "| Act | Age | Challenge | Kind | What is new | Node | Keystones |",
        "|---|---|---|---|---|---|---|",
    ]
    ages = ["Copper", "Brass", "Silver", "Electric", "Steel", "Alloy", "Echo", "Silicon", "Void", "Orbital", "Starfire"]
    for t in sorted((t for t in tabs if "act" in t and t.get("signature")), key=lambda t: t["act"]):
        s, n = t["signature"], t["nodes"].get(t["signature"]["node"], {})
        keys = ", ".join(f"`{k}`" for k in s.get("keystones", [])) or "(unbuilt: the node waits on its item)"
        lines.append(f"| {t['act']} | {ages[t['act']]} | **{n.get('title', s['node'])}** | {s['type'].replace('_', ' ')} | "
                     f"{s['challenge']} | `{t['tab']}/{s['node']}` | {keys} |")
    lines += ["", "## The kinds", "", "| Kind | The question it asks |", "|---|---|"]
    lines += [f"| {k.replace('_', ' ')} | {v} |" for k, v in TYPES.items()]
    return "\n".join(lines) + "\n"


def main(argv):
    tabs = load_tabs()
    found = problems(tabs)
    for p in found:
        print("PROBLEM", p)
    text = page(tabs)
    # The prospecting reference below the generated tables is maintained by hand.
    current = open(PAGE, encoding="utf-8").read() if os.path.exists(PAGE) else ""
    _, marker, notes = current.partition("\n## The ore-cue ladder")
    text += marker + notes
    stale = current != text
    if "--check" in argv:
        if stale:
            print(f"stale: {os.path.relpath(PAGE, ROOT)} (run tools/advancements/signatures.py)")
        return 1 if found or stale else 0
    if stale:
        open(PAGE, "w", encoding="utf-8").write(text)
        print(f"wrote {os.path.relpath(PAGE, ROOT)}")
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
