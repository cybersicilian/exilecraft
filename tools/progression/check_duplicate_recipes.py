#!/usr/bin/env python3
"""Find crafting recipes that duplicate or shadow each other in the pack as it loads.

    python3 -I tools/progression/check_duplicate_recipes.py [--index DIR] [--report FILE] [--check]

The live recipe set is built the way the game builds it: every shipped jar's recipes (the content index,
index_pack.sh), our data roots laid over them by id (Exile Core and the other mods' resources, the datapacks),
then what the game drops: a `neoforge:conditions` that fails (a mod not loaded, `neoforge:false`, an empty tag)
and Exile Core's recipe rules (recipe_rules.py). Ingredients are read as the set of items they accept, tags
expanded through the merged tag files.

Recipes are compared within a station class: the crafting grid (vanilla and modded shaped and shapeless types,
which shadow each other on one table), mechanical crafting, and each cooking type. Shaped patterns are trimmed
and may be mirrored, as the game matches them. Each clash is one of:

  duplicate  the same inputs make the same item: one of them is redundant
  subsumed   the same item from inputs one recipe fully covers (oak planks under #planks): the narrower is redundant
  conflict   the same inputs make different items: the grid only ever makes one of them (Polymorph cannot
             choose here: Exile Core's stations pick the recipe themselves)
  covered    a broad recipe whose every layout narrower recipes take (one recipe from any log against a
             beam per log type): Exile Core's grids make the most specific match, so it is never made

Recipes that merely overlap are not clashes: the grid makes the narrower one from the items both accept
(StationAssignments.SPECIFIC) and the broader from the rest.

`dedupe_choices(...)` names, for each duplicate and subsumed group, the recipe to keep and the ones to remove;
the removals live in data/exile_core/exile/recipe_rules/duplicates.json in the exile-progression datapack.
--check exits 1 while a duplicate or subsumed recipe is still live, or a conflict is not listed as accepted in
that file's `accepted_conflicts` (recipe id pairs a design call keeps, with the reason).
"""
import argparse, glob, itertools, json, os, sys
from collections import defaultdict

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from repo_paths import CONTENT_INDEX, REPO  # noqa: E402
import recipe_rules  # noqa: E402
from recipe_stations import StationModel, Unifier  # noqa: E402

RULE_FILE = os.path.join(REPO, "datapacks/exile-progression/data/exile_core/exile/recipe_rules/duplicates.json")
# Like the server, apply pack overrides last, including overrides of our locally built mods.
OUR_ROOTS = sorted(set(glob.glob(os.path.join(REPO, "mods/*/src/*/resources/data")))
                   - set(glob.glob(os.path.join(REPO, "mods/*/src/generated-1.20*/resources/data"))))
OUR_ROOTS += sorted(glob.glob(os.path.join(REPO, "datapacks/*/data")))
# Types worked somewhere other than the crafting table, though their JSON carries a pattern and key.
NOT_GRID = {"create:mechanical_crafting", "create_jetpack:copy_components_mechanical_crafting",
            "alloyed:forging_shaped", "twilightforest:uncrafting", "farm_and_charm:crafting_bowl",
            "chipped:workbench"}
NO_MIRROR = {"cucumber:shaped_no_mirror"}  # shaped types matched only as drawn
COOKING = {"minecraft:smelting", "minecraft:blasting", "minecraft:smoking", "minecraft:campfire_cooking"}
OURS_NS = ("exile",)


NOTE = ("Recipes the pack drops because another recipe already makes the same item from the same (or more) items: "
        "check_duplicate_recipes.py --write adds them, `why` names the recipe kept. accepted_conflicts: pairs that "
        "make different items from the same items and stay, with the reason (none yet). known_conflicts: clashes still to "
        "fix, each with its issue; --check passes them and fails on any other.")


# ---------------------------------------------------------------- loading

def own_index_file(name):
    """Index entries for code we build from source: their resource roots are read directly instead."""
    return name.startswith("exile") or name.endswith("_resources.json")


