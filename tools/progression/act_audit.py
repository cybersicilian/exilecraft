#!/usr/bin/env python3
"""Which ledger rows sit at an earlier act than their recipes' materials allow.

    python3 tools/progression/act_audit.py --index DIR [--family F] [--mod M] [--globs] [--list] [--json OUT]
    python3 tools/progression/act_audit.py --index DIR --check | --write-known

A row's *material act* is the earliest act at which some recipe for it can be made: per recipe, the latest act among
its ingredients (an ingredient slot with alternatives, or a tag, takes its earliest member), and over the item's
recipes, the earliest. Ingredient acts are the ledger's, in one pass (see the comment in main); `--why ITEM` follows the
latest ingredient down. Recipes are the jars' (from the content index) under our
data packs, minus what the recipe rules remove (`recipe_rules.load().drop`), re-pointed as Exile Core does at load (cut
parts swapped, ingredient roles applied: ingredient_rewrite.py); tags are the jars' plus our data packs' and mods'.

A row whose ledger act is below its material act is placed too early: the game already holds it back by its materials,
so the ledger (and the pacing report) count it in the wrong act. Rows that also come from loot, drops, trades or the
world (their change is loot or worldgen, or their gate says so) are left out, since another source may reach them
earlier. This is the pacing overlay's cheapest smoothing: moves that only make the ledger say what the game does.

--globs also audits the ids no exact row names, at the act of the glob row that places them (#1652: Design n' Decor's
frontlights under dndecor:*copper*, Tide's pearl bobber under tide:*_bobber). --check (run by `pacing.py check
--index`, so by regen.sh --check) does both and exits 1 on a finding not in early_rows_known.tsv; --write-known
rewrites that list. Each line of the list may end in a reason (a sixth column: why the finding is left on purpose, e.g.
a world, loot or boss source the recipe audit can't see, or the issue that settles its recipe); --write-known keeps
the reasons of the findings still standing (#2512).
"""
import csv, fnmatch, glob, json, os, re, sys
from collections import Counter, defaultdict

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import ingredient_rewrite, recipe_rules, world  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
LEDGER = os.path.join(ROOT, "docs/progression/ledger")
DATAPACKS = os.path.join(ROOT, "datapacks")
HIDDEN = {"cut", "hide", "merge"}
KNOWN = os.path.join(os.path.dirname(os.path.abspath(__file__)), "early_rows_known.tsv")
OTHER_SOURCE = re.compile(r"\b(loot|drop|drops|dropped|wild|found|trade|bought|chest|world|mined|fished|caught|bartered|"
                          r"mob|boss|forag|spawn|structure|harvest|felled)", re.I)  # felled: a wood set's logs (#2512)
RESULT_KEYS = {"result", "results", "output", "outputs"}


def ledger_rows():
    rows = []
    for f in sorted(glob.glob(os.path.join(LEDGER, "*.csv"))):
        fam = os.path.basename(f)[:-4]
        for r in csv.DictReader(open(f, newline="", encoding="utf-8")):
            if r.get("change") not in HIDDEN and r.get("act", "").isdigit():
                r["_family"] = fam
                rows.append(r)
    return rows


def hidden_by_glob(ids):
    """The ids whose last matching row, glob or exact, is a cut, hide or merge glob: build.py's rule (a later row wins,
    and a later glob beats an earlier exact row), so Design n' Decor's dye-depot velvets under dndecor:amber_* (hide)
    are gone however an earlier row placed them (#2512)."""
    order, globs = {}, defaultdict(list)
    n = 0
    for f in sorted(glob.glob(os.path.join(LEDGER, "*.csv"))):
        for r in csv.DictReader(open(f, newline="", encoding="utf-8")):
            n += 1
            it = r.get("item", "")
            if "*" in it:
                globs[it.split(":")[0]].append((n, it, r.get("change") in HIDDEN))
            else:
                order[it] = n
    out = set()
    for it in ids:
        last = order.get(it, 0)
        for gn, pat, hid in reversed(globs.get(it.split(":")[0], ())):
            if gn < last:
                break
            if fnmatch.fnmatchcase(it, pat):
                if hid:
                    out.add(it)
                break
    return out


