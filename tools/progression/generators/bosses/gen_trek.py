#!/usr/bin/env python3
"""Trek on trial (#573): its chest loot held to the acts, and its ledger rows.

    python3 -I tools/progression/generators/bosses/gen_trek.py TREK_JAR_DIR

TREK_JAR_DIR is the unzipped trek-B0.6.2.jar. Writes, re-runnably:
  - datapacks/exile-progression/data/trek/loot_table/...   any Trek table that isn't a structure's, through the bosses
                                                            family's loot rules (vanilla gear -> the act's materials,
                                                            emeralds -> coins, enchantments stripped); its chests
                                                            are structure_loot.py's, graded by ring (#726)
  - docs/progression/ledger/bosses.csv                     trek rows (replaced in place on a rerun)
Villages stay Commons': exile-world's minecraft:villages structure set lists only the vanilla villages and, as a world
data pack, loads above Trek's copy, so Trek's village/* structures never place. Its village chests are left alone.
"""
import csv, fnmatch, importlib.util, io, json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(HERE))))
DP = os.path.join(REPO, "datapacks/exile-progression/data")
LEDGER = os.path.join(REPO, "docs/progression/ledger/bosses.csv")
_spec = importlib.util.spec_from_file_location("gen_loot", os.path.join(HERE, "gen_loot.py"))
gl = importlib.util.module_from_spec(_spec); _spec.loader.exec_module(gl)
sys.path.insert(0, os.path.join(REPO, "tools/progression"))
from structure_tables import report, skip  # noqa: E402

ACTS = [  # (glob, act) first match wins: rarer finds sit later, other dimensions at their act
    ("village/*", None), ("end/*", 7), ("nether/*", 4), ("overworld/very_rare/*", 3), ("overworld/rare/*", 2),
    ("pillagers/pillager_mansion", 2), ("*", 1),
]


def act_of(path):
    return next(a for g, a in ACTS if fnmatch.fnmatch(path, g))


def loot(jar):
    root = os.path.join(jar, "data/trek/loot_table")
    n = 0
    for d, _, fs in os.walk(root):
        for f in sorted(fs):
            if not f.endswith(".json"):
                continue
            path = os.path.relpath(os.path.join(d, f), root)[:-5]
            act = act_of(path)
            if act is None:
                continue
            tbl = json.load(open(os.path.join(d, f)))
            if skip("trek:" + path, tbl):
                continue
            out = gl.rewrite_table(tbl, gl.Ctx(act, "trek:" + path))
            full = os.path.join(DP, "trek/loot_table", path + ".json")
            os.makedirs(os.path.dirname(full), exist_ok=True)
            with open(full, "w") as fh:
                json.dump(out, fh, indent=2)
                fh.write("\n")
            n += 1
    return n


def ledger():
    with open(LEDGER, newline="", encoding="utf-8") as f:
        rows = list(csv.reader(f))
    head = rows[0]
    body = [r for r in rows[1:] if r and r[0] != "trek"]
    blank = {c: "" for c in head}
    new = []
    for item, name, act, gate, change, mech, notes in [
        ("structure:trek:overworld/*", "Trek's overworld structures", "1",
         "Wherever their biome is; rarer ones hold later loot", "loot", "datapack",
         "On trial (#573): Act 1 tables, rare Act 2, very rare Act 3; each goes through the adoption tour (#158)"),
        ("structure:trek:nether/*", "Trek's Nether structures", "4", "The Nether (Act 4)", "loot", "datapack", ""),
        ("structure:trek:end/*", "Trek's End structures", "7", "The End (Act 7)", "loot", "datapack", ""),
        ("structure:trek:village/*", "Trek's villages", "1", "Never placed", "worldgen", "datapack",
         "Villages are Commons' (#44, #131): exile-world's villages structure set lists only vanilla's"),
        ("structure:trek:monster_room/*", "Trek's dungeon rooms", "1", "Underground", "keep", "none",
         "Trek replaces vanilla's monster_room features; check against YUNG's Better Dungeons on the tour (#573)"),
    ]:
        r = dict(blank, mod="trek", item=item, name=name, kind="structure", act=act, gate=gate, change=change,
                 mechanism=mech, notes=notes)
        new.append([r[c] for c in head])
    out = io.StringIO()
    csv.writer(out, lineterminator="\n").writerows([head] + body + new)
    open(LEDGER, "w", encoding="utf-8").write(out.getvalue())


if __name__ == "__main__":
    print(loot(sys.argv[1]), "Trek loot tables rewritten")
    report("gen_trek")
    ledger()