def load_index(index_dir):
    recipes, tags, items, mods = {}, defaultdict(set), set(), {"minecraft", "neoforge", "c"}

    # Resolve optional entries after reading the whole index. A tag can refer to items from a later jar.
    optional = defaultdict(set)

    def walk(d, own):
        for m in d.get("mods") or []:
            if isinstance(m, dict) and m.get("id"):
                mods.add(m["id"])
        items.update(x for x in d.get("items") or [] if isinstance(x, str))
        if not own:
            for rid, r in (d.get("recipes") or {}).items():
                if isinstance(r, dict):
                    recipes[rid] = r
        for k, v in (d.get("tags") or {}).items():
            ns, path = k.split(":", 1)
            kind, _, rest = path.partition("/")
            if kind in ("item", "items") and isinstance(v, list):
                tag = f"{ns}:{rest}"
                for entry in v:
                    name = entry.get("id") if isinstance(entry, dict) else entry
                    if not isinstance(name, str):
                        continue
                    if isinstance(entry, dict) and not entry.get("required", True) and not name.startswith("#"):
                        optional[tag].add(name)
                    else:
                        tags[tag].add(name)
        for sub in (d.get("jarjar") or {}).values():
            walk(sub, own)
    for path in sorted(glob.glob(os.path.join(index_dir, "*.json"))):
        with open(path, encoding="utf-8") as f:
            d = json.load(f)
        if isinstance(d, dict):
            walk(d, own_index_file(os.path.basename(path)))
    for tag, entries in optional.items():
        tags[tag].update(i for i in entries if i in items or i.startswith("minecraft:"))
    return recipes, tags, items, mods


def load_ours(recipes, tags, mods):
    """Our data roots over the jars: a recipe of the same id replaces the jar's."""
    origin = {}
    for root in OUR_ROOTS:
        for ns in os.listdir(root):
            mods.add(ns)
        for path, rid, j in recipe_rules.recipe_files(root):
            if isinstance(j, dict):
                recipes[rid] = j
                origin[rid] = os.path.relpath(path, REPO)
        for path in glob.glob(os.path.join(root, "*/tags/item*/**/*.json"), recursive=True):
            rel = os.path.relpath(path, root).split(os.sep)
            tag = rel[0] + ":" + "/".join(rel[3:])[:-5]
            try:
                with open(path, encoding="utf-8") as f:
                    j = json.load(f)
            except (OSError, ValueError):
                continue
            vals = [v if isinstance(v, str) else v.get("id") for v in j.get("values", [])]
            if j.get("replace"):
                tags[tag] = set()
            tags[tag].update(v for v in vals if isinstance(v, str))
            # NeoForge can subtract a specific entry from a shared tag, e.g.
            # structural rebar from the otherwise threadable steel rods.
            for entry in j.get("remove", []):
                tags[tag].discard(entry if isinstance(entry, str) else entry.get("id"))
    return origin


class Tags:
    def __init__(self, raw):
        self.raw, self.memo = raw, {}

    def items(self, tag, seen=()):
        if tag in self.memo:
            return self.memo[tag]
        out = set()
        for v in self.raw.get(tag, ()):
            if v.startswith("#"):
                if v[1:] not in seen:
                    out |= self.items(v[1:], seen + (tag,))
            else:
                out.add(v)
        self.memo[tag] = frozenset(out)
        return self.memo[tag]


def conditions_hold(r, ctx):
    def ok(c):
        if not isinstance(c, dict):
            return True
        t = c.get("type", "")
        if t == "neoforge:false":
            return False
        if t == "neoforge:mod_loaded":
            return c.get("modid") in ctx["mods"]
        if t == "neoforge:not":
            return not ok(c.get("value"))
        if t == "neoforge:and":
            return all(ok(x) for x in c.get("values", []))
        if t == "neoforge:or":
            return any(ok(x) for x in c.get("values", []))
        if t == "neoforge:item_exists":
            return c.get("item") in ctx["items"]
        if t == "neoforge:tag_empty":
            return not ctx["tags"].items(c.get("tag", ""))
        if t == "mantle:tag_filled":
            return bool(ctx["tags"].items(c.get("tag", "")))
        return True  # a mod's config flag: assume its default, on
    return all(ok(c) for c in r.get("neoforge:conditions") or [])


