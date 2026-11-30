#!/usr/bin/env python3
"""Hold Artifacts' loot to the acts: no chest, dig site or mob gives an artifact from a later act than its own (#418).

    python3 tools/accessories/gen_artifact_loot.py --index DIR [--check]

Artifacts injects its own table into each vanilla chest, archaeology site and mob (artifacts:inject/...), and the
campsite, the mimic, bastions and the mansion roll its shared table artifacts:artifact. This reads those tables from the
content index (tools/progression/index_pack.sh), the act of each artifact from the ledger
(docs/progression/ledger/accessories.csv; later rows win, cut rows never drop) and the act of each place below (the
vanilla ledger's structure rows), and writes overrides into datapacks/exile-progression/data/artifacts/loot_table/:
each table keeps only the artifacts of its act or earlier, and a roll of the shared table becomes a roll of
artifacts:exile/act_<n>, the shared table cut down to act n. artifacts:artifact itself is cut to Act 1 (the campsite's).
--check writes nothing and exits 1 when a written file is stale or breaks the rule. A table that
tools/progression/structure_loot.py has rewritten (its _comment starts with STRUCTURE_MARK) is that tool's: it holds
the place's loot to its act already, so this leaves it alone.
"""
import csv, fnmatch, glob, json, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
LEDGER = os.path.join(ROOT, "docs/progression/ledger/accessories.csv")
OUT = os.path.join(ROOT, "datapacks/exile-progression/data/artifacts/loot_table")
SHARED = "artifacts:artifact"
STRUCTURE_MARK = "Structure loot (tools/progression/structure_loot.py)"

# Each table's act: the structure's act in docs/progression/ledger/vanilla.csv. Villages are Act 1 (#418: the first
# artifacts are Act 1, and a plains village's Act 0 is only where the player starts).
ACTS = {
    "inject/chests/village/*": 1, "inject/chests/abandoned_mineshaft": 1, "inject/chests/pillager_outpost": 1,
    "inject/chests/ruined_portal": 1, "inject/chests/shipwreck_treasure": 1, "inject/chests/underwater_ruin_big": 1,
    "inject/chests/simple_dungeon": 1, "inject/chests/spawn_bonus_chest": 0, "inject/chests/buried_treasure": 2,
    "inject/chests/woodland_mansion": 2, "inject/chests/desert_pyramid": 3, "inject/chests/jungle_temple": 3,
    "inject/chests/stronghold_corridor": 4, "inject/chests/nether_bridge": 4, "inject/chests/igloo_chest": 5,
    "inject/chests/bastion_*": 5, "inject/chests/ancient_city*": 6, "inject/chests/end_city_treasure": 8,
    "inject/archaeology/desert_well": 1, "inject/archaeology/ocean_ruin_*": 1, "inject/archaeology/desert_pyramid": 3,
    "inject/archaeology/trail_ruins_rare": 3, "inject/entities/*": 0,
    "chests/campsite_chest": 1, "entities/mimic": 1,
}


def item_acts():
    """artifacts:<id> -> act, or None when cut; the catch-all glob row is the default."""
    rows = list(csv.DictReader(open(LEDGER, encoding="utf-8")))
    def act(item):
        a = None
        for r in rows:
            if r["item"] == item or ("*" in r["item"] and fnmatch.fnmatchcase(item, r["item"])):
                a = None if r["change"] == "cut" or not r["act"].isdigit() else int(r["act"])
        return a
    return act


def table_act(path):
    hits = [a for pat, a in ACTS.items() if fnmatch.fnmatchcase(path, pat)]
    return hits[-1] if hits else None


def artifact_of(entry):
    v = entry.get("value", "") if entry.get("type") == "minecraft:loot_table" else ""
    return "artifacts:" + v.split("/", 1)[1] if v.startswith("artifacts:items/") else None


def cut_down(table, limit, act):
    """The table with every artifact past `limit` removed and shared-table rolls pointed at the act's band."""
    t = json.loads(json.dumps(table))
    pools = []
    for pool in t.get("pools", []):
        keep = []
        for e in pool.get("entries", []):
            a = artifact_of(e)
            if a:
                n = act(a)
                if n is None or n > limit:
                    continue
            elif e.get("type") == "minecraft:loot_table" and e.get("value") == SHARED:
                e["value"] = f"artifacts:exile/act_{limit}"
            keep.append(e)
        if keep:
            pool["entries"] = keep
            pools.append(pool)
    t["pools"] = pools
    return t


def outputs(index_dir):
    tables = {}
    for f in glob.glob(os.path.join(index_dir, "artifacts-*.json")):
        tables.update(json.load(open(f, encoding="utf-8")).get("loot_tables", {}))
    if SHARED not in tables:
        sys.exit(f"no Artifacts jar in {index_dir}: build it with tools/progression/index_pack.sh")
    act, out, bands = item_acts(), {}, set()
    for rid, t in sorted(tables.items()):
        path = rid.split(":", 1)[1]
        limit = table_act(path)
        if limit is None:
            continue
        out[path] = cut_down(t, limit, act)
        if any(e.get("value") == SHARED for p in t.get("pools", []) for e in p.get("entries", [])):
            bands.add(limit)
    for n in sorted(bands):
        out[f"exile/act_{n}"] = cut_down(tables[SHARED], n, act)
    out["artifact"] = cut_down(tables[SHARED], 1, act)
    return {os.path.join(OUT, p + ".json"): json.dumps(t, indent=2) + "\n" for p, t in out.items()}, act


def broken(path, text, act):
    """Artifacts in a written table later than its act."""
    rel = os.path.relpath(path, OUT)[:-5]
    limit = int(rel.rsplit("_", 1)[1]) if rel.startswith("exile/act_") else 1 if rel == "artifact" else table_act(rel)
    bad = []
    for p in json.loads(text).get("pools", []):
        for e in p.get("entries", []):
            a = artifact_of(e)
            if a and (act(a) is None or act(a) > limit):
                bad.append(a)
    return bad


def main(argv):
    if "--index" not in argv:
        sys.exit(__doc__)
    files, act = outputs(argv[argv.index("--index") + 1])
    problems = 0
    for path, text in sorted(files.items()):
        owned = os.path.exists(path) and json.load(open(path, encoding="utf-8")).get("_comment", "").startswith(STRUCTURE_MARK)
        for a in ([] if owned else broken(path, text, act)):
            print("LATE", os.path.relpath(path, ROOT), a)
            problems += 1
        old = open(path, encoding="utf-8").read() if os.path.exists(path) else None
        if old is not None and json.loads(old).get("_comment", "").startswith(STRUCTURE_MARK):
            continue  # structure_loot.py owns this table
        if "--check" in argv:
            if old != text:
                print("STALE", os.path.relpath(path, ROOT))
                problems += 1
        elif old != text:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            open(path, "w", encoding="utf-8").write(text)
    empty = sum(1 for t in files.values() if not json.loads(t)["pools"])
    print(f"{len(files)} Artifacts loot tables; {empty} roll nothing now; {problems} problems")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main(sys.argv[1:])
