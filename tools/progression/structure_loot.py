#!/usr/bin/env python3
"""Rebuild every structure's loot for the act of the place it stands in.

    python3 tools/progression/structure_loot.py [--run PACK_RUN] [--index INDEX_DIR] [--check] [--only GLOB ...]

Reads every chest, archaeology and pot loot table the installed pack ships (PACK_RUN/client/mods and server/mods,
default pack-run, plus Minecraft's own jar; MC_JAR overrides it) and writes each one to
datapacks/exile-progression/data/NS/loot_table/PATH.json, rewritten by the structure-loot rules in
generators/bosses/gen_loot.py: no vanilla gear, emeralds to coins at 100 copper each (coin_worth.py), no XP bottles or brewed potions,
enchantments stripped, cut items and items of later acts (the progression ledger's acts) to the act's materials.
Chest tables also get the act's money pools by worth (the vanilla family's, docs/progression/families/vanilla.md):
no coin belongs to an act, only how much a chest holds grows with its place.

Where a table stands, and its own tier, come from structure_loot.json beside this file. Every ring and dimension spans
a range of acts, and a table's tier is held inside the range of the place it stands in. In the overworld a chest rolls
by the ring it stands in: the table holds one copy of its pools per act, each behind an `exile_wilderness:ring`
condition, and rings whose copies come out the same share one. In another dimension it rolls one act.

With --index (a content index, tools/progression/index_jars.py), an item entry naming an item no indexed jar
registers is dropped: a mod's table can name an item it never registers (Spawn's anthill and spawn:roly_poly, #835),
and one such entry fails the whole table at load. Only the jars the index lists (its index.tsv) are read: index_pack.sh
indexes what the pack ships, and a pack-run keeps jars of mods that left it (Ender IO's tables after #1230, #1304).
Pass the same --index to --check.

--only GLOB... (last on the line) rebuilds just the tables those globs match (`mes:*` for one new mod) and keeps
every other table and report entry as it is, so a pack-run that lacks some jars can't drop their tables.

Writes structure_loot_report.json (each table's place, acts and changes). --check writes nothing: it exits 1 if a
written table is missing or out of date, or if any written pool holds gear, an emerald, a cut item or an item of a
later act than its own.
"""
import fnmatch, glob, json, os, re, sys, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, os.path.join(HERE, "generators", "bosses"))
import gen_loot as G  # noqa: E402  (its rules only; main() needs the old content index and is not called)
sys.path.insert(0, HERE)
from structure_tables import INJECT_RE, is_structure_table  # noqa: E402  (shared with the family writers, #726)
from repo_paths import PACK_RUN  # noqa: E402  (a worktree reads the main checkout's pack-run, #1545)
import field_goods  # noqa: E402
import coin_worth  # noqa: E402  (coins by worth, never by act)

DP = os.path.join(ROOT, "datapacks", "exile-progression", "data")
CONFIG = os.path.join(HERE, "structure_loot.json")
REPORT = os.path.join(HERE, "structure_loot_report.json")
BASES = os.path.join(HERE, "structure_loot_bases")  # hand-made bases kept from overrides the rebuild replaced
LEDGER = os.path.join(ROOT, "mods", "exile-core", "src", "main", "resources", "data", "exile_core", "exile", "progression")
MC_JAR = os.environ.get("MC_JAR", os.path.expanduser("~/Library/Application Support/minecraft/versions/1.21.1/1.21.1.jar"))
RING = "exile_wilderness:ring"
MARK = "Structure loot (tools/progression/structure_loot.py)"
TABLE_RE = re.compile(r"^data/([^/]+)/loot_table/(.+)\.json$")  # 1.21 reads only loot_table/; a 1.20 loot_tables/ copy is dead (#834)
REGISTERED = set()  # every item the --index jars register; empty means no pruning
INDEXED = set()  # the jar names the --index lists; empty means every jar in the pack-run is read
COINS = {"exile_commons:garnet_bead", "exile_commons:topaz_bead", "exile_commons:sapphire_bead", "exile_commons:diamond_bead"}


# ---------------------------------------------------------------- what the pack ships
def kind_of(path, tbl):
    """chest (gets coin pools), or inject, archaeology, pot, spawner (rolled beside or inside a chest of its own)."""
    if INJECT_RE.search(path):
        return "inject"
    typ = tbl.get("type", "")
    if "archaeology" in typ or path.startswith(("archaeology/", "archaelogy/")):
        return "archaeology"
    if path.startswith("pots/") or "/pots/" in path:
        return "pot"
    if "spawner" in path.split("/", 1)[0] or "trial_spawner" in typ:
        return "spawner"
    return "chest"


