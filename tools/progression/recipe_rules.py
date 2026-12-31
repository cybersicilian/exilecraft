#!/usr/bin/env python3
"""The pack's recipe rules, read and written the way Exile Core applies them.

    python3 tools/progression/recipe_rules.py fold [--index DIR] [--ns A,B]   # removal files -> rule files
    python3 tools/progression/recipe_rules.py check                  # exit 1 if a removal file is left unfolded
    python3 tools/progression/recipe_rules.py stats                  # what the rules remove

Rule files live at data/<ns>/exile/recipe_rules/**.json in any data pack or mod. Each holds lists of ids or globs
(`*` is any run of characters, `/` included; nothing else is special):
  requires_mod    apply this file only with that provider (offline default assumes the full source pack)
  remove          recipe ids, dropped before parsing (what a `neoforge:false` override of that id did)
  remove_types    recipe type ids, dropped after parsing
  remove_outputs  result item ids, dropped after parsing (survives a mod renaming its recipe ids)
  keep            recipe ids no rule removes
Exile Core applies them in mixin/RecipeManagerRulesMixin; the matcher is libs/exile-rules recipes/RecipeRules, and both
are held to libs/exile-rules/src/test/resources/recipe_rules_cases.txt (test_recipe_rules.py runs the Python side).

Generators may still write a removal file (a recipe whose conditions hold `neoforge:false`). `fold` moves every such
file in datapacks/exile-progression into data/exile_core/exile/recipe_rules/progression/<namespace>.json and deletes
it. With --index (a content index, index_pack.sh) it writes `ns:*` or `ns:dir/*` where every recipe known under that
prefix is removed and none of ours lives there, so a mod update's new recipes there stay removed too. regen.sh runs it
last. Readers of recipes call `load().drop(recipes)` after laying the data pack over the jars' recipes.
"""
import glob, json, os, re, sys
from collections import defaultdict

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
RULE_DIR = "exile/recipe_rules"
FOLDED = os.path.join(DP, "exile_core", RULE_DIR, "progression")
LISTS = ("remove", "keep", "remove_types", "remove_outputs")


class IdPatterns:
    """Exact ids and `*` globs; mirrors IdPatterns.java."""

    def __init__(self, patterns=()):
        self.exact, self.prefixes, self.globs, self.size = set(), [], [], 0
        for p in patterns:
            p = p.strip()
            if not p:
                continue
            self.size += 1
            star = p.find("*")
            if star < 0:
                self.exact.add(p)
            elif star == len(p) - 1:
                self.prefixes.append(p[:-1])
            else:
                self.globs.append(re.compile(".*".join(re.escape(s) for s in p.split("*"))))

    def matches(self, i):
        if i is None:
            return False
        return i in self.exact or any(i.startswith(p) for p in self.prefixes) or any(g.fullmatch(i) for g in self.globs)


class Rules:
    """Every rule file's lists, merged; mirrors RecipeRules.java."""

    def __init__(self, specs=(), *, loaded_mods=None):
        merged = {k: [] for k in LISTS}
        for s in specs:
            if loaded_mods is not None and "requires_mod" in s and s["requires_mod"] not in loaded_mods:
                continue
            for k in LISTS:
                merged[k] += s.get(k, [])
        self.lists = merged
        self.remove, self.keep = IdPatterns(merged["remove"]), IdPatterns(merged["keep"])
        self.types, self.outputs = IdPatterns(merged["remove_types"]), IdPatterns(merged["remove_outputs"])

    def removes_by_id(self, rid):
        return self.remove.matches(rid) and not self.keep.matches(rid)

    def removes_parsed(self, rid, type_id, output_id):
        return not self.keep.matches(rid) and (self.types.matches(type_id) or self.outputs.matches(output_id))

    def removes(self, rid, recipe=None):
        """Whether the game drops this recipe. Without its JSON only id rules can say."""
        if self.removes_by_id(rid):
            return True
        if not isinstance(recipe, dict) or not (self.types.size or self.outputs.size):
            return False
        # Core reads the parsed recipe's one result (getResultItem): a by-product never removes a recipe.
        return self.removes_parsed(rid, recipe.get("type"), (result_ids(recipe) or [None])[0])

    def drop(self, recipes):
        """Delete from a {recipe id: JSON} map what the rules remove; returns the removed ids."""
        gone = {r for r, j in recipes.items() if self.removes(r, j)}
        for r in gone:
            del recipes[r]
        return gone