# ---------------------------------------------------------------- reading recipes

def ingredient(v, tags):
    """The items an ingredient accepts, as a frozenset; None for an empty cell."""
    if v is None or v == "" or v == []:
        return None
    if isinstance(v, str):
        return tags.items(v[1:]) if v.startswith("#") else frozenset([v])
    if isinstance(v, list):
        out = set()
        for x in v:
            out |= ingredient(x, tags) or set()
        return frozenset(out)
    if not isinstance(v, dict):
        return frozenset([json.dumps(v, sort_keys=True)])
    t = v.get("type")
    if "item" in v and t is None:
        return frozenset([v["item"]])
    if "tag" in v and t is None:
        return tags.items(v["tag"])
    if t == "neoforge:compound":
        # NeoForge's CompoundIngredient codec accepts both the current field and its old alias.
        return ingredient(v.get("children", v.get("ingredients")), tags)
    if t == "neoforge:difference":
        return frozenset((ingredient(v.get("base"), tags) or set()) - (ingredient(v.get("subtracted"), tags) or set()))
    if t == "neoforge:intersection":
        sets = [ingredient(x, tags) or frozenset() for x in v.get("children", [])]
        return frozenset.intersection(*sets) if sets else frozenset()
    if t == "neoforge:components":
        comp = json.dumps(v.get("components"), sort_keys=True)
        return frozenset(f"{i}{comp}" for i in (ingredient(v.get("items"), tags) or ()))
    return frozenset([json.dumps(v, sort_keys=True)])  # a mod's own ingredient: equal only to itself


def output(r):
    res = r.get("result", r.get("output"))
    if isinstance(res, str):
        return res, 1
    if isinstance(res, dict):
        rid = res.get("id") or res.get("item")
        if isinstance(rid, str):
            return (rid + (json.dumps(res["components"], sort_keys=True) if res.get("components") else ""),
                    int(res.get("count", 1) or 1))
    return None, 0


def station(r):
    t = r.get("type", "")
    if t in NOT_GRID:
        return t
    if "pattern" in r and "key" in r:
        return "grid" if ("craft" in t or "shaped" in t) else None
    if isinstance(r.get("ingredients"), list) and ("crafting" in t or t == "exile_core:tool_shapeless"):
        return "grid"
    if t in COOKING:
        return t
    return None


def shape(r, tags):
    """Trimmed grid: a tuple of rows of item sets (None for empty)."""
    key = {k: ingredient(v, tags) for k, v in r["key"].items()}
    rows = [[key.get(ch) if ch != " " else None for ch in row] for row in r["pattern"]]
    w = max(len(x) for x in rows)
    rows = [x + [None] * (w - len(x)) for x in rows]
    full = [k for k, x in enumerate(rows) if any(c is not None for c in x)]
    if not full:
        return None
    rows = rows[full[0]:full[-1] + 1]  # trim the edges only: a blank row inside the pattern is part of it
    cols = [i for i in range(w) if any(x[i] is not None for x in rows)]
    return tuple(tuple(x[cols[0]:cols[-1] + 1]) for x in rows)


class Recipe:
    __slots__ = ("id", "station", "out", "count", "grid", "cells", "origin", "where", "unified", "tier", "mirrors")

    def __init__(self, rid, st, out, count, grid, cells, origin):
        self.id, self.station, self.out, self.count = rid, st, out, count
        self.grid, self.cells, self.origin = grid, cells, origin  # grid: shaped tuple or None; cells: multiset
        self.where, self.unified, self.tier, self.mirrors = st, False, 3, True