def jars(run, quiet=False):
    out = [MC_JAR] if os.path.isfile(MC_JAR) else []
    seen, left = set(), set()
    for d in ("client", "server"):
        for j in sorted(glob.glob(os.path.join(run, d, "mods", "*.jar"))):
            b = os.path.basename(j)
            if INDEXED and b not in INDEXED:
                left.add(b)
            elif b not in seen:
                seen.add(b); out.append(j)
    if left and not quiet:
        print(f"note: {len(left)} pack-run jars the index does not list are not read (they left the pack):",
              ", ".join(sorted(left)[:8]) + (" ..." if len(left) > 8 else ""), file=sys.stderr)
    return out


def shipped(run):
    """tid -> (jar name, table) for every structure table; a mod's copy wins over vanilla's, as in game."""
    tables = {}
    for j in jars(run):
        try:
            z = zipfile.ZipFile(j)
        except zipfile.BadZipFile:
            continue
        for n in z.namelist():
            m = TABLE_RE.match(n)
            if not m:
                continue
            try:
                t = json.loads(z.read(n))
            except (ValueError, UnicodeDecodeError):
                continue
            ns, path = m.groups()
            if isinstance(t, dict) and is_structure_table(path, t):
                tables[f"{ns}:{path}"] = (os.path.basename(j), t)
    return tables


def check_install(run):
    """Warn about manifest mods pack-run lacks: their tables would drop out of the rebuild."""
    have = {os.path.basename(j) for j in jars(run, quiet=True)}
    missing = []
    for t in glob.glob(os.path.join(ROOT, "pack", "mods", "*.pw.toml")):
        txt = open(t).read()
        m = re.search(r'^filename = "(.*)"$', txt, re.M)
        if m and m.group(1) not in have and 'side = "client"' not in txt:
            missing.append(m.group(1))
    if missing:
        print(f"warning: {len(missing)} manifest jars not installed in {run} (their tables are left as they are):",
              ", ".join(sorted(missing)[:12]) + (" ..." if len(missing) > 12 else ""), file=sys.stderr)


# ---------------------------------------------------------------- where each table stands
def place_of(tid, cfg):
    """(place name, [lowest act, highest act]) for a dimension, ('overworld', None) for the rings, None to leave it."""
    if any(fnmatch.fnmatchcase(tid, g) for g in cfg["skip"]):
        return None
    for p in cfg["places"]:
        if any(fnmatch.fnmatchcase(tid, g) for g in p["tables"]):
            return p["place"], p["acts"]
    return "overworld", None


def tier_of(tid, cfg):
    """The table's own act (rarer finds, deeper dungeons), or None: structure_loot.json tiers, then gen_loot.py RULES."""
    for g, act in cfg["tiers"]:
        if not g.startswith("_comment") and fnmatch.fnmatchcase(tid, g):
            return act
    return G.table_act(tid)


def act_in(acts, tier):
    """A tier held inside a place's act range; the range's floor when the table has none."""
    lo, hi = acts
    return lo if tier is None else min(max(tier, lo), hi)


# ---------------------------------------------------------------- the base each table is built from
def explained(shipped_tbl, tid):
    """Items an override may hold without being hand-made: the mod's own, what the rules swap in, and coins."""
    out = set(items_in(shipped_tbl)) | {"minecraft:book"}
    for act in range(9):
        out |= set(items_in(G.rewrite_table(shipped_tbl, G.Ctx(act, tid))))
    return out


def strip_coins(tbl):
    """A hand-made base without its coin pools: the rebuild adds the act's own."""
    def coin(p):
        es = p.get("entries", [])
        return bool(es) and all(e.get("type") == coin_worth.ENTRY or (set(items_in(e)) and set(items_in(e)) <= COINS)
                                for e in es)
    return {**{k: v for k, v in tbl.items() if k != "_comment"}, "pools": [p for p in tbl.get("pools", []) if not coin(p)]}


def base_of(tid, shipped_tbl, save=True):
    """(base table, where it came from). A saved hand-made base wins; then an override someone wrote by hand (it holds
    items the mod's table can't explain), which is saved; then gen_loot.py's CUSTOM; then the mod's own table."""
    saved = os.path.join(BASES, *tid.split(":", 1)) + ".json"
    if os.path.isfile(saved):
        return json.load(open(saved)), "saved base"
    if tid in G.CUSTOM:
        return G.CUSTOM[tid], "gen_loot.py CUSTOM"
    path = dest(tid)
    if os.path.isfile(path) and shipped_tbl is not None:
        over = json.load(open(path))
        if not over.get("_comment", "").startswith(MARK):
            extra = set(items_in(over.get("pools", []))) - explained(shipped_tbl, tid) - COINS
            if extra:
                base = strip_coins(over)
                if save:
                    os.makedirs(os.path.dirname(saved), exist_ok=True)
                    with open(saved, "w") as f:
                        f.write(dump(base))
                return base, "hand-made override (" + ", ".join(sorted(extra)[:4]) + ")"
    return shipped_tbl, "mod"


