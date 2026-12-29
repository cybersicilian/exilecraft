#!/usr/bin/env python3
"""Big-grid recipes (#700): key items rewritten into 4x4 to 6x6 patterns, grouped by mod.

    python3 tools/progression/big_recipes.py                  # write recipes, rule file and ledger rows from the specs
    python3 tools/progression/big_recipes.py --check [--index DIR]   # validate the specs and the written files

Specs live in tools/progression/big_recipes/<mod>[_<family>].json:
    {"mod": "create", "about": "...", "recipes": [
        {"item": "create:mechanical_arm", "id": "create:crafting/kinetics/mechanical_arm",
         "pattern": ["...."], "key": {"A": "create:andesite_alloy", "B": "#c:plates/brass", "C": ["a:x", "#b:y"]},
         "count": 1, "category": "misc", "why": "one line", "remove": ["other:recipe/still_making_it"]}]}
A key value is an item id, a `#tag`, or a list of those (any of them). `count` defaults to 1, `category` to misc.
`"fork": true` marks an item only our fork of its mod registers (mods/oritech, #1104): both written recipes then also
carry a `neoforge:item_exists` condition on it, so they load quietly while the pack ships the upstream jar (#1414).

Use `requires` for extra mod ids and `conditions` for NeoForge predicates shared by the hand and powered routes.
A second ingredient bill for the same output must name the primary recipe id in `alternate_of`. Both bills
must make the same count on the same ring. A conversion that needs the completed item can stay small.

For each recipe the generator writes
  - datapacks/exile-progression/data/<ns>/recipe/<path>.json: the mod's own recipe id, now `exile_core:shaped`, so the
    jar's small recipe is replaced (Exile Core picks the station from the ring: 4 workbench, 5 engineering bench, 6 grand
    assembly table);
  - datapacks/exile-progression/data/exile_core/recipe/mechanical/<item mod>/<path>.json: the same shape as Create
    mechanical crafting at base cost (loads only with Create and the item's mod);
  - datapacks/exile-progression/data/exile_core/exile/recipe_rules/big_grid.json: the `remove` ids (other 3x3
    recipes that still make a retooled item, including redundant mirrors);
  - the item's ledger row: station set to the ring's station, notes gain `ring N recipe (#700)`.

The ring (max of width and height) follows the item's act (ledger): Acts 2-4 ring 4, 5-7 ring 5, 8+ ring 6.
--check fails on (without an index, as in CI, only the checks that need none run): a pattern over 6x6 or ragged, unused or missing keys, a ring that doesn't match the act, an item or
tag the index doesn't know, an ingredient whose act (a tag: its earliest member) is later than the item's or unknown,
a cut/hidden/merged item, an override id the recipe rules remove, an override of an id no jar has, a written file or
ledger row that differs from what the specs make. It warns when another crafting recipe still makes the item or the
big recipe asks for no more distinct parts than the jar's.
"""
import csv, glob, io, json, os, re, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import build, recipe_rules  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(HERE))
SPECS = os.path.join(HERE, "big_recipes")
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
MECH = os.path.join(DP, "exile_core/recipe/mechanical")
RULES = os.path.join(DP, "exile_core", recipe_rules.RULE_DIR, "big_grid.json")
LEDGER = os.path.join(ROOT, "docs/progression/ledger")
TYPE = "exile_core:shaped"
MAX = 6
STATIONS = {4: "exile:workbench", 5: "exile:engineering_bench", 6: "exile:grand_assembly_table"}
NOTE = "ring {} recipe (#700)"
HIDDEN = {"cut", "hide", "merge"}
STATION_WORDS = {"exile:workbench": "workbench", "exile:engineering_bench": "engineering bench",
                 "exile:grand_assembly_table": "grand assembly table"}
AT_STATION = re.compile(r"\bat the (?:" + "|".join(STATION_WORDS.values()) + r")\b")
CRAFTING = {"minecraft:crafting_shaped", "minecraft:crafting_shapeless", TYPE}


def ring_for_act(act):
    """The ring an item of this act is built in, or None below Act 2 (those keep 3x3)."""
    if act is None or act < 2:
        return None
    return 4 if act <= 4 else 5 if act <= 7 else 6


