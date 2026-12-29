#!/usr/bin/env python3
"""GTNH-style parts: machines are built from parts, never from raw ingots.

Ian, 2026-12-10: "emulate a bit of GTNH in terms of recipes" (the crafting audit, Proposal A). The pack already makes
plates, rods, wire and screws by hand, crank, rotation and factory (docs/progression/processing-ladders.md), but almost
nothing asked for them. This script reads tools/progression/gtnh.json and:

* for each `parts` entry, takes the recipe (our own file where we ship it, else the jar's copy from the content index),
  verifies the stock in big-grid recipes (their layout and both outputs belong to big_recipes.py), otherwise
  applies its `swap` (old ingredient -> new, on every slot that asks for exactly the old one) and its `pattern`/`key`,
  and writes it back: in place for our files, or as an override at the recipe's own id under
  `datapacks/exile-progression/data/<ns>/recipe/` for a jar's;
* writes each `recipes` entry as `exile_core:gtnh/<id>`;
* records which files it owns in tools/progression/gtnh.lock.json, so a rerun rebuilds a jar override from the jar
  again, and writes docs/progression/gtnh.md, the table of every rewrite.

A swap that matches no slot is an error, unless the new ingredient is already there (a rerun). A recipe the index lacks
and we don't ship is an error: a mod renamed it.

Usage: python3 tools/progression/gtnh.py [--index DIR] [--check]
"""
import argparse, copy, glob, json, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import big_recipes  # noqa: E402

CONF = os.path.join(ROOT, "tools/progression/gtnh.json")
LOCK = os.path.join(ROOT, "tools/progression/gtnh.lock.json")
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
DOC = os.path.join(ROOT, "docs/progression/gtnh.md")
SHIPPED = ["datapacks/*/data", "mods/*/src/main/resources/data"]


def ing(s):
    return {"tag": s[1:]} if s.startswith("#") else {"item": s}


def ours():
    """Recipe id -> path of every recipe file we ship."""
    out = {}
    for pat in SHIPPED:
        for root in glob.glob(os.path.join(ROOT, pat)):
            for f in glob.glob(os.path.join(root, "*/recipe/**/*.json"), recursive=True):
                rel = os.path.relpath(f, root).split(os.sep)
                out[rel[0] + ":" + "/".join(rel[2:])[:-5]] = f
    return out


def index_recipes(idx, wanted):
    found = {}
    for f in glob.glob(os.path.join(idx, "*.json")):
        try:
            d = json.load(open(f))
        except (OSError, ValueError):
            continue
        for k in wanted & set(d.get("recipes") or {}):
            found[k] = d["recipes"][k]
    return found


def slots(r):
    """Every ingredient slot of a grid recipe, as (container, key)."""
    if isinstance(r.get("key"), dict):
        return [(r["key"], k) for k in r["key"]]
    if isinstance(r.get("ingredients"), list):
        return [(r["ingredients"], i) for i in range(len(r["ingredients"]))]
    return []


def apply(rid, r, spec):
    r = copy.deepcopy(r)
    for old, new in (spec.get("swap") or {}).items():
        hit = [(c, k) for c, k in slots(r) if c[k] == ing(old)]
        if not hit:
            if any(c[k] == ing(new) for c, k in slots(r)):
                continue
            raise SystemExit(f"{rid}: no slot asks for {old}")
        for c, k in hit:
            c[k] = ing(new)
    if "pattern" in spec:
        r["pattern"] = spec["pattern"]
        r["key"] = {c: ing(v) for c, v in spec["key"].items()}
        used = set("".join(spec["pattern"])) - {" "}
        if used != set(r["key"]):
            raise SystemExit(f"{rid}: pattern and key disagree ({sorted(used ^ set(r['key']))})")
    conds = r.setdefault("neoforge:conditions", [])
    have = {c.get("modid") for c in conds if c.get("type") == "neoforge:mod_loaded"}
    need = {rid.split(":")[0]} | {x["item"].split(":")[0] for c, k in slots(r) for x in [c[k]]
                                    if isinstance(x, dict) and "item" in x}
    for m in sorted(need - have - {"minecraft"}):
        conds.append({"type": "neoforge:mod_loaded", "modid": m})
    return r