def hidden_ids():
    """Exact ids whose winning row is cut, hidden or merged: they are not something a recipe can be made from, so
    they must not fall to their mod's glob row (a merged tfmg:steel_ingot priced as tfmg:* at Act 1 made every
    #c:ingots/steel recipe read as Act 1, #1403)."""
    last = {}
    for f in sorted(glob.glob(os.path.join(LEDGER, "*.csv"))):
        for r in csv.DictReader(open(f, newline="", encoding="utf-8")):
            if "*" not in r.get("item", ""):
                last[r["item"]] = r.get("change")
    return {i for i, c in last.items() if c in HIDDEN}


def load_index(index):
    items, tags, recipes = set(), defaultdict(set), {}
    for f in glob.glob(os.path.join(index, "*.json")):
        d = json.load(open(f, encoding="utf-8"))
        items.update(x for x in (d.get("items") or []) if isinstance(x, str))
        items.update(x for x in (d.get("blocks") or []) if isinstance(x, str))
        for key, vals in (d.get("tags") or {}).items():
            ns, _, rest = key.partition(":")
            if rest.startswith("item/"):
                tags[f"{ns}:{rest[5:]}"].update(v if isinstance(v, str) else v.get("id", "") for v in vals)
        recipes.update({k: v for k, v in (d.get("recipes") or {}).items() if isinstance(v, dict)})
    for f in glob.glob(os.path.join(DATAPACKS, "*/data/*/recipe/**/*.json"), recursive=True):
        ns, rel = re.search(r"/data/([^/]+)/recipe/(.+)\.json$", f).groups()
        try:
            j = json.load(open(f, encoding="utf-8"))
        except (json.JSONDecodeError, UnicodeDecodeError):
            continue
        if isinstance(j, dict):
            recipes[f"{ns}:{rel}"] = j
    recipe_rules.load().drop(recipes)
    recipes = {k: v for k, v in recipes.items() if not recipe_rules.is_removal(v)}
    # our data packs' and mods' item tags (an ingredient role's tag lives there), then Core's load-time rewrite: cut
    # parts swapped, ingredient roles applied (ingredient_rewrite.py, #1675), so a material act is the game's
    for base in recipe_rules.data_roots():
        for f in glob.glob(os.path.join(base, "*/tags/item/**/*.json"), recursive=True):
            ns, rel = re.search(r"/data/([^/]+)/tags/item/(.+)\.json$", f).groups()
            try:
                j = json.load(open(f, encoding="utf-8"))
            except (json.JSONDecodeError, UnicodeDecodeError):
                continue
            vals = {v if isinstance(v, str) else v.get("id", "") for v in j.get("values", [])}
            if j.get("replace"):
                tags[f"{ns}:{rel}"] = vals
            else:
                tags[f"{ns}:{rel}"] |= vals
    ingredient_rewrite.Rewriter(items, lambda t: tag_members(t, tags), world.OUT_KEYS, world.IN_KEYS).all(recipes)
    return items, tags, recipes


def tag_members(tag, tags, seen=None):
    seen = seen if seen is not None else set()
    if tag in seen:
        return set()
    seen.add(tag)
    out = set()
    for v in tags.get(tag, ()):
        out |= tag_members(v[1:], tags, seen) if v.startswith("#") else {v}
    return out


SLOT_LISTS = {"ingredients", "inputs", "input_items", "items", "additions"}


def _ref(node):
    if isinstance(node, dict):
        if isinstance(node.get("item"), str):
            return ("item", node["item"])
        if isinstance(node.get("tag"), str):
            return ("tag", node["tag"])
    return None