def ring_of(pattern):
    return max(len(pattern), max((len(r) for r in pattern), default=0))


def ingredient(v):
    if isinstance(v, list):
        return [ingredient(x) for x in v]
    return {"tag": v[1:]} if v.startswith("#") else {"item": v}


def labels(v):
    return v if isinstance(v, list) else [v]


def load_specs():
    specs = []
    for p in sorted(glob.glob(os.path.join(SPECS, "*.json"))):
        with open(p, encoding="utf-8") as f:
            s = json.load(f)
        for r in s.get("recipes", []):
            r["_file"] = os.path.relpath(p, ROOT)
            r["_mod"] = s.get("mod", os.path.basename(p)[:-5])
            specs.append(r)
    return specs


def split_id(rid):
    ns, path = rid.split(":", 1)
    return ns, path


def override_path(rid):
    ns, path = split_id(rid)
    return os.path.join(DP, ns, "recipe", path + ".json")


def mech_path(r):
    _, path = split_id(r["id"])
    return os.path.join(MECH, r["item"].split(":")[0], path + ".json")


def mods_needed(r):
    """Mods a recipe's file needs loaded: the item's mod, and every ingredient's (vanilla and ours always load)."""
    always = {"minecraft", "c", "neoforge", "exile_core", "exile_commons", "exile_frontier"}
    need = {r["item"].split(":")[0]}
    for v in r["key"].values():
        for x in labels(v):
            if not x.startswith("#"):
                need.add(x.split(":")[0])
    return sorted((need - always) | set(r.get("requires", [])))


def conditions(mods, r=None):
    """Include optional integrations and the fork-only result check (#1414) on both routes."""
    out = [{"type": "neoforge:mod_loaded", "modid": m} for m in mods]
    if r is not None and r.get("fork"):
        out.append({"type": "neoforge:item_exists", "item": r["item"]})
    if r is not None:
        out.extend(r.get("conditions", []))
    return out


def build_override(r):
    out = {"type": TYPE, "category": r.get("category", "misc"),
           "key": {k: ingredient(v) for k, v in sorted(r["key"].items())},
           "pattern": r["pattern"], "result": {"count": r.get("count", 1), "id": r["item"]}}
    guards = conditions(mods_needed(r), r)
    if guards:
        out["neoforge:conditions"] = guards
    return out


def build_mechanical(r):
    return {"type": "create:mechanical_crafting", "accept_mirrored": True, "category": "misc",
            "key": {k: ingredient(v) for k, v in sorted(r["key"].items())},
            "pattern": r["pattern"], "result": {"count": r.get("count", 1), "id": r["item"]},
            "show_notification": False,
            "neoforge:conditions": conditions(sorted({"create"} | set(mods_needed(r))), r)}


def build_rules(specs):
    remove = sorted({x for r in specs for x in r.get("remove", [])})
    return {"_comment": "Generated by tools/progression/big_recipes.py (#700): other recipes that still made a "
                        "retooled item. Do not edit; edit the specs in tools/progression/big_recipes/.",
            "remove": remove}


def dump(obj):
    return json.dumps(obj, indent=2, ensure_ascii=False) + "\n"


def outputs(specs):
    """path -> text every generated file should hold."""
    out = {}
    for r in specs:
        out[override_path(r["id"])] = dump(build_override(r))
        out[mech_path(r)] = dump(build_mechanical(r))
    out[RULES] = dump(build_rules(specs))
    return out


# ---- ledger -------------------------------------------------------------------------------------------------------

def ledger_targets(specs):
    """item -> (station, note) for every retooled item."""
    t = {}
    for r in specs:
        n = ring_of(r["pattern"])
        t[r["item"]] = (STATIONS.get(n, ""), NOTE.format(n))
    return t


def with_note(notes, note):
    parts = [p.strip() for p in notes.split(";") if p.strip()]
    parts = [p for p in parts if not (p.startswith("ring ") and p.endswith("recipe (#700)"))]
    return "; ".join(parts + [note])