def result_ids(recipe):
    """The item ids a recipe JSON names as its result(s): `result`, `results`, `output`, as a string or {id|item}."""
    out = []

    def grab(v):
        if isinstance(v, str):
            out.append(v)
        elif isinstance(v, dict):
            for k in ("id", "item"):
                if isinstance(v.get(k), str):
                    out.append(v[k])
                    return
        elif isinstance(v, list):
            for x in v:
                grab(x)
    for k in ("result", "results", "output", "outputs"):
        if k in recipe:
            grab(recipe[k])
    return out


def is_removal(j):
    """A recipe file the game never loads: its conditions hold `neoforge:false`."""
    return isinstance(j, dict) and any(isinstance(c, dict) and c.get("type") == "neoforge:false"
                                       for c in j.get("neoforge:conditions") or [])


def data_roots():
    return sorted(glob.glob(os.path.join(ROOT, "datapacks/*/data")) +
                  glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/data")))


def rule_files(roots=None):
    for base in roots or data_roots():
        yield from sorted(glob.glob(os.path.join(base, "*", RULE_DIR, "**/*.json"), recursive=True))


def load(roots=None, *, loaded_mods=None):
    """The rules every data root's rule files add up to."""
    specs = []
    for p in rule_files(roots):
        with open(p, encoding="utf-8") as f:
            specs.append(json.load(f))
    return Rules(specs, loaded_mods=loaded_mods)


def recipe_id(path, base):
    rel = os.path.relpath(path, base).split(os.sep)
    return rel[0] + ":" + "/".join(rel[2:])[:-5]


def recipe_files(base):
    for p in glob.glob(os.path.join(base, "*/recipe/**/*.json"), recursive=True):
        try:
            with open(p, encoding="utf-8") as f:
                yield p, recipe_id(p, base), json.load(f)
        except (OSError, ValueError):
            continue


def index_recipe_ids_file(path):
    """The recipe ids one content-index entry (and the jars it bundles) knows."""
    ids = set()

    def walk(d):
        if isinstance(d, dict):
            ids.update(d.get("recipes", {}))
            for sub in d.get("jarjar", {}).values():
                walk(sub)
    with open(path, encoding="utf-8") as fh:
        walk(json.load(fh))
    return ids


def index_recipe_ids(index_dir):
    ids = set()
    for f in glob.glob(os.path.join(index_dir, "*.json")):
        ids |= index_recipe_ids_file(f)
    return ids


def collapse(removed, known, live):
    """Exact ids, with the shallowest `ns:*` / `ns:dir/*` prefix under which every known recipe is removed (at least two)
    and none of `live` sits. `known` should hold every recipe id the pack has, removed or not; a prefix holding a removed
    id the index doesn't know is never collapsed (its jar may be missing from the index)."""
    under = defaultdict(lambda: [0, 0, False])     # prefix -> [ids, removed, blocked]
    for i in known | removed | live:
        ns, path = i.split(":", 1)
        parts = path.split("/")
        for d in range(len(parts)):
            p = ns + ":" + "".join(s + "/" for s in parts[:d])
            u = under[p]
            u[0] += 1
            u[1] += i in removed
            u[2] = u[2] or i in live or i not in known
    good = {p for p, (k, r, blocked) in under.items() if k >= 2 and k == r and not blocked}
    out = set()
    for i in removed:
        ns, path = i.split(":", 1)
        parts = path.split("/")
        for d in range(len(parts)):
            p = ns + ":" + "".join(s + "/" for s in parts[:d])
            if p in good:
                out.add(p + "*")
                break
        else:
            out.add(i)
    return out


def fold(index_dir=None, only=None):
    """`only` (a set of namespaces) folds just those namespaces' removal files and rule files, leaving every other
    namespace's as it is: for a shared checkout where other sessions' removal files are still in flight."""
    inscope = (lambda ns: True) if only is None else (lambda ns: ns in only)
    files = [(p, r) for p, r, j in recipe_files(DP) if is_removal(j) and inscope(r.split(":", 1)[0])]
    existing, kept = {}, {}  # kept: each rule file's other keys (a generator's own _comment, keep, remove_types...)
    for p in glob.glob(os.path.join(FOLDED, "*.json")):
        if not inscope(os.path.basename(p)[:-5]):
            continue
        with open(p, encoding="utf-8") as f:
            doc = json.load(f)
        existing[os.path.basename(p)[:-5]] = doc.get("remove", [])
        kept[os.path.basename(p)[:-5]] = {k: v for k, v in doc.items() if k != "remove"}
    pats = [x for v in existing.values() for x in v]
    # A folded id whose data pack file is a live recipe again was rewritten by its generator after the fold: it is
    # kept now, so it leaves the rule (#711). Globs stay; a glob catching a live recipe still fails below.
    dp_live = {r for _, r, j in recipe_files(DP) if not is_removal(j)}
    revived = {x for x in pats if "*" not in x and x in dp_live}
    removed = {r for _, r in files} | ({x for x in pats if "*" not in x} - revived)
    globs = {x for x in pats if "*" in x}
    live = set()
    for base in data_roots():
        live |= {r for _, r, j in recipe_files(base) if not is_removal(j)}
    others = Rules([json.load(open(p, encoding="utf-8")) for p in rule_files()
                    if not p.startswith(FOLDED) or not inscope(os.path.basename(p)[:-5])])
    live = {r for r in live if not others.removes_by_id(r)}
    if index_dir:
        known = index_recipe_ids(index_dir)
        new = collapse(removed, known, live) | globs
    else:
        known = set()
        new = removed | globs
    # nothing we keep may be caught, and everything removed must stay removed
    check = IdPatterns(new)
    caught = sorted(r for r in live | (known - removed) if check.matches(r) and not IdPatterns(globs).matches(r))
    missed = sorted(r for r in removed if not check.matches(r))
    if caught or missed:
        sys.exit(f"fold would change behaviour: catches {caught[:10]}, misses {missed[:10]}")
    byns = defaultdict(list)
    for x in new:
        byns[x.split(":", 1)[0]].append(x)
    os.makedirs(FOLDED, exist_ok=True)
    for ns in set(existing) - set(byns):
        if len(kept[ns]) > ("_comment" in kept[ns]):  # other lists stay; only the removals go
            with open(os.path.join(FOLDED, ns + ".json"), "w", encoding="utf-8") as f:
                json.dump(kept[ns], f, indent=2)
                f.write("\n")
        else:
            os.remove(os.path.join(FOLDED, ns + ".json"))
    for ns, xs in byns.items():
        doc = {"_comment": "Generated by tools/progression/recipe_rules.py fold from the progression generators' "
                           "removals. Edit by rerunning the generator, then fold."}
        doc.update(kept.get(ns, {}))
        doc["remove"] = sorted(xs)
        with open(os.path.join(FOLDED, ns + ".json"), "w", encoding="utf-8") as f:
            json.dump(doc, f, indent=2)
            f.write("\n")
    for p, _ in files:
        os.remove(p)
    print(f"folded {len(files)} removal files; {len(removed)} removed ids as {len(new)} patterns in {len(byns)} files"
          + (f"; {len(revived)} ids live again left the rules" if revived else ""))


def main(argv):
    cmd = argv[1] if len(argv) > 1 else "stats"
    if cmd == "fold":
        fold(argv[argv.index("--index") + 1] if "--index" in argv else None,
             set(argv[argv.index("--ns") + 1].split(",")) if "--ns" in argv else None)
    elif cmd == "check":
        left = sorted(r for _, r, j in recipe_files(DP) if is_removal(j))
        if left:
            print(f"{len(left)} removal files not folded (run tools/progression/recipe_rules.py fold): {left[:10]}")
            return 1
        print("no unfolded removal files")
    elif cmd == "stats":
        rules = load()
        print({k: len(v) for k, v in rules.lists.items()})
    else:
        print(__doc__)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
