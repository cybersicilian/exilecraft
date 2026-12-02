#!/usr/bin/env python3
"""Chipped's bench reads one recipe per input: list every item that is an input of two `chipped:workbench` recipes.

Chipped 4.0.2, read from the jar: WorkbenchMenu.updateResults asks RecipeManager.getRecipeFor(WORKBENCH, input) for
the FIRST recipe whose any ingredient matches the stack, and ChippedRecipe.getResults then joins the items of every
ingredient (tag) of THAT recipe which holds the stack. Tags in two different recipes never add up, so an item that is
an input of two recipes shows one group or the other.

    python3 tools/progression/check_bench.py --index IDX [--root REPO] [--json OUT]      (regen.sh --check runs it, #1591)

Reads: every jar's content index (tags and recipes), our mods' resources and the repo's data packs (tags with
`replace`, recipes by id, `neoforge:false` and recipe rules applied). Exit 1 when an item sits in two recipes.
Also lists, as notes: a recipe ingredient that resolves to nothing, a required tag entry that no jar registers (the
whole tag would fail to load), and an item that sits in two tags of ONE recipe (it works: the groups add up, and the
item shared by both tags is listed twice).
"""
import argparse, glob, json, os, sys
from collections import defaultdict

TYPE = "chipped:workbench"