def rewrite_ledger(targets, write):
    """Set station and notes on each target's exact rows, keeping every line's own ending. Returns
    (files changed, items found, rows that differ)."""
    found, differ, changed = set(), [], []
    for path in sorted(glob.glob(os.path.join(LEDGER, "*.csv"))):
        with open(path, "rb") as f:
            raw = f.read().decode("utf-8")
        lines = raw.splitlines(keepends=True)
        header = next(csv.reader([lines[0].rstrip("\r\n")]))
        col = {c: i for i, c in enumerate(header)}
        if not {"item", "station", "notes"} <= set(col):
            continue
        dirty = False
        for n, line in enumerate(lines[1:], start=1):
            body = line.rstrip("\r\n")
            end = line[len(body):]
            if not any(t in body for t in targets):
                continue
            try:
                row = next(csv.reader([body]))
            except (csv.Error, StopIteration):
                continue
            if len(row) != len(header) or row[col["item"]] not in targets:
                continue
            item = row[col["item"]]
            if row[col["change"]] in HIDDEN:
                continue
            found.add(item)
            station, note = targets[item]
            new = list(row)
            new[col["station"]] = station
            new[col["notes"]] = with_note(row[col["notes"]], note)
            if "gate" in col and station in STATION_WORDS:  # the gate's prose names the station the row now uses
                new[col["gate"]] = AT_STATION.sub("at the " + STATION_WORDS[station], row[col["gate"]])
            if new != row:
                differ.append(f"{os.path.basename(path)}:{n + 1} {item}")
                buf = io.StringIO()
                csv.writer(buf, lineterminator="").writerow(new)
                lines[n] = buf.getvalue() + end
                dirty = True
        if dirty and write:
            with open(path, "wb") as f:
                f.write("".join(lines).encode("utf-8"))
            changed.append(path)
    return changed, found, differ


# ---- write ----------------------------------------------------------------------------------------------------------

def write(specs):
    want = outputs(specs)
    for p, text in want.items():
        os.makedirs(os.path.dirname(p), exist_ok=True)
        old = open(p, encoding="utf-8").read() if os.path.exists(p) else None
        if old != text:
            with open(p, "w", encoding="utf-8") as f:
                f.write(text)
    # mechanical mirrors are ours alone: drop the ones no spec makes any more
    for p in glob.glob(os.path.join(MECH, "**/*.json"), recursive=True):
        if p not in want:
            os.remove(p)
    changed, found, _ = rewrite_ledger(ledger_targets(specs), True)
    missing = sorted(set(r["item"] for r in specs) - found)
    print(f"{len(specs)} recipes; {len(want)} files; ledger files changed: {len(changed)}")
    for m in missing:
        print(f"WARN no exact ledger row for {m}: add one by hand")


# ---- check ----------------------------------------------------------------------------------------------------------

def jar_recipes(idxdir, ids):
    """The jars' own JSON (before the data pack) for these recipe ids, and our forks' (mods/oritech, read from the
    repository, so an index built before a fork's change still sees it)."""
    import world
    out = {}
    for root in world.our_resources():
        base = os.path.join(root, "data")
        for p in glob.glob(os.path.join(base, "*/recipe/**/*.json"), recursive=True):
            rid = world.rid_from(p, base, "recipe")
            if rid in ids:
                with open(p, encoding="utf-8") as fh:
                    out[rid] = json.load(fh)

    def walk(d):
        for rid, j in d.get("recipes", {}).items():
            if rid in ids:
                out[rid] = j
        for sub in d.get("jarjar", {}).values():
            walk(sub)
    for f in glob.glob(os.path.join(idxdir, "*.json")):
        with open(f, encoding="utf-8") as fh:
            walk(json.load(fh))
    return out


def alternate_error(r, primary):
    """Every route to one item uses the same batch size and grid tier."""
    if not primary or primary.get("alternate_of") or primary["item"] != r["item"]:
        return "alternate_of must name a primary recipe for this item"
    if primary.get("count", 1) != r.get("count", 1):
        return "different batch size from primary recipe"
    if ring_of(primary["pattern"]) != ring_of(r["pattern"]):
        return "different ring from primary recipe"
    return None


def offline_rows(rows, targets):
    """Apply the Ledger's last-match rule to known outputs, including globs. Tags need the full index."""
    ids = {}
    for item in targets:
        ids.setdefault(item.split(":")[0], set()).add(item)
    index = {"ids": ids, "tags": {}}
    return {item: row for row in rows for item in build.expand(row["item"], index) if item in targets}