def check_grid_stock(grid, spec):
    """One generator owns both routes. Check each material swap without restoring the old small pattern."""
    rid = grid["id"]
    if "pattern" in spec:
        raise SystemExit(f"{rid}: define the pattern only in big_recipes")
    parts = list(grid["key"].values())
    for old, new in spec.get("swap", {}).items():
        if new not in parts or any(old in big_recipes.labels(v) for v in parts):
            raise SystemExit(f"{rid}: big recipe must replace {old} with {new}")


def build(idx):
    conf = json.load(open(CONF))
    lock = json.load(open(LOCK)) if os.path.exists(LOCK) else {}
    mine = ours()
    grids = {r["id"]: r for r in big_recipes.load_specs()}
    jar_ids = {rid for rid in conf["parts"] if rid not in mine or lock.get(rid) == "index"}
    jar = index_recipes(idx, jar_ids)
    files, newlock, rows = {}, {}, []
    for rid, spec in conf["parts"].items():
        if rid in jar_ids:
            if rid not in jar:
                raise SystemExit(f"{rid}: not in the index and not ours (renamed?)")
            base, ns_path = jar[rid], rid.split(":", 1)
            path = os.path.join(DP, ns_path[0], "recipe", ns_path[1] + ".json")
            newlock[rid] = "index"
        else:
            path = mine[rid]
            base = json.load(open(path))
            newlock[rid] = "ours"
        if rid in grids:
            check_grid_stock(grids[rid], spec)
        else:
            files[path] = apply(rid, base, spec)
        rows.append((spec["act"], rid, spec.get("why", ""), spec))
    for rid, r in conf.get("recipes", {}).items():
        r = {k: v for k, v in r.items() if not k.startswith("_")}
        files[os.path.join(DP, "exile_core/recipe/gtnh", rid + ".json")] = r
    return files, newlock, rows, conf


def doc(rows, conf):
    out = ["# GTNH-style parts", "",
           "Generated by `tools/progression/gtnh.py` from `tools/progression/gtnh.json`. Do not edit.", "",
           "Machines are built from parts: plates for housings, rods for shafts and cores, wire for current, screws "
           "where things are fastened, and each age's tier part (precision mechanism, electron tube, capacitor). "
           "The parts come from the processing ladders (hand, crank, rotation, factory; processing-ladders.md).", "",
           "| Act | Recipe | Change | Why |", "| --- | --- | --- | --- |"]
    for act, rid, why, spec in sorted(rows):
        ch = "; ".join(f"`{a}` → `{b}`" for a, b in (spec.get("swap") or {}).items())
        if "pattern" in spec:
            ch = (ch + "; " if ch else "") + "new shape: " + ", ".join(f"`{k}` {v}" for k, v in spec["key"].items())
        out.append(f"| {act} | `{rid}` | {ch} | {why} |")
    out += ["", "New recipes:", ""]
    for rid, r in conf.get("recipes", {}).items():
        out.append(f"- `exile_core:gtnh/{rid}` ({r['type']}): {r.get('_why', '')}")
    return "\n".join(out) + "\n"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--index", default=os.path.join(ROOT, "pack-run/content-index"))
    ap.add_argument("--check", action="store_true")
    a = ap.parse_args()
    files, lock, rows, conf = build(a.index)
    files[LOCK] = lock
    text = {p: (v if isinstance(v, str) else json.dumps(v, indent=2, ensure_ascii=False) + "\n") for p, v in files.items()}
    text[DOC] = doc(rows, conf)
    stale = [p for p, t in text.items() if not os.path.exists(p) or open(p).read() != t]
    if a.check:
        for p in stale:
            print("stale:", os.path.relpath(p, ROOT))
        sys.exit(1 if stale else 0)
    for p in stale:
        os.makedirs(os.path.dirname(p), exist_ok=True)
        open(p, "w").write(text[p])
    print(f"gtnh: {len(rows)} rewrites, {len(conf.get('recipes', {}))} new recipes, {len(stale)} files written")


if __name__ == "__main__":
    main()