def slots(node, key=None, top=True):
    """The ingredient slots of a recipe JSON: each a list of alternatives, each ('item'|'tag', id). A list of item/tag
    objects is one slot of alternatives unless it is an ingredient list (`ingredients`, `inputs`...), whose entries are
    slots of their own."""
    ref = _ref(node)
    if ref:
        return [[ref]]
    if isinstance(node, dict):
        out = []
        for k, v in node.items():
            if not (top and k in RESULT_KEYS):
                out += slots(v, k, False)
        return out
    if isinstance(node, list):
        refs = [_ref(x) for x in node]
        if node and all(refs) and key not in SLOT_LISTS:
            return [refs]
        out = []
        for x in node:
            out += slots(x, None, False)
        return out
    return []


_LOADED = {}


def audit(index, why=None, fam_only=None, mod_only=None, with_globs=False):
    """[(family, mod, item, act, material_act, kind)] for rows placed before their materials; prints the chain for
    `why` instead (and returns [])."""
    rows = ledger_rows()
    if index not in _LOADED:
        _LOADED[index] = load_index(index)
    items, tags, recipes = _LOADED[index]

    act = {}
    globs = defaultdict(list)
    for r in rows:
        it = r["item"]
        if "*" in it:
            globs[it.split(":")[0]].append((it, int(r["act"]), r))
        elif ":" in it and not it.split(":")[0] in ("mob", "structure", "loot", "recipe", "mechanic"):
            act[it] = min(act.get(it, 99), int(r["act"]))
    gone = hidden_ids() | hidden_by_glob(items | set(act))
    for it in gone:
        act.pop(it, None)
    by_glob = {}  # id -> the glob row that places it
    for it in items:  # glob rows cover the ids no exact row names (never one an exact row cuts, hides or merges)
        if it not in act and it not in gone:
            # the last matching glob wins, as in build.py: a narrower row sits below its mod's catch-all
            # (pantographsandwires:graphite_* at Act 1 under pantographsandwires:* at Act 5)
            for pat, a, row in reversed(globs.get(it.split(":")[0], ())):
                if fnmatch.fnmatchcase(it, pat):
                    act[it] = a
                    by_glob[it] = row
                    break

    made = defaultdict(list)  # item -> [slots per recipe]
    for rid, j in recipes.items():
        ss = [s for s in slots(j) if s]
        if ss:
            for out in recipe_rules.result_ids(j):
                made[out].append(ss)

    def slot_act(slot):
        best = None
        for kind, ref in slot:
            members = tag_members(ref.lstrip("#"), tags) if kind == "tag" else {ref}
            known = [act[m] for m in members if m in act]
            if known:
                best = min(known) if best is None else min(best, min(known))
        return best  # None: unknown, ignored

    # One pass over the ledger's own acts: iterating would let a world item (an oak log) be "raised" by an odd recipe
    # for it (Twilight's giant log) and drag everything made from it along. Chains show up again after a fix.
    ledger_act = dict(act)
    inferred = {}
    for it, recs in made.items():
        if it in ledger_act:
            inferred[it] = min(max([a for a in (slot_act(s) for s in ss) if a is not None] or [0]) for ss in recs)

    if why:  # the chain that holds an item back: its cheapest recipe's latest slot, followed down
        it, seen = why, set()
        while it and it not in seen:
            seen.add(it)
            recs = made.get(it, [])
            print(f"{it}: ledger/inferred act {act.get(it)}; {len(recs)} recipe(s)")
            if not recs:
                break
            best = min(recs, key=lambda ss: max([a for a in (slot_act(s) for s in ss) if a is not None] or [0]))
            worst, nxt = -1, None
            for s in best:
                a = slot_act(s)
                print(f"    {a}  {[ref for _, ref in s][:4]}")
                if a is not None and a > worst:
                    worst = a
                    kind, ref = s[0]
                    members = tag_members(ref, tags) if kind == "tag" else {ref}
                    nxt = min((m for m in members if m in act), key=lambda m: act[m], default=None)
            it = nxt
        return []

    def placed_early(r):
        return not (r.get("change") in ("loot", "worldgen") or OTHER_SOURCE.search(r.get("gate", "")))

    flagged = []
    for r in rows:
        it = r["item"]
        if fam_only and r["_family"] != fam_only or mod_only and r["mod"] != mod_only:
            continue
        if "*" in it or it not in made or it in gone or not placed_early(r):
            continue
        need = inferred.get(it, 0)
        if need > int(r["act"]):
            flagged.append((r["_family"], r["mod"], it, int(r["act"]), need, (r.get("kind") or "item")))
    if not with_globs:
        return flagged

    # ids no exact row names, placed by a glob row (#1652): every recipe for one needs an input of a later act than
    # the glob gives it (the frontlights under dndecor:*copper*, the pearl bobber under tide:*_bobber)
    for it, r in sorted(by_glob.items()):
        if fam_only and r["_family"] != fam_only or mod_only and r["mod"] != mod_only or not placed_early(r):
            continue
        need = inferred.get(it, 0)
        if need > act[it]:
            flagged.append((r["_family"], r["mod"], it, act[it], need, "glob " + r["item"]))
    return flagged