def norm(i):
    return i if ":" in i else "minecraft:" + i


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--index", required=True)
    ap.add_argument("--root", default=os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))
    ap.add_argument("--json")
    ap.add_argument("--quiet", action="store_true", help="summary only")
    ap.add_argument("--where", nargs="*", default=[], help="print the recipes and groups these items sit in")
    a = ap.parse_args()
    root = os.path.abspath(a.root)

    items = set()
    tags = defaultdict(list)       # "ns:path" (item tags) -> [(entry, required)]
    recipes = {}                   # id -> (json, where)

    def add_tag(tid, values, replace):
        if replace:
            tags[tid] = []
        for v in values:
            if isinstance(v, str):
                tags[tid].append((v, True))
            elif isinstance(v, dict) and v.get("id"):
                tags[tid].append((v["id"], v.get("required", True)))

    def walk(d, where):
        for i in d.get("items", []) + d.get("blocks", []):
            items.add(i)
        for k in d.get("lang", {}):
            p = k.split(".")
            if p[0] in ("item", "block") and len(p) == 3:
                items.add(p[1] + ":" + p[2])
        for t, v in d.get("tags", {}).items():
            ns, path = t.split(":", 1)
            for kind in ("item/", "items/"):
                if path.startswith(kind):
                    add_tag(ns + ":" + path[len(kind):], v or [], False)  # the index does not keep `replace`
        for r, j in d.get("recipes", {}).items():
            if isinstance(j, dict) and j.get("type") == TYPE:
                recipes[r] = (j, where)
        for name, sub in d.get("jarjar", {}).items():
            walk(sub, where + "!" + name)

    files = sorted(glob.glob(os.path.join(a.index, "*.json")),
                   key=lambda f: (f.endswith("_src_main_resources.json") or "_src_main_resources" in f, f))
    for f in files:
        if "_src_main_resources" in os.path.basename(f):
            continue  # our own mods are read from the repo below, so the answer follows the working tree
        try:
            walk(json.load(open(f)), os.path.basename(f)[:-5])
        except Exception as e:
            print("skip", f, e, file=sys.stderr)

    # our mods' resources, then the data packs: later wins for a recipe id, `replace` clears a tag
    bases = sorted(p for depth in ("*", "*/*") for kind in ("main", "generated")
                   for p in glob.glob(os.path.join(root, "mods", depth, "src", kind, "resources", "data")))
    for f in files:  # their items (for existence only)
        if "_src_main_resources" in os.path.basename(f):
            try:
                d = json.load(open(f))
                items.update(d.get("items", []) + d.get("blocks", []))
            except Exception:
                pass
    packs = [os.path.join(root, "datapacks", p, "data") for p in ("exile-tags", "exile-ores", "exile-world", "exile-progression")]
    disabled = set()
    jar_bench = set(recipes)
    for base in bases + packs:
        if not os.path.isdir(base):
            continue
        for kind in ("item", "items"):
            for p in sorted(glob.glob(os.path.join(base, "*", "tags", kind, "**", "*.json"), recursive=True)):
                rel = os.path.relpath(p, base).split(os.sep)
                tid = rel[0] + ":" + "/".join(rel[3:])[:-5]
                try:
                    j = json.load(open(p))
                except Exception as e:
                    print("bad tag", p, e, file=sys.stderr)
                    continue
                add_tag(tid, j.get("values", []), bool(j.get("replace")))
        for p in sorted(glob.glob(os.path.join(base, "*", "recipe", "**", "*.json"), recursive=True)):
            rel = os.path.relpath(p, base).split(os.sep)
            rid = rel[0] + ":" + "/".join(rel[2:])[:-5]
            try:
                j = json.load(open(p))
            except Exception:
                continue
            conds = j.get("neoforge:conditions", []) if isinstance(j, dict) else []
            if any(isinstance(c, dict) and c.get("type") == "neoforge:false" for c in conds):
                recipes.pop(rid, None)
                disabled.add(rid)
            elif isinstance(j, dict) and j.get("type") == TYPE:
                recipes[rid] = (j, os.path.relpath(p, root))
            elif rid in recipes:
                del recipes[rid]  # replaced by a recipe of another type

    # recipe rules (Exile Core removes these at load)
    try:
        sys.path.insert(0, os.path.join(root, "tools", "progression"))
        import recipe_rules
        rules = recipe_rules.load()
        for r in list(rules.drop({k: v[0] for k, v in recipes.items()})):
            recipes.pop(r, None)
            disabled.add(r)
        for r in list(recipes):
            if r in rules.remove.exact and not rules.keep.matches(r):
                recipes.pop(r, None)
                disabled.add(r)
    except Exception as e:
        print("recipe rules not applied:", e, file=sys.stderr)

    notes = []
    dropped = defaultdict(set)     # tag -> optional entries no jar registers (skipped at load, as in game)

    def resolve(tid, seen=None):
        seen = seen or set()
        if tid in seen:
            return set()
        seen.add(tid)
        out = set()
        for v, required in tags.get(tid, ()):
            if v.startswith("#"):
                out |= resolve(norm(v[1:]), seen)
            else:
                i = norm(v)
                if i in items:
                    out.add(i)
                elif required:
                    notes.append(f"required entry {i} of #{tid} is not registered by any jar (the tag would not load)")
                else:
                    dropped[tid].add(i)
        return out

    def ing_items(ing):
        """(label, items) for one ingredient of a bench recipe."""
        if isinstance(ing, list):
            out = set()
            for x in ing:
                out |= ing_items(x)[1]
            return "[list]", out
        if not isinstance(ing, dict):
            return str(ing), set()
        if "tag" in ing:
            return "#" + ing["tag"], resolve(norm(ing["tag"]))
        if "item" in ing:
            i = norm(ing["item"])
            return i, ({i} if i in items else set())
        return json.dumps(ing, sort_keys=True), set()

    where = defaultdict(lambda: defaultdict(list))   # item -> recipe -> [ingredient labels]
    sizes = {}
    used = set()
    for rid, (j, src) in sorted(recipes.items()):
        n = 0
        for ing in j.get("ingredients", []):
            label, got = ing_items(ing)
            used.add(label)
            if not got:
                notes.append(f"{rid}: ingredient {label} resolves to no item")
            elif len(got) == 1:
                notes.append(f"{rid}: group {label} holds one item ({next(iter(got))}), so it offers nothing")
            n += len(got)
            for i in got:
                where[i][rid].append(label)
        sizes[rid] = (len(j.get("ingredients", [])), n, src)

    gone = sorted(jar_bench - set(recipes))
    print(f"{len(recipes)} `{TYPE}` recipes after the data pack"
          + (f" (switched off or replaced away: {' '.join(gone)})" if gone else "") + ":")
    for rid, (ni, n, src) in sorted(sizes.items()):
        print(f"  {rid}: {ni} ingredients, {n} item entries  [{src}]")

    for i in a.where:
        i = norm(i)
        got = where.get(i)
        print(f"where {i}: " + ("; ".join(f"{r} via {', '.join(l)}" for r, l in sorted(got.items())) if got else "no bench recipe"))
    over = {i: r for i, r in where.items() if len(r) > 1}
    pairs = defaultdict(list)
    for i, r in sorted(over.items()):
        pairs[tuple(sorted(r))].append(i)
    print(f"\nItems that are an input of two or more recipes: {len(over)}")
    for key, its in sorted(pairs.items()):
        print(f"\n  {' + '.join(key)}: {len(its)} items")
        if a.quiet:
            continue
        by = defaultdict(list)
        for i in its:
            by[tuple((r, tuple(sorted(over[i][r]))) for r in key)].append(i)
        for groups, ii in sorted(by.items()):
            lab = " | ".join(",".join(g) for _, g in groups)
            print(f"    {lab}: {' '.join(sorted(ii))}")

    twice = {i: {r: l for r, l in rr.items() if len(l) > 1} for i, rr in where.items()}
    twice = {i: rr for i, rr in twice.items() if rr}
    print(f"\nNote: items in two tags of one recipe (groups add up; fine): {len(twice)}")
    if not a.quiet:
        agg = defaultdict(list)
        for i, rr in sorted(twice.items()):
            for r, l in rr.items():
                agg[(r, tuple(sorted(l)))].append(i)
        for (r, l), ii in sorted(agg.items()):
            print(f"    {r} {' + '.join(l)}: {' '.join(ii)}")
    # the pack's own looks groups that no bench recipe names (nobody can open them)
    dp = os.path.join(root, "datapacks", "exile-progression", "data")
    for p in sorted(glob.glob(os.path.join(dp, "chipped", "tags", "item", "exile", "*.json"))):
        t = "#chipped:exile/" + os.path.basename(p)[:-5]
        if t not in used:
            notes.append(f"{t} is in the data pack but in no bench recipe")
    nd = sum(len(v) for v in dropped.values())
    print(f"\nNote: optional tag entries no jar registers (skipped, as the game skips them): {nd} in {len(dropped)} tags")
    if not a.quiet:
        for t, v in sorted(dropped.items()):
            print(f"    #{t}: {' '.join(sorted(v))}")
    seen = set()
    notes = [n for n in notes if not (n in seen or seen.add(n))]
    print(f"\nNotes: {len(notes)}")
    if not a.quiet:
        for n in notes:
            print("   ", n)
    if a.json:
        json.dump({"recipes": {r: list(s) for r, s in sizes.items()}, "overlaps": {i: {r: l for r, l in rr.items()} for i, rr in over.items()},
                   "notes": notes}, open(a.json, "w"), indent=1, sort_keys=True)
    print(f"\nRESULT: {len(over)} overlapping inputs in {len(pairs)} recipe pairs" + ("" if over else " (ok)"))
    return 1 if over else 0


if __name__ == "__main__":
    sys.exit(main())