def read(rid, r, tags, origin, world):
    st = station(r)
    if st is None:
        return None
    out, count = output(r)
    if not out:
        return None
    try:
        if "pattern" in r:
            grid = shape(r, tags)
            if grid is None:
                return None
            cells = [c for row in grid for c in row if c is not None]
        elif "ingredients" in r:
            grid, cells = None, [ingredient(x, tags) for x in r["ingredients"]]
            if r.get("catalyst"):
                cells.append(ingredient(r["catalyst"], tags))
        else:
            grid, cells = None, [ingredient(r.get("ingredient"), tags)]
    except (TypeError, AttributeError, KeyError):
        return None
    if not cells or any(not c for c in cells):
        return None  # an empty ingredient: nothing can be laid in it, so it never matches
    uni, stations, jar_ids = world
    u_out, u_cells = uni.item(out), [uni.items(c) for c in cells]
    rec = Recipe(rid, st, u_out, count, grid and tuple(tuple(c and uni.items(c) for c in row) for row in grid),
                 u_cells, origin.get(rid, ""))
    rec.unified = u_out != out or u_cells != cells
    rec.mirrors = r.get("type") not in NO_MIRROR
    if st == "grid":
        ring = max(len(grid), len(grid[0])) if grid else next((s for s in range(1, 7) if s * s >= len(cells)), 6)
        rec.where = stations.assign(rid, u_out, ring)[0]
    ns, out_ns = rid.split(":")[0], out.split(":")[0]
    ours = bool(rec.origin)
    rec.tier = (0 if ours and rid not in jar_ids else 1 if ns == out_ns else 2 if ns == "minecraft"
                else 4 if ours else 3)
    return rec


# ---------------------------------------------------------------- comparing

def match_multiset(a, b, rel):
    """Whether a's cells pair one-to-one with b's under rel (bipartite matching, n <= 9)."""
    if len(a) != len(b):
        return False
    # Eight equal planks and a different fitting used to try every permutation.
    # Test each pair once. A later slot may displace an earlier match to another cell.
    available = []
    for x in a:
        choices = [j for j, y in enumerate(b) if rel(x, y)]
        if not choices:
            return False
        available.append(choices)
    owner = [None] * len(b)

    def assign(i, seen):
        for j in available[i]:
            if j in seen:
                continue
            seen.add(j)
            if owner[j] is None or assign(owner[j], seen):
                owner[j] = i
                return True
        return False

    return all(assign(i, set()) for i in sorted(range(len(a)), key=lambda i: len(available[i])))


def mirror(g):
    return tuple(tuple(reversed(row)) for row in g)


def grid_rel(a, b, rel, mirrors=True):
    if len(a) != len(b) or len(a[0]) != len(b[0]):
        return False
    for g in ((b, mirror(b)) if mirrors else (b,)):
        if all((x is None and y is None) or (x is not None and y is not None and rel(x, y))
               for ra, rb in zip(a, g) for x, y in zip(ra, rb)):
            return True
    return False


def relate(a, b, rel):
    if a.grid is not None and b.grid is not None:
        return grid_rel(a.grid, b.grid, rel, a.mirrors or b.mirrors)
    return match_multiset(a.cells, b.cells, rel)  # shapeless against anything: any layout of the same items


def overlaps(x, y):
    return not x.isdisjoint(y)