# ---------------------------------------------------------------- building a table
def items_in(obj):
    """Every item id an entry tree names."""
    if isinstance(obj, dict):
        if obj.get("type", "").endswith("item") and isinstance(obj.get("name"), str):
            yield G.norm(obj["name"])
        for v in obj.values():
            yield from items_in(v)
    elif isinstance(obj, list):
        for v in obj:
            yield from items_in(v)


def indexed(index_dir):
    """The jar names the content index lists (index.tsv's first column); empty without one."""
    tsv = os.path.join(index_dir, "index.tsv")
    if not os.path.isfile(tsv):
        return set()
    return {line.split("\t", 1)[0] for line in open(tsv).read().splitlines()[1:] if line}


def registered(index_dir):
    """Every item id the content index's jars register (index_jars.py's `items`)."""
    out = set()
    for f in glob.glob(os.path.join(index_dir, "*.json")):
        items = json.load(open(f)).get("items", [])
        out.update(items if isinstance(items, list) else items.keys())
    return out


def prune(entries):
    """Entries without the items nothing registers, children and all."""
    out = []
    for e in entries:
        if e.get("type", "").endswith("item") and isinstance(e.get("name"), str) and G.norm(e["name"]) not in REGISTERED:
            continue
        out.append({**e, "children": prune(e["children"])} if isinstance(e.get("children"), list) else e)
    return out


def act_pools(base, kind, act, tid):
    ctx = G.Ctx(act, tid)
    pools = G.rewrite_table(base, ctx).get("pools", [])
    if REGISTERED:
        pools = [{**p, "entries": prune(p.get("entries", []))} for p in pools]
    if kind == "chest":
        pools += coin_pools(act)
    return pools, sorted(set(ctx.changes))


def coin_pools(act):
    """A structure chest's money, by worth (coin_worth.chest_pools; Ian, 2026-12-01: coins are not tied to the act)."""
    return coin_worth.chest_pools(act)


def ring_condition(names, cfg):
    # default: what the table rolls where there are no rings (a world without the ring layout): the innermost act
    return {"condition": RING, "rings": names, "default": cfg["rings"][0]["name"] in names}


def build(tid, base, kind, place, tier, cfg):
    """(table, groups, changes) for one table at its place; groups are (ring names or None, act, pools) as rolled."""
    name, acts = place
    head = {k: v for k, v in base.items() if k not in ("pools", "_comment")}
    if acts is not None:
        act = act_in(acts, tier)
        pools, changes = act_pools(base, kind, act, tid)
        return {"_comment": f"{MARK}: {name}, Act {act}.", **head, "pools": pools}, [(None, act, pools)], changes
    groups, changes = [], set()
    for ring in cfg["rings"]:
        act = act_in(ring["acts"], tier)
        pools, ch = act_pools(base, kind, act, tid)
        changes.update(ch)
        if groups and groups[-1][2] == pools:
            groups[-1][0].append(ring["name"])
        else:
            groups.append(([ring["name"]], act, pools))
    if len(groups) == 1:
        return ({"_comment": f"{MARK}: the overworld, Act {groups[0][1]} in every ring.", **head, "pools": groups[0][2]},
                [(None, groups[0][1], groups[0][2])], sorted(changes))
    out = [{**p, "conditions": p.get("conditions", []) + [ring_condition(names, cfg)]} for names, _, pools in groups
           for p in pools]
    label = ", ".join(f"{'/'.join(g[0])} Act {g[1]}" for g in groups)
    return {"_comment": f"{MARK}: the overworld by ring ({label}).", **head, "pools": out}, groups, sorted(changes)


# ---------------------------------------------------------------- verifying what was written
def violations(groups):
    """Items a table rolls against the act it rolls at: gear, emeralds, XP, cut items, later acts."""
    bad = []
    for _, act, pools in groups:
        for i in items_in([p.get("entries", []) for p in pools]):
            ns, path = i.split(":", 1)
            if G.is_gear(i) or G.is_cut(i) or (ns == "minecraft" and (path in G.EMERALD or path in G.CUT_ITEMS)):
                bad.append(f"{i} (act {act})")
            elif G.act_of(i) > act:
                bad.append(f"{i} is act {G.act_of(i)}, pool act {act}")
    return bad


def dest(tid):
    ns, path = tid.split(":", 1)
    return os.path.join(DP, ns, "loot_table", path + ".json")


def previous():
    return json.load(open(REPORT)).get("tables", {}) if os.path.isfile(REPORT) else {}


def dump(obj):
    return json.dumps(obj, indent=2) + "\n"