def check(specs, idxdir):
    """Without a content index (CI), check shapes, effective Ledger stations, rules and written files."""
    import world
    have = os.path.isdir(idxdir)
    if have:
        w = world.load(idxdir)
    else:
        last = offline_rows(build.read_rows()[0], {r["item"] for r in specs if r.get("item")})
        w = world.SimpleNamespace(items=set(), last=last, recipes={})
        print(f"NOTE no content index at {idxdir}: item, ingredient and jar recipe checks skipped")
    rules = recipe_rules.load()
    jars = jar_recipes(idxdir, {r.get("id") for r in specs}) if have else {}
    errors, warns = [], []
    # A partial index (index_pack.sh's missing.txt, #1250) lacks some pack jars: a namespace it has no ids for can't
    # be checked against it, so those checks become one NOTE per namespace, as build.py does for its rows.
    idx = (build.load_index(idxdir) if have else None) or {"missing": []}
    indexed = {i.split(":")[0] for i in w.items}
    unseen = {}

    def gap(x, msg):
        """An error, unless x's namespace is one a partial index lacks."""
        ns = x.lstrip("#").split(":")[0]
        if idx["missing"] and ns not in indexed and not x.startswith("#"):
            unseen.setdefault(ns, []).append(msg)
        else:
            errors.append(msg)

    def act_of(i):
        r = w.last.get(i)
        return int(r["act"]) if r and r["act"].isdigit() else None

    def label_act(x):
        """(act, known) of an item id or #tag; a tag's act is its earliest member's."""
        if x.startswith("#"):
            ms = w.resolve(world.tag_key(x[1:]))
            if not ms:
                return None, False
            acts = [a for a in (act_of(m) for m in ms) if a is not None]
            return (min(acts) if acts else None), True
        return act_of(x), x in w.items

    # every other crafting recipe (more than one distinct input: not a plain conversion) by output
    targets = {r.get("item") for r in specs}
    makers = {}
    for rid, j in w.recipes.items():
        if not isinstance(j, dict) or j.get("type") not in CRAFTING or not w.possible(j):
            continue
        outs, ins = world.recipe_io(j, w)
        if len({lab for lab, _ in ins}) > 1:
            for o in set(outs) & targets:
                makers.setdefault(o, []).append((rid, j.get("type")))

    by_id = {r["id"]: r for r in specs if r.get("id") and r.get("item") and r.get("pattern")}
    seen_ids, seen_items = {}, {}
    for r in specs:
        where = f"{r['_file']}: {r.get('item')}"
        for k in ("item", "id", "pattern", "key", "why"):
            if not r.get(k):
                errors.append(f"{where}: missing '{k}'")
        if any(not r.get(k) for k in ("item", "id", "pattern", "key")):
            continue
        if r["id"] in seen_ids:
            errors.append(f"{where}: recipe id {r['id']} also in {seen_ids[r['id']]}")
        seen_ids[r["id"]] = where
        if "alternate_of" in r:
            problem = alternate_error(r, by_id.get(r["alternate_of"]))
            if problem:
                errors.append(f"{where}: {problem}")
        elif r["item"] in seen_items:
            errors.append(f"{where}: item also retooled in {seen_items[r['item']]}")
        else:
            seen_items[r["item"]] = where
        pat, key = r["pattern"], r["key"]
        width = len(pat[0])
        if len(pat) > MAX or any(len(row) > MAX for row in pat):
            errors.append(f"{where}: pattern over {MAX}x{MAX}")
        if any(len(row) != width for row in pat):
            errors.append(f"{where}: ragged rows {pat}")
        if not pat[0].strip() or not pat[-1].strip() or not "".join(row[0] for row in pat).strip() \
                or not "".join(row[-1] for row in pat).strip():
            errors.append(f"{where}: an empty edge row or column (the pattern isn't trimmed)")
        used = set("".join(pat)) - {" "}
        if used - set(key):
            errors.append(f"{where}: pattern uses undefined keys {sorted(used - set(key))}")
        if set(key) - used:
            errors.append(f"{where}: unused keys {sorted(set(key) - used)}")
        if any(len(k) != 1 or k == " " for k in key):
            errors.append(f"{where}: keys must be single non-space characters")
        row = w.last.get(r["item"])
        act = act_of(r["item"])
        if row is None or act is None:
            errors.append(f"{where}: no ledger act for the item")
            continue
        if row["change"] in HIDDEN:
            errors.append(f"{where}: the ledger {row['change']}s it")
        n, want = ring_of(pat), ring_for_act(act)
        if n != want:
            errors.append(f"{where}: ring {n}, but Act {act} wants ring {want}")
        if n in STATIONS and row.get("station") != STATIONS[n]:
            errors.append(f"{where}: effective Ledger row {row['_family']}.csv:{row['_line']} ({row['item']}) "
                          f"must use {STATIONS[n]}. Place the exact row after any matching defaults.")
        over = build_override(r)
        if rules.removes(r["id"], over):
            errors.append(f"{where}: the recipe rules remove {r['id']}: write it under a new id")
        for x in r.get("remove", []):
            if x == r["id"]:
                errors.append(f"{where}: removes its own override {x}")
        if not have:
            continue
        if r["item"] not in w.items:
            gap(r["item"], f"{where}: unknown item")
        for k, v in key.items():
            for x in labels(v):
                a, known = label_act(x)
                if not known:
                    gap(x, f"{where}: {k} = {x} is not in the index (or the tag is empty)")
                elif a is None:
                    errors.append(f"{where}: {k} = {x} has no ledger act")
                elif a > act:
                    errors.append(f"{where}: {k} = {x} is Act {a}, after the item's Act {act}")
        jar = jars.get(r["id"])
        if jar is None and not r.get("new"):
            gap(r["item"], f"{where}: no jar recipe {r['id']} to override (set \"new\": true if meant)")
        # other crafting recipes that still make it
        removed = set(r.get("remove", []))
        for rid, typ in makers.get(r["item"], ()):
            if rid not in by_id and rid not in removed:
                warns.append(f"{where}: {rid} ({typ}) still makes it")
        if isinstance(jar, dict) and isinstance(jar.get("key"), dict) and len(key) <= len(jar["key"]):
            warns.append(f"{where}: {len(key)} distinct parts, the jar's recipe had {len(jar['key'])}")
    # written files
    for p, text in outputs(specs).items():
        cur = open(p, encoding="utf-8").read() if os.path.exists(p) else None
        if cur != text:
            errors.append(f"stale or missing {os.path.relpath(p, ROOT)}: run tools/progression/big_recipes.py")
    want = set(outputs(specs))
    for p in glob.glob(os.path.join(MECH, "**/*.json"), recursive=True):
        if p not in want:
            errors.append(f"orphan {os.path.relpath(p, ROOT)}: run tools/progression/big_recipes.py")
    _, found, differ = rewrite_ledger(ledger_targets(specs), False)
    for d in differ:
        errors.append(f"ledger row not updated: {d}: run tools/progression/big_recipes.py")
    for m in sorted(set(r["item"] for r in specs) - found):
        warns.append(f"no exact ledger row for {m}")
    for ns, ms in sorted(unseen.items()):
        print(f"NOTE partial index: it has no {ns} ids (it lacks {', '.join(idx['missing'])}), so {len(ms)} checks "
              f"on {ns} items weren't made, first: {ms[0]}")
    for x in warns:
        print("WARN", x)
    for x in errors:
        print("ERROR", x)
    counts = {}
    for r in specs:
        k = (r["_mod"], ring_of(r["pattern"]))
        counts[k] = counts.get(k, 0) + 1
    print(f"{len(specs)} big recipes; " + ", ".join(f"{m} r{n}: {c}" for (m, n), c in sorted(counts.items())))
    print(f"{len(errors)} errors, {len(warns)} warnings")
    return 1 if errors else 0


def main(argv):
    specs = load_specs()
    if "--check" in argv:
        idx = argv[argv.index("--index") + 1] if "--index" in argv else os.environ.get(
            "REGEN_INDEX", os.path.join(ROOT, "pack-run/content-index"))
        sys.exit(check(specs, idx))
    write(specs)


if __name__ == "__main__":
    main(sys.argv[1:])