def clashes(recipes, *, workshop_ids=None):
    """Compare recipes per station. In a workshop replay, compare changed recipes
    against every provider and flag even partial overlaps on the two crafting grids.
    Create can try an ordinary recipe before its own powered recipe.
    """
    def station_key(r):
        if workshop_ids is not None and r.station == "create:mechanical_crafting":
            return "grid"
        return r.station

    by = defaultdict(list)
    for r in recipes:
        if workshop_ids is not None and r.id not in workshop_ids:
            continue
        station = station_key(r)
        for item in min(r.cells, key=len):  # a clash needs this cell's items somewhere in the other recipe
            by[(station, len(r.cells), item)].append(r)
    seen, out, shadows = set(), [], []
    for r in recipes:
        station = station_key(r)
        cands = {id(o): o for c in r.cells for i in c for o in by.get((station, len(r.cells), i), ())}
        for o in cands.values():
            if o is r or (o.id, r.id) in seen:
                continue
            seen.add((r.id, o.id))
            if r.station == o.station == "grid" and not STATIONS.meet(r.where, o.where):
                continue
            if not relate(r, o, overlaps):
                continue
            if workshop_ids is not None and station == "grid" and (r.out, r.count) != (o.out, o.count):
                out.append(("intercepted" if r.station != o.station else "overlap", r, o))
            elif r.out != o.out:
                if relate(r, o, lambda x, y: x == y):
                    out.append(("conflict", r, o))  # the same items: the grid can only ever make one
                else:
                    shadows.append((r, o))
            elif relate(r, o, lambda x, y: x == y):
                if not (r.unified or o.unified):  # Almost Unified removes the duplicates its rewrite makes
                    out.append(("duplicate", r, o))
            elif relate(r, o, lambda x, y: x <= y):
                out.append(("subsumed", r, o))  # r is the narrower
            elif relate(o, r, lambda x, y: x <= y):
                out.append(("subsumed", o, r))
    return out + covered(shadows)


def specificity(r):
    """What the grid ranks matches by (StationAssignments.SPECIFIC): fewer accepted items wins."""
    return sum(len(c) for c in r.cells)


def covered(shadows):
    """Broad recipes whose every layout a narrower recipe takes: under most-specific-wins they are never made.
    Read one cell at a time: the narrower recipes that hold the broad one's other cells, whose own cell together
    holds all of the broad one's (beams by log type against one recipe from any log)."""
    narrower = defaultdict(list)
    for a, b in shadows:
        if specificity(a) < specificity(b):
            narrower[b.id].append((b, a))
        elif specificity(b) < specificity(a):
            narrower[a.id].append((a, b))
    out = []
    for pairs in narrower.values():
        broad = pairs[0][0]
        if broad.grid is None:
            continue  # shapeless families are rare; their per-cell reading needs a matching, left to --report
        for g in (broad.grid, mirror(broad.grid)):
            cells = [(i, j) for i, row in enumerate(g) for j, c in enumerate(row) if c is not None]
            for (i, j) in cells:
                held, by = set(), []
                for _, n in pairs:
                    if n.grid is None or (len(n.grid), len(n.grid[0])) != (len(g), len(g[0])):
                        continue
                    for ng in (n.grid, mirror(n.grid)):
                        if all(ng[y][x] is not None and g[y][x] is not None and g[y][x] <= ng[y][x]
                               for (y, x) in cells if (y, x) != (i, j)) and ng[i][j] is not None:
                            held |= g[i][j] & ng[i][j]
                            by.append(n)
                            break
                if g[i][j] <= held:
                    out.append(("covered", broad, by[0]))
                    break
            else:
                continue
            break
    return out


def rank(r):
    """Lower is kept first: a recipe of our own, then the item's own mod's, then vanilla's, then another mod's,
    then our rewrite of a mod's recipe (what a merge left behind)."""
    return (r.tier, len(r.id), r.id)


def dedupe_choices(found):
    """recipe id to remove -> (kept id, kind). Duplicates keep the best-ranked; a subsumed recipe goes when its
    cover makes at least as many."""
    remove = {}
    groups = defaultdict(set)
    for kind, a, b in found:
        if kind == "duplicate":
            groups[a.id].add(b.id)
            groups[b.id].add(a.id)
    recs = {r.id: r for _, a, b in found for r in (a, b)}
    done = set()
    for rid in sorted(groups):
        if rid in done:
            continue
        comp, stack = set(), [rid]
        while stack:
            x = stack.pop()
            if x not in comp:
                comp.add(x)
                stack.extend(groups[x])
        done |= comp
        keep = min((recs[x] for x in comp), key=lambda r: (-r.count, rank(r)))
        for x in comp - {keep.id}:
            remove[x] = (keep.id, "duplicate")
    for kind, a, b in found:
        if kind == "subsumed" and a.id not in remove and b.id not in remove and b.count >= a.count:
            remove[a.id] = (b.id, "subsumed")
    for rid, (kept, kind) in list(remove.items()):  # name the recipe that survives, not one removed in turn
        seen = {rid}
        while kept in remove and kept not in seen:
            seen.add(kept)
            kept = remove[kept][0]
        remove[rid] = (kept, kind)
    return remove