def post_passes(index):
    """What regen.sh's loot post-passes (scrub_gear_loot.py, scrub_purposeless_loot.py) leave of a built table, so a
    rebuild writes it once and --check compares like with like (#1640): cut vanilla gear as its Tinkers build, no
    item without a purpose, no cut or merged item, coins by worth."""
    import scrub_gear_loot, scrub_purposeless_loot
    swap = scrub_gear_loot.replacements()
    settle, _ = scrub_purposeless_loot.rules(*([index] if index else []))

    def after(tid, tbl):
        tbl, _ = scrub_gear_loot.scrub(tbl, swap, scrub_gear_loot.kept(tbl))
        tbl, _ = settle(tid, tbl)
        coin_worth.convert(tbl)
        return tbl
    return after


def bad_args(argv):
    """The first argument main() can't read, or None. --only takes the rest of the line (#2846)."""
    i = 0
    while i < len(argv):
        a = argv[i]
        if a == "--only":
            return None if i + 1 < len(argv) else a
        if a in ("--run", "--index"):
            if i + 1 >= len(argv) or argv[i + 1].startswith("--"):
                return a
            i += 2
        elif a == "--check":
            i += 1
        else:
            return a
    return None


def main(argv):
    wrong = bad_args(argv)
    if wrong is not None:
        print(__doc__.split("\n\n")[1].strip(), file=sys.stderr)  # the usage line
        print(f"structure_loot.py: unknown or incomplete argument {wrong!r}; nothing written", file=sys.stderr)
        return 2
    run = argv[argv.index("--run") + 1] if "--run" in argv else PACK_RUN
    check = "--check" in argv
    if "--index" in argv:
        REGISTERED.update(registered(argv[argv.index("--index") + 1]))
        INDEXED.update(indexed(argv[argv.index("--index") + 1]))
    only = argv[argv.index("--only") + 1:] if "--only" in argv else None
    cfg = json.load(open(CONFIG))
    G.load_ledger(LEDGER)
    after = post_passes(argv[argv.index("--index") + 1] if "--index" in argv else None)
    supplies = field_goods.supplies(G, REGISTERED)
    check_install(run)
    tables = shipped(run)
    report, stale, bad = {}, [], []
    for tid in sorted(set(tables) | {t for t in G.CUSTOM if place_of(t, cfg) and t.split(":")[1].startswith("chests/")}):
        place = place_of(tid, cfg)
        if place is None or (only and not any(fnmatch.fnmatchcase(tid, g) for g in only)):
            continue
        jar, shipped_tbl = tables.get(tid, ("-", None))
        base, source = base_of(tid, shipped_tbl, save=not check)
        kind, tier = kind_of(tid.split(":", 1)[1], base), tier_of(tid, cfg)
        tbl, groups, changes = build(tid, base, kind, place, tier, cfg)
        coin_worth.convert(tbl)  # an emerald the rules turned into coins pays by worth too
        tbl = after(tid, tbl)
        if kind == "chest":
            field_goods.dress(tid, tbl, supplies, place[0], field_goods.floors(place, tier, cfg, act_in))
        report[tid] = {"from": jar, "base": source, "place": place[0], "kind": kind, "tier": tier,
                       "acts": [g[1] for g in groups], "changes": changes}
        text = dump(tbl)
        path = dest(tid)
        if check:
            if not os.path.isfile(path) or open(path).read() != text:
                stale.append(tid)
        else:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, "w") as f:
                f.write(text)
        bad += [f"{tid}: {v}" for v in sorted(set(violations(groups)))]
    if only and not check:
        report = {**previous(), **report}  # the tables --only left alone keep their entries
    elif not check:
        for tid in sorted(set(previous()) - set(report)):  # written by an earlier run, out of scope now
            path = dest(tid)
            if os.path.isfile(path) and json.load(open(path)).get("_comment", "").startswith(MARK):
                os.remove(path); print("removed", tid)
    by_place = {}
    for r in report.values():
        by_place[r["place"]] = by_place.get(r["place"], 0) + 1
    summary = {"tables": len(report), "by_place": dict(sorted(by_place.items())),
               "hand_made_bases": sum(1 for r in report.values() if r["base"] != "mod"),
               "graded_by_ring": sum(1 for r in report.values() if r["place"] == "overworld" and len(r["acts"]) > 1)}
    if not check:
        with open(REPORT, "w") as f:
            json.dump({"summary": summary, "tables": report}, f, indent=1)
            f.write("\n")
    print(json.dumps(summary))
    for b in bad[:40]:
        print("violation:", b)
    if check and stale:
        print(f"{len(stale)} tables out of date, e.g.", ", ".join(stale[:8]))
    return 1 if bad or (check and stale) else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
