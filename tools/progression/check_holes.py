#!/usr/bin/env python3
"""Find holes the ledger and data pack leave: recipes the pack offers that can't be made, and cut things still made.

    python3 tools/progression/check_holes.py [--index DIR] [--family FAMILY] [--out FILE]

Effective recipes = every jar's recipes (content index), minus the data pack's disabled ones, plus its new or replaced
ones. Reports, per family (by recipe namespace):
  empty-tag    a recipe ingredient names a tag no item is in (vanilla, NeoForge, jars, the data pack and our mods)
  missing-item a recipe names an item no jar or mod registers
  cut-made     a recipe still makes an item the ledger cuts (a leak)
  cut-used     an enabled recipe needs an item the ledger cuts (it can never be made)
Only recipes the data pack touched are checked for empty-tag and missing-item, unless --all.
"""
import os, re, sys
from collections import defaultdict
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import world


def main(argv):
    idxdir = argv[argv.index("--index") + 1] if "--index" in argv else "/home/user/content-index"
    fam_only = argv[argv.index("--family") + 1] if "--family" in argv else None
    check_all = "--all" in argv
    w = world.load(idxdir)
    items, recipes, touched, resolve, cut, nsfam = w.items, w.recipes, w.touched, w.resolve, w.cut, w.nsfam
    problems = defaultdict(list)
    def scan(o, rid, out_ids, in_ids, key=None):
        if isinstance(o, dict):
            if "tag" in o and isinstance(o["tag"], str) and key != "result":
                if not resolve(o["tag"].split(":", 1)[0] + ":item/" + o["tag"].split(":", 1)[1] if ":" in o["tag"] else "minecraft:item/" + o["tag"]):
                    in_ids.append(("#" + o["tag"], "empty"))
            for k in ("item", "id"):
                v = o.get(k)
                if isinstance(v, str) and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_/.-]+", v):
                    (out_ids if key in ("result", "results", "output", "outputs") else in_ids).append((v, "item"))
            for k, v in o.items():
                if k in ("neoforge:conditions", "conditions", "type"):
                    continue
                scan(v, rid, out_ids, in_ids, k if k in ("result", "results", "output", "outputs", "key", "ingredients", "ingredient") else key)
        elif isinstance(o, list):
            for v in o:
                scan(v, rid, out_ids, in_ids, key)
        elif isinstance(o, str) and key in ("result", "output") and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_/.-]+", o):
            out_ids.append((o, "item"))

    for rid, j in recipes.items():
        if not isinstance(j, dict):
            continue
        if not w.enabled(j):
            continue
        ns = rid.split(":")[0]
        fam = nsfam.get(ns, "?")
        if fam_only and fam != fam_only:
            continue
        outs, ins = [], []
        scan(j, rid, outs, ins)
        for o, _ in outs:
            if o in cut:
                problems[fam].append(f"cut-made {rid} -> {o} (cut by {cut[o]})")
        for i, kind in ins:
            if kind == "item" and i in cut:
                problems[fam].append(f"cut-used {rid} needs {i} (cut by {cut[i]})")
        if rid in touched or check_all:
            for i, kind in ins:
                if kind == "empty":
                    problems[fam].append(f"empty-tag {rid} needs {i}")
                elif i not in items and not i.startswith("minecraft:") and i != "minecraft:air":
                    problems[fam].append(f"missing-item {rid} names {i}")
            for o, _ in outs:
                if o not in items and not o.startswith("minecraft:"):
                    problems[fam].append(f"missing-item {rid} makes {o}")
    out = []
    for fam in sorted(problems):
        ps = sorted(set(problems[fam]))
        counts = defaultdict(int)
        for p in ps:
            counts[p.split()[0]] += 1
        out.append(f"## {fam}: " + ", ".join(f"{k} {v}" for k, v in sorted(counts.items())))
        out += ps
    text = "\n".join(out) + "\n"
    if "--out" in argv:
        open(argv[argv.index("--out") + 1], "w").write(text)
    print("\n".join(l for l in out if l.startswith("## ")))

if __name__ == "__main__":
    main(sys.argv[1:])