def live_recipes(index_dir, extra_rules=None):
    recipes, raw_tags, items, mods = load_index(index_dir)
    in_jars = set(recipes)
    origin = load_ours(recipes, raw_tags, mods)
    tags = Tags(raw_tags)
    ctx = {"mods": mods, "items": items, "tags": tags}
    recipe_ids_in_jars = in_jars
    for rid in [r for r, j in recipes.items() if not conditions_hold(j, ctx)]:
        del recipes[rid]
    jar_ids = recipe_ids_in_jars
    rules = recipe_rules.load()
    rules.drop(recipes)
    if extra_rules:
        extra_rules.drop(recipes)
    global STATIONS
    STATIONS = StationModel(tags, OUR_ROOTS)
    world = (Unifier(tags), STATIONS, jar_ids)
    return [x for x in (read(rid, j, tags, origin, world) for rid, j in recipes.items()) if x]


STATIONS = None


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument("--index", default=CONTENT_INDEX)
    ap.add_argument("--report")
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--write", action="store_true", help="add the duplicate and subsumed removals to the rule file")
    a = ap.parse_args(argv)
    spec = {"_note": NOTE, "remove": [], "why": {}, "accepted_conflicts": [], "known_conflicts": []}
    if os.path.isfile(RULE_FILE):
        with open(RULE_FILE, encoding="utf-8") as f:
            spec.update(json.load(f))
    accepted = {tuple(sorted(p["recipes"])) for p in spec.get("accepted_conflicts", [])}
    known = {tuple(sorted(p["recipes"])): p.get("issue", "") for p in spec.get("known_conflicts", [])}
    recs = live_recipes(a.index)
    found = clashes(recs)
    pair = lambda x, y: tuple(sorted((x.id, y.id)))
    open_ = [(k, x, y) for k, x, y in found if not (k in ("conflict", "covered") and pair(x, y) in accepted)]
    waiting = [(k, x, y) for k, x, y in open_ if k in ("conflict", "covered") and pair(x, y) in known]
    new = [t for t in open_ if t not in waiting]
    counts = defaultdict(int)
    for k, *_ in open_:
        counts[k] += 1
    print(f"{len(recs)} station recipes compared; "
          + (", ".join(f"{v} {k}" for k, v in sorted(counts.items())) or "no clashes"))
    if a.write:
        gone = dedupe_choices(open_)
        spec["remove"] = sorted(set(spec["remove"]) | set(gone))
        spec["why"].update({r: f"{kind} of {kept}" for r, (kept, kind) in gone.items()})
        spec["why"] = dict(sorted(spec["why"].items()))
        os.makedirs(os.path.dirname(RULE_FILE), exist_ok=True)
        with open(RULE_FILE, "w", encoding="utf-8") as f:
            json.dump(spec, f, indent=2)
            f.write("\n")
        print(f"{len(gone)} removals added to {os.path.relpath(RULE_FILE, REPO)}")
    if a.report:
        rows = [{"kind": k, "a": x.id, "b": y.id, "station": x.station, "a_out": x.out, "b_out": y.out,
                 "a_count": x.count, "b_count": y.count, "a_file": x.origin, "b_file": y.origin,
                 "a_at": x.where, "b_at": y.where}
                for k, x, y in sorted(open_, key=lambda t: (t[0], t[1].id, t[2].id))]
        with open(a.report, "w", encoding="utf-8") as f:
            json.dump({"clashes": rows, "remove": dedupe_choices(open_)}, f, indent=1)
    if waiting:
        print(f"{len(waiting)} of them known and waiting on {', '.join(sorted(set(known.values())))}")
    for k, x, y in new if a.check else ():
        print(f"  {k}: {x.id} -> {x.out}  |  {y.id} -> {y.out}")
    return 1 if a.check and new else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