def check_early(index, write=False):
    """The early-row check (#1652): exit status 1 when a row (exact, or an id a glob row places) sits before its
    materials' act and is not in KNOWN, the findings recorded when the check came in (the sweep is #2512's backlog). A
    known finding that is gone is reported so the list can shrink (--write-known); it does not fail."""
    cur = {(it, a, n): (f, k) for f, _, it, a, n, k in audit(index, with_globs=True)}
    known = {}  # (item, act, material act) -> reason ("" when none is given yet)
    if os.path.exists(KNOWN):
        for line in open(KNOWN, encoding="utf-8"):
            if line.strip() and not line.startswith("#"):
                _, it, _, a, n, *why = line.rstrip("\n").split("\t")
                known[(it, int(a), int(n))] = why[0] if why else ""
    if write:
        with open(KNOWN, "w", encoding="utf-8", newline="") as out:
            out.write("# Rows ledgered before their materials' act, left on purpose (#1652, #2512). act_audit.py --check fails\n"
                      "# on any finding not listed here. family, item, row, act, material act, reason\n")
            for (it, a, n), (f, k) in sorted(cur.items(), key=lambda x: (x[1][0], x[0])):
                why = known.get((it, a, n), "")
                out.write(f"{f}\t{it}\t{k}\t{a}\t{n}" + (f"\t{why}" if why else "") + "\n")
        print(f"wrote {os.path.relpath(KNOWN, ROOT)}: {len(cur)} findings, "
              f"{sum(1 for x in cur if not known.get(x))} without a reason")
        return 0
    new = sorted(set(cur) - set(known))
    gone = sorted(set(known) - set(cur))
    for it, a, n in new:
        f, k = cur[(it, a, n)]
        print(f"early: {it} ({f}, {k} row) is ledgered at Act {a}; its recipes' inputs open at Act {n} "
              f"(raise the row, or give the recipe a reagent of Act {a}; --why {it})")
    if gone:
        print(f"{len(gone)} known early rows are settled; drop them with act_audit.py --index DIR --write-known")
    return 1 if new else 0


def main(argv):
    index = argv[argv.index("--index") + 1] if "--index" in argv else None
    if not index:
        sys.exit(__doc__)
    if "--check" in argv or "--write-known" in argv:
        return check_early(index, "--write-known" in argv)
    opt = lambda k: argv[argv.index(k) + 1] if k in argv else None
    flagged = audit(index, opt("--why"), opt("--family"), opt("--mod"), with_globs="--globs" in argv)
    if "--why" in argv:
        return 0
    by = Counter((f, m, a, n) for f, m, _, a, n, _ in flagged)
    print(f"{len(flagged)} rows sit before their materials' act")
    for (f, m, a, n), c in by.most_common(60):
        print(f"  {c:>4}  {f}/{m}: Act {a} -> {n}")
    if "--list" in argv:
        for f, m, it, a, n, k in sorted(flagged):
            print(f"{f}\t{it}\t{k}\t{a}\t{n}")
    if "--json" in argv:
        out = argv[argv.index("--json") + 1]
        json.dump([{"family": f, "item": it, "act": a, "material_act": n} for f, m, it, a, n, k in flagged],
                  open(out, "w"), indent=1)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
